package akin.buka.ui

import akin.buka.FREE
import akin.buka.Game
import akin.buka.Screen
import akin.buka.game.drawStill
import akin.buka.model.Level
import akin.buka.model.PathData
import akin.buka.platform.Sfx
import akin.buka.platform.ShopNote
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val panel = RoundedCornerShape(30.dp)

@Composable private fun Picture(game: Game, l: Level, turn: Float, modifier: Modifier) {
  val paths = remember(l.id) { l.shapes.map { PathData(it.d).toPath() } }; val palette = remember { game.art.book.colors.mapValues { it.value.hex.hex() } }
  Box(modifier.rotate(turn).aspectRatio(1f).clip(RoundedCornerShape(22.dp)).background(l.ground.hex()).border(4.dp, Ink, RoundedCornerShape(22.dp)).padding(8.dp)) {
    Canvas(Modifier.fillMaxSize()) { inArt { drawStill(l, paths, palette, originalColors(l)); l.face?.let { drawFace(it, 1f) } } }
  }
}
/** Tam Sürüm'deki resimlerden üç örnek. */
@Composable private fun Samples(game: Game) {
  val locked = game.levels.drop(FREE); val pick = remember { listOf(1, locked.size / 2, locked.size - 1).mapNotNull { locked.getOrNull(it) } }
  Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { pick.forEachIndexed { i, l -> Picture(game, l, (i - 1) * 5f, Modifier.weight(1f)) } }
}

/** Çocuk ekranı + ebeveyn kapısı. Fiyat ve satın alma burada görünmez (App Store 1.3). */
@Composable fun MoreScreen(game: Game, gateOnly: Boolean = false) = BoxWithConstraints(Modifier.fillMaxSize().testTag("more_screen")) {
  val small = maxHeight < 700.dp // küçük telefonda düğmeler kaydırmadan görünsün
  Jungle(Modifier.fillMaxSize(), .84f)
  var asking by remember { mutableStateOf(gateOnly) }
  Column(Modifier.fillMaxSize().safeDrawingPadding().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
      if (asking) ToyButton(Icon.BACK, game.text.back, "gate_back") { game.sfx(Sfx.TAP); if (gateOnly) game.screen = Screen.Album else asking = false }
      else ToyButton(Icon.HOME, game.text.home, "home") { game.sfx(Sfx.TAP); game.screen = Screen.Home }
    }
    if (asking) Gate(game, Modifier.weight(1f)) else Column(Modifier.weight(1f).widthIn(max = 440.dp).testTag("scroll").verticalScroll(rememberScrollState()), Arrangement.spacedBy(if (small) 9.dp else 16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
      Label(game.text.more, if (small) 27.sp else 32.sp)
      Samples(game)
      BukaView(game.art.buka, game.art.book.colors.getValue("yesil").hex.hex(), Modifier.size(if (small) 96.dp else 150.dp), happy = true)
      Pulse { ToyButton(Icon.GRID, game.text.myPictures, "more_album", if (small) 80.dp else 96.dp, Coral) { game.sfx(Sfx.TAP); game.screen = Screen.Album } }
      TextButton(game.text.callGrownUp, "grown_ups", color = Paper, size = 18.sp) { game.sfx(Sfx.TAP); asking = true }
    }
  }
}

@Composable private fun Gate(game: Game, modifier: Modifier) {
  var typed by remember { mutableStateOf("") }; var wrong by remember { mutableStateOf(false) }
  fun type(d: Int) { game.sfx(Sfx.TAP); typed += d; if (typed.length == 2) { wrong = !game.answer(typed.toInt()); typed = "" } }
  Column(modifier.widthIn(max = 340.dp).testTag("scroll").verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
    Label(game.text.grownUps, 30.sp); Label(if (wrong) game.text.gateWrong else game.text.gateHelp, 18.sp)
    Label("${game.gate.first} × ${game.gate.second} = ${typed.padEnd(2, '?')}", 40.sp, Modifier.testTag("gate_question").padding(vertical = 6.dp))
    for (row in listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9), listOf(-1, 0))) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) { row.forEach { d ->
      if (d < 0) TextButton(game.text.delete, "key_delete", Modifier.weight(2.1f), Mint, 20.sp) { typed = typed.dropLast(1) } else TextButton("$d", "key_$d", Modifier.weight(1f), Paper, 26.sp) { type(d) }
    } }
  }
}

/** Büyüklere: ne açılır, kaç para, geri yükleme. Fiyat mağazadan gelir, koda yazılmaz. */
@Composable fun OfferScreen(game: Game) = Box(Modifier.fillMaxSize().testTag("offer_screen")) {
  Jungle(Modifier.fillMaxSize(), .84f)
  val t = game.text; val full = game.progress.full
  Column(Modifier.fillMaxSize().safeDrawingPadding().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Row(Modifier.fillMaxWidth()) { ToyButton(Icon.BACK, t.back, "offer_back") { game.sfx(Sfx.TAP); game.screen = Screen.Album } }
    Column(Modifier.weight(1f).widthIn(max = 440.dp).testTag("scroll").verticalScroll(rememberScrollState()), Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
      Label(t.full, 34.sp); Samples(game)
      if (full) { Label(t.thanks, 24.sp, Modifier.testTag("thanks")); TextButton(t.keepColoring, "keep_coloring", Modifier.fillMaxWidth()) { game.sfx(Sfx.TAP); game.playNext() } }
      else {
        Column(Modifier.fillMaxWidth().clip(panel).background(Paper).border(4.dp, Ink, panel).padding(horizontal = 18.dp, vertical = 14.dp), Arrangement.spacedBy(9.dp)) {
          (t.fullList(game.levels.size) + t.freeStays(FREE)).forEach { line -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Tick(); Label(line, 16.sp, Modifier.weight(1f).padding(top = 3.dp), align = TextAlign.Start) } }
        }
        val failed = game.note == ShopNote.FAILED && game.price == null
        TextButton(when { game.busy -> t.wait; game.price != null -> t.buy(game.price!!); failed -> t.retry; else -> t.loading }, "buy", Modifier.fillMaxWidth()) { game.buy() }
        val note = when (game.note) { ShopNote.WAITING -> t.noteWaiting; ShopNote.NOTHING -> t.noteNothing; ShopNote.FAILED -> t.noteFailed; else -> null }
        if (note != null) Label(note, 16.sp, Modifier.testTag("shop_note").fillMaxWidth().clip(panel).background(Paper).padding(horizontal = 16.dp, vertical = 10.dp))
        TextButton(t.restore, "restore", color = Paper, size = 17.sp) { game.restore() }
      }
      TextButton(t.privacy, "privacy", color = Paper, size = 17.sp) { game.platform.openUrl(t.privacyUrl) }
    }
  }
  if (full) Confetti(remember { game.art.book.colors.values.map { it.hex.hex() } }, Modifier.fillMaxSize())
}

@Composable private fun Tick() = Canvas(Modifier.size(24.dp)) {
  val s = size.width; val p = Path().apply { moveTo(s * .12f, s * .55f); lineTo(s * .4f, s * .82f); lineTo(s * .9f, s * .2f) }
  drawPath(p, Ink, style = Stroke(s * .3f, cap = StrokeCap.Round, join = StrokeJoin.Round)); drawPath(p, androidx.compose.ui.graphics.Color(0xFF4CBF4B), style = Stroke(s * .16f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
