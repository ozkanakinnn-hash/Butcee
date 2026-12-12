package com.careloop.shared.model

import com.google.firebase.Timestamp
import com.google.firebase.serialization.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.serialization.IgnoreExtraProperties
import com.google.firebase.serialization.ServerTimestamp
import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class UiMode(val value: String) {
    SIMPLE("simple"),
    STANDARD("standard"),
    CHILD("child");

    companion object {
        fun fromRaw(raw: String?): UiMode =
            entries.firstOrNull { it.value == raw } ?: STANDARD
    }
}

enum class DoseStatus(val value: String) {
    TAKEN("taken"),
    UPCOMING("upcoming"),
    SNOOZED("snoozed"),
    SKIPPED("skipped"),
    NOT_CONFIRMED("not_confirmed");

    companion object {
        fun fromRaw(raw: String?): DoseStatus =
            entries.firstOrNull { it.value == raw } ?: UPCOMING
    }
}

enum class VitalType(val value: String) {
    BLOOD_PRESSURE("blood_pressure"),
    BLOOD_GLUCOSE("blood_glucose"),
    HEART_RATE("heart_rate"),
    SPO2("spo2"),
    TEMPERATURE("temperature"),
    WEIGHT("weight"),
    HEIGHT("height"),
    BMI("bmi"),
    SLEEP_HOURS("sleep_hours");

    companion object {
        fun fromRaw(raw: String?): VitalType =
            entries.firstOrNull { it.value == raw } ?: BLOOD_PRESSURE
    }
}

@Serializable
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val birthDate: String = "",
    val locale: String = "en",
    val followDeviceLocale: Boolean = true,
    val themeMode: String = "system",
    val uiMode: String = "standard",
    val use24Hour: Boolean = true,
    val tempUnit: String = "C",
    val glucoseUnit: String = "mg_dl",
    val weightUnit: String = "kg",
    val currencyCode: String = "USD",
    val timezone: String = "UTC",
    val subscriptionTier: String = "free",
    @SerialName("isPremium")
    val isPremium: Boolean = false,
    val subscriptionStatus: String = "free",
    val subscriptionPlatform: String = "none",
    val trialStartedAt: @Contextual Timestamp? = null,
    val trialEndsAt: @Contextual Timestamp? = null,
    val subscriptionExpiresAt: @Contextual Timestamp? = null,
    val trialConsumed: Boolean = false,
    val entitlementUpdatedAt: @Contextual Timestamp? = null,
    val hideMedNamesOnLockScreen: Boolean = false,
    // Deprecated legacy read-only fallback; new PINs are hashed in Keystore-backed ChildPinSecurityManager
    val childLockPin: String = "",
    val activePatientId: String = "",
    val onboardingCompleted: Boolean = false,
    @ServerTimestamp val createdAt: @Contextual Timestamp? = null,
    @ServerTimestamp val updatedAt: @Contextual Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to userId,
            "displayName" to displayName.take(80),
            "email" to email.take(160).ifBlank { null },
            "photoUrl" to photoUrl.take(500).ifBlank { null },
            "birthDate" to birthDate.take(32).ifBlank { null },
            "locale" to locale,
            "followDeviceLocale" to followDeviceLocale,
            "themeMode" to themeMode,
            "uiMode" to uiMode,
            "use24Hour" to use24Hour,
            "tempUnit" to tempUnit,
            "glucoseUnit" to glucoseUnit,
            "weightUnit" to weightUnit,
            "currencyCode" to currencyCode.take(10),
            "timezone" to timezone.take(80),
            "subscriptionTier" to "free",
            "isPremium" to false,
            "subscriptionStatus" to "free",
            "subscriptionPlatform" to "none",
            "trialConsumed" to false,
            "hideMedNamesOnLockScreen" to hideMedNamesOnLockScreen,
            "activePatientId" to activePatientId.take(128).ifBlank { null },
            "onboardingCompleted" to onboardingCompleted,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return raw.filterValues { it != null }.mapValues { it.value!! }
    }
}

@Serializable
@IgnoreExtraProperties
data class FamilySpace(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val name: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: @Contextual Timestamp? = null,
    @ServerTimestamp val updatedAt: @Contextual Timestamp? = null
)

@Serializable
@IgnoreExtraProperties
data class PatientProfile(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val familySpaceId: String = "",
    val fullName: String = "",
    val birthDate: String = "",
    val photoUri: String = "",
    val uiMode: String = "standard",
    val caregiverUids: List<String> = emptyList(),
    val authorizedUids: List<String> = emptyList(),
    val waterGoalMl: Long = 2000L,
    val walkGoalMin: Long = 30L,
    val bpSysMax: Long = 140L,
    val bpDiaMax: Long = 90L,
    val glucoseMaxMgDl: Long = 180L,
    val spo2Min: Long = 94L,
    val tempMaxC: Double = 37.8,
    @ServerTimestamp val createdAt: @Contextual Timestamp? = null,
    @ServerTimestamp val updatedAt: @Contextual Timestamp? = null
)

@Serializable
@IgnoreExtraProperties
data class CaregiverPermissionSet(
    val canViewMeds: Boolean = true,
    val canEditMeds: Boolean = false,
    val canViewDoseLogs: Boolean = true,
    val canViewVitals: Boolean = true,
    val canViewAppointments: Boolean = true,
    val canViewReports: Boolean = true,
    val canReceiveAlerts: Boolean = true,
    val canViewEmergencyCard: Boolean = false,
    // Ayrıntılı yetkiler (varsayılan: kapalı = minimum erişim)
    val canConfirmDoses: Boolean = false,
    val canManageStock: Boolean = false,
    val canAddVitals: Boolean = false,
    val canManageAppointments: Boolean = false,
    val canViewSymptoms: Boolean = false
)

@Serializable
@IgnoreExtraProperties
data class CaregiverLink(
    @DocumentId val id: String = "",
    val patientId: String = "",
    val patientOwnerUid: String = "",
    val caregiverUid: String = "",
    val caregiverName: String = "",
    val caregiverEmail: String = "",
    val patientName: String = "",
    val familySpaceId: String = "",
    val inviteId: String = "",
    val relationLabel: String = "",
    val status: String = "active",
    val canViewMeds: Boolean = true,
    val canEditMeds: Boolean = false,
    val canViewDoseLogs: Boolean = true,
    val canViewVitals: Boolean = true,
    val canViewAppointments: Boolean = true,
    val canViewReports: Boolean = true,
    val canReceiveAlerts: Boolean = true,
    val canViewEmergencyCard: Boolean = false,
    /** null = eski kayıt; etkin değer [CaregiverPermissionResolver] ile eski yetkilerden türetilir. */
    val canConfirmDoses: Boolean? = null,
    val canManageStock: Boolean? = null,
    val canAddVitals: Boolean? = null,
    val canManageAppointments: Boolean? = null,
    val canViewSymptoms: Boolean? = null,
    @ServerTimestamp val createdAt: @Contextual Timestamp? = null,
    @ServerTimestamp val updatedAt: @Contextual Timestamp? = null
)

@Serializable
@IgnoreExtraProperties
data class Invitation(
    @DocumentId val id: String = "",
    val inviterUid: String = "",
    val inviterName: String = "",
    val familySpaceId: String = "",
    val patientId: String = "",
    val patientName: String = "",
    val inviteType: String = "caregiver_to_patient",
    val targetEmail: String = "",
    val relationLabel: String = "",
    val status: String = "pending",
    val acceptedByUid: String = "",
    val canViewMeds: Boolean = true,
    val canEditMeds: Boolean = false,
    val canViewDoseLogs: Boolean = true,
    val canViewVitals: Boolean = true,
    val canViewAppointments: Boolean = true,
    val canViewReports: Boolean = true,
    val canReceiveAlerts: Boolean = true,
    val canViewEmergencyCard: Boolean = false,
    /** null = eski kayıt; etkin değer [CaregiverPermissionResolver] ile eski yetkilerden türetilir. */
    val canConfirmDoses: Boolean? = null,
    val canManageStock: Boolean? = null,
    val canAddVitals: Boolean? = null,
    val canManageAppointments: Boolean? = null,
    val canViewSymptoms: Boolean? = null,
    val expiresAt: @Contextual Timestamp? = null,
    @ServerTimestamp val createdAt: @Contextual Timestamp? = null,
    @ServerTimestamp val updatedAt: @Contextual Timestamp? = null
)

@Serializable
@IgnoreExtraProperties
data class MedicationLot(
    val lotId: String = "",
    val quantity: Long = 0L,
    val expiryDate: String = "",
    val batchNumber: String = "",
    val addedEpochMs: Long = 0L,
    val boxCount: Long = 1L,
    val unitsPerBox: Long = 0L
)

@Serializable
@IgnoreExtraProperties
data class Medication(
    @DocumentId val id: String = "",
    val patientId: String = "",
    val ownerUid: String = "",
    val authorizedUids: List<String> = emptyList(),
    val name: String = "",
    val dosage: String = "",
    val dosageUnit: String = "mg",
    val medType: String = "tablet",
    val shapeType: String = "pill_oval",
    val colorToken: String = "teal",
    val appearanceTag: String = "",
    val frequencyType: String = "daily",
    val scheduledTimes: List<String> = listOf("09:00"),
    val daysOfWeek: List<Long> = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L),
    val startDate: String = "",
    val endDate: String = "",
    val instructions: String = "",
    val photoUri: String = "",
    val boxCount: Long = 1L,
    val unitsPerBox: Long = 30L,
    val stockQuantity: Long = 30L,
    val lowStockThreshold: Long = 5L,
    val doseAmountPerIntake: Long = 1L,
    val expiryDate: String = "",
    val batchNumber: String = "",
    val lots: List<MedicationLot> = emptyList(),
    val barcodeRaw: String = "",
    val barcodeFormat: String = "",
    val reminderEnabled: Boolean = true,
    val notifyCaregiverOnMiss: Boolean = true,
    val escalationMinutes: Long = 30L,
    val active: Boolean = true,
    val archived: Boolean = false,
    val archivedAtEpochMs: Long = 0L,
    /** Önceki kullanım planları: her biri `until` tarihinden (hariç) önceki günler için geçerliydi. */
    val scheduleHistory: List<SchedulePlanVersion> = emptyList(),
    @ServerTimestamp val createdAt: @Contextual Timestamp? = null,
    @ServerTimestamp val updatedAt: @Contextual Timestamp? = null
)

/** Geçmiş istatistikler için sürümlü plan kaydı; eski günler o gün geçerli olan planla hesaplanır. */
@Serializable
@IgnoreExtraProperties
data class SchedulePlanVersion(
    val until: String = "",
    val scheduledTimes: List<String> = emptyList(),
    val daysOfWeek: List<Long> = emptyList(),
    val frequencyType: String = "daily"
)

@Serializable
@IgnoreExtraProperties
data class DoseLog(
    @DocumentId val id: String = "",
    val patientId: String = "",
    val medicationId: String = "",
    val medicationName: String = "",
    val dosage: String = "",
    val ownerUid: String = "",
    val authorizedUids: List<String> = emptyList(),
    val dateKey: String = "",
    val scheduledTime: String = "",
    val scheduledEpochMs: Long = 0L,
    val status: String = "upcoming",
    val snoozeUntilEpochMs: Long = 0L,
    val actorUid: String = "",
    val note: String = "",
    /** Stok defteri: bu doz için stoktan düşülmüş miktar ve parti dağılımı (idempotent uzlaştırma). */
    val stockApplied: Long = 0L,
    val stockLots: Map<String, Long> = emptyMap(),
    val stockRev: Long = 0L,
    /** Çevrimdışı yazıldı, stok henüz uzlaştırılmadı. */
    val stockPending: Boolean = false,
    @ServerTimestamp val createdAt: @Contextual Timestamp? = null,
    @ServerTimestamp val updatedAt: @Contextual Timestamp? = null
)

@Serializable
@IgnoreExtraProperties
data class StockHistoryEntry(
    @DocumentId val id: String = "",
    val patientId: String = "",
    val medicationId: String = "",
    val medicationName: String = "",
    val ownerUid: String = "",
    val authorizedUids: List<String> = emptyList(),
    val delta: Long = 0L,
    val previousQuantity: Long = 0L,
    val newQuantity: Long = 0L,
    val reason: String = "initial",
    val opId: String = "",
    val actorUid: String = "",
    /** Çevrimdışı kuyruğa alınmış, henüz stoka uygulanmamış düzeltme. */
    val pending: Boolean = false,
    val targetQuantity: Long = -1L,
    @ServerTimestamp val createdAt: @Contextual Timestamp? = null
)

@Serializable
@IgnoreExtraProperties
data class VitalMeasurement(
    @DocumentId val id: String = "",
    val patientId: String = "",
    val ownerUid: String = "",
    val authorizedUids: List<String> = emptyList(),
    val type: String = "blood_pressure",
    val primaryValue: Double = 0.0,
    val secondaryValue: Double? = null,
    val unit: String = "mmHg",
    val source: String = "Manual",
    val note: String = "",
    val thresholdExceeded: Boolean = false,
    val measuredEpochMs: Long = 0L,
    val actorUid: String = "",
    @ServerTimestamp val createdAt: @Contextual Timestamp? = null,
    @ServerTimestamp val updatedAt: @Contextual Timestamp? = null
)

@Serializable
@IgnoreExtraProperties
data class AppointmentChecklistItem(
    val id: String = "",
    val label: String = "",
    val checked: Boolean = false
)

@Serializable
@IgnoreExtraProperties
data class Appointment(
    @DocumentId val id: String = "",
    val patientId: String = "",
    val ownerUid: String = "",
    val authorizedUids: List<String> = emptyList(),
    val doctorName: String = "",
    val clinicName: String = "",
    val address: String = "",
    val specialty: String = "",
    val appointmentEpochMs: Long = 0L,
    val nextCheckupDate: String = "",
    val notes: String = "",
    val questions: String = "",
    val prepChecklist: List<AppointmentChecklistItem> = emptyList(),
    val reminderEnabled: Boolean = true,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: @Contextual Timestamp? = null,
    @ServerTimestamp val updatedAt: @Contextual Timestamp? = null
)

@Serializable
@IgnoreExtraProperties
data class SymptomMoodLog(
    @DocumentId val id: String = "",
    val patientId: String = "",
    val ownerUid: String = "",
    val authorizedUids: List<String> = emptyList(),
    val mood: String = "normal", // very_good, good, normal, bad, very_bad
    val symptoms: List<String> = emptyList(), // headache, fatigue, dizziness, nausea, pain, sleep_problem, appetite_change, other
    val otherSymptomText: String = "",
    val severity: Long = 1L, // 1..5
    val recordedEpochMs: Long = 0L,
    val note: String = "",
    val actorUid: String = "",
    @ServerTimestamp val createdAt: @Contextual Timestamp? = null,
    @ServerTimestamp val updatedAt: @Contextual Timestamp? = null
)

@Serializable
@IgnoreExtraProperties
data class DailyRoutineLog(
    @DocumentId val id: String = "",
    val patientId: String = "",
    val ownerUid: String = "",
    val authorizedUids: List<String> = emptyList(),
    val dateKey: String = "",
    val waterMl: Long = 0L,
    val walkMinutes: Long = 0L,
    val activityDone: Boolean = false,
    val activityNote: String = "",
    @ServerTimestamp val createdAt: @Contextual Timestamp? = null,
    @ServerTimestamp val updatedAt: @Contextual Timestamp? = null
)

@Serializable
@IgnoreExtraProperties
data class EmergencyCard(
    @DocumentId val id: String = "",
    val patientId: String = "",
    val ownerUid: String = "",
    val contactName: String = "",
    val contactPhone: String = "",
    val contactRelation: String = "",
    val allergies: String = "",
    val healthNotes: String = "",
    val importantInfo: String = "",
    val sharedWithUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: @Contextual Timestamp? = null,
    @ServerTimestamp val updatedAt: @Contextual Timestamp? = null
)

@Serializable
@IgnoreExtraProperties
data class CaregiverAlert(
    @DocumentId val id: String = "",
    val patientId: String = "",
    val patientName: String = "",
    val ownerUid: String = "",
    val authorizedUids: List<String> = emptyList(),
    val alertType: String = "dose_not_confirmed",
    val referenceId: String = "",
    val title: String = "",
    val detail: String = "",
    val acknowledged: Boolean = false,
    @ServerTimestamp val createdAt: @Contextual Timestamp? = null,
    @ServerTimestamp val updatedAt: @Contextual Timestamp? = null
)


/**
 * Bakıcı yetkilerinin tek kaynağı. Ayrıntılı yetki alanı olmayan eski bağlantılarda Firestore kurallarıyla
 * aynı geriye dönük kural uygulanır: doz onayı ve stok = ilaç düzenleme; belirti/ruh hali = ölçümleri görme;
 * ölçüm ekleme ve randevu yönetimi = kapalı (eskiden yalnız sahip yazabiliyordu).
 */
object CaregiverPermissionResolver {
    fun confirmDoses(link: CaregiverLink): Boolean = link.canConfirmDoses ?: link.canEditMeds
    fun manageStock(link: CaregiverLink): Boolean = link.canManageStock ?: link.canEditMeds
    fun addVitals(link: CaregiverLink): Boolean = link.canAddVitals ?: false
    fun manageAppointments(link: CaregiverLink): Boolean = link.canManageAppointments ?: false
    fun viewSymptoms(link: CaregiverLink): Boolean = link.canViewSymptoms ?: link.canViewVitals
}

/** Aile aktivite geçmişi kaydı: yalnız Cloud Functions yazar; istemci salt okur. */
@Serializable
@IgnoreExtraProperties
data class ActivityLogEntry(
    @DocumentId val id: String = "",
    val category: String = "",
    val action: String = "",
    val refId: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val medicationName: String = "",
    val detail: String = "",
    val createdAt: @Contextual Timestamp? = null
)
