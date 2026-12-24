package akin.buka.ui

import akin.buka.game.OUTLINE
import akin.buka.model.ART
import akin.buka.model.FaceDef
import akin.buka.resources.Res
import akin.buka.resources.grandstander_600
import akin.buka.resources.grandstander_800
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font

val Ink = Color(0xFF22284A)
val Sun = Color(0xFFFFCB2E)
val Coral = Color(0xFFFF6B4A)
val Mint = Color(0xFF8FE3CB)
val Paper = Color(0xFFFFFFFF)

fun String.hex() = Color(0xFF000000 or removePrefix("#").toLong(16))
fun Color.dim(t: Float = .22f) = androidx.compose.ui.graphics.lerp(this, Ink, t)
fun Color.tint(t: Float = .5f) = androidx.compose.ui.graphics.lerp(this, Color.White, t)

/** Sistem "hareketi azalt" ayarı açıksa sallanma, konfeti ve uçuşma durur. */
val LocalCalm = staticCompositionLocalOf { false }

@Composable fun bukaFont() = FontFamily(Font(Res.font.grandstander_600, FontWeight.SemiBold), Font(Res.font.grandstander_800, FontWeight.ExtraBold))

@Composable fun Label(text: String, size: TextUnit = 24.sp, modifier: Modifier = Modifier, color: Color = Ink, align: TextAlign = TextAlign.Center) =
  BasicText(text, modifier, TextStyle(color = color, fontSize = size, lineHeight = size * 1.1f, fontWeight = FontWeight.ExtraBold, fontFamily = bukaFont(), textAlign = align), maxLines = 3)

enum class Icon { PLAY, HOME, GRID, SOUND, MUTE, AGAIN, NEXT, BACK, LOCK }

/** Basınca içeri gömülen oyuncak düğme. En küçüğü 60 dp: küçük parmaklar için. */
@Composable fun ToyButton(icon: Icon, label: String, tag: String, size: Dp = 64.dp, color: Color = Paper, wide: Float = 1f, modifier: Modifier = Modifier, onClick: () -> Unit) {
  var down by remember { mutableStateOf(false) }
  val sink by animateFloatAsState(if (down) 1f else 0f, spring(stiffness = 1800f))
  val click by rememberUpdatedState(onClick)
  val depth = size * .09f; val shape = RoundedCornerShape(size * .34f); val line = (size * .055f).coerceAtLeast(3.dp)
  Box(modifier.testTag(tag).size(size * wide, size + depth)
    .semantics(mergeDescendants = true) { contentDescription = label; role = Role.Button; onClick { click(); true } }
    .pointerInput(Unit) { detectTapGestures(onPress = { down = true; tryAwaitRelease(); down = false }, onTap = { click() }) }) {
    Box(Modifier.offset(y = depth).size(size * wide, size).clip(shape).background(Ink))
    Box(Modifier.offset(y = depth * sink).size(size * wide, size).clip(shape).background(color).border(line, Ink, shape), Alignment.Center) {
      Canvas(Modifier.size(size * .52f)) { icon(icon, if (color == Paper) Ink else Color.White) }
    }
  }
}

/** Yazılı düğme; yalnızca büyüklere ait ekranlarda kullanılır. */
@Composable fun TextButton(text: String, tag: String, modifier: Modifier = Modifier, color: Color = Sun, size: TextUnit = 24.sp, onClick: () -> Unit) {
  var down by remember { mutableStateOf(false) }; val click by rememberUpdatedState(onClick)
  val sink by animateFloatAsState(if (down) 1f else 0f, spring(stiffness = 1800f)); val shape = RoundedCornerShape(24.dp)
  Box(modifier.testTag(tag).semantics(mergeDescendants = true) { role = Role.Button; onClick { click(); true } }
    .pointerInput(Unit) { detectTapGestures(onPress = { down = true; tryAwaitRelease(); down = false }, onTap = { click() }) }
    .drawBehind { drawRoundRect(Ink, Offset(0f, 6.dp.toPx()), this.size.copy(height = this.size.height - 6.dp.toPx()), CornerRadius(24.dp.toPx())) }.padding(bottom = 6.dp)) {
    Box(Modifier.offset(y = 6.dp * sink).fillMaxWidth().heightIn(min = 60.dp).clip(shape).background(color).border(4.dp, Ink, shape).padding(horizontal = 18.dp, vertical = 10.dp), Alignment.Center) { Label(text, size, Modifier.padding(top = 4.dp)) }
  }
}

/** Kilit rozeti (albüm). */
@Composable fun LockBadge(modifier: Modifier = Modifier, size: Dp = 40.dp) = Box(modifier.size(size).clip(RoundedCornerShape(50)).background(Sun).border(3.5.dp, Ink, RoundedCornerShape(50)), Alignment.Center) { Canvas(Modifier.size(size * .5f)) { icon(Icon.LOCK, Ink) } }

private fun DrawScope.icon(i: Icon, c: Color) {
  val s = size.width; fun o(x: Float, y: Float) = Offset(x * s, y * s)
  val outlined = c == Color.White
  fun shape(p: Path) { if (outlined) drawPath(p, Ink, style = Stroke(s * .26f, join = StrokeJoin.Round)); drawPath(p, c, style = Stroke(s * .08f, join = StrokeJoin.Round)); drawPath(p, c) }
  fun line(p: Path) { if (outlined) drawPath(p, Ink, style = Stroke(s * .34f, cap = StrokeCap.Round, join = StrokeJoin.Round)); drawPath(p, c, style = Stroke(s * .15f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
  fun poly(vararg v: Float, close: Boolean = true) = Path().apply { moveTo(v[0] * s, v[1] * s); for (k in 2 until v.size step 2) lineTo(v[k] * s, v[k + 1] * s); if (close) close() }
  when (i) {
    Icon.PLAY -> shape(poly(.24f, .1f, .88f, .5f, .24f, .9f))
    Icon.NEXT -> line(poly(.1f, .5f, .88f, .5f, .56f, .18f, .88f, .5f, .56f, .82f, close = false))
    Icon.BACK -> line(poly(.9f, .5f, .12f, .5f, .44f, .18f, .12f, .5f, .44f, .82f, close = false))
    Icon.LOCK -> {
      drawArc(c, 180f, 180f, false, o(.26f, .08f), Size(s * .48f, s * .6f), style = Stroke(s * .13f, cap = StrokeCap.Round))
      drawRoundRect(c, o(.12f, .42f), Size(s * .76f, s * .5f), CornerRadius(s * .13f)); drawCircle(if (outlined) Ink else Paper, s * .08f, o(.5f, .66f))
    }
    Icon.HOME -> { shape(poly(.5f, .1f, .94f, .5f, .8f, .5f, .8f, .9f, .2f, .9f, .2f, .5f, .06f, .5f)); drawRoundRect(if (outlined) Ink else Paper, o(.41f, .6f), Size(s * .18f, s * .34f), CornerRadius(s * .05f)) }
    Icon.GRID -> for (x in 0..1) for (y in 0..1) drawRoundRect(c, o(.06f + x * .48f, .06f + y * .48f), Size(s * .4f, s * .4f), CornerRadius(s * .1f))
    Icon.SOUND, Icon.MUTE -> {
      shape(poly(.08f, .36f, .26f, .36f, .5f, .14f, .5f, .86f, .26f, .64f, .08f, .64f))
      if (i == Icon.SOUND) for (r in listOf(.18f, .36f)) drawArc(c, -45f, 90f, false, o(.54f - r, .5f - r), Size(2 * r * s, 2 * r * s), style = Stroke(s * .1f, cap = StrokeCap.Round))
      else { drawLine(Coral, o(.66f, .36f), o(.94f, .64f), s * .12f, StrokeCap.Round); drawLine(Coral, o(.94f, .36f), o(.66f, .64f), s * .12f, StrokeCap.Round) }
    }
    Icon.AGAIN -> {
      if (outlined) drawArc(Ink, -40f, 290f, false, o(.14f, .14f), Size(s * .72f, s * .72f), style = Stroke(s * .32f, cap = StrokeCap.Round))
      drawArc(c, -40f, 290f, false, o(.14f, .14f), Size(s * .72f, s * .72f), style = Stroke(s * .14f, cap = StrokeCap.Round))
      shape(poly(.98f, .06f, .94f, .46f, .6f, .28f))
    }
  }
}

/** Resimlerin yüzü. [awake] 0: uyuyor, 1: gözleri açık. Resim bitince uyanır. */
fun DrawScope.drawFace(f: FaceDef, awake: Float, alpha: Float = 1f) = withTransform({ translate(f.x, f.y); scale(f.s, f.s, Offset.Zero) }) {
  for (side in listOf(-1f, 1f)) {
    val x = 105f * f.ara * side
    if (f.yanak) drawOval(Color(0xFFFF6F91), Offset(x * 1.62f - 34f, 37f), Size(68f, 42f), .55f * alpha)
    if (awake < .15f) drawPath(Path().apply { moveTo(x - 38f, 0f); quadraticTo(x, 30f, x + 38f, 0f) }, Ink, alpha, Stroke(16f, cap = StrokeCap.Round))
    else {
      drawOval(Ink, Offset(x - 34f, -42f * awake), Size(68f, 84f * awake), alpha)
      if (awake > .7f) drawCircle(Color.White, 12f, Offset(x + 11f, -15f), alpha)
    }
  }
  if (f.agiz && awake > .15f) withTransform({ scale(1f, awake.coerceAtLeast(.1f), Offset(0f, 50f)) }) {
    drawPath(Path().apply { moveTo(-52f, 48f); quadraticTo(0f, 62f, 52f, 48f); quadraticTo(44f, 118f, 0f, 118f); quadraticTo(-44f, 118f, -52f, 48f); close() }, Ink, alpha)
    drawPath(Path().apply { moveTo(-27f, 100f); quadraticTo(0f, 78f, 27f, 100f); quadraticTo(14f, 118f, 0f, 118f); quadraticTo(-14f, 118f, -27f, 100f); close() }, Color(0xFFFF6F6F), alpha)
  }
}

/** Keçeli kalem; ucu [tip] noktasında, gövdesi sağ alta uzanır. Ölçü resim birimindedir. */
fun DrawScope.drawMarker(tip: Offset, color: Color, s: Float = 1f, alpha: Float = 1f) {
  withTransform({ translate(tip.x + 26f * s, tip.y + 34f * s); rotate(-34f, Offset.Zero); translate(22f * s, 28f * s) }) { drawPath(markerPath(2, s), Ink, .13f * alpha) }
  withTransform({ translate(tip.x, tip.y); rotate(-34f, Offset.Zero); scale(s, s, Offset.Zero) }) {
    fun part(p: Path, c: Color) { drawPath(p, c, alpha); drawPath(p, Ink, alpha, Stroke(OUTLINE * .72f, join = StrokeJoin.Round)) }
    part(markerPath(0), color); part(markerPath(1), Color(0xFFE9EEF7)); part(markerPath(2), color)
    drawLine(Color.White, Offset(-32f, 210f), Offset(-32f, 470f), 20f, StrokeCap.Round, alpha = .55f * alpha)
  }
}
private val markerParts by lazy { listOf(
  Path().apply { moveTo(-24f, 66f); cubicTo(-22f, 30f, -10f, 4f, 0f, 0f); cubicTo(10f, 4f, 22f, 30f, 24f, 66f); close() },
  Path().apply { moveTo(-42f, 66f); lineTo(42f, 66f); lineTo(58f, 150f); lineTo(-58f, 150f); close() },
  Path().apply { moveTo(-66f, 150f); lineTo(66f, 150f); lineTo(66f, 520f); cubicTo(66f, 552f, -66f, 552f, -66f, 520f); close() },
) }
private fun markerPath(i: Int, s: Float = 1f): Path = if (s == 1f) markerParts[i] else Path().apply { addPath(markerParts[i]); transform(androidx.compose.ui.graphics.Matrix().apply { scale(s, s) }) }

/** 1000 birimlik resim alanını Canvas'a sığdırır. */
inline fun DrawScope.inArt(crossinline block: DrawScope.() -> Unit) { val k = minOf(size.width, size.height) / ART
  withTransform({ translate((size.width - ART * k) / 2, (size.height - ART * k) / 2); scale(k, k, Offset.Zero) }) { block() } }
