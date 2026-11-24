package com.example.data.repository

import com.example.data.model.DavetimCatalog
import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import com.example.data.model.SubscriptionPackage
import com.example.data.model.UserProfile
import com.example.data.model.VoiceMemory
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Local session-only repository used exclusively when the user taps
 * "Misafir Girişi (Test Modu)" on AuthScreen.
 *
 * Makes zero Firestore or FirebaseAuth calls and keeps all data strictly in memory
 * so organizers can explore and test CRUD screens offline without Google Sign-In.
 */
class GuestPreviewRepository : DavetimDataGateway {

    private val previewUid = "guest_preview"
    private val defaultEventId = "preview_event_1"

    private val profileFlow = MutableStateFlow<UserProfile?>(
        UserProfile(
            id = previewUid,
            userId = previewUid,
            displayName = "Misafir Kullanıcı",
            email = "Test Modu (Yerel Oturum)",
            selectedPlan = "starter",
            kvkkAiConsent = false,
            dataRetentionDays = 365L,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
    )

    private val eventsFlow = MutableStateFlow(
        listOf(
            DavetimEvent(
                id = defaultEventId,
                userId = previewUid,
                title = "Zeynep & Ahmet Düğünü (Örnek)",
                eventType = "Düğün",
                hostNames = "Zeynep & Ahmet",
                eventDate = "15 Haziran 2027",
                eventDateMillis = System.currentTimeMillis() + 32L * 86_400_000L,
                startTime = "19:30",
                venueName = "Saklı Bahçe Davet Alanı",
                address = "Beşiktaş, İstanbul",
                mapsUrl = "https://maps.google.com/?q=Besiktas+Istanbul",
                invitationMessage = "En mutlu günümüzde sizleri de aramızda görmekten mutluluk duyarız.",
                contactInfo = "0555 000 00 00",
                rsvpDeadline = "1 Haziran 2027",
                templateCategory = "Eternal Romance",
                accentColorHex = "#C4964C",
                coverImageUri = "preset://garden",
                fontStyleKey = "romantic",
                textPlacement = "bottom",
                eventProgram = "19:00 Karşılama Kokteyli • 20:00 Nikâh Merasimi • 21:00 İlk Dans & Akşam Yemeği",
                shareToken = "dvt_preview_demo2026",
                albumOpen = true,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        )
    )

    private val guestsFlow = MutableStateFlow(
        listOf(
            Guest(
                id = "preview_guest_1",
                userId = previewUid,
                eventId = defaultEventId,
                fullName = "Ayşe Demir",
                phone = "0532 111 22 33",
                rsvpStatus = RsvpStatus.ATTENDING.name,
                partySize = 2L,
                groupTag = "Gelin Tarafı",
                tableNumber = "4",
                note = "Vejetaryen menü",
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            ),
            Guest(
                id = "preview_guest_2",
                userId = previewUid,
                eventId = defaultEventId,
                fullName = "Mehmet Kaya",
                phone = "0533 444 55 66",
                rsvpStatus = RsvpStatus.PENDING.name,
                partySize = 1L,
                groupTag = "Arkadaşlar",
                tableNumber = "7",
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            ),
            Guest(
                id = "preview_guest_3",
                userId = previewUid,
                eventId = defaultEventId,
                fullName = "Elif & Can Yılmaz",
                rsvpStatus = RsvpStatus.DECLINED.name,
                partySize = 2L,
                groupTag = "Damat Tarafı",
                note = "Şehir dışında olacaklar",
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        )
    )

    private val tasksFlow = MutableStateFlow(
        DavetimCatalog.defaultPrepTasks.mapIndexed { idx, (title, cat) ->
            PrepTask(
                id = "preview_task_${idx + 1}",
                userId = previewUid,
                eventId = defaultEventId,
                title = title,
                category = cat,
                completed = idx == 0,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        }
    )

    private val memoriesFlow = MutableStateFlow<List<MemoryItem>>(emptyList())
    private val voiceNotesFlow = MutableStateFlow<List<VoiceMemory>>(emptyList())

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = profileFlow

    override suspend fun ensureUserProfile(displayName: String?, email: String?): Result<Unit> =
        Result.success(Unit)

    override suspend fun updatePrivacyPreferences(
        kvkkAiConsent: Boolean,
        dataRetentionDays: Long,
        selectedPlan: String?
    ): Result<Unit> {
        profileFlow.update { current ->
            current?.copy(
                kvkkAiConsent = kvkkAiConsent,
                dataRetentionDays = dataRetentionDays.coerceIn(30L, 3650L),
                selectedPlan = selectedPlan ?: current.selectedPlan,
                updatedAt = Timestamp.now()
            )
        }
        return Result.success(Unit)
    }

    override fun observePackages(): Flow<List<SubscriptionPackage>> =
        MutableStateFlow(DavetimCatalog.defaultPackages)

    override fun observeEvents(userId: String): Flow<List<DavetimEvent>> = eventsFlow

    override suspend fun createEvent(
        title: String,
        eventType: String,
        hostNames: String,
        eventDate: String,
        eventDateMillis: Long,
        startTime: String,
        venueName: String,
        address: String?,
        mapsUrl: String?,
        invitationMessage: String?,
        contactInfo: String?,
        rsvpDeadline: String?,
        templateCategory: String,
        accentColorHex: String,
        coverImageUri: String?,
        fontStyleKey: String,
        textPlacement: String,
        eventProgram: String?,
        seedDefaultTasks: Boolean
    ): Result<String> {
        val cleanTitle = title.trim().take(100)
        val cleanHosts = hostNames.trim().take(120)
        val cleanVenue = venueName.trim().take(120)
        if (cleanTitle.isEmpty() || cleanHosts.isEmpty() || cleanVenue.isEmpty()) {
            return Result.failure(IllegalArgumentException("Başlık, sahip isimleri ve mekân zorunludur."))
        }
        val newId = "preview_evt_${UUID.randomUUID().toString().take(8)}"
        val now = Timestamp.now()
        val newEvent = DavetimEvent(
            id = newId,
            userId = previewUid,
            title = cleanTitle,
            eventType = eventType.trim().ifEmpty { "Düğün" }.take(40),
            hostNames = cleanHosts,
            eventDate = eventDate.trim().ifEmpty { "Yakında" }.take(40),
            eventDateMillis = eventDateMillis.coerceAtLeast(0L),
            startTime = startTime.trim().ifEmpty { "19:00" }.take(20),
            venueName = cleanVenue,
            address = address?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
            mapsUrl = mapsUrl?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
            invitationMessage = invitationMessage?.trim()?.take(1000)?.takeIf { it.isNotEmpty() },
            contactInfo = contactInfo?.trim()?.take(120)?.takeIf { it.isNotEmpty() },
            rsvpDeadline = rsvpDeadline?.trim()?.take(60)?.takeIf { it.isNotEmpty() },
            templateCategory = templateCategory.trim().ifEmpty { "Çiçekli" }.take(50),
            accentColorHex = accentColorHex.trim().ifEmpty { "#C4964C" }.take(20),
            coverImageUri = coverImageUri?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
            fontStyleKey = fontStyleKey.trim().ifEmpty { "editorial" }.take(40),
            textPlacement = textPlacement.trim().ifEmpty { "center" }.take(20),
            eventProgram = eventProgram?.trim()?.take(600)?.takeIf { it.isNotEmpty() },
            shareToken = "dvt_demo_${UUID.randomUUID().toString().take(8)}",
            albumOpen = true,
            createdAt = now,
            updatedAt = now
        )
        eventsFlow.update { listOf(newEvent) + it }
        if (seedDefaultTasks) {
            val seeded = DavetimCatalog.defaultPrepTasks.map { (taskTitle, category) ->
                PrepTask(
                    id = "preview_tsk_${UUID.randomUUID().toString().take(8)}",
                    userId = previewUid,
                    eventId = newId,
                    title = taskTitle,
                    category = category,
                    completed = false,
                    createdAt = now,
                    updatedAt = now
                )
            }
            tasksFlow.update { it + seeded }
        }
        return Result.success(newId)
    }

    override suspend fun updateInvitationDesign(
        eventId: String,
        title: String,
        hostNames: String,
        eventDate: String,
        eventDateMillis: Long,
        startTime: String,
        venueName: String,
        address: String?,
        mapsUrl: String?,
        invitationMessage: String?,
        contactInfo: String?,
        rsvpDeadline: String?,
        templateCategory: String,
        accentColorHex: String,
        coverImageUri: String?,
        fontStyleKey: String,
        textPlacement: String,
        eventProgram: String?
    ): Result<Unit> {
        eventsFlow.update { list ->
            list.map { evt ->
                if (evt.id == eventId) {
                    evt.copy(
                        title = title.trim().ifEmpty { evt.title }.take(100),
                        hostNames = hostNames.trim().ifEmpty { evt.hostNames }.take(120),
                        eventDate = eventDate.trim().ifEmpty { evt.eventDate }.take(40),
                        eventDateMillis = eventDateMillis.coerceAtLeast(0L),
                        startTime = startTime.trim().ifEmpty { evt.startTime }.take(20),
                        venueName = venueName.trim().ifEmpty { evt.venueName }.take(120),
                        address = address?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                        mapsUrl = mapsUrl?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                        invitationMessage = invitationMessage?.trim()?.take(1000)?.takeIf { it.isNotEmpty() },
                        contactInfo = contactInfo?.trim()?.take(120)?.takeIf { it.isNotEmpty() },
                        rsvpDeadline = rsvpDeadline?.trim()?.take(60)?.takeIf { it.isNotEmpty() },
                        templateCategory = templateCategory.trim().ifEmpty { "Çiçekli" }.take(50),
                        accentColorHex = accentColorHex.trim().ifEmpty { "#C4964C" }.take(20),
                        coverImageUri = coverImageUri?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                        fontStyleKey = fontStyleKey.trim().ifEmpty { "editorial" }.take(40),
                        textPlacement = textPlacement.trim().ifEmpty { "center" }.take(20),
                        eventProgram = eventProgram?.trim()?.take(600)?.takeIf { it.isNotEmpty() },
                        updatedAt = Timestamp.now()
                    )
                } else evt
            }
        }
        return Result.success(Unit)
    }

    override suspend fun toggleAlbumAccess(eventId: String, albumOpen: Boolean): Result<Unit> {
        eventsFlow.update { list ->
            list.map { if (it.id == eventId) it.copy(albumOpen = albumOpen, updatedAt = Timestamp.now()) else it }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteEventCascade(eventId: String): Result<Unit> {
        eventsFlow.update { list -> list.filterNot { it.id == eventId } }
        guestsFlow.update { list -> list.filterNot { it.eventId == eventId } }
        tasksFlow.update { list -> list.filterNot { it.eventId == eventId } }
        memoriesFlow.update { list -> list.filterNot { it.eventId == eventId } }
        voiceNotesFlow.update { list -> list.filterNot { it.eventId == eventId } }
        return Result.success(Unit)
    }

    override suspend fun deleteAllUserData(): Result<Unit> {
        eventsFlow.value = emptyList()
        guestsFlow.value = emptyList()
        tasksFlow.value = emptyList()
        memoriesFlow.value = emptyList()
        voiceNotesFlow.value = emptyList()
        return Result.success(Unit)
    }

    override fun observeGuests(userId: String, eventId: String): Flow<List<Guest>> =
        guestsFlow.map { list ->
            list.filter { it.eventId == eventId }.sortedBy { it.fullName.lowercase() }
        }

    override suspend fun addGuest(
        eventId: String,
        fullName: String,
        phone: String?,
        rsvpStatus: RsvpStatus,
        partySize: Long,
        groupTag: String?,
        tableNumber: String?,
        note: String?
    ): Result<Unit> {
        val cleanName = fullName.trim().take(80)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Misafir adı boş bırakılamaz."))
        }
        val now = Timestamp.now()
        val guest = Guest(
            id = "preview_g_${UUID.randomUUID().toString().take(8)}",
            userId = previewUid,
            eventId = eventId,
            fullName = cleanName,
            phone = phone?.trim()?.take(30)?.takeIf { it.isNotEmpty() },
            rsvpStatus = rsvpStatus.name,
            partySize = partySize.coerceIn(1L, 20L),
            groupTag = groupTag?.trim()?.take(40)?.takeIf { it.isNotEmpty() },
            tableNumber = tableNumber?.trim()?.take(20)?.takeIf { it.isNotEmpty() },
            note = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
            createdAt = now,
            updatedAt = now
        )
        guestsFlow.update { it + guest }
        return Result.success(Unit)
    }

    override suspend fun updateGuest(
        eventId: String,
        guestId: String,
        fullName: String,
        phone: String?,
        rsvpStatus: RsvpStatus,
        partySize: Long,
        groupTag: String?,
        tableNumber: String?,
        note: String?
    ): Result<Unit> {
        val cleanName = fullName.trim().take(80)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Misafir adı boş bırakılamaz."))
        }
        guestsFlow.update { list ->
            list.map { g ->
                if (g.id == guestId && g.eventId == eventId) {
                    g.copy(
                        fullName = cleanName,
                        phone = phone?.trim()?.take(30)?.takeIf { it.isNotEmpty() },
                        rsvpStatus = rsvpStatus.name,
                        partySize = partySize.coerceIn(1L, 20L),
                        groupTag = groupTag?.trim()?.take(40)?.takeIf { it.isNotEmpty() },
                        tableNumber = tableNumber?.trim()?.take(20)?.takeIf { it.isNotEmpty() },
                        note = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                        updatedAt = Timestamp.now()
                    )
                } else g
            }
        }
        return Result.success(Unit)
    }

    override suspend fun updateGuestRsvp(
        eventId: String,
        guestId: String,
        rsvpStatus: RsvpStatus
    ): Result<Unit> {
        guestsFlow.update { list ->
            list.map { g ->
                if (g.id == guestId && g.eventId == eventId) {
                    g.copy(rsvpStatus = rsvpStatus.name, updatedAt = Timestamp.now())
                } else g
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteGuest(eventId: String, guestId: String): Result<Unit> {
        guestsFlow.update { list -> list.filterNot { it.id == guestId && it.eventId == eventId } }
        return Result.success(Unit)
    }

    override fun observeTasks(userId: String, eventId: String): Flow<List<PrepTask>> =
        tasksFlow.map { list -> list.filter { it.eventId == eventId }.sortedBy { it.completed } }

    override suspend fun addTask(
        eventId: String,
        title: String,
        category: String,
        dueDateLabel: String?
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Görev başlığı boş olamaz."))
        val now = Timestamp.now()
        val task = PrepTask(
            id = "preview_t_${UUID.randomUUID().toString().take(8)}",
            userId = previewUid,
            eventId = eventId,
            title = cleanTitle,
            category = category.trim().ifEmpty { "Genel" }.take(40),
            completed = false,
            dueDateLabel = dueDateLabel?.trim()?.take(40)?.takeIf { it.isNotEmpty() },
            createdAt = now,
            updatedAt = now
        )
        tasksFlow.update { it + task }
        return Result.success(Unit)
    }

    override suspend fun toggleTaskCompleted(eventId: String, taskId: String, completed: Boolean): Result<Unit> {
        tasksFlow.update { list ->
            list.map { if (it.id == taskId && it.eventId == eventId) it.copy(completed = completed, updatedAt = Timestamp.now()) else it }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteTask(eventId: String, taskId: String): Result<Unit> {
        tasksFlow.update { list -> list.filterNot { it.id == taskId && it.eventId == eventId } }
        return Result.success(Unit)
    }

    override fun observeMemories(userId: String, eventId: String): Flow<List<MemoryItem>> =
        memoriesFlow.map { list -> list.filter { it.eventId == eventId } }

    override suspend fun addMemory(
        eventId: String,
        guestName: String?,
        guestMessage: String?,
        mediaType: String,
        localFileUri: String,
        fileName: String,
        fileSizeBytes: Long,
        sha256Hash: String?
    ): Result<String> {
        val id = "preview_m_${UUID.randomUUID().toString().take(8)}"
        val now = Timestamp.now()
        val mem = MemoryItem(
            id = id,
            userId = previewUid,
            eventId = eventId,
            guestName = guestName?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
            guestMessage = guestMessage?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
            mediaType = if (mediaType == "VIDEO") "VIDEO" else "PHOTO",
            localFileUri = localFileUri.take(500),
            fileName = fileName.take(150),
            fileSizeBytes = fileSizeBytes.coerceIn(0L, 104_857_600L),
            sha256Hash = sha256Hash?.take(128)?.takeIf { it.isNotEmpty() },
            createdAt = now,
            updatedAt = now
        )
        memoriesFlow.update { listOf(mem) + it }
        return Result.success(id)
    }

    override suspend fun updateMemoryAiTags(
        eventId: String,
        memoryId: String,
        aiCategory: String,
        blurryFlag: Boolean,
        bestShotFlag: Boolean,
        aiSummary: String?
    ): Result<Unit> {
        memoriesFlow.update { list ->
            list.map {
                if (it.id == memoryId && it.eventId == eventId) {
                    it.copy(
                        aiCategory = aiCategory.trim().ifEmpty { "Genel" }.take(40),
                        blurryFlag = blurryFlag,
                        bestShotFlag = bestShotFlag,
                        aiSummary = aiSummary?.trim()?.take(250)?.takeIf { s -> s.isNotEmpty() },
                        updatedAt = Timestamp.now()
                    )
                } else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun toggleMemoryApproval(
        eventId: String,
        memoryId: String,
        approved: Boolean
    ): Result<Unit> {
        memoriesFlow.update { list ->
            list.map {
                if (it.id == memoryId && it.eventId == eventId) {
                    it.copy(organizerApproved = approved, updatedAt = Timestamp.now())
                } else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteMemory(eventId: String, memoryId: String): Result<Unit> {
        memoriesFlow.update { list -> list.filterNot { it.id == memoryId && it.eventId == eventId } }
        return Result.success(Unit)
    }

    override fun observeVoiceNotes(userId: String, eventId: String): Flow<List<VoiceMemory>> =
        voiceNotesFlow.map { list -> list.filter { it.eventId == eventId } }

    override suspend fun addVoiceNote(
        eventId: String,
        guestName: String,
        noteText: String?,
        localAudioPath: String,
        durationSeconds: Long
    ): Result<Unit> {
        val now = Timestamp.now()
        val note = VoiceMemory(
            id = "preview_v_${UUID.randomUUID().toString().take(8)}",
            userId = previewUid,
            eventId = eventId,
            guestName = guestName.trim().ifEmpty { "Misafir" }.take(80),
            noteText = noteText?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
            localAudioPath = localAudioPath.take(500),
            durationSeconds = durationSeconds.coerceIn(0L, 600L),
            createdAt = now,
            updatedAt = now
        )
        voiceNotesFlow.update { listOf(note) + it }
        return Result.success(Unit)
    }

    override suspend fun deleteVoiceNote(eventId: String, noteId: String): Result<Unit> {
        voiceNotesFlow.update { list -> list.filterNot { it.id == noteId && it.eventId == eventId } }
        return Result.success(Unit)
    }
}
