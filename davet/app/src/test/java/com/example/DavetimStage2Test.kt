package com.example

import com.example.data.ai.AiActionProposal
import com.example.data.ai.AiProposalStatus
import com.example.data.ai.AiWorkspaceSnapshot
import com.example.data.ai.AiWorkspaceToolDispatcher
import com.example.data.model.BudgetCategory
import com.example.data.model.BudgetConfig
import com.example.data.model.DavetimEvent
import com.example.data.model.ExpenseItem
import com.example.data.model.ExpensePaymentStatus
import com.example.data.model.Guest
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.util.QrAndMediaUtils
import com.example.util.Stage2InsightsAnalyzer
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DavetimStage2Test {

    @Test
    fun `prep task status priority and overdue helpers handle legacy and stage2 records`() {
        val now = 1_750_000_000_000L
        val legacyDone = PrepTask(id = "1", title = "Davetiye", completed = true)
        assertTrue(legacyDone.isDone())
        assertEquals(TaskStatus.COMPLETED, legacyDone.resolvedStatus())
        assertEquals(TaskPriority.MEDIUM, legacyDone.resolvedPriority())
        assertFalse(legacyDone.isOverdue(now))

        val overdueTask = PrepTask(
            id = "2",
            title = "Kapora öde",
            completed = false,
            priority = TaskPriority.HIGH.name,
            status = TaskStatus.IN_PROGRESS.name,
            dueDateMillis = now - 2L * 86_400_000L
        )
        assertFalse(overdueTask.isDone())
        assertEquals(TaskPriority.HIGH, overdueTask.resolvedPriority())
        assertEquals(TaskStatus.IN_PROGRESS, overdueTask.resolvedStatus())
        assertTrue(overdueTask.isOverdue(now))

        val futureTask = overdueTask.copy(dueDateMillis = now + 86_400_000L)
        assertFalse(futureTask.isOverdue(now))
    }

    @Test
    fun `analyzeGuests detects gaps calculates response rate and assigns urgency`() {
        val now = 1_750_000_000_000L
        val event = DavetimEvent(
            id = "evt_1",
            title = "Düğün",
            eventDateMillis = now + 2L * 86_400_000L // 2 days left -> Yüksek urgency
        )
        val guests = listOf(
            Guest(id = "g1", fullName = "A", rsvpStatus = RsvpStatus.ATTENDING.name, partySize = 2, phone = "05321112233", tableNumber = null, groupTag = "Aile"),
            Guest(id = "g2", fullName = "B", rsvpStatus = RsvpStatus.PENDING.name, partySize = 3, phone = "", tableNumber = null, groupTag = null),
            Guest(id = "g3", fullName = "C", rsvpStatus = RsvpStatus.DECLINED.name, partySize = 1, phone = "05559998877", tableNumber = null, groupTag = "İş"),
            Guest(id = "g4", fullName = "D", rsvpStatus = RsvpStatus.ATTENDING.name, partySize = 2, phone = null, tableNumber = "1", groupTag = "Arkadaşlar")
        )
        val summary = Stage2InsightsAnalyzer.analyzeGuests(event, guests, now)

        assertEquals(4, summary.totalRecords)
        assertEquals(8L, summary.totalHeads)
        assertEquals(4L, summary.attendingHeads)
        assertEquals(3L, summary.pendingHeads)
        assertEquals(1, summary.pendingRecords)
        assertEquals(75, summary.responseRatePercent) // 3 of 4 responded
        assertEquals(2, summary.missingPhoneGuests.size) // B and D
        assertEquals(1, summary.missingTableAttendingGuests.size) // A is attending without table
        assertEquals(1, summary.missingGroupGuests.size) // B has null group
        assertEquals("Yüksek", summary.urgencyLevel)
    }

    @Test
    fun `computeBudgetMetrics calculates totals threshold overrun and task estimates`() {
        val config = BudgetConfig(
            id = "summary",
            totalBudgetTl = 100_000L,
            warningThresholdPercent = 80L
        )
        val expenses = listOf(
            ExpenseItem(
                id = "e1",
                title = "Mekân Kapora",
                category = BudgetCategory.MEKAN.name,
                plannedAmountTl = 60_000L,
                actualAmountTl = 65_000L,
                paidAmountTl = 65_000L,
                paymentStatus = ExpensePaymentStatus.PAID.name
            ),
            ExpenseItem(
                id = "e2",
                title = "Fotoğrafçı",
                category = BudgetCategory.FOTOGRAF_VIDEO.name,
                plannedAmountTl = 25_000L,
                actualAmountTl = 0L,
                paidAmountTl = 5_000L,
                paymentStatus = ExpensePaymentStatus.PENDING.name
            )
        )
        val tasks = listOf(
            PrepTask(id = "t1", title = "Çiçek", completed = false, estimatedCostTl = 12_000L),
            PrepTask(id = "t2", title = "Nikah şekeri", completed = true, estimatedCostTl = 4_000L)
        )

        val metrics = Stage2InsightsAnalyzer.computeBudgetMetrics(config, expenses, tasks)
        assertEquals(85_000L, metrics.totalPlannedTl)
        assertEquals(65_000L, metrics.totalActualTl)
        assertEquals(90_000L, metrics.committedTotalTl) // 65k + 25k
        assertEquals(70_000L, metrics.totalPaidTl) // 65k + 5k
        assertEquals(20_000L, metrics.totalPendingTl)
        assertEquals(10_000L, metrics.remainingTl)
        assertEquals(90, metrics.usedPercent)
        assertTrue(metrics.isThresholdReached)
        assertFalse(metrics.isOverBudget)
        assertEquals(12_000L, metrics.taskEstimatedCostTl)
        assertTrue(Stage2InsightsAnalyzer.BUDGET_DISCLAIMER_TR.contains("bağlayıcı"))
    }

    @Test
    fun `normalizeTurkishPhoneForWhatsApp normalizes local mobile formats and rejects invalid`() {
        assertEquals("905321234567", QrAndMediaUtils.normalizeTurkishPhoneForWhatsApp("0532 123 45 67"))
        assertEquals("905321234567", QrAndMediaUtils.normalizeTurkishPhoneForWhatsApp("+90 (532) 123-45-67"))
        assertEquals("905321234567", QrAndMediaUtils.normalizeTurkishPhoneForWhatsApp("5321234567"))
        assertNull(QrAndMediaUtils.normalizeTurkishPhoneForWhatsApp("123"))
        assertNull(QrAndMediaUtils.normalizeTurkishPhoneForWhatsApp(null))
    }

    @Test
    fun `dispatcher handles getBudgetSummary and proposeAddExpense with duplicate guard`() {
        val snapshot = AiWorkspaceSnapshot(
            allEvents = listOf(DavetimEvent(id = "evt_1", title = "Kına", eventType = "Kına")),
            activeEvent = DavetimEvent(id = "evt_1", title = "Kına", eventType = "Kına"),
            budgetConfig = BudgetConfig(id = "summary", totalBudgetTl = 50_000L, warningThresholdPercent = 85L),
            expenses = listOf(
                ExpenseItem(
                    id = "e1",
                    title = "Kına Tahtı",
                    category = BudgetCategory.DEKOR.name,
                    plannedAmountTl = 12_000L,
                    actualAmountTl = 12_000L,
                    paidAmountTl = 12_000L,
                    paymentStatus = ExpensePaymentStatus.PAID.name
                )
            )
        )
        val dispatcher = AiWorkspaceToolDispatcher(snapshot)

        val summary = dispatcher.execute("getBudgetSummary", emptyMap())
        assertEquals(50_000L, summary["totalBudgetTl"]?.jsonPrimitive?.longOrNull)
        assertEquals(12_000L, summary["committedTotalTl"]?.jsonPrimitive?.longOrNull)
        assertEquals(1, summary["expenseCount"]?.jsonPrimitive?.intOrNull)

        val dup = dispatcher.execute(
            "proposeAddExpense",
            mapOf("title" to JsonPrimitive("kına tahtı"), "category" to JsonPrimitive("DEKOR"), "plannedAmountTl" to JsonPrimitive(8000))
        )
        assertEquals("duplicate", dup["status"]?.jsonPrimitive?.content)
        assertTrue(dispatcher.collectedProposals.isEmpty())

        val valid = dispatcher.execute(
            "proposeAddExpense",
            mapOf(
                "title" to JsonPrimitive("DJ & Ses Sistemi"),
                "category" to JsonPrimitive("MUZIK"),
                "plannedAmountTl" to JsonPrimitive(9500),
                "vendorName" to JsonPrimitive("Ritim Ses")
            )
        )
        assertEquals("pending_user_confirmation", valid["status"]?.jsonPrimitive?.content)
        assertEquals(1, dispatcher.collectedProposals.size)
        val prop = dispatcher.collectedProposals.first() as AiActionProposal.AddExpenseProposal
        assertEquals(AiProposalStatus.PENDING, prop.status)
        assertEquals(BudgetCategory.MUZIK, prop.category)
        assertEquals(9500L, prop.plannedAmountTl)
        assertEquals("Ritim Ses", prop.vendorName)
    }
}
