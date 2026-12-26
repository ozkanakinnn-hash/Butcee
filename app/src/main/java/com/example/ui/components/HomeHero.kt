package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.withStyle
import com.example.R
import com.example.data.CountdownResult
import com.example.data.KazaStore
import com.example.data.PrayerLog
import com.example.data.PrayerTimes
import com.example.data.ZikirStore
import com.example.i18n.t
import com.example.i18n.tx
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard

/** iOS HomeHeroBackdrop: gece camisi görseli sağ üstte (genişliğin ~%62'si), sol/üst/alt kenarlar zemine karışır. */
@Composable
fun HomeHeroBackdrop(
  modifier: Modifier = Modifier,
  prayerTimes: com.example.data.PrayerTimes? = null,
  weather: com.example.data.WeatherNow? = null,
  nowMinutes: Int? = null
) {
  val dark = com.example.ui.theme.isAppInDarkTheme()
  val fadeEnd = if (dark) 0.3f else 0.55f
  val res = heroImageFor(prayerTimes, weather, nowMinutes)
  androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxWidth()) {
    // Yatay (4:3) görsel; cami kartın üstünde kalır
    val w = maxWidth * 0.64f
    val h = w / 1.34f
    Box(Modifier.align(Alignment.TopEnd).size(w, h)) {
      androidx.compose.animation.Crossfade(res, label = "hero") { r ->
        androidx.compose.foundation.Image(
          painter = painterResource(r),
          contentDescription = null,
          contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
              drawContent()
              drawRect(
                Brush.horizontalGradient(0f to Color.Transparent, fadeEnd to Color.Black),
                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
              )
              drawRect(
                Brush.verticalGradient(0f to Color.Transparent, 0.12f to Color.Black, 0.72f to Color.Black, 1f to Color.Transparent),
                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
              )
            }
        )
      }
    }
  }
}

/**
 * Ana sayfa görseli namaz vakitlerine bağlı 12 dilim (her mevsimde gökyüzüne uyar):
 *  Gece Yarısı 00:00 → Seher (imsaktan 60 dk önce) → Gün Doğumu (imsak) → Sabah (güneş) → Kuşluk (güneşten 90 dk sonra)
 *  → Öğle → İkindi → Akşamüstü (akşamdan 75 dk önce) → Gün Batımı (akşamdan 25 dk önce) → Akşam (akşam ezanı)
 *  → Yatsı (yatsı ezanı) → Gece (yatsıdan 60 dk sonra). Ocak'ta görsel aynı; kar efekti Snow.kt'de.
 */
fun heroImageFor(pt: com.example.data.PrayerTimes?, @Suppress("UNUSED_PARAMETER") weather: com.example.data.WeatherNow?, nowMinutes: Int? = null, month: Int? = null): Int {
  fun m(s: String?, d: Int) = s?.split(":")?.takeIf { it.size >= 2 }?.let { (it[0].trim().toIntOrNull() ?: return@let null) * 60 + (it[1].trim().take(2).toIntOrNull() ?: 0) } ?: d
  val imsak = m(pt?.imsak, 330); val gunes = m(pt?.gunes, 420); val ogle = m(pt?.ogle, 780)
  val ikindi = m(pt?.ikindi, 960); val aksam = m(pt?.aksam, 1110); val yatsi = m(pt?.yatsi, 1200)
  val slots = listOf(
    0 to R.drawable.home_hero_0000,
    imsak - 60 to R.drawable.home_hero_0500,
    imsak to R.drawable.home_hero_0630,
    gunes to R.drawable.home_hero_0800,
    gunes + 90 to R.drawable.home_hero_1000,
    ogle to R.drawable.home_hero_1200,
    ikindi to R.drawable.home_hero_1500,
    aksam - 75 to R.drawable.home_hero_1700,
    aksam - 25 to R.drawable.home_hero_1900,
    aksam to R.drawable.home_hero_2030,
    yatsi to R.drawable.home_hero_2130,
    yatsi + 60 to R.drawable.home_hero_2300
  )
  // Başlangıçlar sıralı kalsın (kısa günlerde dilimler üst üste binmesin)
  var prev = 0
  val fixed = slots.map { (start, res) -> prev = maxOf(prev, start.coerceIn(0, 24 * 60)); prev to res }
  val now = nowMinutes ?: nowMinutesOfDay()
  val res = fixed.last { it.first <= now }.second
  @Suppress("UNUSED_EXPRESSION") month
  return res
}

/** Küçük hava durumu rozeti + zorunlu MET Norway atfı. */
@Composable
fun WeatherPill(weather: com.example.data.WeatherNow, modifier: Modifier = Modifier) {
  val icon = when (weather.kind) {
    com.example.data.WeatherKind.SNOW -> Icons.Filled.AcUnit
    com.example.data.WeatherKind.RAIN -> Icons.Filled.WaterDrop
    com.example.data.WeatherKind.CLOUDY -> Icons.Filled.Cloud
    com.example.data.WeatherKind.CLEAR -> if (weather.symbol.endsWith("night")) Icons.Filled.NightsStay else Icons.Filled.WbSunny
  }
  Row(
    modifier.clip(RoundedCornerShape(14.dp)).background(Color(0x66081C3B)).border(1.dp, Midnight.border.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
      .padding(horizontal = 10.dp, vertical = 5.dp)
      .semantics(mergeDescendants = true) {}
      .testTag("home_weather_pill"),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(icon, null, tint = Midnight.light, modifier = Modifier.size(16.dp))
    Spacer(Modifier.width(5.dp))
    Text("${weather.tempC}°", color = Midnight.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.width(6.dp))
    Text("MET Norway", color = Midnight.text2, fontSize = 9.sp)
  }
}

/** iOS ana sayfa başlığı: konum (kişi simgesi + aşağı ok), bildirim ve ayarlar düğmeleri, selamlama ve dua cümlesi. */
@Composable
fun HomeHeader(
  location: String,
  userName: String,
  onOpenLocation: () -> Unit,
  onOpenWizard: () -> Unit,
  onOpenSettings: () -> Unit,
  weather: com.example.data.WeatherNow? = null,
  prayerTimes: com.example.data.PrayerTimes? = null,
  nowMinutes: Int? = null
) {
  Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Row(
        Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).clickable(onClick = onOpenLocation)
          .semantics(mergeDescendants = true) { contentDescription = "$location, ${t("Konum Seç")}" },
        verticalAlignment = Alignment.CenterVertically
      ) {
        HeaderCircle(alpha = 0.75f) { Icon(Icons.Filled.Person, null, tint = Midnight.light, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(10.dp))
        Text(location, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text, maxLines = 1,
          overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Filled.KeyboardArrowDown, null, tint = Midnight.text2, modifier = Modifier.size(18.dp))
      }
      Spacer(Modifier.width(4.dp))
      HeaderCircle(alpha = 0.55f, onClick = onOpenWizard, desc = t("Bildirim Sihirbazı"), tag = "home_wizard_button") {
        Icon(Icons.Outlined.Notifications, null, tint = Midnight.light, modifier = Modifier.size(22.dp))
      }
      Spacer(Modifier.width(10.dp))
      HeaderCircle(alpha = 0.55f, onClick = onOpenSettings, desc = t("Ayarlar"), tag = "home_settings_button") {
        Icon(Icons.Outlined.Settings, null, tint = Midnight.light, modifier = Modifier.size(22.dp))
      }
    }
    Spacer(Modifier.height(14.dp))
    Text(
      if (userName.isBlank()) timeGreeting(prayerTimes, nowMinutes) else "${t("Merhaba")}, ${userName.trim()} 👋",
      fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Midnight.text, maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 4f), 12f))
    )
    Spacer(Modifier.height(6.dp))
    Text(
      remember { com.example.data.DailyWish.forToday() },
      fontFamily = androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Font(R.font.playfair_display_italic)),
      fontSize = 16.sp, color = Midnight.text.copy(alpha = 0.88f), modifier = Modifier.width(250.dp).testTag("home_daily_wish")
    )
    Spacer(Modifier.height(12.dp))
    // Hava rozeti çizginin yanında; yükseklik eklemez (düzen aynı kalır)
    Box(Modifier.fillMaxWidth().height(2.dp)) {
      Box(Modifier.width(140.dp).height(2.dp).clip(CircleShape)
        .background(Brush.horizontalGradient(listOf(Midnight.accent, Color.Transparent))))
      if (weather != null) WeatherPill(weather, Modifier.align(Alignment.CenterStart).padding(start = 152.dp)
        .wrapContentHeight(unbounded = true))
    }
    Spacer(Modifier.height(14.dp))
  }
}

@Composable
private fun HeaderCircle(
  alpha: Float, onClick: (() -> Unit)? = null, desc: String? = null, tag: String? = null,
  content: @Composable () -> Unit
) {
  var m = Modifier.size(40.dp).clip(CircleShape).background(Midnight.card.copy(alpha = alpha))
    .border(1.dp, Midnight.border.copy(alpha = if (onClick != null) 0.7f else 1f), CircleShape)
  if (onClick != null) m = m.clickable(onClick = onClick)
  if (desc != null) m = m.semantics { contentDescription = desc }
  if (tag != null) m = m.testTag(tag)
  Box(m, contentAlignment = Alignment.Center) { content() }
}

/** Günün bölümü namaz vakitlerine göre: imsak→öğle sabah, öğle→akşam gün, akşam→yatsı akşam, yatsı→imsak gece. */
enum class DayPeriod { SABAH, OGLE, AKSAM, YATSI }

fun nowMinutesOfDay(): Int = java.util.Calendar.getInstance().let { it.get(java.util.Calendar.HOUR_OF_DAY) * 60 + it.get(java.util.Calendar.MINUTE) }

fun dayPeriod(pt: com.example.data.PrayerTimes?, nowMinutes: Int? = null): DayPeriod {
  fun m(s: String?, d: Int) = s?.split(":")?.takeIf { it.size >= 2 }?.let { (it[0].trim().toIntOrNull() ?: return@let null) * 60 + (it[1].trim().take(2).toIntOrNull() ?: 0) } ?: d
  val now = nowMinutes ?: nowMinutesOfDay()
  val imsak = m(pt?.imsak, 330); val ogle = m(pt?.ogle, 780); val aksam = m(pt?.aksam, 1110); val yatsi = m(pt?.yatsi, 1200)
  return when {
    now in imsak until ogle -> DayPeriod.SABAH
    now in ogle until aksam -> DayPeriod.OGLE
    now in aksam until yatsi -> DayPeriod.AKSAM
    else -> DayPeriod.YATSI
  }
}

fun timeGreeting(pt: com.example.data.PrayerTimes? = null, nowMinutes: Int? = null): String = when (dayPeriod(pt, nowMinutes)) {
  DayPeriod.SABAH -> t("Hayırlı Sabahlar")
  DayPeriod.OGLE -> t("Hayırlı Günler")
  DayPeriod.AKSAM -> t("Hayırlı Akşamlar")
  DayPeriod.YATSI -> t("Hayırlı Geceler")
}

/** iOS PrayerHeroCard: sol bugün halkası + seri, sağ geri sayım paneli; tek cam kart. */
@Composable
fun PrayerHeroCard(
  prayerTimes: PrayerTimes,
  countdown: CountdownResult,
  ramadanWatermark: Boolean,
  onOpenTracking: () -> Unit,
  onFireCannon: () -> Unit,
  modifier: Modifier = Modifier,
  onPrayed: () -> Unit = {}
) {
  val ctx = LocalContext.current
  val version by PrayerLog.version.collectAsState()
  var showDay by remember { mutableStateOf(false) }
  @Suppress("UNUSED_EXPRESSION") version
  val today = com.example.data.DayKey.today()
  val prayed = PrayerLog.prayed(ctx, today)
  val current = PrayerLog.currentVakit(prayerTimes)
  val streak = PrayerLog.streak(ctx)

  Box(modifier.fillMaxWidth().padding(horizontal = 16.dp).glassCard(radius = 30.dp, glow = true).snowCap(SnowSeason.active(), 30.dp, seed = 3, thickness = 9.dp).testTag("prayer_hero_card")) {
    if (ramadanWatermark) CrescentWatermark(Modifier.matchParentSize().clip(RoundedCornerShape(30.dp)))
    Row(Modifier.padding(vertical = 18.dp, horizontal = 12.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
      Column(Modifier.weight(1f).padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        Box(
          Modifier.size(150.dp).clip(CircleShape).clickable { showDay = true }
            .semantics { contentDescription = "${t("Bugün")} ${prayed.size} / 5 ${t("kılındı")}" }
            .testTag("today_prayer_ring"),
          contentAlignment = Alignment.Center
        ) {
          Box(Modifier.matchParentSize().background(Brush.radialGradient(listOf(Midnight.accent.copy(alpha = 0.18f), Color.Transparent))))
          com.example.ui.screens.PrayerRing(
            prayed, Modifier.size(140.dp), current = current?.takeIf { it !in prayed },
            lineWidth = 12.dp, color = Midnight.bright, track = Midnight.well
          )
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.DarkMode, null, tint = Midnight.light, modifier = Modifier.size(18.dp))
            Text(
              androidx.compose.ui.text.buildAnnotatedString {
                withStyle(androidx.compose.ui.text.SpanStyle(fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = Midnight.text)) { append("${prayed.size}") }
                withStyle(androidx.compose.ui.text.SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Midnight.text2)) { append("/5") }
              }
            )
            Text(t("kılındı"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text2)
          }
        }
        KildimButton(prayerTimes, onPrayed)
        if (streak > 0) Row(
          Modifier.clip(CircleShape).clickable(onClick = onOpenTracking).padding(horizontal = 8.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(Icons.Filled.LocalFireDepartment, null, tint = Midnight.light, modifier = Modifier.size(14.dp))
          Spacer(Modifier.width(4.dp))
          Text("$streak ${t("gün seri")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Midnight.text2)
        }
      }
      Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 6.dp)
        .background(Brush.verticalGradient(listOf(Color.Transparent, Midnight.border.copy(alpha = 0.8f), Color.Transparent))))
      CountdownPanel(countdown, onFireCannon, Modifier.weight(1f))
    }
  }
  if (showDay) com.example.ui.screens.DayMarkDialog(today, prayerTimes) { showDay = false }
}

@Composable
private fun CountdownPanel(r: CountdownResult, onFireCannon: () -> Unit, modifier: Modifier) {
  Column(
    modifier.padding(horizontal = 8.dp).testTag("smart_countdown_card"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Outlined.Alarm, null, tint = Midnight.light, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text(t(r.title), fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = Midnight.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    Row(
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      modifier = Modifier.semantics(mergeDescendants = true) {
        contentDescription = "${r.hours} ${t("Saat")} ${r.minutes} ${t("Dakika")}"
      }
    ) {
      TimeUnit(r.hours, t("Saat"), Modifier.weight(1f))
      TimeUnit(r.minutes, t("Dakika"), Modifier.weight(1f))
      TimeUnit(r.seconds, t("Saniye"), Modifier.weight(1f))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Outlined.WbTwilight, null, tint = Midnight.light, modifier = Modifier.size(15.dp))
      Spacer(Modifier.width(6.dp))
      Text(t(r.targetTimeName), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Midnight.text2, maxLines = 1)
    }
    Text(r.targetTimeString, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Midnight.text, style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"))
    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Midnight.well)) {
      Box(Modifier.fillMaxWidth(r.progress.coerceIn(0.03f, 1f)).fillMaxHeight().clip(CircleShape)
        .background(Brush.horizontalGradient(listOf(Midnight.accent, Midnight.bright))))
    }
    val pillMod = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Midnight.well.copy(alpha = 0.9f))
      .border(1.dp, Midnight.border.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
    if (r.mode == com.example.data.CountdownMode.IFTAR && com.example.BuildConfig.DEBUG) {
      Box(pillMod.clickable(onClick = onFireCannon).padding(vertical = 8.dp).testTag("fire_cannon_button"), contentAlignment = Alignment.Center) {
        Text(t("Topu Test Et"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Midnight.light)
      }
    } else if (r.nextLabel.isNotBlank()) {
      Row(pillMod.padding(vertical = 8.dp, horizontal = 6.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.CalendarMonth, null, tint = Midnight.text2, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(5.dp))
        Text("${t("Sonra")}: ${t(r.nextLabel)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text,
          maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}

@Composable
private fun TimeUnit(v: Long, label: String, modifier: Modifier) {
  Column(
    modifier.clip(RoundedCornerShape(12.dp)).background(Midnight.well)
      .border(1.dp, Midnight.border.copy(alpha = 0.8f), RoundedCornerShape(12.dp)).padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Text(String.format("%02d", v), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Midnight.text, style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"), maxLines = 1)
    Text(label, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Midnight.text2, maxLines = 1)
  }
}

/**
 * iOS'taki hızlı erişim satırı: [Kaza Namazı]  (ortada büyük "Kıldım" düğmesi)  [Zikirmatik].
 * Ortadaki düğme vakti girmiş son farzı kılındı olarak işaretler; tekrar dokununca geri alır.
 */
@Composable
fun HomeQuickActionsRow(
  prayerTimes: PrayerTimes,
  tick: Any?,
  refreshKey: Any?,
  onOpenKaza: () -> Unit,
  onOpenZikirmatik: () -> Unit,
  onOpenQibla: () -> Unit = {},
  qiblaAngle: Int? = null,
  modifier: Modifier = Modifier
) {
  val ctx = LocalContext.current
  @Suppress("UNUSED_EXPRESSION") tick
  @Suppress("UNUSED_EXPRESSION") prayerTimes
  val kazaTotal = remember(refreshKey) { KazaStore(ctx).totalRemaining }
  val zikirTotal = remember(refreshKey) { ZikirStore(ctx).totalAllTime }

  Box(
    modifier
      .fillMaxWidth()
      .height(132.dp)
      .padding(horizontal = 16.dp)
      .testTag("home_shortcuts_row"),
    contentAlignment = Alignment.Center
  ) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      SideCard(R.drawable.ic_hub_kaza, t("Kaza Namazı"), t("Kalan"), kazaTotal, buttonOnEnd = true, onClick = onOpenKaza, tag = "shortcut_kaza", modifier = Modifier.weight(1f))
      SideCard(R.drawable.ic_tasbih, t("Zikirmatik"), t("Toplam"), zikirTotal, buttonOnEnd = false, onClick = onOpenZikirmatik, tag = "shortcut_zikirmatik", modifier = Modifier.weight(1f))
    }

    val glow = Color(0xFF16B9FF)
    Box(
      Modifier.size(132.dp).clip(CircleShape).background(Midnight.bg)
        .border(1.dp, Midnight.accent.copy(alpha = 0.35f), CircleShape),
      contentAlignment = Alignment.Center
    ) {
      Box(
        Modifier
          .size(110.dp)
          .shadow(14.dp, CircleShape, ambientColor = glow, spotColor = glow)
          .clip(CircleShape)
          .background(Brush.radialGradient(listOf(Color(0xFF16B9FF), Color(0xFF168BFA), Color(0xFF0B3D8C)), center = Offset.Unspecified))
          .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape)
          .clickable(onClick = onOpenQibla)
          .semantics { contentDescription = t("Kıble Bulucu") + (qiblaAngle?.let { ", $it°" } ?: "") }
          .testTag("btn_qibla_center"),
        contentAlignment = Alignment.Center
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(painterResource(R.drawable.ic_hub_qibla), null, tint = Color.White, modifier = Modifier.size(28.dp))
          Text(t("Kıble"), fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
          if (qiblaAngle != null) Text("$qiblaAngle°", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.9f),
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"))
        }
      }
    }
  }
}

/** Kartın sol sütununda, halkanın altında: o anki vakti "Kıldım" olarak işaretler (tekrar dokununca geri alır). */
@Composable
private fun KildimButton(prayerTimes: PrayerTimes, onPrayed: () -> Unit) {
  val ctx = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val version by PrayerLog.version.collectAsState()
  @Suppress("UNUSED_EXPRESSION") version
  val (target, day) = PrayerLog.markTarget(prayerTimes)
  val done = PrayerLog.isPrayed(ctx, target, day)
  val fill = if (done) listOf(Color(0xFF3FD49A), Color(0xFF1E9E6E)) else listOf(Color(0xFF16B9FF), Color(0xFF168BFA))
  val label = "${target.title}, " + if (done) tx("kılındı", "prayed") else tx("kıldım olarak işaretle", "mark as prayed")
  Row(
    Modifier
      .fillMaxWidth()
      .height(46.dp)
      .snowCap(SnowSeason.active(), 23.dp, seed = 9, thickness = 6.dp)
      .shadow(8.dp, CircleShape, ambientColor = fill[0], spotColor = fill[0])
      .clip(CircleShape)
      .background(Brush.horizontalGradient(fill))
      .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
      .clickable {
        PrayerLog.set(ctx, target, day, !done)
        com.example.widget.WidgetUpdater.updateAll(ctx)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (!done) onPrayed()
      }
      .semantics(mergeDescendants = true) { contentDescription = label }
      .testTag("btn_kildim"),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(if (done) Icons.Filled.CheckCircle else Icons.Filled.PanTool, null, tint = Color.White, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(6.dp))
    Text(
      "${target.title} · " + if (done) tx("Kılındı", "Prayed") else tx("Kıldım", "Prayed it"),
      fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun SideCard(
  icon: Int, title: String, label: String, value: Int, buttonOnEnd: Boolean,
  onClick: () -> Unit, tag: String, modifier: Modifier = Modifier
) {
  Column(
    modifier
      .fillMaxHeight()
      .glassCard(radius = 26.dp)
      .snowCap(SnowSeason.active(), 26.dp, seed = tag.length, thickness = 7.dp)
      .clickable(onClick = onClick)
      .padding(vertical = 14.dp)
      .padding(start = if (buttonOnEnd) 8.dp else 52.dp, end = if (buttonOnEnd) 52.dp else 8.dp)
      .testTag(tag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center
  ) {
    Icon(painterResource(icon), null, tint = Midnight.light, modifier = Modifier.size(28.dp))
    Spacer(Modifier.height(6.dp))
    Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Midnight.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text("$label: ", fontSize = 12.sp, color = Midnight.text2, maxLines = 1)
      Text("$value", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Midnight.light, maxLines = 1)
      Icon(Icons.Filled.ChevronRight, null, tint = Midnight.text2, modifier = Modifier.size(14.dp))
    }
  }
}
