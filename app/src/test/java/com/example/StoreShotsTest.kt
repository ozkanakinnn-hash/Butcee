package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppPreferences
import com.example.i18n.AppLanguage
import com.example.qibla.CompassReading
import com.example.qibla.QiblaCalculator
import com.example.qibla.QiblaFinderScreen
import com.example.qibla.QiblaPlace
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.ImsakiyeScreen
import com.example.ui.theme.MyApplicationTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Play Store tanıtım görselleri için uygulamanın gerçek temasıyla (Saray, koyu) ekran çizimleri. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h930dp-xxhdpi")
class StoreShotsTest {
  @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
  private val ctx: Context get() = ApplicationProvider.getApplicationContext()

  private fun snap(name: String) {
    rule.mainClock.advanceTimeBy(3000)
    rule.waitForIdle()
    val root = rule.activity.window.decorView
    val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
    root.draw(android.graphics.Canvas(bmp))
    val dir = File("build/store-shots").apply { mkdirs() }
    File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
  }

  private fun seed(): AppPreferences {
    AppLanguage.current = "tr"
    val prefs = AppPreferences(ctx)
    prefs.country = "Türkiye"; prefs.province = "Manisa"; prefs.district = "Saruhanlı"; prefs.useCoordinates = false
    val json = javaClass.classLoader!!.getResource("diyanet_saruhanli_2026_11.json")!!.readText()
    ctx.getSharedPreferences("diyanet_source_v1", Context.MODE_PRIVATE).edit()
      .putString("id|turkiye|manisa|saruhanli", "9719").putString("month|9719", json).commit()
    return prefs
  }

  // ---------- Reklam afişlerinin ham ekranları: SHOTS=1 ./gradlew … --tests '*StoreShotsTest' → build/play-raw/<dil>/ ----------

  private fun raw(lang: String, name: String, crops: Map<String, String> = emptyMap(), content: @androidx.compose.runtime.Composable () -> Unit) {
    val dir = File("build/play-raw/$lang").apply { mkdirs() }
    rule.setContent { MyApplicationTheme(darkTheme = true) { com.example.ui.theme.MidnightBackdrop { content() } } }
    rule.mainClock.advanceTimeBy(3000); rule.waitForIdle()
    val root = rule.activity.window.decorView
    val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
    root.draw(android.graphics.Canvas(bmp))
    File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    // Afişte "fırlayan" kartlar: gerçek kartın sınırı ekrandan okunur, elle kutu ölçülmez
    crops.forEach { (tag, out) ->
      val b = rule.onAllNodesWithTag(tag)[0].fetchSemanticsNode().boundsInRoot
      val x = b.left.toInt().coerceAtLeast(0); val y = b.top.toInt().coerceAtLeast(0)
      Bitmap.createBitmap(bmp, x, y, minOf(b.width.toInt(), bmp.width - x), minOf(b.height.toInt(), bmp.height - y))
        .let { c -> File(dir, "kart_$out.png").outputStream().use { c.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
  }

  private fun ready(lang: String): AppPreferences {
    com.example.AppHolder.context = ctx
    org.junit.Assume.assumeTrue(System.getenv("SHOTS") != null)
    java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Europe/Istanbul"))
    val p = seed()
    p.province = "İstanbul"; p.district = "Kadıköy"; p.notificationsEnabled = true; p.language = lang; AppLanguage.current = lang
    org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(true)
    val today = com.example.data.DayKey.today()
    for (i in 1..24) for (v in com.example.data.FarzVakit.entries)
      if (!(i in listOf(9, 15) && v.ordinal == 2)) com.example.data.PrayerLog.set(ctx, v, com.example.data.DayKey.addDays(today, -i), true)
    for (v in com.example.data.FarzVakit.entries) com.example.data.PrayerLog.set(ctx, v, today, true)
    com.example.ui.components.WelcomeTip.entries.forEach { com.example.data.UsageStats.dismiss(ctx, it.name) }
    com.example.data.QuranText.preload(ctx)
    return p
  }

  /** O günün resmî vakti (İstanbul, Aralık 2026 tablosu); tablo dışındaki günlerde 26 Aralık. */
  private val times: com.example.data.PrayerTimes get() {
    val day = com.example.data.DayKey.today().split("-").reversed().joinToString(".")
    val a = org.json.JSONArray(javaClass.classLoader!!.getResource("diyanet_istanbul_2026_12.json")!!.readText())
    val all = (0 until a.length()).map { a.getJSONObject(it) }
    val o = all.firstOrNull { it.getString("MiladiTarihKisa") == day } ?: all.first { it.getString("MiladiTarihKisa") == "26.12.2026" }
    return com.example.data.PrayerTimes(o.getString("Imsak"), o.getString("Gunes"), o.getString("Ogle"), o.getString("Ikindi"), o.getString("Aksam"), o.getString("Yatsi"), day, "İstanbul", "Kadıköy")
  }


  private fun home(lang: String, fasting: Boolean, name: String, crops: Map<String, String>) {
    val p = ready(lang)
    val evening = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, if (fasting) 16 else 20); set(java.util.Calendar.MINUTE, 41); set(java.util.Calendar.SECOND, 23) }
    if (fasting) p.toggleFastingDate(com.example.data.DayKey.today())
    val cd = com.example.data.PrayerTimeUtils.calculateCountdown(times, p.getFastingDates(), evening)
    raw(lang, name, crops) {
      com.example.ui.screens.HomeScreen(prefs = p, prayerTimes = times, countdown = { cd }, holidayInfo = com.example.data.HolidayCountdownCalculator.calculate(),
        menu = com.example.data.RamadanMenus.getMenuForDay(1), spiritualItem = com.example.data.SpiritualQuotes.forToday(),
        onOpenLocationDialog = {}, onOpenSettings = {}, onOpenAllMenus = {}, onOpenQibla = {}, onOpenMosques = {}, onFireCannon = {})
    }
  }

  private fun after(lang: String) { val p = ready(lang)
    raw(lang, "02_namazdan_sonra") { com.example.ui.screens.AfterPrayerScreen(p, onBack = {}, startStep = 3, startCount = 12) } }

  private fun mercy(lang: String) {
    val p = ready(lang); val tr = lang == "tr"
    val year = com.example.data.DayKey.today().take(4).toInt()
    com.example.data.MercyBook.put(ctx, null, if (tr) "Babam" else "My father", "${year - 6}-03-14")
    com.example.data.MercyBook.put(ctx, null, if (tr) "Anneannem" else "My grandmother", "${year - 11}-10-02")
    val (a, b) = com.example.data.MercyBook.all(ctx)
    com.example.data.MercyBook.record(ctx, setOf(a.id), com.example.data.MercyDeed.FATIHA, 41); com.example.data.MercyBook.record(ctx, setOf(a.id), com.example.data.MercyDeed.YASIN, 7)
    com.example.data.MercyBook.record(ctx, setOf(b.id), com.example.data.MercyDeed.FATIHA, 26); com.example.data.MercyBook.record(ctx, setOf(b.id), com.example.data.MercyDeed.IHLAS, 33)
    raw(lang, "04_rahmet", mapOf("mercy_person" to "kisi")) { com.example.ui.screens.MercyScreen(p, onBack = {}, onReadSurah = {}) }
  }

  private fun tracking(lang: String, name: String = "03_takip", crops: Map<String, String> = emptyMap()) { val p = ready(lang); p.companionVakits = setOf(com.example.data.FarzVakit.IKINDI)
    raw(lang, name, crops) { com.example.ui.screens.TrackingScreen(times, "İstanbul / Kadıköy", {}, {}) } }

  private fun quran(lang: String) { ready(lang); com.example.data.HatimStore(ctx).lastPage = 287
    raw(lang, "05_kuran") { com.example.ui.screens.QuranScreen(onSelectSurah = {}, onNavigateBack = {}, showBack = false) } }

  private fun story(lang: String) { ready(lang); raw(lang, "06_kissa") { com.example.ui.screens.KissaScreen(null, {}, {}) } }

  private fun compass(lang: String) { val p = ready(lang); val place = QiblaPlace(40.99, 29.03, "İstanbul / Kadıköy", fromGps = false)
    raw(lang, "07_kible") { QiblaFinderScreen(prefs = p, onNavigateBack = {}, testReading = CompassReading(QiblaCalculator.trueBearing(place.lat, place.lon), true, 3, tiltDeg = 2.0), testPlace = place, showCalibrationIntro = false) } }

  @Test fun raw_tr_home() = home("tr", false, "01_ana_sayfa", mapOf("prayer_hero_card" to "sayac"))
  @Config(sdk = [34], qualifiers = "w412dp-h705dp-xxhdpi")
  @Test fun raw_tr_after() = after("tr")
  @Test fun raw_tr_mercy() = mercy("tr")
  @Test fun raw_tr_tracking() = tracking("tr")
  @Test fun raw_tr_quran() = quran("tr")
  @Test fun raw_tr_story() = story("tr")
  @Test fun raw_tr_compass() = compass("tr")
  @Test fun raw_en_home() = home("en", false, "01_ana_sayfa", mapOf("prayer_hero_card" to "sayac"))
  @Config(sdk = [34], qualifiers = "w412dp-h705dp-xxhdpi")
  @Test fun raw_en_after() = after("en")
  @Test fun raw_en_mercy() = mercy("en")
  @Test fun raw_en_tracking() = tracking("en")
  @Test fun raw_en_quran() = quran("en")
  @Test fun raw_en_story() = story("en")
  @Test fun raw_en_compass() = compass("en")

  @Config(sdk = [34], qualifiers = "w412dp-h1900dp-xxhdpi")
  @Test fun raw_tr_companion() = tracking("tr", "takip_uzun", mapOf("companion_card" to "yoldas"))
  @Config(sdk = [34], qualifiers = "w412dp-h1900dp-xxhdpi")
  @Test fun raw_en_companion() = tracking("en", "takip_uzun", mapOf("companion_card" to "yoldas"))
  @Config(sdk = [34], qualifiers = "w412dp-h1900dp-xxhdpi")
  @Test fun raw_tr_fasting() = home("tr", true, "oruc_home", mapOf("daily_menu_card" to "menu"))
  @Config(sdk = [34], qualifiers = "w412dp-h1900dp-xxhdpi")
  @Test fun raw_en_fasting() = home("en", true, "oruc_home", mapOf("daily_menu_card" to "menu"))

  @Test fun qibla() {
    val prefs = seed()
    val place = QiblaPlace(38.7333, 27.5667, "Manisa / Saruhanlı", fromGps = false)
    val q = QiblaCalculator.trueBearing(place.lat, place.lon)
    rule.mainClock.autoAdvance = false
    rule.setContent {
      MyApplicationTheme(darkTheme = true) {
        QiblaFinderScreen(prefs = prefs, onNavigateBack = {}, testReading = CompassReading(q, true, 3, tiltDeg = 2.0), testPlace = place)
      }
    }
    snap("qibla")
  }

  @Test fun imsakiye() {
    val prefs = seed()
    rule.setContent { MyApplicationTheme(darkTheme = true) { ImsakiyeScreen(prefs = prefs, onNavigateBack = {}) } }
    snap("imsakiye")
  }

  @Test fun zakat() {
    seed()
    rule.setContent { MyApplicationTheme(darkTheme = true) { CalculatorsScreen(onNavigateBack = {}) } }
    rule.onNodeWithTag("fitre_people").performTextReplacement("4")
    snap("fitre")
  }
}
