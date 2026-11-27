package com.example

import com.example.data.model.AiPersonalizationProfile
import com.example.data.model.BudgetConfig
import com.example.data.model.DavetimEvent
import com.example.data.model.ExpenseItem
import com.example.data.model.ExpensePaymentStatus
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import com.example.data.model.TaskStatus
import com.example.util.GalleryIntelligenceUtils
import com.example.util.InMemoryNotificationStateStore
import com.example.util.Mp4MemoryVideoGenerator
import com.example.util.NotificationAutomationEngine
import com.example.util.NotificationCategory
import com.example.util.NotificationSeverity
import com.example.util.Stage2InsightsAnalyzer
import com.example.util.VideoMotionStyle
import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DavetimStage4And5Test {

    private val hourMs = 3_600_000L
    private val dayMs = 86_400_000L

    @Test
    fun `formatCompactTurkishDate shortens Turkish month names for compact cards`() {
        assertEquals("25 Ara 2026", Stage2InsightsAnalyzer.formatCompactTurkishDate("25 Aralık 2026"))
        assertEquals("14 Şub 2027", Stage2InsightsAnalyzer.formatCompactTurkishDate("14 Şubat 2027"))
        assertEquals("3 Tem 2026", Stage2InsightsAnalyzer.formatCompactTurkishDate("3 Temmuz 2026"))
    }

    @Test
    fun `AiPersonalizationProfile emits prompt context only when enabled`() {
        val enabled = AiPersonalizationProfile(
            id = "aiProfile",
            userId = "u1",
            enabled = true,
            preferredStyleTone = "Romantik & Editoryal",
            preferredBudgetTier = "Premium",
            guestCommunicationTone = "Samimi ve zarif",
            customPreferenceNote = "Açık hava ve doğal ışık tercih edilsin."
        )
        val prompt = enabled.toPromptContext()
        assertTrue(prompt.contains("Romantik & Editoryal"))
        assertTrue(prompt.contains("Premium"))
        assertTrue(prompt.contains("Samimi ve zarif"))
        assertTrue(prompt.contains("Açık hava"))

        val disabled = enabled.copy(enabled = false)
        assertEquals("", disabled.toPromptContext())
    }

    @Test
    fun `NotificationAutomationEngine evaluates event, rsvp, task, budget, and album alerts with 24h cooldown`() {
        val now = 1_780_000_000_000L
        val event = DavetimEvent(
            id = "evt_notif",
            title = "Kübra & Özkan Düğünü",
            eventType = "Düğün",
            hostNames = "Kübra & Özkan",
            eventDate = "25 Aralık 2026",
            eventDateMillis = now + 2L * dayMs,
            startTime = "19:30",
            venueName = "Boğaz Teras"
        )
        val guests = listOf(
            Guest(id = "g1", fullName = "Ali", rsvpStatus = RsvpStatus.ATTENDING.name, partySize = 2),
            Guest(id = "g2", fullName = "Ayşe", rsvpStatus = RsvpStatus.PENDING.name, partySize = 1),
            Guest(id = "g3", fullName = "Can", rsvpStatus = RsvpStatus.PENDING.name, partySize = 2)
        )
        val tasks = listOf(
            PrepTask(
                id = "t1",
                title = "Çiçekçi teyidi",
                completed = false,
                status = TaskStatus.PENDING.name,
                dueDateMillis = now - dayMs
            )
        )
        val budgetConfig = BudgetConfig(totalBudgetTl = 100_000L, warningThresholdPercent = 85L)
        val expenses = listOf(
            ExpenseItem(
                id = "ex1",
                title = "Mekân",
                plannedAmountTl = 115_000L,
                actualAmountTl = 115_000L,
                paidAmountTl = 50_000L,
                paymentStatus = ExpensePaymentStatus.PENDING.name
            )
        )
        val memories = listOf(
            MemoryItem(id = "m1", mediaType = "PHOTO", organizerApproved = false)
        )

        val alerts = NotificationAutomationEngine.evaluateAlerts(
            event = event,
            guests = guests,
            tasks = tasks,
            budgetConfig = budgetConfig,
            expenses = expenses,
            memories = memories,
            nowMillis = now
        )

        assertTrue(alerts.any { it.category == NotificationCategory.COUNTDOWN })
        assertTrue(alerts.any { it.category == NotificationCategory.RSVP })
        assertTrue(alerts.any { it.category == NotificationCategory.TASK && it.severity == NotificationSeverity.URGENT })
        assertTrue(alerts.any { it.category == NotificationCategory.BUDGET && it.severity == NotificationSeverity.URGENT })
        assertTrue(alerts.any { it.category == NotificationCategory.ALBUM })

        val store = InMemoryNotificationStateStore()
        val firstTrigger = NotificationAutomationEngine.filterTriggerablePushAlerts(alerts, store, now)
        assertTrue(firstTrigger.isNotEmpty())
        NotificationAutomationEngine.markAlertsTriggered(firstTrigger, store, now)

        // Within 24h cooldown, same alerts are suppressed
        val withinCooldown = NotificationAutomationEngine.filterTriggerablePushAlerts(
            alerts,
            store,
            nowMillis = now + 4L * hourMs
        )
        assertTrue(withinCooldown.isEmpty())

        // After 24h cooldown, alerts trigger again
        val afterCooldown = NotificationAutomationEngine.filterTriggerablePushAlerts(
            alerts,
            store,
            nowMillis = now + dayMs + 60_000L
        )
        assertEquals(firstTrigger.size, afterCooldown.size)
    }

    @Test
    fun `GalleryIntelligenceUtils detects duplicate hashes, groups temporal sessions, and filters dynamic video picks`() {
        val baseMs = 1_780_000_000_000L
        val m1 = MemoryItem(
            id = "m1",
            mediaType = "PHOTO",
            fileName = "dans_1.jpg",
            fileSizeBytes = 200_000L,
            sha256Hash = "hash_a",
            bestShotFlag = true,
            organizerApproved = true,
            createdAt = Timestamp(Date(baseMs))
        )
        val m2Dup = MemoryItem(
            id = "m2_dup",
            mediaType = "PHOTO",
            fileName = "dans_1_copy.jpg",
            fileSizeBytes = 200_000L,
            sha256Hash = "hash_a",
            bestShotFlag = false,
            organizerApproved = true,
            createdAt = Timestamp(Date(baseMs + 5 * 60_000L))
        )
        val m3Blurry = MemoryItem(
            id = "m3_blur",
            mediaType = "PHOTO",
            fileName = "blur.jpg",
            fileSizeBytes = 120_000L,
            sha256Hash = "hash_b",
            blurryFlag = true,
            organizerApproved = true,
            createdAt = Timestamp(Date(baseMs + 90 * 60_000L))
        )
        val m4Late = MemoryItem(
            id = "m4_late",
            mediaType = "PHOTO",
            fileName = "pasta.jpg",
            fileSizeBytes = 300_000L,
            sha256Hash = "hash_c",
            bestShotFlag = false,
            organizerApproved = true,
            createdAt = Timestamp(Date(baseMs + 95 * 60_000L))
        )

        val all = listOf(m1, m2Dup, m3Blurry, m4Late)
        val duplicates = GalleryIntelligenceUtils.findDuplicateCandidateIds(all)
        assertEquals(setOf("m2_dup"), duplicates)

        val sessions = GalleryIntelligenceUtils.groupMemoriesIntoSessions(all, maxGapMinutes = 30L)
        assertEquals(2, sessions.size)
        assertEquals(2, sessions[0].items.size + sessions[1].items.size - 2) // 2 items per session

        val videoCandidates = GalleryIntelligenceUtils.selectDynamicVideoCandidates(all, maxPhotos = 10)
        val ids = videoCandidates.map { it.id }
        assertTrue("m1" in ids)
        assertTrue("m4_late" in ids)
        assertFalse("m2_dup" in ids)
        assertFalse("m3_blur" in ids)
    }

    @Test
    fun `Mp4MemoryVideoGenerator computes smooth Ken Burns bounds and builds Turkish captions`() {
        val start = Mp4MemoryVideoGenerator.computeKenBurnsTransform(0f, 0, VideoMotionStyle.KEN_BURNS_MIX)
        val mid = Mp4MemoryVideoGenerator.computeKenBurnsTransform(0.5f, 0, VideoMotionStyle.KEN_BURNS_MIX)
        val end = Mp4MemoryVideoGenerator.computeKenBurnsTransform(1f, 0, VideoMotionStyle.KEN_BURNS_MIX)

        assertTrue(start.scale >= 1.0f && end.scale > start.scale)
        assertTrue(mid.scale in start.scale..end.scale)

        val event = DavetimEvent(id = "e1", hostNames = "Defne & Mert", eventType = "Nişan")
        val photos = listOf(
            MemoryItem(id = "p1", guestMessage = "Mutluluklar dileriz!", guestName = "Selin"),
            MemoryItem(id = "p2", aiSummary = "Bahçede kokteyl ve gün batımı"),
            MemoryItem(id = "p3", aiCategory = "Dans")
        )
        val captions = Mp4MemoryVideoGenerator.buildDefaultCaptions(event, photos)
        assertEquals("Mutluluklar dileriz!", captions["p1"])
        assertEquals("Bahçede kokteyl ve gün batımı", captions["p2"])
        assertTrue(captions["p3"]?.contains("Dans") == true)
    }
}
