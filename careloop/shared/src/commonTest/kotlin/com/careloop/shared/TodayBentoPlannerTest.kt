package com.careloop.shared

import com.careloop.shared.compat.TimeZone
import com.careloop.shared.i18n.LanguageRegistry
import com.careloop.shared.logic.DayAdherenceMarker
import com.careloop.shared.logic.MedicationScheduleHelper
import com.careloop.shared.logic.ScheduledDoseItem
import com.careloop.shared.logic.TodayBentoPlanner
import com.careloop.shared.model.DoseLog
import com.careloop.shared.model.DoseStatus
import com.careloop.shared.model.Medication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Android MedicationSystemTest'teki Bugün planlayıcısı testinin ortak koddaki birebir kopyası. */
class TodayBentoPlannerTest {
    @Test
    fun plannerKeepsArchivedHistoryAllSkippedAndExpiredSnooze() {
        val utc = TimeZone.getTimeZone("UTC")
        val nowMs = MedicationScheduleHelper.computeScheduledEpochMsOnDate("10:00", "2026-12-10", utc)

        val archivedMed = Medication(
            id = "m_arc",
            name = "Amoxicillin",
            dosage = "500 mg",
            active = false,
            archived = true,
            scheduledTimes = listOf("08:00")
        )
        val activeMed = Medication(
            id = "m_daily",
            name = "Norvasc",
            dosage = "5 mg",
            active = true,
            archived = false,
            scheduledTimes = listOf("09:00", "21:00"),
            startDate = "2026-12-01"
        )
        val logs = listOf(
            DoseLog(
                id = "m_arc_2026-12-08_0800",
                medicationId = "m_arc",
                medicationName = "Amoxicillin",
                dateKey = "2026-12-08",
                scheduledTime = "08:00",
                status = DoseStatus.SKIPPED.value
            ),
            DoseLog(
                id = "m_daily_2026-12-08_0900",
                medicationId = "m_daily",
                dateKey = "2026-12-08",
                scheduledTime = "09:00",
                status = DoseStatus.SKIPPED.value
            ),
            DoseLog(
                id = "m_daily_2026-12-08_2100",
                medicationId = "m_daily",
                dateKey = "2026-12-08",
                scheduledTime = "21:00",
                status = DoseStatus.SKIPPED.value
            )
        )

        val dec08Doses = TodayBentoPlanner.buildScheduledDosesForDate(listOf(archivedMed, activeMed), logs, "2026-12-08", 2)
        assertTrue(dec08Doses.any { it.medication.id == "m_arc" })

        val week = TodayBentoPlanner.buildCurrentWeekDays(
            nowEpochMs = nowMs,
            language = LanguageRegistry.byCode("en"),
            medications = listOf(archivedMed, activeMed),
            doseLogs = logs,
            canViewDoseStatus = true,
            timeZone = utc
        )
        val dec08Item = week.first { it.dateKey == "2026-12-08" }
        assertEquals(DayAdherenceMarker.ALL_SKIPPED, dec08Item.marker)

        val futureItem = week.first { it.offsetFromToday > 0 }
        assertEquals(DayAdherenceMarker.SCHEDULED, futureItem.marker)

        val expiredSnooze = ScheduledDoseItem(
            medication = activeMed,
            scheduledTime = "09:00",
            slotIndex = 0,
            log = DoseLog(status = DoseStatus.SNOOZED.value, snoozeUntilEpochMs = nowMs - 60_000L),
            status = DoseStatus.SNOOZED
        )
        val upcoming = ScheduledDoseItem(
            medication = activeMed,
            scheduledTime = "21:00",
            slotIndex = 1,
            log = null,
            status = DoseStatus.UPCOMING
        )
        val nextDue = TodayBentoPlanner.findNextDueDose(listOf(expiredSnooze, upcoming), nowEpochMs = nowMs)
        assertEquals("09:00", nextDue?.scheduledTime)
    }

}
