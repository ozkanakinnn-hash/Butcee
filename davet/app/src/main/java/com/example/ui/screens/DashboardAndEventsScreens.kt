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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import com.example.data.model.UiState
import com.example.ui.components.DavetimUtilityBarActions
import com.example.ui.components.EditorialCard
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EditorialSectionHeader
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EventCoverImage
import com.example.ui.theme.CategoryShowcaseSpec
import com.example.ui.theme.DavetimThemeCatalog
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.EditorialCoralAccent
import com.example.ui.theme.GreatVibesFamily
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.categoryAtmosphereFor
import com.example.ui.viewmodel.DavetimViewModel
import com.example.util.EventReminderNotifier
import com.example.util.Stage2InsightsAnalyzer
import kotlinx.coroutines.isActive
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
    onSwitchActiveEvent: (String) -> Unit = onSelectEvent,
    onCreateEvent: () -> Unit,
    onCreateEventWithCategory: (String) -> Unit,
    onOpenInvitationStudio: () -> Unit,
    onOpenEventsTab: () -> Unit,
    onOpenGuests: () -> Unit,
    onOpenPrepTasks: () -> Unit,
    onToggleTask: (eventId: String, taskId: String, completed: Boolean) -> Unit,
    onOpenPhotosTab: () -> Unit,
    onOpenPackages: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    unreadAlertCount: Int = 0,
    onOpenNotifications: (() -> Unit)? = null
) {
    val extras = DavetimThemeExtras.colors
    val firstName = displayName.substringBefore(" ").ifBlank { "Organizatör" }
    val events = (eventsState as? UiState.Success)?.data.orEmpty()
    val guests = (guestsState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val memories = (memoriesState as? UiState.Success)?.data.orEmpty()
    val showcaseSpecs = remember { DavetimThemeCatalog.categoryShowcaseSpecs }
    val activeAtmosphere = categoryAtmosphereFor(activeEvent?.eventType, extras.isDark)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(top = 14.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Editorial Top Greeting + Avatar & Bell
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hoş geldin,",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = GreatVibesFamily,
                            fontSize = 22.sp
                        ),
                        color = extras.coralAccent
                    )
                    Text(
                        text = "Merhaba, $firstName",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DavetimUtilityBarActions(
                    onOpenProfile = onOpenProfile,
                    onOpenSettings = onOpenSettings,
                    avatarInitial = firstName.take(1),
                    unreadAlertCount = unreadAlertCount,
                    onOpenNotifications = onOpenNotifications
                )
            }
        }

        if (events.size > 1) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(events, key = { it.id }) { evt ->
                        val selected = evt.id == activeEvent?.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSwitchActiveEvent(evt.id) },
                            shape = RoundedCornerShape(999.dp),
                            label = {
                                Text(
                                    text = "${evt.hostNames} (${evt.eventType})",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralAccent,
                                selectedLabelColor = Color.White,
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.testTag("home_event_switcher_${evt.id}")
                        )
                    }
                }
            }
        }

        // If user has an active event: Show Editorial Hero + Reference Coral/Blush KPI Split Cards
        if (activeEvent != null) {
            val preset = DavetimThemeCatalog.resolvePreset(activeEvent.templateCategory, activeEvent.eventType)
            val daysLeft = DavetimViewModel.computeDaysRemaining(activeEvent.eventDateMillis)
            val attendingHeads = guests.filter { it.rsvpStatus == RsvpStatus.ATTENDING.name }.sumOf { it.partySize }
            val completedTasks = tasks.count { it.completed }
            val prepPercent = if (tasks.isNotEmpty()) ((completedTasks * 100) / tasks.size) else 0

            item {
                Card(
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, activeAtmosphere.borderTint),
                    elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clickable {
                            onSelectEvent(activeEvent.id)
                            onOpenInvitationStudio()
                        }
                        .testTag("vitrin_welcome_hero")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    ) {
                        EventCoverImage(
                            coverImageUri = activeEvent.coverImageUri,
                            preset = preset,
                            contentDescription = activeEvent.hostNames,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.22f),
                                            Color.Black.copy(alpha = 0.50f),
                                            Color.Black.copy(alpha = 0.86f)
                                        )
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.42f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = "${preset.badgeEmoji} ${activeEvent.eventType}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                color = Color.Black.copy(alpha = 0.42f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(onClick = onOpenPackages)
                                    .testTag("dashboard_packages_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.WorkspacePremium,
                                        contentDescription = "Paketler",
                                        tint = Color(0xFFFFD699),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Paketler", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = Color(0xFFF6D8CD),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${activeEvent.venueName} • ${activeEvent.eventDate}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFF2EAE4),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    color = extras.coralAccent,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable(onClick = onOpenEventsTab)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Detaya Git",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Dual Reference-Style KPI Cards: Coral Countdown + Blush Preparation/RSVP
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Coral Countdown Card (#F16B53)
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = extras.coralAccent),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(148.dp)
                            .clickable(onClick = onOpenInvitationStudio)
                            .testTag("home_countdown_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = activeEvent.eventType.lowercase(Locale("tr", "TR")),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = GreatVibesFamily,
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 21.sp
                                ),
                                color = Color.White.copy(alpha = 0.94f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    daysLeft == null -> "—"
                                    daysLeft == 0L -> "Bugün"
                                    else -> "$daysLeft"
                                },
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontSize = if (daysLeft == 0L) 30.sp else 40.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White,
                                maxLines = 1
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val compactDate = Stage2InsightsAnalyzer.formatCompactTurkishDate(activeEvent.eventDate)
                                Text(
                                    text = if (daysLeft == 0L) activeEvent.startTime else "gün kaldı • $compactDate",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = Color.White.copy(alpha = 0.92f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    // Blush Secondary Card (#E8CFC2)
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = extras.blushAccent),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(148.dp)
                            .clickable(onClick = onOpenGuests)
                            .testTag("home_rsvp_prep_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "hazırlık & davetli",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = GreatVibesFamily,
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 20.sp
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "%$prepPercent",
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontSize = 38.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1
                            )
                            Text(
                                text = "$attendingHeads katılımcı • $completedTasks/${tasks.size} görev",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Editorial Quick Navigation Strip
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        EditorialQuickPill(
                            icon = Icons.Filled.Celebration,
                            label = "Etkinliklerim (${events.size})",
                            onClick = onOpenEventsTab
                        )
                    }
                    item {
                        EditorialQuickPill(
                            icon = Icons.Filled.Add,
                            label = "Yeni Etkinlik",
                            highlighted = true,
                            onClick = onCreateEvent
                        )
                    }
                    item {
                        EditorialQuickPill(
                            icon = Icons.Filled.Group,
                            label = "Davetli Yanıtları",
                            onClick = onOpenGuests
                        )
                    }
                    item {
                        EditorialQuickPill(
                            icon = Icons.Filled.PhotoLibrary,
                            label = "Anılar (${memories.size})",
                            onClick = onOpenPhotosTab
                        )
                    }
                }
            }

            // Newly Uploaded Photos Preview Strip (if photos exist)
            if (memories.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            EditorialSectionHeader(
                                title = "Yeni Yüklenen Anılar",
                                actionLabel = "Tümünü Gör",
                                onActionClick = onOpenPhotosTab
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(memories.take(8), key = { it.id }) { mem ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    border = BorderStroke(0.8.dp, extras.cardBorder),
                                    modifier = Modifier
                                        .size(width = 96.dp, height = 116.dp)
                                        .clickable(onClick = onOpenPhotosTab)
                                ) {
                                    SubcomposeAsyncImage(
                                        model = mem.localFileUri,
                                        contentDescription = mem.guestName ?: mem.fileName,
                                        contentScale = ContentScale.Crop,
                                        loading = {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = extras.coralAccent
                                                )
                                            }
                                        },
                                        error = {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PhotoLibrary,
                                                    contentDescription = null,
                                                    tint = extras.coralAccent.copy(alpha = 0.75f),
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Reference-style Grouped Prep Checklist Card with hairline dividers
            if (tasks.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EditorialSectionHeader(
                            title = "Hazırlık Planı",
                            subtitle = "$completedTasks / ${tasks.size} tamamlandı",
                            actionLabel = "Tümü",
                            onActionClick = onOpenPrepTasks
                        )
                        EditorialCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                tasks.take(4).forEachIndexed { idx, task ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onToggleTask(activeEvent.id, task.id, !task.completed)
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (task.completed) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                            contentDescription = if (task.completed) "Tamamlandı" else "Tamamlanmadı",
                                            tint = if (task.completed) extras.sageText else extras.coralAccent,
                                            modifier = Modifier.size(21.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                            ),
                                            color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        val due = task.dueDateLabel
                                        if (!due.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = due,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (idx < tasks.take(4).lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            thickness = 0.8.dp,
                                            color = extras.cardBorder
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Welcome Vitrin Hero Banner when user hasn't created an event yet
            item {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.dp, extras.cardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("vitrin_welcome_hero")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(254.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_cover_garden),
                            contentDescription = "DAVETİM Vitrin Görseli",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.24f),
                                            Color.Black.copy(alpha = 0.56f),
                                            Color.Black.copy(alpha = 0.88f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.44f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = "DAVETİM VİTRİN",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            letterSpacing = 1.4.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                                Surface(
                                    color = Color.Black.copy(alpha = 0.44f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable(onClick = onOpenPackages)
                                        .testTag("dashboard_packages_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.WorkspacePremium,
                                            contentDescription = "Paketler",
                                            tint = Color(0xFFFFD699),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Paketler", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                    }
                                }
                            }

                            Column {
                                Text(
                                    text = "özel günün için",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = GreatVibesFamily,
                                        fontSize = 24.sp
                                    ),
                                    color = Color(0xFFF6C6B8)
                                )
                                Text(
                                    text = "Hayalindeki Kutlamayı Tasarla",
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontFamily = PlayfairDisplayFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "14 farklı kutlama konsepti, dergi estetiğinde davetiyeler ve QR anı albümü tek yerde.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFEBE0D8),
                                    maxLines = 2
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                EditorialPrimaryButton(
                                    onClick = onCreateEvent,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.testTag("vitrin_hero_create_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Etkinlik Oluştur", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Continuous Poster-Card Marquee Loop ("Akan Etkinlik Şeridi")
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    EditorialSectionHeader(
                        title = "Öne Çıkan Etkinlikler",
                        scriptEyebrow = "ilham al",
                        subtitle = "Sürekli akan vitrinden konseptini seçip anında başla"
                    )
                }

                FlowingPosterMarqueeCarousel(
                    specs = showcaseSpecs,
                    reverseDirection = false,
                    onCategoryClick = onCreateEventWithCategory
                )
            }
        }

        // Showcase Section Header
        item {
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                EditorialSectionHeader(
                    title = "Etkinlik Taslakları",
                    scriptEyebrow = "${showcaseSpecs.size} özel konsept",
                    subtitle = "Her kategori kendi fotoğraf dili, renk atmosferi ve davetiyesiyle hazırlanır."
                )
            }
        }

        // Creatable Event Draft Cards
        items(showcaseSpecs, key = { it.eventType }) { spec ->
            CategoryShowcaseCard(
                spec = spec,
                onCreateClick = { onCreateEventWithCategory(spec.eventType) },
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

@Composable
private fun EditorialQuickPill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val extras = DavetimThemeExtras.colors
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (highlighted) extras.coralAccent else MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.9.dp, if (highlighted) extras.coralAccent else extras.cardBorder),
        shadowElevation = if (highlighted) 2.dp else 0.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) Color.White else extras.coralAccent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (highlighted) Color.White else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun FlowingPosterMarqueeCarousel(
    specs: List<CategoryShowcaseSpec>,
    reverseDirection: Boolean,
    onCategoryClick: (String) -> Unit
) {
    if (specs.isEmpty()) return
    val density = LocalDensity.current
    val startIndex = remember(specs) { (Int.MAX_VALUE / 2) - ((Int.MAX_VALUE / 2) % specs.size) }
    val initialPeekOffsetPx = remember(density) { with(density) { 44.dp.roundToPx() } }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = startIndex,
        initialFirstVisibleItemScrollOffset = initialPeekOffsetPx
    )
    val pixelsPerSecond = remember(density) { with(density) { 40.dp.toPx() } }
    val turkishLocale = remember { Locale("tr", "TR") }

    LaunchedEffect(specs, reverseDirection) {
        var lastFrameNs = 0L
        while (isActive) {
            withFrameNanos { frameTimeNs ->
                if (lastFrameNs != 0L && !listState.isScrollInProgress) {
                    val deltaSec = ((frameTimeNs - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val deltaPx = pixelsPerSecond * deltaSec * (if (reverseDirection) -1f else 1f)
                    listState.dispatchRawDelta(deltaPx)
                }
                lastFrameNs = frameTimeNs
            }
        }
    }

    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("flowing_poster_marquee")
    ) {
        items(count = Int.MAX_VALUE) { rawIndex ->
            val index = rawIndex % specs.size
            val spec = specs[index]
            val accent = parseAccentHex(spec.accentHex)
            val (badgeLabel, badgeColor) = when (index % 4) {
                0 -> "POPÜLER" to EditorialCoralAccent
                1 -> "EDİTORYAL" to Color(0xFFB4844C)
                2 -> "ROMANTİK" to Color(0xFFA45562)
                else -> "YENİ" to Color(0xFF4A7C59)
            }

            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
                modifier = Modifier
                    .width(156.dp)
                    .height(226.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onCategoryClick(spec.eventType) }
                    .testTag("poster_marquee_${spec.eventType}")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = spec.coverDrawableRes),
                        contentDescription = "${spec.eventType} posteri",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.14f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.68f),
                                        Color.Black.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )

                    Surface(
                        color = badgeColor,
                        shape = RoundedCornerShape(999.dp),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                fontSize = 10.sp
                            ),
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = spec.eventType.uppercase(turkishLocale),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.4.sp,
                                    fontSize = 15.sp
                                ),
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = spec.conceptTitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = Color(0xFFF3DDD0),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = EditorialCoralAccent,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Oluştur",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    ),
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                                )
                            }

                            Surface(
                                color = Color.Black.copy(alpha = 0.56f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(0.6.dp, accent.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFFFD699),
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "Tema",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 10.5.sp
                                        ),
                                        color = Color.White,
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

@Composable
private fun CategoryShowcaseCard(
    spec: CategoryShowcaseSpec,
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = DavetimThemeExtras.colors
    val accent = parseAccentHex(spec.accentHex)

    EditorialCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onCreateClick)
            .testTag("showcase_card_${spec.eventType}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
            ) {
                Image(
                    painter = painterResource(id = spec.coverDrawableRes),
                    contentDescription = "${spec.eventType} taslak görseli",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.20f),
                                    Color.Black.copy(alpha = 0.12f),
                                    Color.Black.copy(alpha = 0.78f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.50f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "${spec.badgeEmoji} ${spec.eventType}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = accent.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = spec.conceptTitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Text(
                        text = "taslak örneği",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = GreatVibesFamily,
                            fontSize = 19.sp
                        ),
                        color = Color(0xFFF6D6C9)
                    )
                    Text(
                        text = spec.sampleCoupleOrTitle,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = spec.tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                EditorialPrimaryButton(
                    onClick = onCreateClick,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("showcase_create_${spec.eventType}")
                ) {
                    Icon(Icons.Filled.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${spec.eventType} İçin Etkinlik Oluştur", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun MyEventsWorkspaceScreen(
    eventsState: UiState<List<DavetimEvent>>,
    activeEvent: DavetimEvent?,
    guestsState: UiState<List<Guest>>,
    tasksState: UiState<List<PrepTask>>,
    memoriesState: UiState<List<MemoryItem>>,
    onSelectEvent: (String) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onCreateNew: () -> Unit,
    onOpenInvitationStudio: () -> Unit,
    onOpenConceptStudio: () -> Unit = {},
    onOpenGuests: () -> Unit,
    onOpenMemoriesTab: () -> Unit,
    onOpenPhotosTab: () -> Unit,
    onOpenAiStudio: () -> Unit,
    onOpenPrepTasks: () -> Unit,
    onOpenTimeline: () -> Unit = {},
    onOpenBudget: () -> Unit = {},
    onOpenVoiceBook: () -> Unit,
    onOpenTablePlan: () -> Unit = {},
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onNotifyMessage: (String) -> Unit,
    unreadAlertCount: Int = 0,
    onOpenNotifications: (() -> Unit)? = null
) {
    val extras = DavetimThemeExtras.colors
    val events = (eventsState as? UiState.Success)?.data.orEmpty()
    val guests = (guestsState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val memories = (memoriesState as? UiState.Success)?.data.orEmpty()
    var pendingDelete by remember { mutableStateOf<DavetimEvent?>(null) }

    val atmosphere = categoryAtmosphereFor(activeEvent?.eventType, extras.isDark)
    val attendingHeads = guests.filter { it.rsvpStatus == RsvpStatus.ATTENDING.name }.sumOf { it.partySize }
    val declinedCount = guests.count { it.rsvpStatus == RsvpStatus.DECLINED.name }
    val pendingCount = guests.count { it.rsvpStatus == RsvpStatus.PENDING.name }
    val photoCount = memories.count { it.mediaType == "PHOTO" }
    val videoCount = memories.count { it.mediaType == "VIDEO" }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Organizasyonu Sil") },
            text = { Text("\"${target.hostNames}\" organizasyonu ve tüm misafir/anı kayıtları kalıcı olarak silinecek. Onaylıyor musunuz?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEvent(target.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.crimsonText, contentColor = Color.White)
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
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = atmosphere.moodLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = GreatVibesFamily,
                            fontSize = 20.sp
                        ),
                        color = atmosphere.primaryAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Etkinliklerim",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onCreateNew,
                        colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier.height(48.dp).testTag("events_add_button")
                    ) {
                        Text("+ Yeni", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    DavetimUtilityBarActions(
                        onOpenProfile = onOpenProfile,
                        onOpenSettings = onOpenSettings,
                        unreadAlertCount = unreadAlertCount,
                        onOpenNotifications = onOpenNotifications
                    )
                }
            }
        }

        when (eventsState) {
            is UiState.Loading -> item { DashboardSkeletonHero() }
            is UiState.Error -> item {
                EmptyStateCard(Icons.Filled.Celebration, "Yüklenemedi", eventsState.message)
            }
            is UiState.Success -> {
                if (events.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Celebration,
                            title = "Henüz Etkinliğiniz Yok",
                            subtitle = "İlk dijital davetiyenizi, misafir listenizi ve QR anı albümünüzü şimdi oluşturun.",
                            actionLabel = "Etkinlik Oluştur",
                            onAction = onCreateNew
                        )
                    }
                } else {
                    // Event Switcher Strip
                    item {
                        Text(
                            text = "Oluşturduğum Etkinlikler (${events.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(events, key = { it.id }) { event ->
                                val isSelected = event.id == activeEvent?.id
                                val preset = DavetimThemeCatalog.resolvePreset(event.templateCategory, event.eventType)
                                val cardAtmo = categoryAtmosphereFor(event.eventType, extras.isDark)
                                EditorialCard(
                                    modifier = Modifier
                                        .width(214.dp)
                                        .clickable { onSelectEvent(event.id) }
                                        .testTag("event_strip_card_${event.id}"),
                                    containerColor = if (isSelected) cardAtmo.softContainer else MaterialTheme.colorScheme.surface,
                                    borderColor = if (isSelected) cardAtmo.primaryAccent else extras.cardBorder
                                ) {
                                    Column {
                                        Box(modifier = Modifier.fillMaxWidth().height(88.dp)) {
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
                                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.58f))
                                                        )
                                                    )
                                            )
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.50f),
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                                            ) {
                                                Text(
                                                    text = "${preset.badgeEmoji} ${event.eventType}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { pendingDelete = event },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(48.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.Black.copy(alpha = 0.56f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Filled.DeleteOutline,
                                                        contentDescription = "Etkinliği Sil",
                                                        tint = Color(0xFFFF8A80),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = event.hostNames,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${event.eventDate} • ${event.startTime}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Active Event Hero Card adapted to category atmosphere
                    if (activeEvent != null) {
                        item {
                            val preset = DavetimThemeCatalog.resolvePreset(activeEvent.templateCategory, activeEvent.eventType)
                            val daysLeft = DavetimViewModel.computeDaysRemaining(activeEvent.eventDateMillis)
                            val completedTasks = tasks.count { it.completed }

                            Card(
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clickable(onClick = onOpenInvitationStudio)
                                    .testTag("dashboard_hero_card"),
                                elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
                                border = BorderStroke(1.dp, atmosphere.borderTint)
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
                                                        Color.Black.copy(alpha = 0.25f),
                                                        Color.Black.copy(alpha = 0.56f),
                                                        Color.Black.copy(alpha = 0.88f)
                                                    )
                                                )
                                            )
                                    )
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(18.dp),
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
                                                    color = Color(0xFFF6E6DA),
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                            if (daysLeft != null) {
                                                Surface(
                                                    color = atmosphere.primaryAccent,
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
                        }

                        // Balanced 2-column KPI Summary Grid
                        item {
                            val completedTasks = tasks.count { it.completed }
                            Text(
                                text = "Canlı Organizasyon Özeti",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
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
                                    tint = atmosphere.primaryAccent,
                                    containerColor = atmosphere.softContainer,
                                    modifier = Modifier.weight(1f).clickable(onClick = onOpenGuests)
                                )
                                DashboardKpiCard(
                                    icon = Icons.Filled.CheckCircle,
                                    label = "Katılacak Kişi",
                                    value = "$attendingHeads",
                                    tint = extras.sageText,
                                    containerColor = extras.sageContainer,
                                    modifier = Modifier.weight(1f).clickable(onClick = onOpenGuests)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DashboardKpiCard(
                                    icon = Icons.Filled.Cancel,
                                    label = "Katılamayan",
                                    value = "$declinedCount",
                                    tint = extras.crimsonText,
                                    containerColor = extras.crimsonContainer,
                                    modifier = Modifier.weight(1f).clickable(onClick = onOpenGuests)
                                )
                                DashboardKpiCard(
                                    icon = Icons.Filled.HourglassTop,
                                    label = "Yanıt Beklenen",
                                    value = "$pendingCount",
                                    tint = extras.amberText,
                                    containerColor = extras.amberContainer,
                                    modifier = Modifier.weight(1f).clickable(onClick = onOpenGuests)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DashboardKpiCard(
                                    icon = Icons.Filled.PhotoCamera,
                                    label = "Toplanan Anı",
                                    value = "${photoCount}F / ${videoCount}V",
                                    tint = extras.coralAccent,
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.weight(1f).clickable(onClick = onOpenPhotosTab)
                                )
                                DashboardKpiCard(
                                    icon = Icons.Filled.Checklist,
                                    label = "Hazırlık İlerlemesi",
                                    value = "$completedTasks/${tasks.size}",
                                    tint = extras.sageText,
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.weight(1f).clickable(onClick = onOpenPrepTasks)
                                )
                            }
                        }

                        // Quick Actions
                        item {
                            Text(
                                text = "Hızlı İşlemler",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                QuickActionCard(
                                    icon = Icons.Filled.EditNote,
                                    title = "Davetiyeyi Düzenle",
                                    subtitle = "Renk, font, fotoğraf",
                                    tint = atmosphere.primaryAccent,
                                    iconBg = atmosphere.softContainer,
                                    onClick = onOpenInvitationStudio,
                                    testTag = "quick_invitation_studio",
                                    modifier = Modifier.weight(1f)
                                )
                                QuickActionCard(
                                    icon = Icons.Filled.Group,
                                    title = "Misafir Listem",
                                    subtitle = "${guests.size} davetli & LCV",
                                    tint = extras.coralAccent,
                                    iconBg = MaterialTheme.colorScheme.surfaceVariant,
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
                                    title = "Fotoğraf Galerisi",
                                    subtitle = "${memories.size} medya & ZIP",
                                    tint = extras.coralAccent,
                                    iconBg = MaterialTheme.colorScheme.surfaceVariant,
                                    onClick = onOpenPhotosTab,
                                    testTag = "quick_gallery",
                                    modifier = Modifier.weight(1f)
                                )
                                QuickActionCard(
                                    icon = Icons.Filled.AutoAwesome,
                                    title = "AI Stüdyo",
                                    subtitle = "Asistan & görsel editör",
                                    tint = atmosphere.primaryAccent,
                                    iconBg = atmosphere.softContainer,
                                    onClick = onOpenAiStudio,
                                    testTag = "quick_ai",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Event Tools organized by clear editorial categories
                        item {
                            Text(
                                text = "Etkinlik Araçları",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "DAVET & TASARIM",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        letterSpacing = 1.1.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = extras.coralDeep
                                )
                                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                                    Column {
                                        ToolRowItem(
                                            icon = Icons.Filled.EditNote,
                                            title = "Davetiye Stüdyosu",
                                            subtitle = "Kapak görseli, metin düzeni ve şablon renkleri",
                                            tint = atmosphere.primaryAccent,
                                            onClick = onOpenInvitationStudio,
                                            testTag = "tool_invitation_studio"
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = extras.cardBorder)
                                        ToolRowItem(
                                            icon = Icons.Filled.Palette,
                                            title = "Konsept & Dekorasyon Danışmanı",
                                            subtitle = "Renk paleti, çiçek, masa stili ve AI konsept uyumu",
                                            tint = extras.coralAccent,
                                            onClick = onOpenConceptStudio,
                                            testTag = "tool_concept_studio"
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = extras.cardBorder)
                                        ToolRowItem(
                                            icon = Icons.Filled.QrCode2,
                                            title = "QR Kod & Misafir Anı Portalı",
                                            subtitle = "Masa QR kartı paylaş, katılanlardan fotoğraf topla",
                                            tint = extras.coralAccent,
                                            onClick = onOpenMemoriesTab,
                                            testTag = "tool_qr_upload"
                                        )
                                    }
                                }

                                Text(
                                    text = "MİSAFİR & YERLEŞİM",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        letterSpacing = 1.1.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = extras.coralDeep
                                )
                                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                                    Column {
                                        ToolRowItem(
                                            icon = Icons.Filled.Group,
                                            title = "Misafir Listesi & LCV",
                                            subtitle = "${guests.size} davetli • Katılım durumlarını takip et",
                                            tint = extras.coralAccent,
                                            onClick = onOpenGuests,
                                            testTag = "tool_guests"
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = extras.cardBorder)
                                        ToolRowItem(
                                            icon = Icons.Filled.EventSeat,
                                            title = "Masa Düzeni & Oturma Planı",
                                            subtitle = "Masa kapasiteleri, boş koltuklar ve misafir yerleşimi",
                                            tint = atmosphere.primaryAccent,
                                            onClick = onOpenTablePlan,
                                            testTag = "tool_table_plan"
                                        )
                                    }
                                }

                                Text(
                                    text = "PLANLAMA & ANILAR",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        letterSpacing = 1.1.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = extras.coralDeep
                                )
                                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                                    Column {
                                        ToolRowItem(
                                            icon = Icons.Filled.Checklist,
                                            title = "Organizasyon Hazırlık Takvimi",
                                            subtitle = "${tasks.count { it.completed }}/${tasks.size} görev tamamlandı",
                                            tint = extras.sageText,
                                            onClick = onOpenPrepTasks,
                                            testTag = "tool_prep_tasks"
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = extras.cardBorder)
                                        ToolRowItem(
                                            icon = Icons.Filled.Schedule,
                                            title = "Akıllı Zaman Çizelgesi",
                                            subtitle = "Ters planlama, aylık takvim ve tarih kaydırma",
                                            tint = extras.coralAccent,
                                            onClick = onOpenTimeline,
                                            testTag = "tool_timeline"
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = extras.cardBorder)
                                        ToolRowItem(
                                            icon = Icons.Filled.AccountBalanceWallet,
                                            title = "Bütçe & Maliyet Danışmanı",
                                            subtitle = "Hedef bütçe, harcama kalemleri ve AI maliyet analizi",
                                            tint = atmosphere.primaryAccent,
                                            onClick = onOpenBudget,
                                            testTag = "tool_budget"
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = extras.cardBorder)
                                        ToolRowItem(
                                            icon = Icons.Filled.Mic,
                                            title = "Sesli Anı Defteri",
                                            subtitle = "Misafirlerinizin sesli tebriklerini dinleyin",
                                            tint = extras.coralAccent,
                                            onClick = onOpenVoiceBook,
                                            testTag = "tool_voice_book"
                                        )
                                    }
                                }
                            }
                        }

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
        }
    }
}

@Composable
private fun DashboardSkeletonHero() {
    val extras = DavetimThemeExtras.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, extras.cardBorder)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = extras.coralAccent)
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
    val extras = DavetimThemeExtras.colors
    EditorialCard(
        modifier = modifier,
        containerColor = containerColor,
        borderColor = extras.cardBorder,
        shape = RoundedCornerShape(18.dp),
        elevationDp = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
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
    val extras = DavetimThemeExtras.colors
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

    EditorialCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_notification_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = extras.coralAccent
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Etkinlik & Misafir Bildirimleri",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                daysLeft == null -> "${event.hostNames} • Tarih bekliyor"
                                daysLeft == 0L -> "${event.hostNames} • Bugün büyük gün!"
                                daysLeft == 1L -> "${event.hostNames} • Yarın!"
                                daysLeft > 1L -> "${event.hostNames} • $daysLeft gün kaldı"
                                else -> "${event.hostNames} • Etkinlik tarihi geçti"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.coralAccent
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
                        checkedTrackColor = extras.coralAccent
                    ),
                    modifier = Modifier.testTag("notifications_auto_switch")
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Misafir Özeti: $attendingHeads katılıyor • $pendingCount bekliyor • $declinedCount katılmıyor",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            Text("Hatırlatma Süresi", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            selectedContainerColor = extras.coralAccent,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            EditorialPrimaryButton(
                onClick = {
                    runWithNotificationPermission {
                        val sent = EventReminderNotifier.sendApproachingEventNotification(context, event, guests)
                        onNotifyMessage(
                            if (sent) "Yaklaşan etkinlik bildirimi gönderildi!"
                            else "Bildirim gönderilemedi. Lütfen ayarlar menüsünden bildirim iznini kontrol edin."
                        )
                    }
                },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .fillMaxWidth()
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
        shape = RoundedCornerShape(999.dp),
        color = Color.White.copy(alpha = 0.20f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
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
    tint: Color,
    iconBg: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    EditorialCard(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(lineHeight = 19.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 15.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ToolRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
    }
}

private fun parseAccentHex(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    EditorialCoralAccent
}
