package com.example.ui.screens

import com.example.i18n.t
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompassCalibration
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.ui.unit.sp
import com.example.data.AppPreferences
import com.example.data.CountdownResult
import com.example.data.FestivalCalendar
import com.example.data.HolidayCountdownInfo
import com.example.data.PrayerTimes
import com.example.data.RamadanMenu
import com.example.data.SpiritualItem
import com.example.ui.components.AdBannerComponent
import com.example.ui.components.DailySpiritualCard
import com.example.ui.components.FestiveGarland
import com.example.ui.components.FestiveGreetingCard
import com.example.ui.components.HolidayCountdownCard
import com.example.ui.components.IftarMenuCard
import com.example.ui.components.PrayerTimesCard
import com.example.ui.components.HomeHeader
import com.example.ui.components.HomeHeroBackdrop
import com.example.ui.components.HomeQuickActionsRow
import com.example.ui.components.PrayerHeroCard
import com.example.ui.components.PrivacyFooter

@Composable
fun HomeScreen(
  prefs: AppPreferences,
  prayerTimes: PrayerTimes,
  /** Saniyede bir değişir; yalnız okunduğu kart yeniden çizilsin diye lambda. */
  countdown: () -> CountdownResult,
  holidayInfo: HolidayCountdownInfo,
  menu: RamadanMenu,
  spiritualItem: SpiritualItem,
  onOpenLocationDialog: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAllMenus: () -> Unit,
  onOpenQibla: () -> Unit,
  onOpenMosques: () -> Unit,
  onOpenZikirmatik: () -> Unit = {},
  onOpenKaza: () -> Unit = {},
  onOpenWizard: () -> Unit = {},
  onOpenTracking: () -> Unit = {},
  onOpenGreetingCards: () -> Unit = {},
  zikirRefreshKey: Any? = null,
  onOpenStory: (String) -> Unit = {},
  onOpenMercy: () -> Unit = {},
  onPrayed: () -> Unit = {},
  onOpenTip: (com.example.ui.components.WelcomeTip) -> Unit = {},
  onFireCannon: () -> Unit,
  modifier: Modifier = Modifier
) {
  val greetingName = if (prefs.userName.isNotBlank()) prefs.userName else t("Değerli Kardeşimiz")

  // Bayram süslemesi ve mahya (her saniyelik yeniden çizimde ucuz: yıllık takvim önbellekte)
  val festival = FestivalCalendar.today(prefs)
  val showIftarMenu = remember {
    com.example.data.RamadanCalendar.dayOfRamadan() != null ||
      prefs.getFastingDates().contains(com.example.data.RamadanCalendar.dateKey(java.util.Calendar.getInstance()))
  }
  val ramadanDay = remember { com.example.data.RamadanCalendar.dayOfRamadan() }

  val listState = androidx.compose.foundation.lazy.rememberLazyListState()
  // Kar taneleri Günün Manevi İklimi (ayet/hadis/dua) kartının üstüne yağmasın
  val spiritualRect = remember { androidx.compose.runtime.mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
  val homeOrigin = remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
  Box(modifier.fillMaxSize().onGloballyPositioned { homeOrigin.value = it.positionInRoot() }) {
  // Görsel içerikle birlikte kayar (iOS ScrollView.background gibi)
  val ctx = androidx.compose.ui.platform.LocalContext.current
  var weather by remember { mutableStateOf(com.example.data.WeatherRepository.cached(ctx)) }
  LaunchedEffect(prefs.province, prefs.latitude, prefs.longitude, prefs.useCoordinates) {
    val coords = if (prefs.useCoordinates && prefs.latitude != 0.0) prefs.latitude to prefs.longitude
      else com.example.util.PrayerCalc.provinceCoords[prefs.province]
    if (coords != null) com.example.data.WeatherRepository.current(ctx, coords.first, coords.second)?.let { weather = it }
  }
  // Selamlama ve görsel dakikada bir güncellenir (vakit geçişinde değişsin)
  var nowMin by remember { mutableStateOf(com.example.ui.components.nowMinutesOfDay()) }
  LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); nowMin = com.example.ui.components.nowMinutesOfDay() } }
  HomeHeroBackdrop(prayerTimes = prayerTimes, weather = weather, nowMinutes = nowMin, modifier = Modifier.graphicsLayer {
    if (listState.firstVisibleItemIndex > 1) alpha = 0f
    else translationY = -(if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat() else size.height)
  })
  LazyColumn(
    state = listState,
    modifier = Modifier
      .fillMaxSize()
      .testTag("home_screen"),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    // Ramazan'da fanuslar, bayramda bayram renkli fanuslar (iOS ile aynı)
    if (ramadanDay != null) {
      item { com.example.ui.components.RamadanLanternGarland() }
    } else if (festival != null) {
      item { FestiveGarland(festival = festival) }
    }

    item {
      HomeHeader(
        location = "${prefs.province} / ${prefs.district}",
        userName = prefs.userName,
        onOpenLocation = onOpenLocationDialog,
        onOpenWizard = onOpenWizard,
        onOpenSettings = onOpenSettings,
        weather = weather,
        prayerTimes = prayerTimes,
        nowMinutes = nowMin
      )
    }

    if (ramadanDay != null) {
      item {
        Column {
          com.example.ui.components.RamadanDayBadge(ramadanDay, modifier = Modifier.padding(start = 16.dp, top = 2.dp))
          com.example.ui.components.RamadanMahyaBar(ramadanDay)
        }
      }
    }

    if (festival != null) {
      item { FestiveGreetingCard(festival = festival, name = greetingName) }
    }

    // Bugün halkası (kılınan vakitler + seri) ve geri sayım tek kartta
    item {
      PrayerHeroCard(
        prayerTimes = prayerTimes,
        countdown = countdown(),
        ramadanWatermark = ramadanDay != null,
        onOpenTracking = onOpenTracking,
        onFireCannon = onFireCannon,
        onPrayed = onPrayed
      )
    }

    item { com.example.ui.components.MercyCard(prefs, onOpen = onOpenMercy) }

    item { com.example.ui.components.NotificationStatusCard(prefs) }

    item { com.example.ui.components.WelcomeTipCard(onOpen = onOpenTip) }

    item { com.example.ui.components.CompanionSuggestionCard(prefs) }

    // Kaza Namazı • (ortada büyük "Kıldım") • Zikirmatik
    item {
      HomeQuickActionsRow(
        prayerTimes = prayerTimes,
        tick = countdown().totalSecondsRemaining / 60,
        refreshKey = zikirRefreshKey,
        onOpenKaza = onOpenKaza,
        onOpenZikirmatik = onOpenZikirmatik,
        onOpenQibla = onOpenQibla,
        qiblaAngle = remember(prefs.province, prefs.latitude, prefs.longitude, prefs.useCoordinates) {
          val c = if (prefs.useCoordinates && prefs.latitude != 0.0) prefs.latitude to prefs.longitude
            else com.example.util.PrayerCalc.provinceCoords[prefs.province]
          c?.let { com.example.qibla.QiblaCalculator.diyanetPublishedAngle(it.first, it.second) }
        }
      )
    }

    if (showIftarMenu) item {
      com.example.ui.components.FastingProgressCard(prayerTimes = prayerTimes, tick = countdown().totalSecondsRemaining / 60)
    }

    item { PrayerTimesCard(prayerTimes = prayerTimes) }

    // Her gün yeni bir kıssa: vakte bakıp çıkmak yerine bir dakika daha kalmak için
    item { com.example.ui.components.KissaCard(day = com.example.data.DayKey.today(), onOpen = onOpenStory) }

    // Oruçluysa (Ramazan ya da Takip'te "Bugün oruçluyum") iftar menüsü önerisi vakitlerin hemen altında
    if (showIftarMenu) item {
      IftarMenuCard(
        menu = menu,
        ramadanDay = com.example.data.RamadanCalendar.dayOfRamadan(),
        onViewAllMenus = onOpenAllMenus
      )
    }

    item {
      Box(Modifier.onGloballyPositioned { c -> spiritualRect.value = c.boundsInRoot() }) { DailySpiritualCard(item = spiritualItem) }
    }

    item { HolidayCountdownCard(info = holidayInfo) }


    item { AdBannerComponent() }

    item { PrivacyFooter() }

    item { Spacer(Modifier.height(4.dp)) }
  }
    // Ocak'ta kar yağışı (dokunmayı engellemez)
  if (com.example.ui.components.SnowSeason.active()) com.example.ui.components.SnowfallOverlay(exclude = { spiritualRect.value?.translate(-homeOrigin.value) })
  }
}
