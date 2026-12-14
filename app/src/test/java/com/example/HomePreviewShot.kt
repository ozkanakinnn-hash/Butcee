package com.example

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import com.example.i18n.AppLanguage
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.MidnightBackdrop
import com.example.ui.theme.MyApplicationTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MoreHoriz
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h2600dp-xhdpi")
class HomePreviewShot {
  @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
  @Test fun home() {
    AppLanguage.current = "tr"
    val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    AppHolder.context = ctx
    val prefs = AppPreferences(ctx).apply { province = "Manisa"; district = "Saruhanlı"; userName = "" }
    val pt = PrayerTimes("06:21", "07:51", "12:52", "15:21", "17:42", "19:07", "14.12.2026", "Manisa", "Saruhanlı")
    val cd = CountdownResult("İkindi Vaktine Kalan", "İkindi", "15:21", 1, 24, 37, 5077, false, 0.42f, CountdownMode.PRAYER, "Akşam 17:42")
    rule.mainClock.autoAdvance = false
    rule.setContent {
      MyApplicationTheme(darkTheme = true) {
        MidnightBackdrop {
          HomeScreen(prefs, pt, cd, HolidayCountdownCalculator.calculate(), RamadanMenus.getMenuForDay(10),
            SpiritualQuotes.forToday(), {}, {}, {}, {}, {}, onFireCannon = {}, modifier = Modifier.fillMaxSize())
        }
      }
    }
    rule.mainClock.advanceTimeBy(2000); rule.waitForIdle()
    val root = rule.activity.window.decorView
    val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
    root.draw(android.graphics.Canvas(bmp))
    File("/tmp/claude-0/-home-user/7229c85a-3006-55e2-8a26-ef6db781f8b3/scratchpad/home_preview.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
  }

  @Test fun heroes() {
    AppLanguage.current = "tr"
    val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    AppHolder.context = ctx
    ctx.getSharedPreferences("weather_cache", 0).edit().putString("key", "x").putLong("at", System.currentTimeMillis())
      .putString("symbol", System.getProperty("wsym") ?: "rain").putInt("temp", 7).apply()
    val prefs = AppPreferences(ctx).apply { province = "Manisa"; district = "Saruhanlı"; userName = "" }
    prefs.toggleFastingDate(com.example.data.RamadanCalendar.dateKey(java.util.Calendar.getInstance()))
    val pt = PrayerTimes("06:21", "07:51", "12:52", "15:21", "17:42", "19:07", "14.12.2026", "Manisa", "Saruhanlı")
    val cd = CountdownResult("İkindi Vaktine Kalan", "İkindi", "15:21", 1, 24, 37, 5077, false, 0.42f, CountdownMode.PRAYER, "Akşam 17:42")
    rule.mainClock.autoAdvance = false
    rule.setContent {
      MyApplicationTheme(darkTheme = true) {
        MidnightBackdrop {
          HomeScreen(prefs, pt, cd, HolidayCountdownCalculator.calculate(), RamadanMenus.getMenuForDay(10),
            SpiritualQuotes.forToday(), {}, {}, {}, {}, {}, onFireCannon = {}, modifier = Modifier.fillMaxSize())
        }
      }
    }
    rule.mainClock.advanceTimeBy(2000); rule.waitForIdle()
    val root = rule.activity.window.decorView
    val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
    root.draw(android.graphics.Canvas(bmp))
    File("/tmp/claude-0/-home-user/7229c85a-3006-55e2-8a26-ef6db781f8b3/scratchpad/home_rain.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
  }

  @Test fun variants() {
    AppLanguage.current = "tr"
    val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    AppHolder.context = ctx
    val pt = PrayerTimes("06:21", "07:51", "12:52", "15:21", "17:42", "19:07", "14.12.2026", "Manisa", "Saruhanlı")
    val list = listOf(
      Triple("1_sabah", 8 * 60, null), Triple("2_ogle", 13 * 60, null as WeatherNow?),
      Triple("3_ogle_acik", 13 * 60, WeatherNow(WeatherKind.CLEAR, 14, "clearsky_day")),
      Triple("4_aksam", 18 * 60, null), Triple("5_yatsi", 21 * 60, null),
      Triple("6_bulutlu", 13 * 60, WeatherNow(WeatherKind.CLOUDY, 9, "cloudy")),
      Triple("7_yagmurlu", 13 * 60, WeatherNow(WeatherKind.RAIN, 7, "rain")),
      Triple("8_karli", 13 * 60, WeatherNow(WeatherKind.SNOW, -2, "snow")))
    var idx by androidx.compose.runtime.mutableStateOf(0)
    rule.mainClock.autoAdvance = false
    rule.setContent {
      MyApplicationTheme(darkTheme = true) {
        MidnightBackdrop {
          val v = list[idx]
          androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
            com.example.ui.components.HomeHeroBackdrop(prayerTimes = pt, weather = v.third, nowMinutes = v.second)
            androidx.compose.foundation.layout.Column {
              com.example.ui.components.HomeHeader("Manisa / Saruhanlı", "", {}, {}, {}, weather = v.third, prayerTimes = pt, nowMinutes = v.second)
            }
          }
        }
      }
    }
    for (i in list.indices) {
      rule.runOnIdle { idx = i }
      rule.mainClock.advanceTimeBy(3000); rule.waitForIdle(); rule.mainClock.advanceTimeBy(3000); rule.waitForIdle()
      val root = rule.activity.window.decorView
      val bmp = Bitmap.createBitmap(root.width, 560, Bitmap.Config.ARGB_8888)
      root.draw(android.graphics.Canvas(bmp))
      File("/tmp/claude-0/-home-user/7229c85a-3006-55e2-8a26-ef6db781f8b3/scratchpad/var_${list[i].first}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
  }

  private fun tabs() = listOf(
    NavTabItem("Ana Sayfa", icon = androidx.compose.material.icons.Icons.Default.Home, testTag = "a"),
    NavTabItem("Kur'an", iconRes = R.drawable.ic_quran_tab, testTag = "b"),
    NavTabItem("Takip", icon = androidx.compose.material.icons.Icons.Default.CheckCircle, testTag = "c"),
    NavTabItem("Dahası", icon = androidx.compose.material.icons.Icons.Default.MoreHoriz, testTag = "d"))

  private fun shotTab(tab: Int, name: String) {
    AppLanguage.current = "tr"
    val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    AppHolder.context = ctx
    val prefs = AppPreferences(ctx).apply { province = "Manisa"; district = "Saruhanlı" }
    val pt = PrayerTimes("06:21", "07:51", "12:52", "15:21", "17:42", "19:07", "14.12.2026", "Manisa", "Saruhanlı")
    rule.mainClock.autoAdvance = false
    rule.setContent {
      MyApplicationTheme(darkTheme = true) {
        MidnightBackdrop {
          androidx.compose.material3.Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent,
            bottomBar = { MidnightTabBar(tabs(), tab) {} }) { p ->
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().padding(p)) {
              when (tab) {
                1 -> com.example.ui.screens.QuranScreen(onSelectSurah = {}, onNavigateBack = {}, showBack = false, onOpenQuranAudio = {})
                2 -> com.example.ui.screens.TrackingScreen(pt, "Manisa / Saruhanlı", {}, {})
                else -> com.example.ui.screens.MoreHubScreen(prefs = prefs, onOpenQuran = {}, onOpenQibla = {}, onOpenMosques = {},
                  onOpenFastingTracker = {}, onOpenNotes = {}, onOpenSettings = {})
              }
            }
          }
        }
      }
    }
    rule.mainClock.advanceTimeBy(2000); rule.waitForIdle()
    val root = rule.activity.window.decorView
    val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
    root.draw(android.graphics.Canvas(bmp))
    File("/tmp/claude-0/-home-user/7229c85a-3006-55e2-8a26-ef6db781f8b3/scratchpad/tab_$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
  }
  @Test fun tabMore() = shotTab(3, "dahasi")
  @Test fun tabQuran() = shotTab(1, "kuran")
  @Test fun tabTracking() = shotTab(2, "takip")

  @Test fun cards() {
    AppLanguage.current = "tr"
    val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    for (o in GreetingOccasion.entries) {
      val b = com.example.util.GreetingCardRenderer.render(ctx, o, o.messages[0], 0.5f)
      File("/tmp/claude-0/-home-user/7229c85a-3006-55e2-8a26-ef6db781f8b3/scratchpad/card_${o.name}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
  }
}
