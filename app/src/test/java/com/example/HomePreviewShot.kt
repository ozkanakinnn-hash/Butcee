package com.example

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import com.example.i18n.AppLanguage
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.MidnightBackdrop
import com.example.ui.theme.MyApplicationTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h1500dp-xhdpi")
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

  @Test fun cards() {
    AppLanguage.current = "tr"
    val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    for (o in GreetingOccasion.entries) {
      val b = com.example.util.GreetingCardRenderer.render(ctx, o, o.messages[0], 0.5f)
      File("/tmp/claude-0/-home-user/7229c85a-3006-55e2-8a26-ef6db781f8b3/scratchpad/card_${o.name}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
  }
}
