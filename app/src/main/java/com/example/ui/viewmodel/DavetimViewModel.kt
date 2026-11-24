package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiAssistantRole
import com.example.data.ai.AiChatModelOption
import com.example.data.ai.AiImageAspectOption
import com.example.data.ai.AiInvitationDesignResult
import com.example.data.ai.AiMapGroundingPlace
import com.example.data.ai.AiVenueGroundingResult
import com.example.data.ai.DavetimAiRepository
import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import com.example.data.model.SubscriptionPackage
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.VoiceMemory
import com.example.data.repository.DavetimDataGateway
import com.example.util.QrAndMediaUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AssistantChatMessage(
    val isUser: Boolean,
    val text: String,
    val mapPlaces: List<AiMapGroundingPlace> = emptyList(),
    val modelLabel: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class DavetimViewModel(
    private val repository: DavetimDataGateway,
    private val aiRepository: DavetimAiRepository,
    private val currentUserId: String,
    userDisplayName: String?,
    userEmail: String?
) : ViewModel() {

    private val _selectedEventId = MutableStateFlow<String?>(null)
    val selectedEventId: StateFlow<String?> = _selectedEventId.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _aiInvitationState = MutableStateFlow<UiState<AiInvitationDesignResult>?>(null)
    val aiInvitationState: StateFlow<UiState<AiInvitationDesignResult>?> = _aiInvitationState.asStateFlow()

    private val _assistantMessages = MutableStateFlow<List<AssistantChatMessage>>(emptyList())
    val assistantMessages: StateFlow<List<AssistantChatMessage>> = _assistantMessages.asStateFlow()

    private val _assistantStreamingText = MutableStateFlow<String?>(null)
    val assistantStreamingText: StateFlow<String?> = _assistantStreamingText.asStateFlow()

    private val _assistantStreamingPlaces = MutableStateFlow<List<AiMapGroundingPlace>>(emptyList())
    val assistantStreamingPlaces: StateFlow<List<AiMapGroundingPlace>> = _assistantStreamingPlaces.asStateFlow()

    private val _isAssistantBusy = MutableStateFlow(false)
    val isAssistantBusy: StateFlow<Boolean> = _isAssistantBusy.asStateFlow()

    private val _selectedChatModel = MutableStateFlow(AiChatModelOption.BALANCED)
    val selectedChatModel: StateFlow<AiChatModelOption> = _selectedChatModel.asStateFlow()

    private val _selectedAssistantRole = MutableStateFlow(AiAssistantRole.PLANNER)
    val selectedAssistantRole: StateFlow<AiAssistantRole> = _selectedAssistantRole.asStateFlow()

    private val _useMapsGroundingInChat = MutableStateFlow(true)
    val useMapsGroundingInChat: StateFlow<Boolean> = _useMapsGroundingInChat.asStateFlow()

    private val _aiImageState = MutableStateFlow<UiState<Bitmap>?>(null)
    val aiImageState: StateFlow<UiState<Bitmap>?> = _aiImageState.asStateFlow()

    private val _venueSearchState = MutableStateFlow<UiState<AiVenueGroundingResult>?>(null)
    val venueSearchState: StateFlow<UiState<AiVenueGroundingResult>?> = _venueSearchState.asStateFlow()

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    private val _uploadSuccessMessage = MutableStateFlow<String?>(null)
    val uploadSuccessMessage: StateFlow<String?> = _uploadSuccessMessage.asStateFlow()

    private val _analyzingMemoryIds = MutableStateFlow<Set<String>>(emptySet())
    val analyzingMemoryIds: StateFlow<Set<String>> = _analyzingMemoryIds.asStateFlow()

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            unwrapAndLog("observeProfile", error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val packages: StateFlow<List<SubscriptionPackage>> = repository.observePackages()
        .catch { error ->
            unwrapAndLog("observePackages", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val eventsState: StateFlow<UiState<List<DavetimEvent>>> = repository.observeEvents(currentUserId)
        .asUiState("Organizasyonlar yüklenemedi.")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activeEvent: StateFlow<DavetimEvent?> = combine(eventsState, _selectedEventId) { state, selectedId ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        if (list.isEmpty()) null
        else list.firstOrNull { it.id == selectedId } ?: list.first()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val guestsState: StateFlow<UiState<List<Guest>>> = activeEvent
        .flatMapLatest { event ->
            if (event == null) flowOf(UiState.Success(emptyList()))
            else repository.observeGuests(currentUserId, event.id).asUiState("Misafir listesi yüklenemedi.")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val tasksState: StateFlow<UiState<List<PrepTask>>> = activeEvent
        .flatMapLatest { event ->
            if (event == null) flowOf(UiState.Success(emptyList()))
            else repository.observeTasks(currentUserId, event.id).asUiState("Hazırlık takvimi yüklenemedi.")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val memoriesState: StateFlow<UiState<List<MemoryItem>>> = activeEvent
        .flatMapLatest { event ->
            if (event == null) flowOf(UiState.Success(emptyList()))
            else repository.observeMemories(currentUserId, event.id).asUiState("Anı albümü yüklenemedi.")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val voiceNotesState: StateFlow<UiState<List<VoiceMemory>>> = activeEvent
        .flatMapLatest { event ->
            if (event == null) flowOf(UiState.Success(emptyList()))
            else repository.observeVoiceNotes(currentUserId, event.id).asUiState("Sesli anı defteri yüklenemedi.")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(userDisplayName, userEmail)
        }
    }

    fun selectEvent(eventId: String) {
        _selectedEventId.value = eventId
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearUploadSuccess() {
        _uploadSuccessMessage.value = null
    }

    fun createEvent(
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
        fontStyleKey: String = "editorial",
        textPlacement: String = "center",
        eventProgram: String? = null,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.createEvent(
                title = title,
                eventType = eventType,
                hostNames = hostNames,
                eventDate = eventDate,
                eventDateMillis = eventDateMillis,
                startTime = startTime,
                venueName = venueName,
                address = address,
                mapsUrl = mapsUrl,
                invitationMessage = invitationMessage,
                contactInfo = contactInfo,
                rsvpDeadline = rsvpDeadline,
                templateCategory = templateCategory,
                accentColorHex = accentColorHex,
                coverImageUri = coverImageUri,
                fontStyleKey = fontStyleKey,
                textPlacement = textPlacement,
                eventProgram = eventProgram
            ).onSuccess { newId ->
                _selectedEventId.value = newId
                _snackbarMessage.value = "Organizasyon ve dijital davetiyeniz oluşturuldu!"
                onCreated(newId)
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Organizasyon oluşturulamadı."
            }
        }
    }

    fun updateInvitationDesign(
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
        fontStyleKey: String = "editorial",
        textPlacement: String = "center",
        eventProgram: String? = null
    ) {
        viewModelScope.launch {
            repository.updateInvitationDesign(
                eventId = eventId,
                title = title,
                hostNames = hostNames,
                eventDate = eventDate,
                eventDateMillis = eventDateMillis,
                startTime = startTime,
                venueName = venueName,
                address = address,
                mapsUrl = mapsUrl,
                invitationMessage = invitationMessage,
                contactInfo = contactInfo,
                rsvpDeadline = rsvpDeadline,
                templateCategory = templateCategory,
                accentColorHex = accentColorHex,
                coverImageUri = coverImageUri,
                fontStyleKey = fontStyleKey,
                textPlacement = textPlacement,
                eventProgram = eventProgram
            ).onSuccess {
                _snackbarMessage.value = "Davetiye tasarımı kaydedildi."
            }.onFailure {
                _snackbarMessage.value = it.message ?: "Davetiye güncellenemedi."
            }
        }
    }

    fun toggleAlbumAccess(eventId: String, open: Boolean) {
        viewModelScope.launch {
            repository.toggleAlbumAccess(eventId, open)
                .onSuccess {
                    _snackbarMessage.value = if (open) "Albüm erişimi açıldı." else "Albüm erişimi kapatıldı."
                }
                .onFailure {
                    _snackbarMessage.value = it.message ?: "Albüm durumu güncellenemedi."
                }
        }
    }

    fun deleteEvent(eventId: String) {
        viewModelScope.launch {
            repository.deleteEventCascade(eventId)
                .onSuccess {
                    if (_selectedEventId.value == eventId) _selectedEventId.value = null
                    _snackbarMessage.value = "Organizasyon silindi."
                }
                .onFailure {
                    _snackbarMessage.value = it.message ?: "Organizasyon silinemedi."
                }
        }
    }

    // --- GUESTS ---

    fun addGuest(
        eventId: String,
        fullName: String,
        phone: String?,
        rsvpStatus: RsvpStatus,
        partySize: Long,
        groupTag: String?,
        tableNumber: String?,
        note: String?
    ) {
        viewModelScope.launch {
            repository.addGuest(eventId, fullName, phone, rsvpStatus, partySize, groupTag, tableNumber, note)
                .onSuccess { _snackbarMessage.value = "$fullName misafir listesine eklendi." }
                .onFailure { _snackbarMessage.value = it.message ?: "Misafir eklenemedi." }
        }
    }

    fun updateGuest(
        eventId: String,
        guestId: String,
        fullName: String,
        phone: String?,
        rsvpStatus: RsvpStatus,
        partySize: Long,
        groupTag: String?,
        tableNumber: String?,
        note: String?
    ) {
        viewModelScope.launch {
            repository.updateGuest(eventId, guestId, fullName, phone, rsvpStatus, partySize, groupTag, tableNumber, note)
                .onSuccess { _snackbarMessage.value = "$fullName bilgileri güncellendi." }
                .onFailure { _snackbarMessage.value = it.message ?: "Misafir güncellenemedi." }
        }
    }

    fun updateGuestRsvp(eventId: String, guestId: String, status: RsvpStatus) {
        viewModelScope.launch {
            repository.updateGuestRsvp(eventId, guestId, status)
                .onSuccess { _snackbarMessage.value = "Katılım durumu \"${status.labelTr}\" olarak güncellendi." }
                .onFailure { _snackbarMessage.value = it.message ?: "Katılım durumu güncellenemedi." }
        }
    }

    fun deleteGuest(eventId: String, guestId: String) {
        viewModelScope.launch {
            repository.deleteGuest(eventId, guestId)
                .onFailure { _snackbarMessage.value = it.message ?: "Misafir silinemedi." }
        }
    }

    // --- TASKS ---

    fun addTask(eventId: String, title: String, category: String, dueDateLabel: String?) {
        viewModelScope.launch {
            repository.addTask(eventId, title, category, dueDateLabel)
                .onSuccess { _snackbarMessage.value = "Hazırlık görevi eklendi." }
                .onFailure { _snackbarMessage.value = it.message ?: "Görev eklenemedi." }
        }
    }

    fun toggleTask(eventId: String, taskId: String, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(eventId, taskId, completed)
                .onFailure { _snackbarMessage.value = it.message ?: "Görev güncellenemedi." }
        }
    }

    fun deleteTask(eventId: String, taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(eventId, taskId)
                .onFailure { _snackbarMessage.value = it.message ?: "Görev silinemedi." }
        }
    }

    // --- MEMORIES UPLOAD & AI ANALYSIS ---

    fun uploadPickedMemories(
        context: Context,
        event: DavetimEvent,
        uris: List<Uri>,
        guestName: String?,
        guestMessage: String?
    ) {
        if (!event.albumOpen) {
            _snackbarMessage.value = "Bu organizasyonun albüm yüklemesi kapatılmış."
            return
        }
        if (uris.isEmpty()) return

        viewModelScope.launch {
            val existingHashes = ((memoriesState.value as? UiState.Success)?.data ?: emptyList())
                .mapNotNull { it.sha256Hash }
                .toSet()

            var uploadedCount = 0
            var duplicateCount = 0
            var failCount = 0

            uris.forEachIndexed { index, uri ->
                _uploadProgress.value = (index + 0.3f) / uris.size.toFloat()
                val copied = QrAndMediaUtils.copyPickedMediaToAppStorage(context, uri, event.id)
                if (copied == null) {
                    failCount++
                    return@forEachIndexed
                }
                val (localUri, fileName, meta) = copied
                val (sizeBytes, mediaType, sha256) = meta
                if (sizeBytes > 104_857_600L) {
                    failCount++
                    return@forEachIndexed
                }
                if (sha256 in existingHashes) {
                    duplicateCount++
                    return@forEachIndexed
                }

                val res = repository.addMemory(
                    eventId = event.id,
                    guestName = guestName,
                    guestMessage = guestMessage,
                    mediaType = mediaType,
                    localFileUri = localUri,
                    fileName = fileName,
                    fileSizeBytes = sizeBytes,
                    sha256Hash = sha256
                )
                if (res.isSuccess) uploadedCount++ else failCount++
                _uploadProgress.value = (index + 1f) / uris.size.toFloat()
            }

            _uploadProgress.value = null
            if (uploadedCount > 0) {
                val extra = buildString {
                    if (duplicateCount > 0) append(" ($duplicateCount tekrar eden dosya atlandı)")
                    if (failCount > 0) append(" ($failCount yüklenemedi)")
                }
                _uploadSuccessMessage.value = "Anını bizimle paylaştığın için teşekkür ederiz! $uploadedCount dosya albüme eklendi.$extra"
            } else if (duplicateCount > 0) {
                _snackbarMessage.value = "Seçilen $duplicateCount dosya zaten albümde mevcut."
            } else {
                _snackbarMessage.value = "Dosyalar yüklenirken hata oluştu. Tekrar deneyin."
            }
        }
    }

    fun analyzePhotosWithAi(eventId: String, items: List<MemoryItem>) {
        val photosToAnalyze = items.filter { it.mediaType == "PHOTO" && it.aiCategory == "Genel" }.take(8)
        if (photosToAnalyze.isEmpty()) {
            _snackbarMessage.value = "Analiz edilecek yeni fotoğraf bulunamadı."
            return
        }
        viewModelScope.launch {
            _analyzingMemoryIds.value = photosToAnalyze.map { it.id }.toSet()
            var analyzedCount = 0
            for (item in photosToAnalyze) {
                val bitmap = QrAndMediaUtils.decodeScaledBitmapForAi(item.localFileUri)
                if (bitmap != null) {
                    aiRepository.analyzeMemoryPhoto(bitmap).onSuccess { analysis ->
                        repository.updateMemoryAiTags(
                            eventId = eventId,
                            memoryId = item.id,
                            aiCategory = analysis.category,
                            blurryFlag = analysis.blurry,
                            bestShotFlag = analysis.bestShot,
                            aiSummary = analysis.summary
                        )
                        analyzedCount++
                    }.onFailure { err ->
                        _snackbarMessage.value = err.message ?: "AI analizi başarısız oldu."
                    }
                    bitmap.recycle()
                }
            }
            _analyzingMemoryIds.value = emptySet()
            if (analyzedCount > 0) {
                _snackbarMessage.value = "$analyzedCount fotoğraf yapay zekâ ile kategorize edildi."
            }
        }
    }

    fun toggleMemoryApproval(eventId: String, memoryId: String, approved: Boolean) {
        viewModelScope.launch {
            repository.toggleMemoryApproval(eventId, memoryId, approved)
                .onSuccess {
                    _snackbarMessage.value = if (approved) "Anı albümde onaylandı." else "Anı gizlendi / onay bekliyor."
                }
                .onFailure { _snackbarMessage.value = it.message ?: "Onay durumu güncellenemedi." }
        }
    }

    fun deleteMemory(eventId: String, memoryId: String) {
        viewModelScope.launch {
            repository.deleteMemory(eventId, memoryId)
                .onFailure { _snackbarMessage.value = it.message ?: "Anı silinemedi." }
        }
    }

    // --- VOICE NOTES ---

    fun addVoiceNote(
        eventId: String,
        guestName: String,
        noteText: String?,
        localAudioPath: String,
        durationSeconds: Long
    ) {
        viewModelScope.launch {
            repository.addVoiceNote(eventId, guestName, noteText, localAudioPath, durationSeconds)
                .onSuccess { _snackbarMessage.value = "Sesli anınız deftere eklendi." }
                .onFailure { _snackbarMessage.value = it.message ?: "Sesli mesaj kaydedilemedi." }
        }
    }

    fun deleteVoiceNote(eventId: String, noteId: String) {
        viewModelScope.launch {
            repository.deleteVoiceNote(eventId, noteId)
                .onFailure { _snackbarMessage.value = it.message ?: "Sesli mesaj silinemedi." }
        }
    }

    // --- AI DESIGNER & ASSISTANT ---

    fun generateAiInvitationDesign(prompt: String, event: DavetimEvent?) {
        if (prompt.isBlank()) return
        val contextText = if (event != null) {
            "Tür: ${event.eventType}, Sahipler: ${event.hostNames}, Tarih: ${event.eventDate}, Saat: ${event.startTime}, Mekân: ${event.venueName}"
        } else {
            "Yeni organizasyon"
        }
        viewModelScope.launch {
            _aiInvitationState.value = UiState.Loading
            aiRepository.designInvitation(prompt, contextText)
                .onSuccess { result -> _aiInvitationState.value = UiState.Success(result) }
                .onFailure { err -> _aiInvitationState.value = UiState.Error(err.message ?: "AI yanıt veremedi.") }
        }
    }

    fun applyAiDesignToEvent(event: DavetimEvent, design: AiInvitationDesignResult) {
        updateInvitationDesign(
            eventId = event.id,
            title = event.title,
            hostNames = event.hostNames,
            eventDate = event.eventDate,
            eventDateMillis = event.eventDateMillis,
            startTime = event.startTime,
            venueName = event.venueName,
            address = event.address,
            mapsUrl = event.mapsUrl,
            invitationMessage = design.invitationMessage,
            contactInfo = event.contactInfo,
            rsvpDeadline = event.rsvpDeadline,
            templateCategory = design.recommendedTemplate,
            accentColorHex = design.accentColorHex,
            coverImageUri = event.coverImageUri,
            fontStyleKey = event.fontStyleKey,
            textPlacement = event.textPlacement,
            eventProgram = event.eventProgram
        )
    }

    fun selectChatModel(option: AiChatModelOption) {
        _selectedChatModel.value = option
    }

    fun selectAssistantRole(role: AiAssistantRole) {
        _selectedAssistantRole.value = role
    }

    fun toggleMapsGroundingInChat(enabled: Boolean) {
        _useMapsGroundingInChat.value = enabled
    }

    fun clearAssistantChat() {
        if (_isAssistantBusy.value) return
        _assistantMessages.value = emptyList()
        _assistantStreamingText.value = null
        _assistantStreamingPlaces.value = emptyList()
    }

    private fun buildActiveEventSummary(): String {
        val event = activeEvent.value
        val guests = (guestsState.value as? UiState.Success)?.data.orEmpty()
        val tasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
        val memories = (memoriesState.value as? UiState.Success)?.data.orEmpty()
        return if (event == null) {
            "Henüz oluşturulmuş aktif bir organizasyon yok."
        } else {
            val attendingGuests = guests.filter { it.rsvpStatus == RsvpStatus.ATTENDING.name }
            val attendingCount = attendingGuests.sumOf { it.partySize }
            val declinedCount = guests.count { it.rsvpStatus == RsvpStatus.DECLINED.name }
            val pendingCount = guests.count { it.rsvpStatus == RsvpStatus.PENDING.name }
            val completedTasks = tasks.filter { it.completed }.map { it.title }
            val pendingTasks = tasks.filter { !it.completed }.map { it.title }
            val daysLeft = computeDaysRemaining(event.eventDateMillis)
            """
            Organizasyon: ${event.title} (${event.eventType})
            Sahipler: ${event.hostNames}
            Tarih: ${event.eventDate} Saat: ${event.startTime} (Kalan gün: ${daysLeft ?: "Belirsiz"})
            Mekân: ${event.venueName} ${event.address?.let { "($it)" }.orEmpty()}
            Davetli Özeti: Toplam ${guests.size} kayıt, Katılacak ${attendingGuests.size} davetli ($attendingCount kişi), Katılmayacak $declinedCount, Yanıt bekleyen $pendingCount
            Tamamlanan Hazırlıklar (${completedTasks.size}): ${completedTasks.joinToString(", ").ifEmpty { "Yok" }}
            Eksik Hazırlıklar (${pendingTasks.size}): ${pendingTasks.joinToString(", ").ifEmpty { "Hepsi tamam!" }}
            Anı Albümü: ${memories.size} fotoğraf/video yüklendi.
            """.trimIndent()
        }
    }

    fun askAiAssistant(question: String) {
        if (question.isBlank() || _isAssistantBusy.value) return
        val summary = buildActiveEventSummary()
        val priorHistory = _assistantMessages.value.map { it.isUser to it.text }
        val chosenModel = _selectedChatModel.value
        val chosenRole = _selectedAssistantRole.value
        val mapsEnabled = _useMapsGroundingInChat.value
        val biasCoords = QrAndMediaUtils.parseCoordinatesFromMapsUrl(activeEvent.value?.mapsUrl)

        _assistantMessages.value = _assistantMessages.value + AssistantChatMessage(
            isUser = true,
            text = question
        )
        _isAssistantBusy.value = true
        _assistantStreamingText.value = ""
        _assistantStreamingPlaces.value = emptyList()

        viewModelScope.launch {
            try {
                aiRepository.streamAssistantChat(
                    eventSummary = summary,
                    historyTurns = priorHistory,
                    userQuestion = question,
                    modelOption = chosenModel,
                    role = chosenRole,
                    useMapsGrounding = mapsEnabled,
                    biasCoords = biasCoords
                ).collect { update ->
                    _assistantStreamingText.value = update.accumulatedText
                    _assistantStreamingPlaces.value = update.mapPlaces
                }
                val finalAnswer = _assistantStreamingText.value.orEmpty()
                val finalPlaces = _assistantStreamingPlaces.value
                if (finalAnswer.isNotBlank() || finalPlaces.isNotEmpty()) {
                    _assistantMessages.value = _assistantMessages.value + AssistantChatMessage(
                        isUser = false,
                        text = finalAnswer,
                        mapPlaces = finalPlaces,
                        modelLabel = "${chosenModel.label} • ${chosenRole.title}"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Assistant stream failed", e)
                _assistantMessages.value = _assistantMessages.value + AssistantChatMessage(
                    isUser = false,
                    text = "Hata: ${e.localizedMessage ?: "Yapay zekâ asistanına ulaşılamadı."}"
                )
            } finally {
                _assistantStreamingText.value = null
                _assistantStreamingPlaces.value = emptyList()
                _isAssistantBusy.value = false
            }
        }
    }

    // --- AI IMAGE GENERATION & EDITING (GEMINI NANO BANANA 2.1) ---

    fun generateOrEditAiImage(
        prompt: String,
        sourceBitmap: Bitmap?,
        aspectOption: AiImageAspectOption
    ) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _aiImageState.value = UiState.Loading
            aiRepository.generateOrEditImage(
                prompt = prompt.trim(),
                sourceBitmap = sourceBitmap,
                aspectOption = aspectOption
            ).onSuccess { bitmap ->
                _aiImageState.value = UiState.Success(bitmap)
            }.onFailure { err ->
                _aiImageState.value = UiState.Error(err.message ?: "Görsel oluşturulamadı.")
            }
        }
    }

    fun clearAiImageState() {
        _aiImageState.value = null
    }

    fun applyGeneratedBitmapAsCover(context: Context, event: DavetimEvent, bitmap: Bitmap) {
        viewModelScope.launch {
            val saved = QrAndMediaUtils.saveAiBitmapToEventStorage(context, bitmap, event.id, "ai_cover")
            if (saved == null) {
                _snackbarMessage.value = "Görsel cihaz deposuna kaydedilemedi."
                return@launch
            }
            val (localUri, _, _) = saved
            repository.updateInvitationDesign(
                eventId = event.id,
                title = event.title,
                hostNames = event.hostNames,
                eventDate = event.eventDate,
                eventDateMillis = event.eventDateMillis,
                startTime = event.startTime,
                venueName = event.venueName,
                address = event.address,
                mapsUrl = event.mapsUrl,
                invitationMessage = event.invitationMessage,
                contactInfo = event.contactInfo,
                rsvpDeadline = event.rsvpDeadline,
                templateCategory = event.templateCategory,
                accentColorHex = event.accentColorHex,
                coverImageUri = localUri,
                fontStyleKey = event.fontStyleKey,
                textPlacement = event.textPlacement,
                eventProgram = event.eventProgram
            ).onSuccess {
                _snackbarMessage.value = "AI görseli davetiye kapağı olarak ayarlandı!"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Kapak güncellenemedi."
            }
        }
    }

    fun saveGeneratedBitmapToAlbum(context: Context, event: DavetimEvent, bitmap: Bitmap, promptNote: String) {
        viewModelScope.launch {
            val saved = QrAndMediaUtils.saveAiBitmapToEventStorage(context, bitmap, event.id, "ai_album")
            if (saved == null) {
                _snackbarMessage.value = "Görsel albüm dosyası oluşturulamadı."
                return@launch
            }
            val (localUri, fileName, meta) = saved
            val (sizeBytes, mediaType, sha256) = meta
            repository.addMemory(
                eventId = event.id,
                guestName = "DAVETİM AI Stüdyo",
                guestMessage = promptNote.take(140),
                mediaType = mediaType,
                localFileUri = localUri,
                fileName = fileName,
                fileSizeBytes = sizeBytes,
                sha256Hash = sha256
            ).onSuccess {
                _snackbarMessage.value = "AI görseli anı albümüne eklendi!"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Albüme kaydedilemedi."
            }
        }
    }

    // --- GOOGLE MAPS GROUNDING VENUE DISCOVERY ---

    fun searchVenuesWithMaps(query: String) {
        if (query.isBlank()) return
        val event = activeEvent.value
        val contextText = if (event != null) {
            "${event.eventType} • ${event.eventDate} • Mevcut Mekân: ${event.venueName}"
        } else {
            "Yeni özel gün organizasyonu"
        }
        val biasCoords = QrAndMediaUtils.parseCoordinatesFromMapsUrl(event?.mapsUrl)
        viewModelScope.launch {
            _venueSearchState.value = UiState.Loading
            aiRepository.searchVenuesWithMapsGrounding(
                query = query.trim(),
                eventContext = contextText,
                biasCoords = biasCoords
            ).onSuccess { res ->
                _venueSearchState.value = UiState.Success(res)
            }.onFailure { err ->
                _venueSearchState.value = UiState.Error(err.message ?: "Mekân araması başarısız oldu.")
            }
        }
    }

    fun applyGroundedVenueToEvent(event: DavetimEvent, venueName: String, mapsUrl: String?) {
        updateInvitationDesign(
            eventId = event.id,
            title = event.title,
            hostNames = event.hostNames,
            eventDate = event.eventDate,
            eventDateMillis = event.eventDateMillis,
            startTime = event.startTime,
            venueName = venueName,
            address = event.address,
            mapsUrl = mapsUrl ?: event.mapsUrl,
            invitationMessage = event.invitationMessage,
            contactInfo = event.contactInfo,
            rsvpDeadline = event.rsvpDeadline,
            templateCategory = event.templateCategory,
            accentColorHex = event.accentColorHex,
            coverImageUri = event.coverImageUri,
            fontStyleKey = event.fontStyleKey,
            textPlacement = event.textPlacement,
            eventProgram = event.eventProgram
        )
    }

    // --- PRIVACY & ACCOUNT ---

    fun updatePrivacySettings(kvkkAiConsent: Boolean, retentionDays: Long, planCode: String? = null) {
        viewModelScope.launch {
            repository.updatePrivacyPreferences(kvkkAiConsent, retentionDays, planCode)
                .onSuccess { _snackbarMessage.value = "Gizlilik ve tercih ayarlarınız güncellendi." }
                .onFailure { _snackbarMessage.value = it.message ?: "Ayarlar kaydedilemedi." }
        }
    }

    fun deleteAllUserData(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllUserData()
                .onSuccess {
                    _snackbarMessage.value = "Tüm organizasyon verileriniz silindi."
                    onComplete()
                }
                .onFailure { _snackbarMessage.value = it.message ?: "Veriler silinemedi." }
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackError: String): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapAndLog("flow", error)
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
            }

    private fun unwrapAndLog(source: String, error: Throwable): FirebaseFirestoreException? {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Stream error in $source", firestoreError ?: error)
        return firestoreError
    }

    companion object {
        private const val TAG = "DavetimVM"
        private const val STOP_TIMEOUT_MS = 5000L

        fun computeDaysRemaining(eventDateMillis: Long): Long? {
            if (eventDateMillis <= 0L) return null
            val diff = eventDateMillis - System.currentTimeMillis()
            return (diff / (1000L * 60L * 60L * 24L)).coerceAtLeast(0L)
        }
    }
}
