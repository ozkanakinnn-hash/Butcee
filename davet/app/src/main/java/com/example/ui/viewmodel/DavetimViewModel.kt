package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiActionProposal
import com.example.data.ai.AiAssistantRole
import com.example.data.ai.AiBudgetAdviceResult
import com.example.data.ai.AiChatModelOption
import com.example.data.ai.AiConceptConsultationResult
import com.example.data.ai.AiImageAspectOption
import com.example.data.ai.AiInvitationDesignResult
import com.example.data.ai.AiMapGroundingPlace
import com.example.data.ai.AiPrepTaskDraft
import com.example.data.ai.AiProposalStatus
import com.example.data.ai.AiVenueGroundingResult
import com.example.data.ai.AiVideoStoryboardResult
import com.example.data.ai.AiWorkspaceSnapshot
import com.example.data.ai.DavetimAiRepository
import com.example.data.ai.classifyAiError
import com.example.data.model.AiPersonalizationProfile
import com.example.data.model.BudgetCategory
import com.example.data.model.BudgetConfig
import com.example.data.model.DavetimEvent
import com.example.data.model.ExpenseItem
import com.example.data.model.ExpensePaymentStatus
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import com.example.data.model.SubscriptionPackage
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.VoiceMemory
import com.example.data.repository.DavetimDataGateway
import com.example.util.AttendedEventSummary
import com.example.util.DavetimPreferences
import com.example.util.GuestImportEntry
import com.example.util.QrAndMediaUtils
import com.example.util.SeatingAssignmentProposal
import com.example.util.Stage2InsightsAnalyzer
import com.example.util.Stage3PlanningEngines
import com.example.util.TimelineDateShiftPlan
import com.example.util.TimelineMilestoneDraft
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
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

data class AssistantErrorState(
    val message: String,
    val failedPrompt: String
)

data class AssistantChatMessage(
    val isUser: Boolean,
    val text: String,
    val mapPlaces: List<AiMapGroundingPlace> = emptyList(),
    val modelLabel: String? = null,
    val id: String = UUID.randomUUID().toString(),
    val proposals: List<AiActionProposal> = emptyList(),
    val dataSourceLabel: String? = null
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

    private val _attendedEvents = MutableStateFlow<List<AttendedEventSummary>>(emptyList())
    val attendedEvents: StateFlow<List<AttendedEventSummary>> = _attendedEvents.asStateFlow()

    private val _selectedAttendedEventId = MutableStateFlow<String?>(null)
    val selectedAttendedEventId: StateFlow<String?> = _selectedAttendedEventId.asStateFlow()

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

    private val _useMapsGroundingInChat = MutableStateFlow(false)
    val useMapsGroundingInChat: StateFlow<Boolean> = _useMapsGroundingInChat.asStateFlow()

    private val _assistantError = MutableStateFlow<AssistantErrorState?>(null)
    val assistantError: StateFlow<AssistantErrorState?> = _assistantError.asStateFlow()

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

    private val _aiPrepDraftsState = MutableStateFlow<UiState<List<AiPrepTaskDraft>>?>(null)
    val aiPrepDraftsState: StateFlow<UiState<List<AiPrepTaskDraft>>?> = _aiPrepDraftsState.asStateFlow()

    private val _aiBudgetAdviceState = MutableStateFlow<UiState<AiBudgetAdviceResult>?>(null)
    val aiBudgetAdviceState: StateFlow<UiState<AiBudgetAdviceResult>?> = _aiBudgetAdviceState.asStateFlow()

    private val _aiGuestReminderState = MutableStateFlow<UiState<String>?>(null)
    val aiGuestReminderState: StateFlow<UiState<String>?> = _aiGuestReminderState.asStateFlow()

    private val _aiConceptState = MutableStateFlow<UiState<AiConceptConsultationResult>?>(null)
    val aiConceptState: StateFlow<UiState<AiConceptConsultationResult>?> = _aiConceptState.asStateFlow()

    private val _aiVideoStoryboardState = MutableStateFlow<UiState<AiVideoStoryboardResult>?>(null)
    val aiVideoStoryboardState: StateFlow<UiState<AiVideoStoryboardResult>?> = _aiVideoStoryboardState.asStateFlow()

    val aiPersonalizationProfile: StateFlow<AiPersonalizationProfile?> =
        repository.observeAiPersonalizationProfile(currentUserId)
            .catch { error ->
                unwrapAndLog("observeAiProfile", error)
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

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

    val budgetConfig: StateFlow<BudgetConfig?> = activeEvent
        .flatMapLatest { event ->
            if (event == null) flowOf(null)
            else repository.observeBudgetConfig(currentUserId, event.id).catch { error ->
                unwrapAndLog("observeBudget", error)
                emit(null)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val expensesState: StateFlow<UiState<List<ExpenseItem>>> = activeEvent
        .flatMapLatest { event ->
            if (event == null) flowOf(UiState.Success(emptyList()))
            else repository.observeExpenses(currentUserId, event.id).asUiState("Harcama kalemleri yüklenemedi.")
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

    fun loadAttendedEvents(context: Context) {
        val loaded = DavetimPreferences.getAttendedEvents(context)
        _attendedEvents.value = loaded
        if (_selectedAttendedEventId.value == null && loaded.isNotEmpty()) {
            _selectedAttendedEventId.value = loaded.first().id
        }
    }

    fun selectAttendedEvent(attendedId: String) {
        _selectedAttendedEventId.value = attendedId
    }

    fun joinAttendedEvent(
        context: Context,
        title: String,
        eventType: String,
        hostNames: String,
        eventDate: String,
        venueName: String,
        shareTokenOrLink: String,
        coverImageUri: String? = null
    ) {
        val updated = DavetimPreferences.addOrUpdateAttendedEvent(
            context = context,
            title = title,
            eventType = eventType,
            hostNames = hostNames,
            eventDate = eventDate,
            venueName = venueName,
            shareTokenOrLink = shareTokenOrLink,
            coverImageUri = coverImageUri
        )
        _attendedEvents.value = updated
        _selectedAttendedEventId.value = updated.firstOrNull()?.id
        _snackbarMessage.value = "Etkinlik \"Katıldığım Etkinlikler\" listenize eklendi."
    }

    fun removeAttendedEvent(context: Context, attendedId: String) {
        val updated = DavetimPreferences.removeAttendedEvent(context, attendedId)
        _attendedEvents.value = updated
        if (_selectedAttendedEventId.value == attendedId) {
            _selectedAttendedEventId.value = updated.firstOrNull()?.id
        }
        _snackbarMessage.value = "Etkinlik katıldıklarım listesinden kaldırıldı."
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

    fun importGuestsBatch(eventId: String, entries: List<GuestImportEntry>) {
        if (entries.isEmpty()) {
            _snackbarMessage.value = "İçe aktarılacak geçerli misafir bulunamadı."
            return
        }
        viewModelScope.launch {
            val trLocale = Locale("tr", "TR")
            val existingNames = ((guestsState.value as? UiState.Success)?.data ?: emptyList())
                .map { it.fullName.trim().lowercase(trLocale) }
                .toMutableSet()

            var addedCount = 0
            var duplicateCount = 0
            var failCount = 0

            for (entry in entries) {
                val normalized = entry.fullName.trim().lowercase(trLocale)
                if (normalized.isEmpty()) continue
                if (normalized in existingNames) {
                    duplicateCount++
                    continue
                }
                val res = repository.addGuest(
                    eventId = eventId,
                    fullName = entry.fullName.trim(),
                    phone = entry.phone,
                    rsvpStatus = entry.rsvpStatus,
                    partySize = entry.partySize.coerceIn(1L, 20L),
                    groupTag = entry.groupTag,
                    tableNumber = entry.tableNumber,
                    note = entry.note
                )
                if (res.isSuccess) {
                    existingNames.add(normalized)
                    addedCount++
                } else {
                    failCount++
                }
            }

            _snackbarMessage.value = buildString {
                if (addedCount > 0) {
                    append("$addedCount misafir listeye eklendi.")
                    if (duplicateCount > 0) append(" ($duplicateCount mükerrer atlandı)")
                    if (failCount > 0) append(" ($failCount eklenemedi)")
                } else if (duplicateCount > 0) {
                    append("Listedeki $duplicateCount misafir zaten mevcut.")
                } else {
                    append("Misafirler içe aktarılamadı.")
                }
            }
        }
    }

    // --- TASKS ---

    fun addTask(
        eventId: String,
        title: String,
        category: String,
        dueDateLabel: String?,
        description: String? = null,
        priority: TaskPriority = TaskPriority.MEDIUM,
        status: TaskStatus = TaskStatus.PENDING,
        dueDateMillis: Long = 0L,
        estimatedCostTl: Long = 0L
    ) {
        viewModelScope.launch {
            repository.addTask(
                eventId = eventId,
                title = title,
                category = category,
                dueDateLabel = dueDateLabel,
                description = description,
                priority = priority,
                status = status,
                dueDateMillis = dueDateMillis,
                estimatedCostTl = estimatedCostTl
            )
                .onSuccess { _snackbarMessage.value = "Hazırlık görevi eklendi." }
                .onFailure { _snackbarMessage.value = it.message ?: "Görev eklenemedi." }
        }
    }

    fun updateTask(
        eventId: String,
        taskId: String,
        title: String,
        description: String?,
        category: String,
        priority: TaskPriority,
        status: TaskStatus,
        dueDateLabel: String?,
        dueDateMillis: Long,
        estimatedCostTl: Long
    ) {
        viewModelScope.launch {
            repository.updateTask(
                eventId = eventId,
                taskId = taskId,
                title = title,
                description = description,
                category = category,
                priority = priority,
                status = status,
                dueDateLabel = dueDateLabel,
                dueDateMillis = dueDateMillis,
                estimatedCostTl = estimatedCostTl
            )
                .onSuccess { _snackbarMessage.value = "Hazırlık görevi güncellendi." }
                .onFailure { _snackbarMessage.value = it.message ?: "Görev güncellenemedi." }
        }
    }

    fun updateTaskStatus(eventId: String, taskId: String, status: TaskStatus) {
        viewModelScope.launch {
            repository.updateTaskStatus(eventId, taskId, status)
                .onSuccess { _snackbarMessage.value = "Görev durumu: ${status.labelTr}" }
                .onFailure { _snackbarMessage.value = it.message ?: "Görev durumu güncellenemedi." }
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

    fun generateSmartPrepPlan(event: DavetimEvent, focusNote: String?) {
        val existingTasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
        val guestHeads = (guestsState.value as? UiState.Success)?.data
            ?.filter { it.rsvpStatus != RsvpStatus.DECLINED.name }
            ?.sumOf { it.partySize }?.toInt() ?: 0
        viewModelScope.launch {
            _aiPrepDraftsState.value = UiState.Loading
            aiRepository.generateSmartPrepPlan(
                event = event,
                existingTasks = existingTasks,
                guestCount = guestHeads,
                focusNote = focusNote,
                personalProfile = aiPersonalizationProfile.value
            )
                .onSuccess { drafts -> _aiPrepDraftsState.value = UiState.Success(drafts) }
                .onFailure { err -> _aiPrepDraftsState.value = UiState.Error(err.message ?: "AI hazırlık planı üretilemedi.") }
        }
    }

    fun clearSmartPrepDrafts() {
        _aiPrepDraftsState.value = null
    }

    fun saveSelectedPrepDrafts(eventId: String, drafts: List<AiPrepTaskDraft>) {
        if (drafts.isEmpty()) return
        viewModelScope.launch {
            val trLocale = Locale("tr", "TR")
            val existingTitles = ((tasksState.value as? UiState.Success)?.data ?: emptyList())
                .map { it.title.trim().lowercase(trLocale) }
                .toMutableSet()
            var added = 0
            var skipped = 0
            for (draft in drafts) {
                val norm = draft.title.trim().lowercase(trLocale)
                if (norm.isEmpty() || norm in existingTitles) {
                    skipped++
                    continue
                }
                val res = repository.addTask(
                    eventId = eventId,
                    title = draft.title,
                    category = draft.category,
                    dueDateLabel = draft.dueDateLabel,
                    description = draft.description,
                    priority = draft.priority,
                    status = TaskStatus.PENDING,
                    dueDateMillis = 0L,
                    estimatedCostTl = draft.estimatedCostTl
                )
                if (res.isSuccess) {
                    existingTitles.add(norm)
                    added++
                }
            }
            _aiPrepDraftsState.value = null
            _snackbarMessage.value = when {
                added > 0 && skipped > 0 -> "$added görev hazırlık planına eklendi ($skipped mükerrer atlandı)."
                added > 0 -> "$added AI hazırlık görevi planınıza eklendi!"
                else -> "Seçilen görevler zaten listede mevcut."
            }
        }
    }

    // --- STAGE 3: SMART TIMELINE, CONCEPT CONSULTANT & SMART SEATING ---

    fun importTimelineMilestones(eventId: String, drafts: List<TimelineMilestoneDraft>) {
        if (drafts.isEmpty()) return
        viewModelScope.launch {
            val trLocale = Locale("tr", "TR")
            val existingTitles = ((tasksState.value as? UiState.Success)?.data ?: emptyList())
                .map { it.title.trim().lowercase(trLocale) }
                .toMutableSet()
            var added = 0
            var skipped = 0
            for (draft in drafts) {
                val norm = draft.title.trim().lowercase(trLocale)
                if (norm.isEmpty() || norm in existingTitles) {
                    skipped++
                    continue
                }
                val res = repository.addTask(
                    eventId = eventId,
                    title = draft.title,
                    category = draft.category,
                    dueDateLabel = draft.dueDateLabel,
                    description = draft.description,
                    priority = draft.priority,
                    status = TaskStatus.PENDING,
                    dueDateMillis = draft.dueDateMillis,
                    estimatedCostTl = 0L
                )
                if (res.isSuccess) {
                    existingTitles.add(norm)
                    added++
                }
            }
            _snackbarMessage.value = when {
                added > 0 && skipped > 0 -> "$added zaman çizelgesi adımı eklendi ($skipped mükerrer atlandı)."
                added > 0 -> "$added zaman çizelgesi adımı takvime eklendi!"
                else -> "Seçilen adımlar zaten takvimde mevcut."
            }
        }
    }

    fun shiftEventDateAndTasks(
        event: DavetimEvent,
        newEventDateLabel: String,
        newEventDateMillis: Long,
        shiftPlan: TimelineDateShiftPlan
    ) {
        viewModelScope.launch {
            val eventUpdateRes = repository.updateInvitationDesign(
                eventId = event.id,
                title = event.title,
                hostNames = event.hostNames,
                eventDate = newEventDateLabel,
                eventDateMillis = newEventDateMillis,
                startTime = event.startTime,
                venueName = event.venueName,
                address = event.address,
                mapsUrl = event.mapsUrl,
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
            if (eventUpdateRes.isFailure) {
                _snackbarMessage.value = eventUpdateRes.exceptionOrNull()?.message ?: "Etkinlik tarihi güncellenemedi."
                return@launch
            }

            var updatedCount = 0
            for (item in shiftPlan.updates) {
                val t = item.task
                // Never modify completed tasks
                if (t.isDone()) continue
                val res = repository.updateTask(
                    eventId = event.id,
                    taskId = t.id,
                    title = t.title,
                    description = t.description,
                    category = t.category,
                    priority = t.resolvedPriority(),
                    status = t.resolvedStatus(),
                    dueDateLabel = item.newDueDateLabel,
                    dueDateMillis = item.newDueDateMillis,
                    estimatedCostTl = t.estimatedCostTl
                )
                if (res.isSuccess) updatedCount++
            }

            _snackbarMessage.value = buildString {
                append("Etkinlik tarihi $newEventDateLabel olarak güncellendi.")
                if (updatedCount > 0) append(" $updatedCount açık görev yeni tarihe kaydırıldı.")
                if (shiftPlan.preservedCompletedCount > 0) append(" (${shiftPlan.preservedCompletedCount} tamamlanan görev korundu.)")
            }
        }
    }

    fun generateAiConceptConsultation(event: DavetimEvent, styleBrief: String) {
        val guestHeads = (guestsState.value as? UiState.Success)?.data
            ?.filter { it.rsvpStatus != RsvpStatus.DECLINED.name }
            ?.sumOf { it.partySize }?.toInt() ?: 0
        viewModelScope.launch {
            _aiConceptState.value = UiState.Loading
            aiRepository.generateConceptConsultation(
                event = event,
                styleBrief = styleBrief,
                guestCount = guestHeads,
                personalProfile = aiPersonalizationProfile.value
            )
                .onSuccess { res -> _aiConceptState.value = UiState.Success(res) }
                .onFailure { err -> _aiConceptState.value = UiState.Error(err.message ?: "Konsept önerisi üretilemedi.") }
        }
    }

    fun clearAiConceptConsultation() {
        _aiConceptState.value = null
    }

    fun applyConceptToEvent(
        context: Context,
        event: DavetimEvent,
        conceptTitle: String,
        templateCategory: String,
        accentColorHex: String,
        coverImageUri: String?,
        fontStyleKey: String,
        paletteHexes: List<String>,
        tableStyling: String,
        floralSuggestion: String,
        lightingMood: String,
        invitationPaperTip: String,
        photoBackdropIdea: String
    ) {
        DavetimPreferences.saveAppliedConcept(
            context = context,
            eventId = event.id,
            record = DavetimPreferences.AppliedConceptRecord(
                conceptTitle = conceptTitle,
                paletteHexes = paletteHexes,
                tableStyling = tableStyling,
                floralSuggestion = floralSuggestion,
                lightingMood = lightingMood,
                invitationPaperTip = invitationPaperTip,
                photoBackdropIdea = photoBackdropIdea
            )
        )
        viewModelScope.launch {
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
                templateCategory = templateCategory,
                accentColorHex = accentColorHex,
                coverImageUri = coverImageUri ?: event.coverImageUri,
                fontStyleKey = fontStyleKey,
                textPlacement = event.textPlacement,
                eventProgram = event.eventProgram
            ).onSuccess {
                _snackbarMessage.value = "\"$conceptTitle\" konsepti etkinliğe ve davetiyeye uygulandı!"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Konsept uygulanamadı."
            }
        }
    }

    fun applySmartSeatingProposals(
        eventId: String,
        proposals: List<SeatingAssignmentProposal>
    ) {
        if (proposals.isEmpty()) return
        viewModelScope.launch {
            var applied = 0
            var failed = 0
            for (item in proposals) {
                val g = item.guest
                val res = repository.updateGuest(
                    eventId = eventId,
                    guestId = g.id,
                    fullName = g.fullName,
                    phone = g.phone,
                    rsvpStatus = RsvpStatus.fromRaw(g.rsvpStatus),
                    partySize = g.partySize,
                    groupTag = g.groupTag,
                    tableNumber = item.proposedTableNumber,
                    note = g.note
                )
                if (res.isSuccess) applied++ else failed++
            }
            _snackbarMessage.value = if (failed == 0) {
                "$applied misafir akıllı oturma planıyla masalara yerleştirildi."
            } else {
                "$applied misafir yerleştirildi ($failed güncellenemedi)."
            }
        }
    }

    // --- BUDGET & EXPENSES + AI ADVISOR ---

    fun upsertBudgetConfig(
        eventId: String,
        totalBudgetTl: Long,
        warningThresholdPercent: Long,
        notes: String?
    ) {
        viewModelScope.launch {
            repository.upsertBudgetConfig(eventId, totalBudgetTl, warningThresholdPercent, notes)
                .onSuccess { _snackbarMessage.value = "Bütçe hedefi kaydedildi." }
                .onFailure { _snackbarMessage.value = it.message ?: "Bütçe hedefi kaydedilemedi." }
        }
    }

    fun addExpense(
        eventId: String,
        title: String,
        category: BudgetCategory,
        plannedAmountTl: Long,
        actualAmountTl: Long,
        paidAmountTl: Long,
        paymentStatus: ExpensePaymentStatus,
        vendorName: String?,
        note: String?
    ) {
        viewModelScope.launch {
            repository.addExpense(
                eventId = eventId,
                title = title,
                category = category,
                plannedAmountTl = plannedAmountTl,
                actualAmountTl = actualAmountTl,
                paidAmountTl = paidAmountTl,
                paymentStatus = paymentStatus,
                vendorName = vendorName,
                note = note
            )
                .onSuccess { _snackbarMessage.value = "\"$title\" harcama kalemi eklendi." }
                .onFailure { _snackbarMessage.value = it.message ?: "Harcama kalemi eklenemedi." }
        }
    }

    fun updateExpense(
        eventId: String,
        expenseId: String,
        title: String,
        category: BudgetCategory,
        plannedAmountTl: Long,
        actualAmountTl: Long,
        paidAmountTl: Long,
        paymentStatus: ExpensePaymentStatus,
        vendorName: String?,
        note: String?
    ) {
        viewModelScope.launch {
            repository.updateExpense(
                eventId = eventId,
                expenseId = expenseId,
                title = title,
                category = category,
                plannedAmountTl = plannedAmountTl,
                actualAmountTl = actualAmountTl,
                paidAmountTl = paidAmountTl,
                paymentStatus = paymentStatus,
                vendorName = vendorName,
                note = note
            )
                .onSuccess { _snackbarMessage.value = "\"$title\" güncellendi." }
                .onFailure { _snackbarMessage.value = it.message ?: "Harcama kalemi güncellenemedi." }
        }
    }

    fun toggleExpensePaymentStatus(eventId: String, item: ExpenseItem) {
        val nextStatus = if (item.resolvedPaymentStatus() == ExpensePaymentStatus.PAID) {
            ExpensePaymentStatus.PENDING
        } else {
            ExpensePaymentStatus.PAID
        }
        val nextPaid = if (nextStatus == ExpensePaymentStatus.PAID) item.effectiveCostTl() else 0L
        viewModelScope.launch {
            repository.toggleExpensePaymentStatus(eventId, item.id, nextStatus, nextPaid)
                .onSuccess {
                    _snackbarMessage.value = "\"${item.title}\" → ${nextStatus.labelTr}"
                }
                .onFailure { _snackbarMessage.value = it.message ?: "Ödeme durumu güncellenemedi." }
        }
    }

    fun deleteExpense(eventId: String, expenseId: String) {
        viewModelScope.launch {
            repository.deleteExpense(eventId, expenseId)
                .onFailure { _snackbarMessage.value = it.message ?: "Harcama kalemi silinemedi." }
        }
    }

    fun analyzeBudgetWithAi(event: DavetimEvent) {
        val expenses = (expensesState.value as? UiState.Success)?.data.orEmpty()
        val tasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
        val guestHeads = (guestsState.value as? UiState.Success)?.data
            ?.filter { it.rsvpStatus != RsvpStatus.DECLINED.name }
            ?.sumOf { it.partySize }?.toInt() ?: 0
        val metrics = Stage2InsightsAnalyzer.computeBudgetMetrics(
            config = budgetConfig.value,
            expenses = expenses,
            tasks = tasks
        )
        viewModelScope.launch {
            _aiBudgetAdviceState.value = UiState.Loading
            aiRepository.analyzeBudgetWithAi(
                event = event,
                metrics = metrics,
                expenses = expenses,
                guestCount = guestHeads,
                personalProfile = aiPersonalizationProfile.value
            )
                .onSuccess { advice -> _aiBudgetAdviceState.value = UiState.Success(advice) }
                .onFailure { err -> _aiBudgetAdviceState.value = UiState.Error(err.message ?: "Bütçe analizi alınamadı.") }
        }
    }

    // --- GUEST REMINDER AI ---

    fun generateGuestReminderDraft(event: DavetimEvent, guest: Guest?, tone: String = "Samimi ve zarif") {
        val pendingCount = (guestsState.value as? UiState.Success)?.data
            ?.count { it.rsvpStatus == RsvpStatus.PENDING.name } ?: 0
        viewModelScope.launch {
            _aiGuestReminderState.value = UiState.Loading
            aiRepository.generateGuestReminderMessage(
                event = event,
                guest = guest,
                pendingCount = pendingCount,
                tone = tone,
                personalProfile = aiPersonalizationProfile.value
            )
                .onSuccess { msg -> _aiGuestReminderState.value = UiState.Success(msg) }
                .onFailure { err -> _aiGuestReminderState.value = UiState.Error(err.message ?: "Hatırlatma taslağı üretilemedi.") }
        }
    }

    fun clearGuestReminderDraft() {
        _aiGuestReminderState.value = null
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

    // --- AI DYNAMIC PHOTO-TO-VIDEO STUDIO ---

    fun generateVideoStoryboard(
        event: DavetimEvent,
        selectedPhotos: List<MemoryItem>,
        styleHint: String
    ) {
        if (selectedPhotos.isEmpty()) {
            _snackbarMessage.value = "Senaryo üretmek için en az 1 fotoğraf seçin."
            return
        }
        viewModelScope.launch {
            _aiVideoStoryboardState.value = UiState.Loading
            aiRepository.generateVideoStoryboard(
                event = event,
                selectedPhotos = selectedPhotos,
                styleHint = styleHint,
                personalProfile = aiPersonalizationProfile.value
            )
                .onSuccess { res -> _aiVideoStoryboardState.value = UiState.Success(res) }
                .onFailure { err ->
                    _aiVideoStoryboardState.value = UiState.Error(err.message ?: "Video senaryosu oluşturulamadı.")
                }
        }
    }

    fun clearVideoStoryboard() {
        _aiVideoStoryboardState.value = null
    }

    fun saveGeneratedVideoToAlbum(
        context: Context,
        event: DavetimEvent,
        videoFile: File,
        title: String
    ) {
        viewModelScope.launch {
            val saved = QrAndMediaUtils.copyGeneratedVideoToEventStorage(
                context = context,
                sourceFile = videoFile,
                eventId = event.id,
                prefix = "ai_video"
            )
            if (saved == null) {
                _snackbarMessage.value = "Dinamik video albüm deposuna kopyalanamadı."
                return@launch
            }
            val (localUri, fileName, meta) = saved
            val (sizeBytes, mediaType, sha256) = meta
            repository.addMemory(
                eventId = event.id,
                guestName = "DAVETİM AI Video",
                guestMessage = title.trim().ifEmpty { "${event.hostNames} Dinamik Anı Videosu" }.take(140),
                mediaType = mediaType,
                localFileUri = localUri,
                fileName = fileName,
                fileSizeBytes = sizeBytes,
                sha256Hash = sha256
            ).onSuccess {
                _snackbarMessage.value = "Dinamik anı videosu etkinlik albümüne eklendi!"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Video albüme kaydedilemedi."
            }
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
            aiRepository.designInvitation(
                userPrompt = prompt,
                eventContext = contextText,
                personalProfile = aiPersonalizationProfile.value
            )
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
        _assistantError.value = null
    }

    private fun buildActiveEventSummary(): String {
        val event = activeEvent.value
        val allEvents = (eventsState.value as? UiState.Success)?.data.orEmpty()
        val guests = (guestsState.value as? UiState.Success)?.data.orEmpty()
        val tasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
        val memories = (memoriesState.value as? UiState.Success)?.data.orEmpty()
        val expenses = (expensesState.value as? UiState.Success)?.data.orEmpty()
        val budgetMetrics = Stage2InsightsAnalyzer.computeBudgetMetrics(budgetConfig.value, expenses, tasks)
        return if (event == null) {
            "Henüz oluşturulmuş aktif bir organizasyon yok."
        } else {
            val attendingGuests = guests.filter { it.rsvpStatus == RsvpStatus.ATTENDING.name }
            val attendingCount = attendingGuests.sumOf { it.partySize }
            val declinedCount = guests.count { it.rsvpStatus == RsvpStatus.DECLINED.name }
            val pendingCount = guests.count { it.rsvpStatus == RsvpStatus.PENDING.name }
            val completedTasks = tasks.filter { it.isDone() }.map { it.title }
            val pendingTasks = tasks.filter { !it.isDone() }.map { it.title }
            val overdueCount = tasks.count { it.isOverdue() }
            val daysLeft = computeDaysRemaining(event.eventDateMillis)
            """
            Toplam Organizasyon Sayısı: ${allEvents.size}
            Aktif Organizasyon: ${event.title} (${event.eventType})
            Sahipler: ${event.hostNames}
            Tarih: ${event.eventDate} Saat: ${event.startTime} (Kalan gün: ${daysLeft ?: "Belirsiz"})
            Mekân: ${event.venueName} ${event.address?.let { "($it)" }.orEmpty()}
            Davetli Özeti: Toplam ${guests.size} kayıt, Katılacak ${attendingGuests.size} davetli ($attendingCount kişi), Katılmayacak $declinedCount, Yanıt bekleyen $pendingCount
            Tamamlanan Hazırlıklar (${completedTasks.size}): ${completedTasks.joinToString(", ").ifEmpty { "Yok" }}
            Eksik Hazırlıklar (${pendingTasks.size}, $overdueCount geciken): ${pendingTasks.joinToString(", ").ifEmpty { "Hepsi tamam!" }}
            Bütçe Özeti: Hedef=${budgetMetrics.totalBudgetTl} TL, Plan/Güncel=${budgetMetrics.committedTotalTl} TL, Ödenen=${budgetMetrics.totalPaidTl} TL (${expenses.size} kalem)
            Anı Albümü: ${memories.size} fotoğraf/video yüklendi.
            """.trimIndent()
        }
    }

    private fun buildWorkspaceSnapshot(context: Context?): AiWorkspaceSnapshot {
        val allEvents = (eventsState.value as? UiState.Success)?.data.orEmpty()
        val current = activeEvent.value
        val guests = (guestsState.value as? UiState.Success)?.data.orEmpty()
        val tasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
        val memories = (memoriesState.value as? UiState.Success)?.data.orEmpty()
        val expenses = (expensesState.value as? UiState.Success)?.data.orEmpty()
        val tables = if (current != null && context != null) {
            DavetimPreferences.getEventTables(context, current.id)
        } else {
            emptyList()
        }
        return AiWorkspaceSnapshot(
            allEvents = allEvents,
            activeEvent = current,
            guests = guests,
            tasks = tasks,
            memories = memories,
            tables = tables,
            budgetConfig = budgetConfig.value,
            expenses = expenses
        )
    }

    fun askAiAssistant(question: String, context: Context? = null) {
        val clean = question.trim()
        if (clean.isBlank() || _isAssistantBusy.value) return
        runAssistantPrompt(prompt = clean, appendUserMessage = true, context = context)
    }

    fun retryLastAssistantQuestion(context: Context? = null) {
        val err = _assistantError.value ?: return
        if (_isAssistantBusy.value) return
        _assistantError.value = null
        val alreadyLastUser = _assistantMessages.value.lastOrNull()?.let { it.isUser && it.text == err.failedPrompt } == true
        runAssistantPrompt(
            prompt = err.failedPrompt,
            appendUserMessage = !alreadyLastUser,
            context = context
        )
    }

    private fun runAssistantPrompt(
        prompt: String,
        appendUserMessage: Boolean,
        context: Context?
    ) {
        val summary = buildActiveEventSummary()
        val priorHistory = if (appendUserMessage) {
            _assistantMessages.value.map { it.isUser to it.text }
        } else {
            _assistantMessages.value.dropLast(1).map { it.isUser to it.text }
        }
        val chosenModel = _selectedChatModel.value
        val chosenRole = _selectedAssistantRole.value
        val mapsEnabled = _useMapsGroundingInChat.value
        val biasCoords = QrAndMediaUtils.parseCoordinatesFromMapsUrl(activeEvent.value?.mapsUrl)
        val snapshot = buildWorkspaceSnapshot(context)

        _assistantError.value = null
        if (appendUserMessage) {
            _assistantMessages.value = _assistantMessages.value + AssistantChatMessage(
                isUser = true,
                text = prompt
            )
        }
        _isAssistantBusy.value = true
        _assistantStreamingText.value = ""
        _assistantStreamingPlaces.value = emptyList()

        viewModelScope.launch {
            var latestProposals = emptyList<AiActionProposal>()
            var latestSourceLabel: String? = null
            try {
                aiRepository.streamAssistantChat(
                    eventSummary = summary,
                    historyTurns = priorHistory,
                    userQuestion = prompt,
                    modelOption = chosenModel,
                    role = chosenRole,
                    useMapsGrounding = mapsEnabled,
                    biasCoords = biasCoords,
                    workspaceSnapshot = snapshot,
                    personalProfile = aiPersonalizationProfile.value
                ).collect { update ->
                    _assistantStreamingText.value = update.accumulatedText
                    _assistantStreamingPlaces.value = update.mapPlaces
                    if (update.proposals.isNotEmpty()) {
                        latestProposals = update.proposals
                    }
                    if (!update.dataSourceLabel.isNullOrBlank()) {
                        latestSourceLabel = update.dataSourceLabel
                    }
                }
                val finalAnswer = _assistantStreamingText.value.orEmpty()
                val finalPlaces = _assistantStreamingPlaces.value
                if (finalAnswer.isNotBlank() || finalPlaces.isNotEmpty() || latestProposals.isNotEmpty()) {
                    _assistantMessages.value = _assistantMessages.value + AssistantChatMessage(
                        isUser = false,
                        text = finalAnswer,
                        mapPlaces = finalPlaces,
                        modelLabel = "${chosenModel.label} • ${chosenRole.title}",
                        proposals = latestProposals,
                        dataSourceLabel = latestSourceLabel
                    )
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "Assistant timed out", e)
                    _assistantError.value = AssistantErrorState(
                        message = classifyAiError(e),
                        failedPrompt = prompt
                    )
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Assistant stream failed", e)
                _assistantError.value = AssistantErrorState(
                    message = classifyAiError(e),
                    failedPrompt = prompt
                )
            } finally {
                _assistantStreamingText.value = null
                _assistantStreamingPlaces.value = emptyList()
                _isAssistantBusy.value = false
            }
        }
    }

    fun confirmAiProposal(messageId: String, proposalId: String) {
        val targetMsg = _assistantMessages.value.firstOrNull { it.id == messageId } ?: return
        val proposal = targetMsg.proposals.firstOrNull { it.id == proposalId } ?: return
        if (proposal.status != AiProposalStatus.PENDING) return

        viewModelScope.launch {
            val trLocale = Locale("tr", "TR")
            when (proposal) {
                is AiActionProposal.AddPrepTaskProposal -> {
                    val existingTasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
                    val isDuplicate = existingTasks.any {
                        it.title.trim().lowercase(trLocale) == proposal.title.trim().lowercase(trLocale)
                    }
                    if (isDuplicate) {
                        updateProposalStatus(messageId, proposalId, AiProposalStatus.DISMISSED)
                        _snackbarMessage.value = "\"${proposal.title}\" görevi zaten hazırlık planında mevcut."
                        return@launch
                    }
                    repository.addTask(
                        eventId = proposal.eventId,
                        title = proposal.title,
                        category = proposal.category,
                        dueDateLabel = proposal.dueDateLabel,
                        priority = proposal.priority,
                        estimatedCostTl = proposal.estimatedCostTl
                    ).onSuccess {
                        updateProposalStatus(messageId, proposalId, AiProposalStatus.CONFIRMED)
                        _snackbarMessage.value = "\"${proposal.title}\" hazırlık planına eklendi."
                    }.onFailure { err ->
                        _snackbarMessage.value = err.message ?: "Hazırlık görevi eklenemedi."
                    }
                }
                is AiActionProposal.CompletePrepTaskProposal -> {
                    repository.toggleTaskCompleted(
                        eventId = proposal.eventId,
                        taskId = proposal.taskId,
                        completed = true
                    ).onSuccess {
                        updateProposalStatus(messageId, proposalId, AiProposalStatus.CONFIRMED)
                        _snackbarMessage.value = "\"${proposal.taskTitle}\" tamamlandı olarak işaretlendi."
                    }.onFailure { err ->
                        _snackbarMessage.value = err.message ?: "Görev durumu güncellenemedi."
                    }
                }
                is AiActionProposal.AssignGuestTableProposal -> {
                    val g = proposal.guest
                    repository.updateGuest(
                        eventId = proposal.eventId,
                        guestId = g.id,
                        fullName = g.fullName,
                        phone = g.phone,
                        rsvpStatus = RsvpStatus.fromRaw(g.rsvpStatus),
                        partySize = g.partySize,
                        groupTag = g.groupTag,
                        tableNumber = proposal.tableNumber,
                        note = g.note
                    ).onSuccess {
                        updateProposalStatus(messageId, proposalId, AiProposalStatus.CONFIRMED)
                        _snackbarMessage.value = "${g.fullName} → Masa ${proposal.tableNumber} ataması kaydedildi."
                    }.onFailure { err ->
                        _snackbarMessage.value = err.message ?: "Masa ataması yapılamadı."
                    }
                }
                is AiActionProposal.AddExpenseProposal -> {
                    val existingExpenses = (expensesState.value as? UiState.Success)?.data.orEmpty()
                    val isDuplicate = existingExpenses.any {
                        it.title.trim().lowercase(trLocale) == proposal.title.trim().lowercase(trLocale)
                    }
                    if (isDuplicate) {
                        updateProposalStatus(messageId, proposalId, AiProposalStatus.DISMISSED)
                        _snackbarMessage.value = "\"${proposal.title}\" harcama kalemi bütçede zaten mevcut."
                        return@launch
                    }
                    repository.addExpense(
                        eventId = proposal.eventId,
                        title = proposal.title,
                        category = proposal.category,
                        plannedAmountTl = proposal.plannedAmountTl,
                        actualAmountTl = 0L,
                        paidAmountTl = 0L,
                        paymentStatus = ExpensePaymentStatus.PENDING,
                        vendorName = proposal.vendorName,
                        note = "AI Asistan önerisi ile eklendi"
                    ).onSuccess {
                        updateProposalStatus(messageId, proposalId, AiProposalStatus.CONFIRMED)
                        _snackbarMessage.value = "\"${proposal.title}\" bütçe kalemi eklendi."
                    }.onFailure { err ->
                        _snackbarMessage.value = err.message ?: "Harcama kalemi eklenemedi."
                    }
                }
            }
        }
    }

    fun dismissAiProposal(messageId: String, proposalId: String) {
        updateProposalStatus(messageId, proposalId, AiProposalStatus.DISMISSED)
    }

    private fun updateProposalStatus(messageId: String, proposalId: String, newStatus: AiProposalStatus) {
        _assistantMessages.value = _assistantMessages.value.map { msg ->
            if (msg.id != messageId) msg
            else msg.copy(
                proposals = msg.proposals.map { prop ->
                    if (prop.id == proposalId) prop.withStatus(newStatus) else prop
                }
            )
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

    fun saveAiPersonalizationProfile(
        enabled: Boolean,
        preferredStyleTone: String,
        preferredBudgetTier: String,
        guestCommunicationTone: String,
        customPreferenceNote: String
    ) {
        viewModelScope.launch {
            repository.saveAiPersonalizationProfile(
                enabled = enabled,
                preferredStyleTone = preferredStyleTone,
                preferredBudgetTier = preferredBudgetTier,
                guestCommunicationTone = guestCommunicationTone,
                customPreferenceNote = customPreferenceNote
            )
                .onSuccess { _snackbarMessage.value = "AI kişiselleştirme profiliniz kaydedildi." }
                .onFailure { _snackbarMessage.value = it.message ?: "AI tercihleri kaydedilemedi." }
        }
    }

    fun deleteAiPersonalizationProfile() {
        viewModelScope.launch {
            repository.deleteAiPersonalizationProfile()
                .onSuccess { _snackbarMessage.value = "AI kişiselleştirme profili sıfırlandı." }
                .onFailure { _snackbarMessage.value = it.message ?: "AI profili sıfırlanamadı." }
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
