package com.careloop.shared.logic

import com.careloop.shared.compat.System
import com.careloop.shared.compat.format
import com.careloop.shared.model.epochMillis

import com.careloop.shared.model.Medication
import com.careloop.shared.compat.SimpleDateFormat
import com.careloop.shared.compat.Calendar
import com.careloop.shared.compat.Date
import com.careloop.shared.compat.GregorianCalendar
import com.careloop.shared.compat.Locale
import com.careloop.shared.compat.TimeZone

/**
 * Pure deterministic medication schedule calculations shared across TodayScreen,
 * NotificationScheduler, MedicationAlarmReceiver, and overdue escalation checks.
 */
object MedicationScheduleHelper {

    private val DATE_KEY_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun normalizeDigits(raw: String): String {
        if (raw.isEmpty()) return raw
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - '\u0660'.code)).toChar())
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun dateKeyForEpochMs(epochMs: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            this.timeZone = timeZone
        }
        return sdf.format(Date(epochMs))
    }

    fun isoDayOfWeek(epochMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMs }
        val calDow = cal.get(Calendar.DAY_OF_WEEK)
        return if (calDow == Calendar.SUNDAY) 7 else calDow - 1
    }

    fun isValidDateKey(value: String): Boolean {
        val clean = normalizeDigits(value).trim()
        if (!DATE_KEY_REGEX.matches(clean)) return false
        val parts = clean.split("-")
        val y = parts[0].toIntOrNull() ?: return false
        val m = parts[1].toIntOrNull() ?: return false
        val d = parts[2].toIntOrNull() ?: return false
        if (y !in 1900..2150 || m !in 1..12 || d !in 1..31) return false
        val cal = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            isLenient = false
            clear()
            set(y, m - 1, d, 0, 0, 0)
        }
        return try {
            cal.timeInMillis
            true
        } catch (_: Exception) {
            false
        }
    }

    fun parseHourMinute(timeStr: String): Pair<Int, Int>? {
        val parts = normalizeDigits(timeStr).trim().split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
        val minute = parts[1].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
        return hour to minute
    }

    /**
     * Returns true iff [med] should actually be taken / reminded on [dateKey] (with [isoDow] 1=Mon..7=Sun).
     */
    fun isMedicationScheduledOnDate(
        med: Medication,
        dateKey: String,
        isoDow: Int
    ): Boolean {
        if (!med.active || med.archived) return false
        if (med.frequencyType == "as_needed") return false
        if (med.scheduledTimes.isEmpty()) return false

        val startKey = normalizeDigits(med.startDate).trim().takeIf { isValidDateKey(it) }
        if (startKey != null && dateKey < startKey) return false

        val endKey = normalizeDigits(med.endDate).trim().takeIf { isValidDateKey(it) }
        if (endKey != null && dateKey > endKey) return false

        if (med.frequencyType == "weekly") {
            val allowedDays = med.daysOfWeek.map { it.toInt() }.filter { it in 1..7 }.toSet()
            if (isoDow !in allowedDays) return false
        }
        return true
    }

    fun computeScheduledEpochMsOnDate(
        timeStr: String,
        dateKey: String,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val (h, m) = parseHourMinute(timeStr) ?: (9 to 0)
        val cleanDate = normalizeDigits(dateKey).trim()
        val cal = Calendar.getInstance(timeZone)
        if (isValidDateKey(cleanDate)) {
            val parts = cleanDate.split("-")
            val y = parts[0].toInt()
            val mon = parts[1].toInt()
            val d = parts[2].toInt()
            cal.set(Calendar.YEAR, y)
            cal.set(Calendar.MONTH, mon - 1)
            cal.set(Calendar.DAY_OF_MONTH, d)
        }
        cal.set(Calendar.HOUR_OF_DAY, h)
        cal.set(Calendar.MINUTE, m)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun candidateDateKeysForOverdue(
        nowEpochMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<String> {
        val yesterdayCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val yesterdayKey = dateKeyForEpochMs(yesterdayCal.timeInMillis, timeZone)
        val todayKey = dateKeyForEpochMs(nowEpochMs, timeZone)
        return listOf(yesterdayKey, todayKey).distinct()
    }

    fun isoDayOfWeekForDateKey(
        dateKey: String,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Int {
        val epochMs = computeScheduledEpochMsOnDate("12:00", dateKey, timeZone)
        return isoDayOfWeek(epochMs, timeZone)
    }

    /**
     * Pure deterministic calculation of the next valid alarm trigger timestamp for a medication slot.
     * Honors frequencyType ('daily', 'weekly', 'as_needed'), daysOfWeek (ISO 1=Mon..7=Sun),
     * startDate (even >90 days in the future), endDate, and DST transitions.
     */
    fun computeNextTriggerEpochMs(
        medication: Medication,
        timeStr: String,
        nowEpochMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        if (!medication.active || medication.archived || !medication.reminderEnabled) return null
        if (medication.frequencyType == "as_needed") return null

        val (hour, minute) = parseHourMinute(timeStr) ?: return null

        val allowedDays = if (medication.frequencyType == "weekly") {
            medication.daysOfWeek.map { it.toInt() }.filter { it in 1..7 }.toSet()
        } else {
            setOf(1, 2, 3, 4, 5, 6, 7)
        }
        if (allowedDays.isEmpty()) return null

        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            this.timeZone = timeZone
        }
        val todayKey = dateFormat.format(Date(nowEpochMs))
        val startKey = normalizeDigits(medication.startDate).trim().takeIf { isValidDateKey(it) }
        val endKey = normalizeDigits(medication.endDate).trim().takeIf { isValidDateKey(it) }

        if (endKey != null && todayKey > endKey) return null
        if (startKey != null && endKey != null && startKey > endKey) return null

        val cal = Calendar.getInstance(timeZone).apply {
            if (startKey != null && startKey > todayKey) {
                val parts = startKey.split("-")
                val y = parts[0].toInt()
                val mon = parts[1].toInt() - 1
                val d = parts[2].toInt()
                set(Calendar.YEAR, y)
                set(Calendar.MONTH, mon)
                set(Calendar.DAY_OF_MONTH, d)
            } else {
                timeInMillis = nowEpochMs
            }
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        for (dayOffset in 0..90) {
            val dayCal = (cal.clone() as Calendar).apply {
                if (dayOffset > 0) add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val triggerMs = dayCal.timeInMillis
            if (triggerMs <= nowEpochMs) continue

            val dayKey = dateFormat.format(dayCal.time)
            if (startKey != null && dayKey < startKey) continue
            if (endKey != null && dayKey > endKey) return null

            val calDow = dayCal.get(Calendar.DAY_OF_WEEK)
            val isoDow = if (calDow == Calendar.SUNDAY) 7 else calDow - 1
            if (isoDow in allowedDays) {
                return triggerMs
            }
        }
        return null
    }
}
