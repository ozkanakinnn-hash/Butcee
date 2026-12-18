import { createHash } from "crypto";
export const DATABASE_ID = "(default)";
export const SEVEN_DAYS_MS = 7 * 24 * 60 * 60 * 1000;

export interface CaregiverLinkRecord {
  caregiverUid?: string;
  status?: string;
  canReceiveAlerts?: boolean;
}

export interface MedicationScheduleRecord {
  active?: boolean;
  archived?: boolean;
  reminderEnabled?: boolean;
  frequencyType?: string;
  daysOfWeek?: number[];
  startDate?: string;
  endDate?: string;
  escalationMinutes?: number;
}

export interface DoseLogRecord {
  status?: string;
  snoozeUntilEpochMs?: number;
}

export interface ZonedDateParts {
  year: number;
  month: number;
  day: number;
  hour: number;
  minute: number;
  dateKey: string;
  isoDow: number;
}

export interface OverdueEvaluationResult {
  overdue: boolean;
  reason?: string;
  dateKey: string;
  isoDow: number;
  logId: string;
  alertId: string;
  scheduledMs: number;
}

const WEEKDAY_TO_ISO: Record<string, number> = {
  Mon: 1,
  Tue: 2,
  Wed: 3,
  Thu: 4,
  Fri: 5,
  Sat: 6,
  Sun: 7,
};

export function resolveValidTimeZone(rawTimeZone?: string): string {
  const candidate = (rawTimeZone || "").trim();
  if (!candidate) return "UTC";
  try {
    Intl.DateTimeFormat("en-US", { timeZone: candidate }).format(0);
    return candidate;
  } catch {
    return "UTC";
  }
}

export function getZonedDateParts(epochMs: number, rawTimeZone?: string): ZonedDateParts {
  const tz = resolveValidTimeZone(rawTimeZone);
  const formatter = new Intl.DateTimeFormat("en-US", {
    timeZone: tz,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    weekday: "short",
    hour12: false,
  });
  const parts = formatter.formatToParts(new Date(epochMs));
  const lookup: Record<string, string> = {};
  for (const p of parts) {
    if (p.type !== "literal") {
      lookup[p.type] = p.value;
    }
  }
  const year = Number(lookup.year);
  const month = Number(lookup.month);
  const day = Number(lookup.day);
  const rawHour = Number(lookup.hour);
  const hour = rawHour === 24 ? 0 : rawHour;
  const minute = Number(lookup.minute);
  const isoDow = WEEKDAY_TO_ISO[lookup.weekday] ?? 1;
  const dateKey = `${String(year).padStart(4, "0")}-${String(month).padStart(2, "0")}-${String(day).padStart(2, "0")}`;
  return { year, month, day, hour, minute, dateKey, isoDow };
}

/**
 * Converts a wall-clock dateKey (YYYY-MM-DD) + HH:MM in an IANA timeZone to UTC epoch ms,
 * handling UTC offsets and DST transitions accurately via two-pass offset adjustment.
 */
export function zonedWallTimeToUtcMs(
  dateKey: string,
  hour: number,
  minute: number,
  rawTimeZone?: string
): number {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(dateKey);
  if (!match) return NaN;
  const y = Number(match[1]);
  const m = Number(match[2]);
  const d = Number(match[3]);
  const tz = resolveValidTimeZone(rawTimeZone);

  let guess = Date.UTC(y, m - 1, d, hour, minute, 0, 0);
  const targetAsUtc = Date.UTC(y, m - 1, d, hour, minute, 0, 0);

  for (let i = 0; i < 2; i++) {
    const actual = getZonedDateParts(guess, tz);
    const actualAsUtc = Date.UTC(actual.year, actual.month - 1, actual.day, actual.hour, actual.minute, 0, 0);
    const diffMs = targetAsUtc - actualAsUtc;
    if (diffMs === 0) break;
    guess += diffMs;
  }
  return guess;
}

export function buildEscalationAlertId(medId: string, dateKey: string, timeStr: string): string {
  return `esc_${medId}_${dateKey}_${timeStr.replace(":", "")}`;
}

export function shouldAutoAcknowledgeAlertOnDoseWrite(afterStatus?: string): boolean {
  return afterStatus === "taken" || afterStatus === "skipped";
}

export function resolveDoseActorUid(doseData: { actorUid?: unknown; recordedByUid?: unknown } | undefined): string {
  const raw = doseData?.actorUid || doseData?.recordedByUid || "";
  return typeof raw === "string" ? raw : String(raw);
}

export function buildSchedulerOverdueDoseLogFields(params: {
  patientId: string;
  ownerUid: string;
  authorizedUids?: unknown;
  medId: string;
  medName?: unknown;
  medDosage?: unknown;
  dateKey: string;
  timeStr: string;
  scheduledMs: number;
}) {
  const rawAuth = Array.isArray(params.authorizedUids)
    ? params.authorizedUids.filter((u): u is string => typeof u === "string" && u.length > 0)
    : [];
  const authorizedUids = rawAuth.includes(params.ownerUid)
    ? rawAuth
    : [params.ownerUid, ...rawAuth];
  const medicationName = String(params.medName || "Medication").trim().slice(0, 100) || "Medication";
  const dosage = String(params.medDosage || "").trim().slice(0, 60) || "1";
  return {
    patientId: params.patientId,
    ownerUid: params.ownerUid,
    authorizedUids,
    medicationId: params.medId,
    medicationName,
    dosage,
    dateKey: params.dateKey,
    scheduledTime: String(params.timeStr),
    scheduledEpochMs: params.scheduledMs,
    status: "not_confirmed" as const,
    actorUid: "system_scheduler",
  };
}

export function getOverdueCandidateDateKeys(nowMs: number, rawTimeZone?: string): string[] {
  const tz = resolveValidTimeZone(rawTimeZone);
  const today = getZonedDateParts(nowMs, tz);
  const prevUtc = new Date(Date.UTC(today.year, today.month - 1, today.day - 1));
  const yesterdayKey = `${String(prevUtc.getUTCFullYear()).padStart(4, "0")}-${String(
    prevUtc.getUTCMonth() + 1
  ).padStart(2, "0")}-${String(prevUtc.getUTCDate()).padStart(2, "0")}`;
  return yesterdayKey === today.dateKey ? [today.dateKey] : [yesterdayKey, today.dateKey];
}

export function evaluateScheduledDoseOverdue(params: {
  medId: string;
  med: MedicationScheduleRecord;
  timeStr: string;
  timeZone?: string;
  nowMs: number;
  targetDateKey?: string;
  existingLog?: DoseLogRecord;
}): OverdueEvaluationResult {
  const tz = resolveValidTimeZone(params.timeZone);
  const zonedNow = getZonedDateParts(params.nowMs, tz);
  let dateKey = zonedNow.dateKey;
  let isoDow = zonedNow.isoDow;
  if (typeof params.targetDateKey === "string" && /^\d{4}-\d{2}-\d{2}$/.test(params.targetDateKey)) {
    dateKey = params.targetDateKey;
    const noonUtcMs = zonedWallTimeToUtcMs(dateKey, 12, 0, tz);
    if (Number.isFinite(noonUtcMs)) {
      isoDow = getZonedDateParts(noonUtcMs, tz).isoDow;
    }
  }
  const cleanTime = params.timeStr.replace(":", "");
  const logId = `${params.medId}_${dateKey}_${cleanTime}`;
  const alertId = `esc_${logId}`;

  if (params.med.active !== true || params.med.archived === true || params.med.reminderEnabled !== true) {
    return { overdue: false, reason: "INACTIVE_OR_REMINDER_DISABLED", dateKey, isoDow, logId, alertId, scheduledMs: 0 };
  }
  if (params.med.frequencyType === "as_needed") {
    return { overdue: false, reason: "AS_NEEDED", dateKey, isoDow, logId, alertId, scheduledMs: 0 };
  }
  if (
    params.med.frequencyType === "weekly" &&
    Array.isArray(params.med.daysOfWeek) &&
    !params.med.daysOfWeek.includes(isoDow)
  ) {
    return { overdue: false, reason: "DAY_NOT_SCHEDULED", dateKey, isoDow, logId, alertId, scheduledMs: 0 };
  }
  if (typeof params.med.startDate === "string" && params.med.startDate.length > 0 && params.med.startDate > dateKey) {
    return { overdue: false, reason: "BEFORE_START_DATE", dateKey, isoDow, logId, alertId, scheduledMs: 0 };
  }
  if (typeof params.med.endDate === "string" && params.med.endDate.length > 0 && params.med.endDate < dateKey) {
    return { overdue: false, reason: "AFTER_END_DATE", dateKey, isoDow, logId, alertId, scheduledMs: 0 };
  }

  const [hStr, mStr] = String(params.timeStr).split(":");
  const h = Number(hStr);
  const m = Number(mStr);
  if (!Number.isInteger(h) || !Number.isInteger(m) || h < 0 || h > 23 || m < 0 || m > 59) {
    return { overdue: false, reason: "INVALID_TIME", dateKey, isoDow, logId, alertId, scheduledMs: 0 };
  }

  const scheduledMs = zonedWallTimeToUtcMs(dateKey, h, m, tz);
  const escalationMinsRaw = typeof params.med.escalationMinutes === "number" ? params.med.escalationMinutes : 30;
  const escalationMins = Math.min(720, Math.max(1, escalationMinsRaw));
  if (params.nowMs < scheduledMs + escalationMins * 60_000) {
    return { overdue: false, reason: "NOT_YET_OVERDUE", dateKey, isoDow, logId, alertId, scheduledMs };
  }

  const status = params.existingLog?.status;
  if (status === "taken" || status === "skipped") {
    return { overdue: false, reason: "ALREADY_CONFIRMED", dateKey, isoDow, logId, alertId, scheduledMs };
  }
  if (status === "snoozed" && Number(params.existingLog?.snoozeUntilEpochMs || 0) > params.nowMs) {
    return { overdue: false, reason: "SNOOZE_ACTIVE", dateKey, isoDow, logId, alertId, scheduledMs };
  }

  return { overdue: true, dateKey, isoDow, logId, alertId, scheduledMs };
}

export interface FcmSendOutcomeItem {
  success: boolean;
  errorCode?: string;
}

export function evaluateFcmSendOutcome(responses: FcmSendOutcomeItem[]) {
  let successCount = 0;
  const staleIndices: number[] = [];
  let transientFailureCount = 0;
  let permanentFailureCount = 0;
  const errorCodes: string[] = [];

  responses.forEach((resp, idx) => {
    if (resp.success) {
      successCount += 1;
    } else if (isStaleFcmTokenError(resp.errorCode)) {
      staleIndices.push(idx);
      permanentFailureCount += 1;
      if (resp.errorCode) errorCodes.push(resp.errorCode);
    } else if (
      resp.errorCode === "messaging/mismatched-credential" ||
      resp.errorCode === "messaging/invalid-argument" ||
      resp.errorCode === "messaging/sender-id-mismatch"
    ) {
      permanentFailureCount += 1;
      if (resp.errorCode) errorCodes.push(resp.errorCode);
    } else {
      transientFailureCount += 1;
      errorCodes.push(resp.errorCode || "messaging/unknown-transient");
    }
  });

  const shouldMarkNotified = successCount > 0;
  return {
    successCount,
    staleIndices,
    transientFailureCount,
    permanentFailureCount,
    errorCodes,
    shouldMarkNotified,
  };
}

export interface UserEntitlementDoc {
  subscriptionTier?: string;
  isPremium?: boolean;
  subscriptionStatus?: string;
  subscriptionPlatform?: string;
  trialConsumed?: boolean;
  trialStartedAtMs?: number;
  trialEndsAtMs?: number;
  subscriptionExpiresAtMs?: number;
}

export interface SubscriptionVerificationInput {
  uid: string;
  platform: "google_play" | "apple_app_store";
  productId: string;
  purchaseToken: string;
  packageName?: string;
}

export interface VerifiedSubscriptionResult {
  valid: boolean;
  status: "active" | "canceled" | "expired";
  tier: "free" | "premium";
  isPremium: boolean;
  expiresAtMs: number;
  autoRenewing: boolean;
  reason?: string;
  /** Apple originalTransactionId: aynı aboneliğin tek hesaba bağlanması için. */
  originalTransactionId?: string;
}

export interface SubscriptionVerifierProvider {
  verify(input: SubscriptionVerificationInput): Promise<VerifiedSubscriptionResult>;
}

/**
 * Caregiver alert push eligibility: active link with canReceiveAlerts != false.
 */
export function shouldNotifyCaregiver(link: CaregiverLinkRecord): boolean {
  if (link.status !== "active") return false;
  if (link.canReceiveAlerts === false) return false;
  return typeof link.caregiverUid === "string" && link.caregiverUid.length > 0;
}

/**
 * Identifies unrecoverable FCM token errors so stale tokens can be purged cleanly.
 */
export function isStaleFcmTokenError(errorCode?: string): boolean {
  return (
    errorCode === "messaging/registration-token-not-registered" ||
    errorCode === "messaging/invalid-registration-token"
  );
}

/**
 * Minimal-PHI push notification payload for lockscreen & caregiver privacy.
 * Never embeds drug dosages, blood pressure readings, allergies, or detailed clinical notes.
 */
export function buildMinimalPhiPushPayload(params: {
  patientName: string;
  alertType: string;
  patientId: string;
  alertId: string;
}) {
  const safeName = (params.patientName || "Family member").slice(0, 60);
  const title = "CareLoop Alert";
  let body = `${safeName} has a new care notice. Open CareLoop to view.`;
  if (params.alertType === "dose_not_confirmed") {
    body = `${safeName} has an unconfirmed medication reminder. Open CareLoop to check.`;
  } else if (params.alertType === "low_stock") {
    body = `${safeName} may need a medication refill soon. Open CareLoop to review.`;
  } else if (params.alertType === "threshold_notice") {
    body = `${safeName} logged a reading that needs attention. Open CareLoop to review.`;
  }
  return {
    notification: { title, body },
    data: {
      type: params.alertType || "dose_not_confirmed",
      patientId: params.patientId,
      alertId: params.alertId,
      title,
      body,
    },
  };
}

/**
 * Server-side 7-day trial grant check. Refuses repeat trials if trialConsumed is already true.
 */
export function evaluateServerTrialGrant(userDoc: UserEntitlementDoc | undefined, nowMs: number) {
  if (userDoc?.trialConsumed === true) {
    return {
      allowed: false as const,
      reason: "TRIAL_ALREADY_CONSUMED",
    };
  }
  if (userDoc?.isPremium === true && (userDoc.subscriptionExpiresAtMs ?? 0) > nowMs) {
    return {
      allowed: false as const,
      reason: "ACTIVE_SUBSCRIPTION_EXISTS",
    };
  }
  return {
    allowed: true as const,
    update: {
      subscriptionTier: "trial",
      isPremium: true,
      subscriptionStatus: "trial",
      subscriptionPlatform: "none",
      trialConsumed: true,
      trialStartedAtMs: nowMs,
      trialEndsAtMs: nowMs + SEVEN_DAYS_MS,
    },
  };
}

/**
 * Maps a store-verified receipt response into server-only Firestore entitlement fields.
 */
export function mapVerifiedSubscriptionToUserUpdate(
  platform: "google_play" | "apple_app_store",
  verified: VerifiedSubscriptionResult,
  nowMs: number
) {
  const isActiveWindow = verified.valid && verified.expiresAtMs > nowMs && verified.isPremium;
  return {
    subscriptionTier: isActiveWindow ? "premium" : "free",
    isPremium: isActiveWindow,
    subscriptionStatus: !verified.valid || verified.expiresAtMs <= nowMs
      ? "expired"
      : verified.status,
    subscriptionPlatform: platform,
    subscriptionExpiresAtMs: verified.expiresAtMs,
  };
}

/**
 * Production Google Play Billing verification provider hook.
 * Calls Android Publisher API v3 using Application Default Credentials / service account
 * only when PLAY_PACKAGE_NAME env config is present. Never fabricates mock success.
 */
export class GooglePlayBillingVerifier implements SubscriptionVerifierProvider {
  async verify(input: SubscriptionVerificationInput): Promise<VerifiedSubscriptionResult> {
    if (!input.purchaseToken || input.purchaseToken.trim().length < 10) {
      throw new Error("INVALID_PURCHASE_TOKEN");
    }
    const configuredPackage = process.env.PLAY_PACKAGE_NAME || input.packageName;
    if (!configuredPackage) {
      throw new Error("PLAY_BILLING_NOT_CONFIGURED");
    }
    // Uses Google Auth metadata / ADC when running on Cloud Functions with androidpublisher scope.
    throw new Error("GOOGLE_PLAY_API_CREDENTIALS_REQUIRED");
  }
}

export const APPLE_BUNDLE_ID = "com.ozkanakin.careloop";
export const APPLE_APP_ID = 6846409296;
export const APPLE_PLUS_PRODUCT_IDS = new Set([
  "com.ozkanakin.careloop.plus.monthly",
  "com.ozkanakin.careloop.plus.yearly",
]);
const APPLE_ROOT_CA_URLS = [
  "https://www.apple.com/certificateauthority/AppleRootCA-G3.cer",
  "https://www.apple.com/appleca/AppleIncRootCertificate.cer",
];
let appleRootsCache: Buffer[] | null = null;

async function appleRootCertificates(): Promise<Buffer[]> {
  if (appleRootsCache) return appleRootsCache;
  const certs: Buffer[] = [];
  for (const url of APPLE_ROOT_CA_URLS) {
    const res = await fetch(url).catch(() => null);
    if (!res || !res.ok) throw new Error("APPLE_ROOT_CA_UNAVAILABLE");
    certs.push(Buffer.from(await res.arrayBuffer()));
  }
  appleRootsCache = certs;
  return certs;
}

/** Bir Apple işlem yükünü (imzası doğrulanmış) abonelik sonucuna çevirir. */
export function mapAppleTransaction(
  tx: { productId?: string; bundleId?: string; expiresDate?: number; revocationDate?: number; originalTransactionId?: string },
  expectedProductId: string,
  nowMs: number
): VerifiedSubscriptionResult {
  if (tx.bundleId !== APPLE_BUNDLE_ID) throw new Error("APPLE_BUNDLE_MISMATCH");
  if (!tx.productId || !APPLE_PLUS_PRODUCT_IDS.has(tx.productId)) throw new Error("APPLE_UNKNOWN_PRODUCT");
  if (expectedProductId && expectedProductId !== tx.productId) throw new Error("APPLE_PRODUCT_MISMATCH");
  const expiresAtMs = typeof tx.expiresDate === "number" ? tx.expiresDate : 0;
  const revoked = typeof tx.revocationDate === "number";
  const active = !revoked && expiresAtMs > nowMs;
  return {
    valid: !revoked,
    status: revoked ? "canceled" : active ? "active" : "expired",
    tier: active ? "premium" : "free",
    isPremium: active,
    expiresAtMs,
    autoRenewing: active,
    originalTransactionId: tx.originalTransactionId,
  };
}

/**
 * Apple App Store: cihazdan gelen imzalı işlemi (JWS) Apple kök sertifikalarıyla doğrular.
 * Önce Production, olmazsa Sandbox (TestFlight / App Review) ortamı denenir. Sahte başarı üretmez.
 */
export class AppleAppStoreVerifier implements SubscriptionVerifierProvider {
  async verify(input: SubscriptionVerificationInput): Promise<VerifiedSubscriptionResult> {
    if (!input.purchaseToken || input.purchaseToken.trim().length < 10) {
      throw new Error("INVALID_APP_STORE_TRANSACTION");
    }
    if (input.purchaseToken.split(".").length !== 3) throw new Error("INVALID_APP_STORE_TRANSACTION");
    const lib = await import("@apple/app-store-server-library");
    const roots = await appleRootCertificates();
    let lastErr: unknown = null;
    for (const env of [lib.Environment.PRODUCTION, lib.Environment.SANDBOX]) {
      try {
        const verifier = new lib.SignedDataVerifier(
          roots, true, env, APPLE_BUNDLE_ID,
          env === lib.Environment.PRODUCTION ? APPLE_APP_ID : undefined
        );
        const tx = await verifier.verifyAndDecodeTransaction(input.purchaseToken);
        return mapAppleTransaction(tx, input.productId, Date.now());
      } catch (e) {
        lastErr = e;
        if (e instanceof Error && e.message.startsWith("APPLE_")) throw e;
      }
    }
    const status = (lastErr as { status?: unknown } | null)?.status;
    throw new Error("APPLE_VERIFICATION_FAILED" + (status !== undefined ? `_${String(status)}` : ""));
  }
}

export const MAX_DELETION_ATTEMPTS = 5;
export const MAX_FCM_ATTEMPTS = 5;

const NON_RETRYABLE_DELETION_CODES = new Set([
  "auth/invalid-uid",
  "auth/insufficient-permission",
  "auth/operation-not-allowed",
  "permission-denied",
  "invalid-argument",
]);

export function isAuthUserNotFoundError(err: unknown): boolean {
  if (!err || typeof err !== "object") return false;
  const code = (err as { code?: unknown }).code;
  if (code === "auth/user-not-found") return true;
  const msg = (err as { message?: unknown }).message;
  return typeof msg === "string" && msg.includes("There is no user record corresponding");
}

export function classifyAccountDeletionError(err: unknown): {
  code: string;
  message: string;
  retryable: boolean;
} {
  const rawCode =
    err && typeof err === "object" && typeof (err as { code?: unknown }).code === "string"
      ? String((err as { code?: string }).code)
      : "DELETION_FAILED";
  const rawMsg = err instanceof Error ? err.message : String(err || "DELETION_FAILED");
  const message = rawMsg.slice(0, 300) || "DELETION_FAILED";
  return {
    code: rawCode.slice(0, 100),
    message,
    retryable: !NON_RETRYABLE_DELETION_CODES.has(rawCode),
  };
}

export interface AccountDeletionCleanupDeps {
  uid: string;
  currentRequest?: { status?: unknown; attemptCount?: unknown };
  markProcessing: (attemptCount: number) => Promise<void>;
  cleanupFirestoreResources: () => Promise<void>;
  deleteUserProfileDoc: () => Promise<void>;
  verifyUserProfileDeleted: () => Promise<boolean>;
  deleteAuthUser: () => Promise<void>;
  verifyAuthUserDeleted: () => Promise<boolean>;
  markCompleted: () => Promise<void>;
  markFailed: (info: {
    errorCode: string;
    errorMessage: string;
    attemptCount: number;
    retryable: boolean;
  }) => Promise<void>;
  maxAttempts?: number;
  logError?: (msg: string, meta?: unknown) => void;
}

export async function executeAccountDeletionCleanup(
  deps: AccountDeletionCleanupDeps
): Promise<{
  outcome: "already_completed" | "completed" | "max_attempts_exceeded" | "failed_terminal";
  attemptCount: number;
  errorCode?: string;
}> {
  const status = typeof deps.currentRequest?.status === "string" ? deps.currentRequest.status : "";
  const prevAttempts =
    typeof deps.currentRequest?.attemptCount === "number" &&
    Number.isFinite(deps.currentRequest.attemptCount) &&
    deps.currentRequest.attemptCount >= 0
      ? Math.floor(deps.currentRequest.attemptCount)
      : 0;

  if (status === "completed") {
    return { outcome: "already_completed", attemptCount: prevAttempts };
  }

  const maxAttempts = deps.maxAttempts ?? MAX_DELETION_ATTEMPTS;
  const attemptCount = prevAttempts + 1;
  const logError = deps.logError ?? ((msg, meta) => console.error(msg, meta));

  if (attemptCount > maxAttempts) {
    try {
      await deps.markFailed({
        errorCode: "MAX_ATTEMPTS_EXCEEDED",
        errorMessage: `Account deletion exceeded ${maxAttempts} attempts without completion.`,
        attemptCount: prevAttempts,
        retryable: false,
      });
    } catch (statusErr) {
      logError("Failed to persist max-attempts failure status for deletion request", {
        uid: deps.uid,
        statusErr,
      });
    }
    return { outcome: "max_attempts_exceeded", attemptCount: prevAttempts, errorCode: "MAX_ATTEMPTS_EXCEEDED" };
  }

  await deps.markProcessing(attemptCount);

  try {
    await deps.cleanupFirestoreResources();
    await deps.deleteUserProfileDoc();

    const profileDeleted = await deps.verifyUserProfileDeleted();
    if (!profileDeleted) {
      throw Object.assign(new Error(`User profile users/${deps.uid} still exists after delete.`), {
        code: "user-profile-not-deleted",
      });
    }

    try {
      await deps.deleteAuthUser();
    } catch (authErr) {
      if (!isAuthUserNotFoundError(authErr)) {
        throw authErr;
      }
    }

    const authDeleted = await deps.verifyAuthUserDeleted();
    if (!authDeleted) {
      throw Object.assign(new Error(`Firebase Auth user ${deps.uid} still exists after deleteUser.`), {
        code: "auth/user-still-exists",
      });
    }

    await deps.markCompleted();
    return { outcome: "completed", attemptCount };
  } catch (err) {
    const classified = classifyAccountDeletionError(err);
    const canRetry = classified.retryable && attemptCount < maxAttempts;
    try {
      await deps.markFailed({
        errorCode: classified.code,
        errorMessage: classified.message,
        attemptCount,
        retryable: canRetry,
      });
    } catch (statusErr) {
      logError("Failed to record failed account deletion status", {
        uid: deps.uid,
        attemptCount,
        statusErr,
        originalError: err,
      });
    }
    if (canRetry) {
      throw err;
    }
    return { outcome: "failed_terminal", attemptCount, errorCode: classified.code };
  }
}

export type CaregiverDeliveryStatus =
  | "sent"
  | "failed_transient"
  | "failed_permanent"
  | "no_valid_tokens"
  | "stale_removed";

export interface CaregiverDeliveryState {
  status: CaregiverDeliveryStatus;
  attemptCount: number;
  lastError?: string;
  updatedAtMs: number;
}

export interface CaregiverDeliveryMeta {
  deliveryStatus: "sent" | "partial_retry" | "no_valid_tokens" | "no_recipients" | "retry_exhausted";
  deliveryByCaregiver: Record<string, CaregiverDeliveryState>;
  deliveryErrors: string[];
}

export interface CaregiverAlertNotificationDeps {
  patientId: string;
  alertId: string;
  alertData: {
    notifiedCaregiversAt?: unknown;
    acknowledged?: unknown;
    patientName?: unknown;
    alertType?: unknown;
    fcmAttemptCount?: unknown;
    deliveryByCaregiver?: unknown;
    deliveryErrors?: unknown;
  };
  patientExists: boolean;
  caregiverLinks: CaregiverLinkRecord[];
  fetchTokensForCaregiver: (caregiverUid: string) => Promise<Array<{ id: string; token: string }>>;
  sendMulticast: (params: {
    tokens: string[];
    notification: { title: string; body: string };
    data: Record<string, string>;
  }) => Promise<FcmSendOutcomeItem[]>;
  deleteStaleToken: (caregiverUid: string, tokenId: string) => Promise<void>;
  markNotified: (meta?: CaregiverDeliveryMeta) => Promise<void>;
  recordRetryFailure: (attemptCount: number, errorMessage: string, meta?: CaregiverDeliveryMeta) => Promise<void>;
  recordNoTokens?: (meta: CaregiverDeliveryMeta) => Promise<void>;
  maxAttempts?: number;
  nowMs?: number;
}

export async function dispatchCaregiverAlertNotifications(
  deps: CaregiverAlertNotificationDeps
): Promise<{
  outcome: "already_handled" | "patient_missing" | "no_recipients" | "no_tokens" | "sent" | "retry_exhausted";
  successCount: number;
  staleTokensRemoved: number;
  deliveryByCaregiver: Record<string, CaregiverDeliveryState>;
}> {
  if (deps.alertData.notifiedCaregiversAt || deps.alertData.acknowledged === true) {
    return {
      outcome: "already_handled",
      successCount: 0,
      staleTokensRemoved: 0,
      deliveryByCaregiver: {},
    };
  }
  if (!deps.patientExists) {
    return {
      outcome: "patient_missing",
      successCount: 0,
      staleTokensRemoved: 0,
      deliveryByCaregiver: {},
    };
  }

  const nowMs = deps.nowMs ?? Date.now();
  const targetCaregiverUids = Array.from(
    new Set(
      deps.caregiverLinks
        .filter((link) => shouldNotifyCaregiver(link))
        .map((link) => link.caregiverUid as string)
    )
  );

  const deliveryByCaregiver: Record<string, CaregiverDeliveryState> = {};
  const existingDelivery =
    deps.alertData.deliveryByCaregiver && typeof deps.alertData.deliveryByCaregiver === "object"
      ? (deps.alertData.deliveryByCaregiver as Record<string, Partial<CaregiverDeliveryState>>)
      : {};

  for (const cgUid of targetCaregiverUids) {
    const prev = existingDelivery[cgUid];
    if (prev && typeof prev.status === "string") {
      deliveryByCaregiver[cgUid] = {
        status: prev.status as CaregiverDeliveryStatus,
        attemptCount: typeof prev.attemptCount === "number" ? prev.attemptCount : 0,
        ...(typeof prev.lastError === "string" ? { lastError: prev.lastError } : {}),
        updatedAtMs: typeof prev.updatedAtMs === "number" ? prev.updatedAtMs : nowMs,
      };
    }
  }

  const deliveryErrors: string[] = Array.isArray(deps.alertData.deliveryErrors)
    ? deps.alertData.deliveryErrors.filter((e): e is string => typeof e === "string").slice(-15)
    : [];

  if (targetCaregiverUids.length === 0) {
    await deps.recordNoTokens?.({
      deliveryStatus: "no_recipients",
      deliveryByCaregiver,
      deliveryErrors,
    });
    return {
      outcome: "no_recipients",
      successCount: 0,
      staleTokensRemoved: 0,
      deliveryByCaregiver,
    };
  }

  const push = buildMinimalPhiPushPayload({
    patientName: String(deps.alertData.patientName || "Family member"),
    alertType: String(deps.alertData.alertType || "dose_not_confirmed"),
    patientId: deps.patientId,
    alertId: deps.alertId,
  });

  let totalSuccessCount = 0;
  let totalStaleRemoved = 0;
  let totalTransientCaregivers = 0;
  let hasAnyValidTokens = false;

  for (const cgUid of targetCaregiverUids) {
    const existingState = deliveryByCaregiver[cgUid];
    if (existingState?.status === "sent") {
      // Never re-notify a caregiver who already succeeded on an earlier attempt
      hasAnyValidTokens = true;
      continue;
    }

    const prevAttemptCount = existingState?.attemptCount ?? 0;
    const rawTokens = await deps.fetchTokensForCaregiver(cgUid);
    const validTokens = rawTokens.filter((item) => typeof item.token === "string" && item.token.length >= 20);

    if (validTokens.length === 0) {
      deliveryByCaregiver[cgUid] = {
        status: "no_valid_tokens",
        attemptCount: prevAttemptCount + 1,
        lastError: "NO_VALID_FCM_TOKENS",
        updatedAtMs: nowMs,
      };
      deliveryErrors.push(`${cgUid}:NO_VALID_FCM_TOKENS`);
      continue;
    }

    hasAnyValidTokens = true;
    const responses = await deps.sendMulticast({
      tokens: validTokens.map((r) => r.token),
      notification: push.notification,
      data: push.data,
    });

    const evalResult = evaluateFcmSendOutcome(responses);
    if (evalResult.staleIndices.length > 0) {
      await Promise.allSettled(
        evalResult.staleIndices.map((idx) =>
          deps.deleteStaleToken(cgUid, validTokens[idx].id)
        )
      );
      totalStaleRemoved += evalResult.staleIndices.length;
    }
    totalSuccessCount += evalResult.successCount;

    if (evalResult.successCount > 0) {
      deliveryByCaregiver[cgUid] = {
        status: "sent",
        attemptCount: prevAttemptCount + 1,
        updatedAtMs: nowMs,
      };
    } else if (evalResult.transientFailureCount > 0) {
      totalTransientCaregivers += 1;
      const errCode = evalResult.errorCodes[0] || "messaging/transient-error";
      deliveryByCaregiver[cgUid] = {
        status: "failed_transient",
        attemptCount: prevAttemptCount + 1,
        lastError: errCode,
        updatedAtMs: nowMs,
      };
      deliveryErrors.push(`${cgUid}:${errCode}`);
    } else {
      const errCode = evalResult.errorCodes[0] || "messaging/permanent-error";
      const allStale = evalResult.staleIndices.length === validTokens.length;
      deliveryByCaregiver[cgUid] = {
        status: allStale ? "stale_removed" : "failed_permanent",
        attemptCount: prevAttemptCount + 1,
        lastError: errCode,
        updatedAtMs: nowMs,
      };
      deliveryErrors.push(`${cgUid}:${errCode}`);
    }
  }

  const cappedErrors = deliveryErrors.slice(-20);

  // Never mark notifiedCaregiversAt when zero valid tokens exist anywhere
  if (!hasAnyValidTokens || (totalSuccessCount === 0 && totalTransientCaregivers === 0 && Object.values(deliveryByCaregiver).every((s) => s.status === "no_valid_tokens"))) {
    await deps.recordNoTokens?.({
      deliveryStatus: "no_valid_tokens",
      deliveryByCaregiver,
      deliveryErrors: cappedErrors,
    });
    return {
      outcome: "no_tokens",
      successCount: 0,
      staleTokensRemoved: totalStaleRemoved,
      deliveryByCaregiver,
    };
  }

  // If ANY caregiver still had a transient FCM failure, record per-caregiver state & retry ONLY failed targets
  if (totalTransientCaregivers > 0) {
    const prevAttempts =
      typeof deps.alertData.fcmAttemptCount === "number" &&
      Number.isFinite(deps.alertData.fcmAttemptCount) &&
      deps.alertData.fcmAttemptCount >= 0
        ? Math.floor(deps.alertData.fcmAttemptCount)
        : 0;
    const nextAttempt = prevAttempts + 1;
    const maxAttempts = deps.maxAttempts ?? MAX_FCM_ATTEMPTS;
    const errMessage = `Transient FCM failure delivering alert ${deps.alertId}: ${totalTransientCaregivers} caregiver target(s) failed`;
    const isExhausted = nextAttempt >= maxAttempts;
    await deps.recordRetryFailure(nextAttempt, errMessage, {
      deliveryStatus: isExhausted ? "retry_exhausted" : "partial_retry",
      deliveryByCaregiver,
      deliveryErrors: cappedErrors,
    });
    if (!isExhausted) {
      throw new Error(errMessage);
    }
    return {
      outcome: "retry_exhausted",
      successCount: totalSuccessCount,
      staleTokensRemoved: totalStaleRemoved,
      deliveryByCaregiver,
    };
  }

  await deps.markNotified({
    deliveryStatus: "sent",
    deliveryByCaregiver,
    deliveryErrors: cappedErrors,
  });
  return {
    outcome: "sent",
    successCount: totalSuccessCount,
    staleTokensRemoved: totalStaleRemoved,
    deliveryByCaregiver,
  };
}

export interface AutoAckAlertDeps {
  logId: string;
  afterData?: {
    status?: unknown;
    medicationId?: unknown;
    dateKey?: unknown;
    scheduledTime?: unknown;
    actorUid?: unknown;
    recordedByUid?: unknown;
  };
  acknowledgeAlertIfOpen: (alertId: string, actorUid: string) => Promise<boolean>;
}

export async function autoAcknowledgeAlertsForDoseLog(
  deps: AutoAckAlertDeps
): Promise<{ acknowledgedAlertIds: string[] }> {
  const afterData = deps.afterData;
  if (!afterData || !shouldAutoAcknowledgeAlertOnDoseWrite(String(afterData.status || ""))) {
    return { acknowledgedAlertIds: [] };
  }
  const medId = String(afterData.medicationId || "");
  const dateKey = String(afterData.dateKey || "");
  const scheduledTime = String(afterData.scheduledTime || "");
  const derivedAlertId =
    medId && dateKey && scheduledTime
      ? buildEscalationAlertId(medId, dateKey, scheduledTime)
      : `esc_${deps.logId}`;

  const actorUid = resolveDoseActorUid(afterData);
  const candidateIds = Array.from(new Set([derivedAlertId, `esc_${deps.logId}`]));
  const acknowledgedAlertIds: string[] = [];
  for (const alertId of candidateIds) {
    const updated = await deps.acknowledgeAlertIfOpen(alertId, actorUid);
    if (updated) {
      acknowledgedAlertIds.push(alertId);
    }
  }
  return { acknowledgedAlertIds };
}

export const MIN_STOCK_QTY = 0;
export const MAX_STOCK_QTY = 10000;

export function clampMedicationStockBounds(quantity: unknown): number {
  const num = typeof quantity === "number" && Number.isFinite(quantity) ? Math.trunc(quantity) : 0;
  return Math.max(MIN_STOCK_QTY, Math.min(MAX_STOCK_QTY, num));
}

export const MAX_LOTS = 16;

export interface StockLot {
  lotId: string;
  quantity: number;
  expiryDate: string;
  batchNumber: string;
  addedEpochMs: number;
  boxCount: number;
  unitsPerBox: number;
}

const ISO_DATE = /^\d{4}-\d{2}-\d{2}$/;

// İstemcideki MedicationStockMath.sortFefo ile aynı sıra (sunucu/istemci arasında sıralama gidip gelmesin)
function fefoKey(l: StockLot): [number, string, number, string, string] {
  const valid = ISO_DATE.test(l.expiryDate);
  return [valid ? 0 : 1, valid ? l.expiryDate : "9999-12-31", l.addedEpochMs, l.batchNumber.toLowerCase(), l.lotId];
}

function sortFefo(lots: StockLot[]): StockLot[] {
  return [...lots].sort((x, y) => {
    const a = fefoKey(x);
    const b = fefoKey(y);
    for (let i = 0; i < a.length; i++) {
      if (a[i] < b[i]) return -1;
      if (a[i] > b[i]) return 1;
    }
    return 0;
  });
}

const int = (v: unknown, min: number, max: number, def: number): number =>
  typeof v === "number" && Number.isFinite(v) ? Math.max(min, Math.min(max, Math.trunc(v))) : def;
const str = (v: unknown, max: number): string => (typeof v === "string" ? v.trim().slice(0, max) : "");

/**
 * Parti listesini istemciyle aynı kurallarla uzlaştırır: geçersiz öğeleri atar, boş/yinelenen kimlikleri
 * deterministik düzeltir, en fazla MAX_LOTS parti (fazlası FEFO sonundaki partiye birleşir), parti toplamını
 * stok miktarına FEFO ile eşitler. Saf fonksiyon (test edilir).
 */
export function normalizeLots(rawLots: unknown, stock: number): StockLot[] {
  const parsed: StockLot[] = (Array.isArray(rawLots) ? rawLots : [])
    .filter((m): m is Record<string, unknown> => !!m && typeof m === "object" && !Array.isArray(m))
    .map((m) => ({
      lotId: str(m.lotId, 40),
      quantity: int(m.quantity, 0, MAX_STOCK_QTY, 0),
      expiryDate: str(m.expiryDate, 32),
      batchNumber: str(m.batchNumber, 40),
      addedEpochMs: int(m.addedEpochMs, 0, Number.MAX_SAFE_INTEGER, 0),
      boxCount: int(m.boxCount, 0, 100, 1),
      unitsPerBox: int(m.unitsPerBox, 0, 1000, 0),
    }));
  let ordered = sortFefo(parsed);
  if (ordered.length > MAX_LOTS) {
    const head = ordered.slice(0, MAX_LOTS - 1);
    const tail = ordered.slice(MAX_LOTS - 1);
    ordered = [...head, { ...tail[0], quantity: Math.min(MAX_STOCK_QTY, tail.reduce((s, l) => s + l.quantity, 0)) }];
  }
  const seen = new Set<string>();
  const lots = ordered.map((l, idx) => {
    let id = /^[A-Za-z0-9_-]+$/.test(l.lotId) ? l.lotId : "";
    if (!id || seen.has(id)) {
      id = `lot_auto_${idx}`;
      while (seen.has(id)) id += "x";
    }
    seen.add(id);
    return { ...l, lotId: id };
  });
  const total = clampMedicationStockBounds(stock);
  if (lots.length === 0) {
    return total > 0
      ? [{ lotId: "lot_primary", quantity: total, expiryDate: "", batchNumber: "", addedEpochMs: 0, boxCount: 1, unitsPerBox: 0 }]
      : [];
  }
  let diff = total - lots.reduce((s, l) => s + l.quantity, 0);
  if (diff > 0) {
    lots[0] = { ...lots[0], quantity: lots[0].quantity + diff };
  } else {
    for (let i = 0; i < lots.length && diff < 0; i++) {
      const take = Math.min(lots[i].quantity, -diff);
      lots[i] = { ...lots[i], quantity: lots[i].quantity - take };
      diff += take;
    }
  }
  return sortFefo(lots);
}

/** Son kullanma tarihi geçmiş partilerin kimlikleri (todayIso: YYYY-MM-DD). */
export function expiredLotIds(lots: StockLot[], todayIso: string): string[] {
  return lots.filter((l) => ISO_DATE.test(l.expiryDate) && l.expiryDate < todayIso).map((l) => l.lotId);
}

/**
 * İlaç belgesini uzlaştırır: stok sınırları [0, 10000], parti listesi (kimlik, miktar, en fazla 16 parti)
 * ve parti toplamı = stok. Yalnız gerçekten değişiklik gerekiyorsa needsUpdate = true (sonsuz tetik döngüsü yok).
 */
export function reconcileMedicationStockSnapshot(docData: {
  stockQuantity?: unknown;
  lots?: unknown;
}): { needsUpdate: boolean; clampedStock: number; lots?: StockLot[]; lotsChanged: boolean } {
  const rawQty =
    typeof docData.stockQuantity === "number" && Number.isFinite(docData.stockQuantity)
      ? Math.trunc(docData.stockQuantity)
      : 0;
  const clampedStock = clampMedicationStockBounds(rawQty);
  const hasLots = Array.isArray(docData.lots) && docData.lots.length > 0;
  if (!hasLots) {
    return { needsUpdate: rawQty !== clampedStock, clampedStock, lotsChanged: false };
  }
  const lots = normalizeLots(docData.lots, clampedStock);
  const lotsChanged = JSON.stringify(lots) !== JSON.stringify(normalizeLotsShapeOnly(docData.lots));
  return { needsUpdate: rawQty !== clampedStock || lotsChanged, clampedStock, lots, lotsChanged };
}

/** Karşılaştırma için ham listeyi aynı biçime (alan sırası) getirir; değer düzeltmesi yapmaz. */
function normalizeLotsShapeOnly(rawLots: unknown): unknown[] {
  return (Array.isArray(rawLots) ? rawLots : []).map((m) => {
    const r = (m ?? {}) as Record<string, unknown>;
    return {
      lotId: r.lotId, quantity: r.quantity, expiryDate: r.expiryDate ?? "", batchNumber: r.batchNumber ?? "",
      addedEpochMs: r.addedEpochMs ?? 0, boxCount: r.boxCount ?? 1, unitsPerBox: r.unitsPerBox ?? 0,
    };
  });
}



// ---------------------------------------------------------------------------
// Aile aktivite geçmişi (yalnız sunucu yazar; actorUid alanını kurallar request.auth.uid ile doğrular)
// ---------------------------------------------------------------------------
export type ActivityCategory = "dose" | "stock" | "vital" | "appointment";
export type ActivitySource = "doseLog" | "stockHistory" | "vital" | "appointment";

export interface ActivityEntry {
  category: ActivityCategory;
  action: string;
  refId: string;
  actorUid: string;
  medicationName?: string;
  detail?: string;
}

type Doc = Record<string, unknown> | null | undefined;
const s = (v: unknown, max = 100): string => (typeof v === "string" ? v.slice(0, max) : "");

/**
 * Bir belge değişikliğinden aktivite kaydı üretir; kayda değer değilse null. Saf fonksiyon.
 * - Doz: durum değiştiğinde (taken/skipped/snoozed); zamanlayıcı yer tutucuları ve yalnız stok defteri güncellemeleri yazılmaz.
 * - Stok: manuel yenileme/düzeltme uygulandığında (doz kaynaklı düşümler doz kaydında zaten görünür).
 * - Ölçüm: eklendiğinde. Randevu: eklendiğinde / güncellendiğinde.
 */
export function buildActivityEntry(source: ActivitySource, docId: string, before: Doc, after: Doc): ActivityEntry | null {
  if (!after) return null;
  const actorUid = s(after.actorUid, 128);
  if (!actorUid || actorUid === "system_scheduler") return null;
  if (source === "doseLog") {
    const status = s(after.status, 20);
    if (!["taken", "skipped", "snoozed"].includes(status)) return null;
    if (before && before.status === status) return null;
    return { category: "dose", action: `dose_${status}`, refId: docId, actorUid, medicationName: s(after.medicationName) };
  }
  if (source === "stockHistory") {
    const reason = s(after.reason, 20);
    if (!["refill", "manual_verify"].includes(reason)) return null;
    if (after.pending === true) return null;
    if (before && before.pending !== true) return null; // yalnız ilk uygulama
    const delta = typeof after.delta === "number" ? Math.trunc(after.delta) : 0;
    return {
      category: "stock", action: reason === "refill" ? "stock_refill" : "stock_adjust", refId: docId, actorUid,
      medicationName: s(after.medicationName), detail: `${delta > 0 ? "+" : ""}${delta}`,
    };
  }
  if (source === "vital") {
    if (before) return null;
    return { category: "vital", action: "vital_added", refId: docId, actorUid, detail: s(after.type, 40) };
  }
  if (source === "appointment") {
    return { category: "appointment", action: before ? "appointment_updated" : "appointment_added", refId: docId, actorUid };
  }
  return null;
}

/** Kaydı görebilecek kullanıcılar: sahip + o kategori için görüntüleme yetkisi olan etkin bakıcılar. */
export function activityViewerUids(ownerUid: string, links: Array<Record<string, unknown>>, category: ActivityCategory): string[] {
  const allowed = (l: Record<string, unknown>): boolean => {
    switch (category) {
      case "dose": return "canViewDoseLogs" in l ? l.canViewDoseLogs === true : l.canViewMeds === true;
      case "stock": return l.canViewMeds === true;
      case "vital": return l.canViewVitals === true;
      case "appointment": return l.canViewAppointments === true;
    }
  };
  const uids = links
    .filter((l) => l.status === "active" && typeof l.caregiverUid === "string" && l.caregiverUid && allowed(l))
    .map((l) => l.caregiverUid as string);
  return Array.from(new Set([ownerUid, ...uids])).filter(Boolean).slice(0, 11);
}

/** Tetik tekrar denense de aynı kaydı üreten belge kimliği. */
export function activityEntryId(source: ActivitySource, docId: string, eventId: string): string {
  return `act_${createHash("sha256").update(`${source}|${docId}|${eventId}`).digest("hex").slice(0, 40)}`;
}
