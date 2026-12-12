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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SentimentDissatisfied
import androidx.compose.material.icons.filled.SentimentNeutral
import androidx.compose.material.icons.filled.SentimentSatisfied
import androidx.compose.material.icons.filled.SentimentVeryDissatisfied
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal val MOOD_OPTIONS: List<Triple<String, String, ImageVector>> = listOf(
    Triple("very_good", "mood_very_good", Icons.Filled.SentimentVerySatisfied),
    Triple("good", "mood_good", Icons.Filled.SentimentSatisfied),
    Triple("normal", "mood_normal", Icons.Filled.SentimentNeutral),
    Triple("bad", "mood_bad", Icons.Filled.SentimentDissatisfied),
    Triple("very_bad", "mood_very_bad", Icons.Filled.SentimentVeryDissatisfied)
)

internal val SYMPTOM_OPTIONS: List<String> = listOf(
    "headache",
    "fatigue",
    "dizziness",
    "nausea",
    "pain",
    "sleep_issue",
    "appetite_change",
    "other"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun VitalEntryDialog(
    patient: PatientProfile,
    editingVital: VitalMeasurement?,
    tempUnit: String,
    glucoseUnit: String,
    weightUnit: String,
    use24Hour: Boolean,
    onSave: (
        existingId: String?,
        type: String,
        primary: Double,
        secondary: Double?,
        unit: String,
        source: String,
        note: String,
        thresholdExceeded: Boolean,
        measuredEpochMs: Long
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val bmiEligible = remember(patient) { HealthAnalyticsCalculator.isAdultEligibleForBmi(patient) }
    val availableTypes = remember(bmiEligible) {
        VitalType.entries.filter { bmiEligible || it != VitalType.BMI }
    }

    var selectedType by rememberSaveable {
        mutableStateOf(
            editingVital?.let { VitalType.fromRaw(it.type) }
                ?.takeIf { it in availableTypes }
                ?: VitalType.BLOOD_PRESSURE
        )
    }

    fun initialPrimary(type: VitalType): String {
        val v = editingVital ?: return ""
        return when (type) {
            VitalType.TEMPERATURE -> if (tempUnit == "F") String.format(Locale.US, "%.1f", RegionalFormatter.celsiusToFahrenheit(v.primaryValue)) else String.format(Locale.US, "%.1f", v.primaryValue)
            VitalType.BLOOD_GLUCOSE -> if (glucoseUnit == "mmol_l") String.format(Locale.US, "%.1f", RegionalFormatter.mgDlToMmolL(v.primaryValue)) else v.primaryValue.toInt().toString()
            VitalType.WEIGHT -> if (weightUnit == "lb") String.format(Locale.US, "%.1f", RegionalFormatter.kgToLb(v.primaryValue)) else String.format(Locale.US, "%.1f", v.primaryValue)
            VitalType.BLOOD_PRESSURE, VitalType.HEART_RATE, VitalType.SPO2 -> v.primaryValue.toInt().toString()
            VitalType.HEIGHT -> String.format(Locale.US, "%.0f", v.primaryValue)
            VitalType.BMI -> String.format(Locale.US, "%.1f", v.primaryValue)
            VitalType.SLEEP_HOURS -> String.format(Locale.US, "%.1f", v.primaryValue)
        }
    }

    var primaryText by rememberSaveable { mutableStateOf(initialPrimary(selectedType)) }
    var secondaryText by rememberSaveable {
        mutableStateOf(editingVital?.secondaryValue?.toInt()?.toString() ?: "")
    }
    var sourceText by rememberSaveable { mutableStateOf(editingVital?.source ?: "Manual") }
    var noteText by rememberSaveable { mutableStateOf(editingVital?.note ?: "") }
    var measuredEpochMs by rememberSaveable {
        mutableStateOf(editingVital?.measuredEpochMs ?: System.currentTimeMillis())
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (editingVital != null) strings.get("vital_edit_title")
                else strings.get("add_measurement")
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableTypes.forEach { vt ->
                        val label = when (vt) {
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
                        FilterChip(
                            selected = selectedType == vt,
                            onClick = {
                                selectedType = vt
                                if (editingVital == null) {
                                    primaryText = ""
                                    secondaryText = ""
                                }
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag("vital_chip_${vt.value}")
                        )
                    }
                }

                // Unit-aware labels
                val primaryLabel = when (selectedType) {
                    VitalType.BLOOD_PRESSURE -> strings.get("systolic_bp")
                    VitalType.HEART_RATE -> "${strings.get("heart_rate")} (bpm)"
                    VitalType.BLOOD_GLUCOSE -> "${strings.get("blood_glucose")} (${if (glucoseUnit == "mmol_l") "mmol/L" else "mg/dL"})"
                    VitalType.TEMPERATURE -> "${strings.get("body_temperature")} (${if (tempUnit == "F") "°F" else "°C"})"
                    VitalType.SPO2 -> "${strings.get("oxygen_saturation")} (%)"
                    VitalType.WEIGHT -> "${strings.get("body_weight")} ($weightUnit)"
                    VitalType.HEIGHT -> "${strings.get("vital_height")} (cm)"
                    VitalType.BMI -> "${strings.get("vital_bmi")} (kg/m²)"
                    VitalType.SLEEP_HOURS -> "${strings.get("vital_sleep")} (${strings.get("hours_short")})"
                }

                OutlinedTextField(
                    value = primaryText,
                    onValueChange = { primaryText = it },
                    label = { Text(primaryLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("vital_primary_input")
                )

                if (selectedType == VitalType.BLOOD_PRESSURE) {
                    OutlinedTextField(
                        value = secondaryText,
                        onValueChange = { secondaryText = it },
                        label = { Text(strings.get("diastolic_bp")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("vital_secondary_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(RegionalFormatter.formatShortDate(measuredEpochMs, strings.language))
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(RegionalFormatter.formatTime(measuredEpochMs, use24Hour, strings.language))
                    }
                }

                OutlinedTextField(
                    value = sourceText,
                    onValueChange = { sourceText = it },
                    label = { Text(strings.get("measurement_source")) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text(strings.get("notes_optional")) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = strings.get("med_decisions_doctor_disclaimer"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val validated = VitalInputValidator.validateAndNormalize(
                        typeRaw = selectedType.value,
                        primaryRaw = primaryText,
                        secondaryRaw = secondaryText,
                        tempUnit = tempUnit,
                        glucoseUnit = glucoseUnit,
                        weightUnit = weightUnit
                    ) ?: return@Button
                    val canonicalPrimary = validated.canonicalPrimary
                    val cleanSecondary = validated.canonicalSecondary
                    val canonicalUnit = validated.unit
                    val exceeded = when (selectedType) {
                        VitalType.BLOOD_PRESSURE -> canonicalPrimary > patient.bpSysMax || (cleanSecondary ?: 0.0) > patient.bpDiaMax
                        VitalType.BLOOD_GLUCOSE -> canonicalPrimary > patient.glucoseMaxMgDl
                        VitalType.SPO2 -> canonicalPrimary < patient.spo2Min
                        VitalType.TEMPERATURE -> canonicalPrimary > patient.tempMaxC
                        else -> false
                    }
                    onSave(
                        editingVital?.id,
                        selectedType.value,
                        canonicalPrimary.coerceIn(0.0, 2000.0),
                        cleanSecondary?.coerceIn(0.0, 500.0),
                        canonicalUnit,
                        sourceText.trim().ifBlank { "Manual" },
                        noteText.trim(),
                        exceeded,
                        measuredEpochMs
                    )
                },
                modifier = Modifier.testTag("vital_save_button")
            ) {
                Text(strings.get("save"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.get("cancel")) }
        }
    )

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = measuredEpochMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                Button(
                    onClick = {
                        dateState.selectedDateMillis?.let { pickedUtc ->
                            measuredEpochMs = combineDateAndTimeEpochMs(pickedUtc, measuredEpochMs)
                        }
                        showDatePicker = false
                    }
                ) { Text(strings.get("save")) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(strings.get("cancel")) }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        val cal = remember(measuredEpochMs) { Calendar.getInstance().apply { timeInMillis = measuredEpochMs } }
        val timeState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = use24Hour
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(strings.get("time")) },
            text = { Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(state = timeState) } },
            confirmButton = {
                Button(
                    onClick = {
                        measuredEpochMs = Calendar.getInstance().apply {
                            timeInMillis = measuredEpochMs
                            set(Calendar.HOUR_OF_DAY, timeState.hour)
                            set(Calendar.MINUTE, timeState.minute)
                        }.timeInMillis
                        showTimePicker = false
                    }
                ) { Text(strings.get("save")) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(strings.get("cancel")) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SymptomMoodEntryDialog(
    editingLog: SymptomMoodLog?,
    use24Hour: Boolean,
    onSave: (SymptomMoodLog) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    var selectedMood by rememberSaveable { mutableStateOf(editingLog?.mood?.ifBlank { "normal" } ?: "good") }
    var selectedSymptoms by rememberSaveable { mutableStateOf(editingLog?.symptoms ?: emptyList()) }
    var otherText by rememberSaveable { mutableStateOf(editingLog?.otherSymptomText ?: "") }
    var severityFloat by rememberSaveable { mutableFloatStateOf((editingLog?.severity ?: 2L).toFloat()) }
    var noteText by rememberSaveable { mutableStateOf(editingLog?.note ?: "") }
    var recordedEpochMs by rememberSaveable { mutableStateOf(editingLog?.recordedEpochMs ?: System.currentTimeMillis()) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (editingLog != null) strings.get("symptom_edit_title")
                else strings.get("symptom_add_button")
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.get("symptom_mood_prompt"), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MOOD_OPTIONS.forEach { (moodId, labelKey, icon) ->
                        val selected = selectedMood == moodId
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(
                                if (selected) 2.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedMood = moodId }
                                .testTag("mood_option_$moodId")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(icon, contentDescription = strings.get(labelKey), modifier = Modifier.size(18.dp))
                                Text(strings.get(labelKey), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                Text(strings.get("symptom_tags_optional"), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SYMPTOM_OPTIONS.forEach { sym ->
                        val active = sym in selectedSymptoms
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedSymptoms = if (active) selectedSymptoms - sym else selectedSymptoms + sym
                            },
                            label = { Text(strings.get("sym_$sym")) },
                            modifier = Modifier.testTag("symptom_tag_$sym")
                        )
                    }
                }

                if ("other" in selectedSymptoms) {
                    OutlinedTextField(
                        value = otherText,
                        onValueChange = { otherText = it },
                        label = { Text(strings.get("symptom_other_label")) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = strings.get("symptom_severity_label", severityFloat.roundToInt().coerceIn(1, 5)),
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = severityFloat,
                    onValueChange = { severityFloat = it },
                    valueRange = 1f..5f,
                    steps = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(RegionalFormatter.formatShortDate(recordedEpochMs, strings.language))
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(RegionalFormatter.formatTime(recordedEpochMs, use24Hour, strings.language))
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text(strings.get("notes_optional")) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("symptom_note_input")
                )
                Text(
                    text = strings.get("symptom_disclaimer"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val base = editingLog ?: SymptomMoodLog()
                    onSave(
                        base.copy(
                            mood = selectedMood,
                            symptoms = selectedSymptoms,
                            otherSymptomText = if ("other" in selectedSymptoms) otherText.trim() else "",
                            severity = severityFloat.roundToInt().toLong().coerceIn(1L, 5L),
                            recordedEpochMs = recordedEpochMs,
                            note = noteText.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("symptom_save_button")
            ) {
                Text(strings.get("save"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.get("cancel")) }
        }
    )

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = recordedEpochMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                Button(
                    onClick = {
                        dateState.selectedDateMillis?.let { pickedUtc ->
                            recordedEpochMs = combineDateAndTimeEpochMs(pickedUtc, recordedEpochMs)
                        }
                        showDatePicker = false
                    }
                ) { Text(strings.get("save")) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(strings.get("cancel")) }
            }
        ) { DatePicker(state = dateState) }
    }

    if (showTimePicker) {
        val cal = remember(recordedEpochMs) { Calendar.getInstance().apply { timeInMillis = recordedEpochMs } }
        val timeState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = use24Hour
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(strings.get("time")) },
            text = { Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(state = timeState) } },
            confirmButton = {
                Button(
                    onClick = {
                        recordedEpochMs = Calendar.getInstance().apply {
                            timeInMillis = recordedEpochMs
                            set(Calendar.HOUR_OF_DAY, timeState.hour)
                            set(Calendar.MINUTE, timeState.minute)
                        }.timeInMillis
                        showTimePicker = false
                    }
                ) { Text(strings.get("save")) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(strings.get("cancel")) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppointmentEditorDialog(
    initial: Appointment?,
    use24Hour: Boolean,
    onSave: (Appointment) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var doctor by rememberSaveable { mutableStateOf(initial?.doctorName ?: "") }
    var clinic by rememberSaveable { mutableStateOf(initial?.clinicName ?: "") }
    var address by rememberSaveable { mutableStateOf(initial?.address ?: "") }
    var specialty by rememberSaveable { mutableStateOf(initial?.specialty ?: "") }
    var notes by rememberSaveable { mutableStateOf(initial?.notes ?: "") }
    var questions by rememberSaveable { mutableStateOf(initial?.questions ?: "") }
    var nextCheckup by rememberSaveable { mutableStateOf(initial?.nextCheckupDate ?: "") }
    var reminderEnabled by rememberSaveable { mutableStateOf(initial?.reminderEnabled ?: true) }
    var completed by rememberSaveable { mutableStateOf(initial?.completed ?: false) }
    var epochMs by rememberSaveable {
        mutableStateOf(initial?.appointmentEpochMs ?: (System.currentTimeMillis() + 3L * 24L * 3600_000L))
    }
    var checklistItems by remember {
        mutableStateOf(initial?.prepChecklist ?: emptyList())
    }
    var newChecklistInput by rememberSaveable { mutableStateOf("") }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial == null) strings.get("add_appointment") else strings.get("appt_edit_title"))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = doctor,
                    onValueChange = { doctor = it },
                    label = { Text(strings.get("doctor_name")) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("appt_doctor_input")
                )
                OutlinedTextField(
                    value = clinic,
                    onValueChange = { clinic = it },
                    label = { Text(strings.get("clinic_name")) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("appt_clinic_input")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(strings.get("appt_address_optional")) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = specialty,
                    onValueChange = { specialty = it },
                    label = { Text(strings.get("specialty")) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(RegionalFormatter.formatShortDate(epochMs, strings.language))
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(RegionalFormatter.formatTime(epochMs, use24Hour, strings.language))
                    }
                }
                OutlinedTextField(
                    value = nextCheckup,
                    onValueChange = { nextCheckup = it },
                    label = { Text(strings.get("next_checkup_optional")) },
                    placeholder = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = questions,
                    onValueChange = { questions = it },
                    label = { Text(strings.get("appt_questions_label")) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.get("notes_optional")) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(strings.get("appt_prep_checklist"), style = MaterialTheme.typography.labelLarge)
                checklistItems.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = item.checked,
                            onCheckedChange = { checked ->
                                checklistItems = checklistItems.map {
                                    if (it.id == item.id) it.copy(checked = checked) else it
                                }
                            }
                        )
                        Text(item.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { checklistItems = checklistItems.filterNot { it.id == item.id } }) {
                            Icon(Icons.Filled.Delete, contentDescription = strings.get("delete"), modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newChecklistInput,
                        onValueChange = { newChecklistInput = it },
                        placeholder = { Text(strings.get("appt_checklist_hint")) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val clean = newChecklistInput.trim()
                            if (clean.isNotEmpty() && checklistItems.size < 25) {
                                checklistItems = checklistItems + AppointmentChecklistItem(
                                    id = "chk_${UUID.randomUUID().toString().take(6)}",
                                    label = clean,
                                    checked = false
                                )
                                newChecklistInput = ""
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = strings.get("appt_add_checklist_item"))
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.get("enable_reminders"), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.get("appt_completed_label"), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = completed, onCheckedChange = { completed = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (doctor.isBlank()) return@Button
                    val base = initial ?: Appointment()
                    onSave(
                        base.copy(
                            doctorName = doctor.trim(),
                            clinicName = clinic.trim().ifBlank { "Clinic" },
                            address = address.trim(),
                            specialty = specialty.trim().ifBlank { "General" },
                            appointmentEpochMs = epochMs,
                            nextCheckupDate = nextCheckup.trim(),
                            notes = notes.trim(),
                            questions = questions.trim(),
                            prepChecklist = checklistItems,
                            reminderEnabled = reminderEnabled,
                            completed = completed
                        )
                    )
                },
                modifier = Modifier.testTag("appt_save_button")
            ) {
                Text(strings.get("save"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.get("cancel")) }
        }
    )

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = epochMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                Button(
                    onClick = {
                        dateState.selectedDateMillis?.let { pickedUtc ->
                            epochMs = combineDateAndTimeEpochMs(pickedUtc, epochMs)
                        }
                        showDatePicker = false
                    }
                ) { Text(strings.get("save")) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(strings.get("cancel")) }
            }
        ) { DatePicker(state = dateState) }
    }

    if (showTimePicker) {
        val cal = remember(epochMs) { Calendar.getInstance().apply { timeInMillis = epochMs } }
        val timeState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = use24Hour
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(strings.get("time")) },
            text = { Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(state = timeState) } },
            confirmButton = {
                Button(
                    onClick = {
                        epochMs = Calendar.getInstance().apply {
                            timeInMillis = epochMs
                            set(Calendar.HOUR_OF_DAY, timeState.hour)
                            set(Calendar.MINUTE, timeState.minute)
                        }.timeInMillis
                        showTimePicker = false
                    }
                ) { Text(strings.get("save")) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(strings.get("cancel")) }
            }
        )
    }
}

@Composable
internal fun ThresholdsDialog(
    patient: PatientProfile,
    tempUnit: String,
    glucoseUnit: String,
    onSave: (bpSysMax: Long, bpDiaMax: Long, glucoseMax: Long, spo2Min: Long, tempMax: Double) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var sysText by rememberSaveable { mutableStateOf(patient.bpSysMax.toString()) }
    var diaText by rememberSaveable { mutableStateOf(patient.bpDiaMax.toString()) }
    var gluText by rememberSaveable {
        val v = if (glucoseUnit == "mmol_l") RegionalFormatter.mgDlToMmolL(patient.glucoseMaxMgDl.toDouble()) else patient.glucoseMaxMgDl.toDouble()
        mutableStateOf(if (glucoseUnit == "mmol_l") String.format(Locale.US, "%.1f", v) else v.toInt().toString())
    }
    var spo2Text by rememberSaveable { mutableStateOf(patient.spo2Min.toString()) }
    var tempText by rememberSaveable {
        val v = if (tempUnit == "F") RegionalFormatter.celsiusToFahrenheit(patient.tempMaxC) else patient.tempMaxC
        mutableStateOf(String.format(Locale.US, "%.1f", v))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.get("personal_thresholds")) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = sysText, onValueChange = { sysText = it }, label = { Text("${strings.get("systolic_bp")} (mmHg)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp))
                OutlinedTextField(value = diaText, onValueChange = { diaText = it }, label = { Text("${strings.get("diastolic_bp")} (mmHg)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp))
                OutlinedTextField(value = gluText, onValueChange = { gluText = it }, label = { Text("${strings.get("blood_glucose")} (${if (glucoseUnit == "mmol_l") "mmol/L" else "mg/dL"})") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), shape = RoundedCornerShape(14.dp))
                OutlinedTextField(value = spo2Text, onValueChange = { spo2Text = it }, label = { Text("${strings.get("oxygen_saturation")} min %") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp))
                OutlinedTextField(value = tempText, onValueChange = { tempText = it }, label = { Text("${strings.get("body_temperature")} max (${if (tempUnit == "F") "°F" else "°C"})") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), shape = RoundedCornerShape(14.dp))
                HealthSourcesLinks()
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sys = sysText.toLongOrNull() ?: patient.bpSysMax
                    val dia = diaText.toLongOrNull() ?: patient.bpDiaMax
                    val rawGlu = gluText.replace(",", ".").toDoubleOrNull()
                    val glu = if (rawGlu != null) (if (glucoseUnit == "mmol_l") (rawGlu * 18.018).toLong() else rawGlu.toLong()) else patient.glucoseMaxMgDl
                    val spo2 = spo2Text.toLongOrNull() ?: patient.spo2Min
                    val rawTemp = tempText.replace(",", ".").toDoubleOrNull()
                    val temp = if (rawTemp != null) (if (tempUnit == "F") RegionalFormatter.fahrenheitToCelsius(rawTemp) else rawTemp) else patient.tempMaxC
                    onSave(sys, dia, glu, spo2, temp)
                }
            ) { Text(strings.get("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.get("cancel")) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CustomPdfReportDialog(
    initialPreVisit: Boolean,
    uiMode: UiMode,
    onGenerate: (ReportConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var selectedRangeDays by rememberSaveable { mutableStateOf(if (initialPreVisit) 30 else 30) }
    var customStartMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var customEndMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var showDateRangePicker by rememberSaveable { mutableStateOf(false) }

    var includeMedicationStats by rememberSaveable { mutableStateOf(true) }
    var includeVitals by rememberSaveable { mutableStateOf(true) }
    var includeCharts by rememberSaveable { mutableStateOf(true) }
    var includeSymptomsMood by rememberSaveable { mutableStateOf(true) }
    var includeRoutines by rememberSaveable { mutableStateOf(true) }
    var includeAppointments by rememberSaveable { mutableStateOf(true) }
    var includePersonalNotes by rememberSaveable { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initialPreVisit) strings.get("pre_visit_summary")
                else strings.get("report_customize_title")
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(strings.get("report_date_range"), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7, 30, 90).forEach { days ->
                        FilterChip(
                            selected = customStartMs == null && selectedRangeDays == days,
                            onClick = {
                                selectedRangeDays = days
                                customStartMs = null
                                customEndMs = null
                            },
                            label = { Text(strings.get("range_${days}d")) }
                        )
                    }
                    FilterChip(
                        selected = customStartMs != null,
                        onClick = { showDateRangePicker = true },
                        label = { Text(strings.get("range_custom")) }
                    )
                }
                if (customStartMs != null && customEndMs != null) {
                    Text(
                        text = "${RegionalFormatter.formatShortDate(customStartMs!!, strings.language)} – ${RegionalFormatter.formatShortDate(customEndMs!!, strings.language)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(strings.get("report_sections_label"), style = MaterialTheme.typography.labelLarge)
                ReportSectionToggle(strings.get("health_section_med_stats"), includeMedicationStats) { includeMedicationStats = it }
                ReportSectionToggle(strings.get("health_section_measurements"), includeVitals) { includeVitals = it }
                ReportSectionToggle(strings.get("report_include_charts"), includeCharts) { includeCharts = it }
                ReportSectionToggle(strings.get("health_section_symptoms"), includeSymptomsMood) { includeSymptomsMood = it }
                ReportSectionToggle(strings.get("health_section_routines"), includeRoutines) { includeRoutines = it }
                ReportSectionToggle(strings.get("health_section_appointments"), includeAppointments) { includeAppointments = it }
                ReportSectionToggle(strings.get("report_include_notes"), includePersonalNotes) { includePersonalNotes = it }

                Text(
                    text = strings.get("pre_visit_disclaimer"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onGenerate(
                        ReportConfig(
                            rangeDays = selectedRangeDays,
                            startEpochMs = customStartMs,
                            endEpochMs = customEndMs,
                            isPreVisit30Day = initialPreVisit && customStartMs == null,
                            includeMedicationStats = includeMedicationStats,
                            includeVitals = includeVitals,
                            includeCharts = includeCharts,
                            includeSymptomsMood = includeSymptomsMood,
                            includeRoutines = includeRoutines,
                            includeAppointments = includeAppointments,
                            includePersonalNotes = includePersonalNotes
                        )
                    )
                },
                modifier = Modifier.heightIn(min = SoftCareMetrics.buttonMinHeight(uiMode)).testTag("generate_custom_pdf_button")
            ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(strings.get("share_pdf"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.get("cancel")) }
        }
    )

    if (showDateRangePicker) {
        val rangeState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                Button(
                    onClick = {
                        val s = rangeState.selectedStartDateMillis
                        val e = rangeState.selectedEndDateMillis ?: s
                        if (s != null && e != null) {
                            customStartMs = minOf(s, e)
                            customEndMs = maxOf(s, e) + 24L * 3600_000L - 1L
                        }
                        showDateRangePicker = false
                    }
                ) { Text(strings.get("save")) }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) { Text(strings.get("cancel")) }
            }
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.height(420.dp))
        }
    }
}

@Composable
private fun ReportSectionToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

internal fun combineDateAndTimeEpochMs(pickedDateUtcMs: Long, baseTimeEpochMs: Long): Long {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = pickedDateUtcMs
    }
    val baseCal = Calendar.getInstance().apply {
        timeInMillis = baseTimeEpochMs
    }
    return Calendar.getInstance().apply {
        set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
        set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
        set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
        set(Calendar.HOUR_OF_DAY, baseCal.get(Calendar.HOUR_OF_DAY))
        set(Calendar.MINUTE, baseCal.get(Calendar.MINUTE))
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
