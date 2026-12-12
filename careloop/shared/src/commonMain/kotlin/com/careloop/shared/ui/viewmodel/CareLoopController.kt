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
import kotlinx.coroutines.flow.StateFlow

interface CareLoopController {
    val isGuestMode: Boolean
    val uiState: StateFlow<UiState<CareLoopDashboardState>>
    val isBusy: StateFlow<Boolean>
    val actionMessage: StateFlow<String?>
    val hasChildPin: StateFlow<Boolean>

    fun clearMessage()
    fun selectPatientProfile(patientId: String)

    fun completeOnboarding(
        displayName: String,
        birthDate: String,
        photoUri: String,
        familyName: String,
        uiMode: String,
        localeCode: String,
        followDeviceLocale: Boolean,
        themeMode: String
    )

    fun addPatientProfile(
        familySpaceId: String,
        fullName: String,
        birthDate: String,
        photoUri: String,
        uiMode: String
    )

    fun updateLanguagePreference(code: String, followDevice: Boolean)
    fun updateThemePreference(themeMode: String)
    fun updateUiMode(uiMode: UiMode, activePatient: PatientProfile?)
    fun updateChildPin(pin: String): Boolean
    fun verifyChildPin(candidate: String): PinVerifyResult
    fun clearChildPin()
    fun updateUnitsAndClock(use24Hour: Boolean, tempUnit: String, glucoseUnit: String, weightUnit: String = "kg")
    fun updateLockscreenPrivacy(context: Context, hideMedNames: Boolean)

    fun updateThresholdsAndGoals(
        patient: PatientProfile,
        waterGoalMl: Long,
        walkGoalMin: Long,
        bpSysMax: Long,
        bpDiaMax: Long,
        glucoseMaxMgDl: Long,
        spo2Min: Long,
        tempMaxC: Double
    )

    fun saveMedication(context: Context, patient: PatientProfile, med: Medication)
    fun archiveMedication(context: Context, patient: PatientProfile, med: Medication, archived: Boolean)
    fun deleteMedication(context: Context, patientId: String, medId: String)

    fun recordDoseStatus(
        context: Context,
        patient: PatientProfile,
        med: Medication,
        timeStr: String,
        slotIndex: Int,
        newStatus: DoseStatus,
        existingLog: DoseLog?,
        strings: LocalizedStrings,
        snoozeMinutes: Int = 15,
        targetDateKey: String? = null
    )

    fun checkAndEscalateOverdueDoses(
        patient: PatientProfile,
        meds: List<Medication>,
        logs: List<DoseLog>,
        strings: LocalizedStrings
    )

    fun adjustStock(
        patient: PatientProfile,
        med: Medication,
        newQuantity: Long,
        reason: String,
        updatedLots: List<MedicationLot>? = null
    )

    fun addVital(
        patient: PatientProfile,
        type: String,
        primary: Double,
        secondary: Double?,
        unit: String,
        source: String,
        note: String,
        thresholdExceeded: Boolean,
        strings: LocalizedStrings,
        measuredEpochMs: Long = System.currentTimeMillis()
    )

    fun updateVital(patient: PatientProfile, vital: VitalMeasurement)
    fun deleteVital(patientId: String, vitalId: String)

    fun saveSymptomMoodLog(patient: PatientProfile, log: SymptomMoodLog)
    fun deleteSymptomMoodLog(patientId: String, logId: String)

    fun updateRoutine(
        patient: PatientProfile,
        waterMl: Long,
        walkMinutes: Long,
        activityDone: Boolean,
        activityNote: String,
        existingLog: DailyRoutineLog?
    )

    fun saveAppointment(context: Context, patient: PatientProfile, appt: Appointment)
    fun deleteAppointment(context: Context, patientId: String, apptId: String)
    fun saveEmergencyCard(patient: PatientProfile, card: EmergencyCard, exists: Boolean)

    fun createInvite(
        patient: PatientProfile,
        inviterName: String,
        targetEmail: String,
        relationLabel: String,
        permissions: CaregiverPermissionSet,
        onCreated: (String) -> Unit
    )

    fun revokeInvitation(inviteId: String)

    fun acceptInviteCode(
        code: String,
        acceptorName: String,
        acceptorEmail: String,
        onSuccess: (String) -> Unit
    )

    fun updateCaregiverPermissions(
        linkId: String,
        permissions: CaregiverPermissionSet
    )

    fun revokeCaregiver(link: CaregiverLink, patient: PatientProfile)
    fun acknowledgeAlert(patientId: String, alertId: String)
    fun buildExportJson(state: CareLoopDashboardState): String
    fun deleteAccountData(onDeleted: () -> Unit)
}
