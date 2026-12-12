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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun MedicationsScreen(
    state: CareLoopDashboardState,
    uiMode: UiMode,
    use24Hour: Boolean,
    showAddSheetInitially: Boolean = false,
    onClearAddSheetRequest: () -> Unit = {},
    onSaveMedication: (Medication) -> Unit,
    onArchiveMedication: (Medication, Boolean) -> Unit = { _, _ -> },
    onDeleteMedication: (String) -> Unit,
    onAdjustStock: (Medication, Long, String, List<MedicationLot>?) -> Unit
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val perms = state.activePermissions
    val isEditable = perms.canEditMeds && uiMode != UiMode.CHILD

    var editingMedication by remember { mutableStateOf<Medication?>(null) }
    var showWizard by rememberSaveable { mutableStateOf(showAddSheetInitially) }
    if (showAddSheetInitially && !showWizard) {
        showWizard = true
        editingMedication = null
        onClearAddSheetRequest()
    } else if (showAddSheetInitially) {
        onClearAddSheetRequest()
    }

    var detailMedicationId by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(MedicationFilterOption.ALL) }
    var refillTarget by remember { mutableStateOf<Medication?>(null) }
    var verifyTarget by remember { mutableStateOf<Medication?>(null) }

    if (showWizard && isEditable) {
        AddEditMedicationWizardScreen(
            initial = editingMedication,
            uiMode = uiMode,
            use24Hour = use24Hour,
            onSave = { med ->
                onSaveMedication(med)
                showWizard = false
                editingMedication = null
            },
            onDismiss = {
                showWizard = false
                editingMedication = null
            }
        )
        return
    }

    val liveDetailMed = detailMedicationId?.let { id -> state.medications.firstOrNull { it.id == id } }
    if (detailMedicationId != null && liveDetailMed == null) {
        detailMedicationId = null
    }
    if (liveDetailMed != null && perms.canViewMeds) {
        MedicationDetailScreen(
            medication = liveDetailMed,
            doseLogs = state.doseLogs,
            stockHistory = state.stockHistory,
            uiMode = uiMode,
            use24Hour = use24Hour,
            canEditMeds = perms.canEditMeds,
            onBack = { detailMedicationId = null },
            onEdit = { med ->
                editingMedication = med
                showWizard = true
            },
            onArchiveToggle = { med, archive -> onArchiveMedication(med, archive) },
            onDelete = { medId ->
                onDeleteMedication(medId)
                detailMedicationId = null
            },
            onAdjustStock = onAdjustStock
        )
        return
    }

    val allCounts = remember(state.medications) {
        MedicationCategorizer.group(
            medications = state.medications,
            query = "",
            filter = MedicationFilterOption.ALL
        )
    }
    val grouped = remember(state.medications, searchQuery, selectedFilter) {
        MedicationCategorizer.group(
            medications = state.medications,
            query = searchQuery,
            filter = selectedFilter
        )
    }
    // "Tümü" görünümünde düşük stok grubunda zaten gösterilen ilaç, "yakında bitiyor" grubunda tekrar edilmez
    // (düşük stok kartı son kullanma rozetini de gösterir).
    val expiringToShow = remember(grouped, selectedFilter) {
        if (selectedFilter == MedicationFilterOption.ALL) {
            val lowIds = grouped.lowStock.map { it.id }.toSet()
            grouped.expiringSoon.filterNot { it.id in lowIds }
        } else grouped.expiringSoon
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                // Başlık ve ekleme düğmesi alt alta: uzun dillerde başlık kelime ortasından bölünmez
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(strings.get("nav_meds"), style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = strings.get("stock_and_refill"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isEditable) {
                        val btnHeight = SoftCareMetrics.buttonMinHeight(uiMode)
                        Button(
                            onClick = {
                                editingMedication = null
                                showWizard = true
                            },
                            shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                            modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("meds_add_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text(strings.get("add_medication"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            if (!perms.canViewMeds) {
                item {
                    CareLoopEmptyState(
                        icon = Icons.Filled.Medication,
                        message = strings.get("permission_denied_section")
                    )
                }
            } else if (state.medications.isEmpty()) {
                item {
                    CareLoopEmptyState(
                        icon = Icons.Filled.Medication,
                        message = strings.get("empty_meds"),
                        actionLabel = if (isEditable) strings.get("add_medication") else null,
                        onAction = {
                            editingMedication = null
                            showWizard = true
                        }
                    )
                }
            } else {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.get("med_search_placeholder")) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = strings.get("cancel"))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().testTag("med_search_input")
                    )
                }

                item {
                    val filterOptions = listOf(
                        Triple(MedicationFilterOption.ALL, "filter_all", state.medications.size),
                        Triple(MedicationFilterOption.ACTIVE, "section_active_meds", allCounts.activeScheduled.size),
                        Triple(MedicationFilterOption.LOW_STOCK, "section_low_stock", allCounts.lowStock.size),
                        Triple(MedicationFilterOption.EXPIRING_SOON, "section_expiring_soon", allCounts.expiringSoon.size),
                        Triple(MedicationFilterOption.AS_NEEDED, "section_as_needed_meds", allCounts.asNeeded.size),
                        Triple(MedicationFilterOption.ARCHIVED, "section_archived_meds", allCounts.archived.size)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filterOptions.forEach { (option, key, count) ->
                            FilterChip(
                                selected = selectedFilter == option,
                                onClick = { selectedFilter = option },
                                label = { Text("${strings.get(key)} ($count)") },
                                modifier = Modifier.testTag("med_filter_${option.name.lowercase()}")
                            )
                        }
                    }
                }

                val hasAnyResult = grouped.lowStock.isNotEmpty() ||
                    expiringToShow.isNotEmpty() ||
                    grouped.activeScheduled.isNotEmpty() ||
                    grouped.asNeeded.isNotEmpty() ||
                    grouped.archived.isNotEmpty()

                if (!hasAnyResult) {
                    item {
                        CareLoopEmptyState(
                            icon = Icons.Filled.Search,
                            message = strings.get("med_search_empty")
                        )
                    }
                } else {
                    if (grouped.lowStock.isNotEmpty()) {
                        item(key = "hdr_low") {
                            MedicationSectionHeader(
                                title = strings.get("section_low_stock"),
                                count = grouped.lowStock.size,
                                accentColor = ext.warningOnContainer
                            )
                        }
                        items(grouped.lowStock, key = { "low_${it.id}" }) { med ->
                            MedicationOverviewCard(
                                med = med,
                                uiMode = uiMode,
                                use24Hour = use24Hour,
                                isEditable = isEditable,
                                onOpenDetail = { detailMedicationId = med.id },
                                onEdit = {
                                    editingMedication = med
                                    showWizard = true
                                },
                                onRefill = { refillTarget = med },
                                onVerify = { verifyTarget = med }
                            )
                        }
                    }

                    if (expiringToShow.isNotEmpty()) {
                        item(key = "hdr_exp") {
                            MedicationSectionHeader(
                                title = strings.get("section_expiring_soon"),
                                count = expiringToShow.size,
                                accentColor = MaterialTheme.colorScheme.error
                            )
                        }
                        items(expiringToShow, key = { "exp_${it.id}" }) { med ->
                            MedicationOverviewCard(
                                med = med,
                                uiMode = uiMode,
                                use24Hour = use24Hour,
                                isEditable = isEditable,
                                onOpenDetail = { detailMedicationId = med.id },
                                onEdit = {
                                    editingMedication = med
                                    showWizard = true
                                },
                                onRefill = { refillTarget = med },
                                onVerify = { verifyTarget = med }
                            )
                        }
                    }

                    if (grouped.activeScheduled.isNotEmpty()) {
                        item(key = "hdr_act") {
                            MedicationSectionHeader(
                                title = strings.get("section_active_meds"),
                                count = grouped.activeScheduled.size,
                                accentColor = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(grouped.activeScheduled, key = { "act_${it.id}" }) { med ->
                            MedicationOverviewCard(
                                med = med,
                                uiMode = uiMode,
                                use24Hour = use24Hour,
                                isEditable = isEditable,
                                onOpenDetail = { detailMedicationId = med.id },
                                onEdit = {
                                    editingMedication = med
                                    showWizard = true
                                },
                                onRefill = { refillTarget = med },
                                onVerify = { verifyTarget = med }
                            )
                        }
                    }

                    if (grouped.asNeeded.isNotEmpty()) {
                        item(key = "hdr_prn") {
                            MedicationSectionHeader(
                                title = strings.get("section_as_needed_meds"),
                                count = grouped.asNeeded.size,
                                accentColor = MaterialTheme.colorScheme.secondary
                            )
                        }
                        items(grouped.asNeeded, key = { "prn_${it.id}" }) { med ->
                            MedicationOverviewCard(
                                med = med,
                                uiMode = uiMode,
                                use24Hour = use24Hour,
                                isEditable = isEditable,
                                onOpenDetail = { detailMedicationId = med.id },
                                onEdit = {
                                    editingMedication = med
                                    showWizard = true
                                },
                                onRefill = { refillTarget = med },
                                onVerify = { verifyTarget = med }
                            )
                        }
                    }

                    if (grouped.archived.isNotEmpty()) {
                        item(key = "hdr_arc") {
                            MedicationSectionHeader(
                                title = strings.get("section_archived_meds"),
                                count = grouped.archived.size,
                                accentColor = ext.skipped
                            )
                        }
                        items(grouped.archived, key = { "arc_${it.id}" }) { med ->
                            MedicationOverviewCard(
                                med = med,
                                uiMode = uiMode,
                                use24Hour = use24Hour,
                                isEditable = isEditable,
                                onOpenDetail = { detailMedicationId = med.id },
                                onEdit = {
                                    editingMedication = med
                                    showWizard = true
                                },
                                onRefill = { refillTarget = med },
                                onVerify = { verifyTarget = med }
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = strings.get("stock_disclaimer"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }

    refillTarget?.let { target ->
        RefillStockLotDialog(
            medication = target,
            onConfirm = { addQty, expDate, batchNo ->
                val baseLots = MedicationStockMath.effectiveLots(target)
                val nextLots = MedicationStockMath.addOrMergeLot(
                    existingLots = baseLots,
                    newLot = MedicationLot(
                        quantity = addQty,
                        expiryDate = expDate,
                        batchNumber = batchNo
                    )
                )
                val summary = MedicationStockMath.summarizeLots(nextLots)
                onAdjustStock(target, summary.totalQuantity, "refill", nextLots)
                refillTarget = null
            },
            onDismiss = { refillTarget = null }
        )
    }

    verifyTarget?.let { target ->
        StockAdjustDialog(
            title = strings.get("stock_verify_button"),
            label = strings.get("stock_exact_count"),
            initialValue = target.stockQuantity.toString(),
            onConfirm = { value ->
                onAdjustStock(target, value.coerceAtLeast(0L), "manual_verify", null)
                verifyTarget = null
            },
            onDismiss = { verifyTarget = null }
        )
    }
}

@Composable
private fun MedicationSectionHeader(
    title: String,
    count: Int,
    accentColor: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = accentColor
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = accentColor.copy(alpha = 0.14f)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MedicationOverviewCard(
    med: Medication,
    uiMode: UiMode,
    use24Hour: Boolean,
    isEditable: Boolean,
    onOpenDetail: () -> Unit,
    onEdit: () -> Unit,
    onRefill: () -> Unit,
    onVerify: () -> Unit
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val isArchived = med.archived || !med.active
    val isLow = MedicationStockMath.isLowStock(med)
    val isExpired = MedicationStockMath.isExpired(med.expiryDate)
    val isExpiringSoon = !isExpired && MedicationStockMath.isExpiringSoon(med.expiryDate)

    val container = when {
        isArchived -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        isLow -> ext.warningContainer.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surface
    }

    CareLoopCard(
        containerColor = container,
        onClick = onOpenDetail,
        modifier = Modifier.testTag("medication_card_${med.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MedicationAppearanceBadge(
                shapeType = med.shapeType,
                colorToken = med.colorToken,
                photoUri = med.photoUri,
                contentDescriptionText = med.name,
                size = 54.dp
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = med.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = RegionalFormatter.wrapLtrIfRtl(med.dosage, strings.language),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                val freqLabel = when (med.frequencyType) {
                    "weekly" -> strings.get("freq_weekly")
                    "as_needed" -> strings.get("freq_as_needed")
                    else -> strings.get("freq_daily")
                }
                val timesLine = med.scheduledTimes.joinToString(" • ") {
                    RegionalFormatter.formatTimeString(it, use24Hour, strings.language)
                }
                Text(
                    text = if (timesLine.isNotBlank()) "$freqLabel • $timesLine" else freqLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isEditable) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(48.dp).testTag("edit_med_${med.id}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = strings.get("edit"))
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (med.reminderEnabled) ext.mintContainer else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (med.reminderEnabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = if (med.reminderEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (med.reminderEnabled) strings.get("med_reminder_on") else strings.get("med_reminder_off"),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            if (isArchived) {
                Surface(shape = RoundedCornerShape(50), color = ext.skippedContainer) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(13.dp), tint = ext.skipped)
                        Text(strings.get("med_status_archived"), style = MaterialTheme.typography.labelSmall, color = ext.skipped)
                    }
                }
            }

            if (med.expiryDate.isNotBlank()) {
                val badgeBg = when {
                    isExpired -> MaterialTheme.colorScheme.errorContainer
                    isExpiringSoon -> ext.warningContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val badgeFg = when {
                    isExpired -> MaterialTheme.colorScheme.onErrorContainer
                    isExpiringSoon -> ext.warningOnContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(shape = RoundedCornerShape(50), color = badgeBg) {
                    Text(
                        text = "${strings.get("med_expiry_short")}: ${med.expiryDate}",
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            val activeLotCount = med.lots.count { it.quantity > 0L }
            if (activeLotCount > 1) {
                Surface(shape = RoundedCornerShape(50), color = ext.mintContainer) {
                    Text(
                        text = "${strings.get("med_lots_title")} ($activeLotCount)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = Icons.Filled.Inventory2,
                    contentDescription = null,
                    tint = if (isLow) ext.warningOnContainer else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = strings.get("stock_remaining", med.stockQuantity.toInt()),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isLow) ext.warningOnContainer else MaterialTheme.colorScheme.onSurface
                )
            }
            val estDays = MedicationStockMath.estimateDepletionDays(med)
            if (estDays != null) {
                val estDateText = RegionalFormatter.formatDate(
                    System.currentTimeMillis() + estDays * 24L * 3600_000L,
                    strings.language
                )
                Text(
                    text = strings.get("stock_estimated_depletion", estDateText),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        val denominator = maxOf(
            med.boxCount * med.unitsPerBox,
            med.lowStockThreshold.coerceAtLeast(5L) * 4L,
            med.stockQuantity,
            10L
        ).toFloat()
        val progress = (med.stockQuantity.toFloat() / denominator).coerceIn(0f, 1f)
        LinearProgressIndicator(
            progress = { progress },
            color = if (isLow) ext.snoozed else MaterialTheme.colorScheme.primary,
            trackColor = ext.ringTrack,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
        )

        if (isLow) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = ext.warningOnContainer, modifier = Modifier.size(16.dp))
                Text(strings.get("stock_low_warning"), style = MaterialTheme.typography.labelMedium, color = ext.warningOnContainer)
            }
        }

        if (isEditable && !isArchived) {
            val btnHeight = SoftCareMetrics.buttonMinHeight(uiMode)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onRefill,
                    shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                    modifier = Modifier.weight(1f).heightIn(min = btnHeight).testTag("refill_med_${med.id}")
                ) {
                    Text(strings.get("stock_refill_button"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onVerify,
                    shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                    modifier = Modifier.weight(1f).heightIn(min = btnHeight).testTag("verify_med_${med.id}")
                ) {
                    Text(strings.get("stock_verify_button"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun StockAdjustDialog(
    title: String,
    label: String,
    initialValue: String,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var text by rememberSaveable { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.imePadding()) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit).take(5) },
                    label = { Text(label) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("stock_adjust_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text.toLongOrNull() ?: 0L) },
                modifier = Modifier.testTag("stock_adjust_confirm_button")
            ) { Text(strings.get("save")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.get("cancel")) }
        }
    )
}

@Composable
internal fun RefillStockLotDialog(
    medication: Medication,
    onConfirm: (addQty: Long, expiryDate: String, batchNumber: String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var qtyText by rememberSaveable { mutableStateOf(medication.unitsPerBox.coerceAtLeast(1L).toString()) }
    var expiryText by rememberSaveable { mutableStateOf("") }
    var batchText by rememberSaveable { mutableStateOf("") }
    var invalidExpiry by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.get("stock_refill_button")) },
        text = {
            Column(
                modifier = Modifier.imePadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it.filter(Char::isDigit).take(4) },
                    label = { Text(strings.get("stock_add_amount")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("stock_adjust_input")
                )
                OutlinedTextField(
                    value = expiryText,
                    onValueChange = {
                        expiryText = it
                        invalidExpiry = false
                    },
                    label = { Text(strings.get("med_expiry_date_optional")) },
                    placeholder = { Text("YYYY-MM-DD") },
                    isError = invalidExpiry,
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("refill_expiry_input")
                )
                OutlinedTextField(
                    value = batchText,
                    onValueChange = { batchText = it },
                    label = { Text(strings.get("med_batch_number_optional")) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("refill_batch_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanExp = MedicationStockMath.normalizeDigitsToAscii(expiryText).trim()
                    if (cleanExp.isNotEmpty() && !MedicationStockMath.isStrictIsoDate(cleanExp)) {
                        invalidExpiry = true
                        return@Button
                    }
                    onConfirm((qtyText.toLongOrNull() ?: 0L).coerceAtLeast(0L), cleanExp, batchText.trim())
                },
                modifier = Modifier.testTag("stock_adjust_confirm_button")
            ) { Text(strings.get("save")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.get("cancel")) }
        }
    )
}
