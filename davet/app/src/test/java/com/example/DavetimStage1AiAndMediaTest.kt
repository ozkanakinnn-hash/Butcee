package com.example

import com.example.data.ai.AiActionProposal
import com.example.data.ai.AiProposalStatus
import com.example.data.ai.AiWorkspaceSnapshot
import com.example.data.ai.AiWorkspaceToolDispatcher
import com.example.data.ai.classifyAiError
import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import com.example.util.DavetimPreferences.EventTableConfig
import com.example.util.QrAndMediaUtils
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DavetimStage1AiAndMediaTest {

    private fun sampleSnapshot(nowMillis: Long = 1_700_000_000_000L): AiWorkspaceSnapshot {
        val active = DavetimEvent(
            id = "evt_1",
            title = "Elif & Mert Düğünü",
            eventType = "Düğün",
            hostNames = "Elif & Mert",
            eventDate = "15 Haziran 2026",
            eventDateMillis = nowMillis + 10L * 24L * 60L * 60L * 1000L,
            startTime = "19:30",
            venueName = "Boğaz Bahçe",
            address = "Ortaköy",
            albumOpen = true
        )
        val second = DavetimEvent(
            id = "evt_2",
            title = "Nişan Töreni",
            eventType = "Nişan",
            hostNames = "Deniz & Can",
            eventDate = "22 Eylül 2026",
            venueName = "Sahil Köşkü"
        )
        val guests = listOf(
            Guest(id = "g1", fullName = "Ahmet Yılmaz", rsvpStatus = RsvpStatus.ATTENDING.name, partySize = 2, groupTag = "Aile", tableNumber = "1"),
            Guest(id = "g2", fullName = "Zeynep Kaya", rsvpStatus = RsvpStatus.PENDING.name, partySize = 3, groupTag = "Arkadaşlar", phone = "05321112233"),
            Guest(id = "g3", fullName = "Burak Demir", rsvpStatus = RsvpStatus.DECLINED.name, partySize = 1, groupTag = "İş")
        )
        val tasks = listOf(
            PrepTask(id = "t1", title = "Davetiyeleri gönder", category = "İletişim", dueDateLabel = "1 Mayıs", completed = true),
            PrepTask(id = "t2", title = "Çiçekçiyi onayla", category = "Dekorasyon", dueDateLabel = "10 Mayıs", completed = false)
        )
        val memories = listOf(
            MemoryItem(id = "m1", mediaType = "PHOTO", organizerApproved = true, bestShotFlag = true, blurryFlag = false, aiCategory = "Dans"),
            MemoryItem(id = "m2", mediaType = "VIDEO", organizerApproved = false, bestShotFlag = false, blurryFlag = false, aiCategory = "Genel")
        )
        val tables = listOf(
            EventTableConfig(tableNumber = "1", label = "Masa 1", capacity = 8),
            EventTableConfig(tableNumber = "2", label = "Masa 2", capacity = 6)
        )
        return AiWorkspaceSnapshot(
            allEvents = listOf(active, second),
            activeEvent = active,
            guests = guests,
            tasks = tasks,
            memories = memories,
            tables = tables,
            nowMillis = nowMillis
        )
    }

    @Test
    fun `dispatcher read tools return accurate user-scoped event guest task table and album data`() {
        val dispatcher = AiWorkspaceToolDispatcher(sampleSnapshot())

        val overview = dispatcher.execute("getEventOverview", emptyMap())
        assertTrue(overview["hasActiveEvent"]?.jsonPrimitive?.booleanOrNull == true)
        assertEquals("Elif & Mert Düğünü", overview["title"]?.jsonPrimitive?.content)
        assertEquals(10, overview["daysRemaining"]?.jsonPrimitive?.intOrNull)

        val eventsRes = dispatcher.execute("listEvents", emptyMap())
        assertEquals(2, eventsRes["count"]?.jsonPrimitive?.intOrNull)

        val guestStats = dispatcher.execute("getGuestStats", mapOf("filterStatus" to JsonPrimitive("ALL")))
        assertEquals(3, guestStats["totalRecords"]?.jsonPrimitive?.intOrNull)
        assertEquals(2, guestStats["attendingHeads"]?.jsonPrimitive?.intOrNull)
        assertEquals(3, guestStats["pendingHeads"]?.jsonPrimitive?.intOrNull)

        val pendingRsvp = dispatcher.execute("listPendingRsvpGuests", emptyMap())
        assertEquals(1, pendingRsvp["pendingCount"]?.jsonPrimitive?.intOrNull)

        val taskStatus = dispatcher.execute("getPrepTaskStatus", mapOf("filter" to JsonPrimitive("pending")))
        assertEquals(2, taskStatus["totalTasks"]?.jsonPrimitive?.intOrNull)
        assertEquals(1, taskStatus["completedCount"]?.jsonPrimitive?.intOrNull)
        assertEquals(1, taskStatus["pendingCount"]?.jsonPrimitive?.intOrNull)

        val tableSummary = dispatcher.execute("getTablePlanSummary", emptyMap())
        assertEquals(2, tableSummary["tableCount"]?.jsonPrimitive?.intOrNull)
        assertEquals(1, tableSummary["unseatedCount"]?.jsonPrimitive?.intOrNull)

        val albumSummary = dispatcher.execute("getAlbumSummary", emptyMap())
        assertEquals(2, albumSummary["totalMemories"]?.jsonPrimitive?.intOrNull)
        assertEquals(1, albumSummary["photoCount"]?.jsonPrimitive?.intOrNull)
        assertEquals(1, albumSummary["videoCount"]?.jsonPrimitive?.intOrNull)
        assertEquals(1, albumSummary["bestShotCount"]?.jsonPrimitive?.intOrNull)
    }

    @Test
    fun `dispatcher proposal tools guard duplicates and require confirmation`() {
        val dispatcher = AiWorkspaceToolDispatcher(sampleSnapshot())

        // Duplicate against existing task (case-insensitive)
        val dupExisting = dispatcher.execute(
            "proposePreparationTask",
            mapOf("title" to JsonPrimitive("çiçekçiyi onayla"), "category" to JsonPrimitive("Dekorasyon"))
        )
        assertEquals("duplicate", dupExisting["status"]?.jsonPrimitive?.content)
        assertTrue(dispatcher.collectedProposals.isEmpty())

        // Valid new task creates PENDING proposal
        val added = dispatcher.execute(
            "proposePreparationTask",
            mapOf(
                "title" to JsonPrimitive("Ses sistemi provası yap"),
                "category" to JsonPrimitive("Müzik"),
                "dueDateLabel" to JsonPrimitive("12 Haziran")
            )
        )
        assertEquals("pending_user_confirmation", added["status"]?.jsonPrimitive?.content)
        assertEquals(1, dispatcher.collectedProposals.size)
        val firstProp = dispatcher.collectedProposals.first() as AiActionProposal.AddPrepTaskProposal
        assertEquals(AiProposalStatus.PENDING, firstProp.status)
        assertEquals("Ses sistemi provası yap", firstProp.title)

        // Second identical proposal in same turn is also rejected as duplicate
        val dupProposal = dispatcher.execute(
            "proposePreparationTask",
            mapOf("title" to JsonPrimitive("Ses sistemi provası yap"))
        )
        assertEquals("duplicate", dupProposal["status"]?.jsonPrimitive?.content)
        assertEquals(1, dispatcher.collectedProposals.size)

        // Complete existing pending task
        val completeRes = dispatcher.execute(
            "proposeCompletePreparationTask",
            mapOf("taskTitleOrQuery" to JsonPrimitive("Çiçekçiyi"))
        )
        assertEquals("pending_user_confirmation", completeRes["status"]?.jsonPrimitive?.content)

        // Assign guest to table
        val assignRes = dispatcher.execute(
            "proposeAssignGuestTable",
            mapOf("guestName" to JsonPrimitive("Zeynep"), "tableNumber" to JsonPrimitive("2"))
        )
        assertEquals("pending_user_confirmation", assignRes["status"]?.jsonPrimitive?.content)
        assertEquals(3, dispatcher.collectedProposals.size)

        val dismissed = firstProp.withStatus(AiProposalStatus.DISMISSED)
        assertEquals(AiProposalStatus.DISMISSED, dismissed.status)
    }

    @Test
    fun `dispatcher returns clean noActiveEvent response when activeEvent is null`() {
        val dispatcher = AiWorkspaceToolDispatcher(AiWorkspaceSnapshot(allEvents = emptyList(), activeEvent = null))
        val overview = dispatcher.execute("getEventOverview", emptyMap())
        assertFalse(overview["hasActiveEvent"]?.jsonPrimitive?.booleanOrNull == true)
        val stats = dispatcher.execute("getGuestStats", emptyMap())
        assertFalse(stats["hasActiveEvent"]?.jsonPrimitive?.booleanOrNull == true)
    }

    @Test
    fun `classifyAiError maps network appcheck quota and timeout errors to Turkish`() {
        assertTrue(classifyAiError(SocketTimeoutException("timeout")).contains("60 saniye"))
        assertTrue(classifyAiError(UnknownHostException("offline")).contains("İnternet"))
        assertTrue(classifyAiError(IOException("io fail")).contains("İnternet"))
        assertTrue(classifyAiError(RuntimeException("HTTP 403 App Check token failed")).contains("App Check"))
        assertTrue(classifyAiError(RuntimeException("429 RESOURCE_EXHAUSTED quota")).contains("limiti"))
        assertTrue(classifyAiError(RuntimeException("401 UNAUTHENTICATED")).contains("yetkilendirmesi"))
        assertTrue(classifyAiError(IllegalStateException("Asistan boş yanıt döndürdü.")).contains("anlamlı bir yanıt"))
    }

    @Test
    fun `clampAspectRatio handles extreme and invalid image bounds safely`() {
        assertEquals(0.85f, QrAndMediaUtils.clampAspectRatio(0, 100), 0.001f)
        assertEquals(0.85f, QrAndMediaUtils.clampAspectRatio(100, -5), 0.001f)
        assertEquals(0.65f, QrAndMediaUtils.clampAspectRatio(300, 1200), 0.001f)
        assertEquals(1.65f, QrAndMediaUtils.clampAspectRatio(2000, 500), 0.001f)
        assertEquals(1.0f, QrAndMediaUtils.clampAspectRatio(1080, 1080), 0.001f)
    }
}
