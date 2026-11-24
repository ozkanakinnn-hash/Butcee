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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import com.example.data.model.UiState
import com.example.ui.components.DavetimHeartsLogo
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EventCoverImage
import com.example.ui.theme.AlabasterSurface
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberPending
import com.example.ui.theme.BlushRose
import com.example.ui.theme.ChampagneBorder
import com.example.ui.theme.ChampagneSurface
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.DavetimThemeCatalog
import com.example.ui.theme.DeepGold
import com.example.ui.theme.ErrorContainerRose
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeMuted
import com.example.ui.theme.WarmGold
import com.example.ui.viewmodel.DavetimViewModel
import com.example.util.EventReminderNotifier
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

    val attendingHeads = guests.filter { it.rsvpStatus == RsvpStatus.ATTENDING.name }.sumOf { it.partySize }
    val declinedCount = guests.count { it.rsvpStatus == RsvpStatus.DECLINED.name }
    val pendingCount = guests.count { it.rsvpStatus == RsvpStatus.PENDING.name }
    val photoCount = memories.count { it.mediaType == "PHOTO" }
    val videoCount = memories.count { it.mediaType == "VIDEO" }
    val recentMemories = remember(memories) {
        memories.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.take(8)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // SaaS Organizer Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    DavetimHeartsLogo(size = 38.dp, tint = WarmGold)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Merhaba, $firstName",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EspressoDark
                        )
                        Text(
                            text = "DAVETİM Organizasyon Paneli",
                            style = MaterialTheme.typography.labelMedium,
                            color = TaupeMuted
                        )
                    }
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

        // Hero Event Card with Photographic Cover
        item {
            if (eventsState is UiState.Loading) {
                DashboardSkeletonHero()
            } else if (activeEvent != null) {
                val preset = DavetimThemeCatalog.resolvePreset(activeEvent.templateCategory, activeEvent.eventType)
                val daysLeft = DavetimViewModel.computeDaysRemaining(activeEvent.eventDateMillis)
                val completedTasks = tasks.count { it.completed }

                Card(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(198.dp)
                        .clickable(onClick = onOpenInvitationStudio)
                        .testTag("dashboard_hero_card"),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                    border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.55f))
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        EventCoverImage(
                            coverImageUri = activeEvent.coverImageUri,
                            preset = preset,
                            contentDescription = activeEvent.title,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.30f),
                                            Color.Black.copy(alpha = 0.58f),
                                            Color.Black.copy(alpha = 0.88f)
                                        )
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "${preset.badgeEmoji} ${activeEvent.eventType.uppercase()} • ${activeEvent.eventDate}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFFF3DEC0),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                if (daysLeft != null) {
                                    Surface(
                                        color = WarmGold,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = if (daysLeft == 0L) "Bugün!" else "$daysLeft gün kaldı",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            Column {
                                Text(
                                    text = activeEvent.hostNames,
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontFamily = PlayfairDisplayFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${activeEvent.venueName} • ${activeEvent.startTime}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFE7DAC6),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    HeroStatBadge("$attendingHeads Katılacak")
                                    HeroStatBadge("${memories.size} Anı")
                                    HeroStatBadge("$completedTasks/${tasks.size} Görev")
                                }
                            }
                        }
                    }
                }
            } else {
                EmptyStateCard(
                    icon = Icons.Filled.Celebration,
                    title = "İlk Organizasyonunuzu Oluşturun",
                    subtitle = "Düğün, nişan, kına, doğum günü, baby shower veya mezuniyet için tema motoruyla dakikalar içinde davetiye hazırlayın.",
                    actionLabel = "Etkinlik Oluştur",
                    onAction = onCreateEvent
                )
            }
        }

        // SaaS KPI Summary Grid
        if (activeEvent != null) {
            item {
                Text(
                    text = "Canlı Organizasyon Özeti",
                    style = MaterialTheme.typography.titleMedium,
                    color = EspressoDark
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardKpiCard(
                        icon = Icons.Filled.Group,
                        label = "Toplam Davetli",
                        value = "${guests.size}",
                        tint = DeepGold,
                        containerColor = ChampagneSurface,
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenGuests)
                    )
                    DashboardKpiCard(
                        icon = Icons.Filled.CheckCircle,
                        label = "Katılacak",
                        value = "$attendingHeads",
                        tint = SageSuccess,
                        containerColor = SageContainer,
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenGuests)
                    )
                    DashboardKpiCard(
                        icon = Icons.Filled.Cancel,
                        label = "Katılamayan",
                        value = "$declinedCount",
                        tint = ErrorCrimson,
                        containerColor = ErrorContainerRose,
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenGuests)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardKpiCard(
                        icon = Icons.Filled.HourglassTop,
                        label = "Yanıt Beklenen",
                        value = "$pendingCount",
                        tint = AmberPending,
                        containerColor = AmberContainer,
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenGuests)
                    )
                    DashboardKpiCard(
                        icon = Icons.Filled.PhotoCamera,
                        label = "Toplanan Anı",
                        value = "${photoCount}F / ${videoCount}V",
                        tint = DeepGold,
                        containerColor = AlabasterSurface,
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenGallery)
                    )
                }
            }
        }

        // Multi-event switcher with distinct photographic thumbnails per event
        if (events.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Yaklaşan Etkinliklerim (${events.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = EspressoDark
                    )
                    TextButton(onClick = onOpenAllEvents) {
                        Text("Tümünü Gör", color = DeepGold)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(events, key = { it.id }) { event ->
                        val isSelected = event.id == activeEvent?.id
                        val preset = DavetimThemeCatalog.resolvePreset(event.templateCategory, event.eventType)
                        Card(
                            modifier = Modifier
                                .width(204.dp)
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
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(82.dp)
                                ) {
                                    EventCoverImage(
                                        coverImageUri = event.coverImageUri,
                                        preset = preset,
                                        contentDescription = event.hostNames,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                                                )
                                            )
                                    )
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.52f),
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(8.dp)
                                    ) {
                                        Text(
                                            text = "${preset.badgeEmoji} ${event.eventType}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = event.hostNames,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = EspressoDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${event.eventDate} • ${event.startTime}",
                                        style = MaterialTheme.typography.bodySmall,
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
        }

        // Recent Memories Strip
        if (recentMemories.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Son Yüklenen Anılar",
                        style = MaterialTheme.typography.titleLarge,
                        color = EspressoDark
                    )
                    TextButton(onClick = onOpenGallery) {
                        Text("Galeriye Git", color = DeepGold)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(recentMemories, key = { it.id }) { mem ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, ChampagneBorder),
                            modifier = Modifier
                                .size(width = 108.dp, height = 122.dp)
                                .clickable(onClick = onOpenGallery)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                AsyncImage(
                                    model = mem.localFileUri,
                                    contentDescription = mem.fileName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (mem.mediaType == "VIDEO") {
                                    Icon(
                                        Icons.Filled.Videocam,
                                        contentDescription = "Video",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(20.dp)
                                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                                            .padding(3.dp)
                                    )
                                }
                                if (!mem.guestName.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .align(Alignment.BottomCenter)
                                            .background(Color.Black.copy(alpha = 0.58f))
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = mem.guestName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Primary Quick Actions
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
                    title = "Etkinlik Oluştur",
                    subtitle = "14 kategori tema motoru",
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
                    title = "Anı Galerisi",
                    subtitle = "${memories.size} medya & ZIP",
                    onClick = onOpenGallery,
                    testTag = "quick_gallery",
                    modifier = Modifier.weight(1f)
                )
                QuickActionCard(
                    icon = Icons.Filled.AutoAwesome,
                    title = "AI Stüdyo",
                    subtitle = "Asistan & görsel üret",
                    onClick = onOpenAiStudio,
                    testTag = "quick_ai",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Organizer Tools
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
                    title = "Davetiye Tasarlama Stüdyosu",
                    subtitle = "Tema seç, font & yerleşim ayarla, WhatsApp ile paylaş",
                    onClick = onOpenInvitationStudio,
                    testTag = "tool_invitation_studio"
                )
                ToolRowCard(
                    icon = Icons.Filled.QrCode2,
                    title = "QR Kod & Misafir Yükleme Portalı",
                    subtitle = "Masa QR kartı paylaş, uygulamasız fotoğraf topla",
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

@Composable
private fun DashboardSkeletonHero() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp),
        shape = RoundedCornerShape(24.dp),
        color = ChampagneSurface,
        border = BorderStroke(1.dp, ChampagneBorder)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = WarmGold)
        }
    }
}

@Composable
private fun DashboardKpiCard(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, ChampagneBorder.copy(alpha = 0.8f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = EspressoDark,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TaupeMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_notification_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
        border = BorderStroke(1.dp, ChampagneBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
                    text = "Misafir Özeti: $attendingHeads katılıyor • $pendingCount bekliyor • $declinedCount katılmıyor",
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
        color = Color.White.copy(alpha = 0.20f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Organizasyonlarım",
                        style = MaterialTheme.typography.headlineLarge,
                        color = EspressoDark
                    )
                    Text(
                        text = "Tüm özel etkinliklerinizi tek panelde yönetin.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TaupeMuted
                    )
                }
                Button(
                    onClick = onCreateNew,
                    colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp).testTag("events_add_button")
                ) {
                    Text("+ Yeni")
                }
            }
        }

        when (eventsState) {
            is UiState.Loading -> item {
                DashboardSkeletonHero()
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
                        val preset = DavetimThemeCatalog.resolvePreset(event.templateCategory, event.eventType)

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
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EventCoverImage(
                                    coverImageUri = event.coverImageUri,
                                    preset = preset,
                                    contentDescription = event.title,
                                    modifier = Modifier
                                        .size(width = 76.dp, height = 88.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = WarmGold.copy(alpha = 0.18f)
                                        ) {
                                            Text(
                                                text = "${preset.badgeEmoji} ${event.eventType}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = DeepGold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        if (isActive) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Aktif",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = SageSuccess
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = event.hostNames,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = EspressoDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${event.eventDate} • ${event.venueName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TaupeMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (daysLeft != null) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = if (daysLeft == 0L) "Bugün!" else "$daysLeft gün kaldı",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DeepGold
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { pendingDelete = event },
                                    modifier = Modifier.size(48.dp)
                                ) {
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
