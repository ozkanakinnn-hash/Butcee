package akin.buka

import akin.buka.game.GameEvent
import akin.buka.game.PaintGrid
import akin.buka.game.Phase
import akin.buka.game.Session
import akin.buka.model.PathData
import akin.buka.model.contains
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameTest {
  /** Her resim için geçerli kurallar: yeni seviye eklenince kendiliğinden denetlenir. */
  @Test fun `her seviye tutarli`() {
    assertEquals(100, book.levels.size); assertEquals("adlar tekrar etmez", 200, book.levels.map { it.tr }.toSet().size + book.levels.map { it.en }.toSet().size)
    assertEquals(book.levels.size, book.levels.map { it.id }.toSet().size)
    for (l in book.levels) {
      assertTrue(l.id, l.tr.isNotBlank() && l.en.isNotBlank())
      val n = book.levels.indexOf(l) + 1; val colors = listOf(2..3, 4..5, 6..6, 7..7, 8..8, 9..9, 10..10)[(n - 1) / 15] // her 15 resimde bir kademe
      assertTrue("${l.id}: $n. seviyede ${l.palette.size} renk olmaz", l.palette.size in colors)
      l.palette.forEach { assertNotNull("${l.id}: $it rengi tanımsız", book.colors[it]) }
      assertEquals("${l.id}: palet ile resimdeki renkler aynı olmalı", l.palette.toSet(), l.regions.map { it.renk }.toSet())
      l.traces.forEach { t -> assertTrue("${l.id}: $t izi yok", l.shapes.any { it.ad == t }) }
      assertTrue(l.id, l.motion in setOf("zipla", "sek", "uc", "yuru", "yuz", "don", "sallan", "dalga", "cirp", "parla", "sur"))
      val g = PaintGrid(l)
      l.shapes.indices.filter { l.shapes[it].isRegion }.forEach { assertTrue("${l.id}: ${l.shapes[it].ad} görünmüyor", g.fraction(it) == 0f) }
      l.shapes.forEach { s -> PathData(s.d).flatten().flatten().forEach { assertTrue("${l.id}: ${s.ad} kağıttan taşıyor $it", it.x in 25f..975f && it.y in 25f..975f) } }
    }
  }

  @Test fun `her seviye karalayarak bitirilebilir`() {
    for (l in book.levels) {
      val events = ArrayList<GameEvent>(); val s = Session(l, { events += it })
      repeat(l.traces.size) { scribble().forEachIndexed { i, (a, b) -> s.down(i.toLong(), a); s.move(i.toLong(), b); s.up(i.toLong()) } }
      assertEquals(l.id, Phase.COLOR, s.phase)
      for (r in s.regionIds) {
        val poly = PathData(l.shapes[r].d).flatten()
        s.pick(l.shapes[r].renk!!)
        var y = 10f
        while (y < 1000f && r !in s.finished) { var x = 10f; while (x < 1000f && r !in s.finished) { if (poly.contains(x, y)) { s.down(0, Offset(x, y)); s.up(0) }; x += 30f }; y += 30f }
        assertTrue("${l.id}: ${l.shapes[r].ad} bitirilemiyor (${s.grid.fraction(r)})", r in s.finished)
      }
      assertEquals(Phase.DONE, s.phase)
      assertEquals(1, events.count { it == GameEvent.LEVEL_DONE }); assertEquals(l.traces.size, events.count { it == GameEvent.TRACE_DONE })
    }
  }

  private fun coloring(id: String, paint: (Int, String, Offset, Offset) -> Unit = { _, _, _, _ -> }): Session {
    val l = book.levels.first { it.id == id }; val s = Session(l, {}, paint)
    s.traces.forEach { t -> t.points.forEachIndexed { i, p -> if (s.phase == Phase.TRACE) { s.down(9, p); s.up(9) } } }
    assertEquals(Phase.COLOR, s.phase); return s
  }

  @Test fun `boya baslanan bolgeden tasmaz`() {
    val painted = HashSet<Int>(); val s = coloring("elma") { r, _, _, _ -> painted += r }
    s.down(1, Offset(500f, 600f)); s.move(1, Offset(680f, 180f)); s.move(1, Offset(500f, 600f)); s.up(1) // gövdeden yaprağa kayan parmak
    assertEquals(1, painted.size); assertEquals("govde", s.level.shapes[painted.first()].ad)
  }

  @Test fun `parmak cizginin az disina basinca da boyar, uzaga basinca boyamaz`() {
    val s = coloring("elma")
    assertNotNull(s.grid.regionAt(Offset(135f, 520f))); assertNull(s.grid.regionAt(Offset(40f, 960f)))
  }

  @Test fun `biten bolgeye yeniden dokunmak komsuyu boyamaz`() {
    // Merkez başka bölgeye düşüyorsa parça çok dardır: çocuk onu bulamaz. Hepsi birden listelenir.
    val bad = book.levels.flatMap { l -> val g = PaintGrid(l); l.shapes.indices.filter { l.shapes[it].isRegion && g.regionAt(g.center(it), setOf(it)) != it }.map { "${l.id}: ${l.shapes[it].ad}" } }
    assertEquals(emptyList<String>(), bad)
  }

  @Test fun `istenen her renk kabul edilir ve ceza yoktur`() {
    val s = coloring("elma"); s.pick("yesil"); val body = s.level.shapes.indexOfFirst { it.ad == "govde" }
    scribble(60f).forEach { (a, b) -> s.down(1, Offset(500f, 600f)); s.move(1, a); s.move(1, b); s.up(1) }
    assertEquals("yesil", s.finished[body])
  }

  @Test fun `iki parmak birbirini bozmaz`() {
    val seen = HashSet<Int>(); val s = coloring("balon") { r, _, _, _ -> seen += r }
    s.down(1, Offset(260f, 350f)); s.down(2, Offset(500f, 300f)); s.move(1, Offset(270f, 380f)); s.move(2, Offset(510f, 330f)); s.up(1); assertNotNull(s.pen); s.up(2); assertNull(s.pen)
    assertEquals(2, seen.size)
  }

  @Test fun `iz surme sirasinda erken bitmez`() {
    val s = Session(book.levels.first()); val p = s.traces[0].points
    p.take(p.size / 2).forEach { s.down(1, it); s.up(1) }
    assertEquals(Phase.TRACE, s.phase); assertEquals(0, s.traceIndex); assertFalse(s.traces[0].done)
  }

  @Test fun `ilerleme kaydedilir ve bozuk kayit oyunu durdurmaz`() {
    val f = FakePlatform(); val g = Game(f, art); g.finish(g.levels[0], mapOf(0 to "mavi"))
    assertEquals("mavi", Game(f, art).progress.done["elma"]!![0])
    g.playNext(); assertEquals(Screen.Play(1), g.screen)
    f.files["ilerleme.json"] = "{bozuk"; assertTrue(Game(f, art).progress.done.isEmpty())
  }

  @Test fun `ilk on resim acik, sonrasi tam surumle acilir ve bir daha kilitlenmez`() {
    val f = FakePlatform(); val g = Game(f, art)
    assertEquals(FREE, g.levels.indices.count { g.isOpen(it) }); assertEquals(0, g.albumStart)
    g.after(FREE - 1); assertEquals(Screen.More, g.screen)
    g.levels.take(FREE).forEach { g.finish(it, emptyMap()) }; g.playNext(); assertEquals(Screen.Album, g.screen) // çocuk her seferinde satış ekranına düşmez
    f.shop.listener.onOwned(); assertTrue(g.levels.indices.all { g.isOpen(it) }); g.playNext(); assertEquals(Screen.Play(FREE), g.screen); assertEquals(FREE - 2, g.albumStart)
    assertTrue("internet olmadan da açık kalmalı", Game(f, art).isOpen(FREE + 5))
    // Önceden boyanmış resim satın alma kaydı kaybolsa bile açık
    val old = FakePlatform().also { it.files["ilerleme.json"] = """{"done":{"${art.book.levels[15].id}":{}}}""" }
    Game(old, art).let { assertTrue(it.isOpen(15)); assertFalse(it.isOpen(16)) }
  }

  @Test fun `ebeveyn kapisi yanlis cevapta acilmaz`() {
    val f = FakePlatform(); val g = Game(f, art); g.openGate()
    repeat(20) { assertFalse(g.answer(g.gate.first * g.gate.second + 1)); assertEquals(Screen.Gate, g.screen) }
    assertTrue(g.answer(g.gate.first * g.gate.second)); assertEquals(Screen.Offer, g.screen)
  }

  @Test fun `satin alma sonuclari`() {
    val f = FakePlatform(); val g = Game(f, art)
    g.buy(); assertEquals("fiyat yokken önce fiyat istenir", listOf("refresh"), f.shop.calls)
    f.shop.listener.onPrice("₺129,99"); g.buy(); g.buy(); assertEquals("çift dokunuş iki kez satın almaz", listOf("refresh", "buy"), f.shop.calls)
    f.shop.listener.onEnded(akin.buka.platform.ShopNote.CANCELLED); assertNull(g.note); assertFalse(g.busy || g.progress.full)
    g.restore(); f.shop.listener.onEnded(akin.buka.platform.ShopNote.NOTHING); assertEquals(akin.buka.platform.ShopNote.NOTHING, g.note); assertFalse(g.progress.full)
  }

  @Test fun `ses kapaliyken hicbir sey calmaz`() {
    val f = FakePlatform("en"); val g = Game(f, art); g.toggleSound(); f.played.clear()
    g.sfx(akin.buka.platform.Sfx.TAP); g.stroke(akin.buka.platform.Sfx.PEN)
    assertTrue(f.played.isEmpty() && !f.looping); assertEquals("Play", g.text.play)
  }
}
