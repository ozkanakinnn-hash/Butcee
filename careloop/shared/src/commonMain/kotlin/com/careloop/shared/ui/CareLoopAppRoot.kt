// PORT-MANUAL: MainActivity yerine iOS giriş noktası (MainViewController) bu kökü çağırır.
package com.careloop.shared.ui

import com.careloop.shared.model.*
import com.careloop.shared.logic.*
import com.careloop.shared.i18n.*
import com.careloop.shared.data.*
import com.careloop.shared.compat.*
import com.careloop.shared.security.*
import com.careloop.shared.family.*
import com.careloop.shared.reports.*
import com.careloop.shared.platform.*
import com.careloop.shared.ui.screens.*
import com.careloop.shared.ui.components.*
import com.careloop.shared.ui.theme.*
import com.careloop.shared.ui.viewmodel.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.launch

data class DeepLinkReminderTarget(
    val medId: String = "",
    val patientId: String = "",
    val timeStr: String = "",
    val openAppointmentsTab: Boolean = false,
    val openFamilyAlerts: Boolean = false
)

data class ReminderFocusTarget(
    val med: Medication,
    val timeStr: String,
    val slotIndex: Int,
    val log: DoseLog?
)

/** iOS bildirim dokunuşu / davet bağlantısı: careloop://reminder?medId=..&patientId=..&time=.. ya da careloop://invite?code=.. */
fun extractReminderTarget(url: String?): DeepLinkReminderTarget? {
    if (url.isNullOrBlank() || !url.startsWith("careloop://")) return null
    val host = url.substringAfter("://").substringBefore('?').trimEnd('/')
    val params = url.substringAfter('?', "").split('&').mapNotNull {
        val k = it.substringBefore('=', ""); if (k.isBlank()) null else k to it.substringAfter('=')
    }.toMap()
    return when (host) {
        "caregiver" -> params["patientId"]?.let { DeepLinkReminderTarget(patientId = it, openFamilyAlerts = true) }
        "appointment" -> DeepLinkReminderTarget(patientId = params["patientId"].orEmpty(), openAppointmentsTab = true)
        "reminder" -> params["medId"]?.let {
            DeepLinkReminderTarget(medId = it, patientId = params["patientId"].orEmpty(), timeStr = params["time"] ?: "09:00")
        }
        else -> null
    }
}

@Composable
fun CareLoopAppRoot(initialDeepLink: DeepLinkReminderTarget? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepo = remember(context) { AuthPreferencesRepository(context) }
    val localPrefs by prefsRepo.prefsFlow.collectAsStateWithLifecycle(initialValue = LocalAppPrefs())

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestMode by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        Firebase.auth.authStateChanged.collect { u ->
            currentUser = u
            if (u != null) isGuestMode = false
        }
    }

    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    val deepLinkUrl by Host.pendingDeepLink.collectAsStateWithLifecycle()
    LaunchedEffect(deepLinkUrl) { deepLinkUrl?.let { PendingInvite.offer(it) } }
    val effectiveDeepLink = remember(deepLinkUrl, initialDeepLink) { extractReminderTarget(deepLinkUrl) ?: initialDeepLink }

    fun runSignIn(block: suspend () -> SignInOutcome) {
        isSigningIn = true
        authError = null
        scope.launch {
            when (val r = block()) {
                SignInOutcome.Success -> { isGuestMode = false; currentUser = Firebase.auth.currentUser }
                SignInOutcome.Cancelled -> {}
                is SignInOutcome.Failed -> authError = r.message
            }
            isSigningIn = false
        }
    }

    val resolvedLanguage = remember(localPrefs.languageCode) {
        LanguageRegistry.byCode(localPrefs.languageCode)
    }
    val localizedStrings by produceState(initialValue = LocalizedStrings.empty(resolvedLanguage), resolvedLanguage.code) {
        value = LocalizationManager.loadStrings(resolvedLanguage.code)
        NotificationScheduler.strings = value
    }
    val layoutDirection = if (resolvedLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalStrings provides localizedStrings,
        LocalLayoutDirection provides layoutDirection
    ) {
        val user = currentUser
        when {
            user != null -> {
                key(user.uid) {
                    AuthenticatedCareLoopShell(
                        user = user,
                        localPrefs = localPrefs,
                        prefsRepo = prefsRepo,
                        initialDeepLink = effectiveDeepLink,
                        onSignedOut = { currentUser = null }
                    )
                }
            }
            isGuestMode -> {
                key("guest_session") {
                    GuestCareLoopShell(
                        localPrefs = localPrefs,
                        prefsRepo = prefsRepo,
                        initialDeepLink = effectiveDeepLink,
                        onExitGuestMode = { isGuestMode = false }
                    )
                }
            }
            else -> {
                CareLoopTheme(themeMode = localPrefs.themeMode, largeAccessibilityMode = false) {
                    WelcomeAuthScreen(
                        currentLanguageCode = resolvedLanguage.code,
                        followDeviceLocale = localPrefs.followDeviceLocale,
                        isSigningIn = isSigningIn,
                        authError = authError,
                        onSelectLanguage = { code, follow ->
                            scope.launch { prefsRepo.setLanguage(code, follow) }
                        },
                        onGoogleSignInClick = { runSignIn { AuthActions.signInWithGoogle() } },
                        onAppleSignInClick = { runSignIn { AuthActions.signInWithApple() } },
                        onGuestSignInClick = {
                            authError = null
                            isGuestMode = true
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedCareLoopShell(
    user: dev.gitlive.firebase.auth.FirebaseUser,
    localPrefs: LocalAppPrefs,
    prefsRepo: AuthPreferencesRepository,
    initialDeepLink: DeepLinkReminderTarget?,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pinManager = remember(context) { ChildPinSecurityManager(context) }

    val vm: CareLoopViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                CareLoopViewModel(
                    userRepo = CareLoopUserFamilyRepository(com.google.firebase.firestore.FirebaseFirestore.getInstance()),
                    healthRepo = CareLoopHealthRepository(com.google.firebase.firestore.FirebaseFirestore.getInstance()),
                    prefsRepo = prefsRepo,
                    currentUserId = user.uid,
                    pinManager = pinManager
                )
            }
        }
    )

    val signInName by AuthActions.signInName.collectAsStateWithLifecycle()

    LaunchedEffect(user.uid) {
        FcmTokenRegistrar.registerCurrentToken(context)
    }

    CareLoopSessionHost(
        controller = vm,
        currentUid = user.uid,
        defaultName = user.displayName?.takeIf { it.isNotBlank() } ?: signInName,
        defaultEmail = user.email ?: "",
        defaultPhotoUrl = user.photoURL ?: "",
        localPrefs = localPrefs,
        prefsRepo = prefsRepo,
        initialDeepLink = initialDeepLink,
        onSignOut = {
            scope.launch {
                ReminderScheduleStore.clearAll(context)
                NotificationPrivacyStore.clearAll(context)
                FcmTokenRegistrar.unregisterCurrentToken(context)
                AuthActions.signOut()
                onSignedOut()
            }
        }
    )
}

@Composable
private fun GuestCareLoopShell(
    localPrefs: LocalAppPrefs,
    prefsRepo: AuthPreferencesRepository,
    initialDeepLink: DeepLinkReminderTarget?,
    onExitGuestMode: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val pinManager = remember(context) { ChildPinSecurityManager(context) }
    val vm: GuestCareLoopViewModel = viewModel(
        key = GuestCareLoopViewModel.GUEST_UID,
        factory = viewModelFactory {
            initializer {
                GuestCareLoopViewModel(
                    prefsRepo = prefsRepo,
                    pinManager = pinManager,
                    guestCloudNoticeProvider = { strings.get("guest_family_requires_google") }
                )
            }
        }
    )

    CareLoopSessionHost(
        controller = vm,
        currentUid = GuestCareLoopViewModel.GUEST_UID,
        defaultName = "",
        defaultEmail = "",
        defaultPhotoUrl = "",
        localPrefs = localPrefs,
        prefsRepo = prefsRepo,
        initialDeepLink = initialDeepLink,
        onSignOut = {
            ReminderScheduleStore.clearAll(context)
            onExitGuestMode()
        }
    )
}

@Composable
private fun CareLoopSessionHost(
    controller: CareLoopController,
    currentUid: String,
    defaultName: String,
    defaultEmail: String,
    defaultPhotoUrl: String,
    localPrefs: LocalAppPrefs,
    prefsRepo: AuthPreferencesRepository,
    initialDeepLink: DeepLinkReminderTarget?,
    onSignOut: () -> Unit
) {
    val strings = LocalStrings.current
    val uiState by controller.uiState.collectAsStateWithLifecycle()
    val isBusy by controller.isBusy.collectAsStateWithLifecycle()
    val actionMessage by controller.actionMessage.collectAsStateWithLifecycle()
    val hasChildPin by controller.hasChildPin.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            controller.clearMessage()
        }
    }

    val successState = (uiState as? UiState.Success)?.data
    val account = successState?.userAccount
    LaunchedEffect(account) { com.careloop.shared.platform.PlusStore.updateFrom(if (controller.isGuestMode) null else account) }
    LaunchedEffect(currentUid, controller.isGuestMode) {
        // Girişte cihazdaki geçerli Apple aboneliği bu hesaba sunucuda doğrulatılır (yenilemeler dahil)
        if (!controller.isGuestMode) runCatching { com.careloop.shared.platform.PlusStore.refreshEntitlements() }
    }
    val activePatient = successState?.activePatient
    val uiMode = UiMode.fromRaw(account?.uiMode ?: activePatient?.uiMode)
    val effectiveTheme = account?.themeMode ?: localPrefs.themeMode
    val effectiveUse24Hour = account?.use24Hour ?: strings.language.defaultUse24Hour
    val effectiveTempUnit = account?.tempUnit ?: strings.language.defaultTempUnit
    val effectiveGlucoseUnit = account?.glucoseUnit ?: strings.language.defaultGlucoseUnit
    val effectiveWeightUnit = account?.weightUnit?.takeIf { it == "kg" || it == "lb" } ?: "kg"

    val context = LocalContext.current
    LaunchedEffect(account?.locale, account?.followDeviceLocale) {
        if (account != null && !account.followDeviceLocale && account.locale != localPrefs.languageCode) {
            prefsRepo.setLanguage(account.locale, false)
        }
    }

    LaunchedEffect(account?.hideMedNamesOnLockScreen, currentUid) {
        if (account != null) {
            NotificationPrivacyStore.setHideMedNames(
                context,
                currentUid,
                account.hideMedNamesOnLockScreen
            )
        }
    }

    val ownedMedsSignature = remember(successState?.medications, activePatient?.id) {
        successState?.medications
            ?.filter { it.ownerUid == currentUid }
            ?.joinToString("|") {
                "${it.id}:${it.active}:${it.archived}:${it.reminderEnabled}:${it.frequencyType}:${it.scheduledTimes.joinToString(",")}:${it.daysOfWeek.joinToString(",")}:${it.startDate}:${it.endDate}:${it.escalationMinutes}"
            } ?: ""
    }
    LaunchedEffect(ownedMedsSignature, activePatient?.id) {
        if (activePatient?.ownerUid == currentUid) {
            val ownedMeds = successState.medications.filter { it.ownerUid == currentUid }
            NotificationScheduler.rescheduleAllActiveReminders(
                context = context,
                medications = ownedMeds,
                ownerUid = currentUid
            )
        }
    }

    val confirmedDoseSignature = remember(successState?.doseLogs, activePatient?.id) {
        val recentDateKeys = MedicationScheduleHelper
            .candidateDateKeysForOverdue(System.currentTimeMillis())
            .toSet()
        successState?.doseLogs
            ?.filter {
                it.dateKey in recentDateKeys &&
                    (it.status == DoseStatus.TAKEN.value || it.status == DoseStatus.SKIPPED.value)
            }
            ?.joinToString("|") { "${it.medicationId}:${it.dateKey}:${it.scheduledTime}:${it.status}" }
            ?: ""
    }
    LaunchedEffect(confirmedDoseSignature, activePatient?.id) {
        if (activePatient?.ownerUid == currentUid && confirmedDoseSignature.isNotBlank()) {
            val recentDateKeys = MedicationScheduleHelper
                .candidateDateKeysForOverdue(System.currentTimeMillis())
                .toSet()
            val medsById = successState.medications
                .filter { it.ownerUid == currentUid }
                .associateBy { it.id }
            successState.doseLogs
                .filter {
                    it.dateKey in recentDateKeys &&
                        (it.status == DoseStatus.TAKEN.value || it.status == DoseStatus.SKIPPED.value)
                }
                .forEach { log ->
                    val med = medsById[log.medicationId] ?: return@forEach
                    val slotIdx = med.scheduledTimes.indexOf(log.scheduledTime)
                    if (slotIdx in 0..11) {
                        NotificationScheduler.onDoseSlotConfirmed(
                            context = context,
                            medication = med,
                            timeStr = log.scheduledTime,
                            slotIndex = slotIdx,
                            dateKey = log.dateKey
                        )
                    }
                }
        }
    }

    val ownedApptsSignature = remember(successState?.appointments, activePatient?.id) {
        successState?.appointments
            ?.filter { it.ownerUid == currentUid }
            ?.joinToString("|") {
                "${it.id}:${it.appointmentEpochMs}:${it.reminderEnabled}:${it.completed}:${it.doctorName}"
            } ?: ""
    }
    LaunchedEffect(ownedApptsSignature, activePatient?.id) {
        if (activePatient?.ownerUid == currentUid) {
            val ownedAppts = successState.appointments.filter { it.ownerUid == currentUid }
            NotificationScheduler.rescheduleAllActiveAppointments(
                context = context,
                appointments = ownedAppts,
                ownerUid = currentUid
            )
        }
    }

    CareLoopTheme(
        themeMode = effectiveTheme,
        largeAccessibilityMode = uiMode == UiMode.SIMPLE,
        uiMode = uiMode
    ) {
        val showPlusPaywall by com.careloop.shared.platform.PlusStore.showPaywall.collectAsStateWithLifecycle()
        if (showPlusPaywall) {
            com.careloop.shared.ui.components.PlusPaywallDialog(isGuest = controller.isGuestMode) {
                com.careloop.shared.platform.PlusStore.dismissPaywall()
            }
        }
        when (val s = uiState) {
            is UiState.Loading -> {
                Scaffold { p -> CareLoopLoadingState(Modifier.padding(p).fillMaxSize()) }
            }
            is UiState.Error -> {
                Scaffold { p ->
                    CareLoopErrorState(
                        message = s.message,
                        onRetry = null,
                        modifier = Modifier.padding(p).fillMaxSize()
                    )
                }
            }
            is UiState.Success -> {
                val data = s.data
                if (data.userAccount == null || !data.userAccount.onboardingCompleted || data.patientProfiles.isEmpty()) {
                    OnboardingFlowScreen(
                        initialName = defaultName,
                        initialPhotoUrl = defaultPhotoUrl,
                        currentLanguageCode = strings.language.code,
                        followDeviceLocale = localPrefs.followDeviceLocale,
                        themeMode = effectiveTheme,
                        isBusy = isBusy,
                        onSelectLanguage = { code, follow -> controller.updateLanguagePreference(code, follow) },
                        onCompleteOnboarding = { name, birthDate, photoUri, familyName, chosenMode ->
                            controller.completeOnboarding(
                                displayName = name,
                                birthDate = birthDate,
                                photoUri = photoUri,
                                familyName = familyName,
                                uiMode = chosenMode,
                                localeCode = strings.language.code,
                                followDeviceLocale = localPrefs.followDeviceLocale,
                                themeMode = effectiveTheme
                            )
                        }
                    )
                } else {
                    val hostScope = rememberCoroutineScope()
                    MainCareLoopScaffold(
                        state = data,
                        currentUid = currentUid,
                        userDisplayName = defaultName.ifBlank { data.userAccount.displayName },
                        userEmail = defaultEmail,
                        hasChildPin = hasChildPin,
                        uiMode = uiMode,
                        themeMode = effectiveTheme,
                        use24Hour = effectiveUse24Hour,
                        tempUnit = effectiveTempUnit,
                        glucoseUnit = effectiveGlucoseUnit,
                        weightUnit = effectiveWeightUnit,
                        followDeviceLocale = account?.followDeviceLocale ?: localPrefs.followDeviceLocale,
                        aiConsentAccepted = localPrefs.aiConsentAccepted,
                        onAcceptAiConsent = {
                            hostScope.launch { prefsRepo.setAiConsentAccepted(true) }
                        },
                        snackbarHostState = snackbarHostState,
                        initialDeepLink = initialDeepLink,
                        vm = controller,
                        onSignOut = onSignOut
                    )
                }
            }
        }
    }
}

@Composable
internal fun MainCareLoopScaffold(
    state: CareLoopDashboardState,
    currentUid: String,
    userDisplayName: String,
    userEmail: String,
    hasChildPin: Boolean,
    uiMode: UiMode,
    themeMode: String,
    use24Hour: Boolean,
    tempUnit: String,
    glucoseUnit: String,
    weightUnit: String,
    followDeviceLocale: Boolean,
    aiConsentAccepted: Boolean,
    onAcceptAiConsent: () -> Unit,
    snackbarHostState: SnackbarHostState,
    initialDeepLink: DeepLinkReminderTarget?,
    vm: CareLoopController,
    onSignOut: () -> Unit,
    initialTab: CareLoopTab = CareLoopTab.TODAY
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalStrings.current
    val patient = state.activePatient ?: return
    val isOnline by remember(context) {
        ConnectivityObserver.observeOnlineStatus(context)
    }.collectAsStateWithLifecycle(initialValue = ConnectivityObserver.isCurrentlyOnline(context))

    val aiViewModel: CareLoopAiViewModel = viewModel(factory = viewModelFactory { initializer { CareLoopAiViewModel() } })
    var currentTab by rememberSaveable { mutableStateOf(initialTab) }
    val pendingInviteCode by PendingInvite.code.collectAsState()
    LaunchedEffect(pendingInviteCode) {
        if (pendingInviteCode != null) currentTab = CareLoopTab.FAMILY
    }
    val routingContext = LocalContext.current
    LaunchedEffect(Unit) {
        // İlk kurulumda "yakınıma bakım" seçildiyse davet kabulü için bir kez Aile ekranı açılır
        if (OnboardingPurpose.consumeCaregiverRouting(routingContext)) currentTab = CareLoopTab.FAMILY
    }
    var showEmergencyScreen by rememberSaveable { mutableStateOf(false) }
    var showAiAssistantSheet by rememberSaveable { mutableStateOf(false) }
    var activeReminder by remember { mutableStateOf<ReminderFocusTarget?>(null) }
    var showQuickAddChoice by rememberSaveable { mutableStateOf(false) }
    var pendingOpenAddMed by rememberSaveable { mutableStateOf(false) }
    var pendingOpenAddVital by rememberSaveable { mutableStateOf(false) }
    var pendingOpenAppointments by rememberSaveable { mutableStateOf(false) }
    var lastConsumedDeepLink by remember { mutableStateOf<DeepLinkReminderTarget?>(null) }

    // Hasta, kullanıcı, mod veya yetki değişince sohbet geçmişi (önceki yetkiyle görülen veriler) silinir
    LaunchedEffect(patient.id, currentUid, uiMode, state.activePermissions) {
        aiViewModel.resetForSessionSwitch()
        if (uiMode == UiMode.CHILD) {
            showAiAssistantSheet = false
        }
    }

    LaunchedEffect(uiMode) {
        when (uiMode) {
            UiMode.CHILD -> if (currentTab == CareLoopTab.HEALTH || currentTab == CareLoopTab.FAMILY) {
                currentTab = CareLoopTab.TODAY
            }
            UiMode.SIMPLE -> if (currentTab == CareLoopTab.FAMILY) {
                currentTab = CareLoopTab.TODAY
            }
            UiMode.STANDARD -> Unit
        }
    }

    LaunchedEffect(initialDeepLink, state.medications.size, state.patientProfiles.size, patient.id) {
        if (initialDeepLink == null || initialDeepLink == lastConsumedDeepLink) return@LaunchedEffect
        if (initialDeepLink.patientId.isNotBlank() &&
            patient.id != initialDeepLink.patientId &&
            state.patientProfiles.any { it.id == initialDeepLink.patientId }
        ) {
            vm.selectPatientProfile(initialDeepLink.patientId)
            if (!initialDeepLink.openFamilyAlerts && !initialDeepLink.openAppointmentsTab) {
                return@LaunchedEffect
            }
        }
        when {
            initialDeepLink.openFamilyAlerts -> {
                if (uiMode == UiMode.STANDARD) {
                    currentTab = CareLoopTab.FAMILY
                }
                lastConsumedDeepLink = initialDeepLink
            }
            initialDeepLink.openAppointmentsTab -> {
                if (uiMode != UiMode.CHILD) {
                    pendingOpenAppointments = true
                    currentTab = CareLoopTab.HEALTH
                }
                lastConsumedDeepLink = initialDeepLink
            }
            initialDeepLink.medId.isNotBlank() && state.medications.isNotEmpty() -> {
                val med = state.medications.firstOrNull { it.id == initialDeepLink.medId }
                if (med != null) {
                    val todayKey = RegionalFormatter.todayDateKey()
                    val slotIdx = med.scheduledTimes.indexOf(initialDeepLink.timeStr).coerceAtLeast(0)
                    val log = state.doseLogs.firstOrNull {
                        it.medicationId == med.id && it.dateKey == todayKey && it.scheduledTime == initialDeepLink.timeStr
                    }
                    activeReminder = ReminderFocusTarget(med, initialDeepLink.timeStr, slotIdx, log)
                    lastConsumedDeepLink = initialDeepLink
                }
            }
        }
    }

    if (showEmergencyScreen) {
        BackHandler { showEmergencyScreen = false }
        EmergencyCardScreen(
            state = state,
            isOwner = patient.ownerUid == currentUid,
            onSaveEmergencyCard = { card, exists -> vm.saveEmergencyCard(patient, card, exists) },
            onClose = { showEmergencyScreen = false }
        )
        return
    }

    activeReminder?.let { target ->
        BackHandler { activeReminder = null }
        val sortedTimes = target.med.scheduledTimes.sorted()
        val curIdx = sortedTimes.indexOf(target.timeStr)
        val nextTime = if (curIdx >= 0 && curIdx + 1 < sortedTimes.size) sortedTimes[curIdx + 1] else sortedTimes.firstOrNull()
        ReminderFocusScreen(
            medication = target.med,
            scheduledTime = target.timeStr,
            currentLog = target.log,
            nextScheduledTime = nextTime,
            use24Hour = use24Hour,
            canConfirm = state.activePermissions.isOwner || state.activePermissions.canConfirmDoses,
            uiMode = uiMode,
            onMarkTaken = {
                vm.recordDoseStatus(context, patient, target.med, target.timeStr, target.slotIndex, DoseStatus.TAKEN, target.log, strings)
            },
            onSnooze = { mins ->
                vm.recordDoseStatus(context, patient, target.med, target.timeStr, target.slotIndex, DoseStatus.SNOOZED, target.log, strings, mins)
            },
            onSkip = {
                vm.recordDoseStatus(context, patient, target.med, target.timeStr, target.slotIndex, DoseStatus.SKIPPED, target.log, strings)
            },
            onClose = { activeReminder = null }
        )
        return
    }

    if (currentTab != CareLoopTab.TODAY) {
        BackHandler { currentTab = CareLoopTab.TODAY }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    CareLoopBottomBar(
                        currentTab = currentTab,
                        uiMode = uiMode,
                        onSelectTab = { currentTab = it },
                        onQuickAddClick = { showQuickAddChoice = true }
                    )
                }
            }
        ) { innerPadding ->
            CareLoopAtmosphericBackground(
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        CareLoopNavRail(
                            currentTab = currentTab,
                            uiMode = uiMode,
                            onSelectTab = { currentTab = it },
                            onQuickAddClick = { showQuickAddChoice = true }
                        )
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        if ((!isOnline || state.hasPendingSync) && !vm.isGuestMode) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.CloudOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Text(
                                        text = if (!isOnline) strings.get("offline_sync_banner") else strings.get("sync_pending_banner"),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (currentTab) {
                            CareLoopTab.TODAY -> TodayScreen(
                                state = state,
                                uiMode = uiMode,
                                use24Hour = use24Hour,
                                tempUnit = tempUnit,
                                currentUid = currentUid,
                                onSelectPatient = { vm.selectPatientProfile(it) },
                                onOpenReminderFocus = { med, timeStr, slotIdx, log ->
                                    activeReminder = ReminderFocusTarget(med, timeStr, slotIdx, log)
                                },
                                onRecordDoseStatus = { med, timeStr, slotIdx, status, log, snooze ->
                                    vm.recordDoseStatus(context, patient, med, timeStr, slotIdx, status, log, strings, snooze)
                                },
                                onCheckOverdueEscalations = {
                                    vm.checkAndEscalateOverdueDoses(patient, state.medications, state.doseLogs, strings)
                                },
                                onUpdateRoutine = { water, walk ->
                                    val todayLog = state.routineLogs.firstOrNull { it.dateKey == RegionalFormatter.todayDateKey() }
                                    vm.updateRoutine(patient, water, walk, walk >= patient.walkGoalMin, "", todayLog)
                                },
                                onUpdateGoals = { waterGoal, walkGoal ->
                                    vm.updateThresholdsAndGoals(
                                        patient, waterGoal, walkGoal,
                                        patient.bpSysMax, patient.bpDiaMax, patient.glucoseMaxMgDl, patient.spo2Min, patient.tempMaxC
                                    )
                                },
                                onNavigateToHealth = { currentTab = CareLoopTab.HEALTH },
                                onNavigateToAppointments = {
                                    pendingOpenAppointments = true
                                    currentTab = CareLoopTab.HEALTH
                                },
                                onNavigateToMedications = { currentTab = CareLoopTab.MEDICATIONS },
                                onNavigateToFamily = { currentTab = CareLoopTab.FAMILY },
                                onOpenEmergencyCard = { showEmergencyScreen = true },
                                onOpenAddMedication = {
                                    pendingOpenAddMed = true
                                    currentTab = CareLoopTab.MEDICATIONS
                                },
                                onOpenAiAssistant = { if (com.careloop.shared.platform.PlusStore.requirePlus()) showAiAssistantSheet = true }
                            )

                            CareLoopTab.MEDICATIONS -> MedicationsScreen(
                                state = state,
                                uiMode = uiMode,
                                use24Hour = use24Hour,
                                showAddSheetInitially = pendingOpenAddMed,
                                onClearAddSheetRequest = { pendingOpenAddMed = false },
                                onSaveMedication = { med -> vm.saveMedication(context, patient, med) },
                                onArchiveMedication = { med, archived -> vm.archiveMedication(context, patient, med, archived) },
                                onDeleteMedication = { medId -> vm.deleteMedication(context, patient.id, medId) },
                                onAdjustStock = { med, qty, reason, lots -> vm.adjustStock(patient, med, qty, reason, lots) }
                            )

                            CareLoopTab.HEALTH -> HealthAndReportsScreen(
                                state = state,
                                uiMode = uiMode,
                                use24Hour = use24Hour,
                                tempUnit = tempUnit,
                                glucoseUnit = glucoseUnit,
                                weightUnit = weightUnit,
                                showAddVitalInitially = pendingOpenAddVital,
                                onClearAddVitalRequest = { pendingOpenAddVital = false },
                                openAppointmentsInitially = pendingOpenAppointments,
                                onClearOpenAppointmentsRequest = { pendingOpenAppointments = false },
                                onAddVital = { type, p, s, unit, src, note, exceeded, measuredMs ->
                                    vm.addVital(patient, type, p, s, unit, src, note, exceeded, strings, measuredMs)
                                },
                                onUpdateVital = { vital -> vm.updateVital(patient, vital) },
                                onDeleteVital = { vital -> vm.deleteVital(patient.id, vital.id) },
                                onSaveSymptomLog = { log -> vm.saveSymptomMoodLog(patient, log) },
                                onDeleteSymptomLog = { log -> vm.deleteSymptomMoodLog(patient.id, log.id) },
                                onUpdateRoutine = { water, walk, done, note, log ->
                                    vm.updateRoutine(patient, water, walk, done, note, log)
                                },
                                onSaveAppointment = { apt -> vm.saveAppointment(context, patient, apt) },
                                onDeleteAppointment = { apt -> vm.deleteAppointment(context, patient.id, apt.id) },
                                onSaveThresholds = { sys, dia, glu, spo2, temp ->
                                    vm.updateThresholdsAndGoals(patient, patient.waterGoalMl, patient.walkGoalMin, sys, dia, glu, spo2, temp)
                                },
                                onOpenAiAssistant = { if (com.careloop.shared.platform.PlusStore.requirePlus()) showAiAssistantSheet = true }
                            )

                            CareLoopTab.FAMILY -> FamilyScreen(
                                state = state,
                                currentUid = currentUid,
                                isGuestMode = vm.isGuestMode,
                                onSelectPatient = {
                                    vm.selectPatientProfile(it)
                                    currentTab = CareLoopTab.TODAY
                                },
                                onCreateInvite = { p, email, rel, perms, cb ->
                                    vm.createInvite(
                                        p,
                                        state.userAccount?.displayName ?: userDisplayName,
                                        email, rel, perms, cb
                                    )
                                },
                                onRevokeInvite = { inviteId -> vm.revokeInvitation(inviteId) },
                                onAcceptInvite = { code, cb ->
                                    vm.acceptInviteCode(
                                        code,
                                        state.userAccount?.displayName ?: userDisplayName,
                                        userEmail,
                                        cb
                                    )
                                },
                                onUpdatePermissions = { linkId, perms ->
                                    vm.updateCaregiverPermissions(linkId, perms)
                                },
                                onRevokeCaregiver = { link, p -> vm.revokeCaregiver(link, p) },
                                onAcknowledgeAlert = { pId, aId -> vm.acknowledgeAlert(pId, aId) },
                                onAddAdditionalProfile = { famId, name, birth, mode ->
                                    vm.addPatientProfile(famId, name, birth, "", mode)
                                }
                            )

                            CareLoopTab.SETTINGS -> SettingsScreen(
                                state = state,
                                userDisplayName = userDisplayName,
                                userEmail = userEmail,
                                isGuestMode = vm.isGuestMode,
                                hasChildPin = hasChildPin,
                                uiMode = uiMode,
                                currentLanguageCode = strings.language.code,
                                followDeviceLocale = followDeviceLocale,
                                themeMode = themeMode,
                                use24Hour = use24Hour,
                                tempUnit = tempUnit,
                                glucoseUnit = glucoseUnit,
                                weightUnit = weightUnit,
                                onSelectLanguage = { code, follow -> vm.updateLanguagePreference(code, follow) },
                                onSelectTheme = { vm.updateThemePreference(it) },
                                onSelectUiMode = { vm.updateUiMode(it, patient) },
                                onUpdateChildPin = { vm.updateChildPin(it) },
                                onVerifyChildPin = { vm.verifyChildPin(it) },
                                onClearChildPin = { vm.clearChildPin() },
                                onUpdateUnitsAndClock = { h24, tUnit, gUnit, wUnit -> vm.updateUnitsAndClock(h24, tUnit, gUnit, wUnit) },
                                onToggleLockscreenPrivacy = { hide -> vm.updateLockscreenPrivacy(context, hide) },
                                onNavigateToFamily = { currentTab = CareLoopTab.FAMILY },
                                onExportJsonData = {
                                    val json = vm.buildExportJson(state)
                                    val launched = PlatformActions.shareText(json, strings.get("export_my_data"))
                                    if (!launched) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(strings.get("share_no_app_error"))
                                        }
                                    }
                                },
                                onOpenEmergencyCard = { showEmergencyScreen = true },
                                onDeleteAccountData = {
                                    vm.deleteAccountData { onSignOut() }
                                },
                                onSignOut = onSignOut
                            )
                        }
                        }
                    }
                }
            }
        }
    }

    if (showQuickAddChoice && uiMode != UiMode.CHILD) {
        val canEditMeds = state.activePermissions.canEditMeds
        AlertDialog(
            onDismissRequest = { showQuickAddChoice = false },
            title = { Text(strings.get("nav_add")) },
            text = {
                Text(
                    if (canEditMeds) {
                        "${strings.get("add_medication")} / ${strings.get("add_measurement")}"
                    } else {
                        strings.get("add_measurement")
                    }
                )
            },
            confirmButton = {
                if (canEditMeds) {
                    Button(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier.padding(end = 4.dp),
                        onClick = {
                            showQuickAddChoice = false
                            pendingOpenAddMed = true
                            currentTab = CareLoopTab.MEDICATIONS
                        }
                    ) { Text(strings.get("add_medication")) }
                } else {
                    Button(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        onClick = {
                            showQuickAddChoice = false
                            pendingOpenAddVital = true
                            currentTab = CareLoopTab.HEALTH
                        }
                    ) { Text(strings.get("add_measurement")) }
                }
            },
            dismissButton = {
                if (canEditMeds) {
                    TextButton(onClick = {
                        showQuickAddChoice = false
                        pendingOpenAddVital = true
                        currentTab = CareLoopTab.HEALTH
                    }) { Text(strings.get("add_measurement")) }
                } else {
                    TextButton(onClick = { showQuickAddChoice = false }) { Text(strings.get("cancel")) }
                }
            }
        )
    }

    if (showAiAssistantSheet && uiMode != UiMode.CHILD) {
        AiCareAssistantSheet(
            aiViewModel = aiViewModel,
            dashboardState = state,
            uiMode = uiMode,
            aiConsentAccepted = aiConsentAccepted,
            onAcceptAiConsent = onAcceptAiConsent,
            onDismiss = { showAiAssistantSheet = false }
        )
    }
}
