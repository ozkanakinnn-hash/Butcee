package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.util.AppThemeMode
import com.example.util.EventReminderNotifier

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    activeEvent: DavetimEvent?,
    guests: List<Guest>,
    onNotifyMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors

    var hasNotifPermission by remember {
        mutableStateOf(EventReminderNotifier.hasNotificationPermission(context))
    }
    var autoReminderEnabled by remember {
        mutableStateOf(EventReminderNotifier.isAutoReminderEnabled(context))
    }
    var leadDays by remember {
        mutableLongStateOf(EventReminderNotifier.getReminderLeadDays(context))
    }
    var pendingPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || EventReminderNotifier.hasNotificationPermission(context)
        if (hasNotifPermission) {
            pendingPermissionAction?.invoke() ?: onNotifyMessage("Bildirim izni onaylandı!")
        } else {
            onNotifyMessage("Sistem ayarlarından bildirim iznini etkinleştirebilirsiniz.")
        }
        pendingPermissionAction = null
    }

    fun ensurePermissionThen(action: () -> Unit) {
        if (EventReminderNotifier.hasNotificationPermission(context)) {
            hasNotifPermission = true
            action()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingPermissionAction = action
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Settings, contentDescription = null, tint = extras.coralAccent)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Ayarlar",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Dark / Light / System Appearance Section
                Text(
                    text = "Görünüm & Koyu Mod",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    AppThemeMode.entries.forEachIndexed { index, mode ->
                        val icon = when (mode) {
                            AppThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                            AppThemeMode.LIGHT -> Icons.Filled.LightMode
                            AppThemeMode.DARK -> Icons.Filled.DarkMode
                        }
                        SegmentedButton(
                            selected = themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = AppThemeMode.entries.size),
                            icon = {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("theme_mode_${mode.storageKey}")
                        ) {
                            Text(mode.labelTr, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                HorizontalDivider(color = extras.cardBorder)

                // Notification Permission & Reminders Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bildirim İzinleri & Ayarları",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = if (hasNotifPermission) extras.sageContainer else extras.amberContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (hasNotifPermission) Icons.Filled.CheckCircle else Icons.Filled.NotificationsOff,
                                contentDescription = null,
                                tint = if (hasNotifPermission) extras.sageText else extras.amberText,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (hasNotifPermission) "Onaylı" else "İzin Yok",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (hasNotifPermission) extras.sageText else extras.amberText
                            )
                        }
                    }
                }

                if (!hasNotifPermission) {
                    Button(
                        onClick = {
                            ensurePermissionThen {
                                EventReminderNotifier.ensureChannel(context)
                                onNotifyMessage("Bildirim izni onaylandı!")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_grant_notification_button")
                    ) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bildirim İznini Onayla")
                    }
                }

                OutlinedButton(
                    onClick = { openAppNotificationSettings(context) },
                    border = BorderStroke(1.dp, extras.cardBorder),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = extras.coralAccent)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sistem Bildirim Ayarlarını Aç", color = MaterialTheme.colorScheme.onSurface)
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, extras.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Otomatik Etkinlik Hatırlatıcısı",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Yaklaşan davet tarihlerinde LCV özeti bildir",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoReminderEnabled,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    ensurePermissionThen {
                                        EventReminderNotifier.setAutoReminderEnabled(context, true)
                                        autoReminderEnabled = true
                                        if (activeEvent != null) {
                                            EventReminderNotifier.scheduleApproachingEventReminder(
                                                context, activeEvent, guests, leadDays
                                            )
                                        }
                                        onNotifyMessage("Otomatik bildirim hatırlatıcısı açıldı.")
                                    }
                                } else {
                                    EventReminderNotifier.setAutoReminderEnabled(context, false)
                                    activeEvent?.let { EventReminderNotifier.cancelScheduledReminder(context, it.id) }
                                    autoReminderEnabled = false
                                    onNotifyMessage("Otomatik hatırlatıcı kapatıldı.")
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = extras.coralAccent
                            ),
                            modifier = Modifier.testTag("settings_auto_reminder_switch")
                        )
                    }
                }

                Text(
                    text = "Hatırlatma Zamanlaması",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1L to "1 Gün Önce", 3L to "3 Gün Önce", 7L to "7 Gün Önce").forEach { (days, label) ->
                        FilterChip(
                            selected = leadDays == days,
                            onClick = {
                                leadDays = days
                                EventReminderNotifier.setReminderLeadDays(context, days)
                                if (autoReminderEnabled && activeEvent != null && hasNotifPermission) {
                                    EventReminderNotifier.scheduleApproachingEventReminder(context, activeEvent, guests, days)
                                }
                                onNotifyMessage("Hatırlatma süresi $label olarak kaydedildi.")
                            },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralAccent,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        ensurePermissionThen {
                            val sent = if (activeEvent != null) {
                                EventReminderNotifier.sendApproachingEventNotification(context, activeEvent, guests)
                            } else {
                                EventReminderNotifier.postNotification(
                                    context = context,
                                    notificationId = 2027,
                                    title = "DAVETİM Bildirimleri Aktif",
                                    body = "Bildirim izniniz doğrulandı. Etkinlik oluşturduğunuzda hatırlatıcılar burada görünecektir."
                                )
                            }
                            onNotifyMessage(
                                if (sent) "Test bildirimi gönderildi!"
                                else "Bildirim gönderilemedi. Sistem bildirim ayarlarını kontrol edin."
                            )
                        }
                    },
                    border = BorderStroke(1.dp, extras.coralAccent),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_test_notif_button")
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test Bildirimi Gönder", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text("Tamam")
            }
        }
    )
}

private fun openAppNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
