package com.example.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.AiPrepTaskDraft
import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.UiState
import com.example.ui.components.EditorialCard
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.GreatVibesFamily
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.categoryAtmosphereFor
import com.example.util.EventReminderNotifier
import com.example.util.GuestImportEntry
import com.example.util.GuestImportParser
import com.example.util.QrAndMediaUtils
import com.example.util.Stage2InsightsAnalyzer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class GuestGapFilter {
    NONE,
    MISSING_PHONE,
    MISSING_TABLE
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GuestManagementScreen(
    event: DavetimEvent?,
    guestsState: UiState<List<Guest>>,
    aiGuestReminderState: UiState<String>? = null,
    onBack: () -> Unit,
    onAddGuest: (
        eventId: String,
        fullName: String,
        phone: String?,
        rsvpStatus: RsvpStatus,
        partySize: Long,
        groupTag: String?,
        tableNumber: String?,
        note: String?
    ) -> Unit,
    onUpdateGuest: (
        eventId: String,
        guestId: String,
        fullName: String,
        phone: String?,
        rsvpStatus: RsvpStatus,
        partySize: Long,
        groupTag: String?,
        tableNumber: String?,
        note: String?
    ) -> Unit,
    onUpdateRsvp: (eventId: String, guestId: String, status: RsvpStatus) -> Unit,
    onDeleteGuest: (eventId: String, guestId: String) -> Unit,
    onImportGuestsBatch: (eventId: String, entries: List<GuestImportEntry>) -> Unit = { _, _ -> },
    onGenerateAiReminder: (event: DavetimEvent, guest: Guest?, tone: String) -> Unit = { _, _, _ -> },
    onClearAiReminder: () -> Unit = {},
    onOpenTablePlan: () -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors
    val atmosphere = remember(event?.eventType, extras.isDark) {
        categoryAtmosphereFor(event?.eventType, extras.isDark)
    }
    val guests = (guestsState as? UiState.Success)?.data.orEmpty()
    val insights = remember(event, guests) {
        Stage2InsightsAnalyzer.analyzeGuests(event, guests)
    }
    var filterStatus by remember { mutableStateOf<RsvpStatus?>(null) }
    var gapFilter by remember { mutableStateOf(GuestGapFilter.NONE) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showBulkImportDialog by remember { mutableStateOf(false) }
    var editingGuest by remember { mutableStateOf<Guest?>(null) }
    var deletingGuest by remember { mutableStateOf<Guest?>(null) }
    var qrGuest by remember { mutableStateOf<Guest?>(null) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var reminderTargetGuest by remember { mutableStateOf<Guest?>(null) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && event != null) {
            val sent = EventReminderNotifier.sendApproachingEventNotification(context, event, guests)
            onShowMessage(
                if (sent) "Yaklaşan etkinlik bildirimi gönderildi!"
                else "Bildirim gönderilemedi."
            )
        } else {
            onShowMessage("Bildirim göndermek için bildirim izni gereklidir.")
        }
    }

    fun triggerGuestListNotification() {
        if (event == null) return
        if (EventReminderNotifier.hasNotificationPermission(context)) {
            val sent = EventReminderNotifier.sendApproachingEventNotification(context, event, guests)
            onShowMessage(
                if (sent) "Yaklaşan etkinlik bildirimi gönderildi!"
                else "Bildirim gönderilemedi."
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    if (event != null && (showCreateDialog || editingGuest != null)) {
        GuestEditorDialog(
            initialGuest = editingGuest,
            onDismiss = {
                showCreateDialog = false
                editingGuest = null
            },
            onSave = { fullName, phone, status, partySize, groupTag, tableNum, note ->
                val target = editingGuest
                if (target == null) {
                    onAddGuest(
                        event.id,
                        fullName,
                        phone,
                        status,
                        partySize,
                        groupTag,
                        tableNum,
                        note
                    )
                } else {
                    onUpdateGuest(
                        event.id,
                        target.id,
                        fullName,
                        phone,
                        status,
                        partySize,
                        groupTag,
                        tableNum,
                        note
                    )
                }
                showCreateDialog = false
                editingGuest = null
            }
        )
    }

    if (event != null && showBulkImportDialog) {
        BulkGuestImportDialog(
            onDismiss = { showBulkImportDialog = false },
            onImport = { entries ->
                onImportGuestsBatch(event.id, entries)
                showBulkImportDialog = false
            },
            onError = onShowMessage
        )
    }

    if (event != null && showReminderDialog) {
        GuestReminderComposerDialog(
            event = event,
            targetGuest = reminderTargetGuest,
            pendingCount = insights.pendingRecords,
            aiReminderState = aiGuestReminderState,
            onGenerateAiDraft = { tone ->
                onGenerateAiReminder(event, reminderTargetGuest, tone)
            },
            onDismiss = {
                showReminderDialog = false
                reminderTargetGuest = null
                onClearAiReminder()
            },
            onSendWhatsApp = { phone, msg ->
                val ok = QrAndMediaUtils.openWhatsAppReminder(context, phone, msg)
                if (!ok) onShowMessage("WhatsApp veya paylaşım uygulaması açılamadı.")
            },
            onSendSms = { phone, msg ->
                val ok = QrAndMediaUtils.openSmsReminder(context, phone, msg)
                if (!ok) onShowMessage("SMS uygulaması açılamadı.")
            }
        )
    }

    val pendingDelete = deletingGuest
    if (event != null && pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingGuest = null },
            title = { Text("Misafiri Sil") },
            text = {
                Text("\"${pendingDelete.fullName}\" misafir listesinden kalıcı olarak silinsin mi?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteGuest(event.id, pendingDelete.id)
                        deletingGuest = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.crimsonText, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_delete_guest_button")
                ) { Text("Evet, Sil") }
            },
            dismissButton = {
                TextButton(onClick = { deletingGuest = null }) { Text("Vazgeç") }
            }
        )
    }

    val selectedQrGuest = qrGuest
    if (event != null && selectedQrGuest != null) {
        val clipboard = LocalClipboardManager.current
        val guestUrl = remember(event.shareToken, selectedQrGuest.id) {
            QrAndMediaUtils.buildGuestInvitationUrl(event.shareToken, selectedQrGuest.id)
        }
        val qrBitmap = remember(guestUrl) { QrAndMediaUtils.generateQrBitmap(guestUrl, 520) }
        AlertDialog(
            onDismissRequest = { qrGuest = null },
            title = { Text("${selectedQrGuest.fullName} • Davetiye QR") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Kişiye Özel Davetiye QR Kodu",
                        modifier = Modifier
                            .size(200.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, extras.cardBorder, RoundedCornerShape(16.dp))
                    )
                    Text(
                        text = guestUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = extras.goldDeep,
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { clipboard.setText(AnnotatedString(guestUrl)) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Kopyala")
                        }
                        OutlinedButton(
                            onClick = {
                                QrAndMediaUtils.shareTextReport(
                                    context,
                                    "${selectedQrGuest.fullName} Davetiye Linki",
                                    "Sayın ${selectedQrGuest.fullName}, ${event.hostNames} organizasyonu için kişisel davetiye bağlantınız: $guestUrl"
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Paylaş")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val card = QrAndMediaUtils.generatePrintableGuestQrCard(event, selectedQrGuest)
                        QrAndMediaUtils.saveAndShareBitmap(
                            context = context,
                            bitmap = card,
                            fileName = "davetim_qr_${event.shareToken}_${selectedQrGuest.id}.png",
                            shareTitle = "${selectedQrGuest.fullName} QR Davetiye Kartı"
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("QR Kart İndir")
                }
            },
            dismissButton = {
                TextButton(onClick = { qrGuest = null }) { Text("Kapat") }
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
                            text = "Misafir Listem",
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
                actions = {
                    if (event != null) {
                        IconButton(
                            onClick = onOpenTablePlan,
                            modifier = Modifier.testTag("guest_table_plan_button")
                        ) {
                            Icon(
                                Icons.Filled.EventSeat,
                                contentDescription = "Masa Planı",
                                tint = extras.coralAccent
                            )
                        }
                        IconButton(
                            onClick = { triggerGuestListNotification() },
                            modifier = Modifier.testTag("guest_notify_button")
                        ) {
                            Icon(
                                Icons.Filled.NotificationsActive,
                                contentDescription = "Yaklaşan Etkinlik Bildirimi Gönder",
                                tint = extras.coralAccent
                            )
                        }
                    }
                    if (event != null && guests.isNotEmpty()) {
                        IconButton(onClick = {
                            val csv = buildString {
                                appendLine("Ad Soyad;Katılım Durumu;Kişi Sayısı;Grup;Masa;Telefon;Not")
                                guests.forEach { g ->
                                    appendLine(
                                        "${g.fullName};${RsvpStatus.fromRaw(g.rsvpStatus).labelTr};${g.partySize};${g.groupTag.orEmpty()};${g.tableNumber.orEmpty()};${g.phone.orEmpty()};${g.note.orEmpty()}"
                                    )
                                }
                            }
                            QrAndMediaUtils.shareTextReport(
                                context,
                                "${event.hostNames} Misafir Listesi",
                                csv
                            )
                        }) {
                            Icon(
                                Icons.Filled.Download,
                                contentDescription = "Listeyi Dışa Aktar",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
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
                    onClick = { showCreateDialog = true },
                    shape = CircleShape,
                    containerColor = extras.coralAccent,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_guest_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Misafir Ekle")
                }
            }
        }
    ) { padding ->
        if (event == null) {
            Box(Modifier.fillMaxSize().padding(padding).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Filled.Group,
                    title = "Aktif Organizasyon Yok",
                    subtitle = "Misafir eklemek için önce bir organizasyon oluşturun."
                )
            }
            return@Scaffold
        }

        when (guestsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = extras.coralAccent)
                }
                return@Scaffold
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(padding).padding(20.dp), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        icon = Icons.Filled.Group,
                        title = "Misafir Listesi Yüklenemedi",
                        subtitle = guestsState.message
                    )
                }
                return@Scaffold
            }
            is UiState.Success -> Unit
        }

        val attendingHeads = guests.filter { it.rsvpStatus == RsvpStatus.ATTENDING.name }.sumOf { it.partySize }
        val declinedHeads = guests.filter { it.rsvpStatus == RsvpStatus.DECLINED.name }.sumOf { it.partySize }
        val pendingHeads = guests.filter { it.rsvpStatus == RsvpStatus.PENDING.name }.sumOf { it.partySize }
        val totalHeads = guests.sumOf { it.partySize }

        val normalizedQuery = searchQuery.trim().lowercase()
        val visibleGuests = guests.filter { guest ->
            val matchesStatus = filterStatus == null || guest.rsvpStatus == filterStatus?.name
            val matchesGap = when (gapFilter) {
                GuestGapFilter.NONE -> true
                GuestGapFilter.MISSING_PHONE -> guest.phone.isNullOrBlank()
                GuestGapFilter.MISSING_TABLE -> guest.rsvpStatus == RsvpStatus.ATTENDING.name && guest.tableNumber.isNullOrBlank()
            }
            val matchesSearch = normalizedQuery.isEmpty() ||
                guest.fullName.lowercase().contains(normalizedQuery) ||
                guest.phone.orEmpty().lowercase().contains(normalizedQuery) ||
                guest.groupTag.orEmpty().lowercase().contains(normalizedQuery) ||
                guest.tableNumber.orEmpty().lowercase().contains(normalizedQuery)
            matchesStatus && matchesGap && matchesSearch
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
                    GuestStatChip("Toplam", "$totalHeads kişi", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    GuestStatChip("Geliyor", "$attendingHeads kişi", extras.sageText, Modifier.weight(1f))
                    GuestStatChip("Bekliyor", "$pendingHeads kişi", extras.coralAccent, Modifier.weight(1f))
                    GuestStatChip("Gelmiyor", "$declinedHeads kişi", extras.crimsonText, Modifier.weight(1f))
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("İsim, grup, masa veya telefon ara...") },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Aramayı temizle")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = extras.coralAccent,
                        unfocusedBorderColor = extras.cardBorder,
                        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        cursorColor = extras.coralAccent
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("guest_search_input")
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showBulkImportDialog = true },
                        border = BorderStroke(1.dp, extras.cardBorder),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).height(46.dp).testTag("guest_bulk_import_button")
                    ) {
                        Icon(Icons.Filled.GroupAdd, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Toplu Ekle / CSV", color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onOpenTablePlan,
                        border = BorderStroke(1.dp, extras.coralAccent.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).height(46.dp).testTag("guest_open_table_plan_button")
                    ) {
                        Icon(Icons.Filled.EventSeat, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Masa Planı", color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Smart Guest Assistant Panel
            item {
                EditorialCard(
                    containerColor = extras.blushAccent.copy(alpha = if (extras.isDark) 0.25f else 0.34f),
                    borderColor = extras.blushAccent,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.testTag("smart_guest_assistant_card")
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
                                    text = "Akıllı Misafir Asistanı",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = PlayfairDisplayFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "LCV Yanıt Oranı: %${insights.responseRatePercent}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = extras.coralDeep
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = when (insights.urgencyLevel) {
                                    "Yüksek" -> extras.crimsonContainer
                                    "Orta" -> extras.amberContainer
                                    else -> extras.sageContainer
                                }
                            ) {
                                Text(
                                    text = "Öncelik: ${insights.urgencyLevel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = when (insights.urgencyLevel) {
                                        "Yüksek" -> extras.crimsonText
                                        "Orta" -> extras.amberText
                                        else -> extras.sageText
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { (insights.responseRatePercent / 100f).coerceIn(0f, 1f) },
                            color = extras.coralAccent,
                            trackColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )

                        Text(
                            text = insights.suggestedReminderTiming,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (insights.missingPhoneGuests.isNotEmpty() || insights.missingTableAttendingGuests.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (insights.missingPhoneGuests.isNotEmpty()) {
                                    FilterChip(
                                        selected = gapFilter == GuestGapFilter.MISSING_PHONE,
                                        onClick = {
                                            gapFilter = if (gapFilter == GuestGapFilter.MISSING_PHONE) GuestGapFilter.NONE
                                            else GuestGapFilter.MISSING_PHONE
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        label = {
                                            Text("Telefon Eksik (${insights.missingPhoneGuests.size})", style = MaterialTheme.typography.labelSmall)
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = extras.coralAccent,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                                if (insights.missingTableAttendingGuests.isNotEmpty()) {
                                    FilterChip(
                                        selected = gapFilter == GuestGapFilter.MISSING_TABLE,
                                        onClick = {
                                            gapFilter = if (gapFilter == GuestGapFilter.MISSING_TABLE) GuestGapFilter.NONE
                                            else GuestGapFilter.MISSING_TABLE
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        label = {
                                            Text("Masa Eksik (${insights.missingTableAttendingGuests.size})", style = MaterialTheme.typography.labelSmall)
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = extras.coralAccent,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }

                        EditorialPrimaryButton(
                            onClick = {
                                reminderTargetGuest = null
                                onClearAiReminder()
                                showReminderDialog = true
                            },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_guest_reminder_assistant_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (insights.pendingRecords > 0) {
                                    "Yanıt Bekleyenlere Hatırlatma Hazırla (${insights.pendingRecords})"
                                } else {
                                    "AI Misafir Hatırlatma Mesajı Hazırla"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filterStatus == null && gapFilter == GuestGapFilter.NONE,
                            onClick = {
                                filterStatus = null
                                gapFilter = GuestGapFilter.NONE
                            },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text("Tümü (${guests.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralAccent,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                    items(RsvpStatus.entries) { status ->
                        val countForStatus = guests.count { it.rsvpStatus == status.name }
                        val chipTitle = when (status) {
                            RsvpStatus.ATTENDING -> "Geliyor ($countForStatus)"
                            RsvpStatus.DECLINED -> "Gelmiyor ($countForStatus)"
                            RsvpStatus.PENDING -> "Bekliyor ($countForStatus)"
                        }
                        FilterChip(
                            selected = filterStatus == status,
                            onClick = { filterStatus = status },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(chipTitle) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralAccent,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            if (visibleGuests.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Group,
                        title = if (guests.isEmpty()) "Henüz Misafir Yok" else "Eşleşen Misafir Bulunamadı",
                        subtitle = if (guests.isEmpty()) {
                            "Sağ alttaki + butonuna basarak misafir ekleyin ve geliyor / gelmiyor durumlarını takip edin."
                        } else {
                            "Arama veya durum filtresini temizleyerek tüm misafirleri görebilirsiniz."
                        },
                        actionLabel = if (guests.isEmpty()) "Misafir Ekle" else "Filtreleri Sıfırla",
                        onAction = {
                            if (guests.isEmpty()) showCreateDialog = true
                            else {
                                filterStatus = null
                                gapFilter = GuestGapFilter.NONE
                                searchQuery = ""
                            }
                        }
                    )
                }
            } else {
                items(visibleGuests, key = { it.id }) { guest ->
                    val currentStatus = RsvpStatus.fromRaw(guest.rsvpStatus)
                    EditorialCard(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.testTag("guest_card_${guest.id}")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = guest.fullName,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = PlayfairDisplayFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val meta = listOfNotNull(
                                        "${guest.partySize} Kişi",
                                        guest.groupTag?.takeIf { it.isNotBlank() },
                                        guest.tableNumber?.takeIf { it.isNotBlank() }?.let { "Masa $it" }
                                    ).joinToString(" • ")
                                    Text(meta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                                    val cleanPhone = guest.phone?.takeIf { it.isNotBlank() }
                                    if (cleanPhone != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Filled.Phone,
                                                contentDescription = null,
                                                tint = extras.coralAccent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(cleanPhone, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }

                                    val cleanNote = guest.note?.takeIf { it.isNotBlank() }
                                    if (cleanNote != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Not: $cleanNote",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            reminderTargetGuest = guest
                                            onClearAiReminder()
                                            showReminderDialog = true
                                        },
                                        modifier = Modifier.testTag("remind_guest_${guest.id}")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Hatırlatma Gönder", tint = extras.sageText)
                                    }
                                    IconButton(
                                        onClick = { qrGuest = guest },
                                        modifier = Modifier.testTag("qr_guest_${guest.id}")
                                    ) {
                                        Icon(Icons.Filled.QrCode2, contentDescription = "Kişiye Özel QR Kod", tint = extras.coralAccent)
                                    }
                                    IconButton(
                                        onClick = { editingGuest = guest },
                                        modifier = Modifier.testTag("edit_guest_${guest.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Misafiri Düzenle", tint = extras.coralDeep)
                                    }
                                    IconButton(
                                        onClick = { deletingGuest = guest },
                                        modifier = Modifier.testTag("delete_guest_${guest.id}")
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Misafiri Sil", tint = extras.crimsonText)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = extras.cardBorder.copy(alpha = 0.7f))
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    RsvpStatus.ATTENDING to "Geliyor",
                                    RsvpStatus.PENDING to "Bekliyor",
                                    RsvpStatus.DECLINED to "Gelmiyor"
                                ).forEach { (st, shortLabel) ->
                                    val isSel = currentStatus == st
                                    val bgColor = if (isSel) when (st) {
                                        RsvpStatus.ATTENDING -> extras.sageContainer
                                        RsvpStatus.DECLINED -> extras.crimsonContainer
                                        RsvpStatus.PENDING -> extras.amberContainer
                                    } else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)

                                    val accentTint = when (st) {
                                        RsvpStatus.ATTENDING -> extras.sageText
                                        RsvpStatus.DECLINED -> extras.crimsonText
                                        RsvpStatus.PENDING -> extras.amberText
                                    }
                                    val icon = when (st) {
                                        RsvpStatus.ATTENDING -> Icons.Filled.CheckCircle
                                        RsvpStatus.DECLINED -> Icons.Filled.Cancel
                                        RsvpStatus.PENDING -> Icons.Filled.Schedule
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = bgColor,
                                        border = BorderStroke(
                                            width = if (isSel) 1.3.dp else 0.9.dp,
                                            color = if (isSel) accentTint else extras.cardBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(999.dp))
                                            .minimumInteractiveComponentSize()
                                            .clickable { onUpdateRsvp(event.id, guest.id, st) }
                                            .testTag("rsvp_${guest.id}_${st.name}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = if (isSel) accentTint else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = shortLabel,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (isSel) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuestEditorDialog(
    initialGuest: Guest?,
    onDismiss: () -> Unit,
    onSave: (
        fullName: String,
        phone: String?,
        status: RsvpStatus,
        partySize: Long,
        groupTag: String?,
        tableNumber: String?,
        note: String?
    ) -> Unit
) {
    val extras = DavetimThemeExtras.colors
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        focusedBorderColor = extras.goldAccent,
        unfocusedBorderColor = extras.cardBorder,
        focusedLabelColor = extras.goldDeep,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = extras.goldAccent
    )
    val isEditing = initialGuest != null
    var name by remember(initialGuest?.id) { mutableStateOf(initialGuest?.fullName ?: "") }
    var nameError by remember { mutableStateOf(false) }
    var phone by remember(initialGuest?.id) { mutableStateOf(initialGuest?.phone ?: "") }
    var partySize by remember(initialGuest?.id) { mutableLongStateOf(initialGuest?.partySize?.coerceIn(1L, 20L) ?: 1L) }
    var groupTag by remember(initialGuest?.id) { mutableStateOf(initialGuest?.groupTag ?: "") }
    var tableNum by remember(initialGuest?.id) { mutableStateOf(initialGuest?.tableNumber ?: "") }
    var note by remember(initialGuest?.id) { mutableStateOf(initialGuest?.note ?: "") }
    var status by remember(initialGuest?.id) { mutableStateOf(RsvpStatus.fromRaw(initialGuest?.rsvpStatus)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Misafiri Düzenle" else "Yeni Misafir Ekle") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (it.isNotBlank()) nameError = false
                    },
                    label = { Text("Ad Soyad *") },
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text("Lütfen misafir adı ve soyadı girin.") }
                    } else null,
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("guest_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Telefon (Opsiyonel)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("guest_phone_input")
                )

                // Party size stepper
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Kişi Sayısı", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { if (partySize > 1L) partySize-- },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(40.dp)
                        ) { Text("-") }
                        Text(
                            text = "$partySize",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        OutlinedButton(
                            onClick = { if (partySize < 20L) partySize++ },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(40.dp)
                        ) { Text("+") }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = groupTag,
                        onValueChange = { groupTag = it },
                        label = { Text("Grup") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1.2f).testTag("guest_group_input")
                    )
                    OutlinedTextField(
                        value = tableNum,
                        onValueChange = { tableNum = it },
                        label = { Text("Masa No") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(0.8f).testTag("guest_table_input")
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Gelin Tarafı", "Damat Tarafı", "Aile", "Arkadaşlar", "VIP").forEach { preset ->
                        FilterChip(
                            selected = groupTag == preset,
                            onClick = { groupTag = if (groupTag == preset) "" else preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text("Davetiye Durumu", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        RsvpStatus.ATTENDING to "Geliyor",
                        RsvpStatus.PENDING to "Bekliyor",
                        RsvpStatus.DECLINED to "Gelmiyor"
                    ).forEach { (st, label) ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralAccent,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Not (Menü, çocuk sandalyesi vb.)") },
                    maxLines = 2,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("guest_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        nameError = true
                    } else {
                        onSave(
                            name,
                            phone.ifBlank { null },
                            status,
                            partySize.coerceIn(1L, 20L),
                            groupTag.ifBlank { null },
                            tableNum.ifBlank { null },
                            note.ifBlank { null }
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("confirm_save_guest_button")
            ) {
                Text(if (isEditing) "Güncelle" else "Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

@Composable
private fun BulkGuestImportDialog(
    onDismiss: () -> Unit,
    onImport: (List<GuestImportEntry>) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors
    var rawText by remember { mutableStateOf("") }
    val parsedEntries = remember(rawText) { GuestImportParser.parseBulkLines(rawText) }

    val csvFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                    reader.readText()
                }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) {
                    rawText = text
                } else {
                    onError("Seçilen dosya boş görünüyor.")
                }
            }.onFailure {
                onError("CSV/TXT dosyası okunamadı.")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Toplu Misafir / CSV İçe Aktar") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Her satıra bir misafir yazın veya cihazınızdan .csv/.txt dosyası seçin. Aynı isimdeki mükerrer kayıtlar otomatik atlanır.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Örnek format:\nAhmet Yılmaz; 2; Aile; 1; 0532 000 00 00\nZeynep Kaya; 1; Arkadaşlar; 2",
                        style = MaterialTheme.typography.labelSmall,
                        color = extras.coralDeep,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                OutlinedButton(
                    onClick = {
                        csvFilePicker.launch(arrayOf("text/csv", "text/plain", "text/comma-separated-values", "*/*"))
                    },
                    border = BorderStroke(1.dp, extras.coralAccent),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth().testTag("pick_csv_file_button")
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CSV / TXT Dosyası Seç", color = MaterialTheme.colorScheme.onSurface)
                }
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Misafir Satırları") },
                    placeholder = { Text("Her satırda bir isim veya ; ile ayrılmış alanlar") },
                    minLines = 5,
                    maxLines = 9,
                    modifier = Modifier.fillMaxWidth().testTag("bulk_guest_text_input")
                )
                Text(
                    text = if (parsedEntries.isEmpty()) "Henüz geçerli satır algılanmadı."
                    else "${parsedEntries.size} misafir kaydı içe aktarılmaya hazır (${parsedEntries.sumOf { it.partySize }} kişi).",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (parsedEntries.isNotEmpty()) extras.sageText else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(parsedEntries) },
                enabled = parsedEntries.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("confirm_bulk_import_button")
            ) {
                Text("İçe Aktar (${parsedEntries.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}

@Composable
private fun GuestStatChip(
    label: String,
    value: String,
    accent: Color,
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
                color = accent,
                maxLines = 1
            )
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuestReminderComposerDialog(
    event: DavetimEvent,
    targetGuest: Guest?,
    pendingCount: Int,
    aiReminderState: UiState<String>?,
    onGenerateAiDraft: (tone: String) -> Unit,
    onDismiss: () -> Unit,
    onSendWhatsApp: (phone: String?, message: String) -> Unit,
    onSendSms: (phone: String?, message: String) -> Unit
) {
    val extras = DavetimThemeExtras.colors
    var selectedTone by remember { mutableStateOf("Samimi ve zarif") }
    var draftMessage by remember(event.id, targetGuest?.id) {
        mutableStateOf(Stage2InsightsAnalyzer.buildDefaultGuestReminderMessage(event, targetGuest))
    }

    LaunchedEffect(aiReminderState) {
        if (aiReminderState is UiState.Success) {
            draftMessage = aiReminderState.data
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (targetGuest != null) "${targetGuest.fullName} • LCV Hatırlatma"
                else "Akıllı LCV Hatırlatma Mesajı"
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (targetGuest != null) {
                        val p = targetGuest.phone?.takeIf { it.isNotBlank() } ?: "Telefon kayıtlı değil"
                        "Alıcı: ${targetGuest.fullName} ($p)"
                    } else {
                        "Yanıt bekleyen $pendingCount davetli için ortak hatırlatma mesajı hazırlayabilirsiniz."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Samimi ve zarif", "Resmi protokol", "Kısa ve net").forEach { tone ->
                        FilterChip(
                            selected = selectedTone == tone,
                            onClick = { selectedTone = tone },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(tone, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralAccent,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                OutlinedButton(
                    onClick = { onGenerateAiDraft(selectedTone) },
                    enabled = aiReminderState !is UiState.Loading,
                    border = BorderStroke(1.dp, extras.coralAccent),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth().testTag("generate_ai_guest_reminder_button")
                ) {
                    if (aiReminderState is UiState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = extras.coralAccent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("AI Mesaj Hazırlıyor...", color = MaterialTheme.colorScheme.onSurface)
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("AI ile Metni Özelleştir", color = MaterialTheme.colorScheme.onSurface)
                    }
                }

                if (aiReminderState is UiState.Error) {
                    Text(
                        text = aiReminderState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = extras.crimsonText
                    )
                }

                OutlinedTextField(
                    value = draftMessage,
                    onValueChange = { draftMessage = it },
                    label = { Text("Gönderilecek Mesaj") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth().testTag("guest_reminder_message_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSendWhatsApp(targetGuest?.phone, draftMessage) },
                        enabled = draftMessage.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = extras.sageText, contentColor = Color.White),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).testTag("send_whatsapp_reminder_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("WhatsApp")
                    }
                    OutlinedButton(
                        onClick = { onSendSms(targetGuest?.phone, draftMessage) },
                        enabled = draftMessage.isNotBlank(),
                        border = BorderStroke(1.dp, extras.coralAccent),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).testTag("send_sms_reminder_button")
                    ) {
                        Icon(Icons.Filled.Sms, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("SMS", color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        }
    )
}

private enum class TaskListFilter(val label: String) {
    ALL("Tümü"),
    PENDING("Yapılacak"),
    IN_PROGRESS("Devam Ediyor"),
    COMPLETED("Tamamlandı"),
    OVERDUE("Geciken")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PrepChecklistScreen(
    event: DavetimEvent?,
    tasksState: UiState<List<PrepTask>>,
    aiPrepDraftsState: UiState<List<AiPrepTaskDraft>>? = null,
    onBack: () -> Unit,
    onAddTask: (
        eventId: String,
        title: String,
        category: String,
        dueDateLabel: String?,
        description: String?,
        priority: TaskPriority,
        status: TaskStatus,
        dueDateMillis: Long,
        estimatedCostTl: Long
    ) -> Unit,
    onUpdateTask: (
        eventId: String,
        taskId: String,
        title: String,
        description: String?,
        category: String,
        priority: TaskPriority,
        status: TaskStatus,
        dueDateLabel: String?,
        dueDateMillis: Long,
        estimatedCostTl: Long
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onUpdateTaskStatus: (eventId: String, taskId: String, status: TaskStatus) -> Unit = { _, _, _ -> },
    onToggleTask: (eventId: String, taskId: String, completed: Boolean) -> Unit,
    onDeleteTask: (eventId: String, taskId: String) -> Unit,
    onGenerateAiPrepPlan: (event: DavetimEvent, focusNote: String?) -> Unit = { _, _ -> },
    onSaveAiPrepDrafts: (eventId: String, drafts: List<AiPrepTaskDraft>) -> Unit = { _, _ -> },
    onClearAiPrepDrafts: () -> Unit = {}
) {
    val extras = DavetimThemeExtras.colors
    val atmosphere = remember(event?.eventType, extras.isDark) {
        categoryAtmosphereFor(event?.eventType, extras.isDark)
    }
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<PrepTask?>(null) }
    var showAiPlanDialog by remember { mutableStateOf(false) }
    var activeFilter by remember { mutableStateOf(TaskListFilter.ALL) }

    if (event != null && (showAddDialog || editingTask != null)) {
        TaskEditorDialog(
            initialTask = editingTask,
            onDismiss = {
                showAddDialog = false
                editingTask = null
            },
            onSave = { title, description, category, priority, status, dueLabel, dueMillis, estimatedCost ->
                val target = editingTask
                if (target == null) {
                    onAddTask(
                        event.id,
                        title,
                        category,
                        dueLabel,
                        description,
                        priority,
                        status,
                        dueMillis,
                        estimatedCost
                    )
                } else {
                    onUpdateTask(
                        event.id,
                        target.id,
                        title,
                        description,
                        category,
                        priority,
                        status,
                        dueLabel,
                        dueMillis,
                        estimatedCost
                    )
                }
                showAddDialog = false
                editingTask = null
            }
        )
    }

    if (event != null && showAiPlanDialog) {
        AiPrepPlanPreviewDialog(
            event = event,
            draftsState = aiPrepDraftsState,
            onGenerate = { focus -> onGenerateAiPrepPlan(event, focus) },
            onSaveDrafts = { selected ->
                onSaveAiPrepDrafts(event.id, selected)
                showAiPlanDialog = false
            },
            onDismiss = {
                showAiPlanDialog = false
                onClearAiPrepDrafts()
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
                            text = "Akıllı Hazırlık Planı",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                    onClick = { showAddDialog = true },
                    shape = CircleShape,
                    containerColor = extras.coralAccent,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_task_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Görev Ekle")
                }
            }
        }
    ) { padding ->
        if (event == null) {
            Box(Modifier.fillMaxSize().padding(padding).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(Icons.Filled.Checklist, "Aktif Organizasyon Yok", "Önce bir organizasyon oluşturun.")
            }
            return@Scaffold
        }

        val completedCount = tasks.count { it.isDone() }
        val overdueTasks = tasks.filter { it.isOverdue() }
        val progress = if (tasks.isEmpty()) 0f else completedCount.toFloat() / tasks.size.toFloat()
        val totalEstimatedTl = tasks.filter { !it.isDone() }.sumOf { it.estimatedCostTl }

        val sortedTasks = remember(tasks) {
            tasks.sortedWith(
                compareBy<PrepTask> { it.isDone() }
                    .thenByDescending { it.isOverdue() }
                    .thenBy { it.resolvedPriority().sortRank }
            )
        }
        val filteredTasks = remember(sortedTasks, activeFilter) {
            when (activeFilter) {
                TaskListFilter.ALL -> sortedTasks
                TaskListFilter.PENDING -> sortedTasks.filter { it.resolvedStatus() == TaskStatus.PENDING }
                TaskListFilter.IN_PROGRESS -> sortedTasks.filter { it.resolvedStatus() == TaskStatus.IN_PROGRESS }
                TaskListFilter.COMPLETED -> sortedTasks.filter { it.isDone() }
                TaskListFilter.OVERDUE -> sortedTasks.filter { it.isOverdue() }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                EditorialCard(
                    containerColor = extras.blushAccent.copy(alpha = if (extras.isDark) 0.28f else 0.36f),
                    borderColor = extras.blushAccent,
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "hazırlık planım",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = GreatVibesFamily,
                                fontSize = 21.sp
                            ),
                            color = extras.coralDeep
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = "Genel İlerleme",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${(progress * 100).toInt()}% ($completedCount/${tasks.size})",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = extras.coralAccent
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = extras.coralAccent,
                            trackColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                        if (totalEstimatedTl > 0L) {
                            Text(
                                text = "Açık görevlerde tahmini bütçe yükü: ${Stage2InsightsAnalyzer.formatTl(totalEstimatedTl)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = extras.coralDeep
                            )
                        }
                        EditorialPrimaryButton(
                            onClick = { showAiPlanDialog = true },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_ai_prep_plan_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AI ile Eksik Görev Planı Oluştur")
                        }
                    }
                }
            }

            if (overdueTasks.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = extras.crimsonContainer,
                        border = BorderStroke(0.9.dp, extras.crimsonText.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { activeFilter = TaskListFilter.OVERDUE }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = extras.crimsonText, modifier = Modifier.size(18.dp))
                            Text(
                                text = "${overdueTasks.size} hazırlık görevinin hedef tarihi geçti. İncelemek için dokunun.",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = extras.crimsonText
                            )
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TaskListFilter.entries) { filter ->
                        val badgeCount = when (filter) {
                            TaskListFilter.ALL -> tasks.size
                            TaskListFilter.PENDING -> tasks.count { it.resolvedStatus() == TaskStatus.PENDING }
                            TaskListFilter.IN_PROGRESS -> tasks.count { it.resolvedStatus() == TaskStatus.IN_PROGRESS }
                            TaskListFilter.COMPLETED -> completedCount
                            TaskListFilter.OVERDUE -> overdueTasks.size
                        }
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text("${filter.label} ($badgeCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralAccent,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            if (filteredTasks.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Checklist,
                        title = if (tasks.isEmpty()) "Görev Listesi Boş" else "Bu Filtrede Görev Yok",
                        subtitle = if (tasks.isEmpty()) {
                            "Manuel görev ekleyin veya yapay zekâdan organizasyonunuza özel plan oluşturun."
                        } else {
                            "Tüm görevleri görmek için filtreyi \"Tümü\" olarak değiştirin."
                        },
                        actionLabel = if (tasks.isEmpty()) "Görev Ekle" else "Tümünü Göster",
                        onAction = {
                            if (tasks.isEmpty()) showAddDialog = true
                            else activeFilter = TaskListFilter.ALL
                        }
                    )
                }
            } else {
                items(filteredTasks, key = { it.id }) { task ->
                    val done = task.isDone()
                    val status = task.resolvedStatus()
                    val priority = task.resolvedPriority()
                    val overdue = task.isOverdue()
                    val dueFormatted = remember(task.dueDateMillis, task.dueDateLabel) {
                        val datePart = if (task.dueDateMillis > 0L) {
                            SimpleDateFormat("dd MMM yyyy", Locale("tr", "TR")).format(Date(task.dueDateMillis))
                        } else null
                        listOfNotNull(datePart, task.dueDateLabel).distinct().joinToString(" • ")
                    }

                    EditorialCard(
                        shape = RoundedCornerShape(20.dp),
                        borderColor = if (overdue) extras.crimsonText.copy(alpha = 0.55f) else extras.cardBorder,
                        modifier = Modifier.testTag("task_card_${task.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Checkbox(
                                    checked = done,
                                    onCheckedChange = { onToggleTask(event.id, task.id, it) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = extras.sageText,
                                        uncheckedColor = extras.coralAccent.copy(alpha = 0.7f)
                                    )
                                )
                                Column(
                                    modifier = Modifier.weight(1f).padding(top = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val prioBg = when (priority) {
                                            TaskPriority.HIGH -> extras.crimsonContainer
                                            TaskPriority.MEDIUM -> extras.amberContainer
                                            TaskPriority.LOW -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                        val prioFg = when (priority) {
                                            TaskPriority.HIGH -> extras.crimsonText
                                            TaskPriority.MEDIUM -> extras.amberText
                                            TaskPriority.LOW -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                        Surface(shape = RoundedCornerShape(999.dp), color = prioBg) {
                                            Text(
                                                text = "${priority.labelTr} Öncelik",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = prioFg,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        if (overdue) {
                                            Surface(shape = RoundedCornerShape(999.dp), color = extras.crimsonText) {
                                                Text(
                                                    text = "Gecikti",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                    )

                                    if (!task.description.isNullOrBlank()) {
                                        Text(
                                            text = task.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    val metaParts = buildList {
                                        add(task.category)
                                        if (dueFormatted.isNotBlank()) add(dueFormatted)
                                        if (task.estimatedCostTl > 0L) {
                                            add("~${Stage2InsightsAnalyzer.formatTl(task.estimatedCostTl)}")
                                        }
                                    }
                                    Text(
                                        text = metaParts.joinToString(" • "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = extras.coralDeep
                                    )
                                }

                                Row {
                                    IconButton(
                                        onClick = { editingTask = task },
                                        modifier = Modifier.testTag("edit_task_${task.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Görevi Düzenle", tint = extras.coralDeep)
                                    }
                                    IconButton(
                                        onClick = { onDeleteTask(event.id, task.id) },
                                        modifier = Modifier.testTag("delete_task_${task.id}")
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Görevi Sil", tint = extras.crimsonText)
                                    }
                                }
                            }

                            // Status Quick Switcher
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TaskStatus.entries.forEach { st ->
                                    val isSel = status == st
                                    val bg = if (isSel) when (st) {
                                        TaskStatus.COMPLETED -> extras.sageContainer
                                        TaskStatus.IN_PROGRESS -> extras.amberContainer
                                        TaskStatus.PENDING -> extras.blushAccent.copy(alpha = 0.55f)
                                    } else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    val fg = if (isSel) when (st) {
                                        TaskStatus.COMPLETED -> extras.sageText
                                        TaskStatus.IN_PROGRESS -> extras.amberText
                                        TaskStatus.PENDING -> extras.coralDeep
                                    } else MaterialTheme.colorScheme.onSurfaceVariant
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = bg,
                                        border = BorderStroke(
                                            width = if (isSel) 1.1.dp else 0.7.dp,
                                            color = if (isSel) fg else extras.cardBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { onUpdateTaskStatus(event.id, task.id, st) }
                                            .testTag("task_status_${task.id}_${st.name}")
                                    ) {
                                        Text(
                                            text = st.labelTr,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = fg,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskEditorDialog(
    initialTask: PrepTask?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String?,
        category: String,
        priority: TaskPriority,
        status: TaskStatus,
        dueDateLabel: String?,
        dueDateMillis: Long,
        estimatedCostTl: Long
    ) -> Unit
) {
    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        focusedBorderColor = extras.coralAccent,
        unfocusedBorderColor = extras.cardBorder,
        cursorColor = extras.coralAccent
    )
    var title by remember(initialTask?.id) { mutableStateOf(initialTask?.title ?: "") }
    var titleError by remember { mutableStateOf(false) }
    var description by remember(initialTask?.id) { mutableStateOf(initialTask?.description ?: "") }
    var category by remember(initialTask?.id) { mutableStateOf(initialTask?.category ?: "Genel") }
    var priority by remember(initialTask?.id) {
        mutableStateOf(initialTask?.resolvedPriority() ?: TaskPriority.MEDIUM)
    }
    var status by remember(initialTask?.id) {
        mutableStateOf(initialTask?.resolvedStatus() ?: TaskStatus.PENDING)
    }
    var dueLabel by remember(initialTask?.id) { mutableStateOf(initialTask?.dueDateLabel ?: "") }
    var dueMillis by remember(initialTask?.id) { mutableLongStateOf(initialTask?.dueDateMillis ?: 0L) }
    var costStr by remember(initialTask?.id) {
        mutableStateOf(initialTask?.estimatedCostTl?.takeIf { it > 0L }?.toString() ?: "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialTask == null) "Hazırlık Görevi Ekle" else "Hazırlık Görevini Düzenle",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.Bold
                )
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (it.isNotBlank()) titleError = false
                    },
                    label = { Text("Görev Başlığı *") },
                    isError = titleError,
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("task_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Açıklama / Not (Opsiyonel)") },
                    maxLines = 3,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori (Mekân, Müzik, Davetiye...)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Öncelik Seviyesi", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(p.labelTr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralAccent,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Text("Durum", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(st.labelTr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralAccent,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply {
                                if (dueMillis > 0L) timeInMillis = dueMillis
                            }
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    val picked = Calendar.getInstance().apply {
                                        set(y, m, d, 12, 0, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    dueMillis = picked.timeInMillis
                                    if (dueLabel.isBlank()) {
                                        dueLabel = SimpleDateFormat("dd MMM yyyy", Locale("tr", "TR")).format(picked.time)
                                    }
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        border = BorderStroke(1.dp, extras.coralAccent),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (dueMillis > 0L) {
                                SimpleDateFormat("dd MMM yyyy", Locale("tr", "TR")).format(Date(dueMillis))
                            } else "Son Tarih Seç",
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                    if (dueMillis > 0L) {
                        TextButton(onClick = { dueMillis = 0L }) { Text("Temizle") }
                    }
                }

                OutlinedTextField(
                    value = dueLabel,
                    onValueChange = { dueLabel = it },
                    label = { Text("Zaman Notu (Opsiyonel)") },
                    placeholder = { Text("Örn: Etkinlikten 2 hafta önce") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = costStr,
                    onValueChange = { costStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Tahmini Maliyet (TL - Opsiyonel)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        titleError = true
                    } else {
                        onSave(
                            title.trim(),
                            description.ifBlank { null },
                            category.ifBlank { "Genel" },
                            priority,
                            status,
                            dueLabel.ifBlank { null },
                            dueMillis,
                            costStr.toLongOrNull()?.coerceIn(0L, 100_000_000L) ?: 0L
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("confirm_save_task_button")
            ) { Text(if (initialTask == null) "Ekle" else "Güncelle") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

@Composable
private fun AiPrepPlanPreviewDialog(
    event: DavetimEvent,
    draftsState: UiState<List<AiPrepTaskDraft>>?,
    onGenerate: (focusNote: String?) -> Unit,
    onSaveDrafts: (List<AiPrepTaskDraft>) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = DavetimThemeExtras.colors
    var focusNote by remember { mutableStateOf("") }
    var selectedIndices by remember(draftsState) {
        mutableStateOf(
            if (draftsState is UiState.Success) draftsState.data.indices.toSet() else emptySet()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "AI Akıllı Hazırlık Planı",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.Bold
                )
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${event.title} (${event.eventType}) için mevcut listede olmayan eksik görevler önerilir. Kaydetmeden önce seçtiklerinizi düzenleyebilirsiniz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = focusNote,
                    onValueChange = { focusNote = it },
                    label = { Text("Özel Odak / İstek (Opsiyonel)") },
                    placeholder = { Text("Örn: Açık hava kır konsepti, düşük bütçe") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                EditorialPrimaryButton(
                    onClick = { onGenerate(focusNote.ifBlank { null }) },
                    enabled = draftsState !is UiState.Loading,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth().testTag("run_ai_prep_plan_button")
                ) {
                    if (draftsState is UiState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Plan Hazırlanıyor...")
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (draftsState is UiState.Success) "Yeniden Öner" else "Görev Önerileri Üret")
                    }
                }

                when (draftsState) {
                    is UiState.Error -> {
                        Surface(shape = RoundedCornerShape(12.dp), color = extras.crimsonContainer) {
                            Text(
                                text = draftsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.crimsonText,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    is UiState.Success -> {
                        val drafts = draftsState.data
                        drafts.forEachIndexed { idx, draft ->
                            val isChecked = idx in selectedIndices
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                border = BorderStroke(0.8.dp, if (isChecked) extras.coralAccent else extras.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        selectedIndices = if (isChecked) selectedIndices - idx else selectedIndices + idx
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            selectedIndices = if (checked) selectedIndices + idx else selectedIndices - idx
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = draft.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (draft.description.isNotBlank()) {
                                            Text(
                                                text = draft.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        val costPart = if (draft.estimatedCostTl > 0L) {
                                            " • ~${Stage2InsightsAnalyzer.formatTl(draft.estimatedCostTl)}"
                                        } else ""
                                        Text(
                                            text = "${draft.priority.labelTr} • ${draft.category} • ${draft.dueDateLabel}$costPart",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extras.coralDeep
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> Unit
                }
            }
        },
        confirmButton = {
            if (draftsState is UiState.Success) {
                val chosen = draftsState.data.filterIndexed { idx, _ -> idx in selectedIndices }
                Button(
                    onClick = { onSaveDrafts(chosen) },
                    enabled = chosen.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.testTag("save_ai_prep_drafts_button")
                ) {
                    Text("Seçilenleri Kaydet (${chosen.size})")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        }
    )
}

