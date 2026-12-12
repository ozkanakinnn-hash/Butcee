// PORT-MANUAL
package com.careloop.shared.ui.screens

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
import com.careloop.shared.ui.components.*
import com.careloop.shared.ui.theme.*
import com.careloop.shared.ui.viewmodel.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun TodayScreen(
    state: CareLoopDashboardState,
    uiMode: UiMode,
    use24Hour: Boolean,
    tempUnit: String,
    currentUid: String,
    onSelectPatient: (String) -> Unit,
    onOpenReminderFocus: (Medication, String, Int, DoseLog?) -> Unit,
    onRecordDoseStatus: (Medication, String, Int, DoseStatus, DoseLog?, Int) -> Unit,
    onCheckOverdueEscalations: () -> Unit,
    onUpdateRoutine: (waterMl: Long, walkMin: Long) -> Unit,
    onUpdateGoals: (waterGoal: Long, walkGoal: Long) -> Unit,
    onNavigateToHealth: () -> Unit,
    onNavigateToAppointments: () -> Unit = onNavigateToHealth,
    onNavigateToMedications: () -> Unit = {},
    onNavigateToFamily: () -> Unit,
    onOpenEmergencyCard: () -> Unit,
    onOpenAddMedication: () -> Unit,
    onOpenAiAssistant: () -> Unit = {}
) {
    val strings = LocalStrings.current
    val patient = state.activePatient ?: return
    val perms = state.activePermissions
    val btnHeight = SoftCareMetrics.buttonMinHeight(uiMode)

    val context = LocalContext.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    // iOS: saat/saat dilimi değişimi 30 sn'lik yenilemeyle yakalanır.
    val todayKey = MedicationScheduleHelper.dateKeyForEpochMs(nowMs)
    val todayIsoDow = MedicationScheduleHelper.isoDayOfWeek(nowMs)

    var selectedDateKey by rememberSaveable(todayKey) { mutableStateOf(todayKey) }

    val doseCheckSignature = state.doseLogs.joinToString("|") { "${it.id}:${it.status}:${it.snoozeUntilEpochMs}" }
    LaunchedEffect(patient.id, state.medications.size, doseCheckSignature) {
        onCheckOverdueEscalations()
    }

    val canViewDoseStatus = perms.isOwner || perms.canViewDoseLogs
    val weekDays = remember(nowMs, strings.language.code, state.medications, state.doseLogs, canViewDoseStatus) {
        TodayBentoPlanner.buildCurrentWeekDays(
            nowEpochMs = nowMs,
            language = strings.language,
            medications = state.medications,
            doseLogs = state.doseLogs,
            canViewDoseStatus = canViewDoseStatus
        )
    }
    val selectedDay = weekDays.firstOrNull { it.dateKey == selectedDateKey }
        ?: weekDays.firstOrNull { it.isToday }
    val activeDateKey = selectedDay?.dateKey ?: todayKey
    val activeIsoDow = selectedDay?.isoDow ?: todayIsoDow
    val isTodaySelected = activeDateKey == todayKey
    val isFutureSelected = (selectedDay?.offsetFromToday ?: 0) > 0

    val todaysDoses = remember(state.medications, state.doseLogs, todayKey, todayIsoDow) {
        TodayBentoPlanner.buildScheduledDosesForDate(state.medications, state.doseLogs, todayKey, todayIsoDow)
    }
    val selectedDayDoses = remember(state.medications, state.doseLogs, activeDateKey, activeIsoDow) {
        TodayBentoPlanner.buildScheduledDosesForDate(state.medications, state.doseLogs, activeDateKey, activeIsoDow)
    }
    val nextDueDose = remember(todaysDoses, canViewDoseStatus, nowMs) {
        if (canViewDoseStatus) TodayBentoPlanner.findNextDueDose(todaysDoses, nowMs) else null
    }
    val lowStockMeds = remember(state.medications) {
        TodayBentoPlanner.lowStockMedications(state.medications)
    }
    val unreadAlerts = if (perms.isOwner || perms.canReceiveAlerts) {
        state.caregiverAlerts.count { !it.acknowledged }
    } else 0

    val todayRoutine = state.routineLogs.firstOrNull { it.dateKey == todayKey }
    val waterMl = todayRoutine?.waterMl ?: 0L
    val walkMin = todayRoutine?.walkMinutes ?: 0L

    val nextAppointment = state.appointments
        .filter { !it.completed && it.appointmentEpochMs >= nowMs - 3600_000L }
        .minByOrNull { it.appointmentEpochMs }

    val selectedDateLabel = if (isTodaySelected) {
        strings.get("nav_today")
    } else {
        selectedDay?.let { "${it.shortDayName} ${it.dayOfMonth}" } ?: activeDateKey
    }

    var showProfileSheet by rememberSaveable { mutableStateOf(false) }
    var showGoalsDialog by rememberSaveable { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. User profile, family profile switcher & top Notification access
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        CareLoopAvatar(photoUri = patient.photoUri, name = patient.fullName, size = 48.dp)
                        Column {
                            Text(
                                text = strings.get("greeting_hello", patient.fullName),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = strings.get("health_priority_subtitle"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (state.patientProfiles.size > 1 && uiMode != UiMode.CHILD) {
                            ProfileSwitcherPill(
                                activeName = patient.fullName.split(" ").firstOrNull() ?: patient.fullName,
                                isCaregiverView = patient.ownerUid != currentUid,
                                hasMultipleProfiles = true,
                                onClick = { showProfileSheet = true }
                            )
                        }
                        if (uiMode != UiMode.CHILD && (perms.isOwner || perms.canReceiveAlerts)) {
                            IconButton(
                                onClick = onNavigateToFamily,
                                modifier = Modifier.size(48.dp).testTag("today_alerts_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadAlerts > 0) {
                                            Badge { Text("$unreadAlerts") }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (unreadAlerts > 0) Icons.Filled.NotificationsActive else Icons.Filled.Notifications,
                                        contentDescription = strings.get("caregiver_alerts"),
                                        tint = if (unreadAlerts > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Senior / Simple mode: Prominent accessible Emergency Card CTA
            if (uiMode == UiMode.SIMPLE && perms.canViewEmergencyCard) {
                item {
                    OutlinedButton(
                        onClick = onOpenEmergencyCard,
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("today_emergency_button")
                    ) {
                        Icon(Icons.Filled.Emergency, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.size(10.dp))
                        Text(
                            text = strings.get("emergency_card"),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            // 2. Daily Medication Adherence Rate & Animated Progress Ring
            item {
                BentoAdherenceHeroCard(
                    doses = selectedDayDoses,
                    canViewMeds = perms.canViewMeds,
                    canViewDoseStatus = canViewDoseStatus,
                    selectedDateLabel = selectedDateLabel,
                    isTodaySelected = isTodaySelected,
                    onBackToToday = { selectedDateKey = todayKey }
                )
            }

            // 3. Interactive Weekly Date Selector
            item {
                BentoWeeklyDateSelectorCard(
                    days = weekDays,
                    selectedDateKey = activeDateKey,
                    onSelectDateKey = { selectedDateKey = it }
                )
            }

            // 4. Next Medication & Quick Dose Confirmation
            if (perms.canViewMeds) {
                item {
                    BentoNextMedicationCard(
                        nextDose = nextDueDose,
                        hasAnyMedicationsToday = todaysDoses.isNotEmpty(),
                        uiMode = uiMode,
                        use24Hour = use24Hour,
                        canViewDoseStatus = canViewDoseStatus,
                        canConfirm = perms.isOwner || perms.canConfirmDoses,
                        canEditMeds = perms.canEditMeds,
                        onOpenFocus = { dose ->
                            onOpenReminderFocus(dose.medication, dose.scheduledTime, dose.slotIndex, dose.log)
                        },
                        onMarkTaken = { dose ->
                            onRecordDoseStatus(dose.medication, dose.scheduledTime, dose.slotIndex, DoseStatus.TAKEN, dose.log, 0)
                        },
                        onSnooze15 = { dose ->
                            onRecordDoseStatus(dose.medication, dose.scheduledTime, dose.slotIndex, DoseStatus.SNOOZED, dose.log, 15)
                        },
                        onOpenAddMedication = onOpenAddMedication
                    )
                }
            }

            // Bento Grid 2-Column Rows (Standard Mode) or Calm Stack (Simple/Child)
            if (uiMode == UiMode.STANDARD) {
                // Row 1: Water consumption summary + Upcoming doctor appointment
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BentoWaterSummaryTile(
                            waterMl = waterMl,
                            waterGoalMl = patient.waterGoalMl,
                            uiMode = uiMode,
                            onAddWater = { onUpdateRoutine(waterMl + 250L, walkMin) },
                            modifier = Modifier.weight(1f)
                        )
                        if (perms.canViewAppointments) {
                            BentoUpcomingAppointmentTile(
                                nextAppointment = nextAppointment,
                                use24Hour = use24Hour,
                                onClick = onNavigateToAppointments,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Row 2: Low-stock medications + Family members' health tracking summary
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (perms.canViewMeds) {
                            BentoLowStockTile(
                                lowStockMeds = lowStockMeds,
                                totalTrackedMeds = state.medications.count { it.active },
                                onClick = onNavigateToMedications,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        BentoFamilySummaryTile(
                            profiles = state.patientProfiles,
                            caregiverCount = state.caregiverLinksAsOwner.size,
                            unreadAlerts = unreadAlerts,
                            onClick = onNavigateToFamily,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                // Simple & Child modes: calm single-column Water + (optional Low Stock in Simple mode)
                item {
                    BentoWaterSummaryTile(
                        waterMl = waterMl,
                        waterGoalMl = patient.waterGoalMl,
                        uiMode = uiMode,
                        onAddWater = { onUpdateRoutine(waterMl + 250L, walkMin) }
                    )
                }
                if (uiMode == UiMode.SIMPLE && perms.canViewMeds && lowStockMeds.isNotEmpty()) {
                    item {
                        BentoLowStockTile(
                            lowStockMeds = lowStockMeds,
                            totalTrackedMeds = state.medications.count { it.active },
                            onClick = onNavigateToMedications
                        )
                    }
                }
            }

            // Walking / Routine Goals compact Bento card
            item {
                BentoRoutineWalkCard(
                    walkMin = walkMin,
                    walkGoalMin = patient.walkGoalMin,
                    uiMode = uiMode,
                    canCustomizeGoals = perms.isOwner && uiMode != UiMode.CHILD,
                    onAddWalk = { onUpdateRoutine(waterMl, walkMin + 10L) },
                    onCustomizeGoals = { showGoalsDialog = true }
                )
            }

            // 9. Daily Medication Timeline (follows selected date in Weekly Selector)
            if (perms.canViewMeds) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.get("bento_timeline_title"),
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = selectedDateLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (perms.canEditMeds && uiMode != UiMode.CHILD) {
                            TextButton(
                                onClick = onOpenAddMedication,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("today_add_med_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.size(4.dp))
                                Text(strings.get("add_medication"))
                            }
                        }
                    }
                }

                if (selectedDayDoses.isEmpty()) {
                    item {
                        CareLoopEmptyState(
                            icon = Icons.Filled.Medication,
                            message = if (isTodaySelected) strings.get("empty_meds") else strings.get("bento_selected_day_empty"),
                            actionLabel = if (isTodaySelected && perms.canEditMeds && uiMode != UiMode.CHILD) strings.get("add_medication") else null,
                            onAction = onOpenAddMedication
                        )
                    }
                } else {
                    itemsIndexed(
                        items = selectedDayDoses,
                        key = { _, item -> "${activeDateKey}_${item.medication.id}_${item.scheduledTime}" }
                    ) { idx, dose ->
                        TimelineDoseRow(
                            dose = dose,
                            isLast = idx == selectedDayDoses.lastIndex,
                            isTodaySelected = isTodaySelected,
                            isFutureDay = isFutureSelected,
                            uiMode = uiMode,
                            use24Hour = use24Hour,
                            canViewDoseStatus = canViewDoseStatus,
                            canConfirm = perms.isOwner || perms.canConfirmDoses,
                            onOpenFocus = { onOpenReminderFocus(dose.medication, dose.scheduledTime, dose.slotIndex, dose.log) },
                            onMarkTaken = {
                                onRecordDoseStatus(dose.medication, dose.scheduledTime, dose.slotIndex, DoseStatus.TAKEN, dose.log, 0)
                            },
                            onSnooze15 = {
                                onRecordDoseStatus(dose.medication, dose.scheduledTime, dose.slotIndex, DoseStatus.SNOOZED, dose.log, 15)
                            }
                        )
                    }
                }
            }

            // AI Assistant Card (non-Child mode)
            if (uiMode != UiMode.CHILD) {
                item {
                    CareLoopCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.get("ai_assistant_title"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = strings.get("ai_assistant_subtitle"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = onOpenAiAssistant,
                                shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                modifier = Modifier.heightIn(min = btnHeight).testTag("today_open_ai_button")
                            ) {
                                Text(strings.get("ai_assistant_open_button"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            if (uiMode == UiMode.STANDARD && perms.canViewEmergencyCard) {
                item {
                    OutlinedButton(
                        onClick = onOpenEmergencyCard,
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("standard_emergency_button")
                    ) {
                        Icon(Icons.Filled.Emergency, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.size(8.dp))
                        Text(strings.get("emergency_card"))
                    }
                }
            }
        }
    }

    if (showProfileSheet) {
        ProfileSwitchSheet(
            profiles = state.patientProfiles,
            activeProfileId = patient.id,
            currentUid = currentUid,
            onSelect = {
                onSelectPatient(it)
                showProfileSheet = false
            },
            onDismiss = { showProfileSheet = false }
        )
    }

    if (showGoalsDialog) {
        RoutineGoalsDialog(
            initialWater = patient.waterGoalMl,
            initialWalk = patient.walkGoalMin,
            uiMode = uiMode,
            onSave = { w, walk ->
                onUpdateGoals(w, walk)
                showGoalsDialog = false
            },
            onDismiss = { showGoalsDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSwitchSheet(
    profiles: List<PatientProfile>,
    activeProfileId: String,
    currentUid: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.get("switch_profile"), style = MaterialTheme.typography.headlineMedium)
            profiles.forEach { prof ->
                val isSelected = prof.id == activeProfileId
                CareLoopCard(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    onClick = { onSelect(prof.id) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CareLoopAvatar(photoUri = prof.photoUri, name = prof.fullName, size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(prof.fullName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (prof.ownerUid == currentUid) prof.uiMode else strings.get("viewing_profile"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun RoutineGoalsDialog(
    initialWater: Long,
    initialWalk: Long,
    uiMode: UiMode,
    onSave: (Long, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val btnHeight = SoftCareMetrics.buttonMinHeight(uiMode)
    var waterText by rememberSaveable { mutableStateOf(initialWater.toString()) }
    var walkText by rememberSaveable { mutableStateOf(initialWalk.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.get("routine_goals")) },
        text = {
            Column(
                modifier = Modifier.imePadding().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = waterText,
                    onValueChange = { waterText = it.filter(Char::isDigit) },
                    label = { Text("${strings.get("water_intake")} (ml)") },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true
                )
                OutlinedTextField(
                    value = walkText,
                    onValueChange = { walkText = it.filter(Char::isDigit) },
                    label = { Text("${strings.get("walking_movement")} (min)") },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        waterText.toLongOrNull() ?: initialWater,
                        walkText.toLongOrNull() ?: initialWalk
                    )
                },
                shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                modifier = Modifier.heightIn(min = btnHeight).testTag("save_routine_goals_button")
            ) { Text(strings.get("save")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.get("cancel")) }
        }
    )
}
