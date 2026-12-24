package akin.buka.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.random.Random

fun DrawScope.drawCloud(c: Offset, s: Float, color: Color = Color.White) {
  drawCircle(color, s * .34f, c + Offset(-s * .42f, 0f)); drawCircle(color, s * .5f, c + Offset(0f, -s * .16f)); drawCircle(color, s * .36f, c + Offset(s * .46f, 0f))
  drawRoundRect(color, c + Offset(-s * .74f, -s * .04f), Size(s * 1.55f, s * .4f), CornerRadius(s * .2f))
}

private fun DrawScope.leaf(root: Offset, len: Float, angle: Float, color: Color) = withTransform({ translate(root.x, root.y); rotate(angle, Offset.Zero) }) {
  val p = Path().apply { moveTo(0f, 0f); cubicTo(-len * .42f, -len * .3f, -len * .3f, -len * .8f, 0f, -len); cubicTo(len * .3f, -len * .8f, len * .42f, -len * .3f, 0f, 0f); close() }
  drawPath(p, color); drawPath(p, Ink, style = Stroke(4.5f * density))
  drawLine(Ink, Offset(0f, -len * .06f), Offset(0f, -len * .72f), 3f * density, androidx.compose.ui.graphics.StrokeCap.Round)
}

/** Buka'nın ormanı: ana sayfa ve albüm zemini. */
@Composable fun Jungle(modifier: Modifier = Modifier, hillTop: Float = .7f) {
  val t = cycle(9000); val drift = cycle(46000)
  Canvas(modifier) {
    val w = size.width; val h = size.height; val u = minOf(w, h * .6f)
    drawRect(Mint)
    drawCircle(Color(0xFFB4F0DD), u * .78f, Offset(w * .5f, h * hillTop - u * .34f))
    for ((i, c) in listOf(Triple(.1f, .1f, .13f), Triple(.62f, .25f, .1f), Triple(.35f, .4f, .085f)).withIndex()) {
      val x = ((c.first + drift + i * .07f) % 1f) * (w + u * .5f) - u * .25f
      drawCloud(Offset(x, h * c.second), u * c.third, Color.White.copy(alpha = .85f))
    }
    val y = h * hillTop
    drawPath(Path().apply { moveTo(0f, y + u * .02f); cubicTo(w * .25f, y - u * .16f, w * .4f, y - u * .02f, w * .6f, y - u * .04f); cubicTo(w * .8f, y - u * .06f, w * .9f, y - u * .18f, w, y - u * .1f); lineTo(w, h); lineTo(0f, h); close() }, Color(0xFF5FCB8A))
    val front = Path().apply { moveTo(-20f, y + u * .16f); cubicTo(w * .3f, y + u * .02f, w * .7f, y + u * .02f, w + 20f, y + u * .16f); lineTo(w + 20f, h + 20f); lineTo(-20f, h + 20f); close() }
    drawPath(front, Color(0xFF3FAF6B)); drawPath(front, Ink, style = Stroke(5f * density))
    val g = listOf(Color(0xFF2F9A5C), Color(0xFF57C97F), Color(0xFF7ADB8D)); val sway = wave(t) * 3f
    for ((x, d) in listOf(-u * .02f to 1f, w + u * .02f to -1f)) {
      leaf(Offset(x, h + u * .02f), u * .52f, 14f * d + sway, g[0]); leaf(Offset(x, h + u * .02f), u * .46f, 48f * d + sway * .7f, g[1]); leaf(Offset(x, h + u * .02f), u * .34f, 78f * d + sway * .4f, g[2])
    }
  }
}

/** Kağıt zemini: seviyenin rengi ve seyrek fırça lekeleri. */
@Composable fun Studio(ground: Color, modifier: Modifier = Modifier) = Canvas(modifier) {
  drawRect(ground)
  val r = Random(4); val s = ground.dim(.05f)
  repeat(9) { val c = Offset(r.nextFloat() * size.width, r.nextFloat() * size.height); val q = (.04f + r.nextFloat() * .06f) * size.width
    drawCircle(s, q, c); drawCircle(s, q * .35f, c + Offset(q * 1.25f, -q * .4f)); drawCircle(s, q * .22f, c + Offset(-q * 1.1f, q * .8f)) }
}

private class Bit(r: Random) { val x = r.nextFloat(); val delay = r.nextFloat() * .9f; val speed = .32f + r.nextFloat() * .3f; val spin = r.nextFloat() * 720f - 360f; val sway = r.nextFloat(); val kind = r.nextInt(3); val color = r.nextInt(64); val s = .6f + r.nextFloat() * .7f }

/** Yaklaşık 4 saniyelik kutlama yağmuru. */
@Composable fun Confetti(colors: List<Color>, modifier: Modifier = Modifier) {
  if (LocalCalm.current) return
  val bits = remember { val r = Random.Default; List(70) { Bit(r) } }
  var t by mutableFloatStateOfRemembered()
  LaunchedEffect(Unit) { val s = withFrameNanos { it }; while (t < 4.6f) t = (withFrameNanos { it } - s) / 1e9f }
  Canvas(modifier) {
    val u = size.minDimension * .022f
    for (b in bits) { val a = t - b.delay; if (a < 0) continue
      val y = -40f + a * b.speed * size.height; if (y > size.height + 40f) continue
      val c = Offset(b.x * size.width + wave(a * .6f + b.sway) * u * 2.4f, y)
      withTransform({ rotate(b.spin * a, c) }) { val col = colors[b.color % colors.size]; val s = u * b.s; when (b.kind) {
        0 -> drawCircle(col, s * .8f, c); 1 -> drawRoundRect(col, c - Offset(s, s * .5f), Size(s * 2, s), CornerRadius(s * .3f)); else -> drawRoundRect(col, c - Offset(s * .8f, s * .8f), Size(s * 1.6f, s * 1.6f), CornerRadius(s * .4f)) } }
    }
  }
}
@Composable private fun mutableFloatStateOfRemembered() = remember { mutableFloatStateOf(0f) }
