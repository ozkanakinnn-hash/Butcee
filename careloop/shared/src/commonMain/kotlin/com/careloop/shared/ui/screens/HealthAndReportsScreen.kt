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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

enum class HealthHubSection(val index: Int, val labelKey: String) {
    SUMMARY(0, "health_section_summary"),
    MEASUREMENTS(1, "health_section_measurements"),
    MED_STATS(2, "health_section_med_stats"),
    SYMPTOMS_MOOD(3, "health_section_symptoms"),
    ROUTINES(4, "health_section_routines"),
    APPOINTMENTS(5, "health_section_appointments"),
    REPORTS(6, "health_section_reports")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HealthAndReportsScreen(
    state: CareLoopDashboardState,
    uiMode: UiMode = UiMode.STANDARD,
    use24Hour: Boolean,
    tempUnit: String,
    glucoseUnit: String,
    weightUnit: String = "kg",
    showAddVitalInitially: Boolean = false,
    onClearAddVitalRequest: () -> Unit = {},
    openAppointmentsInitially: Boolean = false,
    onClearOpenAppointmentsRequest: () -> Unit = {},
    onAddVital: (
        type: String,
        primary: Double,
        secondary: Double?,
        unit: String,
        source: String,
        note: String,
        thresholdExceeded: Boolean,
        measuredEpochMs: Long
    ) -> Unit,
    onUpdateVital: (VitalMeasurement) -> Unit = {},
    onDeleteVital: (VitalMeasurement) -> Unit = {},
    onSaveSymptomLog: (SymptomMoodLog) -> Unit = {},
    onDeleteSymptomLog: (SymptomMoodLog) -> Unit = {},
    onUpdateRoutine: (
        waterMl: Long,
        walkMinutes: Long,
        activityDone: Boolean,
        activityNote: String,
        existingLog: DailyRoutineLog?
    ) -> Unit = { _, _, _, _, _ -> },
    onSaveAppointment: (Appointment) -> Unit,
    onDeleteAppointment: (Appointment) -> Unit = {},
    onSaveThresholds: (bpSysMax: Long, bpDiaMax: Long, glucoseMax: Long, spo2Min: Long, tempMax: Double) -> Unit,
    onOpenAiAssistant: () -> Unit = {}
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val context = LocalContext.current
    val patient = state.activePatient ?: return
    val perms = state.activePermissions
    val btnHeight = SoftCareMetrics.buttonMinHeight(uiMode)
    val isSenior = uiMode == UiMode.SIMPLE

    var selectedSection by rememberSaveable { mutableStateOf(HealthHubSection.SUMMARY) }
    var selectedVitalType by rememberSaveable { mutableStateOf(VitalType.BLOOD_PRESSURE) }
    var statsPeriod by rememberSaveable { mutableStateOf(StatsPeriod.DAYS_30) }
    var customRangeStartMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var customRangeEndMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var showCustomRangePicker by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(openAppointmentsInitially) {
        if (openAppointmentsInitially) {
            selectedSection = HealthHubSection.APPOINTMENTS
            onClearOpenAppointmentsRequest()
        }
    }

    var showVitalDialog by rememberSaveable { mutableStateOf(showAddVitalInitially) }
    if (showAddVitalInitially) onClearAddVitalRequest()
    var editingVital by remember { mutableStateOf<VitalMeasurement?>(null) }
    var pendingDeleteVital by remember { mutableStateOf<VitalMeasurement?>(null) }

    var showSymptomDialog by rememberSaveable { mutableStateOf(false) }
    var editingSymptom by remember { mutableStateOf<SymptomMoodLog?>(null) }
    var pendingDeleteSymptom by remember { mutableStateOf<SymptomMoodLog?>(null) }

    var showThresholdsDialog by rememberSaveable { mutableStateOf(false) }
    var showAppointmentDialog by rememberSaveable { mutableStateOf(false) }
    var editingAppointment by remember { mutableStateOf<Appointment?>(null) }
    var pendingDeleteAppointment by remember { mutableStateOf<Appointment?>(null) }

    var showCustomReportDialog by rememberSaveable { mutableStateOf(false) }
    var customReportPreVisit by rememberSaveable { mutableStateOf(false) }

    val nowMs = System.currentTimeMillis()
    val periodBounds = remember(statsPeriod, customRangeStartMs, customRangeEndMs, nowMs) {
        HealthAnalyticsCalculator.computePeriodBounds(
            period = statsPeriod,
            customStartEpochMs = customRangeStartMs,
            customEndEpochMs = customRangeEndMs,
            nowEpochMs = nowMs
        )
    }

    val bmiAllowed = remember(patient) { HealthAnalyticsCalculator.isAdultEligibleForBmi(patient) }
    val availableVitalTypes = remember(bmiAllowed) {
        VitalType.entries.filter { bmiAllowed || it != VitalType.BMI }
    }
    if (selectedVitalType !in availableVitalTypes) {
        selectedVitalType = VitalType.BLOOD_PRESSURE
    }

    val adherenceSummary = remember(state.medications, state.doseLogs, periodBounds, nowMs) {
        HealthAnalyticsCalculator.computePeriodAdherence(
            medications = state.medications,
            doseLogs = state.doseLogs,
            startEpochMs = periodBounds.first,
            endEpochMs = periodBounds.second,
            nowEpochMs = nowMs
        )
    }

    val visibleVitals = remember(state.vitals, bmiAllowed) {
        state.vitals
            .filter { bmiAllowed || VitalType.fromRaw(it.type) != VitalType.BMI }
            .sortedByDescending { it.measuredEpochMs }
    }

    val periodVitals = remember(visibleVitals, periodBounds) {
        visibleVitals.filter { it.measuredEpochMs in periodBounds.first..periodBounds.second }
    }

    val chartPoints = remember(periodVitals, selectedVitalType, tempUnit, glucoseUnit, weightUnit, strings.language) {
        periodVitals
            .filter { VitalType.fromRaw(it.type) == selectedVitalType }
            .sortedBy { it.measuredEpochMs }
            .map { v ->
                val convertedPrimary = when (selectedVitalType) {
                    VitalType.TEMPERATURE -> if (tempUnit == "F") RegionalFormatter.celsiusToFahrenheit(v.primaryValue) else v.primaryValue
                    VitalType.BLOOD_GLUCOSE -> if (glucoseUnit == "mmol_l") RegionalFormatter.mgDlToMmolL(v.primaryValue) else v.primaryValue
                    VitalType.WEIGHT -> if (weightUnit == "lb") RegionalFormatter.kgToLb(v.primaryValue) else v.primaryValue
                    else -> v.primaryValue
                }
                val formatted = formatVitalValue(v, tempUnit, glucoseUnit, weightUnit, strings)
                val label = "${RegionalFormatter.formatShortDate(v.measuredEpochMs, strings.language)} ${RegionalFormatter.formatTime(v.measuredEpochMs, use24Hour, strings.language)}"
                ChartDataPoint(
                    epochMs = v.measuredEpochMs,
                    primary = convertedPrimary,
                    secondary = v.secondaryValue,
                    label = label,
                    formattedValue = formatted,
                    isAlert = v.thresholdExceeded
                )
            }
    }

    val sortedSymptoms = remember(state.symptomLogs) {
        state.symptomLogs.sortedByDescending { it.recordedEpochMs }
    }

    val todayKey = remember { RegionalFormatter.todayDateKey() }
    val todayRoutine = remember(state.routineLogs, todayKey) {
        state.routineLogs.firstOrNull { it.dateKey == todayKey }
    }

    val upcomingAppts = remember(state.appointments, nowMs) {
        state.appointments.filter { !it.completed && it.appointmentEpochMs >= nowMs - 3600_000L }
            .sortedBy { it.appointmentEpochMs }
    }
    val pastAppts = remember(state.appointments, nowMs) {
        state.appointments.filter { it.completed || it.appointmentEpochMs < nowMs - 3600_000L }
            .sortedByDescending { it.appointmentEpochMs }
    }

    val pdfScope = rememberCoroutineScope()
    var pdfBusy by remember { mutableStateOf(false) }
    // PDF yalnız açık kullanıcı isteğiyle, arka plan iş parçacığında üretilir; uygulama önbelleğinde
    // (herkese açık olmayan konum) tutulur ve FileProvider ile paylaşılır.
    fun launchPdfExport(config: ReportConfig) {
        if (!com.careloop.shared.platform.PlusStore.requirePlus()) return
        if (pdfBusy) return
        pdfBusy = true
        pdfScope.launch {
        val uri = withContext(Dispatchers.Default) { CareLoopPdfGenerator.generateCustomHealthReport(
            context = context,
            patient = patient,
            permissions = perms,
            medications = state.medications,
            doseLogs = state.doseLogs,
            vitals = state.vitals,
            appointments = state.appointments,
            symptomLogs = state.symptomLogs,
            routineLogs = state.routineLogs,
            strings = strings,
            use24Hour = use24Hour,
            tempUnit = tempUnit,
            glucoseUnit = glucoseUnit,
            weightUnit = weightUnit,
            config = config
        ) }
        pdfBusy = false
        if (uri == null || !CareLoopPdfGenerator.sharePdfUri(context, uri, strings.get("share_pdf"))) {
            Toast.makeText(context, strings.get("share_no_app_error"), Toast.LENGTH_SHORT).show()
        }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(strings.get("nav_health"), style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HealthHubSection.entries.forEach { sec ->
                        FilterChip(
                            selected = selectedSection == sec,
                            onClick = { selectedSection = sec },
                            label = { Text(strings.get(sec.labelKey), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.testTag("health_section_${sec.name.lowercase()}")
                        )
                    }
                }
            }

            if (uiMode != UiMode.CHILD) {
                item {
                    CareLoopCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)) {
                        if (isSenior) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(strings.get("ai_assistant_title"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Text(strings.get("ai_assistant_subtitle"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Button(
                                    onClick = onOpenAiAssistant,
                                    shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("health_open_ai_button")
                                ) { Text(strings.get("ai_assistant_open_button")) }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(strings.get("ai_assistant_title"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(strings.get("ai_assistant_subtitle"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Button(
                                    onClick = onOpenAiAssistant,
                                    shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                    modifier = Modifier.heightIn(min = btnHeight).testTag("health_open_ai_button")
                                ) { Text(strings.get("ai_assistant_open_button")) }
                            }
                        }
                    }
                }
            }

            when (selectedSection) {
                HealthHubSection.SUMMARY -> {
                    item {
                        CareLoopCard(onClick = { selectedSection = HealthHubSection.MED_STATS }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(strings.get("health_section_med_stats"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    val numbersText = if (adherenceSummary.scheduledCount > 0) {
                                        "${adherenceSummary.takenCount} / ${adherenceSummary.scheduledCount}"
                                    } else {
                                        strings.get("stats_empty_state")
                                    }
                                    Text(numbersText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                AdherenceProgressRing(
                                    progress = adherenceSummary.adherencePercent / 100f,
                                    percentageText = "${adherenceSummary.adherencePercent}%",
                                    size = 68.dp,
                                    strokeWidth = 7.dp
                                )
                            }
                        }
                    }

                    item {
                        val latestVital = visibleVitals.firstOrNull()
                        CareLoopCard(onClick = { selectedSection = HealthHubSection.MEASUREMENTS }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(strings.get("health_section_measurements"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = if (!perms.canViewVitals) {
                                                strings.get("permission_denied_section")
                                            } else if (latestVital != null) {
                                                "${vitalTypeLabel(VitalType.fromRaw(latestVital.type), strings)}: ${formatVitalValue(latestVital, tempUnit, glucoseUnit, weightUnit, strings)}"
                                            } else {
                                                strings.get("empty_vitals")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (perms.isOwner && perms.canViewVitals) {
                                    OutlinedButton(
                                        onClick = {
                                            editingVital = null
                                            showVitalDialog = true
                                        },
                                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text(strings.get("add")) }
                                }
                            }
                        }
                    }

                    item {
                        val latestSym = sortedSymptoms.firstOrNull()
                        CareLoopCard(onClick = { selectedSection = HealthHubSection.SYMPTOMS_MOOD }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.Mood, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(strings.get("health_section_symptoms"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = if (latestSym != null) {
                                                "${strings.get("mood_${latestSym.mood}")} • ${RegionalFormatter.formatShortDate(latestSym.recordedEpochMs, strings.language)}"
                                            } else {
                                                strings.get("symptom_empty_state")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (perms.isOwner) {
                                    OutlinedButton(
                                        onClick = {
                                            editingSymptom = null
                                            showSymptomDialog = true
                                        },
                                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text(strings.get("add")) }
                                }
                            }
                        }
                    }

                    item {
                        CareLoopCard(onClick = { selectedSection = HealthHubSection.ROUTINES }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Filled.WaterDrop, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(strings.get("health_section_routines"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    val water = todayRoutine?.waterMl ?: 0L
                                    val walk = todayRoutine?.walkMinutes ?: 0L
                                    Text(
                                        text = "${strings.get("water_intake")}: $water / ${patient.waterGoalMl} ml • ${strings.get("walk_minutes")}: $walk / ${patient.walkGoalMin} min",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    item {
                        val nextAppt = upcomingAppts.firstOrNull()
                        CareLoopCard(onClick = { selectedSection = HealthHubSection.APPOINTMENTS }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(strings.get("health_section_appointments"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (!perms.canViewAppointments) {
                                            strings.get("permission_denied_section")
                                        } else if (nextAppt != null) {
                                            "${nextAppt.doctorName} • ${RegionalFormatter.formatDate(nextAppt.appointmentEpochMs, strings.language)}"
                                        } else {
                                            strings.get("empty_appointments")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (perms.canViewReports) {
                        item {
                            CareLoopCard(
                                containerColor = ext.mintContainer.copy(alpha = 0.55f),
                                onClick = { selectedSection = HealthHubSection.REPORTS }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(strings.get("health_section_reports"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(strings.get("report_customize_subtitle"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                HealthHubSection.MEASUREMENTS -> {
                    item {
                        if (isSenior) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (perms.isOwner || perms.canAddVitals) {
                                    Button(
                                        onClick = {
                                            editingVital = null
                                            showVitalDialog = true
                                        },
                                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("add_vital_button")
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null)
                                        Spacer(Modifier.size(6.dp))
                                        Text(strings.get("add_measurement"))
                                    }
                                }
                                if (perms.isOwner) {
                                    OutlinedButton(
                                        onClick = { showThresholdsDialog = true },
                                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("thresholds_button")
                                    ) {
                                        Icon(Icons.Filled.Tune, contentDescription = null)
                                        Spacer(Modifier.size(6.dp))
                                        Text(strings.get("personal_thresholds"))
                                    }
                                }
                            }
                        } else {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (perms.isOwner || perms.canAddVitals) {
                                    Button(
                                        onClick = {
                                            editingVital = null
                                            showVitalDialog = true
                                        },
                                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                        modifier = Modifier.weight(1f).heightIn(min = btnHeight).testTag("add_vital_button")
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null)
                                        Spacer(Modifier.size(6.dp))
                                        Text(strings.get("add_measurement"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                if (perms.isOwner) {
                                    OutlinedButton(
                                        onClick = { showThresholdsDialog = true },
                                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                        modifier = Modifier.heightIn(min = btnHeight).testTag("thresholds_button")
                                    ) {
                                        Icon(Icons.Filled.Tune, contentDescription = strings.get("personal_thresholds"))
                                    }
                                }
                            }
                        }
                    }

                    item { CareLoopCard { HealthSourcesLinks() } }

                    if (!perms.canViewVitals) {
                        item {
                            CareLoopEmptyState(icon = Icons.Filled.Favorite, message = strings.get("permission_denied_section"))
                        }
                    } else {
                        item {
                            PeriodSelectorRow(
                                statsPeriod = statsPeriod,
                                onSelectPeriod = { p ->
                                    if (p == StatsPeriod.CUSTOM) showCustomRangePicker = true
                                    statsPeriod = p
                                }
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                availableVitalTypes.forEach { vt ->
                                    FilterChip(
                                        selected = selectedVitalType == vt,
                                        onClick = { selectedVitalType = vt },
                                        label = { Text(vitalTypeLabel(vt, strings)) }
                                    )
                                }
                            }
                        }

                        item {
                            val thresholdLimit = when (selectedVitalType) {
                                VitalType.BLOOD_PRESSURE -> patient.bpSysMax.toDouble()
                                VitalType.BLOOD_GLUCOSE -> if (glucoseUnit == "mmol_l") RegionalFormatter.mgDlToMmolL(patient.glucoseMaxMgDl.toDouble()) else patient.glucoseMaxMgDl.toDouble()
                                VitalType.SPO2 -> patient.spo2Min.toDouble()
                                VitalType.TEMPERATURE -> if (tempUnit == "F") RegionalFormatter.celsiusToFahrenheit(patient.tempMaxC) else patient.tempMaxC
                                else -> null
                            }
                            CareLoopCard {
                                Text(vitalTypeLabel(selectedVitalType, strings), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                SoftCareLineChart(
                                    points = chartPoints,
                                    primaryLegend = vitalTypeLabel(selectedVitalType, strings),
                                    secondaryLegend = if (selectedVitalType == VitalType.BLOOD_PRESSURE) strings.get("diastolic_bp") else null,
                                    thresholdLine = thresholdLimit,
                                    emptyMessage = strings.get("empty_vitals"),
                                    chartDescription = vitalTypeLabel(selectedVitalType, strings)
                                )
                            }
                        }

                        if (periodVitals.isEmpty()) {
                            item {
                                CareLoopEmptyState(icon = Icons.Filled.Favorite, message = strings.get("empty_vitals"))
                            }
                        } else {
                            items(periodVitals, key = { it.id }) { vital ->
                                val vt = VitalType.fromRaw(vital.type)
                                CareLoopCard(
                                    containerColor = if (vital.thresholdExceeded) ext.warningContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(vitalTypeLabel(vt, strings), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = formatVitalValue(vital, tempUnit, glucoseUnit, weightUnit, strings),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (vital.thresholdExceeded) ext.warningOnContainer else MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${RegionalFormatter.formatDate(vital.measuredEpochMs, strings.language)} ${RegionalFormatter.formatTime(vital.measuredEpochMs, use24Hour, strings.language)} • ${vital.source}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (vital.note.isNotBlank()) {
                                                Text(vital.note, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                        if (perms.isOwner) {
                                            Row {
                                                IconButton(
                                                    onClick = {
                                                        editingVital = vital
                                                        showVitalDialog = true
                                                    },
                                                    modifier = Modifier.size(48.dp).testTag("edit_vital_${vital.id}")
                                                ) {
                                                    Icon(Icons.Filled.Edit, contentDescription = strings.get("edit"))
                                                }
                                                IconButton(
                                                    onClick = { pendingDeleteVital = vital },
                                                    modifier = Modifier.size(48.dp).testTag("delete_vital_${vital.id}")
                                                ) {
                                                    Icon(Icons.Filled.Delete, contentDescription = strings.get("delete"), tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                    if (vital.thresholdExceeded) {
                                        Spacer(Modifier.height(6.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = ext.warningOnContainer, modifier = Modifier.size(16.dp))
                                            Text(strings.get("threshold_exceeded_body"), style = MaterialTheme.typography.labelMedium, color = ext.warningOnContainer)
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = strings.get("med_decisions_doctor_disclaimer"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HealthHubSection.MED_STATS -> {
                    item {
                        PeriodSelectorRow(
                            statsPeriod = statsPeriod,
                            onSelectPeriod = { p ->
                                if (p == StatsPeriod.CUSTOM) showCustomRangePicker = true
                                statsPeriod = p
                            }
                        )
                    }

                    if (!perms.canViewDoseLogs) {
                        item {
                            CareLoopEmptyState(icon = Icons.Filled.Insights, message = strings.get("permission_denied_section"))
                        }
                    } else if (adherenceSummary.scheduledCount == 0) {
                        item {
                            CareLoopEmptyState(icon = Icons.Filled.Insights, message = strings.get("stats_empty_state"))
                        }
                    } else {
                        item {
                            CareLoopCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(strings.get("adherence_rate"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${adherenceSummary.takenCount} / ${adherenceSummary.scheduledCount}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            StatBadge("${strings.get("badge_taken")}: ${adherenceSummary.takenCount}", ext.takenContainer, ext.taken)
                                            StatBadge("${strings.get("badge_skipped")}: ${adherenceSummary.skippedCount}", ext.skippedContainer, ext.skipped)
                                            StatBadge("${strings.get("badge_snoozed")}: ${adherenceSummary.snoozedCount}", ext.warningContainer, ext.warningOnContainer)
                                            StatBadge("${strings.get("badge_not_confirmed")}: ${adherenceSummary.missedCount}", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                                        }
                                    }
                                    AdherenceProgressRing(
                                        progress = adherenceSummary.adherencePercent / 100f,
                                        percentageText = "${adherenceSummary.adherencePercent}%",
                                        size = 86.dp,
                                        strokeWidth = 9.dp
                                    )
                                }
                            }
                        }

                        items(adherenceSummary.perMedication, key = { it.medicationId }) { item ->
                            CareLoopCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(item.medicationName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Text(
                                        text = "${item.adherencePercent}% (${item.takenCount}/${item.scheduledCount})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (item.adherencePercent / 100f).coerceIn(0f, 1f) },
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = ext.ringTrack,
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }
                }

                HealthHubSection.SYMPTOMS_MOOD -> {
                    item {
                        if (perms.isOwner) {
                            Button(
                                onClick = {
                                    editingSymptom = null
                                    showSymptomDialog = true
                                },
                                shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("add_symptom_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.size(6.dp))
                                Text(strings.get("symptom_add_button"))
                            }
                        }
                    }

                    if (!perms.canViewVitals) {
                        item {
                            CareLoopEmptyState(icon = Icons.Filled.Mood, message = strings.get("permission_denied_section"))
                        }
                    } else if (sortedSymptoms.isEmpty()) {
                        item {
                            CareLoopEmptyState(icon = Icons.Filled.Mood, message = strings.get("symptom_empty_state"))
                        }
                    } else {
                        items(sortedSymptoms, key = { it.id }) { sym ->
                            val moodIcon = MOOD_OPTIONS.firstOrNull { it.first == sym.mood }?.third ?: Icons.Filled.Mood
                            CareLoopCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                        Icon(moodIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                                        Column {
                                            Text(strings.get("mood_${sym.mood}"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = "${RegionalFormatter.formatDate(sym.recordedEpochMs, strings.language)} ${RegionalFormatter.formatTime(sym.recordedEpochMs, use24Hour, strings.language)} • ${strings.get("symptom_severity_short", sym.severity.toInt())}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (perms.isOwner) {
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    editingSymptom = sym
                                                    showSymptomDialog = true
                                                },
                                                modifier = Modifier.size(48.dp).testTag("edit_symptom_${sym.id}")
                                            ) {
                                                Icon(Icons.Filled.Edit, contentDescription = strings.get("edit"))
                                            }
                                            IconButton(
                                                onClick = { pendingDeleteSymptom = sym },
                                                modifier = Modifier.size(48.dp).testTag("delete_symptom_${sym.id}")
                                            ) {
                                                Icon(Icons.Filled.Delete, contentDescription = strings.get("delete"), tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                                if (sym.symptoms.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        sym.symptoms.forEach { tag ->
                                            val label = if (tag == "other" && sym.otherSymptomText.isNotBlank()) {
                                                "${strings.get("sym_other")}: ${sym.otherSymptomText}"
                                            } else strings.get("sym_$tag")
                                            Surface(shape = RoundedCornerShape(50), color = ext.mintContainer) {
                                                Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                            }
                                        }
                                    }
                                }
                                if (sym.note.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(sym.note, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        item {
                            Text(strings.get("symptom_disclaimer"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                HealthHubSection.ROUTINES -> {
                    item {
                        RoutineInteractiveCard(
                            patient = patient,
                            todayRoutine = todayRoutine,
                            routineLogs = state.routineLogs,
                            canEdit = perms.isOwner,
                            uiMode = uiMode,
                            onSaveRoutine = { water, walk, done, note ->
                                onUpdateRoutine(water, walk, done, note, todayRoutine)
                            }
                        )
                    }
                }

                HealthHubSection.APPOINTMENTS -> {
                    if (!perms.canViewAppointments) {
                        item {
                            CareLoopEmptyState(icon = Icons.Filled.CalendarMonth, message = strings.get("permission_denied_section"))
                        }
                    } else {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (perms.isOwner || perms.canManageAppointments) {
                                    Button(
                                        onClick = {
                                            editingAppointment = null
                                            showAppointmentDialog = true
                                        },
                                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("add_appointment_button")
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null)
                                        Spacer(Modifier.size(6.dp))
                                        Text(strings.get("add_appointment"))
                                    }
                                }
                                if (perms.canViewReports) {
                                    OutlinedButton(
                                        onClick = {
                                            customReportPreVisit = true
                                            showCustomReportDialog = true
                                        },
                                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("appt_prepare_report_button")
                                    ) {
                                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                                        Spacer(Modifier.size(6.dp))
                                        Text(strings.get("appt_prepare_report"))
                                    }
                                }
                            }
                        }

                        if (upcomingAppts.isEmpty() && pastAppts.isEmpty()) {
                            item {
                                CareLoopEmptyState(icon = Icons.Filled.CalendarMonth, message = strings.get("empty_appointments"))
                            }
                        } else {
                            if (upcomingAppts.isNotEmpty()) {
                                item {
                                    Text(strings.get("appt_upcoming_section"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                items(upcomingAppts, key = { "up_${it.id}" }) { apt ->
                                    AppointmentDetailCard(
                                        apt = apt,
                                        isOwner = perms.isOwner || perms.canManageAppointments,
                                        use24Hour = use24Hour,
                                        onToggleChecklist = { updatedAppt -> onSaveAppointment(updatedAppt) },
                                        onEdit = {
                                            editingAppointment = apt
                                            showAppointmentDialog = true
                                        },
                                        onDelete = { pendingDeleteAppointment = apt }
                                    )
                                }
                            }

                            if (pastAppts.isNotEmpty()) {
                                item {
                                    Text(strings.get("appt_past_section"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                items(pastAppts, key = { "past_${it.id}" }) { apt ->
                                    AppointmentDetailCard(
                                        apt = apt,
                                        isOwner = perms.isOwner || perms.canManageAppointments,
                                        use24Hour = use24Hour,
                                        onToggleChecklist = { updatedAppt -> onSaveAppointment(updatedAppt) },
                                        onEdit = {
                                            editingAppointment = apt
                                            showAppointmentDialog = true
                                        },
                                        onDelete = { pendingDeleteAppointment = apt }
                                    )
                                }
                            }
                        }
                    }
                }

                HealthHubSection.REPORTS -> {
                    if (!perms.canViewReports) {
                        item {
                            CareLoopEmptyState(icon = Icons.Filled.Description, message = strings.get("permission_denied_section"))
                        }
                    } else {
                        item {
                            CareLoopCard(containerColor = ext.mintContainer.copy(alpha = 0.52f)) {
                                Text(strings.get("report_customize_title"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                Text(strings.get("report_customize_subtitle"), style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        customReportPreVisit = false
                                        showCustomReportDialog = true
                                    },
                                    shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("open_custom_report_dialog")
                                ) {
                                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                                    Spacer(Modifier.size(8.dp))
                                    Text(strings.get("report_build_custom_button"))
                                }
                                Spacer(Modifier.height(8.dp))
                                FilledTonalButton(
                                    onClick = {
                                        launchPdfExport(ReportConfig(rangeDays = 30, isPreVisit30Day = true))
                                    },
                                    shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("quick_pre_visit_pdf_button")
                                ) {
                                    Icon(Icons.Filled.Description, contentDescription = null)
                                    Spacer(Modifier.size(8.dp))
                                    Text(strings.get("share_pre_visit_pdf"))
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(strings.get("pre_visit_disclaimer"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomRangePicker) {
        val rangeState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showCustomRangePicker = false },
            confirmButton = {
                Button(
                    onClick = {
                        val s = rangeState.selectedStartDateMillis
                        val e = rangeState.selectedEndDateMillis ?: s
                        if (s != null && e != null) {
                            customRangeStartMs = minOf(s, e)
                            customRangeEndMs = maxOf(s, e) + 24L * 3600_000L - 1L
                            statsPeriod = StatsPeriod.CUSTOM
                        }
                        showCustomRangePicker = false
                    }
                ) { Text(strings.get("save")) }
            },
            dismissButton = { TextButton(onClick = { showCustomRangePicker = false }) { Text(strings.get("cancel")) } }
        ) { DateRangePicker(state = rangeState, modifier = Modifier.height(420.dp)) }
    }

    if (showVitalDialog) {
        VitalEntryDialog(
            patient = patient,
            editingVital = editingVital,
            tempUnit = tempUnit,
            glucoseUnit = glucoseUnit,
            weightUnit = weightUnit,
            use24Hour = use24Hour,
            onSave = { existingId, type, p, s, unit, src, note, exceeded, measuredMs ->
                if (existingId != null && editingVital != null) {
                    onUpdateVital(
                        editingVital!!.copy(
                            type = type,
                            primaryValue = p,
                            secondaryValue = s,
                            unit = unit,
                            source = src,
                            note = note,
                            thresholdExceeded = exceeded,
                            measuredEpochMs = measuredMs
                        )
                    )
                } else {
                    onAddVital(type, p, s, unit, src, note, exceeded, measuredMs)
                }
                showVitalDialog = false
                editingVital = null
            },
            onDismiss = {
                showVitalDialog = false
                editingVital = null
            }
        )
    }

    pendingDeleteVital?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteVital = null },
            title = { Text(strings.get("delete")) },
            text = { Text(strings.get("vital_delete_confirm")) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteVital(target)
                        pendingDeleteVital = null
                    }
                ) { Text(strings.get("delete")) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteVital = null }) { Text(strings.get("cancel")) } }
        )
    }

    if (showSymptomDialog) {
        SymptomMoodEntryDialog(
            editingLog = editingSymptom,
            use24Hour = use24Hour,
            onSave = { log ->
                onSaveSymptomLog(log)
                showSymptomDialog = false
                editingSymptom = null
            },
            onDismiss = {
                showSymptomDialog = false
                editingSymptom = null
            }
        )
    }

    pendingDeleteSymptom?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSymptom = null },
            title = { Text(strings.get("delete")) },
            text = { Text(strings.get("symptom_delete_confirm")) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteSymptomLog(target)
                        pendingDeleteSymptom = null
                    }
                ) { Text(strings.get("delete")) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteSymptom = null }) { Text(strings.get("cancel")) } }
        )
    }

    if (showThresholdsDialog) {
        ThresholdsDialog(
            patient = patient,
            tempUnit = tempUnit,
            glucoseUnit = glucoseUnit,
            onSave = { sys, dia, glu, spo2, temp ->
                onSaveThresholds(sys, dia, glu, spo2, temp)
                showThresholdsDialog = false
            },
            onDismiss = { showThresholdsDialog = false }
        )
    }

    if (showAppointmentDialog) {
        AppointmentEditorDialog(
            initial = editingAppointment,
            use24Hour = use24Hour,
            onSave = { apt ->
                onSaveAppointment(apt)
                showAppointmentDialog = false
                editingAppointment = null
            },
            onDismiss = {
                showAppointmentDialog = false
                editingAppointment = null
            }
        )
    }

    pendingDeleteAppointment?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteAppointment = null },
            title = { Text(strings.get("delete")) },
            text = { Text(strings.get("delete_appt_confirm", target.doctorName)) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteAppointment(target)
                        pendingDeleteAppointment = null
                    }
                ) { Text(strings.get("delete")) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteAppointment = null }) { Text(strings.get("cancel")) } }
        )
    }

    if (showCustomReportDialog) {
        CustomPdfReportDialog(
            initialPreVisit = customReportPreVisit,
            uiMode = uiMode,
            onGenerate = { cfg ->
                showCustomReportDialog = false
                launchPdfExport(cfg)
            },
            onDismiss = { showCustomReportDialog = false }
        )
    }
}

@Composable
private fun PeriodSelectorRow(
    statsPeriod: StatsPeriod,
    onSelectPeriod: (StatsPeriod) -> Unit
) {
    val strings = LocalStrings.current
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(
            StatsPeriod.TODAY to "range_1d",
            StatsPeriod.DAYS_7 to "range_7d",
            StatsPeriod.DAYS_30 to "range_30d",
            StatsPeriod.DAYS_90 to "range_90d",
            StatsPeriod.CUSTOM to "range_custom"
        ).forEach { (period, key) ->
            FilterChip(
                selected = statsPeriod == period,
                onClick = { onSelectPeriod(period) },
                label = { Text(strings.get(key)) },
                modifier = Modifier.testTag("period_chip_${period.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun StatBadge(
    label: String,
    bgColor: Color,
    fgColor: Color
) {
    Surface(shape = RoundedCornerShape(50), color = bgColor) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fgColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun RoutineInteractiveCard(
    patient: PatientProfile,
    todayRoutine: DailyRoutineLog?,
    routineLogs: List<DailyRoutineLog>,
    canEdit: Boolean,
    uiMode: UiMode,
    onSaveRoutine: (waterMl: Long, walkMinutes: Long, activityDone: Boolean, activityNote: String) -> Unit
) {
    val strings = LocalStrings.current
    val btnHeight = SoftCareMetrics.buttonMinHeight(uiMode)
    var noteDraft by remember(todayRoutine?.activityNote) { mutableStateOf(todayRoutine?.activityNote ?: "") }
    val water = todayRoutine?.waterMl ?: 0L
    val walk = todayRoutine?.walkMinutes ?: 0L
    val done = todayRoutine?.activityDone ?: false

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CareLoopCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.WaterDrop, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("${strings.get("water_intake")}: $water / ${patient.waterGoalMl} ml", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (water.toFloat() / patient.waterGoalMl.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
            )
            if (canEdit) {
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { onSaveRoutine((water + 250L).coerceAtMost(15000L), walk, done, noteDraft) },
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier.weight(1f).heightIn(min = btnHeight).testTag("routine_add_water_button")
                    ) { Text("+250 ml") }
                    OutlinedButton(
                        onClick = { onSaveRoutine((water - 250L).coerceAtLeast(0L), walk, done, noteDraft) },
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier.heightIn(min = btnHeight)
                    ) { Text("-250 ml") }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.DirectionsWalk, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("${strings.get("walk_minutes")}: $walk / ${patient.walkGoalMin} min", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (walk.toFloat() / patient.walkGoalMin.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
            )
            if (canEdit) {
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            val nextWalk = (walk + 10L).coerceAtMost(1440L)
                            onSaveRoutine(water, nextWalk, done || nextWalk >= patient.walkGoalMin, noteDraft)
                        },
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier.weight(1f).heightIn(min = btnHeight).testTag("routine_add_walk_button")
                    ) { Text("+10 min") }
                    OutlinedButton(
                        onClick = { onSaveRoutine(water, (walk - 10L).coerceAtLeast(0L), done, noteDraft) },
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier.heightIn(min = btnHeight)
                    ) { Text("-10 min") }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.get("activity_completed"), style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = done,
                        onCheckedChange = { checked -> onSaveRoutine(water, walk, checked, noteDraft) }
                    )
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = { Text(strings.get("notes_optional")) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { onSaveRoutine(water, walk, done, noteDraft.trim()) },
                    shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                    modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight)
                ) { Text(strings.get("save")) }
            }
        }

        val last7Bars = routineLogs
            .sortedBy { it.dateKey }
            .takeLast(7)
            .map { r ->
                BarChartEntry(
                    label = r.dateKey.takeLast(2),
                    value = r.waterMl.toFloat(),
                    formattedValue = "${r.waterMl} ml",
                    highlight = r.waterMl >= patient.waterGoalMl
                )
            }
        CareLoopCard {
            Text(strings.get("water_intake"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            SoftCareBarChart(
                entries = last7Bars,
                targetValue = patient.waterGoalMl.toFloat(),
                legendLabel = "${strings.get("water_intake")} (ml)",
                emptyMessage = strings.get("routine_empty_state")
            )
        }
    }
}

@Composable
private fun AppointmentDetailCard(
    apt: Appointment,
    isOwner: Boolean,
    use24Hour: Boolean,
    onToggleChecklist: (Appointment) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    CareLoopCard(
        containerColor = if (apt.completed) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(apt.doctorName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (apt.completed) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = strings.get("appt_completed_label"), tint = ext.taken, modifier = Modifier.size(18.dp))
                    }
                }
                Text("${apt.specialty} • ${apt.clinicName}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                if (apt.address.isNotBlank()) {
                    Text(apt.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "${RegionalFormatter.formatDate(apt.appointmentEpochMs, strings.language)} ${RegionalFormatter.formatTime(apt.appointmentEpochMs, use24Hour, strings.language)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isOwner) {
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp).testTag("edit_appt_${apt.id}")) {
                        Icon(Icons.Filled.Edit, contentDescription = strings.get("edit"))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp).testTag("delete_appt_${apt.id}")) {
                        Icon(Icons.Filled.Delete, contentDescription = strings.get("delete"), tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        if (apt.questions.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text("${strings.get("appt_questions_label")}: ${apt.questions}", style = MaterialTheme.typography.bodySmall)
        }
        if (apt.notes.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(apt.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (apt.prepChecklist.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(strings.get("appt_prep_checklist"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            apt.prepChecklist.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.checked,
                        enabled = isOwner,
                        onCheckedChange = { checked ->
                            val updatedList = apt.prepChecklist.map {
                                if (it.id == item.id) it.copy(checked = checked) else it
                            }
                            onToggleChecklist(apt.copy(prepChecklist = updatedList))
                        }
                    )
                    Text(item.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private fun vitalTypeLabel(type: VitalType, strings: LocalizedStrings): String = when (type) {
    VitalType.BLOOD_PRESSURE -> strings.get("blood_pressure")
    VitalType.HEART_RATE -> strings.get("heart_rate")
    VitalType.BLOOD_GLUCOSE -> strings.get("blood_glucose")
    VitalType.TEMPERATURE -> strings.get("body_temperature")
    VitalType.SPO2 -> strings.get("oxygen_saturation")
    VitalType.WEIGHT -> strings.get("body_weight")
    VitalType.HEIGHT -> strings.get("vital_height")
    VitalType.BMI -> strings.get("vital_bmi")
    VitalType.SLEEP_HOURS -> strings.get("vital_sleep")
}

private fun formatVitalValue(
    v: VitalMeasurement,
    tempUnit: String,
    glucoseUnit: String,
    weightUnit: String,
    strings: LocalizedStrings
): String = when (VitalType.fromRaw(v.type)) {
    VitalType.BLOOD_PRESSURE -> RegionalFormatter.wrapLtrIfRtl("${v.primaryValue.toInt()}/${(v.secondaryValue ?: 0.0).toInt()} mmHg", strings.language)
    VitalType.BLOOD_GLUCOSE -> RegionalFormatter.formatGlucose(v.primaryValue, glucoseUnit, strings.language)
    VitalType.HEART_RATE -> "${RegionalFormatter.formatNumber(v.primaryValue, 0, strings.language)} bpm"
    VitalType.SPO2 -> "${RegionalFormatter.formatNumber(v.primaryValue, 0, strings.language)}%"
    VitalType.TEMPERATURE -> RegionalFormatter.formatTemperature(v.primaryValue, tempUnit, strings.language)
    VitalType.WEIGHT -> RegionalFormatter.formatWeight(v.primaryValue, weightUnit, strings.language)
    VitalType.HEIGHT -> RegionalFormatter.formatHeight(v.primaryValue, strings.language)
    VitalType.BMI -> RegionalFormatter.formatBmi(v.primaryValue, strings.language)
    VitalType.SLEEP_HOURS -> RegionalFormatter.formatSleepHours(v.primaryValue, strings.language)
}
