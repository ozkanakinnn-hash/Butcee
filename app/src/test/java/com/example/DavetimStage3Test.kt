package com.example

import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import com.example.data.model.TaskStatus
import com.example.util.DavetimPreferences.EventTableConfig
import com.example.util.Stage3PlanningEngines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DavetimStage3Test {

    private val dayMs = 86_400_000L

    @Test
    fun `reverse milestones compute backward dates from eventDateMillis`() {
        val now = 1_780_000_000_000L
        val eventMillis = now + 150L * dayMs
        val event = DavetimEvent(
            id = "e1",
            title = "Elif & Can Düğünü",
            eventType = "Düğün",
            hostNames = "Elif & Can",
            eventDateMillis = eventMillis
        )

        val milestones = Stage3PlanningEngines.generateReverseMilestones(event, nowMillis = now)
        assertTrue(milestones.size >= 8)

        val dayZero = milestones.first { it.daysBeforeEvent == 0 }
        assertEquals(Stage3PlanningEngines.startOfDayMillis(eventMillis), dayZero.dueDateMillis)
        assertFalse(dayZero.isAlreadyPast)

        val fourMonthsBefore = milestones.first { it.daysBeforeEvent == 120 }
        assertEquals(
            Stage3PlanningEngines.startOfDayMillis(eventMillis) - 120L * dayMs,
            fourMonthsBefore.dueDateMillis
        )
    }

    @Test
    fun `date shift recalculates only open scheduled tasks and preserves completed tasks`() {
        val baseEventDay = Stage3PlanningEngines.startOfDayMillis(1_800_000_000_000L)
        val newEventDay = baseEventDay + 14L * dayMs

        val doneTask = PrepTask(
            id = "t_done",
            title = "Mekân Kapora",
            completed = true,
            status = TaskStatus.COMPLETED.name,
            dueDateMillis = baseEventDay - 60L * dayMs
        )
        val openTask = PrepTask(
            id = "t_open",
            title = "Davetiye Gönder",
            completed = false,
            status = TaskStatus.PENDING.name,
            dueDateMillis = baseEventDay - 30L * dayMs
        )
        val unscheduledOpen = PrepTask(
            id = "t_unsched",
            title = "Genel Not",
            completed = false,
            status = TaskStatus.PENDING.name,
            dueDateMillis = 0L
        )

        val plan = Stage3PlanningEngines.computeShiftedTaskUpdates(
            tasks = listOf(doneTask, openTask, unscheduledOpen),
            oldEventMillis = baseEventDay,
            newEventMillis = newEventDay
        )

        assertEquals(14L, plan.deltaDays)
        assertEquals(1, plan.preservedCompletedCount)
        assertEquals(1, plan.unscheduledActiveCount)
        assertEquals(1, plan.updates.size)
        assertEquals("t_open", plan.updates.first().task.id)
        assertEquals(
            (baseEventDay - 30L * dayMs) + 14L * dayMs,
            plan.updates.first().newDueDateMillis
        )
    }

    @Test
    fun `conflict detector finds overdue after-event and same-day congestion`() {
        val now = Stage3PlanningEngines.startOfDayMillis(1_780_000_000_000L)
        val eventDay = now + 10L * dayMs
        val event = DavetimEvent(id = "e1", eventDateMillis = eventDay)

        val overdue = PrepTask(id = "1", title = "Geciken", dueDateMillis = now - 3L * dayMs)
        val afterEvent = PrepTask(id = "2", title = "Sonrası", dueDateMillis = eventDay + 4L * dayMs)
        val sameDay = now + 5L * dayMs
        val c1 = PrepTask(id = "3", title = "Yoğun 1", dueDateMillis = sameDay)
        val c2 = PrepTask(id = "4", title = "Yoğun 2", dueDateMillis = sameDay)
        val c3 = PrepTask(id = "5", title = "Yoğun 3", dueDateMillis = sameDay)

        val summary = Stage3PlanningEngines.detectTimelineConflicts(
            event = event,
            tasks = listOf(overdue, afterEvent, c1, c2, c3),
            nowMillis = now
        )

        assertTrue(summary.hasConflicts)
        assertEquals(listOf("1"), summary.overdueTasks.map { it.id })
        assertEquals(listOf("2"), summary.afterEventTasks.map { it.id })
        assertEquals(1, summary.congestedDays.size)
        assertEquals(3, summary.congestedDays.first().second.size)
    }

    @Test
    fun `curated concepts catalog provides at least 6 rich presets`() {
        assertTrue(Stage3PlanningEngines.curatedConcepts.size >= 6)
        val ordered = Stage3PlanningEngines.conceptsForEventType("Kına gecesi")
        assertEquals("ottoman_velvet_kina", ordered.first().id)
        assertTrue(ordered.all { it.paletteHexes.size == 4 && it.tableLinenStyle.isNotBlank() })
    }

    @Test
    fun `smart seating keeps groups together excludes declined and catches capacity overflow`() {
        val tables = listOf(
            EventTableConfig("1", "Masa 1 • Aile", 6),
            EventTableConfig("2", "Masa 2 • Arkadaşlar", 4)
        )
        val guests = listOf(
            Guest(id = "g1", fullName = "Ahmet Yılmaz", partySize = 3, groupTag = "Aile", rsvpStatus = RsvpStatus.ATTENDING.name),
            Guest(id = "g2", fullName = "Zeynep Yılmaz", partySize = 2, groupTag = "Aile", rsvpStatus = RsvpStatus.ATTENDING.name),
            Guest(id = "g3", fullName = "Mert Kaya", partySize = 4, groupTag = "Arkadaşlar", rsvpStatus = RsvpStatus.ATTENDING.name),
            Guest(id = "g4", fullName = "Reddeden Misafir", partySize = 3, groupTag = "Aile", rsvpStatus = RsvpStatus.DECLINED.name),
            Guest(id = "g5", fullName = "Kalabalık Grup", partySize = 5, groupTag = "İş", rsvpStatus = RsvpStatus.PENDING.name)
        )

        val result = Stage3PlanningEngines.proposeSmartSeating(
            guests = guests,
            tables = tables,
            reassignAlreadySeated = true
        )

        // Declined guest g4 must NOT be seated
        assertFalse(result.assignments.any { it.guest.id == "g4" })
        // g1 (3) + g2 (2) both group "Aile" fit in Masa 1 (cap 6) together
        val g1Table = result.assignments.first { it.guest.id == "g1" }.proposedTableNumber
        val g2Table = result.assignments.first { it.guest.id == "g2" }.proposedTableNumber
        assertEquals("1", g1Table)
        assertEquals("1", g2Table)
        // g3 (4) fits in Masa 2 (cap 4)
        assertEquals("2", result.assignments.first { it.guest.id == "g3" }.proposedTableNumber)
        // g5 (5) cannot split across 1 remaining seat -> overflow
        assertEquals(listOf("g5"), result.unassignedOverflow.map { it.id })

        val summary = Stage3PlanningEngines.buildPrintableSeatingSummary(
            event = DavetimEvent(hostNames = "Elif & Can", eventType = "Düğün", eventDate = "18 Ağu 2026", venueName = "Kır Bahçesi"),
            tables = tables,
            guests = guests.map { g ->
                val prop = result.assignments.firstOrNull { it.guest.id == g.id }
                if (prop != null) g.copy(tableNumber = prop.proposedTableNumber) else g
            }
        )
        assertTrue(summary.contains("Masa 1 • Aile"))
        assertTrue(summary.contains("Ahmet Yılmaz"))
        assertFalse(summary.contains("Reddeden Misafir"))
    }
}
