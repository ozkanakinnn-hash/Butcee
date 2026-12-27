package akin.buka

import akin.buka.platform.Sfx
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Oyunu parmakla baştan sona oynar. SHOTS=klasör verilirse her adımın görüntüsünü yazar:
 *   SHOTS=/tmp/shots SHOT_LANG=en ./gradlew :app:testDebugUnitTest --rerun --tests '*ScreensTest'
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w402dp-h874dp-xhdpi")
abstract class PlayBase {
  @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
  private val shots = System.getenv("SHOTS")
  protected open val lang: String get() = System.getenv("SHOT_LANG") ?: "tr"
  protected val platform by lazy { FakePlatform(lang) }
  protected lateinit var game: Game

  protected fun start(screen: Screen = Screen.Home, full: Boolean = true) {
    if (full) platform.files["ilerleme.json"] = """{"full":true}"""
    initResources()
    rule.mainClock.autoAdvance = false // sonsuz canlandırmalar olduğundan saati test ilerletir
    game = Game(platform, art).also { it.screen = screen }
    rule.setContent { BukaRoot(game) }
    pass(1200)
  }
  protected fun pass(ms: Long) = rule.mainClock.advanceTimeBy(ms)
  protected fun shot(name: String) {
    val dir = shots ?: return
    val v = rule.activity.window.decorView; val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
    rule.runOnUiThread { v.draw(Canvas(b)) }
    File(dir).mkdirs(); File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
  }
  protected fun tap(tag: String, wait: Long = 700) { rule.onNodeWithTag(tag).performClick(); pass(wait) }
  protected fun shown(tag: String) = rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

  /** Resim biriminde parmak yolu. */
  protected fun drag(points: List<Offset>, lift: Boolean = true) = rule.onNodeWithTag("sheet").performTouchInput {
    fun at(o: Offset) = Offset(o.x / 1000f * width, o.y / 1000f * height)
    down(at(points.first())); points.drop(1).forEach { moveTo(at(it), 8) }; if (lift) up()
  }
  protected fun lift() = rule.onNodeWithTag("sheet").performTouchInput { up() }
  protected fun zigzag(x0: Float, x1: Float, y0: Float, y1: Float, gap: Float = 62f): List<Offset> {
    val out = ArrayList<Offset>(); var y = y0; var right = true
    while (y <= y1) { for (k in 0..8) { val t = k / 8f; out += Offset(if (right) x0 + (x1 - x0) * t else x1 - (x1 - x0) * t, y) }; y += gap; right = !right }
    return out
  }

  protected fun drawTraces(id: String) { akin.buka.game.Session(game.levels.first { it.id == id }).traces.forEach { drag(it.points); pass(500) }; pass(600) }
  protected fun play(id: String, prefix: String) {
    val i = game.levels.indexOfFirst { it.id == id }; val level = game.levels[i]
    assertTrue(game.screen is Screen.Play)
    pass(600); if (prefix == "2") { pass(1500); shot("$prefix-0-ipucu") }
    val session = akin.buka.game.Session(level) // yalnızca iz noktaları için
    session.traces.forEachIndexed { n, t ->
      val half = t.points.size * 2 / 3
      drag(t.points.take(half), lift = false); pass(50); if (n == 0) shot("$prefix-1-iz")
      rule.onNodeWithTag("sheet").performTouchInput { t.points.drop(half).forEach { moveTo(Offset(it.x / 1000f * width, it.y / 1000f * height), 8) }; up() }
      pass(500)
    }
    pass(600)
    val regions = level.shapes.withIndex().filter { it.value.isRegion }
    regions.forEachIndexed { n, (_, s) ->
      tap("color_${s.renk}", 500)
      val pts = akin.buka.model.PathData(s.d).flatten().flatten()
      val x0 = pts.minOf { it.x }; val x1 = pts.maxOf { it.x }; val y0 = pts.minOf { it.y }; val y1 = pts.maxOf { it.y }
      val r = regions[n].index; val poly = akin.buka.model.PathData(s.d).flatten()
      // Önce kısmi bir karalama (görüntü için), sonra tamamı: her vuruş bölgenin içinde başlar
      val start = session.grid.center(r)
      val zig = zigzag(x0, x1, y0 + 20f, y1)
      if (n == regions.lastIndex / 2 + 1 || regions.size == 1) { drag(listOf(start) + zig.filter { it.y < y0 + (y1 - y0) * .55f }, lift = false); pass(60); shot("$prefix-2-boya"); lift(); pass(60) }
      if (shown("color_${s.renk}")) drag(listOf(start) + zig)
      pass(700)
    }
    assertTrue("$id bitmedi", id in game.progress.done)
    pass(650); shot("$prefix-3-bitti"); pass(700); shot("$prefix-4-canli")
    assertTrue(Sfx.WIN in platform.played)
  }

  /** Seviyeleri art arda, "sıradaki" düğmesiyle oynar. */
  protected fun playRange(from: Int, to: Int) {
    start(Screen.Play(from - 1))
    for (n in from..to) { assertEquals(Screen.Play(n - 1), game.screen); play(game.levels[n - 1].id, "s%02d".format(n)); if (n < to) tap("next", 900) }
  }
}

// 100 resmin hepsi oynanır; iki işlemde paralel yürüsün diye ayrı sınıflardadır
class Levels04Test : PlayBase() { @Test fun `4-9 parmakla oynanir`() = playRange(4, 9) }
class Levels10Test : PlayBase() { @Test fun `10-20 parmakla oynanir`() = playRange(10, 20) }
class Levels21Test : PlayBase() { @Test fun `21-30 parmakla oynanir`() = playRange(21, 30) }
class Levels31Test : PlayBase() { @Test fun `31-40 parmakla oynanir`() = playRange(31, 40) }
class Levels41Test : PlayBase() { @Test fun `41-50 parmakla oynanir`() = playRange(41, 50) }
class Levels51Test : PlayBase() { @Test fun `51-60 parmakla oynanir`() = playRange(51, 60) }
class Levels61Test : PlayBase() { @Test fun `61-70 parmakla oynanir`() = playRange(61, 70) }
class Levels71Test : PlayBase() { @Test fun `71-80 parmakla oynanir`() = playRange(71, 80) }
class Levels81Test : PlayBase() { @Test fun `81-90 parmakla oynanir`() = playRange(81, 90) }
class Levels91Test : PlayBase() { @Test fun `91-100 parmakla oynanir`() { playRange(91, 100); tap("next", 900); assertEquals(Screen.Album, game.screen) } }

/** Çok renkli resimlerde boya kapları küçük telefonda da en az 60 dp olmalı. */
class PotsTest : PlayBase() {
  private fun pots(p: String) {
    start(Screen.Play(99)); val l = game.levels[99]; drawTraces(l.id)
    l.palette.forEach { rule.onNodeWithTag("color_$it").assertIsDisplayed().assertHeightIsAtLeast(60.dp).assertWidthIsAtLeast(60.dp) }; shot("kap-$p")
  }
  @Config(qualifiers = "w320dp-h568dp-xhdpi") @Test fun `kucuk telefon`() = pots("kucuk")
  @Config(qualifiers = "w375dp-h667dp-xhdpi") @Test fun `orta telefon`() = pots("orta")
  @Config(qualifiers = "w834dp-h1194dp-mdpi") @Test fun `iPad`() = pots("ipad")
}

/** Onuncu resimden sonrası: çocuk ekranı, ebeveyn kapısı, Tam Sürüm. */
class ShopTest : PlayBase() {
  /** Düğme görünene kadar parmakla kaydırır (saat durdurulduğu için performScrollTo sonsuza dek bekler). */
  private fun reach(tag: String) {
    repeat(6) {
      val full = rule.onNodeWithTag(tag).getUnclippedBoundsInRoot(); val seen = rule.onNodeWithTag(tag).getBoundsInRoot()
      if (seen == full) return
      val box = rule.onNodeWithTag("scroll").getBoundsInRoot()
      rule.onNodeWithTag("scroll").performTouchInput { if (full.top < box.top) swipeDown(centerY * .6f, centerY * 1.2f, 200) else swipeUp(centerY * 1.2f, centerY * .6f, 200) }; pass(900)
    }
    throw AssertionError("$tag görünür yapılamadı")
  }
  private fun solve() { val n = game.gate.first * game.gate.second; for (d in listOf(n / 10, n % 10)) { reach("key_$d"); tap("key_$d", 900) } }
  private fun walk(p: String) {
    start(Screen.Play(9), full = false); play(game.levels[9].id, "$p-0"); tap("next", 900)
    rule.onNodeWithTag("more_screen").assertIsDisplayed(); assertTrue("fiyat çocuğa görünmez", !shown("buy")); shot("$p-1-daha")
    reach("grown_ups"); rule.onNodeWithTag("grown_ups").assertHeightIsAtLeast(60.dp); tap("grown_ups"); shot("$p-2-kapi")
    tap("key_1", 200); tap("key_1"); rule.onNodeWithTag("more_screen").assertIsDisplayed() // yanlış cevap
    solve(); rule.onNodeWithTag("offer_screen").assertIsDisplayed()
    rule.runOnUiThread { platform.shop.listener.onPrice(if (platform.language == "tr") "₺199,00" else "$4.99") }; pass(300); shot("$p-3-tam")
    reach("restore"); tap("restore"); rule.runOnUiThread { platform.shop.listener.onEnded(akin.buka.platform.ShopNote.NOTHING) }; pass(300); assertTrue(shown("shop_note")); shot("$p-4-not")
    reach("buy"); tap("buy"); assertTrue("buy" in platform.shop.calls)
    rule.runOnUiThread { platform.shop.listener.onOwned() }; pass(900); shot("$p-5-tesekkur")
    reach("privacy"); tap("privacy"); assertEquals(listOf(game.text.privacyUrl), platform.opened)
    reach("keep_coloring"); tap("keep_coloring", 900); assertTrue(game.screen is Screen.Play)
  }
  @Test fun `onuncu resimden satin almaya`() = walk("k")
  @Config(qualifiers = "w320dp-h568dp-xhdpi") @Test fun `kucuk ekranda satin alma`() = walk("kk")
  @Config(qualifiers = "w834dp-h1194dp-mdpi") @Test fun `iPad'de satin alma`() = walk("ki")
  @Test fun `albumde kilitli resim cocuk ekranini acar`() {
    start(Screen.Album, full = false); rule.onNodeWithTag("album_list").performScrollToIndex(12); pass(200); shot("k-album")
    tap("level_${game.levels[12].id}", 900); assertEquals(Screen.More, game.screen); tap("more_album", 900); assertEquals(Screen.Album, game.screen)
  }
}

class GrownUpsTest : PlayBase() {
  private fun walk(full: Boolean) {
    start(Screen.Album, full = full); rule.onNodeWithTag("album_list").performScrollToIndex(100); pass(300); shot("b-album-son"); tap("grown_ups_album", 900)
    assertEquals(Screen.Gate, game.screen); assertTrue(shown("gate_question") && !shown("privacy")); tap("gate_back", 900); assertEquals(Screen.Album, game.screen)
    rule.onNodeWithTag("album_list").performScrollToIndex(100); pass(300); tap("grown_ups_album", 900)
    val n = game.gate.first * game.gate.second; tap("key_${n / 10}", 300); tap("key_${n % 10}", 900)
    assertEquals(Screen.Offer, game.screen); shot("b-buyukler-$full"); tap("privacy"); assertEquals(listOf(game.text.privacyUrl), platform.opened)
  }
  @Test fun `buyukler icin ucretsiz surumde`() = walk(false)
  @Test fun `buyukler icin tam surumde`() = walk(true)
}

class StrokeSoundTest : PlayBase() {
  private fun move(p: Offset) { rule.onNodeWithTag("sheet").performTouchInput { moveTo(Offset(p.x / 1000f * width, p.y / 1000f * height), 8) }; pass(40) }
  @Test fun `kalem ve boya sesi ayri ve yalniz cizerken`() {
    start(Screen.Play(0)); pass(600)
    val trace = akin.buka.game.Session(game.levels[0]).traces[0].points
    drag(trace.take(4), lift = false); move(trace[6]); assertEquals(listOf(Sfx.PEN), platform.loops.distinct()); assertTrue("çizerken ses var", platform.looping)
    pass(400); assertTrue("parmak durunca susar", !platform.looping)
    move(trace[9]); assertTrue("yeniden oynayınca duyulur", platform.looping); lift(); pass(60); assertTrue("parmak kalkınca susar", !platform.looping)
    drawTraces("elma"); platform.loops.clear()
    drag(listOf(Offset(30f, 30f), Offset(60f, 40f)), lift = false); move(Offset(40f, 70f)); assertTrue("boş yerde ses yok", platform.loops.isEmpty()); lift(); pass(60)
    drag(listOf(Offset(500f, 600f), Offset(540f, 620f)), lift = false); move(Offset(480f, 640f)); assertEquals(listOf(Sfx.MARKER), platform.loops.distinct()); assertTrue(platform.looping)
    pass(400); assertTrue(!platform.looping); lift(); pass(60)
    rule.runOnUiThread { game.toggleSound() }; platform.loops.clear()
    drag(listOf(Offset(500f, 600f), Offset(540f, 620f)), lift = false); move(Offset(470f, 640f)); assertTrue("ses kapalıyken susar", platform.loops.isEmpty()); lift()
  }
}

class ScreensTest : PlayBase() {
  @Test fun `uc seviye parmakla oynanir`() {
    start(); shot("0-ana")
    rule.onNodeWithTag("home_buka").performTouchInput { down(center); up() }; pass(700)
    assertTrue(Sfx.BOING in platform.played)
    tap("play", 900)
    play("elma", "1"); tap("next", 900)
    play("top", "2"); tap("next", 900)
    play("balon", "3"); tap("next", 900); assertEquals(Screen.Play(3), game.screen)
    tap("album", 900); assertEquals(Screen.Album, game.screen); shot("4-album")
  }

  @Test fun `tam surumde albumdeki her resim acik`() {
    start(Screen.Album); shot("5-album-bos")
    game.levels.forEachIndexed { i, l -> rule.onNodeWithTag("album_list").performScrollToIndex(i); pass(100); rule.onNodeWithTag("level_${l.id}").assertHasClickAction() }
    rule.onNodeWithTag("album_list").performScrollToIndex(0); pass(100)
    tap("level_balon", 900); assertEquals(Screen.Play(2), game.screen)
    tap("home", 900); rule.onNodeWithTag("home_screen").assertIsDisplayed()
  }

  @Test fun `yeniden boya temiz kagit acar`() {
    start(Screen.Play(0)); play("elma", "x"); tap("again", 900)
    assertEquals(Screen.Play(0, 1), game.screen); assertTrue(!shown("color_kirmizi"))
    assertTrue("elma" in game.progress.done) // biten resim silinmez
  }

  protected fun sizes() { listOf("home", "album").forEach { rule.onNodeWithTag(it).assertIsDisplayed().assertWidthIsAtLeast(60.dp).assertHeightIsAtLeast(60.dp) } }
  @Config(qualifiers = "w320dp-h568dp-xhdpi") @Test fun `en kucuk iPhone ekranina sigar`() {
    start(); rule.onNodeWithTag("play").assertIsDisplayed(); shot("6-kucuk-ana"); tap("play", 900); sizes(); play("elma", "6")
    rule.onNodeWithTag("next").assertIsDisplayed()
  }
  @Config(qualifiers = "w320dp-h568dp-xhdpi") @Test fun `dort renk kucuk ekranda da basilacak buyuklukte`() {
    val i = book.levels.indexOfFirst { it.id == "tavsan" }; start(Screen.Play(i)); play("tavsan", "8")
    tap("again", 900); drawTraces("tavsan"); shot("8-dort-renk")
    game.levels[i].palette.forEach { rule.onNodeWithTag("color_$it").assertIsDisplayed().assertWidthIsAtLeast(60.dp).assertHeightIsAtLeast(60.dp) }
  }
  @Config(qualifiers = "w834dp-h1194dp-mdpi") @Test fun `iPad ekraninda duzgun`() {
    start(); shot("7-ipad-ana"); tap("play", 900); sizes(); play("elma", "7")
  }
}
