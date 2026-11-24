package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.util.EventReminderNotifier
import com.example.data.model.DavetimCatalog
import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import com.example.data.model.UiState
import com.example.ui.components.DavetimHeartsLogo
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.AlabasterSurface
import com.example.ui.theme.BlushRose
import com.example.ui.theme.ChampagneBorder
import com.example.ui.theme.ChampagneSurface
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.DeepGold
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeMuted
import com.example.ui.theme.WarmGold
import com.example.ui.viewmodel.DavetimViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    displayName: String,
    eventsState: UiState<List<DavetimEvent>>,
    activeEvent: DavetimEvent?,
    guestsState: UiState<List<Guest>>,
    tasksState: UiState<List<PrepTask>>,
    memoriesState: UiState<List<MemoryItem>>,
    onSelectEvent: (String) -> Unit,
    onCreateEvent: () -> Unit,
    onOpenInvitationStudio: () -> Unit,
    onOpenGuests: () -> Unit,
    onOpenQrUpload: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenAiStudio: () -> Unit,
    onOpenPrepTasks: () -> Unit,
    onOpenVoiceBook: () -> Unit,
    onOpenPackages: () -> Unit,
    onOpenAllEvents: () -> Unit,
    onNotifyMessage: (String) -> Unit = {}
) {
    val firstName = displayName.substringBefore(" ").ifBlank { "Organizatör" }
    val events = (eventsState as? UiState.Success)?.data.orEmpty()
    val guests = (guestsState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val memories = (memoriesState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header greeting
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Merhaba $firstName! 👋",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = PlayfairDisplayFamily
                        ),
                        color = EspressoDark
                    )
                    Text(
                        text = "Organizasyonlarını kolayca yönet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TaupeMuted
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = ChampagneSurface,
                    border = BorderStroke(1.dp, ChampagneBorder),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onOpenPackages)
                        .testTag("dashboard_packages_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WorkspacePremium,
                            contentDescription = "Paketler",
                            tint = DeepGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Paketler", style = MaterialTheme.typography.labelMedium, color = EspressoDark)
                    }
                }
            }
        }

        // Hero Countdown Card
        item {
            if (eventsState is UiState.Loading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = WarmGold)
                }
            } else if (activeEvent != null) {
                val daysLeft = DavetimViewModel.computeDaysRemaining(activeEvent.eventDateMillis)
                val attendingCount = guests.filter { it.rsvpStatus == RsvpStatus.ATTENDING.name }.sumOf { it.partySize }
                val completedTasks = tasks.count { it.completed }
                Card(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenInvitationStudio)
                        .testTag("dashboard_hero_card"),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF4A3126), Color(0xFF8C6635))
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${activeEvent.eventType.uppercase()} • ${activeEvent.eventDate}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFF3DEC0)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (daysLeft != null) {
                                        "${activeEvent.hostNames} • $daysLeft gün kaldı"
                                    } else {
                                        activeEvent.hostNames
                                    },
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = PlayfairDisplayFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    HeroStatBadge("$attendingCount Katılımcı")
                                    HeroStatBadge("${memories.size} Anı")
                                    HeroStatBadge("$completedTasks/${tasks.size} Görev")
                                }
                            }
                            DavetimHeartsLogo(size = 46.dp, tint = Color(0xFFE8C67D))
                        }
                    }
                }
            } else {
                EmptyStateCard(
                    icon = Icons.Filled.Celebration,
                    title = "İlk Organizasyonunuzu Oluşturun",
                    subtitle = "Düğün, nişan, kına, söz veya doğum günü için dakikalar içinde zarif bir dijital davetiye ve QR anı albümü hazırlayın.",
                    actionLabel = "Yeni Organizasyon Oluştur",
                    onAction = onCreateEvent
                )
            }
        }

        // Horizontal Events Strip
        if (events.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Organizasyonlarım",
                        style = MaterialTheme.typography.titleLarge,
                        color = EspressoDark
                    )
                    TextButton(onClick = onOpenAllEvents) {
                        Text("Tümünü Gör >", color = DeepGold)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(events, key = { it.id }) { event ->
                        val isSelected = event.id == activeEvent?.id
                        Card(
                            modifier = Modifier
                                .width(196.dp)
                                .clickable { onSelectEvent(event.id) }
                                .testTag("event_strip_card_${event.id}"),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) ChampagneSurface else AlabasterSurface
                            ),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) WarmGold else ChampagneBorder
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = event.eventType,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = DeepGold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = event.hostNames,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EspressoDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${event.eventDate} • ${event.startTime}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TaupeMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2x2 Primary Quick Actions matching mockup
        item {
            Text(
                text = "Hızlı İşlemler",
                style = MaterialTheme.typography.titleLarge,
                color = EspressoDark
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickActionCard(
                    icon = Icons.Filled.AddCircleOutline,
                    title = "Yeni Organizasyon",
                    subtitle = "Etkinlik & davetiye kur",
                    onClick = onCreateEvent,
                    testTag = "quick_new_event",
                    modifier = Modifier.weight(1f)
                )
                QuickActionCard(
                    icon = Icons.Filled.Group,
                    title = "Misafir Listem",
                    subtitle = "${guests.size} davetli & LCV",
                    onClick = onOpenGuests,
                    testTag = "quick_guests",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickActionCard(
                    icon = Icons.Filled.PhotoLibrary,
                    title = "Fotoğraf Albümlerim",
                    subtitle = "${memories.size} anı & ZIP indir",
                    onClick = onOpenGallery,
                    testTag = "quick_gallery",
                    modifier = Modifier.weight(1f)
                )
                QuickActionCard(
                    icon = Icons.Filled.AutoAwesome,
                    title = "AI Asistanı",
                    subtitle = "Davetiye & planlama",
                    onClick = onOpenAiStudio,
                    testTag = "quick_ai",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Secondary feature shortcuts
        item {
            Text(
                text = "Etkinlik Araçları",
                style = MaterialTheme.typography.titleLarge,
                color = EspressoDark
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolRowCard(
                    icon = Icons.Filled.EditNote,
                    title = "Davetiyeyi Özelleştir ve Paylaş",
                    subtitle = "Şablon seç, düzenle, WhatsApp ile gönder",
                    onClick = onOpenInvitationStudio,
                    testTag = "tool_invitation_studio"
                )
                ToolRowCard(
                    icon = Icons.Filled.QrCode2,
                    title = "QR Kod & Misafir Yükleme Portalı",
                    subtitle = "Masa QR kartı indir, uygulamasız fotoğraf topla",
                    onClick = onOpenQrUpload,
                    testTag = "tool_qr_upload"
                )
                ToolRowCard(
                    icon = Icons.Filled.Checklist,
                    title = "Organizasyon Hazırlık Takvimi",
                    subtitle = "${tasks.count { it.completed }}/${tasks.size} görev tamamlandı",
                    onClick = onOpenPrepTasks,
                    testTag = "tool_prep_tasks"
                )
                ToolRowCard(
                    icon = Icons.Filled.Mic,
                    title = "Sesli Anı Defteri",
                    subtitle = "Misafirlerinizin sesli tebriklerini dinleyin",
                    onClick = onOpenVoiceBook,
                    testTag = "tool_voice_book"
                )
            }
        }

        // Approaching event & Firestore guest list notifications card
        if (activeEvent != null) {
            item {
                ApproachingEventNotificationCard(
                    event = activeEvent,
                    guests = guests,
                    onNotifyMessage = onNotifyMessage
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApproachingEventNotificationCard(
    event: DavetimEvent,
    guests: List<Guest>,
    onNotifyMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var autoEnabled by remember { mutableStateOf(EventReminderNotifier.isAutoReminderEnabled(context)) }
    var leadDays by remember { mutableLongStateOf(EventReminderNotifier.getReminderLeadDays(context)) }
    var hasPermission by remember { mutableStateOf(EventReminderNotifier.hasNotificationPermission(context)) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted || EventReminderNotifier.hasNotificationPermission(context)
        if (hasPermission) {
            pendingAction?.invoke()
        } else {
            onNotifyMessage("Bildirim göndermek için sistem bildirim izni gereklidir.")
        }
        pendingAction = null
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (EventReminderNotifier.hasNotificationPermission(context)) {
            hasPermission = true
            action()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingAction = action
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    val daysLeft = EventReminderNotifier.computeCalendarDaysUntil(event.eventDateMillis)
    val attendingHeads = guests.filter { it.rsvpStatus == RsvpStatus.ATTENDING.name }.sumOf { it.partySize }
    val pendingCount = guests.count { it.rsvpStatus == RsvpStatus.PENDING.name }
    val declinedCount = guests.count { it.rsvpStatus == RsvpStatus.DECLINED.name }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("dashboard_notification_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
        border = BorderStroke(1.dp, ChampagneBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ChampagneSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = DeepGold
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Etkinlik & Misafir Bildirimleri",
                            style = MaterialTheme.typography.titleMedium,
                            color = EspressoDark
                        )
                        Text(
                            text = when {
                                daysLeft == null -> "${event.hostNames} • Tarih bekliyor"
                                daysLeft == 0L -> "${event.hostNames} • Bugün büyük gün!"
                                daysLeft == 1L -> "${event.hostNames} • Yarın!"
                                daysLeft > 1L -> "${event.hostNames} • $daysLeft gün kaldı"
                                else -> "${event.hostNames} • Etkinlik tarihi geçti"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = DeepGold
                        )
                    }
                }
                Switch(
                    checked = autoEnabled,
                    onCheckedChange = { checked ->
                        if (checked) {
                            runWithNotificationPermission {
                                EventReminderNotifier.setAutoReminderEnabled(context, true)
                                autoEnabled = true
                                val trigger = EventReminderNotifier.scheduleApproachingEventReminder(
                                    context, event, guests, leadDays
                                )
                                val dateStr = trigger?.let {
                                    SimpleDateFormat("dd MMM HH:mm", Locale("tr", "TR")).format(Date(it))
                                }
                                onNotifyMessage(
                                    if (dateStr != null) "Otomatik hatırlatıcı kuruldu ($dateStr)."
                                    else "Otomatik hatırlatıcı etkinleştirildi."
                                )
                            }
                        } else {
                            EventReminderNotifier.setAutoReminderEnabled(context, false)
                            EventReminderNotifier.cancelScheduledReminder(context, event.id)
                            autoEnabled = false
                            onNotifyMessage("Otomatik hatırlatıcı kapatıldı.")
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = WarmGold
                    ),
                    modifier = Modifier.testTag("notifications_auto_switch")
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ChampagneSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Firestore Misafir Özeti: $attendingHeads kişi katılıyor • $pendingCount yanıt bekliyor • $declinedCount katılmıyor",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EspressoDark,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            Text("Hatırlatma Süresi", style = MaterialTheme.typography.labelLarge, color = TaupeMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1L to "1 Gün Önce", 3L to "3 Gün Önce", 7L to "7 Gün Önce").forEach { (days, label) ->
                    FilterChip(
                        selected = leadDays == days,
                        onClick = {
                            leadDays = days
                            EventReminderNotifier.setReminderLeadDays(context, days)
                            if (autoEnabled && hasPermission) {
                                EventReminderNotifier.scheduleApproachingEventReminder(context, event, guests, days)
                                onNotifyMessage("Hatırlatma zamanı $label olarak güncellendi.")
                            }
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WarmGold,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Button(
                onClick = {
                    runWithNotificationPermission {
                        val sent = EventReminderNotifier.sendApproachingEventNotification(context, event, guests)
                        onNotifyMessage(
                            if (sent) "Yaklaşan etkinlik bildirimi gönderildi!"
                            else "Bildirim gönderilemedi. Lütfen bildirim izinlerini kontrol edin."
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("send_approaching_notification_button")
            ) {
                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Şimdi Bildirim Gönder")
            }
        }
    }
}

@Composable
private fun HeroStatBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.16f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun QuickActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
        border = BorderStroke(1.dp, ChampagneBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(BlushRose.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = DeepGold)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = EspressoDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TaupeMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ToolRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
        border = BorderStroke(1.dp, ChampagneBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(ChampagneSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = DeepGold)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = EspressoDark)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TaupeMuted)
            }
        }
    }
}

@Composable
fun EventsListScreen(
    eventsState: UiState<List<DavetimEvent>>,
    activeEventId: String?,
    onSelectAndOpen: (String) -> Unit,
    onCreateNew: () -> Unit,
    onDeleteEvent: (String) -> Unit
) {
    var pendingDelete by remember { mutableStateOf<DavetimEvent?>(null) }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Organizasyonu Sil") },
            text = { Text("\"${target.hostNames}\" organizasyonu ve tüm misafir/anı kayıtları kalıcı olarak silinecek. Onaylıyor musunuz?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEvent(target.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson)
                ) { Text("Sil") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Vazgeç") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Organizasyonlarım",
                        style = MaterialTheme.typography.headlineLarge,
                        color = EspressoDark
                    )
                    Text(
                        text = "Söz, nişan, kına ve düğünlerinizi tek hesapta yönetin.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TaupeMuted
                    )
                }
                Button(
                    onClick = onCreateNew,
                    colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("events_add_button")
                ) {
                    Text("+ Yeni")
                }
            }
        }

        when (eventsState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = WarmGold)
                }
            }
            is UiState.Error -> item {
                EmptyStateCard(Icons.Filled.Celebration, "Yüklenemedi", eventsState.message)
            }
            is UiState.Success -> {
                if (eventsState.data.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Celebration,
                            title = "Henüz organizasyonunuz yok",
                            subtitle = "İlk dijital davetiyenizi ve QR albümünüzü hemen oluşturun.",
                            actionLabel = "Organizasyon Oluştur",
                            onAction = onCreateNew
                        )
                    }
                } else {
                    items(eventsState.data, key = { it.id }) { event ->
                        val isActive = event.id == activeEventId
                        val daysLeft = DavetimViewModel.computeDaysRemaining(event.eventDateMillis)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectAndOpen(event.id) }
                                .testTag("event_list_item_${event.id}"),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActive) ChampagneSurface else AlabasterSurface
                            ),
                            border = BorderStroke(
                                width = if (isActive) 2.dp else 1.dp,
                                color = if (isActive) WarmGold else ChampagneBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = WarmGold.copy(alpha = 0.18f)
                                        ) {
                                            Text(
                                                text = event.eventType,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = DeepGold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        if (isActive) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Aktif",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = SageSuccess
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = event.hostNames,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = EspressoDark
                                    )
                                    Text(
                                        text = "${event.eventDate} • ${event.startTime} — ${event.venueName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TaupeMuted
                                    )
                                    if (daysLeft != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "$daysLeft gün kaldı",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = DeepGold
                                        )
                                    }
                                }
                                IconButton(onClick = { pendingDelete = event }) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Organizasyonu Sil",
                                        tint = ErrorCrimson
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateEventScreen(
    onBack: () -> Unit,
    onCreateSubmit: (
        title: String,
        eventType: String,
        hostNames: String,
        eventDate: String,
        eventDateMillis: Long,
        startTime: String,
        venueName: String,
        address: String?,
        mapsUrl: String?,
        invitationMessage: String?,
        contactInfo: String?,
        rsvpDeadline: String?,
        templateCategory: String,
        accentColorHex: String
    ) -> Unit
) {
    var eventType by remember { mutableStateOf("Düğün") }
    var hostNames by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var eventDateMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 30L * 86_400_000L) }
    val dateFormat = remember { SimpleDateFormat("dd MMMM yyyy", Locale("tr", "TR")) }
    var eventDate by remember { mutableStateOf(dateFormat.format(Date(eventDateMillis))) }
    var showDatePicker by remember { mutableStateOf(false) }

    var startTime by remember { mutableStateOf("19:00") }
    var venueName by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var mapsUrl by remember { mutableStateOf("") }
    var invitationMessage by remember {
        mutableStateOf("Bu mutlu günümüzde sizleri de aramızda görmekten büyük onur duyarız.")
    }
    var contactInfo by remember { mutableStateOf("") }
    var rsvpDeadline by remember { mutableStateOf("") }
    var selectedTemplate by remember { mutableStateOf(DavetimCatalog.templates.first()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = eventDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        eventDateMillis = millis
                        eventDate = dateFormat.format(Date(millis))
                    }
                    showDatePicker = false
                }) { Text("Seç") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("İptal") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    Scaffold(
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = { Text("Yeni Organizasyon") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CreamBackground)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Organizasyon Türü", style = MaterialTheme.typography.titleMedium, color = EspressoDark)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DavetimCatalog.eventTypes.forEach { type ->
                    FilterChip(
                        selected = eventType == type,
                        onClick = { eventType = type },
                        label = { Text(type) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WarmGold,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            OutlinedTextField(
                value = hostNames,
                onValueChange = { hostNames = it },
                label = { Text("Gelin & Damat / Organizasyon Sahipleri *") },
                placeholder = { Text("Örn: Zeynep & Ahmet") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("create_host_names_input")
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Organizasyon Başlığı") },
                placeholder = { Text("Örn: Zeynep & Ahmet Düğünü") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("create_title_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1.4f).height(56.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(eventDate, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedTextField(
                    value = startTime,
                    onValueChange = { startTime = it },
                    label = { Text("Saat *") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = venueName,
                onValueChange = { venueName = it },
                label = { Text("Mekân Adı *") },
                placeholder = { Text("Örn: Saklı Bahçe Davet Alanı") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("create_venue_input")
            )

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Açık Adres") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = mapsUrl,
                onValueChange = { mapsUrl = it },
                label = { Text("Google Maps Konum Bağlantısı (Opsiyonel)") },
                placeholder = { Text("https://maps.google.com/...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = invitationMessage,
                onValueChange = { invitationMessage = it },
                label = { Text("Davet Mesajı") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = contactInfo,
                    onValueChange = { contactInfo = it },
                    label = { Text("İletişim") },
                    placeholder = { Text("05xx...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = rsvpDeadline,
                    onValueChange = { rsvpDeadline = it },
                    label = { Text("LCV Son Tarih") },
                    placeholder = { Text("1 Haziran") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Davetiye Şablonu", style = MaterialTheme.typography.titleMedium, color = EspressoDark)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(DavetimCatalog.templates, key = { it.id }) { tpl ->
                    val chosen = tpl.id == selectedTemplate.id
                    Card(
                        modifier = Modifier
                            .width(140.dp)
                            .clickable { selectedTemplate = tpl },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(tpl.bgHex)),
                        border = BorderStroke(if (chosen) 2.5.dp else 1.dp, if (chosen) WarmGold else Color(tpl.borderHex))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${tpl.badgeEmoji} ${tpl.name}", style = MaterialTheme.typography.labelLarge, color = Color(tpl.textHex))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(tpl.subtitle, style = MaterialTheme.typography.labelSmall, color = Color(tpl.textHex).copy(alpha = 0.75f), maxLines = 2)
                        }
                    }
                }
            }

            if (!validationError.isNullOrBlank()) {
                Text(validationError!!, color = ErrorCrimson, style = MaterialTheme.typography.bodyMedium)
            }

            Button(
                onClick = {
                    if (hostNames.isBlank() || venueName.isBlank()) {
                        validationError = "Lütfen organizasyon sahipleri ve mekân adı alanlarını doldurun."
                        return@Button
                    }
                    val finalTitle = title.ifBlank { "$hostNames $eventType" }
                    onCreateSubmit(
                        finalTitle,
                        eventType,
                        hostNames,
                        eventDate,
                        eventDateMillis,
                        startTime,
                        venueName,
                        address.ifBlank { null },
                        mapsUrl.ifBlank { null },
                        invitationMessage.ifBlank { null },
                        contactInfo.ifBlank { null },
                        rsvpDeadline.ifBlank { null },
                        selectedTemplate.name,
                        selectedTemplate.accentHex,
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("create_event_submit_button")
            ) {
                Text("Organizasyonu & Davetiyeyi Oluştur", style = MaterialTheme.typography.titleMedium)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
