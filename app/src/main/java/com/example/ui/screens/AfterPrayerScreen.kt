package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppPreferences
import com.example.data.DailyLog
import com.example.data.QuranText
import com.example.data.SpiritualQuotes
import com.example.i18n.AppLanguage
import com.example.i18n.tx
import com.example.ui.components.MidnightSubScreen
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard

/** [target] 0: okunur ve "Devam" denir; aksi halde o kadar kez dokunulur. */
internal data class AfterPrayerStep(val title: String, val arabic: String, val reading: String, val meaning: String, val target: Int = 0)

/** Farz namazın ardından okunanlar, yaygın sırasıyla. */
internal fun afterPrayerSteps(): List<AfterPrayerStep> {
  val kursi = QuranText.surah(2).firstOrNull { it.ayah == 255 }
  return listOfNotNull(
    AfterPrayerStep(tx("İstiğfar", "Seeking forgiveness"), "أَسْتَغْفِرُ اللّٰهَ", tx("Estağfirullâh", "Astaghfirullah"), tx("Allah'tan bağışlanma dilerim.", "I seek God's forgiveness."), 3),
    AfterPrayerStep(tx("Selâm duası", "The prayer of peace"), "اَللّٰهُمَّ أَنْتَ السَّلَامُ وَمِنْكَ السَّلَامُ، تَبَارَكْتَ يَا ذَا الْجَلَالِ وَالْإِكْرَامِ",
      tx("Allâhümme entes-selâmü ve minkes-selâm, tebârekte yâ zel-celâli vel-ikrâm.", "Allahumma antas-salam wa minkas-salam, tabarakta ya dhal-jalali wal-ikram."),
      tx("Allah'ım! Sen Selâm'sın, esenlik Sendendir. Ey yücelik ve ikram sahibi, Sen yücesin.", "O God, You are Peace and peace comes from You. Blessed are You, Lord of majesty and honour.")),
    kursi?.let { AfterPrayerStep(tx("Âyetü'l-Kürsî", "Ayat al-Kursi"), it.arabic, if (AppLanguage.isEnglish) it.english else it.pronunciation,
      tx("Allah, O'ndan başka ilah olmayandır; diridir, her şeyi ayakta tutandır. O'nu ne uyuklama tutar ne uyku. Göklerde ve yerde ne varsa O'nundur. İzni olmadan O'nun katında kim şefaat edebilir? Kullarının önündekini de ardındakini de bilir; onlar ise O'nun ilminden, O'nun dilediğinden başkasını kavrayamazlar. Kürsüsü gökleri ve yeri kuşatmıştır; onları korumak O'na ağır gelmez. O yücedir, büyüktür. (Bakara 2:255)",
        "God: there is no god but Him, the Living, the Sustainer of all. Neither drowsiness nor sleep overtakes Him. To Him belongs all that is in the heavens and on earth. Who can intercede with Him except by His leave? He knows what is before them and what is behind them, while they grasp nothing of His knowledge except what He wills. His Throne extends over the heavens and the earth, and preserving them does not weary Him. He is the Most High, the Supreme. (Quran 2:255)")) },
    AfterPrayerStep(tx("Tesbih", "Glorifying God"), "سُبْحَانَ اللّٰهِ", tx("Sübhânallâh", "SubhanAllah"), tx("Allah her eksiklikten uzaktır.", "Glory be to God."), 33),
    AfterPrayerStep(tx("Hamd", "Praising God"), "اَلْحَمْدُ لِلّٰهِ", tx("Elhamdülillâh", "Alhamdulillah"), tx("Hamd Allah'a aittir.", "Praise be to God."), 33),
    AfterPrayerStep(tx("Tekbir", "Magnifying God"), "اَللّٰهُ أَكْبَرُ", tx("Allâhü ekber", "Allahu akbar"), tx("Allah en büyüktür.", "God is the greatest."), 33),
    AfterPrayerStep(tx("Tevhid", "The oneness of God"), "لَا إِلٰهَ إِلَّا اللّٰهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ",
      tx("Lâ ilâhe illallâhü vahdehû lâ şerîke leh, lehül-mülkü ve lehül-hamdü ve hüve alâ külli şey'in kadîr.", "La ilaha illallahu wahdahu la sharika lah, lahul-mulku wa lahul-hamdu wa huwa 'ala kulli shay'in qadir."),
      tx("Allah'tan başka ilah yoktur; O tektir, ortağı yoktur. Mülk O'nundur, hamd O'nadır ve O her şeye kadirdir.", "There is no god but God alone, without partner. His is the dominion and His is the praise, and He has power over all things.")),
    AfterPrayerStep(tx("Dua", "Supplication"), "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ",
      tx("Rabbenâ âtinâ fid-dünyâ haseneten ve fil-âhirati haseneten ve kınâ azâben-nâr.", "Rabbana atina fid-dunya hasanatan wa fil-akhirati hasanatan wa qina 'adhaban-nar."),
      tx("Rabbimiz! Bize dünyada da iyilik ver, ahirette de iyilik ver ve bizi ateş azabından koru. Şimdi kendi duanı da et.", "Our Lord, give us good in this world and good in the Hereafter, and protect us from the punishment of the Fire. Now add your own prayer."))
  )
}

/** Namazdan Sonra: istiğfardan duaya kısa tesbihat; sonunda günün ayeti. Reklam gösterilmez. */
@Composable
fun AfterPrayerScreen(prefs: AppPreferences, onBack: () -> Unit, /* yalnız mağaza görseli için */ startStep: Int = 0, startCount: Int = 0) {
  BackHandler { onBack() }
  val ctx = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val steps = remember { afterPrayerSteps() }
  var index by rememberSaveable { mutableIntStateOf(startStep) }
  var count by rememberSaveable { mutableIntStateOf(startCount) }
  var auto by remember { mutableStateOf(prefs.afterPrayerAuto) }
  fun next() { index++; count = 0 }

  MidnightSubScreen(tx("Namazdan Sonra", "After Prayer"), onBack = onBack) {
    Column(Modifier.fillMaxSize().testTag("after_prayer_screen")) {
      LinearProgressIndicator(progress = { index / steps.size.toFloat() }, color = Midnight.light, trackColor = Midnight.well, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp))
      val step = steps.getOrNull(index)
      Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        if (step != null) {
          Text(step.title, color = Midnight.light, fontSize = 15.sp, fontWeight = FontWeight.Bold)
          val size = if (step.arabic.length > 160) 22 else if (step.arabic.length > 40) 28 else 42
          Text(step.arabic, color = Midnight.text, fontSize = size.sp, lineHeight = (size + 22).sp, textAlign = TextAlign.Center)
          Text(step.reading, color = Midnight.text, fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
          Text(step.meaning, color = Midnight.text2, fontSize = 14.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
        } else {
          val today = remember { SpiritualQuotes.forToday() }
          Text(tx("Allah kabul etsin", "May God accept it"), color = Midnight.text, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.testTag("after_prayer_done"))
          Column(Modifier.fillMaxWidth().glassCard(glow = true).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tx("Günün ayeti", "Verse of the day"), color = Midnight.light, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(today.verseTurkish, color = Midnight.text, fontSize = 17.sp, lineHeight = 26.sp)
            Text(today.verseSource, color = Midnight.text2, fontSize = 13.sp)
          }
          Row(Modifier.fillMaxWidth().glassCard(16.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tx("\"Kıldım\" deyince bu ekran açılsın", "Open this screen when I mark a prayer"), color = Midnight.text, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f).padding(end = 10.dp))
            Switch(checked = auto, onCheckedChange = { auto = it; prefs.afterPrayerAuto = it }, modifier = Modifier.testTag("after_prayer_auto"))
          }
        }
      }
      Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (step != null && step.target > 0) {
          Box(
            Modifier.size(132.dp).clip(CircleShape).background(Midnight.selectedBrush)
              .clickable {
                count++
                DailyLog.addZikir(ctx)
                if (count >= step.target) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); next() }
                else haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
              .semantics(mergeDescendants = true) { contentDescription = "${step.reading}, $count / ${step.target}" }.testTag("after_prayer_count"),
            contentAlignment = Alignment.Center
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text("$count", color = Color.White, fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold)
              Text("/ ${step.target}", color = Color.White, fontSize = 14.sp)
            }
          }
          TextButton(onClick = { next() }, modifier = Modifier.testTag("after_prayer_skip")) { Text(tx("Geç", "Skip"), color = Midnight.light, fontSize = 15.sp) }
        } else {
          Button(
            onClick = { if (step == null) onBack() else next() }, shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Midnight.accent, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("after_prayer_next")
          ) { Text(if (step == null) tx("Bitir", "Finish") else tx("Devam", "Continue"), fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        }
      }
    }
  }
}
