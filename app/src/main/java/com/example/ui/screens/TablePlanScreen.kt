package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.data.model.RsvpStatus
import com.example.data.model.UiState
import com.example.ui.components.EditorialCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.categoryAtmosphereFor
import com.example.util.DavetimPreferences
import com.example.util.DavetimPreferences.EventTableConfig
import com.example.util.QrAndMediaUtils
import com.example.util.SeatingAssignmentProposal
import com.example.util.Stage3PlanningEngines

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TablePlanScreen(
    event: DavetimEvent?,
    guestsState: UiState<List<Guest>>,
    onBack: () -> Unit,
    onAssignGuestTable: (eventId: String, guest: Guest, newTableNumber: String?) -> Unit,
    onApplySmartSeating: (eventId: String, proposals: List<SeatingAssignmentProposal>) -> Unit = { _, _ -> },
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val extras = DavetimThemeExtras.colors
    val atmosphere = remember(event?.eventType, extras.isDark) {
        categoryAtmosphereFor(event?.eventType, extras.isDark)
    }
    val guests = (guestsState as? UiState.Success)?.data.orEmpty()

    var tables by remember(event?.id) {
        mutableStateOf(
            if (event != null) DavetimPreferences.getEventTables(context, event.id)
            else emptyList()
        )
    }

    // Automatically discover any custom table numbers already assigned to guests in Firestore
    val effectiveTables = remember(tables, guests) {
        val knownNumbers = tables.map { it.tableNumber }.toSet()
        val extraFromGuests = guests
            .mapNotNull { it.tableNumber?.trim()?.takeIf { n -> n.isNotBlank() } }
            .distinct()
            .filter { it !in knownNumbers }
            .map { num -> EventTableConfig(tableNumber = num, label = "Masa $num", capacity = 8) }
        tables + extraFromGuests
    }

    var searchQuery by remember { mutableStateOf("") }
    var showAddTableDialog by remember { mutableStateOf(false) }
    var showSmartSeatingDialog by remember { mutableStateOf(false) }
    var reassignAllInPreview by remember { mutableStateOf(false) }
    var showPrintSummaryDialog by remember { mutableStateOf(false) }
    var assignTargetTable by remember { mutableStateOf<EventTableConfig?>(null) }
    var moveTargetGuest by remember { mutableStateOf<Guest?>(null) }

    if (event != null && showSmartSeatingDialog) {
        val seatingPreview = remember(guests, effectiveTables, reassignAllInPreview) {
            Stage3PlanningEngines.proposeSmartSeating(
                guests = guests,
                tables = effectiveTables,
                reassignAlreadySeated = reassignAllInPreview
            )
        }
        AlertDialog(
            onDismissRequest = { showSmartSeatingDialog = false },
            title = {
                Text(
                    text = "Akıllı Oturma Planı Önerisi",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tüm misafirleri gruplara göre yeniden dağıt",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Kapalıyken yalnızca masa atanmamış misafirler yerleştirilir.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = reassignAllInPreview,
                            onCheckedChange = { reassignAllInPreview = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = extras.coralAccent
                            )
                        )
                    }

                    HorizontalDivider(color = extras.cardBorder)

                    seatingPreview.summaryNotes.forEach { note ->
                        Text(
                            text = "• $note",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (seatingPreview.assignments.isNotEmpty()) {
                        seatingPreview.assignments.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, extras.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${item.guest.fullName} (${item.guest.partySize} kişi) → ${item.proposedTableLabel}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = item.reason,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extras.coralAccent
                                    )
                                }
                            }
                        }
                    }

                    if (seatingPreview.unassignedOverflow.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = extras.amberContainer.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, extras.amberText.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Kapasite Dışında Kalanlar",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = extras.crimsonText
                                )
                                seatingPreview.unassignedOverflow.forEach { g ->
                                    Text(
                                        text = "• ${g.fullName} (${g.partySize} kişi)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onApplySmartSeating(event.id, seatingPreview.assignments)
                        showSmartSeatingDialog = false
                    },
                    enabled = seatingPreview.assignments.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.testTag("confirm_smart_seating_button")
                ) {
                    Text("Onayla ve Yerleştir")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSmartSeatingDialog = false }) { Text("Vazgeç") }
            }
        )
    }

    if (event != null && showPrintSummaryDialog) {
        val summaryText = remember(event, effectiveTables, guests) {
            Stage3PlanningEngines.buildPrintableSeatingSummary(event, effectiveTables, guests)
        }
        AlertDialog(
            onDismissRequest = { showPrintSummaryDialog = false },
            title = {
                Text(
                    text = "Oturma Planı Özeti",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, extras.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        QrAndMediaUtils.shareTextReport(
                            context = context,
                            title = "${event.hostNames} • Oturma Planı",
                            content = summaryText
                        )
                        showPrintSummaryDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.testTag("share_seating_summary_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Paylaş / Yazdır")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(summaryText))
                            onShowMessage("Oturma planı özeti panoya kopyalandı.")
                        }
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Kopyala")
                    }
                    TextButton(onClick = { showPrintSummaryDialog = false }) { Text("Kapat") }
                }
            }
        )
    }

    if (event != null && showAddTableDialog) {
        AddTableDialog(
            nextSuggestedNumber = (effectiveTables.size + 1).toString(),
            existingNumbers = effectiveTables.map { it.tableNumber }.toSet(),
            onDismiss = { showAddTableDialog = false },
            onAdd = { config ->
                val updated = effectiveTables + config
                tables = updated
                DavetimPreferences.saveEventTables(context, event.id, updated)
                showAddTableDialog = false
                onShowMessage("${config.label} eklendi.")
            }
        )
    }

    val targetTableForAssign = assignTargetTable
    if (event != null && targetTableForAssign != null) {
        val unassignedOrOther = guests.filter {
            it.tableNumber?.trim() != targetTableForAssign.tableNumber
        }
        AlertDialog(
            onDismissRequest = { assignTargetTable = null },
            title = { Text("${targetTableForAssign.label} • Misafir Ata") },
            text = {
                if (unassignedOrOther.isEmpty()) {
                    Text(
                        text = "Atanabilecek başka misafir bulunmuyor. Misafir Listem ekranından yeni misafir ekleyebilirsiniz.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        unassignedOrOther.forEach { guest ->
                            val currentTable = guest.tableNumber?.takeIf { it.isNotBlank() }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, extras.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAssignGuestTable(event.id, guest, targetTableForAssign.tableNumber)
                                        assignTargetTable = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = guest.fullName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                "${guest.partySize} Kişi",
                                                guest.groupTag,
                                                currentTable?.let { "Mevcut: Masa $it" } ?: "Masa atanmadı"
                                            ).joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "Ata",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = extras.coralAccent
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { assignTargetTable = null }) { Text("Kapat") }
            }
        )
    }

    val targetGuestToMove = moveTargetGuest
    if (event != null && targetGuestToMove != null) {
        AlertDialog(
            onDismissRequest = { moveTargetGuest = null },
            title = { Text("${targetGuestToMove.fullName} • Masa Seçin") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    effectiveTables.forEach { tbl ->
                        val seatedCount = guests
                            .filter { it.tableNumber?.trim() == tbl.tableNumber }
                            .sumOf { it.partySize.toInt() }
                        val emptySeats = (tbl.capacity - seatedCount).coerceAtLeast(0)
                        val isCurrent = targetGuestToMove.tableNumber?.trim() == tbl.tableNumber
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isCurrent) extras.coralAccent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (isCurrent) extras.coralAccent else extras.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAssignGuestTable(event.id, targetGuestToMove, tbl.tableNumber)
                                    moveTargetGuest = null
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tbl.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$seatedCount/${tbl.capacity} dolu • $emptySeats boş koltuk",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (emptySeats > 0) extras.sageText else extras.crimsonText
                                    )
                                }
                                Text(
                                    text = if (isCurrent) "Mevcut" else "Taşı",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = extras.coralAccent
                                )
                            }
                        }
                    }
                    if (!targetGuestToMove.tableNumber.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                onAssignGuestTable(event.id, targetGuestToMove, null)
                                moveTargetGuest = null
                            },
                            border = BorderStroke(1.dp, extras.crimsonText.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Masadan Çıkar (Atanmamış Yap)", color = extras.crimsonText)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveTargetGuest = null }) { Text("Kapat") }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Masa ve Oturma Planı",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (event != null) {
                            Text(
                                text = "${event.title} • ${atmosphere.moodLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = atmosphere.primaryAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        floatingActionButton = {
            if (event != null) {
                FloatingActionButton(
                    onClick = { showAddTableDialog = true },
                    shape = CircleShape,
                    containerColor = extras.coralAccent,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_table_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Masa Ekle")
                }
            }
        }
    ) { padding ->
        if (event == null) {
            Box(Modifier.fillMaxSize().padding(padding).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Filled.EventSeat,
                    title = "Aktif Organizasyon Yok",
                    subtitle = "Masa planı oluşturmak için önce bir organizasyon seçin veya oluşturun."
                )
            }
            return@Scaffold
        }

        if (guestsState is UiState.Loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = extras.coralAccent)
            }
            return@Scaffold
        }

        val activeGuests = guests.filter { it.rsvpStatus != RsvpStatus.DECLINED.name }
        val totalCapacity = effectiveTables.sumOf { it.capacity }
        val seatedHeads = activeGuests
            .filter { !it.tableNumber.isNullOrBlank() }
            .sumOf { it.partySize.toInt() }
        val unseatedGuests = activeGuests.filter { it.tableNumber.isNullOrBlank() }
        val emptySeatsTotal = (totalCapacity - seatedHeads).coerceAtLeast(0)

        val normalizedQuery = searchQuery.trim().lowercase()
        val visibleTables = if (normalizedQuery.isEmpty()) {
            effectiveTables
        } else {
            effectiveTables.filter { tbl ->
                tbl.label.lowercase().contains(normalizedQuery) ||
                    tbl.tableNumber.lowercase().contains(normalizedQuery) ||
                    guests.any {
                        it.tableNumber?.trim() == tbl.tableNumber &&
                            it.fullName.lowercase().contains(normalizedQuery)
                    }
            }
        }
        val visibleUnseated = if (normalizedQuery.isEmpty()) {
            unseatedGuests
        } else {
            unseatedGuests.filter {
                it.fullName.lowercase().contains(normalizedQuery) ||
                    it.groupTag.orEmpty().lowercase().contains(normalizedQuery)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TableStatBox("Masa", "${effectiveTables.size}", extras.coralAccent, Modifier.weight(1f))
                    TableStatBox("Oturan", "$seatedHeads/$totalCapacity", extras.sageText, Modifier.weight(1f))
                    TableStatBox("Boş Koltuk", "$emptySeatsTotal", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    TableStatBox("Bekleyen", "${unseatedGuests.sumOf { it.partySize }}", extras.amberText, Modifier.weight(1f))
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showSmartSeatingDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extras.coralAccent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("smart_seating_suggest_button")
                    ) {
                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Akıllı Yerleşim", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showPrintSummaryDialog = true },
                        border = BorderStroke(1.dp, extras.coralAccent),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("print_seating_summary_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Planı Paylaş", color = extras.coralAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Masa veya misafir ara...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Temizle")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = extras.coralAccent,
                        unfocusedBorderColor = extras.cardBorder,
                        cursorColor = extras.coralAccent
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("table_plan_search")
                )
            }

            items(visibleTables, key = { it.tableNumber }) { tbl ->
                val tableGuests = guests.filter { it.tableNumber?.trim() == tbl.tableNumber }
                val occupiedHeads = tableGuests
                    .filter { it.rsvpStatus != RsvpStatus.DECLINED.name }
                    .sumOf { it.partySize.toInt() }
                val remainingSeats = (tbl.capacity - occupiedHeads).coerceAtLeast(0)
                val fillRatio = (occupiedHeads.toFloat() / tbl.capacity.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                val isOverCapacity = occupiedHeads > tbl.capacity

                EditorialCard(
                    shape = RoundedCornerShape(22.dp),
                    borderColor = if (isOverCapacity) extras.crimsonText else extras.cardBorder,
                    modifier = Modifier.fillMaxWidth().testTag("table_card_${tbl.tableNumber}")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tbl.label,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = PlayfairDisplayFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isOverCapacity) {
                                        "$occupiedHeads/${tbl.capacity} kişi • Kapasite aşıldı!"
                                    } else {
                                        "$occupiedHeads/${tbl.capacity} kişi dolu • $remainingSeats boş koltuk"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = when {
                                        isOverCapacity -> extras.crimsonText
                                        remainingSeats == 0 -> extras.amberText
                                        else -> extras.sageText
                                    }
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { assignTargetTable = tbl },
                                    modifier = Modifier.testTag("assign_to_table_${tbl.tableNumber}")
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = "Masaya Misafir Ata", tint = extras.coralAccent)
                                }
                                if (tableGuests.isEmpty() && effectiveTables.size > 1) {
                                    IconButton(
                                        onClick = {
                                            val updated = effectiveTables.filterNot { it.tableNumber == tbl.tableNumber }
                                            tables = updated
                                            DavetimPreferences.saveEventTables(context, event.id, updated)
                                            onShowMessage("${tbl.label} kaldırıldı.")
                                        }
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Masayı Sil", tint = extras.crimsonText)
                                    }
                                }
                            }
                        }

                        LinearProgressIndicator(
                            progress = { fillRatio },
                            color = if (isOverCapacity) extras.crimsonText else extras.coralAccent,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )

                        if (tableGuests.isEmpty()) {
                            Text(
                                text = "Bu masaya henüz misafir atanmadı.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            HorizontalDivider(color = extras.cardBorder.copy(alpha = 0.7f))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                tableGuests.forEach { guest ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = guest.fullName,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${guest.partySize} kişi • ${RsvpStatus.fromRaw(guest.rsvpStatus).labelTr}" +
                                                    (guest.groupTag?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row {
                                            IconButton(
                                                onClick = { moveTargetGuest = guest },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    Icons.Filled.SwapHoriz,
                                                    contentDescription = "Masa Değiştir",
                                                    tint = extras.coralAccent,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onAssignGuestTable(event.id, guest, null) },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    Icons.Filled.Close,
                                                    contentDescription = "Masadan Çıkar",
                                                    tint = extras.crimsonText,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (visibleUnseated.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Masa Atanmamış Misafirler (${visibleUnseated.size})",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                items(visibleUnseated, key = { "unseated_${it.id}" }) { guest ->
                    EditorialCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = guest.fullName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${guest.partySize} Kişi • ${RsvpStatus.fromRaw(guest.rsvpStatus).labelTr}" +
                                        (guest.groupTag?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = { moveTargetGuest = guest },
                                border = BorderStroke(1.dp, extras.coralAccent),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text("Masaya Ata", color = extras.coralAccent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TableStatBox(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val extras = DavetimThemeExtras.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.9.dp, extras.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = tint,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AddTableDialog(
    nextSuggestedNumber: String,
    existingNumbers: Set<String>,
    onDismiss: () -> Unit,
    onAdd: (EventTableConfig) -> Unit
) {
    val extras = DavetimThemeExtras.colors
    var tableNumber by remember { mutableStateOf(nextSuggestedNumber) }
    var label by remember { mutableStateOf("Masa $nextSuggestedNumber") }
    var capacity by remember { mutableIntStateOf(8) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yeni Masa Ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = tableNumber,
                    onValueChange = {
                        tableNumber = it
                        errorMsg = null
                    },
                    label = { Text("Masa Kodu / No *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_table_number_input")
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Masa Etiketi (Örn: Gelin Ailesi)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_table_label_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Kapasite", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { if (capacity > 2) capacity-- },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(40.dp)
                        ) { Text("-") }
                        Text(
                            text = "$capacity kişi",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        OutlinedButton(
                            onClick = { if (capacity < 30) capacity++ },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(40.dp)
                        ) { Text("+") }
                    }
                }
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg!!, color = extras.crimsonText, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val num = tableNumber.trim()
                    if (num.isEmpty()) {
                        errorMsg = "Lütfen bir masa numarası girin."
                        return@Button
                    }
                    if (num in existingNumbers) {
                        errorMsg = "$num numaralı masa zaten mevcut."
                        return@Button
                    }
                    onAdd(
                        EventTableConfig(
                            tableNumber = num,
                            label = label.trim().ifBlank { "Masa $num" },
                            capacity = capacity
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("confirm_add_table_button")
            ) {
                Text("Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}
