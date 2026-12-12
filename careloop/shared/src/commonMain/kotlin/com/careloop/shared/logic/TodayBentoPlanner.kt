package com.careloop.shared.logic

import com.careloop.shared.compat.Calendar
import com.careloop.shared.compat.SimpleDateFormat
import com.careloop.shared.compat.System
import com.careloop.shared.compat.TimeZone
import com.careloop.shared.compat.format
import com.careloop.shared.i18n.SupportedLanguage
import com.careloop.shared.model.Appointment
import com.careloop.shared.model.DoseLog
import com.careloop.shared.model.DoseStatus
import com.careloop.shared.model.Medication
import com.careloop.shared.model.PatientProfile
import com.careloop.shared.model.UiMode

data class ScheduledDoseItem(
    val medication: Medication,
    val scheduledTime: String,
    val slotIndex: Int,
    val log: DoseLog?,
    val status: DoseStatus
)

enum class DayAdherenceMarker {
    NONE,
    SCHEDULED,
    ALL_TAKEN,
    ALL_SKIPPED,
    ATTENTION
}

data class WeekDayItem(
    val dateKey: String,
    val isoDow: Int,
    val shortDayName: String,
    val dayOfMonth: String,
    val isToday: Boolean,
    val offsetFromToday: Int,
    val marker: DayAdherenceMarker
)

object TodayBentoPlanner {

    fun buildScheduledDosesForDate(
        medications: List<Medication>,
        doseLogs: List<DoseLog>,
        dateKey: String,
        isoDow: Int
    ): List<ScheduledDoseItem> {
        val scheduledItems = medications
            .filter { MedicationScheduleHelper.isMedicationScheduledOnDate(it, dateKey, isoDow) }
            .flatMap { med ->
                med.scheduledTimes.mapIndexed { idx, timeStr ->
                    val log = doseLogs.firstOrNull {
                        it.medicationId == med.id && it.dateKey == dateKey && it.scheduledTime == timeStr
                    }
                    val status = DoseStatus.fromRaw(log?.status)
                    ScheduledDoseItem(med, timeStr, idx, log, status)
                }
            }
        val coveredKeys = scheduledItems
            .mapTo(mutableSetOf()) { "${it.medication.id}_${it.scheduledTime}" }

        // Preserve historical / archived / as-needed dose logs already recorded on this dateKey
        val extraLoggedItems = doseLogs
            .filter { it.dateKey == dateKey && "${it.medicationId}_${it.scheduledTime}" !in coveredKeys }
            .map { log ->
                val med = medications.firstOrNull { it.id == log.medicationId }
                    ?: Medication(
                        id = log.medicationId,
                        patientId = log.patientId,
                        ownerUid = log.ownerUid,
                        name = log.medicationName.ifBlank { "Medication" },
                        dosage = log.dosage,
                        active = false
                    )
                val slotIdx = med.scheduledTimes.indexOf(log.scheduledTime).coerceAtLeast(0)
                ScheduledDoseItem(
                    medication = med,
                    scheduledTime = log.scheduledTime.ifBlank { "00:00" },
                    slotIndex = slotIdx,
                    log = log,
                    status = DoseStatus.fromRaw(log.status)
                )
            }

        return (scheduledItems + extraLoggedItems).sortedBy { it.scheduledTime }
    }

    fun buildCurrentWeekDays(
        nowEpochMs: Long,
        language: SupportedLanguage,
        medications: List<Medication>,
        doseLogs: List<DoseLog>,
        canViewDoseStatus: Boolean,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<WeekDayItem> {
        val todayKey = MedicationScheduleHelper.dateKeyForEpochMs(nowEpochMs, timeZone)
        val todayIso = MedicationScheduleHelper.isoDayOfWeek(nowEpochMs, timeZone)
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -(todayIso - 1))
        }
        val dayNameFormat = SimpleDateFormat("EEE", language.toJavaLocale()).apply {
            this.timeZone = timeZone
        }
        val dayNumFormat = SimpleDateFormat("d", language.toJavaLocale()).apply {
            this.timeZone = timeZone
        }

        return (0..6).map { idx ->
            val dayCal = (cal.clone() as Calendar).apply {
                if (idx > 0) add(Calendar.DAY_OF_YEAR, idx)
            }
            val dateMs = dayCal.timeInMillis
            val dateKey = MedicationScheduleHelper.dateKeyForEpochMs(dateMs, timeZone)
            val isoDow = idx + 1
            val offsetFromToday = isoDow - todayIso

            val doses = buildScheduledDosesForDate(medications, doseLogs, dateKey, isoDow)
            val marker = when {
                doses.isEmpty() || !canViewDoseStatus -> DayAdherenceMarker.NONE
                offsetFromToday > 0 -> DayAdherenceMarker.SCHEDULED
                doses.any { it.status == DoseStatus.NOT_CONFIRMED } -> DayAdherenceMarker.ATTENTION
                doses.all { it.status == DoseStatus.SKIPPED } -> DayAdherenceMarker.ALL_SKIPPED
                doses.all { it.status == DoseStatus.TAKEN || it.status == DoseStatus.SKIPPED } &&
                    doses.any { it.status == DoseStatus.TAKEN } -> DayAdherenceMarker.ALL_TAKEN
                else -> DayAdherenceMarker.SCHEDULED
            }

            WeekDayItem(
                dateKey = dateKey,
                isoDow = isoDow,
                shortDayName = dayNameFormat.format(dayCal.time).replace(".", "").take(4),
                dayOfMonth = RegionalFormatter.wrapLtrIfRtl(dayNumFormat.format(dayCal.time), language),
                isToday = dateKey == todayKey,
                offsetFromToday = offsetFromToday,
                marker = marker
            )
        }
    }

    fun findNextDueDose(
        doses: List<ScheduledDoseItem>,
        nowEpochMs: Long = System.currentTimeMillis()
    ): ScheduledDoseItem? {
        return doses.firstOrNull { it.status == DoseStatus.NOT_CONFIRMED }
            ?: doses.firstOrNull {
                it.status == DoseStatus.SNOOZED &&
                    (it.log?.snoozeUntilEpochMs ?: 0L) in 1L..nowEpochMs
            }
            ?: doses.firstOrNull { it.status == DoseStatus.UPCOMING }
            ?: doses.firstOrNull { it.status == DoseStatus.SNOOZED }
    }

    fun computeAdherence(doses: List<ScheduledDoseItem>): Pair<Int, Int> {
        if (doses.isEmpty()) return 0 to 0
        val taken = doses.count { it.status == DoseStatus.TAKEN }
        val pct = (taken * 100) / doses.size
        return pct to taken
    }

    fun lowStockMedications(medications: List<Medication>): List<Medication> {
        return medications
            .filter { it.active && it.stockQuantity <= it.lowStockThreshold }
            .sortedBy { it.stockQuantity }
    }
}

