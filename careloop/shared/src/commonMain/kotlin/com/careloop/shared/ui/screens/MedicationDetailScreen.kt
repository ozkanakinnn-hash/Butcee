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
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MedicationDetailScreen(
    medication: Medication,
    doseLogs: List<DoseLog>,
    stockHistory: List<StockHistoryEntry>,
    uiMode: UiMode,
    use24Hour: Boolean,
    canEditMeds: Boolean,
    onBack: () -> Unit,
    onEdit: (Medication) -> Unit,
    onArchiveToggle: (Medication, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onAdjustStock: (Medication, Long, String, List<MedicationLot>?) -> Unit
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val btnHeight = SoftCareMetrics.buttonMinHeight(uiMode)
    val isEditable = canEditMeds && uiMode != UiMode.CHILD
    val isArchived = medication.archived || !medication.active
    val isLow = MedicationStockMath.isLowStock(medication)
    val isExpired = MedicationStockMath.isExpired(medication.expiryDate)
    val isExpiringSoon = !isExpired && MedicationStockMath.isExpiringSoon(medication.expiryDate)

    var showRefillDialog by rememberSaveable { mutableStateOf(false) }
    var showVerifyDialog by rememberSaveable { mutableStateOf(false) }
    var showArchiveConfirm by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    val adherence7Day = remember(medication.id, medication.scheduledTimes, medication.daysOfWeek, doseLogs) {
        MedicationStockMath.computeAdherence7Day(medication, doseLogs)
    }
    val medHistory = remember(medication.id, stockHistory) {
        stockHistory
            .filter { it.medicationId == medication.id }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    BackHandler(onBack = onBack)

    Scaffold(
        modifier = Modifier.fillMaxSize().testTag("med_detail_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = medication.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp).testTag("detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.get("back"))
                    }
                },
                actions = {
                    if (isEditable) {
                        IconButton(
                            onClick = { onEdit(medication) },
                            modifier = Modifier.size(48.dp).testTag("detail_top_edit_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = strings.get("edit"))
                        }
                    }
                }
            )
        }
    ) { padding ->
        CareLoopAtmosphericBackground(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Hero Overview Card
                    item {
                        CareLoopCard(
                            containerColor = if (isArchived) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MedicationAppearanceBadge(
                                    shapeType = medication.shapeType,
                                    colorToken = medication.colorToken,
                                    photoUri = medication.photoUri,
                                    contentDescriptionText = medication.name,
                                    size = 72.dp
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = medication.name,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${RegionalFormatter.wrapLtrIfRtl(medication.dosage, strings.language)} • ${strings.get("med_type_${medication.medType.ifBlank { "tablet" }}")}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (medication.appearanceTag.isNotBlank()) {
                                        Text(
                                            text = medication.appearanceTag,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isArchived) {
                                    Surface(shape = RoundedCornerShape(50), color = ext.skippedContainer) {
                                        Text(
                                            text = strings.get("med_status_archived"),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ext.skipped,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (medication.reminderEnabled) ext.mintContainer else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (medication.reminderEnabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = if (medication.reminderEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (medication.reminderEnabled) strings.get("med_reminder_on") else strings.get("med_reminder_off"),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                                if (isExpired) {
                                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.errorContainer) {
                                        Text(
                                            text = strings.get("med_expired_badge"),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                } else if (isExpiringSoon) {
                                    Surface(shape = RoundedCornerShape(50), color = ext.warningContainer) {
                                        Text(
                                            text = strings.get("med_expiring_soon_badge"),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ext.warningOnContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            if (medication.photoUri.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                AsyncImage(
                                    model = medication.photoUri,
                                    contentDescription = medication.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                )
                            }

                            if (medication.instructions.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = medication.instructions,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Schedule & Reminder Details
                    item {
                        CareLoopCard {
                            Text(strings.get("med_detail_schedule_title"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            val freqText = when (medication.frequencyType) {
                                "weekly" -> strings.get("freq_weekly")
                                "as_needed" -> strings.get("freq_as_needed")
                                else -> strings.get("freq_daily")
                            }
                            Text("${strings.get("frequency")}: $freqText", style = MaterialTheme.typography.bodyMedium)
                            val timesLine = medication.scheduledTimes.joinToString(" • ") {
                                RegionalFormatter.formatTimeString(it, use24Hour, strings.language)
                            }
                            if (timesLine.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text("${strings.get("schedule_times")}: $timesLine", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            if (medication.startDate.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                val endPart = if (medication.endDate.isNotBlank()) " → ${medication.endDate}" else ""
                                Text("${strings.get("start_date")}: ${medication.startDate}$endPart", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (medication.notifyCaregiverOnMiss) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${strings.get("escalation_delay")}: ${medication.escalationMinutes} min",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 7-Day Adherence Mini Chart
                    item {
                        val totalScheduled = adherence7Day.sumOf { it.scheduledCount }
                        val totalTaken = adherence7Day.sumOf { it.takenCount }
                        CareLoopCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(strings.get("med_detail_adherence_7d"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "$totalTaken / $totalScheduled",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                adherence7Day.forEach { pt ->
                                    val ratio = if (pt.scheduledCount > 0) {
                                        (pt.takenCount.toFloat() / pt.scheduledCount.toFloat()).coerceIn(0f, 1f)
                                    } else 0f
                                    val barColor = when {
                                        pt.scheduledCount == 0 -> ext.ringTrack
                                        pt.missedCount > 0 -> ext.alert
                                        pt.takenCount >= pt.scheduledCount -> ext.taken
                                        pt.takenCount > 0 -> ext.warningAccent
                                        pt.skippedCount > 0 -> ext.skipped
                                        else -> ext.ringTrack
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(ext.ringTrack.copy(alpha = 0.55f)),
                                            contentAlignment = Alignment.BottomCenter
                                        ) {
                                            val fillFraction = when {
                                                pt.scheduledCount == 0 -> 0.15f
                                                ratio > 0f -> ratio.coerceAtLeast(0.25f)
                                                else -> 0.25f
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height((52f * fillFraction).dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(barColor)
                                            )
                                        }
                                        Text(
                                            text = pt.dateKey.takeLast(2),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Stock, Expiry & Barcode Card
                    item {
                        val estDays = MedicationStockMath.estimateDepletionDays(medication)
                        val estDateText = estDays?.let { days ->
                            RegionalFormatter.formatDate(System.currentTimeMillis() + days * 24L * 3600_000L, strings.language)
                        }
                        val denominator = maxOf(
                            medication.boxCount * medication.unitsPerBox,
                            medication.lowStockThreshold.coerceAtLeast(5L) * 4L,
                            medication.stockQuantity,
                            10L
                        ).toFloat()
                        val progress = (medication.stockQuantity.toFloat() / denominator).coerceIn(0f, 1f)

                        CareLoopCard(
                            containerColor = if (isLow) ext.warningContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Inventory2, contentDescription = null, tint = if (isLow) ext.warningOnContainer else MaterialTheme.colorScheme.primary)
                                    Text(strings.get("stock_remaining", medication.stockQuantity.toInt()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                if (estDateText != null) {
                                    Text(
                                        text = strings.get("stock_estimated_depletion", estDateText),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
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
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = ext.warningOnContainer, modifier = Modifier.size(16.dp))
                                    Text(strings.get("stock_low_warning"), style = MaterialTheme.typography.labelMedium, color = ext.warningOnContainer)
                                }
                            }
                            if (medication.expiryDate.isNotBlank() || medication.batchNumber.isNotBlank() || medication.barcodeRaw.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                if (medication.expiryDate.isNotBlank()) {
                                    Text(
                                        text = "${strings.get("med_expiry_date_optional")}: ${medication.expiryDate}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isExpired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (medication.batchNumber.isNotBlank()) {
                                    Text(
                                        text = "${strings.get("med_batch_number_optional")}: ${medication.batchNumber}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (medication.barcodeRaw.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = "${medication.barcodeFormat.ifBlank { "BARCODE" }} • ${medication.barcodeRaw}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            val lots = MedicationStockMath.effectiveLots(medication)
                            if (lots.size > 1 || (lots.size == 1 && (lots[0].batchNumber.isNotBlank() || lots[0].expiryDate.isNotBlank()))) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = strings.get("med_lots_title"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(6.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    lots.forEach { lot ->
                                        val lotExpired = MedicationStockMath.isExpired(lot.expiryDate)
                                        val lotSoon = !lotExpired && MedicationStockMath.isExpiringSoon(lot.expiryDate)
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = when {
                                                lotExpired -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                                                lotSoon -> ext.warningContainer.copy(alpha = 0.6f)
                                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = lot.batchNumber.ifBlank { strings.get("med_batch_number_optional") },
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    if (lot.expiryDate.isNotBlank()) {
                                                        Text(
                                                            text = "${strings.get("med_expiry_short")}: ${lot.expiryDate}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = if (lotExpired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = strings.get("med_lot_qty", lot.quantity.toInt()),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (isEditable) {
                                Spacer(Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = { showRefillDialog = true },
                                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                        modifier = Modifier.weight(1f).heightIn(min = btnHeight).testTag("detail_refill_button")
                                    ) {
                                        Text(strings.get("stock_refill_button"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    OutlinedButton(
                                        onClick = { showVerifyDialog = true },
                                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                        modifier = Modifier.weight(1f).heightIn(min = btnHeight).testTag("detail_verify_button")
                                    ) {
                                        Text(strings.get("stock_verify_button"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showArchiveConfirm = true },
                                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                        modifier = Modifier.weight(1f).heightIn(min = btnHeight).testTag("detail_archive_button")
                                    ) {
                                        Icon(
                                            imageVector = if (isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.size(6.dp))
                                        Text(
                                            text = if (isArchived) strings.get("med_restore_button") else strings.get("med_archive_button"),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { showDeleteConfirm = true },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                        modifier = Modifier.weight(1f).heightIn(min = btnHeight).testTag("detail_delete_button")
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text(strings.get("delete"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }

                    // Stock History Ledger Card
                    item {
                        CareLoopCard {
                            Text(strings.get("stock_history"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            if (medHistory.isEmpty()) {
                                Text(strings.get("stock_history_empty"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    medHistory.take(25).forEach { entry ->
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    val localizedReason = when (entry.reason) {
                                                        "initial" -> strings.get("stock_reason_initial")
                                                        "dose_taken" -> strings.get("stock_reason_dose_taken")
                                                        "dose_undo" -> strings.get("stock_reason_dose_undo")
                                                        "refill" -> strings.get("stock_reason_refill")
                                                        "manual_verify" -> strings.get("stock_reason_manual_verify")
                                                        else -> entry.reason
                                                    }
                                                    Text(localizedReason, style = MaterialTheme.typography.labelLarge)
                                                    val sec = entry.createdAt?.seconds?.times(1000L)
                                                    if (sec != null) {
                                                        Text(RegionalFormatter.formatDate(sec, strings.language), style = MaterialTheme.typography.bodySmall)
                                                    }
                                                }
                                                val prefix = if (entry.delta > 0) "+" else ""
                                                Text(
                                                    text = "$prefix${entry.delta} → ${entry.newQuantity}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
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
    }

    if (showRefillDialog) {
        RefillStockLotDialog(
            medication = medication,
            onConfirm = { addQty, expDate, batchNo ->
                val baseLots = MedicationStockMath.effectiveLots(medication)
                val nextLots = MedicationStockMath.addOrMergeLot(
                    existingLots = baseLots,
                    newLot = MedicationLot(
                        quantity = addQty,
                        expiryDate = expDate,
                        batchNumber = batchNo
                    )
                )
                val summary = MedicationStockMath.summarizeLots(nextLots)
                onAdjustStock(medication, summary.totalQuantity, "refill", nextLots)
                showRefillDialog = false
            },
            onDismiss = { showRefillDialog = false }
        )
    }

    if (showVerifyDialog) {
        StockAdjustDialog(
            title = strings.get("stock_verify_button"),
            label = strings.get("stock_exact_count"),
            initialValue = medication.stockQuantity.toString(),
            onConfirm = { value ->
                onAdjustStock(medication, value.coerceAtLeast(0L), "manual_verify", null)
                showVerifyDialog = false
            },
            onDismiss = { showVerifyDialog = false }
        )
    }

    if (showArchiveConfirm) {
        AlertDialog(
            onDismissRequest = { showArchiveConfirm = false },
            title = { Text(if (isArchived) strings.get("med_restore_button") else strings.get("med_archive_button")) },
            text = {
                Text(
                    if (isArchived) strings.get("med_restore_confirm_body") else strings.get("med_archive_confirm_body")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onArchiveToggle(medication, !isArchived)
                        showArchiveConfirm = false
                    }
                ) { Text(if (isArchived) strings.get("med_restore_button") else strings.get("med_archive_button")) }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveConfirm = false }) { Text(strings.get("cancel")) }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.get("delete")) },
            text = { Text(strings.get("med_delete_confirm_body", medication.name)) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(medication.id)
                        onBack()
                    }
                ) { Text(strings.get("delete")) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.get("cancel")) }
            }
        )
    }
}
