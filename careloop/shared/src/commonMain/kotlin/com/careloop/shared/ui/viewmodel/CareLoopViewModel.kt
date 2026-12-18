package com.careloop.shared.ui.viewmodel

import com.careloop.shared.model.*
import com.careloop.shared.logic.*
import com.careloop.shared.i18n.*
import com.careloop.shared.data.*
import com.careloop.shared.compat.*
import com.careloop.shared.security.*
import com.careloop.shared.family.*
import com.careloop.shared.reports.*
import com.careloop.shared.platform.*
import com.careloop.shared.ui.*
import com.careloop.shared.ui.screens.*
import com.careloop.shared.ui.components.*
import com.careloop.shared.ui.theme.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ActiveCarePermissions(
    val isOwner: Boolean = true,
    val canViewMeds: Boolean = true,
    val canEditMeds: Boolean = true,
    val canViewDoseLogs: Boolean = true,
    val canViewVitals: Boolean = true,
    val canViewAppointments: Boolean = true,
    val canViewReports: Boolean = true,
    val canReceiveAlerts: Boolean = true,
    val canViewEmergencyCard: Boolean = true,
    val canConfirmDoses: Boolean = true,
    val canManageStock: Boolean = true,
    val canAddVitals: Boolean = true,
    val canManageAppointments: Boolean = true,
    val canViewSymptoms: Boolean = true
)

data class CareLoopDashboardState(
    val userAccount: UserAccount? = null,
    val familySpaces: List<FamilySpace> = emptyList(),
    val patientProfiles: List<PatientProfile> = emptyList(),
    val activePatient: PatientProfile? = null,
    val activePermissions: ActiveCarePermissions = ActiveCarePermissions(),
    val caregiverLinksAsOwner: List<CaregiverLink> = emptyList(),
    val caregiverLinksAsCaregiver: List<CaregiverLink> = emptyList(),
    val sentInvitations: List<Invitation> = emptyList(),
    val medications: List<Medication> = emptyList(),
    val doseLogs: List<DoseLog> = emptyList(),
    val stockHistory: List<StockHistoryEntry> = emptyList(),
    val vitals: List<VitalMeasurement> = emptyList(),
    val appointments: List<Appointment> = emptyList(),
    val symptomLogs: List<SymptomMoodLog> = emptyList(),
    val routineLogs: List<DailyRoutineLog> = emptyList(),
    val emergencyCard: EmergencyCard? = null,
    val caregiverAlerts: List<CaregiverAlert> = emptyList(),
    val activityLog: List<ActivityLogEntry> = emptyList(),
    val hasPendingSync: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class CareLoopViewModel(
    private val userRepo: CareLoopUserFamilyRepository,
    private val healthRepo: CareLoopHealthRepository,
    private val prefsRepo: AuthPreferencesRepository,
    private val currentUserId: String,
    private val pinManager: ChildPinSecurityManager? = null
) : ViewModel(), CareLoopController {

    override val isGuestMode: Boolean = false

    private val _selectedPatientId = MutableStateFlow<String?>(null)
    private val _actionMessage = MutableStateFlow<String?>(null)
    override val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    override val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _hasChildPin = MutableStateFlow(pinManager?.hasPin(currentUserId) == true)
    override val hasChildPin: StateFlow<Boolean> = _hasChildPin.asStateFlow()

    private fun <T> Flow<T>.unwrapFirestoreErrors(fallbackMsg: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w("CareLoopVM", fallbackMsg, root)
                emit(UiState.Error(root.localizedMessage ?: fallbackMsg))
            }

    private val accountFlow = userRepo.observeUserAccount(currentUserId)
    private val familiesFlow = userRepo.observeFamilySpaces(currentUserId)
    private val profilesFlow = userRepo.observePatientProfiles(currentUserId)
    private val linksOwnerFlow = userRepo.observeLinksForOwner(currentUserId)
    private val linksCaregiverFlow = userRepo.observeLinksAsCaregiver(currentUserId)
    private val sentInvitesFlow = userRepo.observeSentInvitations(currentUserId)

    private val coreBundleFlow = combine(
        accountFlow,
        familiesFlow,
        profilesFlow,
        linksOwnerFlow,
        linksCaregiverFlow
    ) { account, families, profiles, ownerLinks, cgLinks ->
        CoreBundle(account, families, profiles, ownerLinks, cgLinks)
    }.combine(sentInvitesFlow) { bundle, invites ->
        bundle.copy(sentInvitations = invites)
    }.combine(_selectedPatientId) { bundle, selectedId ->
        val resolvedId = selectedId ?: bundle.account?.activePatientId?.takeIf { it.isNotBlank() }
        val active = bundle.profiles.firstOrNull { it.id == resolvedId } ?: bundle.profiles.firstOrNull()
        bundle.copy(activePatient = active)
    }

    private data class ActivePatientObserverTarget(
        val patient: PatientProfile,
        val permissions: ActiveCarePermissions
    )

    private fun resolvePermissionsFor(
        patient: PatientProfile?,
        caregiverLinks: List<CaregiverLink>
    ): ActiveCarePermissions {
        if (patient == null || patient.ownerUid == currentUserId) {
            return ActiveCarePermissions(isOwner = true)
        }
        val link = caregiverLinks.firstOrNull {
            it.patientId == patient.id && it.status == "active"
        } ?: return ActiveCarePermissions(
            isOwner = false,
            canViewMeds = false,
            canEditMeds = false,
            canViewDoseLogs = false,
            canViewVitals = false,
            canViewAppointments = false,
            canViewReports = false,
            canReceiveAlerts = false,
            canViewEmergencyCard = false,
            canConfirmDoses = false,
            canManageStock = false,
            canAddVitals = false,
            canManageAppointments = false,
            canViewSymptoms = false
        )
        return ActiveCarePermissions(
            isOwner = false,
            canViewMeds = link.canViewMeds,
            canEditMeds = link.canEditMeds,
            canViewDoseLogs = link.canViewDoseLogs,
            canViewVitals = link.canViewVitals,
            canViewAppointments = link.canViewAppointments,
            canViewReports = link.canViewReports,
            canReceiveAlerts = link.canReceiveAlerts,
            canViewEmergencyCard = link.canViewEmergencyCard,
            canConfirmDoses = CaregiverPermissionResolver.confirmDoses(link),
            canManageStock = CaregiverPermissionResolver.manageStock(link),
            canAddVitals = CaregiverPermissionResolver.addVitals(link),
            canManageAppointments = CaregiverPermissionResolver.manageAppointments(link),
            canViewSymptoms = CaregiverPermissionResolver.viewSymptoms(link)
        )
    }

    private fun <T> Flow<List<T>>.orEmptyOnCaregiverDenied(isOwner: Boolean): Flow<List<T>> =
        if (isOwner) this else this.catch { err ->
            val fsErr = generateSequence(err) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                emit(emptyList())
            } else {
                throw err
            }
        }

    private val activeTargetFlow: Flow<ActivePatientObserverTarget?> = coreBundleFlow
        .map { bundle ->
            bundle.activePatient?.let { patient ->
                ActivePatientObserverTarget(
                    patient = patient,
                    permissions = resolvePermissionsFor(patient, bundle.caregiverLinks)
                )
            }
        }
        .distinctUntilChanged()

    private val patientHealthFlow = activeTargetFlow.flatMapLatest { target ->
        if (target == null) {
            flowOf(PatientHealthBundle())
        } else {
            val patient = target.patient
            val perms = target.permissions
            val isOwner = perms.isOwner
            val medsFlow = if (isOwner || perms.canViewMeds) {
                healthRepo.observeMedications(patient.id, currentUserId).orEmptyOnCaregiverDenied(isOwner)
            } else {
                flowOf(emptyList())
            }
            val doseLogsFlow = if (isOwner || perms.canViewDoseLogs) {
                healthRepo.observeDoseLogs(patient.id, currentUserId).orEmptyOnCaregiverDenied(isOwner)
            } else {
                flowOf(emptyList())
            }
            val stockFlow = if (isOwner || perms.canViewMeds) {
                healthRepo.observeStockHistory(patient.id, currentUserId).orEmptyOnCaregiverDenied(isOwner)
            } else {
                flowOf(emptyList())
            }
            val vitalsFlow = if (isOwner || perms.canViewVitals) {
                healthRepo.observeVitals(patient.id, currentUserId).orEmptyOnCaregiverDenied(isOwner)
            } else {
                flowOf(emptyList())
            }
            val apptsFlow = if (isOwner || perms.canViewAppointments) {
                healthRepo.observeAppointments(patient.id, currentUserId).orEmptyOnCaregiverDenied(isOwner)
            } else {
                flowOf(emptyList())
            }
            val symptomFlow = if (isOwner || perms.canViewSymptoms) {
                healthRepo.observeSymptomLogs(patient.id, currentUserId).orEmptyOnCaregiverDenied(isOwner)
            } else {
                flowOf(emptyList())
            }
            val routineFlow = if (isOwner || perms.canViewVitals) {
                healthRepo.observeRoutineLogs(patient.id, currentUserId).orEmptyOnCaregiverDenied(isOwner)
            } else {
                flowOf(emptyList())
            }
            val cardFlow = if (isOwner || perms.canViewEmergencyCard) {
                if (isOwner) {
                    healthRepo.observeEmergencyCard(patient, currentUserId)
                } else {
                    healthRepo.observeEmergencyCard(patient, currentUserId).catch { err ->
                        val fsErr = generateSequence(err) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) emit(null)
                        else throw err
                    }
                }
            } else {
                flowOf(null)
            }
            val alertsFlow = if (isOwner || perms.canReceiveAlerts) {
                healthRepo.observeAlerts(patient.id, currentUserId).orEmptyOnCaregiverDenied(isOwner)
            } else {
                flowOf(emptyList())
            }
            val activityFlow = healthRepo.observeActivityLog(patient.id, currentUserId)
                .catch { emit(emptyList()) }
            val pendingSyncFlow = combine(
                if (isOwner || perms.canViewMeds) {
                    healthRepo.observeHasPendingWrites(patient.id, "medications", currentUserId)
                } else flowOf(false),
                if (isOwner || perms.canViewDoseLogs) {
                    healthRepo.observeHasPendingWrites(patient.id, "doseLogs", currentUserId)
                } else flowOf(false)
            ) { medPending, logPending -> medPending || logPending }

            combine(medsFlow, doseLogsFlow, stockFlow, vitalsFlow, apptsFlow) { meds, logs, stock, vitals, appts ->
                PatientHealthBundle(meds, logs, stock, vitals, appts)
            }.combine(
                combine(symptomFlow, routineFlow, cardFlow, alertsFlow, pendingSyncFlow) { symptoms, routines, card, alerts, pendingSync ->
                    ExtraPatientBundle(symptoms, routines, card, alerts, pendingSync)
                }
            ) { base, extra ->
                base.copy(
                    symptomLogs = extra.symptomLogs,
                    routineLogs = extra.routineLogs,
                    emergencyCard = extra.emergencyCard,
                    alerts = extra.alerts,
                    hasPendingSync = extra.hasPendingSync
                )
            }.combine(activityFlow) { bundle, activity ->
                bundle.copy(activityLog = activity)
            }.onEach { bundle ->
                if (isOwner || perms.canConfirmDoses || perms.canManageStock) maybeReconcilePendingStock(patient, bundle)
            }
        }
    }

    private val reconcileMutex = kotlinx.coroutines.sync.Mutex()

    /** Çevrimdışı kuyruğa alınmış doz/stok işlemlerini bağlantı geldiğinde bir kez uzlaştırır. */
    private fun maybeReconcilePendingStock(patient: PatientProfile, bundle: PatientHealthBundle) {
        val logIds = bundle.doseLogs.filter { it.stockPending && it.id.isNotBlank() }.map { it.id }
        val opIds = bundle.stockHistory.filter { it.pending && it.id.isNotBlank() }.map { it.id }
        if (logIds.isEmpty() && opIds.isEmpty()) return
        if (!reconcileMutex.tryLock()) return
        viewModelScope.launch {
            try {
                healthRepo.reconcilePendingStock(patient, logIds, opIds)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Sonraki anlık görüntüde yeniden denenir; doz kaydı silinmez
            } finally {
                reconcileMutex.unlock()
            }
        }
    }

    override val uiState: StateFlow<UiState<CareLoopDashboardState>> = combine(
        coreBundleFlow,
        patientHealthFlow
    ) { core, health ->
        val active = core.activePatient
        val perms = if (active == null || active.ownerUid == currentUserId) {
            ActiveCarePermissions(isOwner = true)
        } else {
            val link = core.caregiverLinks.firstOrNull {
                it.patientId == active.id && it.status == "active"
            }
            if (link == null) {
                ActiveCarePermissions(
                    isOwner = false,
                    canViewMeds = false,
                    canEditMeds = false,
                    canViewDoseLogs = false,
                    canViewVitals = false,
                    canViewAppointments = false,
                    canViewReports = false,
                    canReceiveAlerts = false,
                    canViewEmergencyCard = false,
                    canConfirmDoses = false,
                    canManageStock = false,
                    canAddVitals = false,
                    canManageAppointments = false,
                    canViewSymptoms = false
                )
            } else {
                ActiveCarePermissions(
                    isOwner = false,
                    canViewMeds = link.canViewMeds,
                    canEditMeds = link.canEditMeds,
                    canViewDoseLogs = link.canViewDoseLogs,
                    canViewVitals = link.canViewVitals,
                    canViewAppointments = link.canViewAppointments,
                    canViewReports = link.canViewReports,
                    canReceiveAlerts = link.canReceiveAlerts,
                    canViewEmergencyCard = link.canViewEmergencyCard,
                    canConfirmDoses = CaregiverPermissionResolver.confirmDoses(link),
                    canManageStock = CaregiverPermissionResolver.manageStock(link),
                    canAddVitals = CaregiverPermissionResolver.addVitals(link),
                    canManageAppointments = CaregiverPermissionResolver.manageAppointments(link),
                    canViewSymptoms = CaregiverPermissionResolver.viewSymptoms(link)
                )
            }
        }
        CareLoopDashboardState(
            userAccount = core.account,
            familySpaces = core.families,
            patientProfiles = core.profiles,
            activePatient = active,
            activePermissions = perms,
            caregiverLinksAsOwner = core.ownerLinks.filter { it.status == "active" },
            caregiverLinksAsCaregiver = core.caregiverLinks.filter { it.status == "active" },
            sentInvitations = core.sentInvitations,
            medications = health.medications,
            doseLogs = health.doseLogs,
            stockHistory = health.stockHistory,
            vitals = health.vitals,
            appointments = health.appointments,
            symptomLogs = health.symptomLogs,
            routineLogs = health.routineLogs,
            emergencyCard = health.emergencyCard,
            caregiverAlerts = health.alerts.sortedByDescending { it.createdAt?.seconds ?: 0L },
            activityLog = health.activityLog,
            hasPendingSync = health.hasPendingSync
        )
    }
        .unwrapFirestoreErrors("Unable to sync CareLoop data")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    init {
        // Keep owned patient subcollections synced only when authorizedUids actually change
        viewModelScope.launch {
            val lastSyncedUids = mutableMapOf<String, List<String>>()
            profilesFlow.catch { }.collect { profiles ->
                profiles.filter { it.ownerUid == currentUserId && it.caregiverUids.isNotEmpty() }
                    .forEach { patient ->
                        val sortedUids = patient.authorizedUids.distinct().sorted()
                        if (lastSyncedUids[patient.id] != sortedUids) {
                            userRepo.syncSubcollectionAuthorizedUidsForOwner(patient)
                                .onSuccess { lastSyncedUids[patient.id] = sortedUids }
                        }
                    }
            }
        }
        // Migrate any legacy plaintext PIN into local Keystore-backed PBKDF2 storage safely
        // and keep owner IANA timezone synced for server-side overdue checks.
        viewModelScope.launch {
            accountFlow.catch { }.collect { account ->
                val legacy = account?.childLockPin
                if (!legacy.isNullOrBlank() && pinManager != null) {
                    pinManager.migrateLegacyPlaintextIfNeeded(currentUserId, legacy)
                    _hasChildPin.value = pinManager.hasPin(currentUserId)
                }
                val deviceTz = TimeZone.getDefault().id.take(80)
                if (account != null && deviceTz.isNotBlank() && account.timezone != deviceTz) {
                    userRepo.updateUserPreferences(mapOf("timezone" to deviceTz))
                }
            }
        }
    }

    override fun clearMessage() {
        _actionMessage.value = null
    }

    override fun selectPatientProfile(patientId: String) {
        _selectedPatientId.value = patientId
        viewModelScope.launch {
            userRepo.updateUserPreferences(mapOf("activePatientId" to patientId))
        }
    }

    override fun completeOnboarding(
        displayName: String,
        birthDate: String,
        photoUri: String,
        familyName: String,
        uiMode: String,
        localeCode: String,
        followDeviceLocale: Boolean,
        themeMode: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = userRepo.completeOnboarding(
                displayName = displayName,
                birthDate = birthDate,
                photoUri = photoUri,
                familyName = familyName,
                uiMode = uiMode,
                localeCode = localeCode,
                followDeviceLocale = followDeviceLocale,
                themeMode = themeMode
            )
            _isBusy.value = false
            res.onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun addPatientProfile(
        familySpaceId: String,
        fullName: String,
        birthDate: String,
        photoUri: String,
        uiMode: String
    ) {
        if (!com.careloop.shared.platform.PlusStore.requirePlus()) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = userRepo.createAdditionalPatientProfile(familySpaceId, fullName, birthDate, photoUri, uiMode)
            _isBusy.value = false
            res.onSuccess { newId -> selectPatientProfile(newId) }
                .onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun updateLanguagePreference(code: String, followDevice: Boolean) {
        viewModelScope.launch {
            prefsRepo.setLanguage(code, followDevice)
            val resolved = if (followDevice) LanguageRegistry.detectDeviceLanguage().code else LanguageRegistry.byCode(code).code
            val lang = LanguageRegistry.byCode(resolved)
            userRepo.updateUserPreferences(
                mapOf(
                    "locale" to lang.code,
                    "followDeviceLocale" to followDevice,
                    "currencyCode" to lang.defaultCurrencyCode
                )
            )
        }
    }

    override fun updateThemePreference(themeMode: String) {
        viewModelScope.launch {
            prefsRepo.setThemeMode(themeMode)
            userRepo.updateUserPreferences(mapOf("themeMode" to themeMode))
        }
    }

    override fun updateUiMode(uiMode: UiMode, activePatient: PatientProfile?) {
        viewModelScope.launch {
            userRepo.updateUserPreferences(mapOf("uiMode" to uiMode.value))
            if (activePatient != null && activePatient.ownerUid == currentUserId) {
                userRepo.updatePatientProfile(activePatient.id, mapOf("uiMode" to uiMode.value))
            }
        }
    }

    override fun updateChildPin(pin: String): Boolean {
        val manager = pinManager ?: return false
        val saved = manager.setPin(currentUserId, pin)
        _hasChildPin.value = manager.hasPin(currentUserId)
        return saved
    }

    override fun verifyChildPin(candidate: String): PinVerifyResult {
        val manager = pinManager ?: return PinVerifyResult.NotSet
        return manager.verifyPin(currentUserId, candidate)
    }

    override fun clearChildPin() {
        pinManager?.clearPin(currentUserId)
        _hasChildPin.value = pinManager?.hasPin(currentUserId) == true
    }

    override fun updateUnitsAndClock(use24Hour: Boolean, tempUnit: String, glucoseUnit: String, weightUnit: String) {
        viewModelScope.launch {
            userRepo.updateUserPreferences(
                mapOf(
                    "use24Hour" to use24Hour,
                    "tempUnit" to tempUnit,
                    "glucoseUnit" to glucoseUnit,
                    "weightUnit" to weightUnit
                )
            )
        }
    }

    override fun updateLockscreenPrivacy(context: Context, hideMedNames: Boolean) {
        NotificationPrivacyStore.setHideMedNames(
            context,
            currentUserId,
            hideMedNames
        )
        viewModelScope.launch {
            userRepo.updateUserPreferences(mapOf("hideMedNamesOnLockScreen" to hideMedNames))
                .onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun updateThresholdsAndGoals(
        patient: PatientProfile,
        waterGoalMl: Long,
        walkGoalMin: Long,
        bpSysMax: Long,
        bpDiaMax: Long,
        glucoseMaxMgDl: Long,
        spo2Min: Long,
        tempMaxC: Double
    ) {
        viewModelScope.launch {
            userRepo.updatePatientProfile(
                patient.id,
                mapOf(
                    "waterGoalMl" to waterGoalMl.coerceIn(250L, 6000L),
                    "walkGoalMin" to walkGoalMin.coerceIn(5L, 300L),
                    "bpSysMax" to bpSysMax.coerceIn(80L, 260L),
                    "bpDiaMax" to bpDiaMax.coerceIn(40L, 160L),
                    "glucoseMaxMgDl" to glucoseMaxMgDl.coerceIn(50L, 600L),
                    "spo2Min" to spo2Min.coerceIn(70L, 100L),
                    "tempMaxC" to tempMaxC.coerceIn(35.0, 43.0)
                )
            )
        }
    }

    override fun saveMedication(context: Context, patient: PatientProfile, med: Medication) {
        viewModelScope.launch {
            _isBusy.value = true
            val normalized = if (med.archived) med.copy(active = false) else med
            val res = healthRepo.saveMedication(patient, normalized)
            _isBusy.value = false
            res.onSuccess { medId ->
                if (patient.ownerUid == currentUserId) {
                    val savedMed = normalized.copy(id = medId)
                    if (!savedMed.active || savedMed.archived || !savedMed.reminderEnabled) {
                        NotificationScheduler.cancelMedicationReminders(context, medId)
                    } else {
                        NotificationScheduler.scheduleMedicationReminders(context, savedMed)
                    }
                }
            }.onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun archiveMedication(
        context: Context,
        patient: PatientProfile,
        med: Medication,
        archived: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            if (archived) {
                NotificationScheduler.cancelMedicationReminders(context, med.id)
            }
            val res = healthRepo.archiveMedication(patient.id, med.id, archived)
            _isBusy.value = false
            res.onSuccess {
                if (!archived && patient.ownerUid == currentUserId) {
                    NotificationScheduler.scheduleMedicationReminders(
                        context,
                        med.copy(archived = false, active = true)
                    )
                }
            }.onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun deleteMedication(context: Context, patientId: String, medId: String) {
        viewModelScope.launch {
            NotificationScheduler.cancelMedicationReminders(context, medId)
            healthRepo.deleteMedication(patientId, medId)
                .onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun recordDoseStatus(
        context: Context,
        patient: PatientProfile,
        med: Medication,
        timeStr: String,
        slotIndex: Int,
        newStatus: DoseStatus,
        existingLog: DoseLog?,
        strings: LocalizedStrings,
        snoozeMinutes: Int,
        targetDateKey: String?
    ) {
        viewModelScope.launch {
            val dateKey = targetDateKey?.takeIf { it.isNotBlank() }
                ?: existingLog?.dateKey?.takeIf { it.isNotBlank() }
                ?: RegionalFormatter.todayDateKey()
            val scheduledEpochMs = MedicationScheduleHelper.computeScheduledEpochMsOnDate(timeStr, dateKey)
            val snoozeUntil = if (newStatus == DoseStatus.SNOOZED) {
                System.currentTimeMillis() + snoozeMinutes * 60_000L
            } else null

            val lowTitle = "${med.name}: ${strings.get("stock_low_warning")}"
            val lowDetail = strings.get("stock_remaining", (med.stockQuantity - med.doseAmountPerIntake).coerceAtLeast(0).toInt())

            val res = healthRepo.recordDoseAction(
                patient = patient,
                med = med,
                dateKey = dateKey,
                scheduledTime = timeStr,
                scheduledEpochMs = scheduledEpochMs,
                newStatus = newStatus,
                existingLog = existingLog,
                snoozeUntilMs = snoozeUntil,
                lowStockAlertTitle = lowTitle,
                lowStockAlertDetail = lowDetail
            )
            res.onSuccess { outcome ->
                if (outcome.stockWasZero) {
                    _actionMessage.value = strings.get("stock_empty_intake_warning")
                }
                if (patient.ownerUid == currentUserId) {
                    when (newStatus) {
                        DoseStatus.TAKEN, DoseStatus.SKIPPED ->
                            NotificationScheduler.onDoseSlotConfirmed(context, med, timeStr, slotIndex)
                        DoseStatus.SNOOZED -> {
                            NotificationScheduler.cancelDoseSlotReminders(context, med.id, slotIndex)
                            NotificationScheduler.scheduleSnooze(
                                context, med.id, patient.id, med.name, med.dosage, timeStr, snoozeMinutes
                            )
                        }
                        else -> Unit
                    }
                }
            }.onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun checkAndEscalateOverdueDoses(
        patient: PatientProfile,
        meds: List<Medication>,
        logs: List<DoseLog>,
        strings: LocalizedStrings
    ) {
        if (patient.ownerUid != currentUserId || patient.caregiverUids.isEmpty()) return
        val now = System.currentTimeMillis()
        val candidateDateKeys = MedicationScheduleHelper.candidateDateKeysForOverdue(now)
        viewModelScope.launch {
            candidateDateKeys.forEach { dateKey ->
                val isoDow = MedicationScheduleHelper.isoDayOfWeekForDateKey(dateKey)
                meds.filter {
                    it.reminderEnabled && !it.archived && MedicationScheduleHelper.isMedicationScheduledOnDate(it, dateKey, isoDow)
                }.forEach { med ->
                    med.scheduledTimes.forEach { timeStr ->
                        val scheduledMs = MedicationScheduleHelper.computeScheduledEpochMsOnDate(timeStr, dateKey)
                        val escalationAtMs = scheduledMs + med.escalationMinutes * 60_000L
                        if (now >= escalationAtMs) {
                            val log = logs.firstOrNull {
                                it.medicationId == med.id && it.dateKey == dateKey && it.scheduledTime == timeStr
                            }
                            val status = DoseStatus.fromRaw(log?.status)
                            val snoozeExpired = status == DoseStatus.SNOOZED && (log?.snoozeUntilEpochMs ?: 0L) <= now
                            if (log == null || status == DoseStatus.UPCOMING || status == DoseStatus.NOT_CONFIRMED || snoozeExpired) {
                                if (log == null || status == DoseStatus.UPCOMING || snoozeExpired) {
                                    healthRepo.recordDoseAction(
                                        patient = patient,
                                        med = med,
                                        dateKey = dateKey,
                                        scheduledTime = timeStr,
                                        scheduledEpochMs = scheduledMs,
                                        newStatus = DoseStatus.NOT_CONFIRMED,
                                        existingLog = log
                                    )
                                }
                                if (med.notifyCaregiverOnMiss) {
                                    val alertId = "esc_${med.id}_${dateKey}_${timeStr.replace(":", "")}"
                                    healthRepo.createOrAcknowledgeEscalationAlert(
                                        patient = patient,
                                        alertId = alertId,
                                        referenceId = med.id,
                                        title = "${patient.fullName}: ${med.name} ($timeStr)",
                                        detail = strings.get("status_not_confirmed")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun adjustStock(
        patient: PatientProfile,
        med: Medication,
        newQuantity: Long,
        reason: String,
        updatedLots: List<MedicationLot>?
    ) {
        val perms = (uiState.value as? UiState.Success)?.data?.activePermissions ?: ActiveCarePermissions(isOwner = false, canManageStock = false)
        if (!perms.isOwner && !perms.canManageStock) return // yetki arayüzde gizli; ayrıca kurallar reddeder
        viewModelScope.launch {
            healthRepo.adjustMedicationStock(patient, med, newQuantity, reason, updatedLots)
                .onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun addVital(
        patient: PatientProfile,
        type: String,
        primary: Double,
        secondary: Double?,
        unit: String,
        source: String,
        note: String,
        thresholdExceeded: Boolean,
        strings: LocalizedStrings,
        measuredEpochMs: Long
    ) {
        viewModelScope.launch {
            healthRepo.addVitalMeasurement(
                patient = patient,
                type = type,
                primaryValue = primary,
                secondaryValue = secondary,
                unit = unit,
                source = source,
                note = note,
                thresholdExceeded = thresholdExceeded,
                alertTitle = if (thresholdExceeded) "${patient.fullName}: ${strings.get("threshold_exceeded_title")}" else "",
                alertDetail = if (thresholdExceeded) strings.get("threshold_exceeded_body") else "",
                measuredEpochMs = measuredEpochMs
            ).onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun updateVital(patient: PatientProfile, vital: VitalMeasurement) {
        viewModelScope.launch {
            healthRepo.updateVitalMeasurement(patient, vital)
                .onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun deleteVital(patientId: String, vitalId: String) {
        viewModelScope.launch {
            healthRepo.deleteVitalMeasurement(patientId, vitalId)
                .onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun saveSymptomMoodLog(patient: PatientProfile, log: SymptomMoodLog) {
        viewModelScope.launch {
            healthRepo.saveSymptomMoodLog(patient, log)
                .onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun deleteSymptomMoodLog(patientId: String, logId: String) {
        viewModelScope.launch {
            healthRepo.deleteSymptomMoodLog(patientId, logId)
                .onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun updateRoutine(
        patient: PatientProfile,
        waterMl: Long,
        walkMinutes: Long,
        activityDone: Boolean,
        activityNote: String,
        existingLog: DailyRoutineLog?
    ) {
        viewModelScope.launch {
            healthRepo.upsertDailyRoutine(
                patient = patient,
                dateKey = RegionalFormatter.todayDateKey(),
                waterMl = waterMl,
                walkMinutes = walkMinutes,
                activityDone = activityDone,
                activityNote = activityNote,
                existingLog = existingLog
            ).onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun saveAppointment(context: Context, patient: PatientProfile, appt: Appointment) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = healthRepo.saveAppointment(patient, appt)
            _isBusy.value = false
            res.onSuccess { apptId ->
                if (patient.ownerUid == currentUserId) {
                    NotificationScheduler.scheduleAppointmentReminders(context, appt.copy(id = apptId))
                }
            }.onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun deleteAppointment(context: Context, patientId: String, apptId: String) {
        viewModelScope.launch {
            NotificationScheduler.cancelAppointmentReminders(context, apptId)
            healthRepo.deleteAppointment(patientId, apptId)
                .onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun saveEmergencyCard(patient: PatientProfile, card: EmergencyCard, exists: Boolean) {
        viewModelScope.launch {
            healthRepo.saveEmergencyCard(patient, card, exists)
                .onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun createInvite(
        patient: PatientProfile,
        inviterName: String,
        targetEmail: String,
        relationLabel: String,
        permissions: CaregiverPermissionSet,
        onCreated: (String) -> Unit
    ) {
        if (!com.careloop.shared.platform.PlusStore.requirePlus()) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = userRepo.createInvitation(
                patient, inviterName, targetEmail, relationLabel, permissions
            )
            _isBusy.value = false
            res.onSuccess(onCreated)
                .onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun revokeInvitation(inviteId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = userRepo.revokeInvitation(inviteId)
            _isBusy.value = false
            res.onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun acceptInviteCode(
        code: String,
        acceptorName: String,
        acceptorEmail: String,
        onSuccess: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = userRepo.acceptInvitationByCode(code, acceptorName, acceptorEmail)
            _isBusy.value = false
            res.onSuccess(onSuccess)
                .onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun updateCaregiverPermissions(
        linkId: String,
        permissions: CaregiverPermissionSet
    ) {
        viewModelScope.launch {
            userRepo.updateCaregiverPermissions(linkId, permissions)
                .onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun revokeCaregiver(link: CaregiverLink, patient: PatientProfile) {
        viewModelScope.launch {
            userRepo.revokeCaregiverAccess(link, patient)
                .onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun acknowledgeAlert(patientId: String, alertId: String) {
        viewModelScope.launch {
            healthRepo.acknowledgeAlert(patientId, alertId)
                .onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    override fun buildExportJson(state: CareLoopDashboardState): String =
        CareLoopExportBuilder.buildJson(state = state, isGuestMode = false)

    override fun deleteAccountData(onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = userRepo.deleteAccountData()
            _isBusy.value = false
            res.onSuccess {
                pinManager?.clearPin(currentUserId)
                _hasChildPin.value = false
                onDeleted()
            }.onFailure { _actionMessage.value = it.localizedMessage }
        }
    }

    private fun computeTodayEpochMs(hhMm: String): Long {
        val parts = hhMm.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 9
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private data class CoreBundle(
        val account: UserAccount? = null,
        val families: List<FamilySpace> = emptyList(),
        val profiles: List<PatientProfile> = emptyList(),
        val ownerLinks: List<CaregiverLink> = emptyList(),
        val caregiverLinks: List<CaregiverLink> = emptyList(),
        val sentInvitations: List<Invitation> = emptyList(),
        val activePatient: PatientProfile? = null
    )

    private data class ExtraPatientBundle(
        val symptomLogs: List<SymptomMoodLog> = emptyList(),
        val routineLogs: List<DailyRoutineLog> = emptyList(),
        val emergencyCard: EmergencyCard? = null,
        val alerts: List<CaregiverAlert> = emptyList(),
        val hasPendingSync: Boolean = false
    )

    private data class PatientHealthBundle(
        val medications: List<Medication> = emptyList(),
        val doseLogs: List<DoseLog> = emptyList(),
        val stockHistory: List<StockHistoryEntry> = emptyList(),
        val vitals: List<VitalMeasurement> = emptyList(),
        val appointments: List<Appointment> = emptyList(),
        val symptomLogs: List<SymptomMoodLog> = emptyList(),
        val routineLogs: List<DailyRoutineLog> = emptyList(),
        val emergencyCard: EmergencyCard? = null,
        val alerts: List<CaregiverAlert> = emptyList(),
        val activityLog: List<ActivityLogEntry> = emptyList(),
        val hasPendingSync: Boolean = false
    )
}
