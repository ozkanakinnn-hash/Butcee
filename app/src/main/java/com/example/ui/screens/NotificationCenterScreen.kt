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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BudgetConfig
import com.example.data.model.DavetimEvent
import com.example.data.model.ExpenseItem
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.PrepTask
import com.example.ui.components.EditorialCard
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.util.AutomatedNotificationAlert
import com.example.util.EventReminderNotifier
import com.example.util.NotificationAutomationEngine
import com.example.util.NotificationCategory
import com.example.util.NotificationSeverity
import com.example.util.NotificationTargetRoute
import com.example.util.SharedPrefsNotificationStateStore

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationCenterScreen(
    activeEvent: DavetimEvent?,
    guests: List<Guest>,
    tasks: List<PrepTask>,
    budgetConfig: BudgetConfig?,
    expenses: List<ExpenseItem>,
    memories: List<MemoryItem>,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigateTarget: (NotificationTargetRoute) -> Unit,
    onNotifyMessage: (String) -> Unit,
    onStateVersionChanged: () -> Unit
) {
    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors
    val store = remember(context) { SharedPrefsNotificationStateStore(context) }

    var stateRevision by remember { mutableIntStateOf(0) }
    var selectedFilter by remember { mutableStateOf("Tümü") }
    var hasPermission by remember { mutableStateOf(EventReminderNotifier.hasNotificationPermission(context)) }
    val autoEnabled = EventReminderNotifier.isAutoReminderEnabled(context)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted || EventReminderNotifier.hasNotificationPermission(context)
        if (hasPermission && activeEvent != null) {
            EventReminderNotifier.setAutoReminderEnabled(context, true)
            EventReminderNotifier.sendApproachingEventNotification(context, activeEvent, guests)
            onNotifyMessage("Bildirim izni onaylandı ve örnek özet gönderildi!")
        } else if (!hasPermission) {
            onNotifyMessage("Sistem ayarlarından bildirim iznini etkinleştirebilirsiniz.")
        }
    }

    val allAlerts = remember(activeEvent, guests, tasks, budgetConfig, expenses, memories) {
        NotificationAutomationEngine.evaluateAlerts(
            event = activeEvent,
            guests = guests,
            tasks = tasks,
            budgetConfig = budgetConfig,
            expenses = expenses,
            memories = memories
        )
    }

    val readIds = remember(stateRevision) { store.getReadIds() }
    val dismissedIds = remember(stateRevision) { store.getDismissedIds() }

    val visibleAlerts = remember(allAlerts, dismissedIds, readIds, selectedFilter) {
        allAlerts
            .filter { it.id !in dismissedIds }
            .filter { alert ->
                when (selectedFilter) {
                    "Okunmamış" -> alert.id !in readIds
                    "Acil" -> alert.severity == NotificationSeverity.URGENT
                    "Misafir" -> alert.category == NotificationCategory.RSVP
                    "Görev" -> alert.category == NotificationCategory.TASK
                    "Bütçe" -> alert.category == NotificationCategory.BUDGET
                    else -> true
                }
            }
    }

    val unreadCount = remember(allAlerts, dismissedIds, readIds) {
        allAlerts.count { it.id !in dismissedIds && it.id !in readIds }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extras.cardBorder)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("notifications_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Bildirim Merkezi",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (unreadCount > 0) "$unreadCount okunmamış akıllı uyarı" else "Tüm bildirimler güncel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extras.cardBorder)
            ) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(48.dp).testTag("notifications_open_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Görünüm ve Bildirim Ayarları",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Automation status strip
        EditorialCard(
            shape = RoundedCornerShape(20.dp),
            containerColor = extras.blushAccent.copy(alpha = if (extras.isDark) 0.20f else 0.30f),
            borderColor = extras.blushAccent,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = extras.coralAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Akıllı Otomasyon & Hatırlatıcılar",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    !hasPermission -> "Sistem bildirim izni bekleniyor"
                                    autoEnabled -> "Otomatik 24 saat tekrar korumalı hatırlatma aktif"
                                    else -> "Otomatik push hatırlatmalar Ayarlar'dan açılabilir"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(onClick = onOpenSettings) {
                        Text("Ayarlar", color = extras.coralAccent, fontWeight = FontWeight.Bold)
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (unreadCount > 0) {
                        OutlinedButton(
                            onClick = {
                                store.markRead(allAlerts.map { it.id })
                                stateRevision++
                                onStateVersionChanged()
                            },
                            border = BorderStroke(1.dp, extras.cardBorder),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("notifications_mark_all_read")
                        ) {
                            Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp), tint = extras.coralAccent)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tümünü Okundu İşaretle", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    if (dismissedIds.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                store.clearAllDismissedAndRead()
                                stateRevision++
                                onStateVersionChanged()
                            }
                        ) {
                            Text("Kapatılanları Geri Getir (${dismissedIds.size})", color = extras.coralAccent)
                        }
                    }
                    if (activeEvent != null) {
                        EditorialPrimaryButton(
                            onClick = {
                                if (hasPermission) {
                                    val sent = EventReminderNotifier.sendApproachingEventNotification(context, activeEvent, guests)
                                    onNotifyMessage(
                                        if (sent) "Anlık etkinlik özeti bildirim çubuğuna gönderildi!"
                                        else "Bildirim gönderilemedi."
                                    )
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("notifications_test_push")
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Özet Bildirim Gönder")
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(listOf("Tümü", "Okunmamış", "Acil", "Misafir", "Görev", "Bütçe")) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    shape = RoundedCornerShape(999.dp),
                    label = { Text(filter) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = extras.coralAccent,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (activeEvent == null) {
            EmptyStateCard(
                icon = Icons.Filled.NotificationsNone,
                title = "Aktif Etkinlik Bulunamadı",
                subtitle = "Etkinlik oluşturduğunuzda geri sayım, RSVP, görev ve bütçe uyarıları otomatik burada toplanır."
            )
        } else if (visibleAlerts.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Filled.CheckCircle,
                title = if (allAlerts.isEmpty()) "Her Şey Yolunda" else "Bu Filtrede Bildirim Yok",
                subtitle = if (allAlerts.isEmpty()) {
                    "Geciken görev, bütçe aşımı veya bekleyen kritik bir uyarı bulunmuyor."
                } else {
                    "Diğer filtre sekmelerini seçerek tüm bildirimleri görüntüleyebilirsiniz."
                },
                actionLabel = if (selectedFilter != "Tümü") "Tümünü Göster" else null,
                onAction = { selectedFilter = "Tümü" }
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visibleAlerts, key = { it.id }) { alert ->
                    val isRead = alert.id in readIds
                    AlertCardItem(
                        alert = alert,
                        isRead = isRead,
                        onActionClick = {
                            store.markRead(listOf(alert.id))
                            stateRevision++
                            onStateVersionChanged()
                            onNavigateTarget(alert.targetRoute)
                        },
                        onDismissClick = {
                            store.dismissAlert(alert.id)
                            stateRevision++
                            onStateVersionChanged()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AlertCardItem(
    alert: AutomatedNotificationAlert,
    isRead: Boolean,
    onActionClick: () -> Unit,
    onDismissClick: () -> Unit
) {
    val extras = DavetimThemeExtras.colors
    val severityBg = when (alert.severity) {
        NotificationSeverity.URGENT -> extras.crimsonContainer
        NotificationSeverity.ATTENTION -> extras.amberContainer
        NotificationSeverity.INFO -> MaterialTheme.colorScheme.surfaceVariant
    }
    val severityTint = when (alert.severity) {
        NotificationSeverity.URGENT -> extras.crimsonText
        NotificationSeverity.ATTENTION -> extras.amberText
        NotificationSeverity.INFO -> extras.coralAccent
    }
    val icon = when (alert.category) {
        NotificationCategory.COUNTDOWN -> Icons.Filled.Alarm
        NotificationCategory.RSVP -> Icons.Filled.Group
        NotificationCategory.TASK -> Icons.Filled.TaskAlt
        NotificationCategory.BUDGET -> Icons.Filled.AccountBalanceWallet
        NotificationCategory.ALBUM -> Icons.Filled.PhotoLibrary
    }

    EditorialCard(
        shape = RoundedCornerShape(18.dp),
        borderColor = if (isRead) extras.cardBorder else severityTint.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onActionClick)
            .testTag("notification_alert_${alert.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(severityBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = severityTint, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = severityBg
                            ) {
                                Text(
                                    text = "${alert.category.labelTr} • ${alert.severity.labelTr}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = severityTint,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            if (!isRead) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(extras.coralAccent)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = alert.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                IconButton(
                    onClick = onDismissClick,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Bildirimi Kapat",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = alert.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = extras.blushAccent.copy(alpha = if (extras.isDark) 0.25f else 0.45f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onActionClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = alert.actionLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = extras.coralDeep
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = extras.coralDeep,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
