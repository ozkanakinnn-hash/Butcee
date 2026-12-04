package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.ai.DavetimAiRepository
import com.example.data.model.UiState
import com.example.data.repository.DavetimRepository
import com.example.data.repository.GuestPreviewRepository
import com.example.firebase.configureAppCheck
import com.example.ui.components.DavetimBottomBar
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.AttendedMemoriesScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BudgetAdvisorScreen
import com.example.ui.screens.ConceptConsultantScreen
import com.example.ui.screens.CreateEventScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GuestManagementScreen
import com.example.ui.screens.HelpSupportScreen
import com.example.ui.screens.InvitationStudioScreen
import com.example.ui.screens.MyEventsWorkspaceScreen
import com.example.ui.screens.NotificationCenterScreen
import com.example.ui.screens.PackagesScreen
import com.example.ui.screens.PhotoGalleryTabScreen
import com.example.ui.screens.PrepChecklistScreen
import com.example.ui.screens.ProfileAndPrivacyScreen
import com.example.ui.screens.SettingsDialog
import com.example.ui.screens.TablePlanScreen
import com.example.ui.screens.TimelineScreen
import com.example.ui.screens.VoiceGuestbookScreen
import com.example.ui.theme.DavetimTheme
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.viewmodel.DavetimViewModel
import com.example.util.AppThemeMode
import com.example.util.DavetimPreferences
import com.example.util.EventReminderNotifier
import com.example.util.NotificationAutomationEngine
import com.example.util.NotificationTargetRoute
import com.example.util.QrAndMediaUtils
import com.example.util.SharedPrefsNotificationStateStore
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private object DavetimRoutes {
    const val HOME = "home"
    const val EVENTS = "events"
    const val MEMORIES = "memories"
    const val PHOTOS = "photos"
    const val PROFILE = "profile"
    const val CREATE_EVENT_BASE = "create_event"
    const val CREATE_EVENT_PATTERN = "create_event?eventType={eventType}"
    const val INVITATION_STUDIO = "invitation_studio"
    const val GUESTS = "guests"
    const val TABLE_PLAN = "table_plan"
    const val PREP_TASKS = "prep_tasks"
    const val TIMELINE = "timeline"
    const val CONCEPT_STUDIO = "concept_studio"
    const val BUDGET = "budget"
    const val VOICE_BOOK = "voice_book"
    const val AI_STUDIO = "ai_studio"
    const val PACKAGES = "packages"
    const val HELP_SUPPORT = "help_support"
    const val NOTIFICATIONS = "notifications"

    fun createEventRoute(eventType: String? = null): String {
        val clean = eventType?.trim().orEmpty()
        return if (clean.isEmpty()) CREATE_EVENT_BASE
        else "$CREATE_EVENT_BASE?eventType=${Uri.encode(clean)}"
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge and render Compose UI
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val themeMode by DavetimPreferences.observeThemeMode(context).collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            DavetimTheme(darkTheme = isDark) {
                DavetimAppRoot(
                    themeMode = themeMode,
                    onThemeModeChange = { DavetimPreferences.setThemeMode(context, it) }
                )
            }
        }
    }
}

@Composable
fun DavetimAppRoot(
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestPreviewMode by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isGuestPreviewMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user != null) {
        key(user.uid) {
            AuthenticatedDavetimApp(
                currentUserId = user.uid,
                userDisplayName = user.displayName,
                userEmail = user.email,
                isGuestPreview = false,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                onExitGuestPreview = {}
            )
        }
    } else if (isGuestPreviewMode) {
        key("guest_preview") {
            AuthenticatedDavetimApp(
                currentUserId = "guest_preview",
                userDisplayName = "Misafir Kullanıcı",
                userEmail = "Test Modu (Yerel Oturum)",
                isGuestPreview = true,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                onExitGuestPreview = { isGuestPreviewMode = false }
            )
        }
    } else {
        AuthScreen(
            onAuthSuccess = {
                isGuestPreviewMode = false
                currentUser = Firebase.auth.currentUser
            },
            onEnterGuestPreview = {
                isGuestPreviewMode = true
            }
        )
    }
}

@Composable
private fun AuthenticatedDavetimApp(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?,
    isGuestPreview: Boolean,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onExitGuestPreview: () -> Unit
) {
    val viewModel: DavetimViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val gateway = if (isGuestPreview) {
                    GuestPreviewRepository()
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    DavetimRepository(db)
                }
                DavetimViewModel(
                    repository = gateway,
                    aiRepository = DavetimAiRepository(),
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail
                )
            }
        }
    )

    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    var showSettingsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(currentUserId) {
        viewModel.loadAttendedEvents(context)
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val eventsState by viewModel.eventsState.collectAsStateWithLifecycle()
    val activeEvent by viewModel.activeEvent.collectAsStateWithLifecycle()
    val guestsState by viewModel.guestsState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    val voiceNotesState by viewModel.voiceNotesState.collectAsStateWithLifecycle()
    val budgetConfig by viewModel.budgetConfig.collectAsStateWithLifecycle()
    val expensesState by viewModel.expensesState.collectAsStateWithLifecycle()
    val aiPrepDraftsState by viewModel.aiPrepDraftsState.collectAsStateWithLifecycle()
    val aiBudgetAdviceState by viewModel.aiBudgetAdviceState.collectAsStateWithLifecycle()
    val aiGuestReminderState by viewModel.aiGuestReminderState.collectAsStateWithLifecycle()
    val aiConceptState by viewModel.aiConceptState.collectAsStateWithLifecycle()
    val packages by viewModel.packages.collectAsStateWithLifecycle()
    val attendedEvents by viewModel.attendedEvents.collectAsStateWithLifecycle()
    val selectedAttendedEventId by viewModel.selectedAttendedEventId.collectAsStateWithLifecycle()

    val aiInvitationState by viewModel.aiInvitationState.collectAsStateWithLifecycle()
    val assistantMessages by viewModel.assistantMessages.collectAsStateWithLifecycle()
    val assistantStreamingText by viewModel.assistantStreamingText.collectAsStateWithLifecycle()
    val assistantStreamingPlaces by viewModel.assistantStreamingPlaces.collectAsStateWithLifecycle()
    val isAssistantBusy by viewModel.isAssistantBusy.collectAsStateWithLifecycle()
    val assistantError by viewModel.assistantError.collectAsStateWithLifecycle()
    val selectedChatModel by viewModel.selectedChatModel.collectAsStateWithLifecycle()
    val selectedAssistantRole by viewModel.selectedAssistantRole.collectAsStateWithLifecycle()
    val useMapsGroundingInChat by viewModel.useMapsGroundingInChat.collectAsStateWithLifecycle()
    val aiImageState by viewModel.aiImageState.collectAsStateWithLifecycle()
    val venueSearchState by viewModel.venueSearchState.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val uploadSuccessMessage by viewModel.uploadSuccessMessage.collectAsStateWithLifecycle()
    val analyzingIds by viewModel.analyzingMemoryIds.collectAsStateWithLifecycle()
    val aiPersonalizationProfile by viewModel.aiPersonalizationProfile.collectAsStateWithLifecycle()
    val aiVideoStoryboardState by viewModel.aiVideoStoryboardState.collectAsStateWithLifecycle()

    val notificationStore = remember(context) { SharedPrefsNotificationStateStore(context) }
    var notificationRevision by remember { mutableIntStateOf(0) }
    val currentGuestsList = (guestsState as? UiState.Success)?.data.orEmpty()
    val currentTasksList = (tasksState as? UiState.Success)?.data.orEmpty()
    val currentExpensesList = (expensesState as? UiState.Success)?.data.orEmpty()
    val currentMemoriesList = (memoriesState as? UiState.Success)?.data.orEmpty()
    val unreadAlertCount = remember(
        activeEvent,
        currentGuestsList,
        currentTasksList,
        budgetConfig,
        currentExpensesList,
        currentMemoriesList,
        notificationRevision
    ) {
        val alerts = NotificationAutomationEngine.evaluateAlerts(
            event = activeEvent,
            guests = currentGuestsList,
            tasks = currentTasksList,
            budgetConfig = budgetConfig,
            expenses = currentExpensesList,
            memories = currentMemoriesList
        )
        val dismissed = notificationStore.getDismissedIds()
        val read = notificationStore.getReadIds()
        alerts.count { it.id !in dismissed && it.id !in read }
    }

    LaunchedEffect(activeEvent, guestsState, tasksState, budgetConfig, expensesState, memoriesState) {
        val currentEvent = activeEvent
        val currentGuests = (guestsState as? UiState.Success)?.data
        if (currentEvent != null && currentGuests != null) {
            EventReminderNotifier.syncApproachingReminderIfEnabled(
                context = context,
                event = currentEvent,
                guests = currentGuests
            )
            EventReminderNotifier.syncSmartAutomationNotifications(
                context = context,
                event = currentEvent,
                guests = currentGuests,
                tasks = (tasksState as? UiState.Success)?.data.orEmpty(),
                budgetConfig = budgetConfig,
                expenses = (expensesState as? UiState.Success)?.data.orEmpty(),
                memories = (memoriesState as? UiState.Success)?.data.orEmpty()
            )
        }
    }

    if (showSettingsDialog) {
        SettingsDialog(
            themeMode = themeMode,
            onThemeModeChange = onThemeModeChange,
            activeEvent = activeEvent,
            guests = (guestsState as? UiState.Success)?.data.orEmpty(),
            onNotifyMessage = { viewModel.showMessage(it) },
            onDismiss = { showSettingsDialog = false }
        )
    }

    val showBottomBar = currentRoute in setOf(
        DavetimRoutes.HOME,
        DavetimRoutes.EVENTS,
        DavetimRoutes.MEMORIES,
        DavetimRoutes.PHOTOS,
        DavetimRoutes.PROFILE
    )

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                DavetimBottomBar(
                    currentRoute = currentRoute,
                    onSelectTab = { tab -> navigateTopLevel(tab.route) },
                    onCreateClick = { navController.navigate(DavetimRoutes.createEventRoute()) }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isGuestPreview) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Misafir Test Modu • Veriler geçici",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onExitGuestPreview,
                            modifier = Modifier.testTag("exit_guest_preview_button")
                        ) {
                            Text("Google ile Giriş", color = extras.coralAccent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                NavHost(
                    navController = navController,
                    startDestination = DavetimRoutes.HOME
                ) {
                    composable(DavetimRoutes.HOME) {
                        DashboardScreen(
                            displayName = userProfile?.displayName ?: userDisplayName ?: "Organizatör",
                            eventsState = eventsState,
                            activeEvent = activeEvent,
                            guestsState = guestsState,
                            tasksState = tasksState,
                            memoriesState = memoriesState,
                            onSelectEvent = { id ->
                                viewModel.selectEvent(id)
                                navigateTopLevel(DavetimRoutes.EVENTS)
                            },
                            onSwitchActiveEvent = { id ->
                                viewModel.selectEvent(id)
                            },
                            onCreateEvent = {
                                navController.navigate(DavetimRoutes.createEventRoute())
                            },
                            onCreateEventWithCategory = { category ->
                                navController.navigate(DavetimRoutes.createEventRoute(category))
                            },
                            onOpenInvitationStudio = {
                                navController.navigate(DavetimRoutes.INVITATION_STUDIO)
                            },
                            onOpenEventsTab = { navigateTopLevel(DavetimRoutes.EVENTS) },
                            onOpenGuests = { navController.navigate(DavetimRoutes.GUESTS) },
                            onOpenPrepTasks = { navController.navigate(DavetimRoutes.PREP_TASKS) },
                            onToggleTask = { eventId, taskId, done ->
                                viewModel.toggleTask(eventId, taskId, done)
                            },
                            onOpenPhotosTab = { navigateTopLevel(DavetimRoutes.PHOTOS) },
                            onOpenPackages = { navController.navigate(DavetimRoutes.PACKAGES) },
                            onOpenProfile = { navigateTopLevel(DavetimRoutes.PROFILE) },
                            onOpenSettings = { showSettingsDialog = true },
                            unreadAlertCount = unreadAlertCount,
                            onOpenNotifications = { navController.navigate(DavetimRoutes.NOTIFICATIONS) }
                        )
                    }

                    composable(DavetimRoutes.EVENTS) {
                        MyEventsWorkspaceScreen(
                            eventsState = eventsState,
                            activeEvent = activeEvent,
                            guestsState = guestsState,
                            tasksState = tasksState,
                            memoriesState = memoriesState,
                            onSelectEvent = { viewModel.selectEvent(it) },
                            onDeleteEvent = { viewModel.deleteEvent(it) },
                            onCreateNew = { navController.navigate(DavetimRoutes.createEventRoute()) },
                            onOpenInvitationStudio = { navController.navigate(DavetimRoutes.INVITATION_STUDIO) },
                            onOpenConceptStudio = { navController.navigate(DavetimRoutes.CONCEPT_STUDIO) },
                            onOpenGuests = { navController.navigate(DavetimRoutes.GUESTS) },
                            onOpenMemoriesTab = { navigateTopLevel(DavetimRoutes.MEMORIES) },
                            onOpenPhotosTab = { navigateTopLevel(DavetimRoutes.PHOTOS) },
                            onOpenAiStudio = { navController.navigate(DavetimRoutes.AI_STUDIO) },
                            onOpenPrepTasks = { navController.navigate(DavetimRoutes.PREP_TASKS) },
                            onOpenTimeline = { navController.navigate(DavetimRoutes.TIMELINE) },
                            onOpenBudget = { navController.navigate(DavetimRoutes.BUDGET) },
                            onOpenVoiceBook = { navController.navigate(DavetimRoutes.VOICE_BOOK) },
                            onOpenTablePlan = { navController.navigate(DavetimRoutes.TABLE_PLAN) },
                            onOpenProfile = { navigateTopLevel(DavetimRoutes.PROFILE) },
                            onOpenSettings = { showSettingsDialog = true },
                            onNotifyMessage = { viewModel.showMessage(it) },
                            unreadAlertCount = unreadAlertCount,
                            onOpenNotifications = { navController.navigate(DavetimRoutes.NOTIFICATIONS) }
                        )
                    }

                    composable(DavetimRoutes.MEMORIES) {
                        val ownEvents = (eventsState as? UiState.Success)?.data.orEmpty()
                        AttendedMemoriesScreen(
                            attendedEvents = attendedEvents,
                            selectedAttendedId = selectedAttendedEventId,
                            ownEvents = ownEvents,
                            activeOwnEvent = activeEvent,
                            guestsState = guestsState,
                            memoriesState = memoriesState,
                            analyzingIds = analyzingIds,
                            kvkkAiConsent = userProfile?.kvkkAiConsent ?: false,
                            uploadProgress = uploadProgress,
                            uploadSuccessMessage = uploadSuccessMessage,
                            onSelectAttendedEvent = { viewModel.selectAttendedEvent(it) },
                            onSelectOwnEvent = { viewModel.selectEvent(it) },
                            onJoinAttendedEvent = { title, type, hosts, date, venue, tokenOrLink ->
                                viewModel.joinAttendedEvent(
                                    context = context,
                                    title = title,
                                    eventType = type,
                                    hostNames = hosts,
                                    eventDate = date,
                                    venueName = venue,
                                    shareTokenOrLink = tokenOrLink
                                )
                            },
                            onRemoveAttendedEvent = { id ->
                                viewModel.removeAttendedEvent(context, id)
                            },
                            onToggleAlbumOpen = { eventId, open ->
                                viewModel.toggleAlbumAccess(eventId, open)
                            },
                            onUploadMediaForEvent = { targetEvent, uris, gName, gMsg ->
                                if (ownEvents.any { it.id == targetEvent.id }) {
                                    viewModel.uploadPickedMemories(context, targetEvent, uris, gName, gMsg)
                                } else {
                                    var savedCount = 0
                                    uris.forEach { uri ->
                                        if (QrAndMediaUtils.copyPickedMediaToAppStorage(context, uri, targetEvent.id) != null) {
                                            savedCount++
                                        }
                                    }
                                    viewModel.showMessage(
                                        if (savedCount > 0) "$savedCount anı \"${targetEvent.title}\" için cihazınıza kaydedildi."
                                        else "Seçilen medya kaydedilemedi."
                                    )
                                }
                            },
                            onToggleMemoryApproval = { eventId, memId, approved ->
                                viewModel.toggleMemoryApproval(eventId, memId, approved)
                            },
                            onGrantKvkkAndAnalyze = { eventId, list ->
                                viewModel.updatePrivacySettings(
                                    kvkkAiConsent = true,
                                    retentionDays = userProfile?.dataRetentionDays ?: 365L
                                )
                                viewModel.analyzePhotosWithAi(eventId, list)
                            },
                            onAnalyzePhotos = { eventId, list ->
                                viewModel.analyzePhotosWithAi(eventId, list)
                            },
                            onDeleteMemory = { eventId, memId ->
                                viewModel.deleteMemory(eventId, memId)
                            },
                            onClearUploadSuccess = { viewModel.clearUploadSuccess() },
                            onOpenVoiceBook = { navController.navigate(DavetimRoutes.VOICE_BOOK) },
                            onOpenProfile = { navigateTopLevel(DavetimRoutes.PROFILE) },
                            onOpenSettings = { showSettingsDialog = true },
                            onShareResult = { viewModel.showMessage(it) },
                            storyboardState = aiVideoStoryboardState,
                            onGenerateVideoStoryboard = { evt, selected, hint ->
                                viewModel.generateVideoStoryboard(evt, selected, hint)
                            },
                            onSaveVideoToAlbum = { evt, file, title ->
                                viewModel.saveGeneratedVideoToAlbum(context, evt, file, title)
                            },
                            onClearVideoStoryboard = { viewModel.clearVideoStoryboard() },
                            unreadAlertCount = unreadAlertCount,
                            onOpenNotifications = { navController.navigate(DavetimRoutes.NOTIFICATIONS) }
                        )
                    }

                    composable(DavetimRoutes.PHOTOS) {
                        PhotoGalleryTabScreen(
                            event = activeEvent,
                            memoriesState = memoriesState,
                            analyzingIds = analyzingIds,
                            kvkkAiConsent = userProfile?.kvkkAiConsent ?: false,
                            onUploadMedia = { uris, gName, gMsg ->
                                activeEvent?.let { evt ->
                                    viewModel.uploadPickedMemories(context, evt, uris, gName, gMsg)
                                }
                            },
                            onToggleMemoryApproval = { eventId, memId, approved ->
                                viewModel.toggleMemoryApproval(eventId, memId, approved)
                            },
                            onGrantKvkkAndAnalyze = { eventId, list ->
                                viewModel.updatePrivacySettings(
                                    kvkkAiConsent = true,
                                    retentionDays = userProfile?.dataRetentionDays ?: 365L
                                )
                                viewModel.analyzePhotosWithAi(eventId, list)
                            },
                            onAnalyzePhotos = { eventId, list ->
                                viewModel.analyzePhotosWithAi(eventId, list)
                            },
                            onDeleteMemory = { eventId, memId ->
                                viewModel.deleteMemory(eventId, memId)
                            },
                            onCreateEvent = { navController.navigate(DavetimRoutes.createEventRoute()) },
                            onGoToMemoriesTab = { navigateTopLevel(DavetimRoutes.MEMORIES) },
                            onOpenProfile = { navigateTopLevel(DavetimRoutes.PROFILE) },
                            onOpenSettings = { showSettingsDialog = true },
                            onShareResult = { viewModel.showMessage(it) },
                            storyboardState = aiVideoStoryboardState,
                            onGenerateVideoStoryboard = { evt, selected, hint ->
                                viewModel.generateVideoStoryboard(evt, selected, hint)
                            },
                            onSaveVideoToAlbum = { evt, file, title ->
                                viewModel.saveGeneratedVideoToAlbum(context, evt, file, title)
                            },
                            onClearVideoStoryboard = { viewModel.clearVideoStoryboard() },
                            unreadAlertCount = unreadAlertCount,
                            onOpenNotifications = { navController.navigate(DavetimRoutes.NOTIFICATIONS) }
                        )
                    }

                    composable(DavetimRoutes.PROFILE) {
                        val createdEvents = (eventsState as? UiState.Success)?.data.orEmpty()
                        ProfileAndPrivacyScreen(
                            displayName = userProfile?.displayName ?: userDisplayName ?: "Organizatör",
                            email = userProfile?.email ?: userEmail,
                            userProfile = userProfile,
                            aiProfile = aiPersonalizationProfile,
                            createdEvents = createdEvents,
                            attendedEvents = attendedEvents,
                            isGuestPreview = isGuestPreview,
                            onBack = {
                                if (!navController.popBackStack()) {
                                    navigateTopLevel(DavetimRoutes.HOME)
                                }
                            },
                            onOpenSettings = { showSettingsDialog = true },
                            onSelectCreatedEvent = { id ->
                                viewModel.selectEvent(id)
                                navigateTopLevel(DavetimRoutes.EVENTS)
                            },
                            onOpenMemoriesTab = {
                                navigateTopLevel(DavetimRoutes.MEMORIES)
                            },
                            onExitGuestPreview = onExitGuestPreview,
                            onOpenPackages = { navController.navigate(DavetimRoutes.PACKAGES) },
                            onOpenHelpSupport = { navController.navigate(DavetimRoutes.HELP_SUPPORT) },
                            onUpdatePrivacy = { consent, days ->
                                viewModel.updatePrivacySettings(consent, days)
                            },
                            onSaveAiProfile = { enabled, styleTone, budgetTier, commTone, customNote ->
                                viewModel.saveAiPersonalizationProfile(
                                    enabled = enabled,
                                    preferredStyleTone = styleTone,
                                    preferredBudgetTier = budgetTier,
                                    guestCommunicationTone = commTone,
                                    customPreferenceNote = customNote
                                )
                            },
                            onDeleteAiProfile = { viewModel.deleteAiPersonalizationProfile() },
                            onDeleteAllData = { onComplete ->
                                viewModel.deleteAllUserData(onComplete)
                            }
                        )
                    }

                    composable(
                        route = DavetimRoutes.CREATE_EVENT_PATTERN,
                        arguments = listOf(
                            navArgument("eventType") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = "Düğün"
                            }
                        )
                    ) { entry ->
                        val initialType = entry.arguments?.getString("eventType")?.takeIf { it.isNotBlank() } ?: "Düğün"
                        CreateEventScreen(
                            initialEventType = initialType,
                            onBack = { navController.popBackStack() },
                            onCreateSubmit = { title, type, hosts, date, dateMillis, time, venue, addr, maps, msg, contact, deadline, tpl, hex, coverUri, fontKey, placement, program ->
                                viewModel.createEvent(
                                    title = title,
                                    eventType = type,
                                    hostNames = hosts,
                                    eventDate = date,
                                    eventDateMillis = dateMillis,
                                    startTime = time,
                                    venueName = venue,
                                    address = addr,
                                    mapsUrl = maps,
                                    invitationMessage = msg,
                                    contactInfo = contact,
                                    rsvpDeadline = deadline,
                                    templateCategory = tpl,
                                    accentColorHex = hex,
                                    coverImageUri = coverUri,
                                    fontStyleKey = fontKey,
                                    textPlacement = placement,
                                    eventProgram = program,
                                    onCreated = {
                                        navController.popBackStack()
                                        navController.navigate(DavetimRoutes.INVITATION_STUDIO)
                                    }
                                )
                            }
                        )
                    }

                    composable(DavetimRoutes.INVITATION_STUDIO) {
                        InvitationStudioScreen(
                            event = activeEvent,
                            onBack = { navController.popBackStack() },
                            onSaveDesign = { id, title, hosts, date, dateMillis, time, venue, addr, maps, msg, contact, deadline, tpl, hex, cover, fontKey, placement, program ->
                                viewModel.updateInvitationDesign(
                                    eventId = id,
                                    title = title,
                                    hostNames = hosts,
                                    eventDate = date,
                                    eventDateMillis = dateMillis,
                                    startTime = time,
                                    venueName = venue,
                                    address = addr,
                                    mapsUrl = maps,
                                    invitationMessage = msg,
                                    contactInfo = contact,
                                    rsvpDeadline = deadline,
                                    templateCategory = tpl,
                                    accentColorHex = hex,
                                    coverImageUri = cover,
                                    fontStyleKey = fontKey,
                                    textPlacement = placement,
                                    eventProgram = program
                                )
                            },
                            onOpenAiDesigner = { navController.navigate(DavetimRoutes.AI_STUDIO) },
                            onCreateEventClick = { navController.navigate(DavetimRoutes.createEventRoute()) }
                        )
                    }

                    composable(DavetimRoutes.GUESTS) {
                        GuestManagementScreen(
                            event = activeEvent,
                            guestsState = guestsState,
                            aiGuestReminderState = aiGuestReminderState,
                            onBack = { navController.popBackStack() },
                            onAddGuest = { eventId, name, phone, status, party, group, table, note ->
                                viewModel.addGuest(eventId, name, phone, status, party, group, table, note)
                            },
                            onUpdateGuest = { eventId, guestId, name, phone, status, party, group, table, note ->
                                viewModel.updateGuest(eventId, guestId, name, phone, status, party, group, table, note)
                            },
                            onUpdateRsvp = { eventId, guestId, status ->
                                viewModel.updateGuestRsvp(eventId, guestId, status)
                            },
                            onDeleteGuest = { eventId, guestId ->
                                viewModel.deleteGuest(eventId, guestId)
                            },
                            onImportGuestsBatch = { eventId, entries ->
                                viewModel.importGuestsBatch(eventId, entries)
                            },
                            onGenerateAiReminder = { evt, guest, tone ->
                                viewModel.generateGuestReminderDraft(evt, guest, tone)
                            },
                            onClearAiReminder = { viewModel.clearGuestReminderDraft() },
                            onOpenTablePlan = { navController.navigate(DavetimRoutes.TABLE_PLAN) },
                            onShowMessage = { viewModel.showMessage(it) }
                        )
                    }

                    composable(DavetimRoutes.TABLE_PLAN) {
                        TablePlanScreen(
                            event = activeEvent,
                            guestsState = guestsState,
                            onBack = { navController.popBackStack() },
                            onAssignGuestTable = { eventId, guest, newTable ->
                                viewModel.updateGuest(
                                    eventId = eventId,
                                    guestId = guest.id,
                                    fullName = guest.fullName,
                                    phone = guest.phone,
                                    rsvpStatus = com.example.data.model.RsvpStatus.fromRaw(guest.rsvpStatus),
                                    partySize = guest.partySize,
                                    groupTag = guest.groupTag,
                                    tableNumber = newTable,
                                    note = guest.note
                                )
                            },
                            onApplySmartSeating = { eventId, proposals ->
                                viewModel.applySmartSeatingProposals(eventId, proposals)
                            },
                            onShowMessage = { viewModel.showMessage(it) }
                        )
                    }

                    composable(DavetimRoutes.TIMELINE) {
                        TimelineScreen(
                            event = activeEvent,
                            tasksState = tasksState,
                            onBack = { navController.popBackStack() },
                            onToggleTask = { eventId, taskId, done ->
                                viewModel.toggleTask(eventId, taskId, done)
                            },
                            onImportMilestones = { eventId, drafts ->
                                viewModel.importTimelineMilestones(eventId, drafts)
                            },
                            onShiftEventDateAndTasks = { evt, newLabel, newMillis, plan ->
                                viewModel.shiftEventDateAndTasks(evt, newLabel, newMillis, plan)
                            },
                            onOpenPrepTasks = { navController.navigate(DavetimRoutes.PREP_TASKS) }
                        )
                    }

                    composable(DavetimRoutes.CONCEPT_STUDIO) {
                        ConceptConsultantScreen(
                            event = activeEvent,
                            aiConceptState = aiConceptState,
                            onBack = { navController.popBackStack() },
                            onGenerateAiConcept = { evt, brief ->
                                viewModel.generateAiConceptConsultation(evt, brief)
                            },
                            onApplyCuratedConcept = { evt, spec ->
                                viewModel.applyConceptToEvent(
                                    context = context,
                                    event = evt,
                                    conceptTitle = spec.title,
                                    templateCategory = spec.templateCategory,
                                    accentColorHex = spec.primaryAccentHex,
                                    coverImageUri = spec.coverUriKey,
                                    fontStyleKey = spec.fontStyleKey,
                                    paletteHexes = spec.paletteHexes,
                                    tableStyling = spec.tableLinenStyle,
                                    floralSuggestion = spec.floralArrangement,
                                    lightingMood = spec.lightingMood,
                                    invitationPaperTip = spec.invitationPaperTip,
                                    photoBackdropIdea = spec.photoBackdropIdea
                                )
                            },
                            onApplyAiConcept = { evt, res ->
                                val matchedPreset = com.example.ui.theme.DavetimThemeCatalog.resolvePreset(
                                    res.recommendedTemplate,
                                    evt.eventType
                                )
                                viewModel.applyConceptToEvent(
                                    context = context,
                                    event = evt,
                                    conceptTitle = res.conceptName,
                                    templateCategory = matchedPreset.name,
                                    accentColorHex = res.primaryAccentHex,
                                    coverImageUri = matchedPreset.coverUriKey,
                                    fontStyleKey = res.recommendedFontKey,
                                    paletteHexes = res.paletteHexes,
                                    tableStyling = res.tableStyling,
                                    floralSuggestion = res.floralSuggestion,
                                    lightingMood = res.lightingAtmosphere,
                                    invitationPaperTip = res.invitationStyleTip,
                                    photoBackdropIdea = res.photoCornerIdea
                                )
                            },
                            onOpenInvitationStudio = { navController.navigate(DavetimRoutes.INVITATION_STUDIO) }
                        )
                    }

                    composable(DavetimRoutes.PREP_TASKS) {
                        PrepChecklistScreen(
                            event = activeEvent,
                            tasksState = tasksState,
                            aiPrepDraftsState = aiPrepDraftsState,
                            onBack = { navController.popBackStack() },
                            onAddTask = { eventId, title, cat, dueLabel, desc, priority, status, dueMillis, estCost ->
                                viewModel.addTask(
                                    eventId = eventId,
                                    title = title,
                                    category = cat,
                                    dueDateLabel = dueLabel,
                                    description = desc,
                                    priority = priority,
                                    status = status,
                                    dueDateMillis = dueMillis,
                                    estimatedCostTl = estCost
                                )
                            },
                            onUpdateTask = { eventId, taskId, title, desc, cat, priority, status, dueLabel, dueMillis, estCost ->
                                viewModel.updateTask(
                                    eventId = eventId,
                                    taskId = taskId,
                                    title = title,
                                    description = desc,
                                    category = cat,
                                    priority = priority,
                                    status = status,
                                    dueDateLabel = dueLabel,
                                    dueDateMillis = dueMillis,
                                    estimatedCostTl = estCost
                                )
                            },
                            onUpdateTaskStatus = { eventId, taskId, status ->
                                viewModel.updateTaskStatus(eventId, taskId, status)
                            },
                            onToggleTask = { eventId, taskId, done ->
                                viewModel.toggleTask(eventId, taskId, done)
                            },
                            onDeleteTask = { eventId, taskId ->
                                viewModel.deleteTask(eventId, taskId)
                            },
                            onGenerateAiPrepPlan = { evt, focus ->
                                viewModel.generateSmartPrepPlan(evt, focus)
                            },
                            onSaveAiPrepDrafts = { eventId, drafts ->
                                viewModel.saveSelectedPrepDrafts(eventId, drafts)
                            },
                            onClearAiPrepDrafts = { viewModel.clearSmartPrepDrafts() }
                        )
                    }

                    composable(DavetimRoutes.BUDGET) {
                        BudgetAdvisorScreen(
                            event = activeEvent,
                            budgetConfig = budgetConfig,
                            expensesState = expensesState,
                            tasks = (tasksState as? UiState.Success)?.data.orEmpty(),
                            aiAdviceState = aiBudgetAdviceState,
                            onBack = { navController.popBackStack() },
                            onSaveBudgetConfig = { eventId, totalTl, threshold, notes ->
                                viewModel.upsertBudgetConfig(eventId, totalTl, threshold, notes)
                            },
                            onAddExpense = { eventId, title, cat, planned, actual, paid, payStatus, vendor, note ->
                                viewModel.addExpense(eventId, title, cat, planned, actual, paid, payStatus, vendor, note)
                            },
                            onUpdateExpense = { eventId, expId, title, cat, planned, actual, paid, payStatus, vendor, note ->
                                viewModel.updateExpense(eventId, expId, title, cat, planned, actual, paid, payStatus, vendor, note)
                            },
                            onToggleExpensePayment = { eventId, item ->
                                viewModel.toggleExpensePaymentStatus(eventId, item)
                            },
                            onDeleteExpense = { eventId, expId ->
                                viewModel.deleteExpense(eventId, expId)
                            },
                            onAnalyzeBudgetWithAi = { evt ->
                                viewModel.analyzeBudgetWithAi(evt)
                            }
                        )
                    }

                    composable(DavetimRoutes.VOICE_BOOK) {
                        VoiceGuestbookScreen(
                            event = activeEvent,
                            voiceNotesState = voiceNotesState,
                            onBack = { navController.popBackStack() },
                            onSaveVoiceNote = { eventId, name, note, path, dur ->
                                viewModel.addVoiceNote(eventId, name, note, path, dur)
                            },
                            onDeleteVoiceNote = { eventId, noteId ->
                                viewModel.deleteVoiceNote(eventId, noteId)
                            },
                            onShowMessage = { viewModel.showMessage(it) }
                        )
                    }

                    composable(DavetimRoutes.AI_STUDIO) {
                        val allEvents = (eventsState as? UiState.Success)?.data.orEmpty()
                        AiStudioScreen(
                            activeEvent = activeEvent,
                            allEvents = allEvents,
                            aiInvitationState = aiInvitationState,
                            assistantMessages = assistantMessages,
                            streamingText = assistantStreamingText,
                            streamingPlaces = assistantStreamingPlaces,
                            isAssistantBusy = isAssistantBusy,
                            assistantError = assistantError,
                            selectedChatModel = selectedChatModel,
                            selectedAssistantRole = selectedAssistantRole,
                            useMapsGroundingInChat = useMapsGroundingInChat,
                            aiImageState = aiImageState,
                            venueSearchState = venueSearchState,
                            onBack = { navController.popBackStack() },
                            onSelectEvent = { viewModel.selectEvent(it) },
                            onGenerateInvitation = { prompt ->
                                viewModel.generateAiInvitationDesign(prompt, activeEvent)
                            },
                            onApplyInvitationDesign = { evt, design ->
                                viewModel.applyAiDesignToEvent(evt, design)
                                navController.navigate(DavetimRoutes.INVITATION_STUDIO)
                            },
                            onSelectChatModel = { viewModel.selectChatModel(it) },
                            onSelectAssistantRole = { viewModel.selectAssistantRole(it) },
                            onToggleMapsGroundingInChat = { viewModel.toggleMapsGroundingInChat(it) },
                            onClearChat = { viewModel.clearAssistantChat() },
                            onAskAssistant = { q -> viewModel.askAiAssistant(q, context) },
                            onRetryAssistant = { viewModel.retryLastAssistantQuestion(context) },
                            onConfirmProposal = { msgId, propId -> viewModel.confirmAiProposal(msgId, propId) },
                            onDismissProposal = { msgId, propId -> viewModel.dismissAiProposal(msgId, propId) },
                            onGenerateOrEditImage = { prompt, bmp, aspect ->
                                viewModel.generateOrEditAiImage(prompt, bmp, aspect)
                            },
                            onApplyGeneratedCover = { evt, bmp ->
                                viewModel.applyGeneratedBitmapAsCover(context, evt, bmp)
                            },
                            onSaveGeneratedToAlbum = { evt, bmp, note ->
                                viewModel.saveGeneratedBitmapToAlbum(context, evt, bmp, note)
                            },
                            onSearchVenuesWithMaps = { q -> viewModel.searchVenuesWithMaps(q) },
                            onApplyGroundedVenue = { evt, venue, url ->
                                viewModel.applyGroundedVenueToEvent(evt, venue, url)
                            }
                        )
                    }

                    composable(DavetimRoutes.PACKAGES) {
                        PackagesScreen(
                            packages = packages,
                            activePlanCode = userProfile?.selectedPlan ?: "starter",
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(DavetimRoutes.HELP_SUPPORT) {
                        HelpSupportScreen(
                            onBack = { navController.popBackStack() },
                            onShowMessage = { viewModel.showMessage(it) }
                        )
                    }

                    composable(DavetimRoutes.NOTIFICATIONS) {
                        NotificationCenterScreen(
                            activeEvent = activeEvent,
                            guests = currentGuestsList,
                            tasks = currentTasksList,
                            budgetConfig = budgetConfig,
                            expenses = currentExpensesList,
                            memories = currentMemoriesList,
                            onBack = { navController.popBackStack() },
                            onOpenSettings = { showSettingsDialog = true },
                            onNavigateTarget = { target ->
                                when (target) {
                                    NotificationTargetRoute.GUESTS -> navController.navigate(DavetimRoutes.GUESTS)
                                    NotificationTargetRoute.PREP_TASKS -> navController.navigate(DavetimRoutes.PREP_TASKS)
                                    NotificationTargetRoute.BUDGET -> navController.navigate(DavetimRoutes.BUDGET)
                                    NotificationTargetRoute.PHOTOS -> navigateTopLevel(DavetimRoutes.PHOTOS)
                                    NotificationTargetRoute.TIMELINE -> navController.navigate(DavetimRoutes.TIMELINE)
                                }
                            },
                            onNotifyMessage = { viewModel.showMessage(it) },
                            onStateVersionChanged = { notificationRevision++ }
                        )
                    }
                }
            }
        }
    }
}
