package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.data.AppPreferences
import com.example.i18n.tx
import com.example.reminder.ReminderScheduler
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard

enum class NotificationProblem { OFF, BLOCKED, INEXACT }

/** Ezan bildiriminin gelmesine ya da vaktinde gelmesine engel olan ilk sorun; yoksa null. */
fun notificationProblem(prefs: AppPreferences, allowed: Boolean, exact: Boolean): NotificationProblem? = when {
  // Kullanıcı kapalı tutmak istediyse kart bir daha çıkmaz
  !prefs.notificationsEnabled -> if (prefs.notifCardDismissed) null else NotificationProblem.OFF
  !allowed -> NotificationProblem.BLOCKED
  !exact -> NotificationProblem.INEXACT
  else -> null
}

/** Ana sayfada, yalnız ezan bildirimi kapalıysa / telefon engelliyorsa / gecikebilecekse çıkan kart. */
@Composable
fun NotificationStatusCard(prefs: AppPreferences, modifier: Modifier = Modifier, onChanged: () -> Unit = {}) {
  val context = LocalContext.current
  var tick by remember { mutableIntStateOf(0) }
  LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } } // ayarlardan dönünce yenile
  val problem = remember(tick) {
    notificationProblem(prefs, NotificationManagerCompat.from(context).areNotificationsEnabled(), ReminderScheduler.canBeExact(context))
  } ?: return

  fun openNotificationSettings() {
    runCatching {
      context.startActivity(Intent(
        if (Build.VERSION.SDK_INT >= 26) Settings.ACTION_APP_NOTIFICATION_SETTINGS else Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        if (Build.VERSION.SDK_INT >= 26) null else android.net.Uri.parse("package:${context.packageName}"))
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
  }
  fun turnOn() {
    prefs.notificationsEnabled = true
    ReminderScheduler.rescheduleAll(context)
    tick++; onChanged()
  }
  val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) turnOn() else tick++ }

  val (title, body, action) = when (problem) {
    NotificationProblem.OFF -> Triple(tx("Ezan bildirimi kapalı", "Adhan alerts are off"),
      tx("Beş vakitte ezan sesiyle haber verelim.", "Get the adhan at the five daily prayers."), tx("Aç", "Turn on"))
    NotificationProblem.BLOCKED -> Triple(tx("Telefon bildirimleri engelliyor", "Notifications are blocked"),
      tx("Ezanın gelmesi için uygulama bildirimlerine izin ver.", "Allow notifications so the adhan can reach you."), tx("İzin ver", "Allow"))
    NotificationProblem.INEXACT -> Triple(tx("Ezan gecikebilir", "The adhan may be late"),
      tx("Tam dakikasında gelmesi için \"Alarm ve hatırlatıcılar\" iznini aç.", "Turn on \"Alarms & reminders\" so it arrives on the minute."), tx("İzni aç", "Allow"))
  }
  Column(modifier.fillMaxWidth().padding(horizontal = 16.dp).glassCard(18.dp).padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 12.dp).testTag("notification_status_card")) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Default.Notifications, contentDescription = null, tint = Midnight.light, modifier = Modifier.size(22.dp))
      Spacer(Modifier.width(10.dp))
      Text(title, color = Midnight.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
      if (problem == NotificationProblem.OFF) IconButton(onClick = { prefs.notifCardDismissed = true; tick++; onChanged() }, modifier = Modifier.testTag("notification_card_close")) {
        Icon(Icons.Default.Close, contentDescription = tx("Kapat", "Close"), tint = Midnight.text2, modifier = Modifier.size(18.dp))
      }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(body, color = Midnight.text2, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
      Spacer(Modifier.width(10.dp))
      Button(
        onClick = {
          when (problem) {
            NotificationProblem.OFF ->
              if (Build.VERSION.SDK_INT >= 33 && !NotificationManagerCompat.from(context).areNotificationsEnabled()) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
              else turnOn()
            NotificationProblem.BLOCKED -> openNotificationSettings()
            NotificationProblem.INEXACT -> com.example.ui.screens.openExactAlarmSettings(context)
          }
        },
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Midnight.accent, contentColor = Color.White),
        modifier = Modifier.padding(end = 8.dp).testTag("notification_card_action"),
      ) { Text(action, fontWeight = FontWeight.Bold) }
    }
  }
}
