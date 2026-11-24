package com.example.ui.screens

import android.Manifest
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.AlabasterSurface
import com.example.ui.theme.ChampagneBorder
import com.example.ui.theme.ChampagneSurface
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.DeepGold
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeMuted
import com.example.ui.theme.WarmGold
import com.example.util.EventReminderNotifier
import com.example.util.QrAndMediaUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestManagementScreen(
    event: DavetimEvent?,
    guestsState: UiState<List<Guest>>,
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
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val guests = (guestsState as? UiState.Success)?.data.orEmpty()
    var filterStatus by remember { mutableStateOf<RsvpStatus?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingGuest by remember { mutableStateOf<Guest?>(null) }
    var deletingGuest by remember { mutableStateOf<Guest?>(null) }
    var qrGuest by remember { mutableStateOf<Guest?>(null) }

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
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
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
                            .border(1.dp, ChampagneBorder, RoundedCornerShape(16.dp))
                    )
                    Text(
                        text = guestUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = DeepGold,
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
                    colors = ButtonDefaults.buttonColors(containerColor = WarmGold)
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
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Misafir Listem")
                        if (event != null) {
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = TaupeMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = {
                    if (event != null) {
                        IconButton(
                            onClick = { triggerGuestListNotification() },
                            modifier = Modifier.testTag("guest_notify_button")
                        ) {
                            Icon(
                                Icons.Filled.NotificationsActive,
                                contentDescription = "Yaklaşan Etkinlik Bildirimi Gönder",
                                tint = DeepGold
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
                            Icon(Icons.Filled.Download, contentDescription = "Listeyi Dışa Aktar")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CreamBackground)
            )
        },
        floatingActionButton = {
            if (event != null) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = WarmGold,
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
                    CircularProgressIndicator(color = WarmGold)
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
            val matchesSearch = normalizedQuery.isEmpty() ||
                guest.fullName.lowercase().contains(normalizedQuery) ||
                guest.phone.orEmpty().lowercase().contains(normalizedQuery) ||
                guest.groupTag.orEmpty().lowercase().contains(normalizedQuery) ||
                guest.tableNumber.orEmpty().lowercase().contains(normalizedQuery)
            matchesStatus && matchesSearch
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GuestStatChip("Toplam", "$totalHeads kişi", EspressoDark, Modifier.weight(1f))
                    GuestStatChip("Geliyor", "$attendingHeads kişi", SageSuccess, Modifier.weight(1f))
                    GuestStatChip("Bekliyor", "$pendingHeads kişi", DeepGold, Modifier.weight(1f))
                    GuestStatChip("Gelmiyor", "$declinedHeads kişi", ErrorCrimson, Modifier.weight(1f))
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("İsim, grup, masa veya telefon ara...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TaupeMuted) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Aramayı temizle")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("guest_search_input")
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filterStatus == null,
                            onClick = { filterStatus = null },
                            label = { Text("Tümü (${guests.size})") }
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
                            label = { Text(chipTitle) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WarmGold,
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
                                searchQuery = ""
                            }
                        }
                    )
                }
            } else {
                items(visibleGuests, key = { it.id }) { guest ->
                    val currentStatus = RsvpStatus.fromRaw(guest.rsvpStatus)
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
                        border = BorderStroke(1.dp, ChampagneBorder),
                        modifier = Modifier.testTag("guest_card_${guest.id}")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = guest.fullName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = EspressoDark
                                    )
                                    val meta = listOfNotNull(
                                        "${guest.partySize} Kişi",
                                        guest.groupTag?.takeIf { it.isNotBlank() },
                                        guest.tableNumber?.takeIf { it.isNotBlank() }?.let { "Masa $it" }
                                    ).joinToString(" • ")
                                    Text(meta, style = MaterialTheme.typography.bodyMedium, color = TaupeMuted)

                                    val cleanPhone = guest.phone?.takeIf { it.isNotBlank() }
                                    if (cleanPhone != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Filled.Phone,
                                                contentDescription = null,
                                                tint = DeepGold,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(cleanPhone, style = MaterialTheme.typography.labelMedium, color = EspressoDark)
                                        }
                                    }

                                    val cleanNote = guest.note?.takeIf { it.isNotBlank() }
                                    if (cleanNote != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Not: $cleanNote",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TaupeMuted
                                        )
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = { qrGuest = guest },
                                        modifier = Modifier.testTag("qr_guest_${guest.id}")
                                    ) {
                                        Icon(Icons.Filled.QrCode2, contentDescription = "Kişiye Özel QR Kod", tint = WarmGold)
                                    }
                                    IconButton(
                                        onClick = { editingGuest = guest },
                                        modifier = Modifier.testTag("edit_guest_${guest.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Misafiri Düzenle", tint = DeepGold)
                                    }
                                    IconButton(
                                        onClick = { deletingGuest = guest },
                                        modifier = Modifier.testTag("delete_guest_${guest.id}")
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Misafiri Sil", tint = ErrorCrimson)
                                    }
                                }
                            }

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
                                        RsvpStatus.ATTENDING -> SageContainer
                                        RsvpStatus.DECLINED -> MaterialTheme.colorScheme.errorContainer
                                        RsvpStatus.PENDING -> WarmGold.copy(alpha = 0.22f)
                                    } else ChampagneSurface.copy(alpha = 0.45f)

                                    val accentTint = when (st) {
                                        RsvpStatus.ATTENDING -> SageSuccess
                                        RsvpStatus.DECLINED -> ErrorCrimson
                                        RsvpStatus.PENDING -> DeepGold
                                    }
                                    val icon = when (st) {
                                        RsvpStatus.ATTENDING -> Icons.Filled.CheckCircle
                                        RsvpStatus.DECLINED -> Icons.Filled.Cancel
                                        RsvpStatus.PENDING -> Icons.Filled.Schedule
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = bgColor,
                                        border = BorderStroke(
                                            width = if (isSel) 1.5.dp else 1.dp,
                                            color = if (isSel) accentTint else ChampagneBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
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
                                                tint = if (isSel) accentTint else TaupeMuted,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = shortLabel,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (isSel) EspressoDark else TaupeMuted,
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
                    modifier = Modifier.fillMaxWidth().testTag("guest_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Telefon (Opsiyonel)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("guest_phone_input")
                )

                // Party size stepper
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Kişi Sayısı", style = MaterialTheme.typography.titleSmall, color = EspressoDark)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { if (partySize > 1L) partySize-- },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(40.dp)
                        ) { Text("-") }
                        Text(
                            text = "$partySize",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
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
                        modifier = Modifier.weight(1.2f).testTag("guest_group_input")
                    )
                    OutlinedTextField(
                        value = tableNum,
                        onValueChange = { tableNum = it },
                        label = { Text("Masa No") },
                        singleLine = true,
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

                Text("Davetiye Durumu", style = MaterialTheme.typography.titleSmall, color = EspressoDark)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        RsvpStatus.ATTENDING to "Geliyor",
                        RsvpStatus.PENDING to "Bekliyor",
                        RsvpStatus.DECLINED to "Gelmiyor"
                    ).forEach { (st, label) ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WarmGold,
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
                colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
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
private fun GuestStatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = AlabasterSurface,
        border = BorderStroke(1.dp, ChampagneBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
            Text(label, style = MaterialTheme.typography.labelSmall, color = TaupeMuted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrepChecklistScreen(
    event: DavetimEvent?,
    tasksState: UiState<List<PrepTask>>,
    onBack: () -> Unit,
    onAddTask: (eventId: String, title: String, category: String, dueDateLabel: String?) -> Unit,
    onToggleTask: (eventId: String, taskId: String, completed: Boolean) -> Unit,
    onDeleteTask: (eventId: String, taskId: String) -> Unit
) {
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    var showAddDialog by remember { mutableStateOf(false) }

    if (event != null && showAddDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Genel") }
        var due by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Hazırlık Görevi Ekle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Görev Başlığı *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("task_title_input")
                    )
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Kategori (Mekân, Müzik, Davetiye...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = due,
                        onValueChange = { due = it },
                        label = { Text("Hedef Zaman (Opsiyonel)") },
                        placeholder = { Text("Örn: Etkinlikten 2 hafta önce") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onAddTask(event.id, title, category, due.ifBlank { null })
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmGold)
                ) { Text("Ekle") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("İptal") }
            }
        )
    }

    Scaffold(
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = { Text("Organizasyon Hazırlık Takvimi") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CreamBackground)
            )
        },
        floatingActionButton = {
            if (event != null) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = WarmGold,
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

        val completedCount = tasks.count { it.completed }
        val progress = if (tasks.isEmpty()) 0f else completedCount.toFloat() / tasks.size.toFloat()

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
                    border = BorderStroke(1.dp, ChampagneBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Genel İlerleme", style = MaterialTheme.typography.titleMedium, color = EspressoDark)
                            Text("${(progress * 100).toInt()}% ($completedCount/${tasks.size})", color = DeepGold, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            color = WarmGold,
                            trackColor = ChampagneBorder,
                            modifier = Modifier.fillMaxWidth().height(8.dp)
                        )
                    }
                }
            }

            if (tasks.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Checklist,
                        title = "Görev Listesi Boş",
                        subtitle = "Salon, fotoğrafçı, müzik gibi hazırlık adımlarınızı ekleyin.",
                        actionLabel = "Görev Ekle",
                        onAction = { showAddDialog = true }
                    )
                }
            } else {
                items(tasks, key = { it.id }) { task ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
                        border = BorderStroke(1.dp, ChampagneBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleTask(event.id, task.id, !task.completed) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = task.completed,
                                onCheckedChange = { onToggleTask(event.id, task.id, it) },
                                colors = CheckboxDefaults.colors(checkedColor = SageSuccess)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (task.completed) TaupeMuted else EspressoDark
                                )
                                Text(
                                    text = listOfNotNull(task.category, task.dueDateLabel).joinToString(" • "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = DeepGold
                                )
                            }
                            IconButton(onClick = { onDeleteTask(event.id, task.id) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Görevi Sil", tint = ErrorCrimson)
                            }
                        }
                    }
                }
            }
        }
    }
}
