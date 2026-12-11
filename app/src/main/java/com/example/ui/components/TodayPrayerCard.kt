package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DayKey
import com.example.data.PrayerLog
import com.example.data.PrayerTimes
import com.example.i18n.tx
import com.example.ui.screens.DayMarkDialog
import com.example.ui.screens.PrayerRing
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard

/**
 * Ana sayfa: bugün kılınan vakit halkası + seri + "Kıldım" düğmesi.
 * Halkaya dokununca günün beş vaktini işaretleme penceresi açılır.
 */
@Composable
fun TodayPrayerCard(prayerTimes: PrayerTimes, tick: Any?, modifier: Modifier = Modifier) {
  val ctx = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val version by PrayerLog.version.collectAsState()
  @Suppress("UNUSED_EXPRESSION") version
  @Suppress("UNUSED_EXPRESSION") tick   // vakit değişince yeniden hesaplansın
  var showDay by remember { mutableStateOf(false) }

  val today = DayKey.today()
  val prayed = PrayerLog.prayed(ctx, today)
  val current = PrayerLog.currentVakit(prayerTimes)
  val (target, targetDay) = PrayerLog.markTarget(prayerTimes)
  val targetDone = PrayerLog.isPrayed(ctx, target, targetDay)
  val streak = PrayerLog.streak(ctx)

  Row(
    modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 6.dp)
      .glassCard()
      .padding(16.dp)
      .testTag("today_prayer_card"),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(
      Modifier.size(84.dp).clip(RoundedCornerShape(42.dp)).clickable { showDay = true }.testTag("today_prayer_ring"),
      contentAlignment = Alignment.Center
    ) {
      PrayerRing(prayed, Modifier.size(84.dp), current = current, lineWidth = 9.dp)
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${prayed.size}/5", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Midnight.text)
        Text(tx("bugün", "today"), fontSize = 10.sp, color = Midnight.text2)
      }
    }
    Spacer(Modifier.width(16.dp))
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(tx("Namaz Takibi", "Prayer Tracking"), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Midnight.text)
      Text(
        if (streak > 0) tx("🔥 $streak gün seri", "🔥 $streak-day streak") else tx("Beş vakti tamamlayınca seri başlar", "Complete all five to start a streak"),
        fontSize = 12.sp, color = Midnight.text2
      )
      val label = if (targetDone) tx("✓ ${target.title} kılındı", "✓ ${target.title} prayed") else tx("${target.title} · Kıldım", "${target.title} · Prayed")
      Text(
        label,
        Modifier
          .clip(RoundedCornerShape(14.dp))
          .then(if (targetDone) Modifier.background(Midnight.well) else Modifier.background(Midnight.selectedBrush))
          .clickable {
            PrayerLog.set(ctx, target, targetDay, !targetDone)
            com.example.widget.WidgetUpdater.updateAll(ctx)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          }
          .padding(horizontal = 14.dp, vertical = 8.dp)
          .testTag("btn_kildim"),
        fontSize = 13.sp, fontWeight = FontWeight.Bold,
        color = if (targetDone) Midnight.light else Color.White
      )
    }
  }

  if (showDay) DayMarkDialog(today, prayerTimes) { showDay = false }
}
