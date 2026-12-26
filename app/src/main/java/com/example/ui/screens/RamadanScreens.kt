package com.example.ui.screens

import androidx.compose.foundation.background
import com.example.ui.components.AdBannerComponent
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppPreferences
import com.example.data.DailyLog
import com.example.data.DayKey
import com.example.data.DiyanetSource
import com.example.data.FarzVakit
import com.example.data.PrayerLog
import com.example.data.PrayerTimes
import com.example.data.RamadanCalendar
import com.example.data.RamadanDayScore
import com.example.data.SahurMenus
import com.example.data.SpiritualGoal
import com.example.data.SpiritualGoals
import com.example.data.SpiritualQuotes
import com.example.i18n.AppLanguage
import com.example.i18n.tx
import com.example.ui.components.MidnightSection
import com.example.ui.components.MidnightSubScreen
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard
import java.text.SimpleDateFormat
import java.util.Locale

private val Gold = Color(0xFFE5B869)
private fun loc() = if (AppLanguage.isEnglish) Locale.US else Locale.forLanguageTag("tr")
private fun fmt(key: String, pattern: String) = try { SimpleDateFormat(pattern, loc()).format(DayKey.parse(key).time) } catch (_: Exception) { key }

/** Ramazan'ın gün listesi (1..30, ilk orucu 1. gün). */
private fun daysOf(r: Pair<String, String>): List<Pair<Int, String>> {
  val out = mutableListOf<Pair<Int, String>>()
  var k = r.first; var n = 1
  while (k <= r.second && n <= 31) { out += n to k; k = DayKey.addDays(k, 1); n++ }
  return out
}

/** 30 günlük Ramazan takvimi: her gün ibadet ilerlemesi; geçmiş dönemler ve bir sonraki Ramazan görüntülenebilir. */
@Composable
fun RamadanCalendarScreen(onBack: () -> Unit, onOpenDay: (key: String, day: Int) -> Unit, initialStart: String? = null) {
  val ctx = LocalContext.current
  val v1 by PrayerLog.version.collectAsState(); val v2 by DailyLog.version.collectAsState(); val v3 by SpiritualGoals.version.collectAsState()
  @Suppress("UNUSED_EXPRESSION") (v1 + v2 + v3)
  val today = DayKey.today()
  val periods = remember { RamadanCalendar.periods(today) }
  val def = periods.indexOfFirst { today >= it.first && today <= it.second }.takeIf { it >= 0 } ?: (periods.size - 1).coerceAtLeast(0)
  var index by remember { mutableIntStateOf(periods.indexOfFirst { it.first == initialStart }.takeIf { it >= 0 } ?: def) }

  MidnightSubScreen(tx("Ramazan Takvimi", "Ramadan Calendar"), onBack) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag("ramadan_calendar"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      if (periods.isEmpty()) { Text(tx("Ramazan tarihleri bulunamadı.", "No Ramadan dates found."), color = Midnight.text); return@Column }
      val r = periods[index]
      val days = daysOf(r)
      // Başlık
      Row(Modifier.fillMaxWidth().glassCard(radius = 20.dp).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { index-- }, enabled = index > 0) {
          Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, tx("Önceki", "Previous"), tint = if (index > 0) Midnight.light else Midnight.text2.copy(alpha = 0.3f))
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
          Text(tx("Ramazan ${r.first.take(4)}", "Ramadan ${r.first.take(4)}"), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Midnight.text)
          Text("${fmt(r.first,"d MMMM yyyy")} – ${fmt(r.second,"d MMMM yyyy")}", fontSize = 12.sp, color = Midnight.text2)
        }
        IconButton(onClick = { index++ }, enabled = index < periods.size - 1) {
          Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tx("Sonraki", "Next"), tint = if (index < periods.size - 1) Midnight.light else Midnight.text2.copy(alpha = 0.3f))
        }
      }
      // Izgara (5 sütun)
      Column(Modifier.fillMaxWidth().glassCard(radius = 22.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        days.chunked(5).forEach { row ->
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (n, k) ->
              val future = k > today
              val score = RamadanDayScore(ctx, k)
              val kadir = n == 27
              val full = !future && score.fraction >= 0.999f
              val shape = RoundedCornerShape(14.dp)
              Column(
                Modifier.weight(1f).heightIn(min = 64.dp).clip(shape)
                  .then(
                    when {
                      future || score.isEmpty -> Modifier.background(Midnight.well)
                      full -> Modifier.background(Midnight.selectedBrush)
                      else -> Modifier.background(Midnight.accent.copy(alpha = 0.18f + 0.45f * score.fraction))
                    }
                  )
                  .border(if (k == today) 2.dp else 1.dp, if (k == today) Midnight.bright else if (kadir) Gold.copy(alpha = 0.8f) else Midnight.border.copy(alpha = 0.4f), shape)
                  .clickable { onOpenDay(k, n) }
                  .alpha(if (future) 0.55f else 1f)
                  .padding(vertical = 6.dp)
                  .testTag("ramadan_day_$n"),
                horizontalAlignment = Alignment.CenterHorizontally
              ) {
                val c = if (full) Color.White else Midnight.text
                Text("$n", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = c)
                Text(fmt(k, "d MMM"), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = c.copy(alpha = 0.8f))
                Text(
                  when { kadir -> tx("Kadir", "Qadr"); !future && !score.isEmpty -> com.example.i18n.percent(Math.round(score.fraction * 100)); else -> " " },
                  fontSize = 9.sp, fontWeight = FontWeight.Bold, color = c
                )
              }
            }
            repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
          }
        }
      }
      // Açıklama
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendBox(Modifier.background(Midnight.selectedBrush), tx("Tamamlandı", "Complete"))
        LegendBox(Modifier.background(Midnight.accent.copy(alpha = 0.4f)), tx("Kısmen", "Partial"))
        LegendBox(Modifier.background(Midnight.well), tx("Kayıt yok", "None"))
        LegendBox(Modifier.border(1.dp, Gold, RoundedCornerShape(3.dp)), tx("Kadir Gecesi", "Night of Qadr"))
      }
      // İstatistikler
      val past = days.filter { it.second <= today }
      val scores = past.map { RamadanDayScore(ctx, it.second) }
      val complete = scores.count { it.fraction >= 0.999f }
      val avg = if (scores.isEmpty()) 0f else scores.map { it.fraction }.average().toFloat()
      var best = 0; var run = 0
      scores.forEach { if (it.fraction >= 0.999f) { run++; best = maxOf(best, run) } else run = 0 }
      val overall = if (days.isEmpty()) 0f else scores.sumOf { it.fraction.toDouble() }.toFloat() / days.size
      Column(Modifier.fillMaxWidth().glassCard().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(tx("İSTATİSTİKLER", "STATISTICS"), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = Midnight.text2)
        val kpis = listOf(
          tx("Tamamlanan gün", "Complete days") to "$complete/${days.size}",
          tx("Ortalama günlük", "Daily average") to com.example.i18n.percent(Math.round(avg * 100)),
          tx("En uzun seri", "Longest streak") to tx("$best gün", "$best days"),
          tx("Genel ilerleme", "Overall") to com.example.i18n.percent(Math.round(overall * 100)),
          tx("Kılınan vakit", "Prayers") to "${scores.sumOf { it.namaz }}",
          tx("Okunan sayfa", "Pages read") to "${scores.sumOf { it.pages }}"
        )
        kpis.chunked(2).forEach { pair ->
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { (t, v) ->
              Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Midnight.well).padding(12.dp)) {
                Text(t, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text2)
                Text(v, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Midnight.light)
              }
            }
          }
        }
        Text(tx("Zikir toplamı: ${scores.sumOf { it.zikir }} • Bir gün; namaz, Kur'an, zikir ve kişisel hedeflerin hepsi tamamlanınca 'tamamlandı' sayılır.",
          "Dhikr total: ${scores.sumOf { it.zikir }} • A day counts as complete when prayers, Qur'an, dhikr and personal goals are all done."),
          fontSize = 12.sp, color = Midnight.text2)
      }
      AdBannerComponent()
    }
  }
}

@Composable
private fun LegendBox(fill: Modifier, label: String) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).then(fill))
    Spacer(Modifier.width(4.dp))
    Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text2)
  }
}

/** Ramazan gün detayı: imsak/iftar, namaz, Kur'an ve zikir, hedefler, menü, ayet-hadis-dua (kaynaklarıyla), not. */
@Composable
fun RamadanDayScreen(
  key: String, day: Int, prefs: AppPreferences, todayTimes: PrayerTimes?,
  onBack: () -> Unit, onOpenRecipe: (String) -> Unit, onOpenQuran: () -> Unit, onOpenZikirmatik: () -> Unit
) {
  val ctx = LocalContext.current
  val v1 by PrayerLog.version.collectAsState(); val v2 by DailyLog.version.collectAsState(); val v3 by SpiritualGoals.version.collectAsState()
  @Suppress("UNUSED_EXPRESSION") (v1 + v2 + v3)
  val todayKey = DayKey.today()
  val isToday = key == todayKey
  val future = key > todayKey
  // Vakitler: bugün için güncel, diğer günler yalnız önbellekteki Diyanet tablosundan (yoksa gösterilmez)
  val times: List<String>? = remember(key) {
    if (isToday && todayTimes != null) listOf(todayTimes.imsak, todayTimes.gunes, todayTimes.ogle, todayTimes.ikindi, todayTimes.aksam, todayTimes.yatsi)
    else DiyanetSource.cachedDay(ctx, prefs.country, prefs.province, prefs.district, SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(DayKey.parse(key).time))?.let { listOf(it.imsak, it.gunes, it.ogle, it.ikindi, it.aksam, it.yatsi) }
  }
  val entered = when {
    future -> emptySet()
    isToday -> todayTimes?.let { PrayerLog.enteredVakits(it).toSet() } ?: FarzVakit.entries.toSet()
    else -> FarzVakit.entries.toSet()
  }
  val prayed = PrayerLog.prayed(ctx, key)
  val item = remember(day) { SpiritualQuotes.getForDay(day) }
  val sahur = remember(day) { SahurMenus.forDay(day) }
  var note by remember(key) { mutableStateOf(SpiritualGoals.note(ctx, key)) }
  var editGoals by remember { mutableStateOf(false) }

  MidnightSubScreen(tx("$day. Gün", "Day $day"), onBack) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag("ramadan_day_screen"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Column(Modifier.fillMaxWidth().glassCard().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(tx("Ramazan'ın $day. günü", "Ramadan day $day"), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Midnight.text)
        Text(fmt(key, "d MMMM yyyy, EEEE") + if (day == 27) tx(" • Kadir Gecesi (önceki akşam)", " • Night of Qadr (previous evening)") else "",
          fontSize = 13.sp, color = Midnight.text2)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          TimeChip(tx("İmsak", "Imsak"), times?.get(0) ?: "—", Modifier.weight(1f))
          TimeChip(tx("İftar", "Iftar"), times?.get(4) ?: "—", Modifier.weight(1f))
        }
      }

      MidnightSection(tx("Namaz", "Prayers") + " ${prayed.size}/5") {
        FarzVakit.entries.forEach { v ->
          val can = v in entered
          CheckLine(v in prayed, v.title, enabled = can, trailing = times?.get(v.timeIndex) ?: "", tag = "rday_${v.name.lowercase()}") {
            PrayerLog.toggle(ctx, v, key); com.example.widget.WidgetUpdater.updateAll(ctx)
          }
        }
      }

      MidnightSection(tx("Kur'an ve Zikir", "Qur'an & Dhikr")) {
        ValueRow(Icons.AutoMirrored.Filled.MenuBook, tx("Okunan sayfa", "Pages read"), "${DailyLog.pages(ctx, key)}/${DailyLog.quranGoal(ctx)}")
        ValueRow(Icons.Filled.Autorenew, tx("Zikir", "Dhikr"), "${DailyLog.zikir(ctx, key)}/${DailyLog.zikirGoal(ctx)}")
        if (isToday) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 6.dp)) {
          Pill(tx("Okumaya devam", "Continue reading"), onOpenQuran)
          Pill(tx("Zikirmatik", "Dhikr counter"), onOpenZikirmatik)
        }
        Text(tx("Kur'an okuyucuda açılan sayfalar ve Zikirmatik sayıları buraya kendiliğinden işlenir.",
          "Pages opened in the Qur'an reader and Dhikr counter taps are counted here automatically."), fontSize = 11.sp, color = Midnight.text2,
          modifier = Modifier.padding(top = 6.dp))
      }

      MidnightSection(tx("Manevi Hedefler", "Spiritual Goals"), trailing = {
        Text(tx("Düzenle", "Edit"), Modifier.clickable { editGoals = true }.testTag("goals_edit"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Midnight.light)
      }) {
        val goals = SpiritualGoals.active(ctx)
        if (goals.isEmpty()) Text(tx("Etkin hedef yok. 'Düzenle' ile ekleyin.", "No active goals. Add with 'Edit'."), fontSize = 13.sp, color = Midnight.text2)
        goals.forEach { g ->
          val v = SpiritualGoals.progress(ctx, g.id, key)
          CheckLine(v >= g.target, g.title, enabled = !future, trailing = if (g.target > 1) "$v/${g.target}" else "", tag = "goal_${g.id}") {
            SpiritualGoals.step(ctx, g, key)
          }
        }
      }

      MidnightSection(tx("Günün Menüsü", "Menu of the Day")) {
        Text(tx("İFTAR", "IFTAR"), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = Midnight.light)
        Spacer(Modifier.height(6.dp))
        IftarMenuEditor(day, key, onOpenRecipe)
        Spacer(Modifier.height(10.dp))
        Text(tx("SAHUR", "SUHOOR"), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = Midnight.light)
        Text(listOf(sahur.warm.text, sahur.protein.text, sahur.grain.text, sahur.drink.text).filter { it.isNotBlank() }.joinToString(" • "),
          fontSize = 14.sp, color = Midnight.text)
      }

      MidnightSection(tx("Günün Ayeti, Hadisi ve Duası", "Verse, Hadith & Prayer of the Day")) {
        if (item.verseArabic.isNotBlank()) Text(item.verseArabic, Modifier.fillMaxWidth(), fontSize = 22.sp, textAlign = TextAlign.End,
          fontFamily = runCatching { FontFamily(androidx.compose.ui.text.font.Font(com.example.R.font.amiri_bold)) }.getOrDefault(FontFamily.Serif), color = Midnight.text)
        Label(tx("AYET", "VERSE"))
        Text(item.verseTurkish, fontSize = 14.sp, color = Midnight.text)
        if (item.verseSource.isNotBlank()) Source(item.verseSource)
        if (item.hadithTurkish.isNotBlank()) { Divider(); Label(tx("HADİS", "HADITH")); Text(item.hadithTurkish, fontSize = 14.sp, color = Midnight.text); if (item.hadithSource.isNotBlank()) Source(item.hadithSource) }
        if (item.prayerTurkish.isNotBlank()) { Divider(); Label(tx("DUA", "PRAYER")); Text(item.prayerTurkish, fontSize = 14.sp, color = Midnight.text); if (item.prayerSource.isNotBlank()) Source(item.prayerSource) }
      }

      MidnightSection(tx("Günün Notu", "Note of the Day")) {
        OutlinedTextField(
          value = note, onValueChange = { note = it; SpiritualGoals.setNote(ctx, key, it) },
          placeholder = { Text(tx("Bugün neler hissettiniz, neye şükrettiniz?", "How did you feel today, what are you grateful for?"), color = Midnight.text2) },
          modifier = Modifier.fillMaxWidth().testTag("ramadan_note"), minLines = 3, shape = RoundedCornerShape(12.dp), colors = midnightFieldColors()
        )
      }
      AdBannerComponent()
      Spacer(Modifier.height(8.dp))
    }
  }
  if (editGoals) GoalsEditorDialog { editGoals = false }
}

@Composable private fun Divider() { Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(1.dp).background(Midnight.border.copy(alpha = 0.6f))) }
@Composable private fun Source(s: String) { Text("— $s", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text2, modifier = Modifier.padding(top = 2.dp)) }

@Composable
private fun TimeChip(label: String, value: String, modifier: Modifier) {
  Row(modifier.clip(RoundedCornerShape(14.dp)).background(Midnight.well).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text2)
    Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Midnight.text)
  }
}

@Composable
private fun Label(s: String) { Text(s, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = Midnight.light, modifier = Modifier.padding(bottom = 4.dp)) }

@Composable
private fun ValueRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String) {
  Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(icon, null, tint = Midnight.light, modifier = Modifier.size(20.dp))
    Spacer(Modifier.width(10.dp))
    Text(title, Modifier.weight(1f), fontSize = 15.sp, color = Midnight.text)
    Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Midnight.text)
  }
}

@Composable
private fun Pill(text: String, onClick: () -> Unit) {
  Text(text, Modifier.clip(CircleShape).background(Midnight.selectedBrush).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
    fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
}

/** Hedef düzenleyici: aç/kapat, sil, yeni hedef ekle. Ayrıca günlük Kur'an sayfa ve zikir hedefi. */
@Composable
fun GoalsEditorDialog(onDismiss: () -> Unit) {
  val ctx = LocalContext.current
  val goals = remember { mutableStateListOf<SpiritualGoal>().apply { addAll(SpiritualGoals.all(ctx)) } }
  var newTitle by remember { mutableStateOf("") }
  var newTarget by remember { mutableIntStateOf(1) }
  var quranGoal by remember { mutableIntStateOf(DailyLog.quranGoal(ctx)) }
  var zikirGoal by remember { mutableIntStateOf(DailyLog.zikirGoal(ctx)) }
  AlertDialog(
    onDismissRequest = onDismiss, containerColor = Midnight.card,
    title = { Text(tx("Manevi Hedefler", "Spiritual Goals"), fontWeight = FontWeight.Bold, color = Midnight.text) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        goals.forEachIndexed { i, g ->
          Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text(g.title, fontSize = 15.sp, color = Midnight.text)
              Text(if (g.target > 1) tx("Günde ${g.target} kez", "${g.target} times a day") else tx("Günde bir kez", "Once a day"), fontSize = 11.sp, color = Midnight.text2)
            }
            Switch(checked = g.active, onCheckedChange = { goals[i] = g.copy(active = it) },
              colors = SwitchDefaults.colors(checkedTrackColor = Midnight.accent, checkedThumbColor = Color.White))
            IconButton(onClick = { goals.removeAt(i) }) { Icon(Icons.Filled.Delete, tx("Sil", "Delete"), tint = Midnight.text2) }
          }
        }
        Text(tx("Yeni hedef", "New goal"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Midnight.text2, modifier = Modifier.padding(top = 8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(newTitle, { newTitle = it }, Modifier.weight(1f).testTag("goal_new_title"), singleLine = true, colors = midnightFieldColors(),
            placeholder = { Text(tx("Ör. İftara misafir davet et", "e.g. Invite a guest"), color = Midnight.text2, fontSize = 13.sp) })
        }
        Counter(tx("Günlük adet", "Daily count"), newTarget, 1, 100) { newTarget = it }
        TextButton(
          onClick = {
            val t = newTitle.trim()
            if (t.isNotEmpty()) {
              goals.add(SpiritualGoal("custom_" + java.util.UUID.randomUUID().toString().take(8), t, "", newTarget, true))
              newTitle = ""; newTarget = 1
            }
          },
          enabled = newTitle.isNotBlank()
        ) { Text(tx("Ekle", "Add"), color = Midnight.light) }
        Text(tx("Günlük hedefler", "Daily targets"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Midnight.text2, modifier = Modifier.padding(top = 4.dp))
        Counter(tx("Kur'an sayfa", "Qur'an pages"), quranGoal, 1, 604) { quranGoal = it }
        Counter(tx("Zikir", "Dhikr"), zikirGoal, 1, 10000, step = 33) { zikirGoal = it }
      }
    },
    confirmButton = {
      TextButton(onClick = { SpiritualGoals.save(ctx, goals.toList()); DailyLog.setGoals(ctx, quranGoal, zikirGoal); onDismiss() }) {
        Text(tx("Kaydet", "Save"), color = Midnight.light, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(tx("Vazgeç", "Cancel"), color = Midnight.text2) } }
  )
}

@Composable
private fun Counter(label: String, value: Int, min: Int, max: Int, step: Int = 1, onChange: (Int) -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
    Text(label, Modifier.weight(1f), fontSize = 14.sp, color = Midnight.text)
    TextButton(onClick = { onChange((value - step).coerceAtLeast(min)) }, enabled = value > min) { Text("−", fontSize = 18.sp, color = Midnight.light) }
    Text("$value", Modifier.width(48.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, color = Midnight.text)
    TextButton(onClick = { onChange((value + step).coerceAtMost(max)) }, enabled = value < max) { Text("+", fontSize = 18.sp, color = Midnight.light) }
  }
}
