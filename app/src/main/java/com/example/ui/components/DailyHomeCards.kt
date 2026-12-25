package com.example.ui.components

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DayKey
import com.example.data.KissaStore
import com.example.data.UsageStats
import com.example.i18n.tx
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard
import com.example.widget.WidgetUpdater

/** Ana sayfadaki "Günün Kıssası" kartı: başlık ve merak cümlesi; dokununca okuma ekranı. */
@Composable
fun KissaCard(day: String, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
  val ctx = LocalContext.current
  val kissa = remember(day) { KissaStore.today(ctx, day) } ?: return
  Column(
    modifier.fillMaxWidth().padding(horizontal = 16.dp).glassCard(glow = true).clickable { onOpen(kissa.id) }.padding(18.dp).testTag("kissa_card"),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(painterResource(R.drawable.ic_quran_mushaf), contentDescription = null, tint = Midnight.light, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(8.dp))
      Text(tx("Günün Kıssası", "Story of the Day"), color = Midnight.light, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
    Text(kissa.text.title, color = Midnight.text, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
    Text(kissa.text.hook, color = Midnight.text2, fontSize = 15.sp, lineHeight = 21.sp)
    Text(
      if (KissaStore.isRead(ctx, kissa.id)) tx("Okundu. Yarın yenisi gelecek.", "Read. A new one comes tomorrow.") else tx("Oku (1 dakika)", "Read (1 minute)"),
      color = Midnight.light, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp)
    )
  }
}

/** İlk haftada tanıtılan özellikler. [day]: kartın çıkmaya başladığı gün (ilk gün 0). */
enum class WelcomeTip(val day: Int) { QIBLA(0), WIDGET(1), STORY(2), DHIKR(3), QURAN(4), TRACKING(5), CARDS(6), MERCY(7) }

/**
 * Bugün gösterilecek tek kart. Widget önerisi (widget eklenmemişse) ve ardından Rahmet Defteri tanıtımı, eski kullanıcılarda da kapatılana kadar durur;
 * ötekiler yalnız kendi gününde çıkar, birikmez.
 */
internal fun welcomeTip(dayNumber: Int, widgetPossible: Boolean, dismissed: (WelcomeTip) -> Boolean): WelcomeTip? {
  val lasting = setOf(WelcomeTip.WIDGET, WelcomeTip.MERCY)
  val own = WelcomeTip.entries.firstOrNull { it.day == dayNumber && it !in lasting }
  if (own != null && !dismissed(own)) return own
  WelcomeTip.WIDGET.takeIf { dayNumber >= it.day && widgetPossible && !dismissed(it) }?.let { return it }
  return WelcomeTip.MERCY.takeIf { dayNumber >= it.day && !dismissed(it) }
}

private fun widgetPossible(c: Context): Boolean = runCatching {
  Build.VERSION.SDK_INT >= 26 && AppWidgetManager.getInstance(c).isRequestPinAppWidgetSupported && !WidgetUpdater.anyInstalled(c)
}.getOrDefault(false)

@Composable
fun WelcomeTipCard(onOpen: (WelcomeTip) -> Unit, modifier: Modifier = Modifier) {
  val ctx = LocalContext.current
  var tick by remember { mutableIntStateOf(0) }
  val day = DayKey.today()
  val tip = remember(tick, day) { welcomeTip(UsageStats.dayNumber(ctx), widgetPossible(ctx)) { UsageStats.isDismissed(ctx, it.name) || (it == WelcomeTip.MERCY && com.example.data.MercyBook.all(ctx).isNotEmpty()) } } ?: return
  val (title, body, action) = when (tip) {
    WelcomeTip.QIBLA -> Triple(tx("Kıble ne tarafta?", "Which way is the qibla?"), tx("Telefonunu çevir, ok sana Kâbe'yi göstersin.", "Turn your phone and let the arrow show you the Kaaba."), tx("Göster", "Show"))
    WelcomeTip.WIDGET -> Triple(tx("Vakitler ana ekranında dursun", "Prayer times on your home screen"), tx("Uygulamayı açmadan sıradaki vakti ve kalan süreyi gör.", "See the next prayer and the time left without opening the app."), tx("Ekle", "Add"))
    WelcomeTip.STORY -> Triple(tx("Bugünün kıssasını okudun mu?", "Have you read today's story?"), tx("Her gün bir dakikalık yeni bir kıssa seni bekler.", "A new one-minute story is waiting for you every day."), tx("Oku", "Read"))
    WelcomeTip.DHIKR -> Triple(tx("Tesbihin yanında", "Your tasbih is with you"), tx("Zikirmatik sayar, kaldığın yeri unutmaz.", "The dhikr counter counts and remembers where you left off."), tx("Aç", "Open"))
    WelcomeTip.QURAN -> Triple(tx("Günde bir sayfa Kur'an", "One page of Quran a day"), tx("Kaldığın sayfa kaydedilir, yarın oradan devam edersin.", "Your page is saved, so you continue from there tomorrow."), tx("Başla", "Start"))
    WelcomeTip.TRACKING -> Triple(tx("Bugün kaç vakit kıldın?", "How many prayers today?"), tx("Kıldıklarını işaretle, haftanı tek bakışta gör.", "Mark the ones you prayed and see your week at a glance."), tx("İşaretle", "Mark"))
    WelcomeTip.CARDS -> Triple(tx("Cuman mübarek olsun de", "Send a Friday greeting"), tx("Hazır kartlardan birini seç, sevdiklerine gönder.", "Pick a ready-made card and send it to the people you love."), tx("Kartlar", "Cards"))
    WelcomeTip.MERCY -> Triple(tx("Kaybettiklerini unutma", "Remember those you have lost"), tx("Yakınlarını Rahmet Defteri'ne ekle, özel günlerde birlikte analım.", "Add them to the Book of Mercy and we will remember them together on special days."), tx("Ekle", "Add"))
  }
  Column(modifier.fillMaxWidth().padding(horizontal = 16.dp).glassCard(18.dp).padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 14.dp).testTag("welcome_tip")) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(title, color = Midnight.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
      IconButton(onClick = { UsageStats.dismiss(ctx, tip.name); tick++ }, modifier = Modifier.testTag("welcome_tip_close")) {
        Icon(Icons.Default.Close, contentDescription = tx("Kapat", "Close"), tint = Midnight.text2, modifier = Modifier.size(18.dp))
      }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(body, color = Midnight.text2, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
      Spacer(Modifier.width(10.dp))
      Button(
        onClick = { UsageStats.dismiss(ctx, tip.name); tick++; onOpen(tip) },
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Midnight.accent, contentColor = Color.White),
        modifier = Modifier.padding(end = 10.dp).testTag("welcome_tip_action")
      ) { Text(action, fontWeight = FontWeight.Bold) }
    }
  }
}
