package akin.buka.ui

import akin.buka.Game
import akin.buka.Screen
import akin.buka.game.GameEvent
import akin.buka.game.OUTLINE
import akin.buka.game.Phase
import akin.buka.game.Session
import akin.buka.game.Sheet
import akin.buka.game.drawStill
import akin.buka.model.ART
import akin.buka.model.Level
import akin.buka.model.PathData
import akin.buka.platform.Sfx
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** Çocuk bu kadar durursa Buka yolu gösterir. */
private const val HINT_AFTER = 3500L
/** Parmak bu kadar durursa çizim sesi susar. */
private const val QUIET_AFTER = 140L

@Composable fun PlayScreen(game: Game, play: Screen.Play) = key(play) {
  val level = game.levels[play.index]
  val palette = remember { game.art.book.colors.mapValues { it.value.hex.hex() } }
  BoxWithConstraints(Modifier.fillMaxSize()) {
    Studio(level.ground.hex(), Modifier.fillMaxSize())
    val density = LocalDensity.current; val screenWidth = maxWidth
    // Kağıt: üst çubuk ve palet dışında kalan yere sığan en büyük kare
    val sheetDp = minOf(maxWidth - 24.dp, maxHeight - 330.dp, 760.dp)
    val px = with(density) { sheetDp.roundToPx() }.coerceIn(200, 1100)
    val sheet = remember(level.id) { Sheet(level, palette, px) }
    val s = remember(level.id) {
      Session(level, onPaint = sheet::paint, onEvent = { e -> when (e) {
        GameEvent.STROKE_END -> game.stroke(null)
        GameEvent.TRACE_DONE -> game.sfx(Sfx.LINE)
        GameEvent.REGION_DONE -> game.sfx(Sfx.REGION)
        GameEvent.LEVEL_DONE -> { game.stroke(null); game.sfx(Sfx.WIN) }
      } })
    }
    DisposableEffect(Unit) { onDispose { game.stroke(null) } }
    // Ses yalnızca parmak hareket ederken: durunca susar
    LaunchedEffect(s) { snapshotFlow { s.strokes }.collectLatest { n ->
      if (n == 0 || s.pen == null) return@collectLatest
      game.stroke(if (s.phase == Phase.TRACE) Sfx.PEN else Sfx.MARKER); delay(QUIET_AFTER); game.stroke(null)
    } }
    LaunchedEffect(s.phase) { if (s.phase == Phase.DONE) game.finish(level, s.finished.toMap()) }
    val done = s.phase == Phase.DONE
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        ToyButton(Icon.HOME, game.text.home, "home") { game.sfx(Sfx.TAP); game.screen = Screen.Home }
        TargetCard(game, level, palette, play.index + 1)
        ToyButton(Icon.GRID, game.text.album, "album") { game.sfx(Sfx.TAP); game.screen = Screen.Album }
      }
      BoxWithConstraints(Modifier.weight(1f).width(sheetDp), Alignment.BottomEnd) {
        // Kaplar bütün sırayı istediğinde Buka kağıdın üst kenarına oturur
        val seat = minOf(maxHeight, 118.dp)
        if (s.phase == Phase.COLOR && crowded(screenWidth, level.palette.size) && seat >= 64.dp)
          BukaView(game.art.buka, palette.getValue(s.color), Modifier.padding(end = 18.dp).size(seat).testTag("buka"), s.pen?.let { Offset(it.x / 500f - 1.6f, 1f) } ?: Offset(0f, 0f), happy = false, poke = s.finished.size)
      }
      SheetView(game, level, s, sheet, palette, Modifier.size(sheetDp).zIndex(1f))
      Spacer(Modifier.weight(1f))
      Tray(game, play, s, palette, done)
    }
    if (done) Confetti(palette.values.toList(), Modifier.fillMaxSize().zIndex(2f))
  }
}

@Composable private fun TargetCard(game: Game, level: Level, palette: Map<String, Color>, number: Int) {
  val paths = remember(level.id) { level.shapes.map { PathData(it.d).toPath() } }
  val shape = RoundedCornerShape(26.dp)
  Row(Modifier.clip(shape).background(Paper).border(4.dp, Ink, shape).padding(start = 14.dp, end = 10.dp, top = 5.dp, bottom = 5.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    Label("$number", 30.sp, Modifier.padding(top = 5.dp), Coral)
    Canvas(Modifier.size(58.dp).semantics { contentDescription = game.name(level) }) { inArt { drawStill(level, paths, palette, originalColors(level)); level.face?.let { drawFace(it, 1f) } } }
  }
}
fun originalColors(l: Level): Map<Int, String> = l.shapes.withIndex().filter { it.value.isRegion }.associate { it.index to it.value.renk!! }

@Composable private fun SheetView(game: Game, level: Level, s: Session, sheet: Sheet, palette: Map<String, Color>, modifier: Modifier) {
  val done = s.phase == Phase.DONE
  val lines by animateFloatAsState(if (s.phase == Phase.TRACE) 0f else 1f, tween(420))
  val awake by animateFloatAsState(if (done) 1f else 0f, if (done) spring(.4f, 200f) else tween(0))
  val floods = remember { mutableStateMapOf<Int, Animatable<Float, *>>() }
  for ((r, c) in s.finished.toMap()) key(r) { LaunchedEffect(r) {
    val a = Animatable(0f); floods[r] = a
    a.animateTo(1f, tween(520, easing = FastOutSlowInEasing)); sheet.fillRest(r, s.finished[r] ?: c); floods.remove(r)
  } }
  // İpucu: bir süre dokunulmazsa kalem yolu gösterir
  val hint = remember { Animatable(0f) }; var hinting by remember { mutableStateOf(false) }
  LaunchedEffect(s.lastTouch, s.phase, s.traceIndex) {
    hinting = false; if (done || s.pen != null) return@LaunchedEffect
    delay(if (s.phase == Phase.TRACE && s.traces[s.traceIndex].fraction == 0f) 900L else HINT_AFTER); hinting = true
    while (true) { hint.snapTo(0f); hint.animateTo(1f, tween(2400, easing = FastOutSlowInEasing)); delay(700) }
  }
  val card = RoundedCornerShape(34.dp)
  val guide = remember(level.id) { s.traces.map { it.points.toPath() } }
  val shine = remember(level.id) { level.shine?.let { PathData(it).toPath() } }
  val t = cycle(PERIOD[level.motion] ?: 1300); val slow = cycle(6000); val calm = LocalCalm.current
  val ground = level.ground.hex()
  Box(modifier) {
    Box(Modifier.fillMaxSize().clip(card).background(Paper).border(5.dp, Ink, card)) {
      if (awake > 0f) Canvas(Modifier.fillMaxSize().padding(5.dp).clip(RoundedCornerShape(29.dp)).graphicsLayer { alpha = awake.coerceIn(0f, 1f) }) { inArt { drawStage(level.motion, ground, if (level.motion == "cirp") slow else t) } }
    }
    Canvas(Modifier.fillMaxSize().padding(12.dp).testTag("sheet").semantics { contentDescription = "${game.text.sheet}: ${game.name(level)}" }
      .pointerInput(s) {
        fun art(p: Offset) = Offset(p.x / size.width * ART, p.y / size.height * ART)
        awaitPointerEventScope { while (true) {
          val e = awaitPointerEvent()
          for (c in e.changes) { when {
            c.changedToDown() -> s.down(c.id.value, art(c.position))
            c.changedToUp() -> s.up(c.id.value)
            c.pressed && c.positionChanged() -> { c.historical.forEach { s.move(c.id.value, art(it.position)) }; s.move(c.id.value, art(c.position)) }
          }; c.consume() }
        } }
      }) {
      s.tick // Canvas yeniden çizilsin
      val k = size.width / ART
      fun art(block: DrawScope.() -> Unit) = withTransform({ scale(k, k, Offset.Zero) }) { block() }
      val m = if (done && !calm) motion(level.motion, t, awake) else Motion()
      withTransform({ translate(m.dx * k, m.dy * k); rotate(m.turn, Offset(500f * k, m.pivot * k)); scale(m.sx, m.sy, Offset(500f * k, 880f * k)) }) {
        with(sheet) { draw(lines, floods.map { (r, a) -> Triple(r, palette.getValue(s.finished[r] ?: level.palette[0]), (s.floodFrom[r] ?: Offset(500f, 500f)) to a.value as Float) }) }
        art {
          if (s.phase == Phase.TRACE) drawTraces(s, guide)
          else { level.face?.let { drawFace(it, awake, lines) }; if (awake > 0f && shine != null) drawPath(shine, Color.White, .75f * awake.coerceIn(0f, 1f), Stroke(34f, cap = StrokeCap.Round)) }
        }
      }
      art {
        val pen = s.pen
        if (pen != null) drawMarker(pen, if (s.phase == Phase.TRACE) Ink.tint(.25f) else palette.getValue(s.color))
        else if (hinting && !done) drawHint(s, palette, hint.value)
      }
    }
  }
}

private fun List<Offset>.toPath() = Path().also { p -> forEachIndexed { i, o -> if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y) } }

private fun DrawScope.drawTraces(s: Session, guide: List<Path>) {
  val solid = Stroke(OUTLINE, cap = StrokeCap.Round, join = StrokeJoin.Round)
  for (i in 0 until s.traceIndex) drawPath(guide[i], Ink, style = solid)
  val g = s.traces[s.traceIndex]
  drawPath(guide[s.traceIndex], Sun.copy(alpha = .38f), style = Stroke(74f, cap = StrokeCap.Round, join = StrokeJoin.Round))
  drawPath(guide[s.traceIndex], Ink.copy(alpha = .5f), style = Stroke(15f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 36f))))
  // Üstünden geçilen parçalar mürekkebe dönüşür
  val ink = Path(); var open = false
  g.points.forEachIndexed { i, p -> if (g.covered[i]) { if (open) ink.lineTo(p.x, p.y) else { ink.moveTo(p.x, p.y); ink.lineTo(p.x + .1f, p.y); open = true } } else open = false }
  drawPath(ink, Ink, style = solid)
}

private fun DrawScope.drawHint(s: Session, palette: Map<String, Color>, t: Float) {
  val fade = (minOf(t, 1f - t) * 8f).coerceIn(0f, 1f) * .92f
  if (s.phase == Phase.TRACE) {
    val g = s.traces[s.traceIndex]; val gap = g.nextGap(); val i = gap.first + ((gap.last - gap.first) * t).toInt()
    drawMarker(g.points[i], Ink.tint(.25f), alpha = fade)
  } else {
    val r = s.suggestion() ?: return
    drawMarker(s.grid.center(r) + Offset(wave(t, 3f) * 62f, (t - .5f) * 90f), palette.getValue(s.color), alpha = fade)
  }
}

private class Motion(val dx: Float = 0f, val dy: Float = 0f, val turn: Float = 0f, val sx: Float = 1f, val sy: Float = 1f, val pivot: Float = 510f)
private val PERIOD = mapOf("uc" to 5200, "yuru" to 1500, "yuz" to 3400, "don" to 4200, "sallan" to 2600, "dalga" to 3200, "sur" to 2400, "cirp" to 1100, "parla" to 2200)
/** Biten resmin canlanması. Yeni hareket eklerken adı resimler.py içindeki `canlan` ile aynı olmalı. */
private fun motion(kind: String, t: Float, a: Float): Motion = when (kind) {
  "zipla" -> { val up = abs(wave(t, 1f)); val sq = (1f - up) * .09f * a; Motion(dy = -up * 95f * a, turn = wave(t) * 5f * a, sx = 1f + sq, sy = 1f - sq) }
  "sek" -> { val up = abs(wave(t, .5f)); val near = (1f - up * 3f).coerceAtLeast(0f) * .13f * a; Motion(dy = (30f - up * 175f) * a, sx = (1f + near) * (1f - .12f * a), sy = (1f - near) * (1f - .12f * a), turn = wave(t) * 7f * a) }
  "uc" -> Motion(dx = wave(t) * 34f * a, dy = -wave(t, 2f) * 26f * a, turn = wave(t + .2f) * 4f * a)
  "yuru" -> Motion(dx = wave(t) * 46f * a, dy = -abs(wave(t, 1f)) * 26f * a, turn = wave(t) * 8f * a, pivot = 900f)
  "sur" -> Motion(dx = wave(t) * 70f * a, dy = -abs(wave(t * 4f)) * 12f * a, turn = -wave(t, 1f) * 2.5f * a, pivot = 860f)
  "yuz" -> Motion(dx = wave(t) * 44f * a, dy = wave(t, 2f) * 30f * a, turn = wave(t + .15f) * 7f * a)
  "don" -> { val k = 1f + wave(t, 2f) * .04f * a; Motion(turn = wave(t) * 22f * a, sx = k, sy = k) }
  "sallan" -> Motion(turn = wave(t) * 8f * a, pivot = 920f)
  "dalga" -> Motion(dy = wave(t, 2f) * 16f * a, turn = wave(t) * 6f * a, pivot = 860f)
  "cirp" -> Motion(dy = -wave(t) * 34f * a, sx = 1f - (.5f + wave(t, 2f) * .5f) * .16f * a)
  "parla" -> { val k = 1f + wave(t) * .03f * a; Motion(dy = -(1f + wave(t)) * 12f * a, sx = k, sy = k) }
  else -> Motion()
}

private fun DrawScope.drawStage(kind: String, ground: Color, t: Float) {
  drawRect(ground.tint(.35f), Offset(-200f, -200f), Size(1400f, 1400f))
  if (kind == "yuz") {
    drawRect(Color(0xFF5CC8F2), Offset(-200f, -200f), Size(1400f, 1400f), .45f)
    for ((x, y, r) in listOf(Triple(110f, 0f, 30f), Triple(230f, .45f, 20f), Triple(900f, .25f, 34f), Triple(820f, .7f, 22f), Triple(520f, .85f, 18f))) {
      val c = Offset(x + wave(t, 2f) * 10f, 1050f - ((t + y) % 1f) * 1150f); drawCircle(Color.White.copy(alpha = .55f), r, c); drawCircle(Color.White, r, c, style = Stroke(7f))
    }
    val sand = Path().apply { moveTo(-60f, 910f); cubicTo(250f, 860f, 700f, 950f, 1060f, 890f); lineTo(1060f, 1100f); lineTo(-60f, 1100f); close() }
    drawPath(sand, Color(0xFFFFE08A)); drawPath(sand, Ink, style = Stroke(14f))
  } else if (kind == "dalga" || kind == "parla" || kind == "don") {
    drawCloud(Offset(150f + wave(t) * 14f, 190f), 130f); drawCloud(Offset(860f - wave(t) * 14f, if (kind == "dalga") 300f else 130f), 110f)
    if (kind == "dalga") drawRect(Color(0xFF7CC4FF), Offset(-200f, 850f), Size(1400f, 400f))
  } else if (kind == "uc" || kind == "cirp") {
    if (kind == "uc") drawCircle(Sun, 88f, Offset(850f, 150f))
    for ((x, y, s) in listOf(Triple(130f, 0f, 130f), Triple(860f, .38f, 150f), Triple(160f, .62f, 110f), Triple(760f, .84f, 95f))) drawCloud(Offset(x, (((t + y) % 1f)) * 1300f - 150f), s)
  } else {
    drawCircle(Color.White.copy(alpha = .55f), 420f, Offset(500f, 480f))
    val hill = Path().apply { moveTo(-60f, 850f); cubicTo(250f, 790f, 750f, 790f, 1060f, 850f); lineTo(1060f, 1100f); lineTo(-60f, 1100f); close() }
    drawPath(hill, if (kind == "sek") Color(0xFFFFE08A) else Color(0xFF7ADB8D)); drawPath(hill, Ink, style = Stroke(14f))
    val up = if (kind == "sek") abs(wave(t, .5f)) else abs(wave(t, 1f)); val w = 420f * (1f - up * .35f)
    drawOval(Ink.copy(alpha = .2f), Offset(500f - w / 2, 872f), Size(w, 50f))
  }
}

private val PARTY = listOf("yesil", "mavi", "pembe", "sari", "mor", "turuncu")

private fun trayWidth(screen: Dp) = (screen - 8.dp).coerceAtMost(620.dp)
private fun bukaWidth(tray: Dp) = minOf(150.dp, tray * .34f)
/** Buka'nın yanında iki sıraya bölünmüş kaplar 60 dp altına düşüyorsa kaplar tam genişliğe yayılır. */
private fun crowded(screen: Dp, colors: Int): Boolean { val w = trayWidth(screen); return (w - bukaWidth(w)) / ((colors + 1) / 2) < 66.dp }

@Composable private fun Tray(game: Game, play: Screen.Play, s: Session, palette: Map<String, Color>, done: Boolean) {
  BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 4.dp).height(176.dp), Alignment.Center) {
    val screen = maxWidth + 8.dp; val wide = trayWidth(screen); val buka = bukaWidth(wide)
    val spread = s.phase == Phase.COLOR && crowded(screen, s.level.palette.size)
    Row(Modifier.width(wide).align(Alignment.BottomCenter), Arrangement.SpaceBetween, Alignment.Bottom) {
      val pen = s.pen
      // Kutlarken neşeli renkler arasında gezer
      val party = PARTY[(cycle(PARTY.size * 700) * PARTY.size).toInt() % PARTY.size]
      val skin = palette.getValue(when (s.phase) { Phase.TRACE -> "yesil"; Phase.COLOR -> s.color; Phase.DONE -> party })
      val look = if (pen != null) Offset(pen.x / 500f - .4f, -1f) else if (done) Offset(.3f, -.6f) else Offset(0f, 0f)
      if (!spread) Box(Modifier.size(buka)) { BukaView(game.art.buka, skin, Modifier.fillMaxSize().testTag("buka"), look, happy = done, poke = s.finished.size + s.traceIndex) }
      Box(Modifier.weight(1f).height(150.dp), Alignment.Center) {
        if (done) Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Bottom) {
          ToyButton(Icon.AGAIN, game.text.again, "again", 68.dp) { game.sfx(Sfx.TAP); game.screen = play.copy(round = play.round + 1) }
          Pulse { ToyButton(Icon.NEXT, game.text.next, "next", 104.dp, Coral) { game.sfx(Sfx.TAP); game.after(play.index) } }
        } else if (s.phase == Phase.COLOR) Pots(game, s, palette)
      }
    }
  }
}

@Composable fun Pulse(content: @Composable () -> Unit) { val t = cycle(1100); Box(Modifier.graphicsLayer { val k = 1f + wave(t) * .035f; scaleX = k; scaleY = k }) { content() } }

/** Boya kapları: sığarsa tek, sığmazsa iki sıra. Küçük telefonda aralık daralır, kap 60 dp altına düşmez. */
@Composable private fun Pots(game: Game, s: Session, palette: Map<String, Color>) = BoxWithConstraints(contentAlignment = Alignment.Center) {
  // Kaplar 60 dp altına düşecekse iki sıraya bölünür
  val list = s.level.palette; val per = if ((maxWidth + 6.dp) / list.size >= 66.dp) list.size else (list.size + 1) / 2
  val gap = if ((maxWidth - 6.dp * (per - 1)) / per < 60.dp) 3.dp else 6.dp
  val pot: Dp = minOf((maxWidth - gap * (per - 1)) / per, if (per == list.size) 92.dp else 72.dp)
  val want = s.suggestion()?.let { s.level.shapes[it].renk }
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { list.chunked(per).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(gap)) { row.forEach { id ->
    Pot(palette.getValue(id), s.color == id, want == id && s.color != id, pot, game.colorName(id), "color_$id") { s.pick(id); game.sfx(Sfx.BOING) }
  } } } }
}

private val blot by lazy { PathData("M500 60C610 40 640 120 740 130C860 140 930 230 910 340C895 420 960 470 950 570C940 690 850 710 810 790C760 890 660 940 560 910C480 885 430 950 330 915C220 880 220 780 150 710C70 630 40 540 90 440C125 365 90 290 160 200C240 110 330 170 400 110C430 85 460 65 500 60Z").toPath() }

@Composable private fun Pot(color: Color, on: Boolean, nudge: Boolean, size: Dp, label: String, tag: String, onClick: () -> Unit) {
  val lift by animateFloatAsState(if (on) 1f else 0f, spring(.38f, 380f)); val t = cycle(900)
  Canvas(Modifier.size(size).testTag(tag).semantics { contentDescription = label; role = Role.RadioButton; selected = on; onClick { onClick(); true } }
    .pointerInput(label) { awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); if (e.changes.any { it.changedToDown() }) onClick(); e.changes.forEach { it.consume() } } } }) {
    inArt { val k = .8f + lift * .16f + if (nudge) wave(t) * .035f else 0f
      withTransform({ scale(k, k, Offset(500f, 500f)); translate(0f, -lift * 26f) }) {
        withTransform({ translate(0f, 62f) }) { drawPath(blot, Ink); drawPath(blot, Ink, style = Stroke(56f, join = StrokeJoin.Round)) }
        drawPath(blot, color); drawPath(blot, Ink, style = Stroke(56f, join = StrokeJoin.Round))
        drawArc(Color.White, 195f, 62f, false, Offset(215f, 215f), Size(560f, 560f), .75f, Stroke(62f, cap = StrokeCap.Round))
        if (lift > .3f) { val c = Path().apply { moveTo(340f, 530f); lineTo(460f, 650f); lineTo(690f, 400f) }
          drawPath(c, Ink, style = Stroke(150f, cap = StrokeCap.Round, join = StrokeJoin.Round)); drawPath(c, Color.White, style = Stroke(78f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
      } }
  }
}
