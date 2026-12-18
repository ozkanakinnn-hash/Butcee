import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { FieldValue, Timestamp, getFirestore } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";
import { onDocumentCreated, onDocumentUpdated, onDocumentWritten } from "firebase-functions/v2/firestore";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import {
  AppleAppStoreVerifier,
  DATABASE_ID,
  GooglePlayBillingVerifier,
  ActivitySource,
  activityEntryId,
  activityViewerUids,
  autoAcknowledgeAlertsForDoseLog,
  buildActivityEntry,
  buildSchedulerOverdueDoseLogFields,
  dispatchCaregiverAlertNotifications,
  evaluateScheduledDoseOverdue,
  evaluateServerTrialGrant,
  executeAccountDeletionCleanup,
  getOverdueCandidateDateKeys,
  isAuthUserNotFoundError,
  mapVerifiedSubscriptionToUserUpdate,
  reconcileMedicationStockSnapshot,
  resolveValidTimeZone,
} from "./careloopCore";

initializeApp();
const db = getFirestore(DATABASE_ID);
const messaging = getMessaging();

/**
 * Aile aktivite geçmişine tek kayıt yazar (idempotent: aynı olay tekrar denenirse aynı belge).
 * Kayıt yalnız işlemi yapanın adını ve olay türünü içerir; ölçüm değeri, not gibi hassas veriler yazılmaz.
 */
async function writeActivity(
  source: ActivitySource,
  patientId: string,
  docId: string,
  eventId: string,
  before: Record<string, unknown> | undefined,
  after: Record<string, unknown> | undefined
): Promise<void> {
  const entry = buildActivityEntry(source, docId, before, after);
  if (!entry) return;
  try {
    const patientSnap = await db.collection("patientProfiles").doc(patientId).get();
    const ownerUid = patientSnap.get("ownerUid");
    if (typeof ownerUid !== "string" || !ownerUid) return;
    const linksSnap = await db.collection("caregiverLinks")
      .where("patientId", "==", patientId).where("status", "==", "active").limit(20).get();
    const viewerUids = activityViewerUids(ownerUid, linksSnap.docs.map((d) => d.data()), entry.category);
    const userSnap = await db.collection("users").doc(entry.actorUid).get();
    const actorName = String(userSnap.get("displayName") ?? "").slice(0, 60);
    await db.collection("patientProfiles").doc(patientId).collection("activityLog")
      .doc(activityEntryId(source, docId, eventId))
      .set({
        ...entry,
        actorName,
        patientId,
        viewerUids,
        createdAt: FieldValue.serverTimestamp(),
      });
  } catch (err) {
    console.error("activity log write failed", { source, patientId });
  }
}

/**
 * Bir kullanıcının bir hasta profilindeki erişim izlerini kaldırır: alt koleksiyonlarda authorizedUids,
 * aktivite geçmişinde viewerUids; kullanıcının yaptığı işlemlerde görünen adı anonimleştirilir.
 */
async function stripUidFromPatient(
  patRef: FirebaseFirestore.DocumentReference,
  uid: string,
  anonymizeActor: boolean
): Promise<void> {
  const updates: Array<{ ref: FirebaseFirestore.DocumentReference; data: Record<string, unknown> }> = [];
  for (const sub of SUBCOLLECTIONS) {
    if (sub === "activityLog") continue;
    const subSnap = await patRef.collection(sub).where("authorizedUids", "array-contains", uid).get();
    subSnap.docs.forEach((d) => updates.push({ ref: d.ref, data: { authorizedUids: FieldValue.arrayRemove(uid) } }));
  }
  const viewerSnap = await patRef.collection("activityLog").where("viewerUids", "array-contains", uid).get();
  viewerSnap.docs.forEach((d) => updates.push({ ref: d.ref, data: { viewerUids: FieldValue.arrayRemove(uid) } }));
  if (anonymizeActor) {
    const actorSnap = await patRef.collection("activityLog").where("actorUid", "==", uid).get();
    actorSnap.docs.forEach((d) => updates.push({ ref: d.ref, data: { actorName: "", actorUid: "deleted_user" } }));
  }
  for (let i = 0; i < updates.length; i += 400) {
    const b = db.batch();
    updates.slice(i, i + 400).forEach((u) => b.update(u.ref, u.data));
    await b.commit();
  }
}

const SUBCOLLECTIONS = [
  "medications",
  "doseLogs",
  "stockHistory",
  "vitalMeasurements",
  "appointments",
  "symptomLogs",
  "routineLogs",
  "caregiverAlerts",
  "activityLog",
] as const;

/**
 * Sends real-time minimal-PHI FCM push notifications to authorized caregivers
 * who have `canReceiveAlerts == true`, and cleans up stale unregistered device tokens.
 */
export const onCaregiverAlertCreated = onDocumentCreated(
  {
    document: "patientProfiles/{patientId}/caregiverAlerts/{alertId}",
    database: DATABASE_ID,
    retry: true,
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const freshSnap = await snap.ref.get();
    if (!freshSnap.exists) return;
    const data = freshSnap.data();
    if (!data) return;

    const { patientId, alertId } = event.params;
    const patientSnap = await db.collection("patientProfiles").doc(patientId).get();
    const linksSnap = patientSnap.exists
      ? await db
          .collection("caregiverLinks")
          .where("patientId", "==", patientId)
          .where("status", "==", "active")
          .get()
      : null;

    await dispatchCaregiverAlertNotifications({
      patientId,
      alertId,
      alertData: data,
      patientExists: patientSnap.exists,
      caregiverLinks: linksSnap ? linksSnap.docs.map((d) => d.data()) : [],
      fetchTokensForCaregiver: async (cgUid) => {
        const tokensSnap = await db.collection("users").doc(cgUid).collection("fcmTokens").get();
        return tokensSnap.docs
          .map((tDoc) => ({
            id: tDoc.id,
            token: String(tDoc.get("token") || ""),
          }))
          .filter((item) => item.token.length >= 20);
      },
      sendMulticast: async ({ tokens, notification, data: msgData }) => {
        const batchResp = await messaging.sendEachForMulticast({
          tokens,
          notification,
          data: msgData,
          android: {
            priority: "high",
            notification: {
              channelId: "careloop_caregiver_alerts",
              visibility: "private",
            },
          },
        });
        return batchResp.responses.map((resp) => ({
          success: resp.success,
          errorCode: resp.error?.code,
        }));
      },
      deleteStaleToken: async (cgUid, tokenId) => {
        await db.collection("users").doc(cgUid).collection("fcmTokens").doc(tokenId).delete();
      },
      markNotified: async (meta) => {
        await freshSnap.ref.update({
          notifiedCaregiversAt: FieldValue.serverTimestamp(),
          deliveryStatus: meta?.deliveryStatus || "sent",
          ...(meta?.deliveryByCaregiver ? { deliveryByCaregiver: meta.deliveryByCaregiver } : {}),
          ...(meta?.deliveryErrors ? { deliveryErrors: meta.deliveryErrors } : {}),
          updatedAt: FieldValue.serverTimestamp(),
        });
      },
      recordRetryFailure: async (attemptCount, errorMessage, meta) => {
        await freshSnap.ref.update({
          fcmAttemptCount: attemptCount,
          fcmLastError: errorMessage.slice(0, 300),
          ...(meta?.deliveryStatus ? { deliveryStatus: meta.deliveryStatus } : {}),
          ...(meta?.deliveryByCaregiver ? { deliveryByCaregiver: meta.deliveryByCaregiver } : {}),
          ...(meta?.deliveryErrors ? { deliveryErrors: meta.deliveryErrors } : {}),
          updatedAt: FieldValue.serverTimestamp(),
        });
      },
      recordNoTokens: async (meta) => {
        await freshSnap.ref.update({
          deliveryStatus: meta.deliveryStatus,
          deliveryByCaregiver: meta.deliveryByCaregiver,
          deliveryErrors: meta.deliveryErrors,
          updatedAt: FieldValue.serverTimestamp(),
        });
      },
    });
  }
);

/**
 * Automatically acknowledges matching overdue escalation alerts whenever a patient or authorized
 * caregiver confirms (taken/skipped) a dose log—even if updated from another device or offline sync.
 */
export const onDoseLogWritten = onDocumentWritten(
  {
    document: "patientProfiles/{patientId}/doseLogs/{logId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const afterSnap = event.data?.after;
    if (!afterSnap || !afterSnap.exists) return;
    const afterData = afterSnap.data();
    const { patientId, logId } = event.params;
    await writeActivity("doseLog", patientId, logId, event.id, event.data?.before?.data(), afterData);

    await autoAcknowledgeAlertsForDoseLog({
      logId,
      afterData,
      acknowledgeAlertIfOpen: async (alertId, actorUid) => {
        const alertRef = db
          .collection("patientProfiles")
          .doc(patientId)
          .collection("caregiverAlerts")
          .doc(alertId);
        const alertSnap = await alertRef.get();
        if (alertSnap.exists && alertSnap.get("acknowledged") !== true) {
          await alertRef.update({
            acknowledged: true,
            acknowledgedAt: FieldValue.serverTimestamp(),
            acknowledgedByUid: actorUid,
            updatedAt: FieldValue.serverTimestamp(),
          });
          return true;
        }
        return false;
      },
    });
  }
);

/**
 * Stok belgesini uzlaştırır: stockQuantity [0, 10000] içinde, parti listesi geçerli (kimlik, miktar,
 * en fazla 16 parti) ve parti toplamı = stok. Yalnız değişiklik gerekiyorsa yazar (tetik döngüsü oluşmaz).
 */
export const onMedicationStockWritten = onDocumentWritten(
  {
    document: "patientProfiles/{patientId}/medications/{medId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const afterSnap = event.data?.after;
    if (!afterSnap || !afterSnap.exists) return;
    // Olay verisi eski olabilir (tekrarlanan / sırası değişen olaylar): güncel belge işlem içinde
    // yeniden okunur ve düzeltme yalnız o anki içerikten hesaplanır; daha yeni bir stok yazımı ezilmez.
    await db.runTransaction(async (tx) => {
      const fresh = await tx.get(afterSnap.ref);
      if (!fresh.exists) return;
      const data = fresh.data();
      if (!data) return;
      const reconciliation = reconcileMedicationStockSnapshot({
        stockQuantity: data.stockQuantity,
        lots: data.lots,
      });
      if (!reconciliation.needsUpdate) return;
      tx.update(afterSnap.ref, {
        stockQuantity: reconciliation.clampedStock,
        ...(reconciliation.lotsChanged && reconciliation.lots ? { lots: reconciliation.lots } : {}),
        updatedAt: FieldValue.serverTimestamp(),
      });
    });
  }
);

/**
 * Scheduled overdue check (runs every 15 minutes): detects unconfirmed scheduled doses
 * in the patient owner's local IANA timezone even when the patient's phone is offline/dozing,
 * marks overdue logs as not_confirmed, and creates idempotent caregiver alerts.
 */
export const checkOverdueDosesScheduled = onSchedule(
  {
    schedule: "every 15 minutes",
    timeZone: "UTC",
  },
  async () => {
    const now = Date.now();
    const medsSnap = await db
      .collectionGroup("medications")
      .where("active", "==", true)
      .where("reminderEnabled", "==", true)
      .get();

    const patientCache = new Map<string, FirebaseFirestore.DocumentData | null>();
    const timezoneCache = new Map<string, string>();

    for (const medDoc of medsSnap.docs) {
      const med = medDoc.data();
      if (med.archived === true) continue;
      const patientId = String(med.patientId || "");
      if (!patientId) continue;

      let patient = patientCache.get(patientId);
      if (patient === undefined) {
        const patientSnap = await db.collection("patientProfiles").doc(patientId).get();
        patient = patientSnap.exists ? patientSnap.data() ?? null : null;
        patientCache.set(patientId, patient);
      }
      if (!patient) continue;

      const caregivers: string[] = Array.isArray(patient.caregiverUids) ? patient.caregiverUids : [];
      if (caregivers.length === 0) continue;

      const ownerUid = String(patient.ownerUid || "");
      let ownerTimeZone = timezoneCache.get(ownerUid);
      if (ownerTimeZone === undefined) {
        if (ownerUid) {
          const userSnap = await db.collection("users").doc(ownerUid).get();
          ownerTimeZone = resolveValidTimeZone(
            userSnap.exists ? String(userSnap.get("timezone") || "") : undefined
          );
        } else {
          ownerTimeZone = "UTC";
        }
        timezoneCache.set(ownerUid, ownerTimeZone);
      }

      const times: string[] = Array.isArray(med.scheduledTimes) ? med.scheduledTimes : [];
      const candidateDateKeys = getOverdueCandidateDateKeys(now, ownerTimeZone);
      for (const targetDateKey of candidateDateKeys) {
        for (const timeStr of times) {
          const medScheduleInput = {
            active: med.active,
            archived: med.archived === true,
            reminderEnabled: med.reminderEnabled,
            frequencyType: med.frequencyType,
            daysOfWeek: Array.isArray(med.daysOfWeek) ? med.daysOfWeek : undefined,
            startDate: typeof med.startDate === "string" ? med.startDate : undefined,
            endDate: typeof med.endDate === "string" ? med.endDate : undefined,
            escalationMinutes: typeof med.escalationMinutes === "number" ? med.escalationMinutes : undefined,
          };
          const prelim = evaluateScheduledDoseOverdue({
            medId: medDoc.id,
            med: medScheduleInput,
            timeStr: String(timeStr),
            timeZone: ownerTimeZone,
            nowMs: now,
            targetDateKey,
          });
          if (!prelim.overdue) continue;

          const patientRef = db.collection("patientProfiles").doc(patientId);
          const logRef = patientRef.collection("doseLogs").doc(prelim.logId);
          const alertRef = patientRef.collection("caregiverAlerts").doc(prelim.alertId);

          // Atomic transaction prevents concurrent client 'taken'/'skipped' confirmation from being overwritten
          await db.runTransaction(async (tx) => {
            const logSnap = await tx.get(logRef);
            const alertSnap = await tx.get(alertRef);

            const finalEval = evaluateScheduledDoseOverdue({
              medId: medDoc.id,
              med: medScheduleInput,
              timeStr: String(timeStr),
              timeZone: ownerTimeZone,
              nowMs: now,
              targetDateKey,
              existingLog: logSnap.exists
                ? {
                    status: logSnap.get("status"),
                    snoozeUntilEpochMs: Number(logSnap.get("snoozeUntilEpochMs") || 0),
                  }
                : undefined,
            });
            if (!finalEval.overdue) return;

            const existingStatus = logSnap.exists ? logSnap.get("status") : undefined;
            if (!logSnap.exists || existingStatus === "upcoming" || existingStatus === "snoozed") {
              const baseFields = buildSchedulerOverdueDoseLogFields({
                patientId,
                ownerUid,
                authorizedUids: patient.authorizedUids,
                medId: medDoc.id,
                medName: med.name,
                medDosage: med.dosage,
                dateKey: finalEval.dateKey,
                timeStr: String(timeStr),
                scheduledMs: finalEval.scheduledMs,
              });
              tx.set(
                logRef,
                {
                  ...baseFields,
                  scheduledAt: Timestamp.fromMillis(finalEval.scheduledMs),
                  updatedAt: FieldValue.serverTimestamp(),
                  ...(logSnap.exists ? {} : { createdAt: FieldValue.serverTimestamp() }),
                },
                { merge: true }
              );
            }

            if (!alertSnap.exists && med.notifyCaregiverOnMiss !== false) {
              tx.set(alertRef, {
                patientId,
                patientName: String(patient.fullName || "Family member").slice(0, 80),
                ownerUid,
                authorizedUids: Array.isArray(patient.authorizedUids) ? patient.authorizedUids : [ownerUid],
                alertType: "dose_not_confirmed",
                referenceId: medDoc.id,
                title: `${String(patient.fullName || "Member")}: ${String(med.name || "Medication")} (${timeStr})`.slice(0, 140),
                detail: "Scheduled dose not confirmed on time.",
                acknowledged: false,
                createdAt: FieldValue.serverTimestamp(),
                updatedAt: FieldValue.serverTimestamp(),
              });
            }
          });
        }
      }
    }
  }
);

/**
 * Guarantees server-side stripping of revoked caregiver UIDs across patientProfiles,
 * emergencyCard, and all 7 subcollections in chunks of 400.
 */
export const onCaregiverLinkRevoked = onDocumentUpdated(
  {
    document: "caregiverLinks/{linkId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const beforeStatus = event.data?.before.get("status");
    const afterStatus = event.data?.after.get("status");
    if (beforeStatus === "revoked" || afterStatus !== "revoked") return;

    const patientId = event.data?.after.get("patientId");
    const caregiverUid = event.data?.after.get("caregiverUid");
    if (!patientId || !caregiverUid) return;

    const patientRef = db.collection("patientProfiles").doc(patientId);
    await patientRef.update({
      caregiverUids: FieldValue.arrayRemove(caregiverUid),
      authorizedUids: FieldValue.arrayRemove(caregiverUid),
      updatedAt: FieldValue.serverTimestamp(),
    });

    const cardRef = patientRef.collection("emergencyCard").doc("primary");
    const cardSnap = await cardRef.get();
    if (cardSnap.exists) {
      await cardRef.update({
        sharedWithUids: FieldValue.arrayRemove(caregiverUid),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    await stripUidFromPatient(patientRef, caregiverUid, false);
  }
);

/**
 * Grants a one-time 7-day trial strictly on the server (trialConsumed lock).
 */
export const startServerTrial = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }

  const userRef = db.collection("users").doc(uid);
  const nowMs = Date.now();
  return db.runTransaction(async (tx) => {
    const snap = await tx.get(userRef);
    const data = snap.exists ? snap.data() : undefined;
    const trialEndsTs = data?.trialEndsAt as Timestamp | undefined;
    const subExpTs = data?.subscriptionExpiresAt as Timestamp | undefined;
    const result = evaluateServerTrialGrant(
      {
        subscriptionTier: data?.subscriptionTier,
        isPremium: data?.isPremium,
        subscriptionStatus: data?.subscriptionStatus,
        trialConsumed: data?.trialConsumed,
        trialEndsAtMs: trialEndsTs?.toMillis(),
        subscriptionExpiresAtMs: subExpTs?.toMillis(),
      },
      nowMs
    );

    if (!result.allowed) {
      throw new HttpsError("failed-precondition", result.reason);
    }

    tx.set(
      userRef,
      {
        subscriptionTier: result.update.subscriptionTier,
        isPremium: result.update.isPremium,
        subscriptionStatus: result.update.subscriptionStatus,
        subscriptionPlatform: result.update.subscriptionPlatform,
        trialConsumed: true,
        trialStartedAt: Timestamp.fromMillis(result.update.trialStartedAtMs),
        trialEndsAt: Timestamp.fromMillis(result.update.trialEndsAtMs),
        entitlementUpdatedAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    return { status: "trial", trialEndsAtMs: result.update.trialEndsAtMs };
  });
});

/**
 * Server-side Google Play / Apple App Store receipt verification endpoint.
 * Refuses unconfigured credentials instead of faking premium status.
 */
export const verifySubscriptionPurchase = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }

  const platform = request.data?.platform;
  const productId = String(request.data?.productId || "");
  const purchaseToken = String(request.data?.purchaseToken || "");
  if (platform !== "google_play" && platform !== "apple_app_store") {
    throw new HttpsError("invalid-argument", "Unsupported subscription platform.");
  }

  const verifier = platform === "google_play" ? new GooglePlayBillingVerifier() : new AppleAppStoreVerifier();
  try {
    const verified = await verifier.verify({
      uid,
      platform,
      productId,
      purchaseToken,
      packageName: request.data?.packageName ? String(request.data.packageName) : undefined,
    });
    const nowMs = Date.now();
    const mapped = mapVerifiedSubscriptionToUserUpdate(platform, verified, nowMs);

    // Bir Apple aboneliği yalnızca bir CareLoop hesabına bağlanır (ilk doğrulayan hesap).
    if (platform === "apple_app_store" && verified.originalTransactionId) {
      const bindRef = db.collection("appleSubscriptions").doc(verified.originalTransactionId);
      const boundUid = await db.runTransaction(async (tx) => {
        const snap = await tx.get(bindRef);
        const owner = snap.exists ? String(snap.get("uid") || "") : "";
        if (owner && owner !== uid) return owner;
        tx.set(bindRef, {
          uid,
          productId,
          expiresAtMs: mapped.subscriptionExpiresAtMs,
          updatedAt: FieldValue.serverTimestamp(),
        }, { merge: true });
        return uid;
      });
      if (boundUid !== uid) {
        throw new Error("APPLE_SUBSCRIPTION_LINKED_TO_ANOTHER_ACCOUNT");
      }
    }

    await db.collection("users").doc(uid).set(
      {
        subscriptionTier: mapped.subscriptionTier,
        isPremium: mapped.isPremium,
        subscriptionStatus: mapped.subscriptionStatus,
        subscriptionPlatform: mapped.subscriptionPlatform,
        subscriptionExpiresAt: Timestamp.fromMillis(mapped.subscriptionExpiresAtMs),
        entitlementUpdatedAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    return {
      isPremium: mapped.isPremium,
      subscriptionStatus: mapped.subscriptionStatus,
      subscriptionExpiresAtMs: mapped.subscriptionExpiresAtMs,
    };
  } catch (err) {
    const msg = err instanceof Error ? err.message : "VERIFICATION_FAILED";
    throw new HttpsError("failed-precondition", msg);
  }
});

/**
 * Completes server-side account deletion & GDPR/KVKK cleanup if a client could not finish all batches before sign-out.
 */
export const processAccountDeletionRequest = onDocumentCreated(
  {
    document: "deletionRequests/{uid}",
    database: DATABASE_ID,
    retry: true,
  },
  async (event) => {
    const uid = event.params.uid;
    const reqRef = event.data?.ref;
    if (!reqRef) return;

    const freshReqSnap = await reqRef.get();
    if (!freshReqSnap.exists) return;

    const userDocRef = db.collection("users").doc(uid);

    await executeAccountDeletionCleanup({
      uid,
      currentRequest: freshReqSnap.data(),
      markProcessing: async (attemptCount) => {
        await reqRef.update({
          status: "processing",
          attemptCount,
          lastAttemptAt: FieldValue.serverTimestamp(),
        });
      },
      cleanupFirestoreResources: async () => {
        // Clean up any remaining owned patientProfiles + subcollections
        const ownedPatients = await db.collection("patientProfiles").where("ownerUid", "==", uid).get();
        for (const patDoc of ownedPatients.docs) {
          for (const sub of [...SUBCOLLECTIONS, "emergencyCard"]) {
            const subSnap = await patDoc.ref.collection(sub).get();
            for (let i = 0; i < subSnap.docs.length; i += 400) {
              const b = db.batch();
              subSnap.docs.slice(i, i + 400).forEach((d) => b.delete(d.ref));
              await b.commit();
            }
          }
          await patDoc.ref.delete();
        }

        // Clean up caregiver links, orphan UID references on linked patients, invitations, and family spaces
        const ownerLinks = await db.collection("caregiverLinks").where("patientOwnerUid", "==", uid).get();
        const asCaregiverLinks = await db.collection("caregiverLinks").where("caregiverUid", "==", uid).get();
        const linkedPatientIds = Array.from(
          new Set(
            asCaregiverLinks.docs
              .map((d) => String(d.get("patientId") || ""))
              .filter((id) => id.length > 0)
          )
        );
        for (const linkedPatientId of linkedPatientIds) {
          const patRef = db.collection("patientProfiles").doc(linkedPatientId);
          const patSnap = await patRef.get();
          if (patSnap.exists) {
            await patRef.update({
              caregiverUids: FieldValue.arrayRemove(uid),
              authorizedUids: FieldValue.arrayRemove(uid),
              updatedAt: FieldValue.serverTimestamp(),
            });
            const cardRef = patRef.collection("emergencyCard").doc("primary");
            const cardSnap = await cardRef.get();
            if (cardSnap.exists) {
              await cardRef.update({
                sharedWithUids: FieldValue.arrayRemove(uid),
                updatedAt: FieldValue.serverTimestamp(),
              });
            }
            await stripUidFromPatient(patRef, uid, true);
          }
        }
        const sentInvites = await db.collection("invitations").where("inviterUid", "==", uid).get();
        const miscRefs = [
          ...ownerLinks.docs.map((d) => d.ref),
          ...asCaregiverLinks.docs.map((d) => d.ref),
          ...sentInvites.docs.map((d) => d.ref),
        ];
        for (let i = 0; i < miscRefs.length; i += 400) {
          const b = db.batch();
          miscRefs.slice(i, i + 400).forEach((ref) => b.delete(ref));
          await b.commit();
        }

        const memberSpaces = await db.collection("familySpaces").where("memberUids", "array-contains", uid).get();
        for (const sp of memberSpaces.docs) {
          if (sp.get("ownerUid") === uid) {
            await sp.ref.delete();
          } else {
            await sp.ref.update({
              memberUids: FieldValue.arrayRemove(uid),
              updatedAt: FieldValue.serverTimestamp(),
            });
          }
        }

        // Delete FCM tokens
        const tokens = await userDocRef.collection("fcmTokens").get();
        for (let i = 0; i < tokens.docs.length; i += 400) {
          const b = db.batch();
          tokens.docs.slice(i, i + 400).forEach((d) => b.delete(d.ref));
          await b.commit();
        }
      },
      deleteUserProfileDoc: async () => {
        await userDocRef.delete();
      },
      verifyUserProfileDeleted: async () => {
        const snap = await userDocRef.get();
        return !snap.exists;
      },
      deleteAuthUser: async () => {
        await getAuth().deleteUser(uid);
      },
      verifyAuthUserDeleted: async () => {
        try {
          await getAuth().getUser(uid);
          return false;
        } catch (err) {
          if (isAuthUserNotFoundError(err)) {
            return true;
          }
          throw err;
        }
      },
      markCompleted: async () => {
        await reqRef.update({
          status: "completed",
          completedAt: FieldValue.serverTimestamp(),
        });
      },
      markFailed: async ({ errorCode, errorMessage, attemptCount, retryable }) => {
        await reqRef.update({
          status: "failed",
          errorCode,
          errorMessage,
          attemptCount,
          retryable,
          failedAt: FieldValue.serverTimestamp(),
        });
      },
    });
  }
);

export const onStockHistoryActivity = onDocumentWritten(
  { document: "patientProfiles/{patientId}/stockHistory/{entryId}", database: DATABASE_ID },
  async (event) => {
    await writeActivity("stockHistory", event.params.patientId, event.params.entryId, event.id,
      event.data?.before?.data(), event.data?.after?.data());
  }
);

export const onVitalActivity = onDocumentCreated(
  { document: "patientProfiles/{patientId}/vitalMeasurements/{vitalId}", database: DATABASE_ID },
  async (event) => {
    await writeActivity("vital", event.params.patientId, event.params.vitalId, event.id, undefined, event.data?.data());
  }
);

export const onAppointmentActivity = onDocumentWritten(
  { document: "patientProfiles/{patientId}/appointments/{apptId}", database: DATABASE_ID },
  async (event) => {
    await writeActivity("appointment", event.params.patientId, event.params.apptId, event.id,
      event.data?.before?.data(), event.data?.after?.data());
  }
);
