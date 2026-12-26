package com.example.ui.screens

import androidx.compose.foundation.Canvas
import com.example.ui.components.AdBannerComponent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DayKey
import com.example.data.FarzVakit
import com.example.data.KazaStore
import com.example.data.PrayerLog
import com.example.data.PrayerTimes
import com.example.i18n.tx
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Beş vakit halkası: her vakit bir dilim. Kılınanlar dolu, [current] vakit vurgulu çerçeveli.
 */
@Composable
fun PrayerRing(
  prayed: Set<FarzVakit>,
  modifier: Modifier = Modifier,
  current: FarzVakit? = null,
  lineWidth: Dp = 8.dp,
  gapDegrees: Float = 14f,
  color: Color = Midnight.accent,
  track: Color = Midnight.well
) {
  val light = Midnight.light
  Canvas(modifier) {
    val sw = lineWidth.toPx()
    val d = size.minDimension - sw
    val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
    val seg = 360f / 5f
    FarzVakit.entries.forEachIndexed { i, v ->
      val start = -90f + i * seg + gapDegrees / 2f
      val sweep = seg - gapDegrees
      drawArc(if (v in prayed) color else track, start, sweep, false, tl, Size(d, d), style = Stroke(sw, cap = StrokeCap.Round))
      if (v == current && v !in prayed) {
        drawArc(light.copy(alpha = 0.8f), start, sweep, false, tl, Size(d, d), style = Stroke(sw * 0.35f, cap = StrokeCap.Round))
      }
    }
  }
}

/** Takip sekmesi: kılınan vakitler (hafta / ay), seri, vakit bazında oranlar, kaza ve takip ayarları. */
@Composable
fun TrackingScreen(
  todayTimes: PrayerTimes?,
  locationLabel: String,
  onOpenKaza: () -> Unit,
  onOpenWizard: () -> Unit,
  onOpenFastingTracker: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val ctx = LocalContext.current
  val version by PrayerLog.version.collectAsState()
  var mode by remember { mutableIntStateOf(1) }      // 0 hafta, 1 ay
  var monthOffset by remember { mutableIntStateOf(0) }
  var markDay by remember { mutableStateOf<String?>(null) }
  val now = Calendar.getInstance()
  @Suppress("UNUSED_EXPRESSION") version

  Column(
    modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp)
      .testTag("tracking_screen"),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Column {
      Text(tx("Takip", "Tracking"), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Midnight.text)
      if (locationLabel.isNotBlank()) Text(locationLabel, fontSize = 13.sp, color = Midnight.text2)
    }
    Segmented(listOf(tx("Hafta", "Week"), tx("Ay", "Month")), mode) { mode = it }

    val monday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -((get(Calendar.DAY_OF_WEEK) + 5) % 7)) }
    val monthStart = (now.clone() as Calendar).apply { add(Calendar.MONTH, monthOffset); set(Calendar.DAY_OF_MONTH, 1) }
    if (mode == 0) WeekCard(monday, now) { markDay = it } else MonthCard(monthStart, now, monthOffset, { monthOffset += it }) { markDay = it }

    // Göstergeler
    val from = if (mode == 0) DayKey.of(monday) else DayKey.of(monthStart)
    val to = if (mode == 0) DayKey.addDays(from, 6) else DayKey.addDays(from, monthStart.getActualMaximum(Calendar.DAY_OF_MONTH) - 1)
    val st = PrayerLog.stats(ctx, from, to, todayTimes, now)
    val pct = if (st.total == 0) 0 else Math.round(st.prayed * 100.0 / st.total).toInt()
    val kaza = KazaStore(ctx)
    val kazaLeft = KazaStore.Vakit.entries.sumOf { kaza.remaining(it) }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Kpi(tx("Seri", "Streak"), "${PrayerLog.streak(ctx)}", tx("En uzun ${PrayerLog.longestStreak(ctx)}", "Best ${PrayerLog.longestStreak(ctx)}"), Modifier.weight(1f), accent = true)
      Kpi(if (mode == 0) tx("Bu hafta", "This week") else tx("Bu ay", "This month"), com.example.i18n.percent(pct), "${st.prayed}/${st.total} ${tx("vakit", "prayers")}", Modifier.weight(1f))
      Kpi(tx("Kaza", "Missed"), "$kazaLeft", tx("kalan ›", "remaining ›"), Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable { onOpenKaza() }.testTag("tracking_kaza_kpi"))
    }

    FastingTodayCard(onOpenFastingTracker)
    PerVakitCard(todayTimes, now, onOpenWizard)
    com.example.ui.components.CompanionCard()
    SettingsCard()
    AdBannerComponent()
    Spacer(Modifier.height(8.dp))
  }

  markDay?.let { key -> DayMarkDialog(key, todayTimes) { markDay = null } }
}

@Composable
private fun Segmented(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Midnight.well)
      .border(1.dp, Midnight.border.copy(alpha = 0.5f), RoundedCornerShape(14.dp)).padding(3.dp)
  ) {
    items.forEachIndexed { i, s ->
      val on = i == selected
      Box(
        Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
          .then(if (on) Modifier.background(Midnight.selectedBrush) else Modifier)
          .clickable { onSelect(i) }.padding(vertical = 8.dp).testTag("tracking_mode_$i"),
        contentAlignment = Alignment.Center
      ) {
        Text(s, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (on) Color.White else Midnight.text2)
      }
    }
  }
}

@Composable
private fun Caption(s: String) {
  Text(s.uppercase(if (com.example.i18n.AppLanguage.isEnglish) Locale.US else Locale.forLanguageTag("tr")),
    fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = Midnight.text2)
}

@Composable
private fun WeekCard(monday: Calendar, now: Calendar, onDay: (String) -> Unit) {
  val ctx = LocalContext.current
  val names = if (com.example.i18n.AppLanguage.isEnglish) listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
  else listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
  val todayKey = DayKey.of(now)
  val mondayKey = DayKey.of(monday)
  Column(Modifier.fillMaxWidth().glassCard().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Caption(tx("Bu hafta", "This week"))
    Row(Modifier.fillMaxWidth()) {
      for (i in 0 until 7) {
        val k = DayKey.addDays(mondayKey, i)
        val prayed = PrayerLog.prayed(ctx, k)
        val future = k > todayKey
        Column(
          Modifier.weight(1f).clickable(enabled = !future) { onDay(k) },
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          PrayerRing(
            prayed, Modifier.size(40.dp).then(if (future) Modifier.clip(CircleShape) else Modifier),
            lineWidth = 5.dp, gapDegrees = 20f,
            color = if (prayed.size == 5) Midnight.accent else Midnight.accent.copy(alpha = 0.75f),
            track = if (future) Midnight.well.copy(alpha = 0.4f) else Midnight.well
          )
          Spacer(Modifier.height(6.dp))
          Text(names[i], fontSize = 12.sp, fontWeight = if (k == todayKey) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (k == todayKey) Midnight.light else Midnight.text2)
        }
      }
    }
  }
}

@Composable
private fun MonthCard(start: Calendar, now: Calendar, offset: Int, onShift: (Int) -> Unit, onDay: (String) -> Unit) {
  val ctx = LocalContext.current
  val en = com.example.i18n.AppLanguage.isEnglish
  val count = start.getActualMaximum(Calendar.DAY_OF_MONTH)
  val lead = (start.get(Calendar.DAY_OF_WEEK) + 5) % 7
  val todayKey = DayKey.of(now)
  val startKey = DayKey.of(start)
  val heads = if (en) listOf("M", "T", "W", "T", "F", "S", "S") else listOf("Pt", "Sa", "Ça", "Pe", "Cu", "Ct", "Pz")
  val loc = if (en) Locale.US else Locale.forLanguageTag("tr")
  val title = SimpleDateFormat("LLLL yyyy", loc).format(start.time).replaceFirstChar { it.titlecase(loc) }
  Column(Modifier.fillMaxWidth().glassCard().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = { onShift(-1) }, modifier = Modifier.testTag("tracking_prev_month")) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, tx("Önceki ay", "Previous month"), tint = Midnight.light)
      }
      Text(title, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Midnight.text,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
      IconButton(onClick = { onShift(1) }, enabled = offset < 0) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tx("Sonraki ay", "Next month"),
          tint = if (offset < 0) Midnight.light else Midnight.text2.copy(alpha = 0.3f))
      }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      heads.forEach { Text(it, Modifier.weight(1f), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Midnight.text2,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
    }
    val cells = lead + count
    val rows = (cells + 6) / 7
    for (r in 0 until rows) {
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (c in 0 until 7) {
          val idx = r * 7 + c
          val d = idx - lead + 1
          if (d < 1 || d > count) { Spacer(Modifier.weight(1f).height(34.dp)); continue }
          val k = DayKey.addDays(startKey, d - 1)
          val n = PrayerLog.count(ctx, k)
          val future = k > todayKey
          val bg = when {
            future -> Midnight.well.copy(alpha = 0.35f)
            n == 0 -> Midnight.well.copy(alpha = 0.8f)
            n == 5 -> Midnight.accent
            n >= 3 -> Midnight.accent.copy(alpha = 0.45f)
            else -> Midnight.accent.copy(alpha = 0.18f)
          }
          Box(
            Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(9.dp)).background(bg)
              .then(if (k == todayKey) Modifier.border(2.dp, Midnight.light, RoundedCornerShape(9.dp)) else Modifier)
              .clickable(enabled = !future) { onDay(k) },
            contentAlignment = Alignment.Center
          ) {
            Text("$d", fontSize = 12.sp, fontWeight = FontWeight.Bold,
              color = when { future -> Midnight.text2.copy(alpha = 0.4f); n == 5 -> Color.White; else -> Midnight.text })
          }
        }
      }
    }
    Spacer(Modifier.height(4.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Legend(Midnight.accent, "5/5"); Legend(Midnight.accent.copy(alpha = 0.45f), "3–4")
      Legend(Midnight.accent.copy(alpha = 0.18f), "1–2"); Legend(Midnight.well, tx("işaret yok", "none"))
    }
  }
}

@Composable
private fun Legend(c: Color, s: String) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(c))
    Spacer(Modifier.width(4.dp))
    Text(s, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text2)
  }
}

@Composable
private fun Kpi(title: String, value: String, sub: String, modifier: Modifier, accent: Boolean = false) {
  Column(modifier.glassCard(radius = 18.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Caption(title)
    Text(value, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = if (accent) Midnight.light else Midnight.text, maxLines = 1)
    Text(sub, fontSize = 11.sp, color = Midnight.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

/** Bugün oruç tutuluyor mu? İşaretlenirse ana sayfada oruç ilerlemesi ve iftar menüsü önerisi çıkar. */
@Composable
private fun FastingTodayCard(onOpenFastingTracker: () -> Unit) {
  val ctx = LocalContext.current
  val prefs = remember { com.example.data.AppPreferences(ctx) }
  val key = remember { com.example.data.RamadanCalendar.dateKey(Calendar.getInstance()) }
  var fasting by remember { mutableStateOf(prefs.getFastingDates().contains(key)) }
  val monthPrefix = key.take(7)
  val monthCount = remember(fasting) { prefs.getFastingDates().count { it.startsWith(monthPrefix) } }
  Column(Modifier.fillMaxWidth().glassCard().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Caption(tx("Oruç", "Fasting"))
    Row(
      Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .background(if (fasting) Midnight.accent.copy(alpha = 0.18f) else Midnight.well)
        .border(1.dp, if (fasting) Midnight.light.copy(alpha = 0.6f) else Midnight.border.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
        .clickable { fasting = prefs.toggleFastingDate(key) }
        .padding(horizontal = 12.dp, vertical = 10.dp)
        .testTag("tracking_fasting_today"),
      verticalAlignment = Alignment.CenterVertically
    ) {
      androidx.compose.material3.Checkbox(
        checked = fasting, onCheckedChange = { fasting = prefs.toggleFastingDate(key) },
        colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = Midnight.accent, uncheckedColor = Midnight.text2, checkmarkColor = Color.White)
      )
      Spacer(Modifier.width(6.dp))
      Column(Modifier.weight(1f)) {
        Text(tx("Bugün oruçluyum", "I'm fasting today"), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Midnight.text)
        Text(
          if (fasting) tx("Ana sayfada iftara kalan süre ve iftar menüsü önerisi gösterilir.", "Home shows time to iftar and an iftar menu suggestion.")
          else tx("İşaretlerseniz ana sayfada iftar menüsü önerisi çıkar.", "Tick to get an iftar menu suggestion on Home."),
          fontSize = 12.sp, color = Midnight.text2
        )
      }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(tx("Bu ay $monthCount gün oruç", "$monthCount fasting days this month"), fontSize = 13.sp, color = Midnight.text, modifier = Modifier.weight(1f))
      Text(tx("Oruç Takibi ›", "Fasting tracker ›"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Midnight.light,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onOpenFastingTracker).padding(6.dp).testTag("tracking_open_fasting"))
    }
  }
}

@Composable
private fun PerVakitCard(todayTimes: PrayerTimes?, now: Calendar, onOpenWizard: () -> Unit) {
  val ctx = LocalContext.current
  val today = DayKey.of(now)
  val st = PrayerLog.stats(ctx, DayKey.addDays(today, -29), today, todayTimes, now)
  val rates = FarzVakit.entries.map { v ->
    val s = st.perVakit.getValue(v)
    v to (if (s[1] == 0) 0.0 else s[0].toDouble() / s[1])
  }
  val tracked = st.prayed > 0
  val weakest = rates.minByOrNull { it.second }
  Column(Modifier.fillMaxWidth().glassCard().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Caption(tx("Son 30 gün · vakit bazında", "Last 30 days · by prayer"))
    if (!tracked) {
      // Boş durum: %0 çubukları yerine yönlendirme
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("tracking_empty")) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(Midnight.well), contentAlignment = Alignment.Center) {
          Icon(androidx.compose.material.icons.Icons.Filled.PanTool, null, tint = Midnight.light, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
          Text(tx("Henüz işaret yok", "Nothing marked yet"), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Midnight.text)
          Text(tx("İlk vakti ana sayfadaki \"Kıldım\" düğmesiyle ya da yukarıdaki takvimde bir güne dokunarak işaretleyin. İstatistikler burada belirir.",
            "Mark your first prayer with \"Prayed\" on the home screen or tap a day above. Your stats will appear here."),
            fontSize = 12.sp, color = Midnight.text2)
        }
      }
    } else rates.forEach { (v, r) ->
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(v.title, Modifier.width(64.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text)
        Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(Midnight.well)) {
          Box(Modifier.fillMaxWidth(r.toFloat().coerceIn(0f, 1f)).height(8.dp).clip(CircleShape).background(Midnight.selectedBrush))
        }
        Text(com.example.i18n.percent(Math.round(r * 100)), Modifier.width(48.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Midnight.text,
          textAlign = androidx.compose.ui.text.style.TextAlign.End)
      }
    }
    if (tracked && weakest != null && weakest.second < 0.9) {
      Text(
        tx("En çok kaçırılan vakit: ${weakest.first.title}. Bu vaktin ezan bildirimini açık tutmak yardımcı olur.",
          "Most missed: ${weakest.first.title}. Keeping its adhan notification on helps."),
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Midnight.well).clickable { onOpenWizard() }.padding(12.dp),
        fontSize = 12.sp, color = Midnight.text
      )
    }
  }
}

@Composable
private fun SettingsCard() {
  val ctx = LocalContext.current
  var auto by remember { mutableStateOf(PrayerLog.autoKazaEnabled(ctx)) }
  Column(Modifier.fillMaxWidth().glassCard().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Caption(tx("Takip ayarları", "Tracking settings"))
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(tx("Kaçırılan vakitleri kazaya ekle", "Add missed prayers to qada"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text)
        Text(tx("En az bir vakit işaretlediğiniz günlerde işaretlenmeyen vakitler ertesi gün kaza borcuna eklenir.",
          "On days you marked at least one prayer, unmarked ones are added to your qada list the next day."), fontSize = 11.sp, color = Midnight.text2)
      }
      Spacer(Modifier.width(8.dp))
      Switch(
        checked = auto, onCheckedChange = { auto = it; PrayerLog.setAutoKaza(ctx, it) },
        modifier = Modifier.testTag("auto_kaza_switch"),
        colors = SwitchDefaults.colors(checkedTrackColor = Midnight.accent, checkedThumbColor = Color.White)
      )
    }
  }
}

/** Bir günün beş vaktini işaretleme. Bugün: yalnız vakti girenler; geçmiş günler: hepsi. */
@Composable
fun DayMarkDialog(dateKey: String, todayTimes: PrayerTimes?, onDismiss: () -> Unit) {
  val ctx = LocalContext.current
  val version by PrayerLog.version.collectAsState()
  @Suppress("UNUSED_EXPRESSION") version
  val isToday = dateKey == DayKey.today()
  val entered = if (isToday) (todayTimes?.let { PrayerLog.enteredVakits(it) } ?: FarzVakit.entries).toSet() else FarzVakit.entries.toSet()
  val prayed = PrayerLog.prayed(ctx, dateKey)
  val times = todayTimes?.let { listOf(it.imsak, it.gunes, it.ogle, it.ikindi, it.aksam, it.yatsi) }
  val loc = if (com.example.i18n.AppLanguage.isEnglish) Locale.US else Locale.forLanguageTag("tr")
  val title = if (isToday) tx("Bugün", "Today") else SimpleDateFormat("d MMMM yyyy, EEEE", loc).format(DayKey.parse(dateKey).time)
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = Midnight.card,
    title = {
      Column {
        Text(title, fontWeight = FontWeight.Bold, color = Midnight.text)
        Text("${prayed.size}/5 ${tx("kılındı", "prayed")}", fontSize = 13.sp, color = Midnight.text2)
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FarzVakit.entries.forEach { v ->
          val can = v in entered
          val on = v in prayed
          Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
              .clickable(enabled = can) { PrayerLog.toggle(ctx, v, dateKey); com.example.widget.WidgetUpdater.updateAll(ctx) }
              .padding(vertical = 8.dp, horizontal = 6.dp)
              .testTag("day_mark_${v.name.lowercase()}"),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              if (on) Icons.Filled.CheckCircle else Icons.Outlined.Circle, null,
              tint = if (on) Midnight.accent else Midnight.text2.copy(alpha = if (can) 0.9f else 0.35f),
              modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
              Text(v.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Midnight.text)
              val tm = if (isToday) times?.get(v.timeIndex) else null
              if (tm != null) Text(if (can) tm else tx("Vakti girmedi ($tm)", "Not yet time ($tm)"), fontSize = 12.sp, color = Midnight.text2)
            }
            Text(if (on) tx("Kılındı", "Prayed") else if (can) tx("Kıldım", "Mark") else "",
              fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (on) Midnight.light else Midnight.text2)
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(tx("Tamam", "Done"), color = Midnight.light) } }
  )
}
