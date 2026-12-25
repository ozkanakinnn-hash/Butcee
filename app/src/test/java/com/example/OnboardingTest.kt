package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppColorTheme
import com.example.data.AppPreferences
import com.example.i18n.AppLanguage
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.AutoLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlarmManager
import java.io.File

/** Yeni ilk açılış: tek soru konum, sonra bildirim; hazır şehir ve isim adımı yok. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "tr-w400dp-h860dp-xhdpi")
class OnboardingTest {
  @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
  private val ctx: Application = ApplicationProvider.getApplicationContext()
  private val prefs = AppPreferences(ctx)
  private var done = false
  private val kadikoy = AutoLocation.Detected("Türkiye", "İstanbul", "Kadıköy", 40.99, 29.03, matchedTurkey = true)

  @Before fun setUp() {
    // Ağa çıkmadan gerçek tablo: önizleme bugünün vakitlerini gösterir
    ctx.getSharedPreferences("diyanet_source_v1", Context.MODE_PRIVATE).edit()
      .putString("id|turkiye|istanbul|kadikoy", "9541").putString("id|turkiye|istanbul|uskudar", "9541")
      .putString("month|9541", month()).commit()
  }
  /** Test hangi gün koşarsa koşsun bugünden başlayan 31 gün. */
  private fun month(): String {
    val src = org.json.JSONArray(javaClass.classLoader!!.getResource("diyanet_istanbul_2026_12.json")!!.readText())
    val c = java.util.Calendar.getInstance(); val f = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.ROOT)
    for (i in 0 until src.length()) { src.getJSONObject(i).put("MiladiTarihKisa", f.format(c.time)); c.add(java.util.Calendar.DAY_OF_MONTH, 1) }
    return src.toString()
  }
  private fun start(found: AutoLocation.Detected? = kadikoy, dark: Boolean = true, en: Boolean = false) {
    AppLanguage.current = if (en) "en" else "tr"; prefs.language = AppLanguage.current
    rule.setContent { MyApplicationTheme(darkTheme = dark, colorTheme = AppColorTheme.SARAY) { OnboardingScreen(prefs, onComplete = { done = true }, detect = { found }) } }
  }
  private fun grant(vararg p: String) = shadowOf(ctx).grantPermissions(*p)
  private fun tap(tag: String) { rule.onNodeWithTag(tag).performScrollTo().performClick(); rule.waitForIdle() }
  private fun has(tag: String) = rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
  private fun shot(name: String) {
    rule.waitForIdle()
    val root = rule.activity.window.decorView
    val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(bmp))
    File(File("build/onboarding").apply { mkdirs() }, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
  }
  private fun waitTimes() = rule.waitUntil(10_000) { rule.onAllNodesWithTag("onboarding_times").fetchSemanticsNodes().isNotEmpty() }

  @Test fun firstScreen_asksOnlyWhere_andShowsNoCity() {
    start(); shot("1_konum")
    rule.onNodeWithText("Neredesin?").assertIsDisplayed()
    assertFalse(prefs.hasLocation); assertFalse(done)
  }

  @Test fun gps_thenNotifications_exactAllowed_finishes() {
    grant(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.POST_NOTIFICATIONS)
    ShadowAlarmManager.setCanScheduleExactAlarms(true)
    start(); tap("onboarding_gps_button"); waitTimes()
    assertEquals("İstanbul", prefs.province); assertEquals("Kadıköy", prefs.district); assertTrue(prefs.autoLocation)
    Thread.sleep(500); shot("2_bildirim")
    tap("onboarding_notif_button")
    assertTrue(done); assertTrue(prefs.notificationsEnabled); assertTrue(prefs.isOnboardingCompleted); assertTrue(prefs.autoLocationAsked)
  }

  /** Android 14+ yeni kurulumda tam zamanlı alarm izni kapalıdır: üçüncü adım yalnız o zaman çıkar. */
  @Test fun exactAlarmMissing_showsThirdStep_andCanBeSkipped() {
    grant(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.POST_NOTIFICATIONS)
    ShadowAlarmManager.setCanScheduleExactAlarms(false)
    start(); tap("onboarding_gps_button"); waitTimes(); tap("onboarding_notif_button")
    assertTrue(has("onboarding_exact_button")); assertFalse(done); shot("3_tam_zaman")
    tap("onboarding_exact_later_button")
    assertTrue(done); assertTrue(prefs.notificationsEnabled)
  }

  @Test fun notNow_finishes_withNotificationsOff() {
    grant(Manifest.permission.ACCESS_FINE_LOCATION)
    start(); tap("onboarding_gps_button"); waitTimes(); tap("onboarding_finish_button")
    assertTrue(done); assertFalse(prefs.notificationsEnabled)
  }

  @Test fun gpsFails_explains_andListWorks_withoutTurkishLetters() {
    grant(Manifest.permission.ACCESS_FINE_LOCATION)
    start(found = null); tap("onboarding_gps_button")
    rule.onNodeWithTag("onboarding_problem").assertIsDisplayed(); shot("1_konum_yok")
    tap("onboarding_choose_location_button")
    rule.onNodeWithTag("search_location_input").performTextInput("istanb"); rule.waitForIdle(); shot("1_liste")
    rule.onNodeWithText("İstanbul").performClick(); rule.waitForIdle()
    rule.onNodeWithTag("search_location_input").performTextInput("uskud"); rule.waitForIdle()
    rule.onNodeWithText("Üsküdar").performClick(); rule.waitForIdle()
    assertEquals("İstanbul / Üsküdar", "${prefs.province} / ${prefs.district}"); assertFalse(prefs.autoLocation)
    assertTrue(has("onboarding_notif_button"))
  }

  @Test @Config(qualifiers = "en-w320dp-h560dp-xhdpi") fun smallEnglishLight_everythingReachable() {
    grant(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.POST_NOTIFICATIONS)
    ShadowAlarmManager.setCanScheduleExactAlarms(false)
    start(dark = false, en = true); shot("kucuk_en_1"); tap("onboarding_gps_button"); waitTimes(); Thread.sleep(500); shot("kucuk_en_2")
    tap("onboarding_notif_button"); shot("kucuk_en_3"); tap("onboarding_exact_later_button"); assertTrue(done)
  }

  /** Ana ekrandaki bildirim uyarı kartının üç hali ve Ayarlar'daki günlük hatırlatma satırı çizilir, düğmesi vardır. */
  @Test fun homeCard_render() {
    AppLanguage.current = "tr"; prefs.notificationsEnabled = false
    rule.setContent { MyApplicationTheme(darkTheme = true, colorTheme = AppColorTheme.SARAY) {
      androidx.compose.foundation.layout.Column { com.example.ui.components.NotificationStatusCard(prefs) } } }
    assertTrue(has("notification_card_action")); shot("ana_kart")
    rule.onNodeWithTag("notification_card_close").performClick(); rule.waitForIdle()
    assertFalse(has("notification_status_card")); assertTrue(prefs.notifCardDismissed)
  }

  @Test fun settings_dailyReminder_canBeTurnedOff() {
    AppLanguage.current = "tr"; prefs.province = "İstanbul"; prefs.district = "Kadıköy"; prefs.notificationsEnabled = true
    rule.setContent { MyApplicationTheme(darkTheme = true, colorTheme = AppColorTheme.SARAY) {
      com.example.ui.dialogs.SettingsDialog(prefs, onThemeChanged = {}, onColorThemeChanged = {}, onChangeLocation = {}, onDismiss = {}) } }
    rule.onNodeWithTag("settings_daily_reminder").performScrollTo(); rule.waitForIdle()
    val w = org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
    val bmp = Bitmap.createBitmap(w.width, w.height, Bitmap.Config.ARGB_8888); w.draw(android.graphics.Canvas(bmp))
    File(File("build/onboarding").apply { mkdirs() }, "ayarlar.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    assertTrue(prefs.dailyReminder)
    tap("settings_daily_reminder")
    assertFalse(prefs.dailyReminder)
  }

  @Test fun homeCard_problemOrder() {
    fun p(on: Boolean, allowed: Boolean, exact: Boolean, dismissed: Boolean = false): Any? {
      prefs.notificationsEnabled = on; prefs.notifCardDismissed = dismissed
      return com.example.ui.components.notificationProblem(prefs, allowed, exact)?.name
    }
    assertEquals("OFF", p(false, true, true)); assertEquals(null, p(false, true, true, dismissed = true))
    assertEquals("BLOCKED", p(true, false, true)); assertEquals("INEXACT", p(true, true, false)); assertEquals(null, p(true, true, true))
  }
}
