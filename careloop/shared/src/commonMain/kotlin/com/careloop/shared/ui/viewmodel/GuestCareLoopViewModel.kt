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
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Device-local in-memory session controller for Guest Mode testing.
 * Keeps data strictly local without calling Firebase Auth or Firestore.
 */
class GuestCareLoopViewModel(
    private val prefsRepo: AuthPreferencesRepository,
    private val guestCloudNoticeProvider: () -> String,
    private val pinManager: ChildPinSecurityManager? = null
) : ViewModel(), CareLoopController {

    companion object {
        const val GUEST_UID = "local_guest_user"
    }

    override val isGuestMode: Boolean = true

    private val initialAccount = UserAccount(
        id = GUEST_UID,
        userId = GUEST_UID,
        displayName = "Guest",
        onboardingCompleted = false
    )

    private val _dashboard = MutableStateFlow(CareLoopDashboardState(userAccount = initialAccount))
    private val _uiState = MutableStateFlow<UiState<CareLoopDashboardState>>(UiState.Success(_dashboard.value))
    override val uiState: StateFlow<UiState<CareLoopDashboardState>> = _uiState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    override val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    override val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _hasChildPin = MutableStateFlow(pinManager?.hasPin(GUEST_UID) == true)
    override val hasChildPin: StateFlow<Boolean> = _hasChildPin.asStateFlow()

    private val allMeds = mutableListOf<Medication>()
    private val allLogs = mutableListOf<DoseLog>()
    private val allStock = mutableListOf<StockHistoryEntry>()
    private val allVitals = mutableListOf<VitalMeasurement>()
    private val allAppts = mutableListOf<Appointment>()
    private val allSymptoms = mutableListOf<SymptomMoodLog>()
    private val allRoutines = mutableListOf<DailyRoutineLog>()
    private val allCards = mutableMapOf<String, EmergencyCard>()
    private val allAlerts = mutableListOf<CaregiverAlert>()

    private fun publish() {
        _dashboard.update { cur ->
            val pid = cur.activePatient?.id ?: ""
            cur.copy(
                medications = allMeds.filter { it.patientId == pid },
                doseLogs = allLogs.filter { it.patientId == pid },
                stockHistory = allStock.filter { it.patientId == pid },
                vitals = allVitals.filter { it.patientId == pid },
                appointments = allAppts.filter { it.patientId == pid },
                symptomLogs = allSymptoms.filter { it.patientId == pid },
                routineLogs = allRoutines.filter { it.patientId == pid },
                emergencyCard = allCards[pid],
                caregiverAlerts = allAlerts.filter { it.patientId == pid }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            )
        }
        _uiState.value = UiState.Success(_dashboard.value)
    }

    override fun clearMessage() {
        _actionMessage.value = null
    }

    override fun selectPatientProfile(patientId: String) {
        _dashboard.update { cur ->
            val target = cur.patientProfiles.firstOrNull { it.id == patientId } ?: cur.activePatient
            cur.copy(
                userAccount = cur.userAccount?.copy(activePatientId = patientId),
                activePatient = target
            )
        }
        publish()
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
        val lang = LanguageRegistry.byCode(localeCode)
        val famId = "guest_fam_1"
        val patId = "guest_pat_${UUID.randomUUID().toString().take(6)}"
        val safeName = displayName.trim().ifBlank { "Guest" }.take(80)
        val family = FamilySpace(
            id = famId,
            ownerUid = GUEST_UID,
            name = familyName.trim().ifBlank { "My Family Space" }.take(80),
            memberUids = listOf(GUEST_UID)
        )
        val patient = PatientProfile(
            id = patId,
            ownerUid = GUEST_UID,
            familySpaceId = famId,
            fullName = safeName,
            birthDate = birthDate.trim(),
            photoUri = photoUri.trim(),
            uiMode = uiMode,
            authorizedUids = listOf(GUEST_UID)
        )
        val account = UserAccount(
            id = GUEST_UID,
            userId = GUEST_UID,
            displayName = safeName,
            photoUrl = photoUri.trim(),
            birthDate = birthDate.trim(),
            locale = lang.code,
            followDeviceLocale = followDeviceLocale,
            themeMode = themeMode,
            uiMode = uiMode,
            use24Hour = lang.defaultUse24Hour,
            tempUnit = lang.defaultTempUnit,
            glucoseUnit = lang.defaultGlucoseUnit,
            currencyCode = lang.defaultCurrencyCode,
            timezone = TimeZone.getDefault().id,
            subscriptionTier = "free",
            isPremium = false,
            subscriptionStatus = "free",
            activePatientId = patId,
            onboardingCompleted = true
        )
        _dashboard.value = CareLoopDashboardState(
            userAccount = account,
            familySpaces = listOf(family),
            patientProfiles = listOf(patient),
            activePatient = patient,
            activePermissions = ActiveCarePermissions(isOwner = true)
        )
        publish()
    }

    override fun addPatientProfile(
        familySpaceId: String,
        fullName: String,
        birthDate: String,
        photoUri: String,
        uiMode: String
    ) {
        if (!com.careloop.shared.platform.PlusStore.requirePlus()) return
        val patId = "guest_pat_${UUID.randomUUID().toString().take(6)}"
        val patient = PatientProfile(
            id = patId,
            ownerUid = GUEST_UID,
            familySpaceId = familySpaceId,
            fullName = fullName.trim().ifBlank { "Family Member" }.take(80),
            birthDate = birthDate.trim(),
            photoUri = photoUri.trim(),
            uiMode = uiMode,
            authorizedUids = listOf(GUEST_UID)
        )
        _dashboard.update { cur ->
            cur.copy(
                patientProfiles = cur.patientProfiles + patient,
                activePatient = patient,
                userAccount = cur.userAccount?.copy(activePatientId = patId)
            )
        }
        publish()
    }

    override fun updateLanguagePreference(code: String, followDevice: Boolean) {
        viewModelScope.launch { prefsRepo.setLanguage(code, followDevice) }
        val resolved = if (followDevice) LanguageRegistry.detectDeviceLanguage().code else LanguageRegistry.byCode(code).code
        val lang = LanguageRegistry.byCode(resolved)
        _dashboard.update { cur ->
            cur.copy(
                userAccount = cur.userAccount?.copy(
                    locale = lang.code,
                    followDeviceLocale = followDevice,
                    currencyCode = lang.defaultCurrencyCode
                )
            )
        }
        publish()
    }

    override fun updateThemePreference(themeMode: String) {
        viewModelScope.launch { prefsRepo.setThemeMode(themeMode) }
        _dashboard.update { cur -> cur.copy(userAccount = cur.userAccount?.copy(themeMode = themeMode)) }
        publish()
    }

    override fun updateUiMode(uiMode: UiMode, activePatient: PatientProfile?) {
        _dashboard.update { cur ->
            val updatedProfiles = cur.patientProfiles.map {
                if (activePatient != null && it.id == activePatient.id) it.copy(uiMode = uiMode.value) else it
            }
            cur.copy(
                userAccount = cur.userAccount?.copy(uiMode = uiMode.value),
                patientProfiles = updatedProfiles,
                activePatient = updatedProfiles.firstOrNull { it.id == cur.activePatient?.id } ?: cur.activePatient
            )
        }
        publish()
    }

    override fun updateChildPin(pin: String): Boolean {
        val manager = pinManager ?: return false
        val saved = manager.setPin(GUEST_UID, pin)
        _hasChildPin.value = manager.hasPin(GUEST_UID)
        return saved
    }

    override fun verifyChildPin(candidate: String): PinVerifyResult {
        val manager = pinManager ?: return PinVerifyResult.NotSet
        return manager.verifyPin(GUEST_UID, candidate)
    }

    override fun clearChildPin() {
        pinManager?.clearPin(GUEST_UID)
        _hasChildPin.value = pinManager?.hasPin(GUEST_UID) == true
    }

    override fun updateUnitsAndClock(use24Hour: Boolean, tempUnit: String, glucoseUnit: String, weightUnit: String) {
        _dashboard.update { cur ->
            cur.copy(
                userAccount = cur.userAccount?.copy(
                    use24Hour = use24Hour,
                    tempUnit = tempUnit,
                    glucoseUnit = glucoseUnit,
                    weightUnit = weightUnit
                )
            )
        }
        publish()
    }

    override fun updateLockscreenPrivacy(context: Context, hideMedNames: Boolean) {
        NotificationPrivacyStore.setHideMedNames(
            context,
            GUEST_UID,
            hideMedNames
        )
        _dashboard.update { cur ->
            cur.copy(
                userAccount = cur.userAccount?.copy(hideMedNamesOnLockScreen = hideMedNames)
            )
        }
        publish()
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
        _dashboard.update { cur ->
            val updated = cur.patientProfiles.map {
                if (it.id == patient.id) {
                    it.copy(
                        waterGoalMl = waterGoalMl.coerceIn(250L, 6000L),
                        walkGoalMin = walkGoalMin.coerceIn(5L, 300L),
                        bpSysMax = bpSysMax.coerceIn(80L, 260L),
                        bpDiaMax = bpDiaMax.coerceIn(40L, 160L),
                        glucoseMaxMgDl = glucoseMaxMgDl.coerceIn(50L, 600L),
                        spo2Min = spo2Min.coerceIn(70L, 100L),
                        tempMaxC = tempMaxC.coerceIn(35.0, 43.0)
                    )
                } else it
            }
            cur.copy(
                patientProfiles = updated,
                activePatient = updated.firstOrNull { it.id == patient.id } ?: cur.activePatient
            )
        }
        publish()
    }

    override fun saveMedication(context: Context, patient: PatientProfile, med: Medication) {
        val isCreate = med.id.isBlank()
        val medId = if (isCreate) "gmed_${UUID.randomUUID().toString().take(8)}" else med.id
        val normalized = if (med.archived) med.copy(active = false) else med
        val saved = normalized.copy(id = medId, patientId = patient.id, ownerUid = GUEST_UID, authorizedUids = listOf(GUEST_UID))
        allMeds.removeAll { it.id == medId }
        allMeds.add(saved)
        if (isCreate) {
            allStock.add(
                StockHistoryEntry(
                    id = "gstk_${UUID.randomUUID().toString().take(8)}",
                    patientId = patient.id,
                    medicationId = medId,
                    medicationName = saved.name,
                    ownerUid = GUEST_UID,
                    delta = saved.stockQuantity,
                    previousQuantity = 0L,
                    newQuantity = saved.stockQuantity,
                    reason = "initial",
                    createdAt = Timestamp.now()
                )
            )
        }
        runCatching {
            if (!saved.active || saved.archived || !saved.reminderEnabled) {
                NotificationScheduler.cancelMedicationReminders(context, medId)
            } else {
                NotificationScheduler.scheduleMedicationReminders(context, saved)
            }
        }
        publish()
    }

    override fun archiveMedication(
        context: Context,
        patient: PatientProfile,
        med: Medication,
        archived: Boolean
    ) {
        if (archived) {
            runCatching { NotificationScheduler.cancelMedicationReminders(context, med.id) }
        }
        val updated = med.copy(
            archived = archived,
            active = !archived,
            archivedAtEpochMs = if (archived) System.currentTimeMillis() else 0L
        )
        allMeds.removeAll { it.id == med.id && it.patientId == patient.id }
        allMeds.add(updated)
        if (!archived) {
            runCatching { NotificationScheduler.scheduleMedicationReminders(context, updated) }
        }
        publish()
    }

    override fun deleteMedication(context: Context, patientId: String, medId: String) {
        runCatching { NotificationScheduler.cancelMedicationReminders(context, medId) }
        allMeds.removeAll { it.id == medId && it.patientId == patientId }
        publish()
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
        val dateKey = targetDateKey?.takeIf { it.isNotBlank() }
            ?: existingLog?.dateKey?.takeIf { it.isNotBlank() }
            ?: RegionalFormatter.todayDateKey()
        val logId = existingLog?.id?.takeIf { it.isNotBlank() }
            ?: "${med.id}_${dateKey}_${timeStr.replace(":", "")}"
        val existingInMem = allLogs.firstOrNull { it.id == logId }
        val prevStatus = (existingInMem ?: existingLog)?.let { DoseStatus.fromRaw(it.status) }
        val snoozeUntil = if (newStatus == DoseStatus.SNOOZED) System.currentTimeMillis() + snoozeMinutes * 60_000L else 0L

        allLogs.removeAll { it.id == logId }
        allLogs.add(
            DoseLog(
                id = logId,
                patientId = patient.id,
                medicationId = med.id,
                medicationName = med.name,
                dosage = med.dosage,
                ownerUid = GUEST_UID,
                dateKey = dateKey,
                scheduledTime = timeStr,
                scheduledEpochMs = computeTodayEpochMs(timeStr),
                status = newStatus.value,
                snoozeUntilEpochMs = snoozeUntil,
                actorUid = GUEST_UID
            )
        )

        val currentMed = allMeds.firstOrNull { it.id == med.id }
        if (currentMed != null) {
            if (newStatus == DoseStatus.TAKEN && prevStatus != DoseStatus.TAKEN && currentMed.stockQuantity <= 0L) {
                _actionMessage.value = strings.get("stock_empty_intake_warning")
            }
            val transition = MedicationStockMath.computeDoseStockTransition(
                previousStatus = prevStatus,
                newStatus = newStatus,
                currentStock = currentMed.stockQuantity,
                doseAmountPerIntake = currentMed.doseAmountPerIntake
            )
            if (transition.delta != 0L && transition.reason != null) {
                val updatedLots = MedicationStockMath.applyFefoDelta(
                    lots = MedicationStockMath.effectiveLots(currentMed),
                    delta = transition.delta,
                    fallbackExpiry = currentMed.expiryDate,
                    fallbackBatch = currentMed.batchNumber
                )
                val summary = MedicationStockMath.summarizeLots(updatedLots)
                allMeds.removeAll { it.id == currentMed.id }
                allMeds.add(
                    currentMed.copy(
                        stockQuantity = transition.newQuantity,
                        lots = updatedLots,
                        expiryDate = summary.nearestExpiryDate.ifBlank { currentMed.expiryDate },
                        batchNumber = summary.nearestBatchNumber.ifBlank { currentMed.batchNumber }
                    )
                )
                allStock.add(
                    StockHistoryEntry(
                        id = "gstk_${UUID.randomUUID().toString().take(8)}",
                        patientId = patient.id,
                        medicationId = currentMed.id,
                        medicationName = currentMed.name,
                        delta = transition.delta,
                        previousQuantity = transition.previousQuantity,
                        newQuantity = transition.newQuantity,
                        reason = transition.reason,
                        opId = "gdose_${currentMed.id}_${dateKey}",
                        createdAt = Timestamp.now()
                    )
                )
            }
        }

        if (newStatus == DoseStatus.TAKEN || newStatus == DoseStatus.SKIPPED) {
            val escId = "esc_${med.id}_${dateKey}_${timeStr.replace(":", "")}"
            val idx = allAlerts.indexOfFirst { it.id == escId && it.patientId == patient.id }
            if (idx >= 0) {
                allAlerts[idx] = allAlerts[idx].copy(acknowledged = true)
            }
        }

        when (newStatus) {
            DoseStatus.TAKEN, DoseStatus.SKIPPED ->
                runCatching { NotificationScheduler.onDoseSlotConfirmed(context, med, timeStr, slotIndex) }
            DoseStatus.SNOOZED -> {
                runCatching {
                    NotificationScheduler.cancelDoseSlotReminders(context, med.id, slotIndex)
                    NotificationScheduler.scheduleSnooze(context, med.id, patient.id, med.name, med.dosage, timeStr, snoozeMinutes)
                }
            }
            else -> Unit
        }
        publish()
    }

    override fun checkAndEscalateOverdueDoses(
        patient: PatientProfile,
        meds: List<Medication>,
        logs: List<DoseLog>,
        strings: LocalizedStrings
    ) {
        // Local single-device guest mode has no remote caregivers; check for UI-only unconfirmed state if past schedule
        val now = System.currentTimeMillis()
        val candidateDateKeys = MedicationScheduleHelper.candidateDateKeysForOverdue(now)
        var changed = false
        candidateDateKeys.forEach { dateKey ->
            val isoDow = MedicationScheduleHelper.isoDayOfWeekForDateKey(dateKey)
            meds.filter { MedicationScheduleHelper.isMedicationScheduledOnDate(it, dateKey, isoDow) }.forEach { med ->
                med.scheduledTimes.forEach { timeStr ->
                    val scheduledMs = MedicationScheduleHelper.computeScheduledEpochMsOnDate(timeStr, dateKey)
                    val escalateMs = scheduledMs + med.escalationMinutes * 60_000L
                    if (now >= escalateMs) {
                        val existing = allLogs.firstOrNull {
                            it.patientId == patient.id && it.medicationId == med.id && it.dateKey == dateKey && it.scheduledTime == timeStr
                        }
                        val status = DoseStatus.fromRaw(existing?.status)
                        val snoozeExpired = status == DoseStatus.SNOOZED && (existing?.snoozeUntilEpochMs ?: 0L) <= now
                        if (existing == null || status == DoseStatus.UPCOMING || snoozeExpired) {
                            val id = existing?.id ?: "${med.id}_${dateKey}_${timeStr.replace(":", "")}"
                            allLogs.removeAll { it.id == id }
                            allLogs.add(
                                DoseLog(
                                    id = id,
                                    patientId = patient.id,
                                    medicationId = med.id,
                                    medicationName = med.name,
                                    dosage = med.dosage,
                                    dateKey = dateKey,
                                    scheduledTime = timeStr,
                                    scheduledEpochMs = scheduledMs,
                                    status = DoseStatus.NOT_CONFIRMED.value
                                )
                            )
                            changed = true
                        }
                    }
                }
            }
        }
        if (changed) publish()
    }

    override fun adjustStock(
        patient: PatientProfile,
        med: Medication,
        newQuantity: Long,
        reason: String,
        updatedLots: List<MedicationLot>?
    ) {
        val targetLots = updatedLots ?: MedicationStockMath.applyFefoDelta(
            lots = MedicationStockMath.effectiveLots(med),
            delta = newQuantity.coerceIn(0L, 10000L) - med.stockQuantity,
            fallbackExpiry = med.expiryDate,
            fallbackBatch = med.batchNumber
        )
        val summary = MedicationStockMath.summarizeLots(targetLots)
        val safeNew = if (updatedLots != null) summary.totalQuantity.coerceIn(0L, 10000L) else newQuantity.coerceIn(0L, 10000L)
        val delta = safeNew - med.stockQuantity
        allMeds.removeAll { it.id == med.id }
        allMeds.add(
            med.copy(
                stockQuantity = safeNew,
                lots = targetLots,
                expiryDate = summary.nearestExpiryDate.ifBlank { med.expiryDate },
                batchNumber = summary.nearestBatchNumber.ifBlank { med.batchNumber }
            )
        )
        allStock.add(
            StockHistoryEntry(
                id = "gstk_${UUID.randomUUID().toString().take(8)}",
                patientId = patient.id,
                medicationId = med.id,
                medicationName = med.name,
                delta = delta,
                previousQuantity = med.stockQuantity,
                newQuantity = safeNew,
                reason = reason,
                opId = "gadj_${med.id}_${reason}",
                createdAt = Timestamp.now()
            )
        )
        publish()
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
        val vitId = "gvit_${UUID.randomUUID().toString().take(8)}"
        allVitals.add(
            VitalMeasurement(
                id = vitId,
                patientId = patient.id,
                ownerUid = GUEST_UID,
                type = type,
                primaryValue = primary,
                secondaryValue = secondary,
                unit = unit,
                source = source.ifBlank { "Manual" },
                note = note,
                thresholdExceeded = thresholdExceeded,
                measuredEpochMs = measuredEpochMs.coerceAtLeast(1L),
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        )
        if (thresholdExceeded) {
            allAlerts.add(
                CaregiverAlert(
                    id = "galert_$vitId",
                    patientId = patient.id,
                    patientName = patient.fullName,
                    alertType = "threshold_notice",
                    referenceId = vitId,
                    title = "${patient.fullName}: ${strings.get("threshold_exceeded_title")}",
                    detail = strings.get("threshold_exceeded_body"),
                    createdAt = Timestamp.now()
                )
            )
        }
        publish()
    }

    override fun updateVital(patient: PatientProfile, vital: VitalMeasurement) {
        allVitals.removeAll { it.id == vital.id && it.patientId == patient.id }
        allVitals.add(vital.copy(updatedAt = Timestamp.now()))
        publish()
    }

    override fun deleteVital(patientId: String, vitalId: String) {
        allVitals.removeAll { it.id == vitalId && it.patientId == patientId }
        publish()
    }

    override fun saveSymptomMoodLog(patient: PatientProfile, log: SymptomMoodLog) {
        val id = log.id.ifBlank { "gsym_${UUID.randomUUID().toString().take(8)}" }
        val saved = log.copy(
            id = id,
            patientId = patient.id,
            ownerUid = GUEST_UID,
            authorizedUids = listOf(GUEST_UID),
            actorUid = GUEST_UID,
            updatedAt = Timestamp.now()
        )
        allSymptoms.removeAll { it.id == id && it.patientId == patient.id }
        allSymptoms.add(saved)
        publish()
    }

    override fun deleteSymptomMoodLog(patientId: String, logId: String) {
        allSymptoms.removeAll { it.id == logId && it.patientId == patientId }
        publish()
    }

    override fun updateRoutine(
        patient: PatientProfile,
        waterMl: Long,
        walkMinutes: Long,
        activityDone: Boolean,
        activityNote: String,
        existingLog: DailyRoutineLog?
    ) {
        val dateKey = RegionalFormatter.todayDateKey()
        val id = existingLog?.id?.takeIf { it.isNotBlank() } ?: "grt_$dateKey"
        allRoutines.removeAll { it.id == id && it.patientId == patient.id }
        allRoutines.add(
            DailyRoutineLog(
                id = id,
                patientId = patient.id,
                dateKey = dateKey,
                waterMl = waterMl.coerceIn(0L, 15000L),
                walkMinutes = walkMinutes.coerceIn(0L, 1440L),
                activityDone = activityDone,
                activityNote = activityNote
            )
        )
        publish()
    }

    override fun saveAppointment(context: Context, patient: PatientProfile, appt: Appointment) {
        val id = appt.id.ifBlank { "gapt_${UUID.randomUUID().toString().take(8)}" }
        val saved = appt.copy(id = id, patientId = patient.id, ownerUid = GUEST_UID)
        allAppts.removeAll { it.id == id }
        allAppts.add(saved)
        runCatching { NotificationScheduler.scheduleAppointmentReminders(context, saved) }
        publish()
    }

    override fun deleteAppointment(context: Context, patientId: String, apptId: String) {
        runCatching { NotificationScheduler.cancelAppointmentReminders(context, apptId) }
        allAppts.removeAll { it.id == apptId && it.patientId == patientId }
        publish()
    }

    override fun saveEmergencyCard(patient: PatientProfile, card: EmergencyCard, exists: Boolean) {
        allCards[patient.id] = card.copy(id = "primary", patientId = patient.id, ownerUid = GUEST_UID)
        publish()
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
        _actionMessage.value = guestCloudNoticeProvider()
    }

    override fun revokeInvitation(inviteId: String) {
        _actionMessage.value = guestCloudNoticeProvider()
    }

    override fun acceptInviteCode(
        code: String,
        acceptorName: String,
        acceptorEmail: String,
        onSuccess: (String) -> Unit
    ) {
        _actionMessage.value = guestCloudNoticeProvider()
    }

    override fun updateCaregiverPermissions(
        linkId: String,
        permissions: CaregiverPermissionSet
    ) {
        _actionMessage.value = guestCloudNoticeProvider()
    }

    override fun revokeCaregiver(link: CaregiverLink, patient: PatientProfile) {
        _actionMessage.value = guestCloudNoticeProvider()
    }

    override fun acknowledgeAlert(patientId: String, alertId: String) {
        val idx = allAlerts.indexOfFirst { it.id == alertId && it.patientId == patientId }
        if (idx >= 0) {
            allAlerts[idx] = allAlerts[idx].copy(acknowledged = true)
            publish()
        }
    }

    override fun buildExportJson(state: CareLoopDashboardState): String =
        CareLoopExportBuilder.buildJson(state = state, isGuestMode = true)

    override fun deleteAccountData(onDeleted: () -> Unit) {
        allMeds.clear()
        allLogs.clear()
        allStock.clear()
        allVitals.clear()
        allAppts.clear()
        allSymptoms.clear()
        allRoutines.clear()
        allCards.clear()
        allAlerts.clear()
        pinManager?.clearPin(GUEST_UID)
        _hasChildPin.value = false
        _dashboard.value = CareLoopDashboardState(userAccount = initialAccount)
        publish()
        onDeleted()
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
}
