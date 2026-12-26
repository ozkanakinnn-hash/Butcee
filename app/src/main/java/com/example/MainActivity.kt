package com.example

import com.example.i18n.t
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.withResumed
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.layout.navigationBars
import com.example.ui.theme.glassCard
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.reminder.ReminderScheduler
import com.example.data.AppPreferences
import com.example.data.AppColorTheme
import com.example.data.PrayerLog
import com.example.data.AppThemeMode
import com.example.data.CountdownResult
import com.example.data.HolidayCountdownCalculator
import com.example.data.HolidayCountdownInfo
import com.example.data.PrayerRepository
import com.example.data.PrayerTimeUtils
import com.example.data.PrayerTimes
import com.example.data.RamadanCalendar
import com.example.data.RamadanMenus
import com.example.data.SpiritualQuotes
import com.example.ui.components.CannonConfettiAnimation
import com.example.ui.dialogs.LocationSelectorDialog
import com.example.ui.dialogs.SettingsDialog
import com.example.ui.screens.FastingCalendarScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MenusScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SpiritualScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.NotificationHelper
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.MoreHoriz
import com.example.data.SurahInfo
import com.example.ui.screens.FastingTrackerScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.NearbyMosquesScreen
import com.example.qibla.QiblaFinderScreen
import com.example.ui.screens.QuranScreen
import com.example.ui.screens.SpiritualNotesScreen
import com.example.ui.screens.SurahDetailScreen

sealed class ActiveSubScreen {
  data object Qibla : ActiveSubScreen()
  data object Mosques : ActiveSubScreen()
  data object FastingTracker : ActiveSubScreen()
  data class QuranList(val tab: Int = 0) : ActiveSubScreen()
  /** Sayfa sayfa Kur'an okuyucu (1-604). */
  /** [back]: okuyucudan geri dönülecek ekran (yoksa sekme ya da sure listesi). */
  data class QuranReader(val page: Int, val fromTab: Boolean = false, val back: ActiveSubScreen? = null) : ActiveSubScreen()
  data class SurahDetail(val surah: SurahInfo, val fromTab: Boolean = false) : ActiveSubScreen()
  data object FastingGuide : ActiveSubScreen()
  data object GreetingCards : ActiveSubScreen()
  data object KazaNamazi : ActiveSubScreen()
  data object KandilDualari : ActiveSubScreen()
  data object NotificationWizard : ActiveSubScreen()
  data object Premium : ActiveSubScreen()
  data object SpiritualNotes : ActiveSubScreen()
  data object Zikirmatik : ActiveSubScreen()
  data object Esma : ActiveSubScreen()
  data object Calculators : ActiveSubScreen()
  data object Imsakiye : ActiveSubScreen()
  data object Backup : ActiveSubScreen()
  data object Calendar : ActiveSubScreen()
  data object RamadanCal : ActiveSubScreen()
  data class RamadanDay(val key: String, val day: Int, val parent: ActiveSubScreen? = null) : ActiveSubScreen()
  data object Recipes : ActiveSubScreen()
  data class Recipe(val id: String, val parent: ActiveSubScreen? = null) : ActiveSubScreen()
  data object Spiritual : ActiveSubScreen()
  data object Names : ActiveSubScreen()
  data object QuranAudio : ActiveSubScreen()
  data object KabeLive : ActiveSubScreen()
  /** Kıssa okuma; null: bugünkü. */
  data class Story(val id: String? = null) : ActiveSubScreen()
  data object Mercy : ActiveSubScreen()
  data object AfterPrayer : ActiveSubScreen()
}

data class NavTabItem(
  val title: String,
  val icon: ImageVector? = null,
  val iconRes: Int? = null,
  val testTag: String
)

class MainActivity : ComponentActivity() {

  override fun onStart() {
    super.onStart()
    com.example.util.FullScreenAds.onActivityStart(this)
  }

  override fun onStop() {
    super.onStop()
    com.example.util.FullScreenAds.onActivityStop()
  }

  override fun onResume() {
    super.onResume()
    // Günlük hatırlatma, uygulama bugün açıldıysa gönderilmez
    AppPreferences(this).let {
      it.lastOpenDay = com.example.data.DayKey.today()
      com.example.data.UsageStats.touch(this, existingUser = it.isOnboardingCompleted)
    }
    // Abonelik iptal/yenileme durumunu her dönüşte Google Play'den doğrula
    com.example.billing.PremiumManager.refresh()
  }

  companion object {
    /** Kıssa bildiriminden gelen kıssa kimliği. */
    const val EXTRA_KISSA = "kissa"
    /** Bildirimden açılacak ekran. */
    const val EXTRA_OPEN = "ekran"
    const val OPEN_MERCY = "rahmet"
    internal val pendingScreen = mutableStateOf<ActiveSubScreen?>(null)

    private fun screenOf(i: android.content.Intent?): ActiveSubScreen? =
      i?.getStringExtra(EXTRA_KISSA)?.let { ActiveSubScreen.Story(it) } ?: ActiveSubScreen.Mercy.takeIf { i?.getStringExtra(EXTRA_OPEN) == OPEN_MERCY }
  }

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    screenOf(intent)?.let { pendingScreen.value = it }
  }

  /** Google'ın puan penceresi: yalnız düzenli kullanan kişiye, ana sayfada biraz vakit geçirince. */
  private fun maybeAskForReview() {
    lifecycleScope.launch {
      kotlinx.coroutines.delay(20_000)
      if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) com.example.util.ReviewPrompt.maybeAsk(this@MainActivity)
    }
  }

  /** Pencere açılıp kapandıkça odak değişir: yeni açılan iletişim kutuları da korunur. */
  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    com.example.util.ScrollCaptureGuard.apply()
    window.decorView.post { com.example.util.ScrollCaptureGuard.apply() }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    AppHolder.context = applicationContext
    // Kur'an metnini (6236 ayet) arka planda yükle
    Thread {
      // Açılışı yavaşlatmasın: düşük öncelikli ve biraz gecikmeli yükle
      android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
      try { Thread.sleep(2500) } catch (_: InterruptedException) { }
      com.example.data.QuranText.preload(applicationContext)
    }.start()
    com.example.util.CrashReporter.install(this)
    val lastCrash = com.example.util.CrashReporter.consumeLastCrash(this)
    enableEdgeToEdge()

    // Premium üyelik (Google Play Faturalandırma): durum doğrulanır, ürün fiyatları alınır
    com.example.billing.PremiumManager.init(this)

    val prefs = AppPreferences(this)
    // Reklam onayı (UMP) → izin varsa AdMob. WebView başlattığı için ilk kurulum oturumunda hiç, sonra ekran oturunca başlar:
    // cihaz denemesinde WebView, telefon yeni açılmışken kendi içinde çöküp uygulamayı kapattı (Aralık 2026).
    com.example.util.AdFlags.init()
    if (com.example.util.AdsConsent.startsThisSession(prefs.isOnboardingCompleted)) lifecycleScope.launch {
      kotlinx.coroutines.delay(com.example.util.AdsConsent.START_DELAY_MS)
      lifecycle.withResumed { com.example.util.AdsConsent.gather(this@MainActivity) }
    }
    // Create Notification Channel for prayers and iftar
    NotificationHelper.createNotificationChannel(this)

    // Initialize Firebase and subscribe to all_users topic for push campaigns
    try {
      com.google.firebase.FirebaseApp.initializeApp(this)
      com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("all_users")
        .addOnCompleteListener { task ->
          if (task.isSuccessful) {
            if (com.example.BuildConfig.DEBUG) android.util.Log.d("FCM", "Subscribed to all_users topic")
          }
        }
    } catch (e: Exception) {
      android.util.Log.w("FCM", "Firebase init: ${e.message}")
    }

    prefs.initLanguageFromPhone(resources.configuration.locales[0].language)
    com.example.i18n.AppLanguage.current = prefs.language
    val prayerRepo = PrayerRepository(this)
    // Önceki açılışta çökme olduysa puan istenmez
    if (lastCrash == null) maybeAskForReview()
    if (savedInstanceState == null) screenOf(intent)?.let { pendingScreen.value = it }
    Thread { com.example.data.KissaStore.refresh(applicationContext) }.start()

    setContent {
      var currentThemeMode by remember { mutableStateOf(prefs.themeMode) }
      var currentColorTheme by remember { mutableStateOf(prefs.colorTheme) }
      var currentLanguage by remember { mutableStateOf(prefs.language) }
      val systemInDark = isSystemInDarkTheme()
      val isDark = when (currentThemeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> systemInDark
      }

      // Uygulama teması telefonunkinden farklı seçilmişse sistem çubukları da uygulamaya uysun (Android 8'de alt çubuk beyaz kalıyordu)
      androidx.compose.runtime.DisposableEffect(isDark) {
        enableEdgeToEdge(
          statusBarStyle = androidx.activity.SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { isDark },
          navigationBarStyle = androidx.activity.SystemBarStyle.auto(android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF), android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)) { isDark })
        onDispose { }
      }

      var isOnboardingCompleted by remember { mutableStateOf(prefs.isOnboardingCompleted) }
      var crashReport by remember { mutableStateOf(lastCrash) }

      MyApplicationTheme(darkTheme = isDark, colorTheme = currentColorTheme) {
        // Önceki açılışta çökme olduysa raporu göster
        crashReport?.let { report ->
          androidx.compose.material3.AlertDialog(
            onDismissRequest = { crashReport = null },
            title = { Text(t("Uygulama beklenmedik şekilde kapandı")) },
            text = {
              Text(
                "Sorunu çözebilmemiz için hata raporunu kopyalayıp geliştiriciye gönderebilirsiniz.\n\n" +
                  report.lineSequence().take(6).joinToString("\n"),
                fontSize = 11.sp
              )
            },
            confirmButton = {
              androidx.compose.material3.TextButton(onClick = {
                com.example.util.CrashReporter.copyToClipboard(this@MainActivity, report)
                android.widget.Toast.makeText(this@MainActivity, "Hata raporu kopyalandı", android.widget.Toast.LENGTH_SHORT).show()
                crashReport = null
              }) { Text(t("Raporu Kopyala")) }
            },
            dismissButton = {
              androidx.compose.material3.TextButton(onClick = { crashReport = null }) { Text(t("Kapat")) }
            }
          )
        }
        if (!isOnboardingCompleted) {
          OnboardingScreen(
            prefs = prefs,
            onComplete = {
              isOnboardingCompleted = true
            }
          )
        } else {
          androidx.compose.runtime.key(currentLanguage) {
            RamazanRehberiApp(
              prefs = prefs,
              prayerRepo = prayerRepo,
              onThemeChanged = { currentThemeMode = it },
              onColorThemeChanged = { currentColorTheme = it },
              onLanguageChanged = { lang ->
                com.example.i18n.AppLanguage.current = lang
                currentLanguage = lang
              }
            )
          }
        }
      }
    }
  }
}

@Composable
fun RamazanRehberiApp(
  prefs: AppPreferences,
  prayerRepo: PrayerRepository,
  onThemeChanged: (AppThemeMode) -> Unit,
  onColorThemeChanged: (AppColorTheme) -> Unit,
  onLanguageChanged: (String) -> Unit = {}
) {
  val coroutineScope = rememberCoroutineScope()
  var currentTab by remember { mutableIntStateOf(0) }
  var activeSubScreen by remember { mutableStateOf<ActiveSubScreen?>(null) }
  // Kıssa ya da Rahmet Defteri bildirimine dokunuldu
  LaunchedEffect(MainActivity.pendingScreen.value) {
    MainActivity.pendingScreen.value?.let { activeSubScreen = it; MainActivity.pendingScreen.value = null }
  }
  // Geçiş reklamı yalnız alt ekrandan ana ekrana dönüşte (Remote Config ile açıksa)
  run {
    val act = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    var last by remember { mutableStateOf<ActiveSubScreen?>(null) }
    LaunchedEffect(activeSubScreen) {
      val now = activeSubScreen; val left = last
      // Tesbihatın ve yakınlarını anmanın ardından reklam gösterilmez
      val quiet = left == ActiveSubScreen.Mercy || left == ActiveSubScreen.AfterPrayer
      if (now == null && left != null && !quiet && act != null) com.example.util.FullScreenAds.onLeftSubScreen(act)
      if (now != null) act?.let { com.example.util.FullScreenAds.preloadInterstitial(it) }
      last = now
    }
  }

  // Dialog Visibility states
  var showLocationDialog by remember { mutableStateOf(false) }
  var showSettingsDialog by remember { mutableStateOf(false) }
  var showWidgetPicker by remember { mutableStateOf(false) }
  var showCannonCelebration by remember { mutableStateOf(false) }

  // Bugünün vakitleri: açılır açılmaz telefondaki tablodan, ardından gerekirse internetten
  var prayerTimes by remember { mutableStateOf(prayerRepo.cachedToday(prefs)) }

  // Load prayer times whenever location changes or on start
  fun loadPrayers() {
    coroutineScope.launch {
      val result = prayerRepo.today()
      prayerTimes = result
      ReminderScheduler.onPrayerTimesLoaded(AppHolder.context)
      com.example.util.WearSync.send(AppHolder.context, result, prefs)
    }
  }

  LaunchedEffect(prefs.country, prefs.province, prefs.district) {
    loadPrayers()
  }

  // GPS ile otomatik konum: uygulama her öne geldiğinde il/ilçe kontrol edilir, değiştiyse vakitler güncellenir
  val autoContext = androidx.compose.ui.platform.LocalContext.current
  fun runAutoLocation() {
    if (!prefs.autoLocation || !com.example.util.AutoLocation.hasPermission(autoContext)) return
    coroutineScope.launch {
      val d = com.example.util.AutoLocation.detect(autoContext) ?: return@launch
      // İnternet yokken yalnız "en yakın il" biliniyorsa seçili ilçeyi bozma
      if (d.provinceOnly && prefs.hasLocation) return@launch
      val changed = d.province != prefs.province || d.district != prefs.district || d.country != prefs.country ||
        prefs.useCoordinates != !d.matchedTurkey
      prefs.latitude = d.latitude
      prefs.longitude = d.longitude
      if (changed) {
        prefs.country = d.country
        prefs.province = d.province
        prefs.district = d.district
        prefs.useCoordinates = !d.matchedTurkey
        loadPrayers()
        android.widget.Toast.makeText(
          autoContext,
          (if (com.example.i18n.AppLanguage.isEnglish) "Location updated: " else "Konum güncellendi: ") + "${d.province} / ${d.district}",
          android.widget.Toast.LENGTH_SHORT
        ).show()
      }
    }
  }
  val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
  androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
    val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
      if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        runAutoLocation()
        // Uygulama bellekte beklerken gün değiştiyse ekranda dünün vakitleri kalmasın
        if (prayerTimes.dateStr != com.example.data.PrayerTable.dateText(java.util.Calendar.getInstance()) || prayerTimes.approximate) loadPrayers()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // 1-Second Live Countdown Ticker
  var countdown by remember {
    mutableStateOf(PrayerTimeUtils.calculateCountdown(prayerTimes, prefs.getFastingDates()))
  }
  var holidayInfo by remember {
    mutableStateOf(HolidayCountdownCalculator.calculate())
  }

  LaunchedEffect(prayerTimes) {
    while (isActive) {
      countdown = PrayerTimeUtils.calculateCountdown(prayerTimes, prefs.getFastingDates())
      holidayInfo = HolidayCountdownCalculator.calculate()
      // Ekran gece yarısını açık geçirirse yeni günün vakitlerine geç
      if (prayerTimes.dateStr != com.example.data.PrayerTable.dateText(java.util.Calendar.getInstance())) prayerTimes = prayerRepo.cachedToday(prefs)
      delay(1000)
    }
  }

  // Ramazan'da Ramazan'ın gününe göre, dışında yılın gününe göre döner
  val ramadanDay = remember { RamadanCalendar.dayOfRamadan() }
  val todayMenu = remember {
    RamadanMenus.getMenuForDay(ramadanDay ?: java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR))
  }
  val todaySpiritual = remember { SpiritualQuotes.forToday() }

  // 4 sekme (iOS ile aynı): Ana Sayfa, Ramazan Rehberi / Kur'an, Takip, Dahası.
  // Takvim ve Ayet & Dua, Dahası ekranından açılır.
  val navTabs = listOf(
    NavTabItem(t("Ana Sayfa"), icon = Icons.Default.Home, testTag = "nav_tab_home"),
    // Ramazan'da "Ramazan Rehberi", diğer aylarda "Kur'an-ı Kerim" sekmesi
    if (ramadanDay != null) NavTabItem(t("Ramazan Rehberi"), iconRes = R.drawable.ic_ramadan_guide, testTag = "nav_tab_guide")
    else NavTabItem(t("Kur'an"), iconRes = R.drawable.ic_quran_tab, testTag = "nav_tab_quran"),
    NavTabItem(com.example.i18n.tx("Takip", "Tracking"), icon = Icons.Default.CheckCircle, testTag = "nav_tab_tracking"),
    NavTabItem(t("Dahası"), icon = Icons.Default.MoreHoriz, testTag = "nav_tab_more")
  )

  // Kaçırılan vakitleri (açıksa) kazaya ekle — gün başına bir kez işlenir
  LaunchedEffect(prayerTimes) {
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      if (PrayerLog.autoKazaEnabled(AppHolder.context)) PrayerLog.applyAutoKaza(AppHolder.context, prayerTimes)
    }
  }

  // Başka sekmedeyken geri tuşu önce ana sayfaya döner, uygulamadan çıkmaz
  BackHandler(enabled = currentTab != 0 && activeSubScreen == null) { currentTab = 0 }

  com.example.ui.theme.MidnightBackdrop {
    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = Color.Transparent,
      bottomBar = {
        MidnightTabBar(navTabs, currentTab) { currentTab = it }
      }
    ) { innerPadding ->
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
      ) {
        when (currentTab) {
          0 -> HomeScreen(
            prefs = prefs,
            prayerTimes = prayerTimes,
            countdown = { countdown },
            holidayInfo = holidayInfo,
            menu = todayMenu,
            spiritualItem = todaySpiritual,
            onOpenLocationDialog = { showLocationDialog = true },
            onOpenSettings = { showSettingsDialog = true },
            onOpenAllMenus = { if (ramadanDay != null) currentTab = 1 else activeSubScreen = ActiveSubScreen.FastingGuide },
            onOpenQibla = { activeSubScreen = ActiveSubScreen.Qibla },
            onOpenMosques = { activeSubScreen = ActiveSubScreen.Mosques },
            onOpenZikirmatik = { activeSubScreen = ActiveSubScreen.Zikirmatik },
            onOpenKaza = { activeSubScreen = ActiveSubScreen.KazaNamazi },
            onOpenWizard = { activeSubScreen = ActiveSubScreen.NotificationWizard },
            onOpenTracking = { currentTab = 2 },
            onOpenGreetingCards = { activeSubScreen = ActiveSubScreen.GreetingCards },
            zikirRefreshKey = activeSubScreen,
            onOpenStory = { activeSubScreen = ActiveSubScreen.Story(it) },
            onOpenMercy = { activeSubScreen = ActiveSubScreen.Mercy },
            onPrayed = { if (prefs.afterPrayerAuto) activeSubScreen = ActiveSubScreen.AfterPrayer },
            onOpenTip = { tip ->
              when (tip) {
                com.example.ui.components.WelcomeTip.QIBLA -> activeSubScreen = ActiveSubScreen.Qibla
                com.example.ui.components.WelcomeTip.WIDGET -> com.example.widget.WidgetUpdater.requestPin(AppHolder.context, com.example.widget.WidgetUpdater.Kind.NEXT_PRAYER)
                com.example.ui.components.WelcomeTip.STORY -> activeSubScreen = ActiveSubScreen.Story()
                com.example.ui.components.WelcomeTip.DHIKR -> activeSubScreen = ActiveSubScreen.Zikirmatik
                com.example.ui.components.WelcomeTip.QURAN ->
                  activeSubScreen = ActiveSubScreen.QuranReader(maxOf(1, com.example.data.HatimStore(AppHolder.context).lastPage), fromTab = true)
                com.example.ui.components.WelcomeTip.TRACKING -> currentTab = 2
                com.example.ui.components.WelcomeTip.MERCY -> activeSubScreen = ActiveSubScreen.Mercy
                com.example.ui.components.WelcomeTip.CARDS -> activeSubScreen = ActiveSubScreen.GreetingCards
              }
            },
            onFireCannon = {
              showCannonCelebration = true
              NotificationHelper.triggerCannonHaptics(AppHolder.context)
            }
          )
          1 -> if (ramadanDay != null) MenusScreen(
            prefs = prefs,
            prayerTimes = prayerTimes,
            onOpenRamadanCalendar = { activeSubScreen = ActiveSubScreen.RamadanCal },
            onOpenToday = { activeSubScreen = ActiveSubScreen.RamadanDay(com.example.data.DayKey.today(), ramadanDay) },
            onOpenRecipes = { activeSubScreen = ActiveSubScreen.Recipes },
            onOpenFastingTracker = { activeSubScreen = ActiveSubScreen.FastingTracker }
          ) else QuranScreen(
            onSelectSurah = { surah: SurahInfo -> activeSubScreen = ActiveSubScreen.QuranReader(com.example.data.QuranText.firstPageOfSurah(surah.number), fromTab = true) },
            onOpenPage = { p -> activeSubScreen = ActiveSubScreen.QuranReader(p, fromTab = true) },
            onNavigateBack = { currentTab = 0 },
            showBack = false,
          )
          2 -> com.example.ui.screens.TrackingScreen(
            todayTimes = prayerTimes,
            locationLabel = listOf(prefs.province, prefs.district).filter { it.isNotBlank() }.joinToString(" / "),
            onOpenKaza = { activeSubScreen = ActiveSubScreen.KazaNamazi },
            onOpenWizard = { activeSubScreen = ActiveSubScreen.NotificationWizard },
            onOpenFastingTracker = { activeSubScreen = ActiveSubScreen.FastingTracker }
          )
          3 -> MoreHubScreen(
            prefs = prefs,
            onOpenQuran = { activeSubScreen = ActiveSubScreen.QuranList() },
            onOpenHatim = { activeSubScreen = ActiveSubScreen.QuranList(tab = 1) },
            onOpenKandil = { activeSubScreen = ActiveSubScreen.KandilDualari },
            onOpenWizard = { activeSubScreen = ActiveSubScreen.NotificationWizard },
            onOpenPremium = { activeSubScreen = ActiveSubScreen.Premium },
            isRamadan = ramadanDay != null,
            onOpenFastingGuide = { activeSubScreen = ActiveSubScreen.FastingGuide },
            onOpenGreetingCards = { activeSubScreen = ActiveSubScreen.GreetingCards },
            onAddWidget = { showWidgetPicker = true },
            onOpenMosques = { activeSubScreen = ActiveSubScreen.Mosques },
            onOpenFastingTracker = { activeSubScreen = ActiveSubScreen.FastingTracker },
            onOpenNotes = { activeSubScreen = ActiveSubScreen.SpiritualNotes },
            onOpenSettings = { showSettingsDialog = true },
            onOpenCalculators = { activeSubScreen = ActiveSubScreen.Calculators },
            onOpenImsakiye = { activeSubScreen = ActiveSubScreen.Imsakiye },
            onOpenBackup = { activeSubScreen = ActiveSubScreen.Backup },
            onOpenCalendar = { activeSubScreen = ActiveSubScreen.Calendar },
            onOpenRamadanCalendar = { activeSubScreen = ActiveSubScreen.RamadanCal },
            onOpenRecipes = { activeSubScreen = ActiveSubScreen.Recipes },
            onOpenNames = { activeSubScreen = ActiveSubScreen.Names },
            onOpenStory = { activeSubScreen = ActiveSubScreen.Story() },
            onOpenMercy = { activeSubScreen = ActiveSubScreen.Mercy },
            onOpenAfterPrayer = { activeSubScreen = ActiveSubScreen.AfterPrayer },
            onOpenSpiritual = { activeSubScreen = ActiveSubScreen.Spiritual }
          )
        }
      }
    }

    // Active SubScreen Overlay
    activeSubScreen?.let { subScreen ->
      BackHandler {
        if ((subScreen is ActiveSubScreen.SurahDetail && !subScreen.fromTab) || (subScreen is ActiveSubScreen.QuranReader && !subScreen.fromTab)) {
          activeSubScreen = ActiveSubScreen.QuranList()
        } else if (subScreen is ActiveSubScreen.Recipe) {
          activeSubScreen = subScreen.parent
        } else if (subScreen is ActiveSubScreen.RamadanDay) {
          activeSubScreen = subScreen.parent
        } else {
          activeSubScreen = null
        }
      }

      // Alt ekranlar durum çubuğu / gezinme çubuğu altına girmesin (geri düğmesi görünür kalsın)
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(com.example.ui.theme.Midnight.bg)
          .windowInsetsPadding(WindowInsets.systemBars)
      ) {
        when (subScreen) {
          is ActiveSubScreen.Qibla -> QiblaFinderScreen(
            prefs = prefs,
            onNavigateBack = { activeSubScreen = null }
          )
          is ActiveSubScreen.Mosques -> NearbyMosquesScreen(
            prefs = prefs,
            onNavigateBack = { activeSubScreen = null }
          )
          is ActiveSubScreen.FastingTracker -> FastingTrackerScreen(
            prefs = prefs,
            onNavigateBack = { activeSubScreen = null },
            onOpenCalendar = {
              activeSubScreen = null
              currentTab = 2
            }
          )
          is ActiveSubScreen.QuranList -> QuranScreen(
            onSelectSurah = { surah: SurahInfo -> activeSubScreen = ActiveSubScreen.QuranReader(com.example.data.QuranText.firstPageOfSurah(surah.number)) },
            onOpenPage = { p -> activeSubScreen = ActiveSubScreen.QuranReader(p) },
            initialTab = subScreen.tab,
            onNavigateBack = { activeSubScreen = null }
          )
          is ActiveSubScreen.QuranReader -> com.example.ui.screens.QuranReaderScreen(
            startPage = subScreen.page,
            onNavigateBack = { activeSubScreen = subScreen.back ?: if (subScreen.fromTab) null else ActiveSubScreen.QuranList() }
          )
          is ActiveSubScreen.SurahDetail -> SurahDetailScreen(
            surah = subScreen.surah,
            onNavigateBack = { activeSubScreen = if (subScreen.fromTab) null else ActiveSubScreen.QuranList() }
          )
          is ActiveSubScreen.KazaNamazi -> com.example.ui.screens.KazaNamaziScreen(onNavigateBack = { activeSubScreen = null })
          is ActiveSubScreen.KandilDualari -> com.example.ui.screens.KandilDualariScreen(onNavigateBack = { activeSubScreen = null })
          is ActiveSubScreen.Premium -> com.example.ui.screens.PremiumScreen(onNavigateBack = { activeSubScreen = null })
          is ActiveSubScreen.NotificationWizard -> com.example.ui.screens.NotificationWizardScreen(onNavigateBack = { activeSubScreen = null })
          is ActiveSubScreen.GreetingCards -> com.example.ui.screens.GreetingCardsScreen(onNavigateBack = { activeSubScreen = null })
          is ActiveSubScreen.FastingGuide -> androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
            androidx.compose.foundation.layout.Row(
              modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              androidx.compose.material3.IconButton(onClick = { activeSubScreen = null }) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = t("Geri"),
                  tint = MaterialTheme.colorScheme.primary
                )
              }
              Text(
                text = t("Ramazan Rehberi"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
              )
            }
            MenusScreen(
              prefs = prefs,
              prayerTimes = prayerTimes,
              onOpenFastingTracker = { activeSubScreen = ActiveSubScreen.FastingTracker },
              modifier = Modifier.weight(1f)
            )
          }
          is ActiveSubScreen.Zikirmatik -> com.example.ui.screens.ZikirmatikScreen(onNavigateBack = { activeSubScreen = null })
          is ActiveSubScreen.Esma -> com.example.ui.screens.EsmaulHusnaScreen(onNavigateBack = { activeSubScreen = null })
          is ActiveSubScreen.Calculators -> com.example.ui.screens.CalculatorsScreen(onNavigateBack = { activeSubScreen = null })
          is ActiveSubScreen.Imsakiye -> com.example.ui.screens.ImsakiyeScreen(prefs = prefs, onNavigateBack = { activeSubScreen = null })
          is ActiveSubScreen.Backup -> {
            val act = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
            com.example.ui.screens.BackupScreen(
              onNavigateBack = { activeSubScreen = null },
              onRestored = {
                ReminderScheduler.rescheduleAll(AppHolder.context)
                act?.recreate()
              }
            )
          }
          is ActiveSubScreen.Calendar -> SubScreenScaffold(t("Takvim"), onBack = { activeSubScreen = null }) {
            FastingCalendarScreen(
              prefs = prefs,
              onOpenFastingTracker = { activeSubScreen = ActiveSubScreen.FastingTracker }
            )
          }
          is ActiveSubScreen.RamadanCal -> com.example.ui.screens.RamadanCalendarScreen(
            onBack = { activeSubScreen = null },
            onOpenDay = { k, d -> activeSubScreen = ActiveSubScreen.RamadanDay(k, d, parent = ActiveSubScreen.RamadanCal) }
          )
          is ActiveSubScreen.RamadanDay -> com.example.ui.screens.RamadanDayScreen(
            key = subScreen.key, day = subScreen.day, prefs = prefs, todayTimes = prayerTimes,
            onBack = { activeSubScreen = subScreen.parent },
            onOpenRecipe = { id -> activeSubScreen = ActiveSubScreen.Recipe(id, parent = subScreen) },
            onOpenQuran = { activeSubScreen = ActiveSubScreen.QuranReader(maxOf(1, com.example.data.HatimStore(AppHolder.context).lastPage)) },
            onOpenZikirmatik = { activeSubScreen = ActiveSubScreen.Zikirmatik }
          )
          is ActiveSubScreen.Recipes -> com.example.ui.screens.RecipeBookScreen(
            onBack = { activeSubScreen = null },
            onOpenRecipe = { id -> activeSubScreen = ActiveSubScreen.Recipe(id, parent = ActiveSubScreen.Recipes) }
          )
          is ActiveSubScreen.Recipe -> com.example.ui.screens.RecipeDetailScreen(id = subScreen.id, onBack = { activeSubScreen = subScreen.parent })
          is ActiveSubScreen.Spiritual -> SubScreenScaffold(t("Ayet & Dua"), onBack = { activeSubScreen = null }) {
            SpiritualScreen(prefs = prefs)
          }
          is ActiveSubScreen.QuranAudio -> {
            val id = remember { com.example.util.VideoLinks.playlistId }
            com.example.ui.screens.YouTubeScreen(t("Kur'an Dinle"),
              t("Listeden bir cüz ya da sure seçip dinleyebilirsiniz. Liste YouTube'daki resmi oynatma listesinden gelir."),
              "videoseries?list=$id", "https://www.youtube.com/playlist?list=$id", onBack = { activeSubScreen = null }, tag = "quran_audio")
          }
          is ActiveSubScreen.Story -> com.example.ui.screens.KissaScreen(
            id = subScreen.id, onBack = { activeSubScreen = null }, onOpen = { activeSubScreen = ActiveSubScreen.Story(it) }
          )
          is ActiveSubScreen.Mercy -> com.example.ui.screens.MercyScreen(prefs, onBack = { activeSubScreen = null },
            onReadSurah = { n -> activeSubScreen = ActiveSubScreen.QuranReader(com.example.data.QuranText.firstPageOfSurah(n), back = ActiveSubScreen.Mercy) })
          is ActiveSubScreen.AfterPrayer -> com.example.ui.screens.AfterPrayerScreen(prefs, onBack = { activeSubScreen = null })
          is ActiveSubScreen.KabeLive -> {
            val ids = remember { com.example.util.VideoLinks.kabeVideoIds }
            val id = ids.first()
            com.example.ui.screens.YouTubeScreen(t("Kâbe Canlı"),
              t("Mescid-i Haram'dan canlı yayın. Yayın kesilirse kısa süre sonra tekrar deneyin."),
              id, "https://www.youtube.com/watch?v=$id", onBack = { activeSubScreen = null }, tag = "kabe_live", alternatives = ids.drop(1))
          }
          is ActiveSubScreen.Names -> com.example.ui.components.MidnightSubScreen(t("İsim Önerileri"), onBack = { activeSubScreen = null }) {
            androidx.compose.foundation.lazy.LazyColumn { item { com.example.ui.components.NameSuggestionsCard() } }
          }
          is ActiveSubScreen.SpiritualNotes -> SpiritualNotesScreen(
            prefs = prefs,
            onNavigateBack = { activeSubScreen = null }
          )
        }
      }
    }

    // Cannon Celebration Particle Overlay
    CannonConfettiAnimation(
      visible = showCannonCelebration,
      onDismiss = { showCannonCelebration = false }
    )

    // Location Selector Dialog
    if (showLocationDialog) {
      LocationSelectorDialog(
        currentCountry = prefs.country,
        currentCity = prefs.province,
        currentDistrict = prefs.district,
        onLocationSelected = { country, city, district ->
          // Listeden elle seçim: otomatik konum kapanır (Ayarlar'dan tekrar açılabilir)
          prefs.autoLocation = false
          prefs.useCoordinates = false
          prefs.country = country
          prefs.province = city
          prefs.district = district
          loadPrayers()
        },
        onDetected = { d ->
          com.example.ui.screens.saveDetected(prefs, d)
          loadPrayers()
        },
        onDismiss = { showLocationDialog = false }
      )
    }

    // Settings Dialog
    if (showWidgetPicker) {
      androidx.compose.material3.AlertDialog(
        onDismissRequest = { showWidgetPicker = false },
        title = { Text(t("Ana Ekran Widget'ı")) },
        text = {
          androidx.compose.foundation.layout.Column {
            listOf(
              com.example.widget.WidgetUpdater.Kind.NEXT_PRAYER to t("Sonraki Namaz & Geri Sayım"),
              com.example.widget.WidgetUpdater.Kind.PRAYER_TIMES to t("Günün Vakitleri"),
              com.example.widget.WidgetUpdater.Kind.SPIRITUAL to t("Günün Manevi İklimi"),
              com.example.widget.WidgetUpdater.Kind.FASTING to t("Oruç & İftar")
            ).forEach { (kind, label) ->
              androidx.compose.material3.TextButton(
                onClick = {
                  showWidgetPicker = false
                  com.example.widget.WidgetUpdater.requestPin(AppHolder.context, kind)
                },
                modifier = Modifier.fillMaxWidth()
              ) { Text(label, modifier = Modifier.fillMaxWidth()) }
            }
          }
        },
        confirmButton = {
          androidx.compose.material3.TextButton(onClick = { showWidgetPicker = false }) { Text(t("Kapat")) }
        }
      )
    }

    if (showSettingsDialog) {
      // Ayarlar hangi yoldan kapanırsa kapansın (kapat, sihirbaz, premium, konum) hatırlatıcıları yeniden kur
      androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { ReminderScheduler.rescheduleAll(AppHolder.context) }
      }
      SettingsDialog(
        prefs = prefs,
        onThemeChanged = onThemeChanged,
        onColorThemeChanged = onColorThemeChanged,
        onLanguageChanged = onLanguageChanged,
        onChangeLocation = {
          showSettingsDialog = false
          showLocationDialog = true
        },
        onOpenWizard = {
          showSettingsDialog = false
          activeSubScreen = ActiveSubScreen.NotificationWizard
        },
        onAddWidget = {
          showSettingsDialog = false
          showWidgetPicker = true
        },
        onAutoLocationEnabled = { runAutoLocation() },
        onCalcMethodChanged = { loadPrayers() },
        onOpenPremium = {
          showSettingsDialog = false
          activeSubScreen = ActiveSubScreen.Premium
        },
        onDismiss = {
          showSettingsDialog = false
        }
      )
    }
  }
}

object AppHolder {
  lateinit var context: android.content.Context
}

/** Midnight alt menü: yuvarlatılmış cam çubuk, seçili sekme mavi gradyan kapsül. */
@Composable
internal fun MidnightTabBar(tabs: List<NavTabItem>, selected: Int, onSelect: (Int) -> Unit) {
  androidx.compose.foundation.layout.Row(
    modifier = Modifier
      .fillMaxWidth()
      .windowInsetsPadding(WindowInsets.navigationBars)
      .padding(horizontal = 12.dp, vertical = 8.dp)
      .glassCard(radius = 24.dp)
      .padding(6.dp)
      .testTag("bottom_navigation_bar"),
    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
  ) {
    tabs.forEachIndexed { index, tab ->
      val on = index == selected
      val tint = if (on) Color.White else com.example.ui.theme.Midnight.text2
      // Seçili sekme: yalnız simgenin arkasında ince, ışıklı hap (tüm kutu değil)
      androidx.compose.foundation.layout.Column(
        modifier = Modifier
          .weight(1f)
          .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
          .clickable { onSelect(index) }
          .padding(vertical = 5.dp)
          .testTag(tab.testTag),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Box(
          Modifier
            .then(if (on) Modifier.shadow(10.dp, CircleShape, ambientColor = Color(0xFF16B9FF), spotColor = Color(0xFF16B9FF)) else Modifier)
            .clip(CircleShape)
            .then(if (on) Modifier.background(com.example.ui.theme.Midnight.selectedBrush) else Modifier)
            .padding(horizontal = 16.dp, vertical = 4.dp),
          contentAlignment = Alignment.Center
        ) {
          if (tab.iconRes != null) Icon(painterResource(tab.iconRes), contentDescription = tab.title, tint = tint, modifier = Modifier.size(22.dp))
          else if (tab.icon != null) Icon(tab.icon, contentDescription = tab.title, tint = tint, modifier = Modifier.size(22.dp))
        }
        androidx.compose.foundation.layout.Spacer(Modifier.height(3.dp))
        Text(
          text = tab.title, color = if (on) com.example.ui.theme.Midnight.light else com.example.ui.theme.Midnight.text2,
          fontSize = 11.sp, maxLines = 1, softWrap = false,
          overflow = TextOverflow.Ellipsis, letterSpacing = (-0.2).sp,
          fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium
        )
      }
    }
  }
}

/** Eski sekme ekranlarını (Takvim, Ayet & Dua) alt ekran olarak açarken başlık + geri düğmesi. */
@Composable
private fun SubScreenScaffold(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
  androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
    androidx.compose.foundation.layout.Row(
      Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      androidx.compose.material3.IconButton(onClick = onBack, modifier = Modifier.testTag("subscreen_back")) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("Geri"), tint = com.example.ui.theme.Midnight.light)
      }
      Text(title, fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = com.example.ui.theme.Midnight.text)
    }
    Box(Modifier.weight(1f)) { content() }
  }
}
