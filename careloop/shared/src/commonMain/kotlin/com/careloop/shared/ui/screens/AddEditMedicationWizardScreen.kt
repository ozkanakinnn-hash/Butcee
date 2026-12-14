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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import com.careloop.shared.logic.DrugCatalog
import com.careloop.shared.logic.DrugEntry
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val DOSAGE_UNITS = listOf("mg", "mcg", "g", "ml", "IU", "tablet", "drop", "puff")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditMedicationWizardScreen(
    initial: Medication?,
    uiMode: UiMode,
    use24Hour: Boolean,
    onSave: (Medication) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val btnHeight = SoftCareMetrics.buttonMinHeight(uiMode)

    val initialDosageValue = remember(initial?.id) {
        val raw = initial?.dosage?.trim().orEmpty()
        val unit = initial?.dosageUnit?.trim().orEmpty()
        if (unit.isNotEmpty() && raw.endsWith(" $unit", ignoreCase = true)) {
            raw.dropLast(unit.length + 1).trim()
        } else {
            raw
        }
    }

    var currentStep by rememberSaveable { mutableIntStateOf(1) }
    val focusManager = LocalFocusManager.current
    val dosageFocus = remember { FocusRequester() }
    var pickedDrug by remember { mutableStateOf<DrugEntry?>(null) }
    var errorKeys by remember { mutableStateOf<List<String>>(emptyList()) }

    // Step 1 fields
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var dosageValue by rememberSaveable { mutableStateOf(initialDosageValue) }
    var dosageUnit by rememberSaveable { mutableStateOf(initial?.dosageUnit?.ifBlank { "mg" } ?: "mg") }
    var medType by rememberSaveable { mutableStateOf(initial?.medType?.ifBlank { "tablet" } ?: "tablet") }
    var photoUri by rememberSaveable { mutableStateOf(initial?.photoUri ?: "") }
    var barcodeRaw by rememberSaveable { mutableStateOf(initial?.barcodeRaw ?: "") }
    var barcodeFormat by rememberSaveable { mutableStateOf(initial?.barcodeFormat ?: "") }
    var showBarcodeScanner by rememberSaveable { mutableStateOf(false) }

    // Step 2 fields
    var freq by rememberSaveable { mutableStateOf(initial?.frequencyType?.ifBlank { "daily" } ?: "daily") }
    var selectedDays by rememberSaveable {
        mutableStateOf(
            (initial?.daysOfWeek?.map { it.toInt() }?.filter { it in 1..7 } ?: listOf(1, 2, 3, 4, 5, 6, 7))
                .ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) }
        )
    }
    var scheduledTimes by rememberSaveable {
        mutableStateOf(
            when {
                initial != null -> initial.scheduledTimes
                else -> listOf("09:00")
            }
        )
    }
    var manualTimeInput by rememberSaveable { mutableStateOf("") }
    var startDate by rememberSaveable {
        mutableStateOf(initial?.startDate?.ifBlank { RegionalFormatter.todayDateKey() } ?: RegionalFormatter.todayDateKey())
    }
    var endDate by rememberSaveable { mutableStateOf(initial?.endDate ?: "") }
    var instructions by rememberSaveable { mutableStateOf(initial?.instructions ?: "") }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var datePickerTarget by rememberSaveable { mutableStateOf<String?>(null) } // "start" | "end" | "expiry"

    // Step 3 fields
    var shapeType by rememberSaveable {
        mutableStateOf(initial?.shapeType?.ifBlank { MedicationAppearanceCatalog.defaultShapeForType(medType) } ?: "pill_oval")
    }
    var shapeCustomized by rememberSaveable { mutableStateOf(initial != null) }
    var colorToken by rememberSaveable { mutableStateOf(initial?.colorToken?.ifBlank { "teal" } ?: "teal") }
    var appearanceTag by rememberSaveable { mutableStateOf(initial?.appearanceTag ?: "") }

    // Step 4 fields
    var boxCountText by rememberSaveable { mutableStateOf((initial?.boxCount ?: 1L).toString()) }
    var unitsPerBoxText by rememberSaveable { mutableStateOf((initial?.unitsPerBox ?: 30L).toString()) }
    var stockText by rememberSaveable { mutableStateOf((initial?.stockQuantity ?: 30L).toString()) }
    var thresholdText by rememberSaveable { mutableStateOf((initial?.lowStockThreshold ?: 5L).toString()) }
    var doseAmountText by rememberSaveable { mutableStateOf((initial?.doseAmountPerIntake ?: 1L).toString()) }
    var expiryDate by rememberSaveable { mutableStateOf(initial?.expiryDate ?: "") }
    var batchNumber by rememberSaveable { mutableStateOf(initial?.batchNumber ?: "") }
    var lotsState by remember(initial?.id) {
        mutableStateOf(
            if (initial != null && initial.lots.isNotEmpty()) {
                MedicationStockMath.effectiveLots(initial)
            } else {
                emptyList()
            }
        )
    }
    var newLotQtyText by rememberSaveable { mutableStateOf("") }
    var newLotExpiry by rememberSaveable { mutableStateOf("") }
    var newLotBatch by rememberSaveable { mutableStateOf("") }
    var reminderEnabled by rememberSaveable { mutableStateOf(initial?.reminderEnabled ?: true) }
    var notifyCaregiverOnMiss by rememberSaveable { mutableStateOf(initial?.notifyCaregiverOnMiss ?: true) }
    var escalationText by rememberSaveable { mutableStateOf((initial?.escalationMinutes ?: 30L).toString()) }

    val pickPhoto: () -> Unit = { Host.bridge?.pickImage { path -> if (path != null) photoUri = path } }

    BackHandler {
        when {
            showTimePicker -> showTimePicker = false
            datePickerTarget != null -> datePickerTarget = null
            showBarcodeScanner -> showBarcodeScanner = false
            currentStep > 1 -> {
                errorKeys = emptyList()
                currentStep -= 1
            }
            else -> onDismiss()
        }
    }

    fun buildCombinedDosage(): String {
        val cleanVal = dosageValue.trim()
        val cleanUnit = dosageUnit.trim()
        return when {
            cleanUnit.isEmpty() -> cleanVal
            cleanVal.endsWith(" $cleanUnit", ignoreCase = true) || cleanVal.equals(cleanUnit, ignoreCase = true) -> cleanVal
            else -> "$cleanVal $cleanUnit".trim()
        }
    }

    fun validateAndAdvanceOrSave() {
        when (currentStep) {
            1 -> {
                val res = MedicationWizardValidator.validateStep1(name, dosageValue)
                errorKeys = res.errorKeys
                if (res.isValid) currentStep = 2
            }
            2 -> {
                val res = MedicationWizardValidator.validateStep2(
                    frequencyType = freq,
                    daysOfWeek = selectedDays,
                    times = scheduledTimes,
                    manualTimeRaw = manualTimeInput,
                    startDate = startDate,
                    endDate = endDate
                )
                errorKeys = res.errorKeys
                if (res.isValid) {
                    if (manualTimeInput.isNotBlank()) {
                        scheduledTimes = res.normalizedTimes
                        manualTimeInput = ""
                    } else {
                        scheduledTimes = res.normalizedTimes
                    }
                    currentStep = 3
                }
            }
            3 -> {
                errorKeys = emptyList()
                currentStep = 4
            }
            4 -> {
                val parsedStock = stockText.toLongOrNull()
                val parsedDoseAmount = doseAmountText.toLongOrNull()
                val res = MedicationWizardValidator.validateStep4(
                    stockQuantity = parsedStock,
                    doseAmountPerIntake = parsedDoseAmount,
                    expiryDate = expiryDate
                )
                errorKeys = res.errorKeys
                if (res.isValid) {
                    val resolvedDays = if (freq == "weekly") {
                        selectedDays.map { it.toLong() }
                    } else {
                        listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L)
                    }
                    val safeStock = (parsedStock ?: 30L).coerceIn(0L, 10000L)
                    val safeBoxCount = (boxCountText.toLongOrNull() ?: 1L).coerceIn(0L, 100L)
                    val safeUnitsPerBox = (unitsPerBoxText.toLongOrNull() ?: 30L).coerceIn(1L, 1000L)
                    val normalizedCleanExp = MedicationStockMath.normalizeDigitsToAscii(expiryDate).trim()
                    val cleanBatch = batchNumber.trim().take(40)
                    val resolvedLots = if (lotsState.isNotEmpty()) {
                        lotsState
                    } else if (safeStock > 0L || normalizedCleanExp.isNotBlank() || cleanBatch.isNotBlank()) {
                        listOf(
                            MedicationLot(
                                lotId = "lot_default",
                                quantity = safeStock,
                                expiryDate = normalizedCleanExp,
                                batchNumber = cleanBatch,
                                addedEpochMs = System.currentTimeMillis(),
                                boxCount = safeBoxCount,
                                unitsPerBox = safeUnitsPerBox
                            )
                        )
                    } else {
                        emptyList()
                    }
                    val lotSummary = MedicationStockMath.summarizeLots(resolvedLots, normalizedCleanExp, cleanBatch)
                    val finalStock = if (lotsState.isNotEmpty()) lotSummary.totalQuantity else safeStock
                    val base = initial ?: Medication()
                    onSave(
                        base.copy(
                            name = name.trim(),
                            dosage = buildCombinedDosage(),
                            dosageUnit = dosageUnit,
                            medType = medType,
                            shapeType = shapeType,
                            colorToken = colorToken,
                            appearanceTag = appearanceTag.trim(),
                            frequencyType = freq,
                            scheduledTimes = scheduledTimes,
                            daysOfWeek = resolvedDays,
                            startDate = MedicationStockMath.normalizeDigitsToAscii(startDate).trim(),
                            endDate = MedicationStockMath.normalizeDigitsToAscii(endDate).trim(),
                            instructions = instructions.trim(),
                            photoUri = photoUri,
                            boxCount = safeBoxCount,
                            unitsPerBox = safeUnitsPerBox,
                            stockQuantity = finalStock,
                            lowStockThreshold = (thresholdText.toLongOrNull() ?: 5L).coerceIn(0L, 500L),
                            doseAmountPerIntake = (parsedDoseAmount ?: 1L).coerceIn(1L, 50L),
                            expiryDate = lotSummary.nearestExpiryDate.ifBlank { normalizedCleanExp },
                            batchNumber = lotSummary.nearestBatchNumber.ifBlank { cleanBatch },
                            lots = resolvedLots,
                            barcodeRaw = barcodeRaw.trim(),
                            barcodeFormat = barcodeFormat.trim(),
                            reminderEnabled = reminderEnabled,
                            notifyCaregiverOnMiss = notifyCaregiverOnMiss,
                            escalationMinutes = (escalationText.toLongOrNull() ?: 30L).coerceIn(5L, 240L),
                            active = true,
                            archived = false,
                            archivedAtEpochMs = 0L
                        )
                    )
                }
            }
        }
    }

    val stepTitle = when (currentStep) {
        1 -> strings.get("wizard_step_1_title")
        2 -> strings.get("wizard_step_2_title")
        3 -> strings.get("wizard_step_3_title")
        else -> strings.get("wizard_step_4_title")
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().testTag("med_wizard_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (initial == null) strings.get("add_medication") else strings.get("edit_medication"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${strings.get("wizard_step_counter", currentStep, 4)} • $stepTitle",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (currentStep > 1) {
                                errorKeys = emptyList()
                                currentStep -= 1
                            } else {
                                onDismiss()
                            }
                        },
                        modifier = Modifier.size(48.dp).testTag("wizard_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.get("back"))
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            if (currentStep > 1) {
                                errorKeys = emptyList()
                                currentStep -= 1
                            } else {
                                onDismiss()
                            }
                        },
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = btnHeight)
                            .testTag("wizard_prev_button")
                    ) {
                        Text(
                            text = if (currentStep > 1) strings.get("back") else strings.get("cancel"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = {
                            // Klavye kapanır; doz gibi alanlar ve hata iletisi görünür kalır
                            focusManager.clearFocus()
                            validateAndAdvanceOrSave()
                        },
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = btnHeight)
                            .testTag(if (currentStep == 4) "save_medication_button" else "wizard_next_button")
                    ) {
                        Text(
                            text = if (currentStep == 4) strings.get("save") else strings.get("next"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (currentStep < 4) {
                            Spacer(Modifier.size(6.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        } else {
                            Spacer(Modifier.size(6.dp))
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    ) { padding ->
        CareLoopAtmosphericBackground(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .align(Alignment.CenterHorizontally)
            ) {
                LinearProgressIndicator(
                    progress = { currentStep / 4f },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = ext.ringTrack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                )

                if (errorKeys.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag("wizard_error_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            errorKeys.distinct().forEach { key ->
                                Text(
                                    text = strings.get(key),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "med_wizard_step_anim",
                    modifier = Modifier.weight(1f)
                ) { step ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (step) {
                            1 -> {
                                CareLoopCard {
                                    Text(strings.get("med_name"), style = MaterialTheme.typography.labelLarge)
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = name,
                                        onValueChange = { name = it; pickedDrug = null },
                                        placeholder = { Text(strings.get("wizard_med_name_hint")) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                        keyboardActions = KeyboardActions(onNext = { dosageFocus.requestFocus() }),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("med_name_input")
                                    )
                                    val suggestions = remember(name, pickedDrug) {
                                        if (pickedDrug != null) emptyList() else DrugCatalog.search(name)
                                            .filterNot { it.name.equals(name.trim(), ignoreCase = true) && it.strengths.size <= 1 }
                                    }
                                    if (suggestions.isNotEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(strings.get("med_suggest_title"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        suggestions.forEach { d ->
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        name = d.name
                                                        pickedDrug = d
                                                        medType = d.medType
                                                        if (!shapeCustomized) shapeType = MedicationAppearanceCatalog.defaultShapeForType(d.medType)
                                                        if (d.strengths.size == 1) {
                                                            val (v, u) = DrugCatalog.splitStrength(d.strengths.first())
                                                            dosageValue = v
                                                            if (u in DOSAGE_UNITS) dosageUnit = u
                                                            focusManager.clearFocus()
                                                        } else {
                                                            if (d.strengths.isEmpty()) {
                                                                dosageValue = ""
                                                                dosageUnit = d.defaultUnit
                                                                dosageFocus.requestFocus()
                                                            } else {
                                                                focusManager.clearFocus()
                                                            }
                                                        }
                                                    }
                                                    .padding(vertical = 8.dp)
                                                    .testTag("med_suggestion_${d.name}")
                                            ) {
                                                Text(d.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    (listOf(d.ingredient) + d.strengths.take(4)).joinToString(" • "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    val picked = pickedDrug
                                    if (picked != null && picked.strengths.size > 1) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(strings.get("med_strength_pick"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(4.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            picked.strengths.forEach { st ->
                                                val (v, u) = DrugCatalog.splitStrength(st)
                                                FilterChip(
                                                    selected = dosageValue == v && dosageUnit == u,
                                                    onClick = {
                                                        dosageValue = v
                                                        if (u in DOSAGE_UNITS) dosageUnit = u
                                                    },
                                                    label = { Text(st) },
                                                    modifier = Modifier.testTag("med_strength_chip_$st")
                                                )
                                            }
                                        }
                                    }
                                    if (picked != null) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(strings.get("med_suggest_note"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Text(strings.get("dosage"), style = MaterialTheme.typography.labelLarge)
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = dosageValue,
                                        onValueChange = { dosageValue = it },
                                        placeholder = { Text("500") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth().focusRequester(dosageFocus).testTag("med_dosage_input")
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(strings.get("wizard_dosage_unit"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        DOSAGE_UNITS.forEach { unit ->
                                            val label = when (unit) {
                                                "tablet" -> strings.get("unit_tablet")
                                                "drop" -> strings.get("unit_drop")
                                                "puff" -> strings.get("unit_puff")
                                                else -> unit
                                            }
                                            FilterChip(
                                                selected = dosageUnit == unit,
                                                onClick = { dosageUnit = unit },
                                                label = { Text(label) },
                                                modifier = Modifier.testTag("unit_chip_$unit")
                                            )
                                        }
                                    }
                                }

                                CareLoopCard {
                                    Text(strings.get("wizard_med_type"), style = MaterialTheme.typography.labelLarge)
                                    Spacer(Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        MedicationAppearanceCatalog.medTypes.forEach { type ->
                                            FilterChip(
                                                selected = medType == type,
                                                onClick = {
                                                    medType = type
                                                    if (!shapeCustomized) {
                                                        shapeType = MedicationAppearanceCatalog.defaultShapeForType(type)
                                                    }
                                                },
                                                label = { Text(strings.get("med_type_$type")) },
                                                modifier = Modifier.testTag("med_type_chip_$type")
                                            )
                                        }
                                    }
                                }

                                CareLoopCard(containerColor = ext.mintContainer.copy(alpha = 0.45f)) {
                                    Text(strings.get("wizard_scan_and_photo_title"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        FilledTonalButton(
                                            onClick = { showBarcodeScanner = true },
                                            shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = btnHeight)
                                                .testTag("wizard_scan_barcode_button")
                                        ) {
                                            Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.size(6.dp))
                                            Text(strings.get("barcode_scan_button"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                pickPhoto()
                                            },
                                            shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = btnHeight)
                                                .testTag("wizard_pick_photo_button")
                                        ) {
                                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.size(6.dp))
                                            Text(strings.get("choose_photo"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    if (barcodeRaw.isNotBlank()) {
                                        Spacer(Modifier.height(10.dp))
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = strings.get("barcode_captured_label", barcodeFormat.ifBlank { "BARCODE" }),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Text(barcodeRaw, style = MaterialTheme.typography.bodySmall)
                                                }
                                                IconButton(
                                                    onClick = {
                                                        barcodeRaw = ""
                                                        barcodeFormat = ""
                                                    },
                                                    modifier = Modifier.size(40.dp)
                                                ) {
                                                    Icon(Icons.Filled.Close, contentDescription = strings.get("delete"))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            2 -> {
                                CareLoopCard {
                                    Text(strings.get("frequency"), style = MaterialTheme.typography.labelLarge)
                                    Spacer(Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        listOf("daily" to "freq_daily", "weekly" to "freq_weekly", "as_needed" to "freq_as_needed").forEach { (code, key) ->
                                            FilterChip(
                                                selected = freq == code,
                                                onClick = {
                                                    freq = code
                                                    if (code == "as_needed") {
                                                        scheduledTimes = emptyList()
                                                    } else if (scheduledTimes.isEmpty()) {
                                                        scheduledTimes = listOf("09:00")
                                                    }
                                                },
                                                label = { Text(strings.get(key)) },
                                                modifier = Modifier.testTag("freq_chip_$code")
                                            )
                                        }
                                    }

                                    if (freq == "weekly") {
                                        Spacer(Modifier.height(12.dp))
                                        Text(strings.get("select_days_of_week"), style = MaterialTheme.typography.labelMedium)
                                        Spacer(Modifier.height(6.dp))
                                        val dayLabels = remember(strings.language.code) {
                                            val sdf = SimpleDateFormat("EEE", strings.language.toJavaLocale())
                                            val cal = Calendar.getInstance(Locale.US)
                                            listOf(
                                                1 to Calendar.MONDAY,
                                                2 to Calendar.TUESDAY,
                                                3 to Calendar.WEDNESDAY,
                                                4 to Calendar.THURSDAY,
                                                5 to Calendar.FRIDAY,
                                                6 to Calendar.SATURDAY,
                                                7 to Calendar.SUNDAY
                                            ).map { (iso, calDay) ->
                                                cal.set(Calendar.DAY_OF_WEEK, calDay)
                                                iso to sdf.format(cal.time)
                                            }
                                        }
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            dayLabels.forEach { (isoDay, label) ->
                                                val isSelected = isoDay in selectedDays
                                                FilterChip(
                                                    selected = isSelected,
                                                    onClick = {
                                                        selectedDays = if (isSelected) {
                                                            if (selectedDays.size > 1) selectedDays - isoDay else selectedDays
                                                        } else {
                                                            (selectedDays + isoDay).distinct().sorted()
                                                        }
                                                    },
                                                    label = { Text(label) },
                                                    modifier = Modifier.testTag("med_weekday_$isoDay")
                                                )
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(14.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(strings.get("schedule_times"), style = MaterialTheme.typography.labelLarge)
                                        FilledTonalButton(
                                            onClick = { showTimePicker = true },
                                            shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("wizard_add_time_button")
                                        ) {
                                            Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.size(6.dp))
                                            Text(strings.get("add_time"))
                                        }
                                    }

                                    if (freq == "as_needed" && scheduledTimes.isEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = strings.get("wizard_as_needed_times_note"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else if (scheduledTimes.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            scheduledTimes.forEach { t ->
                                                InputChip(
                                                    selected = true,
                                                    onClick = {
                                                        if (freq == "as_needed" || scheduledTimes.size > 1) {
                                                            scheduledTimes = scheduledTimes - t
                                                        }
                                                    },
                                                    label = { Text(RegionalFormatter.formatTimeString(t, use24Hour, strings.language)) },
                                                    trailingIcon = {
                                                        if (freq == "as_needed" || scheduledTimes.size > 1) {
                                                            Icon(Icons.Filled.Close, contentDescription = strings.get("delete"), modifier = Modifier.size(16.dp))
                                                        }
                                                    },
                                                    modifier = Modifier.testTag("time_chip_$t")
                                                )
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = manualTimeInput,
                                            onValueChange = { manualTimeInput = it },
                                            label = { Text(strings.get("wizard_manual_time_label")) },
                                            placeholder = { Text("08:30") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f).testTag("med_times_input")
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                val (parsed, ok) = MedicationWizardValidator.parseStrictTimes(manualTimeInput)
                                                if (!ok || parsed.isEmpty()) {
                                                    errorKeys = listOf("med_err_invalid_time")
                                                } else {
                                                    errorKeys = emptyList()
                                                    scheduledTimes = (scheduledTimes + parsed).distinct().sorted()
                                                    manualTimeInput = ""
                                                }
                                            },
                                            enabled = manualTimeInput.isNotBlank(),
                                            shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                            modifier = Modifier.heightIn(min = 50.dp).testTag("wizard_apply_manual_time_button")
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = strings.get("add_time"))
                                        }
                                    }
                                }

                                CareLoopCard {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = startDate,
                                            onValueChange = { startDate = it },
                                            label = { Text(strings.get("start_date")) },
                                            placeholder = { Text("YYYY-MM-DD") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            trailingIcon = {
                                                IconButton(onClick = { datePickerTarget = "start" }) {
                                                    Icon(Icons.Filled.CalendarMonth, contentDescription = strings.get("start_date"))
                                                }
                                            },
                                            modifier = Modifier.weight(1f).testTag("wizard_start_date_input")
                                        )
                                        OutlinedTextField(
                                            value = endDate,
                                            onValueChange = { endDate = it },
                                            label = { Text(strings.get("end_date_optional")) },
                                            placeholder = { Text("YYYY-MM-DD") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            trailingIcon = {
                                                IconButton(onClick = { datePickerTarget = "end" }) {
                                                    Icon(Icons.Filled.CalendarMonth, contentDescription = strings.get("end_date_optional"))
                                                }
                                            },
                                            modifier = Modifier.weight(1f).testTag("wizard_end_date_input")
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    OutlinedTextField(
                                        value = instructions,
                                        onValueChange = { instructions = it },
                                        label = { Text(strings.get("instructions_optional")) },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("wizard_instructions_input")
                                    )
                                }
                            }

                            3 -> {
                                CareLoopCard(containerColor = ext.mintContainer.copy(alpha = 0.55f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        MedicationAppearanceBadge(
                                            shapeType = shapeType,
                                            colorToken = colorToken,
                                            photoUri = photoUri,
                                            contentDescriptionText = name,
                                            size = 68.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = name.ifBlank { strings.get("med_name") },
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = buildCombinedDosage().ifBlank { strings.get("dosage") },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            if (appearanceTag.isNotBlank()) {
                                                Text(
                                                    text = appearanceTag,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }

                                CareLoopCard {
                                    Text(strings.get("wizard_choose_shape"), style = MaterialTheme.typography.labelLarge)
                                    Spacer(Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        MedicationAppearanceCatalog.shapeTypes.forEach { shape ->
                                            val isSelected = shapeType == shape
                                            Surface(
                                                shape = RoundedCornerShape(18.dp),
                                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                border = BorderStroke(
                                                    width = if (isSelected) 2.dp else 1.dp,
                                                    color = if (isSelected) MaterialTheme.colorScheme.primary else ext.cardBorder
                                                ),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(18.dp))
                                                    .clickable {
                                                        shapeType = shape
                                                        shapeCustomized = true
                                                    }
                                                    .testTag("shape_option_$shape")
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    MedicationAppearanceBadge(
                                                        shapeType = shape,
                                                        colorToken = colorToken,
                                                        size = 42.dp
                                                    )
                                                    Text(
                                                        text = strings.get("shape_$shape"),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(14.dp))
                                    Text(strings.get("wizard_choose_color"), style = MaterialTheme.typography.labelLarge)
                                    Spacer(Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        MedicationAppearanceCatalog.colorTokens.forEach { token ->
                                            val selected = colorToken == token
                                            val swatch = MedicationAppearanceCatalog.resolveColor(token)
                                            FilterChip(
                                                selected = selected,
                                                onClick = { colorToken = token },
                                                leadingIcon = {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clip(CircleShape)
                                                            .background(swatch)
                                                    ) {
                                                        if (selected) {
                                                            Icon(
                                                                Icons.Filled.Check,
                                                                contentDescription = null,
                                                                tint = Color.White,
                                                                modifier = Modifier.size(12.dp).align(Alignment.Center)
                                                            )
                                                        }
                                                    }
                                                },
                                                label = { Text(strings.get("color_$token")) },
                                                modifier = Modifier.testTag("color_option_$token")
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(12.dp))
                                    OutlinedTextField(
                                        value = appearanceTag,
                                        onValueChange = { appearanceTag = it },
                                        label = { Text(strings.get("wizard_appearance_note")) },
                                        placeholder = { Text(strings.get("wizard_appearance_note_hint")) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("wizard_appearance_note_input")
                                    )

                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                pickPhoto()
                                            },
                                            shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                            modifier = Modifier.weight(1f).heightIn(min = btnHeight)
                                        ) {
                                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.size(6.dp))
                                            Text(strings.get("choose_photo"))
                                        }
                                        if (photoUri.isNotBlank()) {
                                            OutlinedButton(
                                                onClick = { photoUri = "" },
                                                shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                                modifier = Modifier.heightIn(min = btnHeight)
                                            ) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = strings.get("delete"))
                                            }
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = ext.warningContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.Info, contentDescription = null, tint = ext.warningOnContainer)
                                        Text(
                                            text = strings.get("med_appearance_disclaimer"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.warningOnContainer
                                        )
                                    }
                                }
                            }

                            else -> {
                                CareLoopCard {
                                    Text(strings.get("wizard_box_and_stock_title"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = boxCountText,
                                            onValueChange = { raw ->
                                                val clean = raw.filter(Char::isDigit).take(3)
                                                boxCountText = clean
                                                val b = clean.toLongOrNull()
                                                val u = unitsPerBoxText.toLongOrNull()
                                                if (b != null && u != null && u >= 1L) {
                                                    stockText = MedicationStockMath.computeTotalUnits(b, u).toString()
                                                }
                                            },
                                            label = { Text(strings.get("wizard_box_count")) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f).testTag("wizard_box_count_input")
                                        )
                                        OutlinedTextField(
                                            value = unitsPerBoxText,
                                            onValueChange = { raw ->
                                                val clean = raw.filter(Char::isDigit).take(4)
                                                unitsPerBoxText = clean
                                                val b = boxCountText.toLongOrNull()
                                                val u = clean.toLongOrNull()
                                                if (b != null && u != null && u >= 1L) {
                                                    stockText = MedicationStockMath.computeTotalUnits(b, u).toString()
                                                }
                                            },
                                            label = { Text(strings.get("wizard_units_per_box")) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f).testTag("wizard_units_per_box_input")
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = stockText,
                                            onValueChange = { stockText = it.filter(Char::isDigit).take(5) },
                                            label = { Text(strings.get("stock_quantity")) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f).testTag("wizard_stock_input")
                                        )
                                        OutlinedTextField(
                                            value = thresholdText,
                                            onValueChange = { thresholdText = it.filter(Char::isDigit).take(4) },
                                            label = { Text(strings.get("low_stock_threshold")) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f).testTag("wizard_threshold_input")
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = doseAmountText,
                                        onValueChange = { doseAmountText = it.filter(Char::isDigit).take(2) },
                                        label = { Text(strings.get("dose_amount")) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("wizard_dose_amount_input")
                                    )
                                }

                                CareLoopCard {
                                    Text(strings.get("wizard_expiry_and_batch"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = expiryDate,
                                            onValueChange = { expiryDate = it },
                                            label = { Text(strings.get("med_expiry_date_optional")) },
                                            placeholder = { Text("YYYY-MM-DD") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            trailingIcon = {
                                                IconButton(onClick = { datePickerTarget = "expiry" }) {
                                                    Icon(Icons.Filled.CalendarMonth, contentDescription = strings.get("med_expiry_date_optional"))
                                                }
                                            },
                                            modifier = Modifier.weight(1f).testTag("wizard_expiry_date_input")
                                        )
                                        OutlinedTextField(
                                            value = batchNumber,
                                            onValueChange = { batchNumber = it },
                                            label = { Text(strings.get("med_batch_number_optional")) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f).testTag("wizard_batch_input")
                                        )
                                    }

                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = strings.get("med_lots_title"),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    if (lotsState.isNotEmpty()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            lotsState.forEach { lot ->
                                                Surface(
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = strings.get("med_lot_qty", lot.quantity.toInt()),
                                                                style = MaterialTheme.typography.labelLarge,
                                                                fontWeight = FontWeight.SemiBold
                                                            )
                                                            val meta = listOfNotNull(
                                                                lot.batchNumber.takeIf { it.isNotBlank() },
                                                                lot.expiryDate.takeIf { it.isNotBlank() }
                                                            ).joinToString(" • ")
                                                            if (meta.isNotBlank()) {
                                                                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                            }
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                val remainingLots = lotsState.filterNot { it.lotId == lot.lotId }
                                                                lotsState = remainingLots
                                                                if (remainingLots.isNotEmpty()) {
                                                                    val s = MedicationStockMath.summarizeLots(remainingLots)
                                                                    stockText = s.totalQuantity.toString()
                                                                    expiryDate = s.nearestExpiryDate
                                                                    batchNumber = s.nearestBatchNumber
                                                                }
                                                            },
                                                            modifier = Modifier.size(40.dp)
                                                        ) {
                                                            Icon(Icons.Filled.Close, contentDescription = strings.get("delete"))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(
                                            value = newLotQtyText,
                                            onValueChange = { newLotQtyText = it.filter(Char::isDigit).take(4) },
                                            label = { Text(strings.get("stock_add_amount")) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f).testTag("wizard_new_lot_qty_input")
                                        )
                                        OutlinedTextField(
                                            value = newLotExpiry,
                                            onValueChange = { newLotExpiry = it },
                                            label = { Text(strings.get("med_expiry_short")) },
                                            placeholder = { Text("YYYY-MM-DD") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            trailingIcon = {
                                                IconButton(onClick = { datePickerTarget = "new_lot_expiry" }) {
                                                    Icon(Icons.Filled.CalendarMonth, contentDescription = strings.get("med_expiry_date_optional"))
                                                }
                                            },
                                            modifier = Modifier.weight(1.3f).testTag("wizard_new_lot_expiry_input")
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(
                                            value = newLotBatch,
                                            onValueChange = { newLotBatch = it },
                                            label = { Text(strings.get("med_batch_number_optional")) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f).testTag("wizard_new_lot_batch_input")
                                        )
                                        FilledTonalButton(
                                            onClick = {
                                                val qty = newLotQtyText.toLongOrNull() ?: 0L
                                                val cleanExp = MedicationStockMath.normalizeDigitsToAscii(newLotExpiry).trim()
                                                if (qty > 0L && (cleanExp.isEmpty() || MedicationStockMath.isStrictIsoDate(cleanExp))) {
                                                    val baseLots = if (lotsState.isNotEmpty()) {
                                                        lotsState
                                                    } else {
                                                        val initQty = stockText.toLongOrNull() ?: 0L
                                                        val initExp = MedicationStockMath.normalizeDigitsToAscii(expiryDate).trim()
                                                        if (initQty > 0L || initExp.isNotBlank() || batchNumber.isNotBlank()) {
                                                            listOf(
                                                                MedicationLot(
                                                                    lotId = "lot_primary",
                                                                    quantity = initQty,
                                                                    expiryDate = initExp,
                                                                    batchNumber = batchNumber.trim()
                                                                )
                                                            )
                                                        } else emptyList()
                                                    }
                                                    val nextLots = MedicationStockMath.addOrMergeLot(
                                                        existingLots = baseLots,
                                                        newLot = MedicationLot(
                                                            quantity = qty,
                                                            expiryDate = cleanExp,
                                                            batchNumber = newLotBatch.trim()
                                                        )
                                                    )
                                                    lotsState = nextLots
                                                    val summary = MedicationStockMath.summarizeLots(nextLots)
                                                    stockText = summary.totalQuantity.toString()
                                                    if (summary.nearestExpiryDate.isNotBlank()) expiryDate = summary.nearestExpiryDate
                                                    if (summary.nearestBatchNumber.isNotBlank()) batchNumber = summary.nearestBatchNumber
                                                    newLotQtyText = ""
                                                    newLotExpiry = ""
                                                    newLotBatch = ""
                                                }
                                            },
                                            shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                            modifier = Modifier.heightIn(min = 50.dp).testTag("wizard_add_lot_button")
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text(strings.get("med_add_lot_button"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }

                                CareLoopCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(strings.get("enable_reminders"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                        Switch(
                                            checked = reminderEnabled,
                                            onCheckedChange = { reminderEnabled = it },
                                            modifier = Modifier.testTag("wizard_reminder_switch")
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(strings.get("wizard_notify_caregiver_on_miss"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                        Switch(
                                            checked = notifyCaregiverOnMiss,
                                            onCheckedChange = { notifyCaregiverOnMiss = it },
                                            modifier = Modifier.testTag("wizard_caregiver_notify_switch")
                                        )
                                    }
                                    if (notifyCaregiverOnMiss) {
                                        Spacer(Modifier.height(10.dp))
                                        Text(strings.get("escalation_delay"), style = MaterialTheme.typography.labelLarge)
                                        Spacer(Modifier.height(6.dp))
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf("15", "30", "60", "120").forEach { minOpt ->
                                                FilterChip(
                                                    selected = escalationText == minOpt,
                                                    onClick = { escalationText = minOpt },
                                                    label = { Text("$minOpt dk") }
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        OutlinedTextField(
                                            value = escalationText,
                                            onValueChange = { escalationText = it.filter(Char::isDigit).take(3) },
                                            label = { Text(strings.get("escalation_delay")) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.fillMaxWidth().testTag("wizard_escalation_input")
                                        )
                                    }
                                }

                                CareLoopCard(containerColor = ext.mintContainer.copy(alpha = 0.45f)) {
                                    Text(strings.get("wizard_summary_title"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        MedicationAppearanceBadge(
                                            shapeType = shapeType,
                                            colorToken = colorToken,
                                            photoUri = photoUri,
                                            size = 48.dp
                                        )
                                        Column {
                                            Text("${name.trim()} • ${buildCombinedDosage()}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            val freqLabel = when (freq) {
                                                "weekly" -> strings.get("freq_weekly")
                                                "as_needed" -> strings.get("freq_as_needed")
                                                else -> strings.get("freq_daily")
                                            }
                                            val timesLine = if (scheduledTimes.isEmpty()) {
                                                freqLabel
                                            } else {
                                                "$freqLabel • ${scheduledTimes.joinToString(", ") { RegionalFormatter.formatTimeString(it, use24Hour, strings.language) }}"
                                            }
                                            Text(timesLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                strings.get("stock_remaining", (stockText.toIntOrNull() ?: 0)),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                }
            }
        }
    }

    if (showBarcodeScanner) {
        BarcodeScannerSheet(
            uiMode = uiMode,
            onResult = { payload ->
                barcodeRaw = payload.gtinOrCode
                barcodeFormat = payload.formatLabel
                if (payload.expiryDateIso.isNotBlank()) {
                    expiryDate = payload.expiryDateIso
                }
                if (payload.batchNumber.isNotBlank()) {
                    batchNumber = payload.batchNumber
                }
                showBarcodeScanner = false
            },
            onDismiss = { showBarcodeScanner = false }
        )
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(initialHour = 9, initialMinute = 0, is24Hour = use24Hour)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(strings.get("add_time")) },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timeState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val formatted = "%02d:%02d".format(timeState.hour, timeState.minute)
                        scheduledTimes = (scheduledTimes + formatted).distinct().sorted()
                        showTimePicker = false
                    }
                ) { Text(strings.get("save")) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(strings.get("cancel")) }
            }
        )
    }

    datePickerTarget?.let { target ->
        val dateState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { datePickerTarget = null },
            confirmButton = {
                Button(
                    onClick = {
                        val millis = dateState.selectedDateMillis
                        if (millis != null) {
                            val pickedKey = MedicationScheduleHelper.dateKeyForEpochMs(millis, TimeZone.getTimeZone("UTC"))
                            when (target) {
                                "start" -> startDate = pickedKey
                                "end" -> endDate = pickedKey
                                "expiry" -> expiryDate = pickedKey
                                "new_lot_expiry" -> newLotExpiry = pickedKey
                            }
                        }
                        datePickerTarget = null
                    }
                ) { Text(strings.get("save")) }
            },
            dismissButton = {
                TextButton(onClick = { datePickerTarget = null }) { Text(strings.get("cancel")) }
            }
        ) {
            DatePicker(state = dateState)
        }
    }
}
