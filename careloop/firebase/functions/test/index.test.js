const { test } = require("node:test");
const assert = require("node:assert/strict");
const core = require("../lib/careloopCore.js");

test("shouldNotifyCaregiver strictly filters active links with canReceiveAlerts != false", () => {
  assert.equal(core.shouldNotifyCaregiver({ status: "active", caregiverUid: "cg_1", canReceiveAlerts: true }), true);
  assert.equal(core.shouldNotifyCaregiver({ status: "active", caregiverUid: "cg_1" }), true);
  assert.equal(core.shouldNotifyCaregiver({ status: "active", caregiverUid: "cg_1", canReceiveAlerts: false }), false);
  assert.equal(core.shouldNotifyCaregiver({ status: "revoked", caregiverUid: "cg_1", canReceiveAlerts: true }), false);
  assert.equal(core.shouldNotifyCaregiver({ status: "active", caregiverUid: "", canReceiveAlerts: true }), false);
});

test("buildMinimalPhiPushPayload omits medication dosages and health metrics", () => {
  const payload = core.buildMinimalPhiPushPayload({
    patientName: "Mehmet Yilmaz",
    alertType: "dose_not_confirmed",
    patientId: "pat_1",
    alertId: "alt_1",
  });
  assert.equal(payload.notification.title, "CareLoop Alert");
  assert.ok(payload.notification.body.includes("Mehmet Yilmaz"));
  assert.ok(!payload.notification.body.includes("Warfarin"));
  assert.ok(!payload.notification.body.includes("mg"));
  assert.equal(payload.data.patientId, "pat_1");
});

test("isStaleFcmTokenError identifies expired or invalid FCM registration tokens", () => {
  assert.equal(core.isStaleFcmTokenError("messaging/registration-token-not-registered"), true);
  assert.equal(core.isStaleFcmTokenError("messaging/invalid-registration-token"), true);
  assert.equal(core.isStaleFcmTokenError("messaging/internal-error"), false);
});

test("evaluateServerTrialGrant enforces single-use 7-day trial and blocks repeats", () => {
  const nowMs = 1_750_000_000_000;
  const first = core.evaluateServerTrialGrant({ trialConsumed: false, isPremium: false }, nowMs);
  assert.equal(first.allowed, true);
  assert.equal(first.update.subscriptionTier, "trial");
  assert.equal(first.update.trialConsumed, true);
  assert.equal(first.update.trialEndsAtMs, nowMs + core.SEVEN_DAYS_MS);

  const repeat = core.evaluateServerTrialGrant({ trialConsumed: true, isPremium: false }, nowMs + 1000);
  assert.equal(repeat.allowed, false);
  assert.equal(repeat.reason, "TRIAL_ALREADY_CONSUMED");
});

test("mapVerifiedSubscriptionToUserUpdate handles active, canceled, and expired store receipts", () => {
  const nowMs = 1_750_000_000_000;
  const active = core.mapVerifiedSubscriptionToUserUpdate(
    "google_play",
    {
      valid: true,
      status: "active",
      tier: "premium",
      isPremium: true,
      expiresAtMs: nowMs + 86_400_000,
      autoRenewing: true,
    },
    nowMs
  );
  assert.equal(active.isPremium, true);
  assert.equal(active.subscriptionTier, "premium");
  assert.equal(active.subscriptionPlatform, "google_play");

  const expired = core.mapVerifiedSubscriptionToUserUpdate(
    "apple_app_store",
    {
      valid: true,
      status: "active",
      tier: "premium",
      isPremium: true,
      expiresAtMs: nowMs - 1000,
      autoRenewing: false,
    },
    nowMs
  );
  assert.equal(expired.isPremium, false);
  assert.equal(expired.subscriptionTier, "free");
  assert.equal(expired.subscriptionStatus, "expired");
});

test("GooglePlayBillingVerifier and AppleAppStoreVerifier reject unconfigured credentials instead of mocking success", async () => {
  const gp = new core.GooglePlayBillingVerifier();
  await assert.rejects(
    () => gp.verify({ uid: "u1", platform: "google_play", productId: "plus_mo", purchaseToken: "tok_1234567890" }),
    /PLAY_BILLING_NOT_CONFIGURED|GOOGLE_PLAY_API_CREDENTIALS_REQUIRED/
  );
  const apple = new core.AppleAppStoreVerifier();
  await assert.rejects(
    () => apple.verify({ uid: "u1", platform: "apple_app_store", productId: "plus_mo", purchaseToken: "tok_1234567890" }),
    /INVALID_APP_STORE_TRANSACTION/
  );
  // İmzası Apple'a ait olmayan JWS de kabul edilmez (ağ yoksa kök sertifika hatası, varsa imza hatası)
  await assert.rejects(
    () => apple.verify({ uid: "u1", platform: "apple_app_store", productId: "plus_mo", purchaseToken: "eyJhbGciOiJFUzI1NiJ9.e30.c2ln" }),
    /APPLE_/
  );
});

test("zonedWallTimeToUtcMs handles UTC offsets and America/New_York spring-forward DST", () => {
  // Europe/Istanbul is UTC+3 year-round: 09:00 local == 06:00 UTC
  const istanbulMs = core.zonedWallTimeToUtcMs("2026-12-09", 9, 0, "Europe/Istanbul");
  assert.equal(istanbulMs, Date.UTC(2026, 11, 9, 6, 0, 0));

  // America/New_York: 2026-03-07 09:00 is EST (UTC-5 -> 14:00 UTC)
  const nyBeforeDst = core.zonedWallTimeToUtcMs("2026-03-07", 9, 0, "America/New_York");
  assert.equal(nyBeforeDst, Date.UTC(2026, 2, 7, 14, 0, 0));

  // 2026-03-08 09:00 is EDT (UTC-4 -> 13:00 UTC after spring-forward at 02:00)
  const nyAfterDst = core.zonedWallTimeToUtcMs("2026-03-08", 9, 0, "America/New_York");
  assert.equal(nyAfterDst, Date.UTC(2026, 2, 8, 13, 0, 0));
});

test("evaluateScheduledDoseOverdue handles confirmed, overdue, snoozed, weekly, and timezone boundaries", () => {
  const dailyMed = {
    active: true,
    reminderEnabled: true,
    frequencyType: "daily",
    daysOfWeek: [1, 2, 3, 4, 5, 6, 7],
    startDate: "2026-12-01",
    escalationMinutes: 30,
  };

  // Patient in Europe/Istanbul (UTC+3), dose at 09:00 local (06:00 UTC), escalation 30m -> 06:30 UTC
  const at0615Utc = Date.UTC(2026, 11, 9, 6, 15, 0);
  const notYet = core.evaluateScheduledDoseOverdue({
    medId: "m1",
    med: dailyMed,
    timeStr: "09:00",
    timeZone: "Europe/Istanbul",
    nowMs: at0615Utc,
  });
  assert.equal(notYet.overdue, false);
  assert.equal(notYet.reason, "NOT_YET_OVERDUE");
  assert.equal(notYet.dateKey, "2026-12-09");

  const at0635Utc = Date.UTC(2026, 11, 9, 6, 35, 0);
  const unconfirmed = core.evaluateScheduledDoseOverdue({
    medId: "m1",
    med: dailyMed,
    timeStr: "09:00",
    timeZone: "Europe/Istanbul",
    nowMs: at0635Utc,
  });
  assert.equal(unconfirmed.overdue, true);
  assert.equal(unconfirmed.logId, "m1_2026-12-09_0900");
  assert.equal(unconfirmed.alertId, "esc_m1_2026-12-09_0900");

  // Confirmed taken or skipped -> never triggers caregiver alert
  assert.equal(
    core.evaluateScheduledDoseOverdue({
      medId: "m1",
      med: dailyMed,
      timeStr: "09:00",
      timeZone: "Europe/Istanbul",
      nowMs: at0635Utc,
      existingLog: { status: "taken" },
    }).overdue,
    false
  );
  assert.equal(
    core.evaluateScheduledDoseOverdue({
      medId: "m1",
      med: dailyMed,
      timeStr: "09:00",
      timeZone: "Europe/Istanbul",
      nowMs: at0635Utc,
      existingLog: { status: "skipped" },
    }).overdue,
    false
  );

  // Active snooze suppresses alert until snooze expires
  assert.equal(
    core.evaluateScheduledDoseOverdue({
      medId: "m1",
      med: dailyMed,
      timeStr: "09:00",
      timeZone: "Europe/Istanbul",
      nowMs: at0635Utc,
      existingLog: { status: "snoozed", snoozeUntilEpochMs: at0635Utc + 60_000 },
    }).overdue,
    false
  );
  assert.equal(
    core.evaluateScheduledDoseOverdue({
      medId: "m1",
      med: dailyMed,
      timeStr: "09:00",
      timeZone: "Europe/Istanbul",
      nowMs: at0635Utc,
      existingLog: { status: "snoozed", snoozeUntilEpochMs: at0635Utc - 1000 },
    }).overdue,
    true
  );

  // Weekly Wednesday-only medication skips Tuesday even after escalation window
  // 2026-12-08 is Tuesday (ISO 2)
  assert.equal(
    core.evaluateScheduledDoseOverdue({
      medId: "m2",
      med: { ...dailyMed, frequencyType: "weekly", daysOfWeek: [3, 5] },
      timeStr: "09:00",
      timeZone: "UTC",
      nowMs: Date.UTC(2026, 11, 8, 12, 0, 0),
    }).reason,
    "DAY_NOT_SCHEDULED"
  );
});

test("shouldAutoAcknowledgeAlertOnDoseWrite auto-acknowledges on taken/skipped only", () => {
  assert.equal(core.shouldAutoAcknowledgeAlertOnDoseWrite("taken"), true);
  assert.equal(core.shouldAutoAcknowledgeAlertOnDoseWrite("skipped"), true);
  assert.equal(core.shouldAutoAcknowledgeAlertOnDoseWrite("snoozed"), false);
  assert.equal(core.shouldAutoAcknowledgeAlertOnDoseWrite("not_confirmed"), false);
});

test("evaluateFcmSendOutcome separates stale token cleanup from retryable transient errors", () => {
  const transientOnly = core.evaluateFcmSendOutcome([
    { success: false, errorCode: "messaging/internal-error" },
  ]);
  assert.equal(transientOnly.shouldMarkNotified, false);
  assert.equal(transientOnly.transientFailureCount, 1);

  const mixedWithSuccessAndStale = core.evaluateFcmSendOutcome([
    { success: true },
    { success: false, errorCode: "messaging/registration-token-not-registered" },
    { success: false, errorCode: "messaging/internal-error" },
  ]);
  assert.equal(mixedWithSuccessAndStale.shouldMarkNotified, true);
  assert.deepEqual(mixedWithSuccessAndStale.staleIndices, [1]);
});

test("scheduler doseLog payload satisfies required rules fields and resolves actorUid", () => {
  const payload = core.buildSchedulerOverdueDoseLogFields({
    patientId: "pat_1",
    ownerUid: "own_1",
    authorizedUids: ["cg_1"],
    medId: "med_1",
    medName: "Norvasc",
    medDosage: "5 mg",
    dateKey: "2026-12-09",
    timeStr: "09:00",
    scheduledMs: 1_765_260_000_000,
  });
  assert.equal(payload.dosage, "5 mg");
  assert.equal(payload.scheduledEpochMs, 1_765_260_000_000);
  assert.equal(payload.actorUid, "system_scheduler");
  assert.ok(payload.authorizedUids.includes("own_1"));
  assert.equal(core.resolveDoseActorUid({ actorUid: "user_1" }), "user_1");
  assert.equal(core.resolveDoseActorUid({ recordedByUid: "legacy_1" }), "legacy_1");
});

test("executeAccountDeletionCleanup fails safely without completed when users/{uid} delete fails", async () => {
  const statuses = [];
  let failureInfo = null;
  let completedCalled = false;
  let authDeleteCalled = false;

  await assert.rejects(
    () =>
      core.executeAccountDeletionCleanup({
        uid: "u_del_1",
        currentRequest: { status: "requested", attemptCount: 0 },
        markProcessing: async (attemptCount) => {
          statuses.push(`processing:${attemptCount}`);
        },
        cleanupFirestoreResources: async () => {},
        deleteUserProfileDoc: async () => {
          throw Object.assign(new Error("Firestore unavailable"), { code: "unavailable" });
        },
        verifyUserProfileDeleted: async () => false,
        deleteAuthUser: async () => {
          authDeleteCalled = true;
        },
        verifyAuthUserDeleted: async () => false,
        markCompleted: async () => {
          completedCalled = true;
          statuses.push("completed");
        },
        markFailed: async (info) => {
          failureInfo = info;
          statuses.push(`failed:${info.errorCode}`);
        },
      }),
    /Firestore unavailable/
  );

  assert.equal(completedCalled, false);
  assert.equal(authDeleteCalled, false);
  assert.deepEqual(statuses, ["processing:1", "failed:unavailable"]);
  assert.equal(failureInfo.retryable, true);
  assert.equal(failureInfo.attemptCount, 1);
});

test("executeAccountDeletionCleanup fails safely on non-user-not-found Firebase Auth errors", async () => {
  const statuses = [];
  let failureInfo = null;
  let completedCalled = false;

  await assert.rejects(
    () =>
      core.executeAccountDeletionCleanup({
        uid: "u_del_2",
        currentRequest: { status: "requested", attemptCount: 1 },
        markProcessing: async (attemptCount) => {
          statuses.push(`processing:${attemptCount}`);
        },
        cleanupFirestoreResources: async () => {},
        deleteUserProfileDoc: async () => {},
        verifyUserProfileDeleted: async () => true,
        deleteAuthUser: async () => {
          throw Object.assign(new Error("Auth backend timeout"), { code: "auth/internal-error" });
        },
        verifyAuthUserDeleted: async () => false,
        markCompleted: async () => {
          completedCalled = true;
        },
        markFailed: async (info) => {
          failureInfo = info;
          statuses.push(`failed:${info.errorCode}`);
        },
      }),
    /Auth backend timeout/
  );

  assert.equal(completedCalled, false);
  assert.equal(failureInfo.errorCode, "auth/internal-error");
  assert.equal(failureInfo.attemptCount, 2);
  assert.equal(failureInfo.retryable, true);
});

test("executeAccountDeletionCleanup treats auth/user-not-found as already deleted only when profile & auth are confirmed absent", async () => {
  let completedCalled = false;
  let failedCalled = false;

  const res = await core.executeAccountDeletionCleanup({
    uid: "u_del_3",
    currentRequest: { status: "requested", attemptCount: 0 },
    markProcessing: async () => {},
    cleanupFirestoreResources: async () => {},
    deleteUserProfileDoc: async () => {},
    verifyUserProfileDeleted: async () => true,
    deleteAuthUser: async () => {
      throw Object.assign(new Error("User missing"), { code: "auth/user-not-found" });
    },
    verifyAuthUserDeleted: async () => true,
    markCompleted: async () => {
      completedCalled = true;
    },
    markFailed: async () => {
      failedCalled = true;
    },
  });

  assert.equal(res.outcome, "completed");
  assert.equal(completedCalled, true);
  assert.equal(failedCalled, false);

  // Even if deleteUser did not throw, verification failure blocks completed!
  let blockedCompleted = false;
  let verificationFailure = null;
  await assert.rejects(
    () =>
      core.executeAccountDeletionCleanup({
        uid: "u_del_still_exists",
        currentRequest: { status: "requested", attemptCount: 0 },
        markProcessing: async () => {},
        cleanupFirestoreResources: async () => {},
        deleteUserProfileDoc: async () => {},
        verifyUserProfileDeleted: async () => false,
        deleteAuthUser: async () => {},
        verifyAuthUserDeleted: async () => true,
        markCompleted: async () => {
          blockedCompleted = true;
        },
        markFailed: async (info) => {
          verificationFailure = info;
        },
      }),
    /still exists/
  );
  assert.equal(blockedCompleted, false);
  assert.equal(verificationFailure.errorCode, "user-profile-not-deleted");
});

test("executeAccountDeletionCleanup stops infinite retries at MAX_DELETION_ATTEMPTS and skips completed", async () => {
  let failedInfo = null;
  const maxRes = await core.executeAccountDeletionCleanup({
    uid: "u_del_4",
    currentRequest: { status: "failed", attemptCount: core.MAX_DELETION_ATTEMPTS },
    markProcessing: async () => {
      throw new Error("should not run processing past max attempts");
    },
    cleanupFirestoreResources: async () => {},
    deleteUserProfileDoc: async () => {},
    verifyUserProfileDeleted: async () => true,
    deleteAuthUser: async () => {},
    verifyAuthUserDeleted: async () => true,
    markCompleted: async () => {},
    markFailed: async (info) => {
      failedInfo = info;
    },
  });
  assert.equal(maxRes.outcome, "max_attempts_exceeded");
  assert.equal(failedInfo.errorCode, "MAX_ATTEMPTS_EXCEEDED");
  assert.equal(failedInfo.retryable, false);

  let ran = false;
  const dupRes = await core.executeAccountDeletionCleanup({
    uid: "u_del_done",
    currentRequest: { status: "completed", attemptCount: 1 },
    markProcessing: async () => {
      ran = true;
    },
    cleanupFirestoreResources: async () => {},
    deleteUserProfileDoc: async () => {},
    verifyUserProfileDeleted: async () => true,
    deleteAuthUser: async () => {},
    verifyAuthUserDeleted: async () => true,
    markCompleted: async () => {},
    markFailed: async () => {},
  });
  assert.equal(dupRes.outcome, "already_completed");
  assert.equal(ran, false);
});

test("dispatchCaregiverAlertNotifications retries transient FCM failure, cleans stale tokens, and notifies only eligible caregivers", async () => {
  const fetchedFor = [];
  const deletedStale = [];
  let notifiedMarked = false;
  let retryRecorded = null;

  // Attempt 1: cg_eligible gets transient failure -> throws without marking notifiedCaregiversAt
  await assert.rejects(
    () =>
      core.dispatchCaregiverAlertNotifications({
        patientId: "pat_baba",
        alertId: "esc_med1_2026-12-09_0900",
        alertData: { patientName: "Mehmet", alertType: "dose_not_confirmed", fcmAttemptCount: 0 },
        patientExists: true,
        caregiverLinks: [
          { caregiverUid: "cg_eligible", status: "active", canReceiveAlerts: true },
          { caregiverUid: "cg_muted", status: "active", canReceiveAlerts: false },
          { caregiverUid: "cg_revoked", status: "revoked", canReceiveAlerts: true },
        ],
        fetchTokensForCaregiver: async (cgUid) => {
          fetchedFor.push(cgUid);
          return [{ id: "tok_1", token: "valid_token_string_1234567890" }];
        },
        sendMulticast: async () => [{ success: false, errorCode: "messaging/internal-error" }],
        deleteStaleToken: async () => {},
        markNotified: async () => {
          notifiedMarked = true;
        },
        recordRetryFailure: async (attemptCount, errorMessage) => {
          retryRecorded = { attemptCount, errorMessage };
        },
      }),
    /Transient FCM failure/
  );
  assert.deepEqual(fetchedFor, ["cg_eligible"]);
  assert.equal(notifiedMarked, false);
  assert.equal(retryRecorded.attemptCount, 1);

  // Attempt 2: second device succeeds while another token is stale -> cleans stale & marks notified
  const sendRes = await core.dispatchCaregiverAlertNotifications({
    patientId: "pat_baba",
    alertId: "esc_med1_2026-12-09_0900",
    alertData: { patientName: "Mehmet", alertType: "dose_not_confirmed", fcmAttemptCount: 1 },
    patientExists: true,
    caregiverLinks: [{ caregiverUid: "cg_eligible", status: "active", canReceiveAlerts: true }],
    fetchTokensForCaregiver: async () => [
      { id: "tok_stale", token: "stale_token_string_1234567890" },
      { id: "tok_live", token: "live_token_string_1234567890" },
    ],
    sendMulticast: async () => [
      { success: false, errorCode: "messaging/registration-token-not-registered" },
      { success: true },
    ],
    deleteStaleToken: async (cgUid, tokenId) => {
      deletedStale.push(`${cgUid}/${tokenId}`);
    },
    markNotified: async () => {
      notifiedMarked = true;
    },
    recordRetryFailure: async () => {},
  });
  assert.equal(sendRes.outcome, "sent");
  assert.equal(sendRes.successCount, 1);
  assert.equal(sendRes.staleTokensRemoved, 1);
  assert.deepEqual(deletedStale, ["cg_eligible/tok_stale"]);
  assert.equal(notifiedMarked, true);
});

test("autoAcknowledgeAlertsForDoseLog closes open escalation alert when dose is confirmed", async () => {
  const updated = [];
  const ackRes = await core.autoAcknowledgeAlertsForDoseLog({
    logId: "med1_2026-12-09_0900",
    afterData: {
      status: "taken",
      medicationId: "med1",
      dateKey: "2026-12-09",
      scheduledTime: "09:00",
      actorUid: "baba_uid",
    },
    acknowledgeAlertIfOpen: async (alertId, actorUid) => {
      updated.push({ alertId, actorUid });
      return true;
    },
  });
  assert.deepEqual(ackRes.acknowledgedAlertIds, ["esc_med1_2026-12-09_0900"]);
  assert.deepEqual(updated, [{ alertId: "esc_med1_2026-12-09_0900", actorUid: "baba_uid" }]);

  // Snooze does NOT auto-close open alert
  const snoozeRes = await core.autoAcknowledgeAlertsForDoseLog({
    logId: "med1_2026-12-09_0900",
    afterData: { status: "snoozed", actorUid: "baba_uid" },
    acknowledgeAlertIfOpen: async () => true,
  });
  assert.deepEqual(snoozeRes.acknowledgedAlertIds, []);
});

test("evaluateScheduledDoseOverdue catches previous-day midnight-crossing unconfirmed doses without reverting taken", () => {
  const dailyMed = {
    active: true,
    reminderEnabled: true,
    frequencyType: "daily",
    daysOfWeek: [1, 2, 3, 4, 5, 6, 7],
    startDate: "2026-12-01",
    escalationMinutes: 30,
  };
  // Now is 2026-12-10 00:25 UTC; dose was scheduled yesterday (2026-12-09) at 23:50 UTC (+35m elapsed)
  const nowMs = Date.UTC(2026, 11, 10, 0, 25, 0);
  const candidates = core.getOverdueCandidateDateKeys(nowMs, "UTC");
  assert.deepEqual(candidates, ["2026-12-09", "2026-12-10"]);

  const prevDayOverdue = core.evaluateScheduledDoseOverdue({
    medId: "med_mid",
    med: dailyMed,
    timeStr: "23:50",
    timeZone: "UTC",
    nowMs,
    targetDateKey: "2026-12-09",
  });
  assert.equal(prevDayOverdue.overdue, true);
  assert.equal(prevDayOverdue.dateKey, "2026-12-09");
  assert.equal(prevDayOverdue.logId, "med_mid_2026-12-09_2350");

  // Already confirmed on previous day -> never flagged overdue or overwritten
  const prevDayTaken = core.evaluateScheduledDoseOverdue({
    medId: "med_mid",
    med: dailyMed,
    timeStr: "23:50",
    timeZone: "UTC",
    nowMs,
    targetDateKey: "2026-12-09",
    existingLog: { status: "taken" },
  });
  assert.equal(prevDayTaken.overdue, false);
  assert.equal(prevDayTaken.reason, "ALREADY_CONFIRMED");
});

test("dispatchCaregiverAlertNotifications tracks caregivers independently, retries only failed targets, and refuses zero-token notified", async () => {
  const sentTokensOnAttempt1 = [];
  let retryMeta = null;
  let notifiedCount = 0;

  // Attempt 1: cg_1 succeeds, cg_2 fails transiently -> MUST NOT mark notified, records per-caregiver state
  await assert.rejects(
    () =>
      core.dispatchCaregiverAlertNotifications({
        patientId: "pat_1",
        alertId: "esc_1",
        alertData: { patientName: "Mehmet", alertType: "dose_not_confirmed", fcmAttemptCount: 0 },
        patientExists: true,
        caregiverLinks: [
          { caregiverUid: "cg_1", status: "active", canReceiveAlerts: true },
          { caregiverUid: "cg_2", status: "active", canReceiveAlerts: true },
        ],
        fetchTokensForCaregiver: async (uid) => [{ id: `t_${uid}`, token: `valid_fcm_token_for_${uid}_12345` }],
        sendMulticast: async ({ tokens }) => {
          sentTokensOnAttempt1.push(...tokens);
          if (tokens[0].includes("cg_1")) return [{ success: true }];
          return [{ success: false, errorCode: "messaging/internal-error" }];
        },
        deleteStaleToken: async () => {},
        markNotified: async () => {
          notifiedCount++;
        },
        recordRetryFailure: async (_attempt, _err, meta) => {
          retryMeta = meta;
        },
      }),
    /Transient FCM failure/
  );

  assert.equal(notifiedCount, 0);
  assert.equal(sentTokensOnAttempt1.length, 2);
  assert.equal(retryMeta.deliveryStatus, "partial_retry");
  assert.equal(retryMeta.deliveryByCaregiver.cg_1.status, "sent");
  assert.equal(retryMeta.deliveryByCaregiver.cg_2.status, "failed_transient");

  // Attempt 2: cg_1 already sent -> skipped; ONLY cg_2 is queried and retried
  const fetchedOnAttempt2 = [];
  const res2 = await core.dispatchCaregiverAlertNotifications({
    patientId: "pat_1",
    alertId: "esc_1",
    alertData: {
      patientName: "Mehmet",
      alertType: "dose_not_confirmed",
      fcmAttemptCount: 1,
      deliveryByCaregiver: retryMeta.deliveryByCaregiver,
    },
    patientExists: true,
    caregiverLinks: [
      { caregiverUid: "cg_1", status: "active", canReceiveAlerts: true },
      { caregiverUid: "cg_2", status: "active", canReceiveAlerts: true },
    ],
    fetchTokensForCaregiver: async (uid) => {
      fetchedOnAttempt2.push(uid);
      return [{ id: `t_${uid}`, token: `valid_fcm_token_for_${uid}_12345` }];
    },
    sendMulticast: async () => [{ success: true }],
    deleteStaleToken: async () => {},
    markNotified: async () => {
      notifiedCount++;
    },
    recordRetryFailure: async () => {},
  });
  assert.deepEqual(fetchedOnAttempt2, ["cg_2"]);
  assert.equal(res2.outcome, "sent");
  assert.equal(notifiedCount, 1);

  // Zero valid tokens anywhere -> NEVER marks notifiedCaregiversAt
  let noTokensMeta = null;
  let zeroTokenNotified = false;
  const zeroRes = await core.dispatchCaregiverAlertNotifications({
    patientId: "pat_1",
    alertId: "esc_2",
    alertData: { patientName: "Mehmet", alertType: "dose_not_confirmed" },
    patientExists: true,
    caregiverLinks: [{ caregiverUid: "cg_1", status: "active", canReceiveAlerts: true }],
    fetchTokensForCaregiver: async () => [],
    sendMulticast: async () => {
      throw new Error("should not call sendMulticast when no tokens exist");
    },
    deleteStaleToken: async () => {},
    markNotified: async () => {
      zeroTokenNotified = true;
    },
    recordRetryFailure: async () => {},
    recordNoTokens: async (meta) => {
      noTokensMeta = meta;
    },
  });
  assert.equal(zeroRes.outcome, "no_tokens");
  assert.equal(zeroTokenNotified, false);
  assert.equal(noTokensMeta.deliveryStatus, "no_valid_tokens");
});

test("getOverdueCandidateDateKeys handles DST spring-forward and fall-back transitions without skipping previous day", () => {
  // America/New_York spring-forward: 2026-03-08 00:30 EST -> previous calendar day must be 2026-03-07
  const springNow = Date.UTC(2026, 2, 8, 5, 30, 0);
  assert.deepEqual(
    core.getOverdueCandidateDateKeys(springNow, "America/New_York"),
    ["2026-03-07", "2026-03-08"]
  );

  // America/New_York fall-back: 2026-11-01 23:30 EST (25h day) -> previous calendar day must be 2026-10-31
  const fallBackNow = Date.UTC(2026, 10, 2, 4, 30, 0);
  assert.deepEqual(
    core.getOverdueCandidateDateKeys(fallBackNow, "America/New_York"),
    ["2026-10-31", "2026-11-01"]
  );
});

test("evaluateFcmSendOutcome refuses shouldMarkNotified when successCount is 0 and evaluateScheduledDoseOverdue skips archived meds", () => {
  const onlyStale = core.evaluateFcmSendOutcome([
    { success: false, errorCode: "messaging/registration-token-not-registered" },
  ]);
  assert.equal(onlyStale.successCount, 0);
  assert.equal(onlyStale.shouldMarkNotified, false);
  assert.deepEqual(onlyStale.staleIndices, [0]);

  const archivedEval = core.evaluateScheduledDoseOverdue({
    medId: "m_arc",
    med: {
      active: true,
      archived: true,
      reminderEnabled: true,
      frequencyType: "daily",
      daysOfWeek: [1, 2, 3, 4, 5, 6, 7],
      startDate: "2026-12-01",
      escalationMinutes: 30,
    },
    timeStr: "09:00",
    timeZone: "UTC",
    nowMs: Date.UTC(2026, 11, 9, 10, 0, 0),
  });
  assert.equal(archivedEval.overdue, false);
  assert.equal(archivedEval.reason, "INACTIVE_OR_REMINDER_DISABLED");
});

test("reconcileMedicationStockSnapshot clamps out-of-bounds concurrent stock increments and skips in-bounds values", () => {
  assert.deepEqual(reconcileResult(-3), { needsUpdate: true, clampedStock: 0, lotsChanged: false });
  assert.deepEqual(reconcileResult(10042), { needsUpdate: true, clampedStock: 10000, lotsChanged: false });
  assert.deepEqual(reconcileResult(28), { needsUpdate: false, clampedStock: 28, lotsChanged: false });

  function reconcileResult(qty) {
    return core.reconcileMedicationStockSnapshot({ stockQuantity: qty });
  }
});






test("reconcileMedicationStockSnapshot uzlaştırır: parti toplamı = stok, kimlikler, 16 parti sınırı, kararlılık", () => {
  const lot = (id, q, exp, added = 1) => ({ lotId: id, quantity: q, expiryDate: exp, batchNumber: id, addedEpochMs: added, boxCount: 1, unitsPerBox: 10 });
  // Tutarlı belge: yazma gerekmez
  const ok = core.reconcileMedicationStockSnapshot({ stockQuantity: 10, lots: [lot("A", 4, "2027-01-01"), lot("B", 6, "2027-06-01")] });
  assert.equal(ok.needsUpdate, false);
  // Toplam uyuşmazlığı: fazlalık FEFO ile en erken son kullanma tarihinden düşülür
  const fix = core.reconcileMedicationStockSnapshot({ stockQuantity: 8, lots: [lot("A", 4, "2027-01-01"), lot("B", 6, "2027-06-01")] });
  assert.equal(fix.needsUpdate, true);
  assert.deepEqual(fix.lots.map((l) => [l.lotId, l.quantity]), [["A", 2], ["B", 6]]);
  // Uzlaştırılmış sonuç tekrar uzlaştırılınca değişmez (tetik döngüsü yok)
  assert.equal(core.reconcileMedicationStockSnapshot({ stockQuantity: 8, lots: fix.lots }).needsUpdate, false);
  // Yinelenen/boş kimlik ve negatif miktar düzeltilir
  const dup = core.normalizeLots([lot("X", 3, ""), lot("X", 3, ""), { lotId: "", quantity: -5 }], 6);
  assert.equal(new Set(dup.map((l) => l.lotId)).size, 3);
  assert.equal(dup.reduce((s, l) => s + l.quantity, 0), 6);
  assert.ok(dup.every((l) => l.quantity >= 0));
  // 20 parti → 16 (fazlası birleşir, toplam korunur)
  const many = Array.from({ length: 20 }, (_, i) => lot(`L${i}`, 1, `2027-01-${String(i + 1).padStart(2, "0")}`));
  const capped = core.normalizeLots(many, 20);
  assert.equal(capped.length, core.MAX_LOTS);
  assert.equal(capped.reduce((s, l) => s + l.quantity, 0), 20);
  // Süresi geçmiş partiler işaretlenir
  assert.deepEqual(core.expiredLotIds([lot("O", 1, "2026-01-01"), lot("N", 1, "2027-01-01")], "2026-12-11"), ["O"]);
});

test("activity log: entries, viewers and ids", () => {
  const { buildActivityEntry, activityViewerUids, activityEntryId } = require("../lib/careloopCore");
  assert.equal(buildActivityEntry("doseLog", "d1", null, { status: "pending", actorUid: "system_scheduler" }), null);
  const taken = buildActivityEntry("doseLog", "d1", { status: "pending", actorUid: "u1" }, { status: "taken", actorUid: "c1", medicationName: "X", note: "secret" });
  assert.equal(taken.action, "dose_taken");
  assert.equal(taken.actorUid, "c1");
  assert.equal("note" in taken, false);
  assert.equal(buildActivityEntry("doseLog", "d1", { status: "taken" }, { status: "taken", actorUid: "c1" }), null);
  assert.equal(buildActivityEntry("stockHistory", "s1", null, { reason: "dose_taken", actorUid: "u1", delta: -1 }), null);
  assert.equal(buildActivityEntry("stockHistory", "s1", null, { reason: "refill", actorUid: "u1", delta: 10, pending: true }), null);
  assert.equal(buildActivityEntry("stockHistory", "s1", { reason: "refill", pending: true }, { reason: "refill", actorUid: "u1", delta: 10, pending: false }).detail, "+10");
  assert.equal(buildActivityEntry("vital", "v1", null, { actorUid: "u1", type: "bp", primaryValue: 140 }).detail, "bp");
  assert.equal(buildActivityEntry("appointment", "a1", { x: 1 }, { actorUid: "u1" }).action, "appointment_updated");
  const links = [
    { status: "active", caregiverUid: "c1", canViewMeds: true },
    { status: "active", caregiverUid: "c2", canViewMeds: true, canViewDoseLogs: false },
    { status: "revoked", caregiverUid: "c3", canViewMeds: true },
    { status: "active", caregiverUid: "c4", canViewVitals: true },
  ];
  assert.deepEqual(activityViewerUids("o", links, "dose"), ["o", "c1"]);
  assert.deepEqual(activityViewerUids("o", links, "vital"), ["o", "c4"]);
  assert.deepEqual(activityViewerUids("o", links, "appointment"), ["o"]);
  const id = activityEntryId("doseLog", "d1", "evt");
  assert.equal(id, activityEntryId("doseLog", "d1", "evt"));
  assert.match(id, /^act_[0-9a-f]{40}$/);
});
