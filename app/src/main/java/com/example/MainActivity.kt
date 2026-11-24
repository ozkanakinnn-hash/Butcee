package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ai.DavetimAiRepository
import com.example.data.repository.DavetimRepository
import com.example.data.repository.GuestPreviewRepository
import com.example.firebase.configureAppCheck
import com.example.ui.components.DavetimBottomBar
import com.example.ui.components.DavetimTab
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreateEventScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EventsListScreen
import com.example.ui.screens.GuestManagementScreen
import com.example.ui.screens.InvitationStudioScreen
import com.example.ui.screens.MemoriesHubScreen
import com.example.ui.screens.PackagesScreen
import com.example.ui.screens.PrepChecklistScreen
import com.example.ui.screens.ProfileAndPrivacyScreen
import com.example.ui.screens.VoiceGuestbookScreen
import com.example.ui.theme.ChampagneSurface
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.DavetimTheme
import com.example.ui.theme.DeepGold
import com.example.data.model.UiState
import com.example.ui.theme.EspressoDark
import com.example.ui.viewmodel.DavetimViewModel
import com.example.util.EventReminderNotifier
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private object DavetimRoutes {
    const val HOME = "home"
    const val EVENTS = "events"
    const val MEMORIES = "memories"
    const val PROFILE = "profile"
    const val CREATE_EVENT = "create_event"
    const val INVITATION_STUDIO = "invitation_studio"
    const val GUESTS = "guests"
    const val PREP_TASKS = "prep_tasks"
    const val VOICE_BOOK = "voice_book"
    const val AI_STUDIO = "ai_studio"
    const val PACKAGES = "packages"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge and render Compose UI
        enableEdgeToEdge()
        setContent {
            DavetimTheme {
                DavetimAppRoot()
            }
        }
    }
}

@Composable
fun DavetimAppRoot() {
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
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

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
    val packages by viewModel.packages.collectAsStateWithLifecycle()

    val aiInvitationState by viewModel.aiInvitationState.collectAsStateWithLifecycle()
    val assistantMessages by viewModel.assistantMessages.collectAsStateWithLifecycle()
    val assistantStreamingText by viewModel.assistantStreamingText.collectAsStateWithLifecycle()
    val assistantStreamingPlaces by viewModel.assistantStreamingPlaces.collectAsStateWithLifecycle()
    val isAssistantBusy by viewModel.isAssistantBusy.collectAsStateWithLifecycle()
    val selectedChatModel by viewModel.selectedChatModel.collectAsStateWithLifecycle()
    val selectedAssistantRole by viewModel.selectedAssistantRole.collectAsStateWithLifecycle()
    val useMapsGroundingInChat by viewModel.useMapsGroundingInChat.collectAsStateWithLifecycle()
    val aiImageState by viewModel.aiImageState.collectAsStateWithLifecycle()
    val venueSearchState by viewModel.venueSearchState.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val uploadSuccessMessage by viewModel.uploadSuccessMessage.collectAsStateWithLifecycle()
    val analyzingIds by viewModel.analyzingMemoryIds.collectAsStateWithLifecycle()

    LaunchedEffect(activeEvent, guestsState) {
        val currentEvent = activeEvent
        val currentGuests = (guestsState as? UiState.Success)?.data
        if (currentEvent != null && currentGuests != null) {
            EventReminderNotifier.syncApproachingReminderIfEnabled(
                context = context,
                event = currentEvent,
                guests = currentGuests
            )
        }
    }

    val showBottomBar = currentRoute in setOf(
        DavetimRoutes.HOME,
        DavetimRoutes.EVENTS,
        DavetimRoutes.MEMORIES,
        DavetimRoutes.PROFILE
    )

    Scaffold(
        containerColor = CreamBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                DavetimBottomBar(
                    currentRoute = currentRoute,
                    onSelectTab = { tab ->
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onCreateClick = {
                        navController.navigate(DavetimRoutes.CREATE_EVENT)
                    }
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
                    color = ChampagneSurface,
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
                            color = EspressoDark,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onExitGuestPreview,
                            modifier = Modifier.testTag("exit_guest_preview_button")
                        ) {
                            Text("Google ile Giriş", color = DeepGold, fontWeight = FontWeight.Bold)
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
                        onSelectEvent = { viewModel.selectEvent(it) },
                        onCreateEvent = { navController.navigate(DavetimRoutes.CREATE_EVENT) },
                        onOpenInvitationStudio = { navController.navigate(DavetimRoutes.INVITATION_STUDIO) },
                        onOpenGuests = { navController.navigate(DavetimRoutes.GUESTS) },
                        onOpenQrUpload = { navController.navigate(DavetimRoutes.MEMORIES) },
                        onOpenGallery = { navController.navigate(DavetimRoutes.MEMORIES) },
                        onOpenAiStudio = { navController.navigate(DavetimRoutes.AI_STUDIO) },
                        onOpenPrepTasks = { navController.navigate(DavetimRoutes.PREP_TASKS) },
                        onOpenVoiceBook = { navController.navigate(DavetimRoutes.VOICE_BOOK) },
                        onOpenPackages = { navController.navigate(DavetimRoutes.PACKAGES) },
                        onOpenAllEvents = { navController.navigate(DavetimRoutes.EVENTS) },
                        onNotifyMessage = { viewModel.showMessage(it) }
                    )
                }

                composable(DavetimRoutes.EVENTS) {
                    EventsListScreen(
                        eventsState = eventsState,
                        activeEventId = activeEvent?.id,
                        onSelectAndOpen = { id ->
                            viewModel.selectEvent(id)
                            navController.navigate(DavetimRoutes.INVITATION_STUDIO)
                        },
                        onCreateNew = { navController.navigate(DavetimRoutes.CREATE_EVENT) },
                        onDeleteEvent = { viewModel.deleteEvent(it) }
                    )
                }

                composable(DavetimRoutes.MEMORIES) {
                    MemoriesHubScreen(
                        event = activeEvent,
                        guestsState = guestsState,
                        memoriesState = memoriesState,
                        uploadProgress = uploadProgress,
                        uploadSuccessMessage = uploadSuccessMessage,
                        analyzingIds = analyzingIds,
                        kvkkAiConsent = userProfile?.kvkkAiConsent ?: false,
                        onToggleAlbumOpen = { eventId, open -> viewModel.toggleAlbumAccess(eventId, open) },
                        onToggleMemoryApproval = { eventId, memId, approved ->
                            viewModel.toggleMemoryApproval(eventId, memId, approved)
                        },
                        onUploadMedia = { uris, gName, gMsg ->
                            activeEvent?.let { evt ->
                                viewModel.uploadPickedMemories(context, evt, uris, gName, gMsg)
                            }
                        },
                        onClearUploadSuccess = { viewModel.clearUploadSuccess() },
                        onGrantKvkkAndAnalyze = { eventId, list ->
                            viewModel.updatePrivacySettings(
                                kvkkAiConsent = true,
                                retentionDays = userProfile?.dataRetentionDays ?: 365L
                            )
                            viewModel.analyzePhotosWithAi(eventId, list)
                        },
                        onAnalyzePhotos = { eventId, list -> viewModel.analyzePhotosWithAi(eventId, list) },
                        onDeleteMemory = { eventId, memId -> viewModel.deleteMemory(eventId, memId) },
                        onOpenVoiceBook = { navController.navigate(DavetimRoutes.VOICE_BOOK) },
                        onShareResult = { viewModel.showMessage(it) }
                    )
                }

                composable(DavetimRoutes.PROFILE) {
                    ProfileAndPrivacyScreen(
                        displayName = userProfile?.displayName ?: userDisplayName ?: "Organizatör",
                        email = userProfile?.email ?: userEmail,
                        userProfile = userProfile,
                        isGuestPreview = isGuestPreview,
                        onExitGuestPreview = onExitGuestPreview,
                        onOpenPackages = { navController.navigate(DavetimRoutes.PACKAGES) },
                        onUpdatePrivacy = { consent, days ->
                            viewModel.updatePrivacySettings(consent, days)
                        },
                        onDeleteAllData = { onComplete ->
                            viewModel.deleteAllUserData(onComplete)
                        }
                    )
                }

                composable(DavetimRoutes.CREATE_EVENT) {
                    CreateEventScreen(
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
                        onCreateEventClick = { navController.navigate(DavetimRoutes.CREATE_EVENT) }
                    )
                }

                composable(DavetimRoutes.GUESTS) {
                    GuestManagementScreen(
                        event = activeEvent,
                        guestsState = guestsState,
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
                        onShowMessage = { viewModel.showMessage(it) }
                    )
                }

                composable(DavetimRoutes.PREP_TASKS) {
                    PrepChecklistScreen(
                        event = activeEvent,
                        tasksState = tasksState,
                        onBack = { navController.popBackStack() },
                        onAddTask = { eventId, title, cat, due ->
                            viewModel.addTask(eventId, title, cat, due)
                        },
                        onToggleTask = { eventId, taskId, done ->
                            viewModel.toggleTask(eventId, taskId, done)
                        },
                        onDeleteTask = { eventId, taskId ->
                            viewModel.deleteTask(eventId, taskId)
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
                    AiStudioScreen(
                        activeEvent = activeEvent,
                        aiInvitationState = aiInvitationState,
                        assistantMessages = assistantMessages,
                        streamingText = assistantStreamingText,
                        streamingPlaces = assistantStreamingPlaces,
                        isAssistantBusy = isAssistantBusy,
                        selectedChatModel = selectedChatModel,
                        selectedAssistantRole = selectedAssistantRole,
                        useMapsGroundingInChat = useMapsGroundingInChat,
                        aiImageState = aiImageState,
                        venueSearchState = venueSearchState,
                        onBack = { navController.popBackStack() },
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
                        onAskAssistant = { q -> viewModel.askAiAssistant(q) },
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
            }
            }
        }
    }
}
