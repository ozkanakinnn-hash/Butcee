package akin.tesrif

import akin.tesrif.model.Settings
import akin.tesrif.model.UserState
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Ekran görüntüleri; mağaza görselleri de buradan üretilir. Yalnızca SHOTS=klasör ortam değişkeniyle çalışır:
 *   SHOTS=/tmp/shots SHOT_LANG=en ./gradlew :app:testDebugUnitTest --rerun --tests '*ShotsTest'
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w440dp-h956dp-xxhdpi")
class ShotsTest {
  @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
  private val out = System.getenv("SHOTS"); private val lang = System.getenv("SHOT_LANG") ?: "tr"; private val en = lang == "en"
  private lateinit var app: AppState; private val p = FakePlatform()
  @Before fun setUp() { assumeTrue(out != null); initResources() }
  private fun set(dark: Boolean = false) = Settings(lang, dark, true, if (en) "$" else "₺")
  private fun user(dark: Boolean = false) = liveUser(sample(en), set(dark))
  private fun settle() { repeat(4) { rule.waitForIdle(); Thread.sleep(60); rule.mainClock.advanceTimeBy(400) }; rule.waitForIdle() }
  private fun launch(u: UserState = user()) { app = appState(p, u); rule.setContent { TesrifRoot(app) }; settle() }
  private fun go(f: () -> Unit) { rule.runOnIdle(f); settle() }
  private fun tap(tag: String, n: Int = 0) { val x = rule.onAllNodesWithTag(tag)[n]; runCatching { x.performScrollTo() }; x.performClick(); settle() }
  private fun shot(name: String) {
    settle()
    val global = Class.forName("android.view.WindowManagerGlobal") // alt paneller ayrı penceredir
    @Suppress("UNCHECKED_CAST") val views = global.getDeclaredField("mViews").apply { isAccessible = true }.get(global.getMethod("getInstance").invoke(null)) as List<View>
    val bmp = Bitmap.createBitmap(views.first().width, views.first().height, Bitmap.Config.ARGB_8888); val canvas = Canvas(bmp)
    rule.runOnUiThread { views.forEachIndexed { i, v -> if (i > 0) canvas.drawARGB(110, 0, 0, 0); v.draw(canvas) } }
    File(out!!, "$name-$lang.png").also { it.parentFile!!.mkdirs() }.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
  }
  private val code get() = app.events.first().code

  @Test fun first() { launch(UserState(set())); shot("01-ilk"); go { app.open(Route.New) }; shot("02-turler") }
  @Test fun invite() { launch(); go { app.message = null }; shot("03-anasayfa"); tap("event"); shot("04-davetiye"); tap("more"); shot("05-islemler") }
  @Test fun design() { launch(); go { app.openEvent(code); app.open(Route.Designs(code)) }; shot("06-tasarimlar") }
  @Test fun edit() { launch(); go { app.openEvent(code); app.open(Route.Edit(code, Section.NAMES)) }; shot("07-isimler"); go { app.back(); app.open(Route.Edit(code, Section.PLACE)) }; shot("08-toren"); tap("pick_date"); shot("09-takvim") }
  @Test fun time() { launch(); go { app.openEvent(code); app.open(Route.Edit(code, Section.PLACE)) }; tap("pick_start"); shot("10-saat"); }
  @Test fun more() { launch(); listOf(Section.REPLY, Section.GIFT, Section.ALBUM, Section.CONTACT).forEach { x -> go { app.openEvent(code); if (x == Section.ALBUM) app.invite(code) { it.copy(album = "https://photos.app.goo.gl/ornek") }; app.open(Route.Edit(code, x)) }; shot("11-${x.name.lowercase()}") } }
  @Test fun guests() { launch(); go { app.openEvent(code, Tab.GUESTS) }; shot("12-davetliler"); tap("person"); shot("13-davetli"); go { app.back(); app.open(Route.Share(code)) }; shot("14-gonder") }
  @Test fun plan() { launch(); go { app.openEvent(code, Tab.PLAN) }; shot("15-yapilacaklar"); tap("plan_1"); shot("16-butce"); tap("plan_2"); shot("17-masalar") }
  @Test fun settings() { launch(); go { app.open(Route.Settings) }; shot("18-ayarlar"); go { app.open(Route.Account) }; shot("19-hesap") }
  @Test fun dark() { launch(user(true)); shot("20-koyu-ana"); go { app.openEvent(code) }; shot("21-koyu-davetiye"); go { app.tab = Tab.GUESTS }; shot("22-koyu-davetliler") }
  @Test fun photo() { launch(); p.photo = File("src/test/resources/kapak.jpg").readBytes(); go { app.openEvent(code); app.pickCover(code) }; shot("23-fotograf") }
  @Test @Config(qualifiers = "w320dp-h568dp-xhdpi", fontScale = 1.3f) fun small() {
    launch(); shot("30-k-ana"); go { app.openEvent(code) }; shot("31-k-davetiye"); go { app.tab = Tab.GUESTS }; shot("32-k-davetliler"); go { app.tab = Tab.PLAN }; shot("33-k-hazirlik"); go { app.open(Route.Share(code)) }; shot("34-k-gonder"); go { app.back(); app.open(Route.Settings) }; shot("35-k-ayarlar"); go { app.back(); app.open(Route.Edit(code, Section.PLACE)) }; tap("pick_date"); shot("36-k-takvim")
  }
}
