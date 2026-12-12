package com.careloop.shared.platform

import com.careloop.shared.compat.System
import com.careloop.shared.compat.TimeZone
import com.careloop.shared.i18n.LocalizedStrings
import com.careloop.shared.logic.MedicationScheduleHelper
import com.careloop.shared.model.Appointment
import com.careloop.shared.model.Medication
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import com.google.firebase.serialization.setData
import kotlinx.coroutines.tasks.await

/**
 * Android NotificationScheduler'ın iOS karşılığı. Android'deki aşamalar korunur:
 * 0 = doz zamanı, 1 = onaylanmadıysa ikinci hatırlatma (escalationMinutes sonra).
 * Bakım veren uyarısı (aşama 2) sunucuda (Cloud Functions) üretilir.
 * iOS en fazla 64 bekleyen bildirim tutar; her yuvanın yalnız bir sonraki zamanı planlanır ve
 * uygulama her açıldığında/veri değiştiğinde yeniden planlanır.
 */
object NotificationScheduler {
    /** Bildirim metinleri için geçerli dil; uygulama kökü ayarlar. */
    var strings: LocalizedStrings? = null
    var hideMedNamesOnLockScreen: Boolean = false

    private fun medPrefix(medId: String) = "med_${medId}_"
    private fun slotPrefix(medId: String, slotIndex: Int) = "med_${medId}_s${slotIndex}_"
    private fun apptPrefix(apptId: String) = "appt_${apptId}_"

    fun ensureChannels(context: Context) {}

    fun computeNextTriggerEpochMs(medication: Medication, timeStr: String, nowEpochMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Long? =
        MedicationScheduleHelper.computeNextTriggerEpochMs(medication = medication, timeStr = timeStr, nowEpochMs = nowEpochMs, timeZone = timeZone)

    fun rescheduleAllActiveReminders(context: Context, medications: List<Medication>, ownerUid: String? = null, persistLocalSnapshot: Boolean = true) {
        if (persistLocalSnapshot) ReminderScheduleStore.saveMedications(medications)
        LocalNotifications.cancelWithPrefix("med_")
        medications.forEach { scheduleMedicationReminders(context, it, persistLocalSnapshot = false) }
    }

    fun scheduleMedicationReminders(context: Context, medication: Medication, nowEpochMs: Long = System.currentTimeMillis(), persistLocalSnapshot: Boolean = true) {
        if (medication.id.isBlank()) return
        LocalNotifications.cancelWithPrefix(medPrefix(medication.id))
        if (persistLocalSnapshot) ReminderScheduleStore.upsertMedication(medication)
        if (!medication.active || medication.archived || !medication.reminderEnabled || medication.frequencyType == "as_needed") return
        medication.scheduledTimes.take(12).forEachIndexed { slot, time ->
            scheduleSlot(medication, time, slot, nowEpochMs)
        }
    }

    private fun scheduleSlot(medication: Medication, timeStr: String, slotIndex: Int, afterEpochMs: Long) {
        val trigger = computeNextTriggerEpochMs(medication, timeStr, afterEpochMs) ?: return
        val dateKey = MedicationScheduleHelper.dateKeyForEpochMs(trigger, TimeZone.getDefault())
        val prefix = slotPrefix(medication.id, slotIndex)
        val data = mapOf("medId" to medication.id, "patientId" to medication.patientId, "timeStr" to timeStr, "slotIndex" to slotIndex.toString())
        LocalNotifications.schedule("${prefix}${dateKey}_0", trigger, title(medication, 0), body(medication, timeStr, 0), data)
        val escalation = medication.escalationMinutes.coerceIn(5L, 240L)
        LocalNotifications.schedule("${prefix}${dateKey}_1", trigger + escalation * 60_000L, title(medication, 1), body(medication, timeStr, 1), data)
    }

    private fun title(m: Medication, stage: Int): String {
        val s = strings
        val base = s?.get("reminder_title") ?: "CareLoop"
        return if (hideMedNamesOnLockScreen) base else "$base: ${m.name} (${m.dosage})"
    }

    private fun body(m: Medication, timeStr: String, stage: Int): String {
        val s = strings ?: return timeStr
        if (hideMedNamesOnLockScreen) return s.get("lockscreen_hidden_body")
        return if (stage == 0) "${s.get("reminder_time_now")} • ${s.get("status_not_confirmed")}" else s.get("reminder_not_confirmed_notice")
    }

    /** Doz onaylanınca o günkü ikinci hatırlatma kaldırılır ve yuvanın sonraki zamanı planlanır. */
    fun onDoseSlotConfirmed(
        context: Context,
        medication: Medication,
        timeStr: String,
        slotIndex: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        dateKey: String = MedicationScheduleHelper.dateKeyForEpochMs(nowEpochMs, timeZone)
    ) {
        LocalNotifications.cancelWithPrefix("${slotPrefix(medication.id, slotIndex)}${dateKey}_")
        if (!medication.active || medication.archived || !medication.reminderEnabled || medication.frequencyType == "as_needed") return
        val endOfDay = MedicationScheduleHelper.computeNextTriggerEpochMs(medication, timeStr, nowEpochMs, timeZone)
            ?.let { if (MedicationScheduleHelper.dateKeyForEpochMs(it, timeZone) == dateKey) it + 60_000L else nowEpochMs } ?: nowEpochMs
        scheduleSlot(medication, timeStr, slotIndex, endOfDay)
    }

    fun scheduleSnooze(context: Context, medId: String, patientId: String, medName: String, dosage: String, timeStr: String, minutes: Int) {
        val s = strings
        val title = if (hideMedNamesOnLockScreen) s?.get("reminder_title") ?: "CareLoop" else "${s?.get("reminder_title") ?: "CareLoop"}: $medName ($dosage)"
        val body = if (hideMedNamesOnLockScreen) s?.get("lockscreen_hidden_body").orEmpty() else s?.get("reminder_time_now").orEmpty()
        LocalNotifications.schedule(
            "med_${medId}_snooze_${System.currentTimeMillis()}",
            System.currentTimeMillis() + minutes.coerceIn(1, 240) * 60_000L, title, body,
            mapOf("medId" to medId, "patientId" to patientId, "timeStr" to timeStr)
        )
    }

    fun cancelMedicationReminders(context: Context, medId: String, removeFromStore: Boolean = true) {
        LocalNotifications.cancelWithPrefix(medPrefix(medId))
        if (removeFromStore) ReminderScheduleStore.removeMedication(medId)
    }

    fun cancelDoseSlotReminders(context: Context, medId: String, slotIndex: Int) {
        LocalNotifications.cancelWithPrefix(slotPrefix(medId, slotIndex))
    }

    fun rescheduleAllActiveAppointments(context: Context, appointments: List<Appointment>, ownerUid: String? = null, persistLocalSnapshot: Boolean = true) {
        LocalNotifications.cancelWithPrefix("appt_")
        appointments.forEach { scheduleAppointmentReminders(context, it, persistLocalSnapshot = persistLocalSnapshot) }
    }

    fun scheduleAppointmentReminders(context: Context, appointment: Appointment, nowEpochMs: Long = System.currentTimeMillis(), persistLocalSnapshot: Boolean = true) {
        if (appointment.id.isBlank()) return
        LocalNotifications.cancelWithPrefix(apptPrefix(appointment.id))
        if (appointment.completed || !appointment.reminderEnabled || appointment.appointmentEpochMs <= nowEpochMs) return
        val s = strings
        val title = s?.get("appointments") ?: "CareLoop"
        val body = if (hideMedNamesOnLockScreen) s?.get("lockscreen_hidden_body").orEmpty()
            else listOf(appointment.doctorName, appointment.clinicName).filter { it.isNotBlank() }.joinToString(" • ")
        val data = mapOf("apptId" to appointment.id, "patientId" to appointment.patientId)
        val dayBefore = appointment.appointmentEpochMs - 24L * 3600_000L
        if (dayBefore > nowEpochMs) LocalNotifications.schedule("${apptPrefix(appointment.id)}0", dayBefore, title, body, data)
        val hourBefore = appointment.appointmentEpochMs - 3600_000L
        val quarterBefore = appointment.appointmentEpochMs - 15L * 60_000L
        val near = when {
            hourBefore > nowEpochMs -> hourBefore
            quarterBefore > nowEpochMs -> quarterBefore
            else -> appointment.appointmentEpochMs
        }
        if (near > nowEpochMs) LocalNotifications.schedule("${apptPrefix(appointment.id)}1", near, title, body, data)
    }

    fun cancelAppointmentReminders(context: Context, apptId: String, removeFromStore: Boolean = true) {
        LocalNotifications.cancelWithPrefix(apptPrefix(apptId))
    }
}

data class NotificationHealthStatus(
    val notificationsEnabled: Boolean,
    val exactAlarmsAllowed: Boolean,
    val batteryOptimizationIgnored: Boolean
)

object NotificationPrivacyStore {
    private val store by lazy { KeyValueStore("notification_privacy") }
    private var lastAuthorized = true

    fun setHideMedNames(context: Context, uid: String?, enabled: Boolean) {
        store.putBoolean("hide_${uid.orEmpty()}", enabled)
        NotificationScheduler.hideMedNamesOnLockScreen = enabled
    }

    fun isHideMedNamesEnabled(context: Context, uid: String? = null): Boolean = store.getBoolean("hide_${uid.orEmpty()}", false)

    fun clearAll(context: Context) {
        store.clear()
        NotificationScheduler.hideMedNamesOnLockScreen = false
    }

    /** iOS'ta tam zamanlı alarm ve pil iyileştirmesi kavramı yoktur; yalnız bildirim izni denetlenir. */
    fun evaluateNotificationHealth(context: Context): NotificationHealthStatus {
        LocalNotifications.checkAuthorized { lastAuthorized = it }
        return NotificationHealthStatus(notificationsEnabled = lastAuthorized, exactAlarmsAllowed = true, batteryOptimizationIgnored = true)
    }
}

/** Planlanan ilaçların yerel anlık görüntüsü (bildirim ayarları ekranı için). */
object ReminderScheduleStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val store by lazy { KeyValueStore("reminder_schedule") }
    private val cache = linkedMapOf<String, Medication>()

    fun saveMedications(medications: List<Medication>) {
        cache.clear(); medications.forEach { if (it.id.isNotBlank()) cache[it.id] = it }
        store.putString("med_ids", cache.keys.joinToString(","))
    }
    fun upsertMedication(medication: Medication) { if (medication.id.isNotBlank()) cache[medication.id] = medication }
    fun removeMedication(medId: String) { cache.remove(medId) }
    fun loadAllMedications(context: Context): List<Medication> = cache.values.toList()
    fun clearAll(context: Context) { cache.clear(); store.clear() }
}

object ConnectivityObserver {
    fun isCurrentlyOnline(context: Context): Boolean { Connectivity.start(); return Connectivity.online.value }
    fun observeOnlineStatus(context: Context): Flow<Boolean> { Connectivity.start(); return Connectivity.online }
}

/** FCM jetonunu Firestore'a kaydeder (users/{uid}/fcmTokens; platform = "ios"). */
object FcmTokenRegistrar {
    private val prefs by lazy { KeyValueStore("careloop_fcm_meta") }
    private const val KEY_LAST_TOKEN_ID = "last_fcm_token_id"

    fun tokenDocId(token: String): String =
        com.careloop.shared.security.Crypto.hex(com.careloop.shared.security.Crypto.sha256(token.encodeToByteArray()).copyOf(20))

    suspend fun registerCurrentToken(context: Context) {
        val bridge = Host.bridge ?: return
        val token = kotlinx.coroutines.suspendCancellableCoroutine<String?> { c -> bridge.fcmToken { c.resumeWith(Result.success(it)) } }
        if (!token.isNullOrBlank()) saveTokenForCurrentUser(context, token)
    }

    suspend fun saveTokenForCurrentUser(context: Context, token: String) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (token.length < 20) return
        runCatching {
            val docId = tokenDocId(token)
            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("users").document(uid).collection("fcmTokens").document(docId)
                .setData(mapOf(
                    "token" to token.take(512),
                    "platform" to "ios",
                    "appVersion" to AppInfo.versionName.take(32),
                    "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                )).await()
            prefs.putString(KEY_LAST_TOKEN_ID, docId)
        }.onFailure { com.careloop.shared.data.Log.w("CareLoopFcm", "FCM jetonu yazılamadı: ${it::class.simpleName}") }
    }

    suspend fun unregisterCurrentToken(context: Context) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        val tokenId = prefs.getString(KEY_LAST_TOKEN_ID) ?: return
        runCatching {
            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("users").document(uid).collection("fcmTokens").document(tokenId).delete().await()
            prefs.remove(KEY_LAST_TOKEN_ID)
            Host.bridge?.deleteFcmToken()
        }
    }

    fun clearLocalCache(context: Context) = prefs.clear()
}

object AppInfo {
    var versionName: String = "1.0.0"
}
