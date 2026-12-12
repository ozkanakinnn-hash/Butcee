package com.careloop.shared.logic

import com.careloop.shared.compat.System
import com.careloop.shared.compat.format
import com.careloop.shared.model.epochMillis

import com.careloop.shared.model.DoseLog
import com.careloop.shared.model.DoseStatus
import com.careloop.shared.model.Medication
import com.careloop.shared.model.PatientProfile
import com.careloop.shared.model.UiMode
import com.careloop.shared.model.VitalMeasurement
import com.careloop.shared.model.VitalType
import com.careloop.shared.compat.Calendar
import com.careloop.shared.compat.TimeZone
import kotlin.math.roundToInt

enum class StatsPeriod {
    TODAY,
    DAYS_7,
    DAYS_30,
    DAYS_90,
    CUSTOM
}

data class MedicationAdherenceBreakdown(
    val medicationId: String,
    val medicationName: String,
    val dosage: String,
    val scheduled: Int,
    val taken: Int,
    val skipped: Int,
    val snoozed: Int,
    val notConfirmed: Int,
    val pct: Int
) {
    val scheduledCount: Int get() = scheduled
    val takenCount: Int get() = taken
    val skippedCount: Int get() = skipped
    val snoozedCount: Int get() = snoozed
    val missedCount: Int get() = notConfirmed
    val adherencePercent: Int get() = pct
}

data class PeriodAdherenceSummary(
    val startEpochMs: Long,
    val endEpochMs: Long,
    val totalScheduled: Int,
    val taken: Int,
    val skipped: Int,
    val snoozed: Int,
    val notConfirmed: Int,
    val overallPct: Int,
    val dailyPoints: List<DayAdherencePoint>,
    val perMedication: List<MedicationAdherenceBreakdown>
) {
    val scheduledCount: Int get() = totalScheduled
    val takenCount: Int get() = taken
    val skippedCount: Int get() = skipped
    val snoozedCount: Int get() = snoozed
    val missedCount: Int get() = notConfirmed
    val adherencePercent: Int get() = overallPct
}

data class VitalSummaryStats(
    val type: String,
    val count: Int,
    val minPrimary: Double,
    val maxPrimary: Double,
    val avgPrimary: Double,
    val minSecondary: Double? = null,
    val maxSecondary: Double? = null,
    val avgSecondary: Double? = null,
    val latest: VitalMeasurement
)

object HealthAnalyticsCalculator {

    fun computePeriodBounds(
        period: StatsPeriod,
        nowEpochMs: Long = System.currentTimeMillis(),
        customStartEpochMs: Long? = null,
        customEndEpochMs: Long? = null,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Pair<Long, Long> {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfToday = cal.timeInMillis
        val endOfToday = Calendar.getInstance(timeZone).apply {
            timeInMillis = startOfToday
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        return when (period) {
            StatsPeriod.TODAY -> startOfToday to minOf(nowEpochMs, endOfToday)
            StatsPeriod.DAYS_7 -> {
                cal.add(Calendar.DAY_OF_YEAR, -6)
                cal.timeInMillis to nowEpochMs
            }
            StatsPeriod.DAYS_30 -> {
                cal.add(Calendar.DAY_OF_YEAR, -29)
                cal.timeInMillis to nowEpochMs
            }
            StatsPeriod.DAYS_90 -> {
                cal.add(Calendar.DAY_OF_YEAR, -89)
                cal.timeInMillis to nowEpochMs
            }
            StatsPeriod.CUSTOM -> {
                val s = customStartEpochMs ?: (startOfToday - 6L * 86_400_000L)
                val e = customEndEpochMs ?: nowEpochMs
                val normStart = minOf(s, e)
                val normEnd = minOf(maxOf(s, e), nowEpochMs)
                normStart to maxOf(normStart, normEnd)
            }
        }
    }

    /**
     * Deterministic medication adherence over [startEpochMs]..[endEpochMs].
     * Strictly excludes:
     * - `as_needed` medications and any logs linked to `as_needed` medications
     * - future not-yet-due doses (`slotEpochMs > nowEpochMs`)
     * Preserves historical logs of archived/completed medications in the requested window.
     */
    /**
     * O tarihte geçerli olan plan: tarih, kaydedilmiş bir eski planın `until` gününden önceyse o plan
     * kullanılır; plan değişikliği geçmiş günlerin istatistiklerini değiştirmez. Geçmiş kaydı olmayan eski
     * ilaçlarda güncel plan kullanılır (uydurma geçmiş üretilmez).
     */
    fun planForDate(med: Medication, dateKey: String): Medication {
        if (med.scheduleHistory.isEmpty()) return med
        val version = med.scheduleHistory
            .filter { MedicationScheduleHelper.isValidDateKey(it.until) }
            .sortedBy { it.until }
            .firstOrNull { dateKey < it.until } ?: return med
        return med.copy(
            scheduledTimes = version.scheduledTimes,
            daysOfWeek = version.daysOfWeek,
            frequencyType = version.frequencyType
        )
    }

    fun computePeriodAdherence(
        medications: List<Medication>,
        doseLogs: List<DoseLog>,
        startEpochMs: Long,
        endEpochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): PeriodAdherenceSummary {
        val effectiveStart = minOf(startEpochMs, endEpochMs)
        val effectiveEnd = minOf(maxOf(startEpochMs, endEpochMs), nowEpochMs)
        if (effectiveEnd < effectiveStart) {
            return PeriodAdherenceSummary(
                startEpochMs = effectiveStart,
                endEpochMs = effectiveEnd,
                totalScheduled = 0,
                taken = 0,
                skipped = 0,
                snoozed = 0,
                notConfirmed = 0,
                overallPct = 0,
                dailyPoints = emptyList(),
                perMedication = emptyList()
            )
        }

        val asNeededIds = medications.filter { it.frequencyType == "as_needed" }.map { it.id }.toSet()
        val schedulableMeds = medications.filter { it.frequencyType != "as_needed" }
        val medById = medications.associateBy { it.id }

        val validLogs = doseLogs.filter { log ->
            log.medicationId !in asNeededIds &&
                log.scheduledEpochMs in effectiveStart..effectiveEnd &&
                log.status != DoseStatus.UPCOMING.value
        }

        val earliestLogDateByMed = validLogs
            .filter { it.medicationId.isNotBlank() }
            .groupBy { it.medicationId }
            .mapValues { (_, list) ->
                list.minOf { log ->
                    log.dateKey.takeIf { MedicationScheduleHelper.isValidDateKey(it) }
                        ?: MedicationScheduleHelper.dateKeyForEpochMs(log.scheduledEpochMs, timeZone)
                }
            }

        data class MutableCounts(
            var name: String,
            var dosage: String,
            var scheduled: Int = 0,
            var taken: Int = 0,
            var skipped: Int = 0,
            var snoozed: Int = 0,
            var notConfirmed: Int = 0
        )

        val medCounts = linkedMapOf<String, MutableCounts>()
        val dayPointsMap = linkedMapOf<String, DayAdherencePoint>()
        val matchedLogIds = hashSetOf<String>()

        val startDayCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = effectiveStart
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endDateKey = MedicationScheduleHelper.dateKeyForEpochMs(effectiveEnd, timeZone)

        var safetyDays = 0
        val cursorCal = startDayCal.clone() as Calendar
        while (safetyDays < 370) {
            val dayMs = cursorCal.timeInMillis
            val dateKey = MedicationScheduleHelper.dateKeyForEpochMs(dayMs, timeZone)
            if (dateKey > endDateKey) break
            val isoDow = MedicationScheduleHelper.isoDayOfWeek(dayMs, timeZone)

            var dayScheduled = 0
            var dayTaken = 0
            var daySkipped = 0
            var dayMissed = 0

            schedulableMeds.forEach { currentMed ->
                val med = planForDate(currentMed, dateKey)
                if (med.frequencyType == "as_needed") return@forEach
                if (!MedicationScheduleHelper.isMedicationScheduledOnDate(med, dateKey, isoDow)) return@forEach
                val explicitStart = MedicationScheduleHelper.normalizeDigits(med.startDate).trim()
                    .takeIf { MedicationScheduleHelper.isValidDateKey(it) }
                if (explicitStart == null) {
                    val createdKey = med.createdAt?.epochMillis?.let {
                        MedicationScheduleHelper.dateKeyForEpochMs(it, timeZone)
                    }
                    val firstLogKey = earliestLogDateByMed[med.id]
                    val implicitStart = listOfNotNull(createdKey, firstLogKey).minOrNull()
                    if (implicitStart != null && dateKey < implicitStart) return@forEach
                }
                med.scheduledTimes.forEach { timeStr ->
                    val slotEpochMs = MedicationScheduleHelper.computeScheduledEpochMsOnDate(timeStr, dateKey, timeZone)
                    if (slotEpochMs < effectiveStart || slotEpochMs > effectiveEnd) return@forEach

                    val matchingLog = validLogs.firstOrNull {
                        val key = it.id.ifBlank { "${it.medicationId}_${it.dateKey}_${it.scheduledTime}_${it.scheduledEpochMs}" }
                        key !in matchedLogIds &&
                            it.medicationId == med.id &&
                            (it.dateKey == dateKey || MedicationScheduleHelper.dateKeyForEpochMs(it.scheduledEpochMs, timeZone) == dateKey) &&
                            it.scheduledTime == timeStr
                    } ?: validLogs.firstOrNull {
                        val key = it.id.ifBlank { "${it.medicationId}_${it.dateKey}_${it.scheduledTime}_${it.scheduledEpochMs}" }
                        key !in matchedLogIds &&
                            it.medicationId == med.id &&
                            it.scheduledTime.isBlank() &&
                            (it.dateKey == dateKey || MedicationScheduleHelper.dateKeyForEpochMs(it.scheduledEpochMs, timeZone) == dateKey)
                    }
                    if (matchingLog != null) {
                        val key = matchingLog.id.ifBlank {
                            "${matchingLog.medicationId}_${matchingLog.dateKey}_${matchingLog.scheduledTime}_${matchingLog.scheduledEpochMs}"
                        }
                        matchedLogIds.add(key)
                    }

                    val counts = medCounts.getOrPut(med.id) {
                        MutableCounts(name = med.name, dosage = med.dosage)
                    }
                    counts.scheduled++
                    dayScheduled++

                    when (DoseStatus.fromRaw(matchingLog?.status)) {
                        DoseStatus.TAKEN -> {
                            counts.taken++
                            dayTaken++
                        }
                        DoseStatus.SKIPPED -> {
                            counts.skipped++
                            daySkipped++
                        }
                        DoseStatus.SNOOZED -> {
                            counts.snoozed++
                            dayMissed++
                        }
                        DoseStatus.NOT_CONFIRMED, DoseStatus.UPCOMING -> {
                            counts.notConfirmed++
                            dayMissed++
                        }
                    }
                }
            }

            dayPointsMap[dateKey] = DayAdherencePoint(
                dateKey = dateKey,
                scheduledCount = dayScheduled,
                takenCount = dayTaken,
                skippedCount = daySkipped,
                missedCount = dayMissed
            )
            cursorCal.add(Calendar.DAY_OF_YEAR, 1)
            safetyDays++
        }

        // Also incorporate historical/archived or test doseLogs not covered by currently active scheduledMeds
        validLogs.forEach { log ->
            val key = log.id.ifBlank { "${log.medicationId}_${log.dateKey}_${log.scheduledTime}_${log.scheduledEpochMs}" }
            if (key in matchedLogIds) return@forEach

            val dateKey = log.dateKey.takeIf { it.isNotBlank() }
                ?: MedicationScheduleHelper.dateKeyForEpochMs(log.scheduledEpochMs, timeZone)
            val medKey = log.medicationId.ifBlank { "__other__" }
            val refMed = medById[log.medicationId]
            val counts = medCounts.getOrPut(medKey) {
                MutableCounts(
                    name = log.medicationName.ifBlank { refMed?.name.orEmpty() },
                    dosage = log.dosage.ifBlank { refMed?.dosage.orEmpty() }
                )
            }
            counts.scheduled++
            val prevDay = dayPointsMap[dateKey] ?: DayAdherencePoint(dateKey, 0, 0, 0, 0)
            var nextDay = prevDay.copy(scheduledCount = prevDay.scheduledCount + 1)
            when (DoseStatus.fromRaw(log.status)) {
                DoseStatus.TAKEN -> {
                    counts.taken++
                    nextDay = nextDay.copy(takenCount = nextDay.takenCount + 1)
                }
                DoseStatus.SKIPPED -> {
                    counts.skipped++
                    nextDay = nextDay.copy(skippedCount = nextDay.skippedCount + 1)
                }
                DoseStatus.SNOOZED -> {
                    counts.snoozed++
                    nextDay = nextDay.copy(missedCount = nextDay.missedCount + 1)
                }
                DoseStatus.NOT_CONFIRMED, DoseStatus.UPCOMING -> {
                    counts.notConfirmed++
                    nextDay = nextDay.copy(missedCount = nextDay.missedCount + 1)
                }
            }
            dayPointsMap[dateKey] = nextDay
        }

        val perMed = medCounts.entries
            .filter { it.value.scheduled > 0 && it.key != "__other__" }
            .map { (id, c) ->
                val pct = ((c.taken.toDouble() / c.scheduled.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
                MedicationAdherenceBreakdown(
                    medicationId = id,
                    medicationName = c.name,
                    dosage = c.dosage,
                    scheduled = c.scheduled,
                    taken = c.taken,
                    skipped = c.skipped,
                    snoozed = c.snoozed,
                    notConfirmed = c.notConfirmed,
                    pct = pct
                )
            }
            .sortedBy { it.medicationName.lowercase() }

        val totalScheduled = medCounts.values.sumOf { it.scheduled }
        val totalTaken = medCounts.values.sumOf { it.taken }
        val totalSkipped = medCounts.values.sumOf { it.skipped }
        val totalSnoozed = medCounts.values.sumOf { it.snoozed }
        val totalNotConfirmed = medCounts.values.sumOf { it.notConfirmed }
        val overallPct = if (totalScheduled > 0) {
            ((totalTaken.toDouble() / totalScheduled.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        } else 0

        return PeriodAdherenceSummary(
            startEpochMs = effectiveStart,
            endEpochMs = effectiveEnd,
            totalScheduled = totalScheduled,
            taken = totalTaken,
            skipped = totalSkipped,
            snoozed = totalSnoozed,
            notConfirmed = totalNotConfirmed,
            overallPct = overallPct,
            dailyPoints = dayPointsMap.values.sortedBy { it.dateKey },
            perMedication = perMed
        )
    }

    fun isAdultEligibleForBmi(
        patient: PatientProfile,
        nowEpochMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean = isAdultEligibleForBmi(
        birthDate = patient.birthDate,
        uiMode = patient.uiMode,
        nowEpochMs = nowEpochMs,
        timeZone = timeZone
    )

    /**
     * Adult-only optional descriptive BMI calculation.
     * Blocked for UiMode.CHILD and for any profile whose birthDate indicates age < 18.
     * Strictly descriptive (kg/m²); never emits diagnostic categories or weight-loss targets.
     */
    fun isAdultEligibleForBmi(
        birthDate: String,
        uiMode: String,
        nowEpochMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        if (uiMode == UiMode.CHILD.value) return false
        val clean = MedicationStockMath.normalizeDigitsToAscii(birthDate).trim()
        if (clean.isEmpty()) return true
        if (!MedicationStockMath.isStrictIsoDate(clean)) return true
        val parts = clean.split("-")
        val by = parts[0].toInt()
        val bm = parts[1].toInt()
        val bd = parts[2].toInt()
        val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowEpochMs }
        var age = nowCal.get(Calendar.YEAR) - by
        val curMonth = nowCal.get(Calendar.MONTH) + 1
        val curDay = nowCal.get(Calendar.DAY_OF_MONTH)
        if (curMonth < bm || (curMonth == bm && curDay < bd)) {
            age--
        }
        return age >= 18
    }

    fun computeAdultBmiIfEligible(
        weightKg: Double?,
        heightCm: Double?,
        birthDate: String,
        uiMode: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Double? {
        if (!isAdultEligibleForBmi(birthDate, uiMode, nowEpochMs)) return null
        val w = weightKg ?: return null
        val h = heightCm ?: return null
        if (w !in 20.0..400.0 || h !in 80.0..260.0) return null
        val heightMeters = h / 100.0
        val bmi = w / (heightMeters * heightMeters)
        return (bmi * 10.0).roundToInt() / 10.0
    }

    fun computeVitalSummary(
        vitals: List<VitalMeasurement>,
        type: String,
        startEpochMs: Long? = null,
        endEpochMs: Long? = null
    ): VitalSummaryStats? {
        val filtered = vitals
            .filter { v ->
                v.type == type &&
                    (startEpochMs == null || v.measuredEpochMs >= startEpochMs) &&
                    (endEpochMs == null || v.measuredEpochMs <= endEpochMs)
            }
            .sortedBy { it.measuredEpochMs }
        if (filtered.isEmpty()) return null
        val primaries = filtered.map { it.primaryValue }
        val secondaries = filtered.mapNotNull { it.secondaryValue }
        val avgPrimary = ((primaries.sum() / primaries.size) * 10.0).roundToInt() / 10.0
        val avgSecondary = if (secondaries.isNotEmpty()) {
            ((secondaries.sum() / secondaries.size) * 10.0).roundToInt() / 10.0
        } else null
        return VitalSummaryStats(
            type = type,
            count = filtered.size,
            minPrimary = primaries.min(),
            maxPrimary = primaries.max(),
            avgPrimary = avgPrimary,
            minSecondary = secondaries.minOrNull(),
            maxSecondary = secondaries.maxOrNull(),
            avgSecondary = avgSecondary,
            latest = filtered.last()
        )
    }
}

data class VitalValidationResult(
    val canonicalPrimary: Double,
    val canonicalSecondary: Double?,
    val unit: String
)

object VitalInputValidator {
    fun validateAndNormalize(
        typeRaw: String,
        primaryRaw: String,
        secondaryRaw: String,
        tempUnit: String,
        glucoseUnit: String,
        weightUnit: String
    ): VitalValidationResult? {
        val cleanPrimary = RegionalFormatter.normalizeDigitsToAscii(primaryRaw)
            .trim()
            .replace(",", ".")
            .toDoubleOrNull()
            ?: return null
        if (!cleanPrimary.isFinite()) return null

        val vt = VitalType.fromRaw(typeRaw)
        return when (vt) {
            VitalType.BLOOD_PRESSURE -> {
                val cleanSecondary = RegionalFormatter.normalizeDigitsToAscii(secondaryRaw)
                    .trim()
                    .replace(",", ".")
                    .toDoubleOrNull()
                    ?: return null
                if (!cleanSecondary.isFinite()) return null
                if (cleanPrimary !in 40.0..300.0 || cleanSecondary !in 20.0..200.0) return null
                if (cleanSecondary >= cleanPrimary) return null
                VitalValidationResult(cleanPrimary, cleanSecondary, "mmHg")
            }
            VitalType.HEART_RATE -> {
                if (cleanPrimary !in 20.0..260.0) return null
                VitalValidationResult(cleanPrimary, null, "bpm")
            }
            VitalType.BLOOD_GLUCOSE -> {
                val mgDl = if (glucoseUnit == "mmol_l") cleanPrimary * 18.0182 else cleanPrimary
                if (mgDl !in 15.0..1200.0) return null
                VitalValidationResult(mgDl, null, "mg/dL")
            }
            VitalType.TEMPERATURE -> {
                val c = if (tempUnit == "F") RegionalFormatter.fahrenheitToCelsius(cleanPrimary) else cleanPrimary
                if (c !in 30.0..45.0) return null
                VitalValidationResult(c, null, "C")
            }
            VitalType.SPO2 -> {
                if (cleanPrimary !in 40.0..100.0) return null
                VitalValidationResult(cleanPrimary, null, "%")
            }
            VitalType.WEIGHT -> {
                val kg = RegionalFormatter.weightToCanonicalKg(cleanPrimary, weightUnit)
                if (kg !in 2.0..450.0) return null
                VitalValidationResult(kg, null, "kg")
            }
            VitalType.HEIGHT -> {
                if (cleanPrimary !in 30.0..260.0) return null
                VitalValidationResult(cleanPrimary, null, "cm")
            }
            VitalType.BMI -> {
                if (cleanPrimary !in 8.0..100.0) return null
                VitalValidationResult(cleanPrimary, null, "kg/m2")
            }
            VitalType.SLEEP_HOURS -> {
                if (cleanPrimary !in 0.0..24.0) return null
                VitalValidationResult(cleanPrimary, null, "h")
            }
        }
    }
}

