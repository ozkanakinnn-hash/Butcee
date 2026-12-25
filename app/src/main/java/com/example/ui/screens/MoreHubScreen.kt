package com.example.ui.screens

import com.example.i18n.t
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppPreferences
import com.example.ui.components.AdBannerComponent
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard

@Suppress("UNUSED_PARAMETER")
@Composable
fun MoreHubScreen(
  prefs: AppPreferences,
  onOpenQuran: () -> Unit,
  isRamadan: Boolean = false,
  onOpenFastingGuide: () -> Unit = {},
  onOpenGreetingCards: () -> Unit = {},
  onOpenHatim: () -> Unit = {},
  onOpenKaza: () -> Unit = {},
  onOpenKandil: () -> Unit = {},
  onOpenWizard: () -> Unit = {},
  onOpenPremium: () -> Unit = {},
  onAddWidget: () -> Unit = {},
  onOpenQibla: () -> Unit,
  onOpenMosques: () -> Unit,
  onOpenFastingTracker: () -> Unit,
  onOpenNotes: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenZikirmatik: () -> Unit = {},
  onOpenEsma: () -> Unit = {},
  onOpenCalculators: () -> Unit = {},
  onOpenImsakiye: () -> Unit = {},
  onOpenBackup: () -> Unit = {},
  onOpenCalendar: () -> Unit = {},
  onOpenSpiritual: () -> Unit = {},
  onOpenRamadanCalendar: () -> Unit = {},
  onOpenRecipes: () -> Unit = {},
  onOpenNames: () -> Unit = {},
  onOpenQuranAudio: () -> Unit = {},
  onOpenKabeLive: () -> Unit = {},
  onOpenStory: () -> Unit = {},
  onOpenMercy: () -> Unit = {},
  onOpenAfterPrayer: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val isPremium by com.example.billing.PremiumManager.isPremium.collectAsState()
  // Kur'an ve Hatim "Kur'an" sekmesinde; Ayarlar, Bildirim Sihirbazı ve Widget ekleme Ayarlar'da.
  // Ramazan'da Ramazan bölümü en üste çıkar.
  val ramadan = HubSection(
    t("Ramazan"), listOf(
      HubItem(t("Ramazan Takvimi"), t("30 gün, iftar & sahur"), R.drawable.ic_hub_ramadan, onOpenRamadanCalendar, "ramazan_takvimi"),
      HubItem(t("Ramazan Rehberi"), t("Oruç, iftar ve sahur"), R.drawable.ic_hub_guide, onOpenFastingGuide, "ramazan_rehberi"),
      HubItem(t("İmsakiye"), t("Aylık vakit çizelgesi"), R.drawable.ic_hub_imsakiye, onOpenImsakiye, "imsakiye"),
      HubItem(t("Oruç Takibi"), t("Tutulan ve kaza oruçlar"), R.drawable.ic_hub_fasting, onOpenFastingTracker, "oruc_takibi"),
      HubItem(t("Tarifler"), t("İftar menüleri ve tarifler"), R.drawable.ic_hub_food, onOpenRecipes, "tarifler")
    )
  )
  val sections = buildList {
    add(HubSection(t("İbadet"), listOf(
      HubItem(t("Kıble Bulucu"), t("Pusula ile Kâbe yönü"), R.drawable.ic_hub_qibla, onOpenQibla, "kible"),
      HubItem(t("Ayet & Dua"), t("Günün ayeti, hadisi ve duası"), R.drawable.ic_quran_mushaf, onOpenSpiritual, "ayet_dua"),
      HubItem(com.example.i18n.tx("Kıssalar", "Stories"), com.example.i18n.tx("Her gün bir dakikalık kıssa", "A one-minute story every day"), R.drawable.ic_hub_notes, onOpenStory, "kissalar"),
      HubItem(t("Kur'an Dinle"), t("Hatim tilaveti, uygulama içinde"), R.drawable.ic_hub_quran, onOpenQuranAudio, "kuran_dinle"),
      HubItem(t("Kâbe Canlı"), t("Mekke'den canlı yayın"), R.drawable.ic_hub_kaaba, onOpenKabeLive, "kabe_canli"),
      HubItem(t("Zikirmatik"), t("Serbest • 33 • 99"), R.drawable.ic_hub_tasbih, onOpenZikirmatik, "zikirmatik"),
      HubItem(com.example.i18n.tx("Namazdan Sonra", "After Prayer"), com.example.i18n.tx("Tesbihat ve kısa dua", "Tasbihat and a short prayer"), R.drawable.ic_hub_tasbih, onOpenAfterPrayer, "namazdan_sonra"),
      HubItem(com.example.i18n.tx("Rahmet Defteri", "Book of Mercy"), com.example.i18n.tx("Vefat eden yakınlarını an", "Remember those you have lost"), R.drawable.ic_hub_kandil, onOpenMercy, "rahmet_defteri"),
      HubItem(t("Kaza Namazı"), t("Borcu hesapla, kıldıkça işaretle"), R.drawable.ic_hub_kaza, onOpenKaza, "kaza"),
      HubItem(t("Esmaü'l-Hüsna"), t("Allah'ın 99 ismi"), R.drawable.ic_hub_esma, onOpenEsma, "esma"),
      HubItem(t("Manevi Notlar"), t("Dua, niyet ve notlarınız"), R.drawable.ic_hub_notes, onOpenNotes, "notlar")
    )))
    if (isRamadan) add(0, ramadan)
    add(HubSection(t("Dini Günler"), listOf(
      HubItem(t("Takvim"), t("Dini günler ve kandiller"), R.drawable.ic_hub_calendar, onOpenCalendar, "takvim"),
      HubItem(t("Kandil Duaları"), t("Mübarek gecelerin duaları"), R.drawable.ic_hub_kandil, onOpenKandil, "kandil"),
      HubItem(t("Özel Gün Kartları"), t("Kandil ve bayram tebrikleri"), R.drawable.ic_hub_card, onOpenGreetingCards, "kartlar"),
      HubItem(t("İsim Önerileri"), t("Anlamı güzel isimler"), R.drawable.ic_hub_name, onOpenNames, "isimler")
    )))
    // Ramazan dışında tek satıra toplanır, dokununca açılır
    if (!isRamadan) add(ramadan.copy(collapsible = true))
    add(HubSection(t("Araçlar"), listOf(
      HubItem(t("Yakındaki Camiler"), t("Harita ve yol tarifi"), R.drawable.ic_hub_mosque, onOpenMosques, "camiler"),
      HubItem(t("Fitre & Zekât"), t("Hesaplayıcılar"), R.drawable.ic_hub_calc, onOpenCalculators, "hesap"),
      HubItem(t("Yedekle & Geri Yükle"), t("Verilerinizi taşıyın"), R.drawable.ic_hub_backup, onOpenBackup, "yedek")
    )))
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("more_hub_screen"),
    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)
  ) {
    item {
      Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(t("Dahası"), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Midnight.text, modifier = Modifier.weight(1f))
        androidx.compose.material3.IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("hub_settings")) {
          Icon(Icons.Default.Settings, contentDescription = t("Ayarlar"), tint = Midnight.light)
        }
      }
    }

    sections.forEach { sec ->
      item(key = sec.title) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
          Text(
            sec.title.uppercase(java.util.Locale.forLanguageTag("tr")), fontSize = 12.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp, color = Midnight.light, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
          )
          var open by androidx.compose.runtime.saveable.rememberSaveable(sec.title) { androidx.compose.runtime.mutableStateOf(!sec.collapsible) }
          Column(Modifier.fillMaxWidth().glassCard(radius = 20.dp).animateContentSize()) {
            if (sec.collapsible) {
              HubRow(HubItem(t("Ramazan Bölümü"), t("Takvim, rehber, imsakiye, oruç takibi, tarifler"), R.drawable.ic_hub_ramadan,
                { open = !open }, "ramazan_bolumu"), chevronDown = !open, chevronUp = open)
              if (open) Box(Modifier.padding(start = 66.dp).fillMaxWidth().height(1.dp).background(Midnight.border.copy(alpha = 0.45f)))
            }
            if (open) sec.items.forEachIndexed { i, it ->
              HubRow(it)
              if (i < sec.items.lastIndex) Box(Modifier.padding(start = 66.dp).fillMaxWidth().height(1.dp).background(Midnight.border.copy(alpha = 0.45f)))
            }
          }
        }
      }
    }

    item { AdBannerComponent() }

    if (!isPremium) item {
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
          .glassCard(glow = true).clickable { onOpenPremium() }.padding(16.dp).testTag("hub_premium"),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(Icons.Default.AutoAwesome, null, tint = Color(0xFFF3D58A), modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
          Text(t("Reklamsız Premium'a geç"), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Midnight.text)
          Text(t("Reklamları kaldır, uygulamaya destek ol"), fontSize = 12.sp, color = Midnight.text2)
        }
        Icon(Icons.Default.ChevronRight, null, tint = Midnight.light)
      }
    }
  }
}

private data class HubItem(val title: String, val subtitle: String, val icon: Int, val onClick: () -> Unit, val tag: String)
private data class HubSection(val title: String, val items: List<HubItem>, val collapsible: Boolean = false)

@Composable
private fun HubRow(it: HubItem, chevronDown: Boolean = false, chevronUp: Boolean = false) {
  Row(
    Modifier.fillMaxWidth().clickable(onClick = it.onClick).padding(horizontal = 14.dp, vertical = 12.dp)
      .testTag("hub_card_${it.tag}"),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(
      Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Midnight.well)
        .border(1.dp, Midnight.border.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
      contentAlignment = Alignment.Center
    ) { Icon(painterResource(it.icon), null, tint = Midnight.light, modifier = Modifier.size(22.dp)) }
    Spacer(Modifier.width(14.dp))
    Column(Modifier.weight(1f)) {
      Text(it.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text, maxLines = 1)
      Text(it.subtitle, fontSize = 12.sp, color = Midnight.text2, maxLines = 1)
    }
    Icon(when { chevronDown -> Icons.Default.KeyboardArrowDown; chevronUp -> Icons.Default.KeyboardArrowUp; else -> Icons.Default.ChevronRight },
      null, tint = Midnight.text2, modifier = Modifier.size(20.dp))
  }
}
