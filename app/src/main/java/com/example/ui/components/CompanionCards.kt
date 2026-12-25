package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.example.data.AppPreferences
import com.example.data.DayKey
import com.example.data.FarzVakit
import com.example.data.MercyBook
import com.example.data.PrayerLog
import com.example.data.VakitYoldasi
import com.example.i18n.tx
import com.example.reminder.ReminderScheduler
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard
import java.util.Calendar

/** Ana sayfada aynı anda en çok bir kart: vakitler aşağı kaymasın. Sıra önem sırasıdır. */
enum class HomeNoticeKind { NOTIFICATION, MERCY, COMPANION, TIP }

internal fun homeNotice(problem: Boolean, mercy: Boolean, companion: Boolean): HomeNoticeKind = when {
  problem -> HomeNoticeKind.NOTIFICATION
  mercy -> HomeNoticeKind.MERCY
  companion -> HomeNoticeKind.COMPANION
  else -> HomeNoticeKind.TIP
}

@Composable
fun HomeNotice(prefs: AppPreferences, onOpenMercy: () -> Unit, onOpenTip: (WelcomeTip) -> Unit) {
  val ctx = LocalContext.current
  var tick by remember { mutableIntStateOf(0) }
  androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
  val log by PrayerLog.version.collectAsState()
  val mercy by MercyBook.version.collectAsState()
  val today = DayKey.today()
  val kind = remember(tick, log, mercy, today) {
    homeNotice(
      problem = notificationProblem(prefs, androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled(), ReminderScheduler.canBeExact(ctx)) != null,
      mercy = prefs.mercyReminder && MercyBook.eventFor(ctx, Calendar.getInstance(), prefs.mercyThursday) != null,
      companion = prefs.notificationsEnabled && VakitYoldasi.suggestion(ctx, prefs) != null)
  }
  when (kind) {
    HomeNoticeKind.NOTIFICATION -> NotificationStatusCard(prefs, onChanged = { tick++ })
    HomeNoticeKind.MERCY -> MercyCard(prefs, onOpen = onOpenMercy)
    HomeNoticeKind.COMPANION -> CompanionSuggestionCard(prefs, onChanged = { tick++ })
    HomeNoticeKind.TIP -> WelcomeTipCard(onOpen = onOpenTip)
  }
}

/** Ana sayfa: en çok işaretlenmeyen vakit için hatırlatma önerisi. */
@Composable
fun CompanionSuggestionCard(prefs: AppPreferences, modifier: Modifier = Modifier, onChanged: () -> Unit = {}) {
  val ctx = LocalContext.current
  val version by PrayerLog.version.collectAsState()
  var tick by remember { mutableIntStateOf(0) }
  val s = remember(version, tick) { if (prefs.notificationsEnabled) VakitYoldasi.suggestion(ctx, prefs) else null } ?: return
  Column(modifier.fillMaxWidth().padding(horizontal = 16.dp).glassCard(18.dp).padding(16.dp).testTag("companion_suggestion"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(tx("${s.vakit.title} için yanında olalım mı?", "Shall we help you with ${s.vakit.title}?"), color = Midnight.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    Text(tx("Takip ettiğin son ${s.days} günün ${s.missed} gününde ${s.vakit.title} işaretlenmedi. Vakit çıkmadan bir kez hatırlatalım; kıldıysan hiç rahatsız etmeyiz.",
      "${s.vakit.title} was not marked on ${s.missed} of your last ${s.days} tracked days. We can remind you once before its time ends, and never if you have already prayed."),
      color = Midnight.text2, fontSize = 14.sp, lineHeight = 20.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
      Button(onClick = { VakitYoldasi.setEnabled(prefs, s.vakit, true); ReminderScheduler.rescheduleAll(ctx); tick++; onChanged() }, shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Midnight.accent, contentColor = Color.White), modifier = Modifier.testTag("companion_yes")) { Text(tx("Hatırlat", "Remind me"), fontWeight = FontWeight.Bold) }
      TextButton(onClick = { VakitYoldasi.snooze(prefs); tick++; onChanged() }, modifier = Modifier.testTag("companion_no")) { Text(tx("Şimdi değil", "Not now"), color = Midnight.light) }
    }
  }
}

/** Takip sekmesi: beş vaktin her biri için "vakit çıkmadan hatırlat" ve sonucu. */
@Composable
fun CompanionCard(modifier: Modifier = Modifier) {
  val ctx = LocalContext.current
  val prefs = remember { AppPreferences(ctx) }
  val version by PrayerLog.version.collectAsState()
  var on by remember { mutableStateOf(prefs.companionVakits) }
  Column(modifier.fillMaxWidth().glassCard().padding(16.dp).testTag("companion_card"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(tx("Vakit Yoldaşı", "Prayer Companion"), color = Midnight.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    Text(tx("Seçtiğin vakti henüz işaretlemediysen, vakit çıkmadan bir kez hatırlatır.", "If you have not marked a chosen prayer yet, reminds you once before its time ends."), color = Midnight.text2, fontSize = 13.sp, lineHeight = 18.sp)
    if (!prefs.notificationsEnabled) Text(tx("Bildirimler kapalı. Ayarlar'dan açınca hatırlatmalar gelir.", "Notifications are off. Turn them on in Settings to get reminders."), color = Midnight.danger, fontSize = 13.sp)
    FarzVakit.entries.forEach { v ->
      val (now, before) = remember(version, on) { VakitYoldasi.progress(ctx, prefs, v) }
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text(v.title, color = Midnight.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
          if (v in on) Text(
            if (before != null) tx("Son 7 günde $now, başlamadan önceki hafta $before", "$now in the last 7 days, $before in the week before") else tx("Son 7 günde $now", "$now in the last 7 days"),
            color = if (before != null && now > before) Midnight.success else Midnight.text2, fontSize = 13.sp)
        }
        Switch(checked = v in on, onCheckedChange = { VakitYoldasi.setEnabled(prefs, v, it); on = prefs.companionVakits; ReminderScheduler.rescheduleAll(ctx) },
          modifier = Modifier.testTag("companion_${v.ordinal}"))
      }
    }
  }
}

/** Ana sayfa: yalnız yıl dönümü, kandil/arefe ya da perşembe günü çıkar. */
@Composable
fun MercyCard(prefs: AppPreferences, onOpen: () -> Unit, modifier: Modifier = Modifier) {
  val ctx = LocalContext.current
  val version by MercyBook.version.collectAsState()
  val today = DayKey.today()
  val text = remember(version, today) {
    val c = Calendar.getInstance()
    if (!prefs.mercyReminder) null else MercyBook.eventFor(ctx, c, prefs.mercyThursday)?.let { MercyBook.text(it, c) }
  } ?: return
  Column(modifier.fillMaxWidth().padding(horizontal = 16.dp).glassCard(glow = true).clickable(onClick = onOpen).padding(18.dp).testTag("mercy_card"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(tx("Rahmet Defteri", "Book of Mercy"), color = Midnight.light, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    Text(text.first, color = Midnight.text, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
    Text(text.second, color = Midnight.text2, fontSize = 15.sp, lineHeight = 21.sp)
  }
}
