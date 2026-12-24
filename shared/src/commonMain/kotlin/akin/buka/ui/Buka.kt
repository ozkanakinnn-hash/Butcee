package akin.buka.ui

import akin.buka.model.BukaArt
import akin.buka.model.LogoArt
import akin.buka.model.PathData
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val EDGE = 22f

/** Zamanla dönen 0..1 değer; "hareketi azalt" açıksa sabit 0. */
@Composable fun cycle(ms: Int): Float {
  if (LocalCalm.current) return 0f
  val t by rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = LinearEasing)))
  return t
}
fun wave(t: Float, k: Float = 1f) = sin(t * k * 2 * PI).toFloat()

/** Buka seçilen renge bürünür, gözleriyle [look] yönünü izler (-1..1), [happy] iken zıplar ve fırçasını sallar. */
@Composable fun BukaView(art: BukaArt, color: Color, modifier: Modifier = Modifier, look: Offset = Offset.Zero, happy: Boolean = false, poke: Int = 0) {
  val paths = remember(art) { art.parcalar.map { PathData(it.d).toPath() } }
  val skin by animateColorAsState(color, tween(380))
  val lx by animateFloatAsState(look.x.coerceIn(-1f, 1f), spring(stiffness = 220f)); val ly by animateFloatAsState(look.y.coerceIn(-1f, 1f), spring(stiffness = 220f))
  val t = cycle(4200); val hop = cycle(620)
  val pop = remember { Animatable(0f) }
  LaunchedEffect(color, poke) { pop.snapTo(1f); pop.animateTo(0f, spring(dampingRatio = .32f, stiffness = 260f)) }
  Canvas(modifier.aspectRatio(1f)) {
    val up = if (happy) abs(wave(hop, .5f)) else 0f
    val breathe = wave(t, 2f) * .008f
    val sq = 1f + breathe - pop.value * .09f + (if (happy) (up - .5f) * .07f else 0f)
    val blink = if (t in .62f..0.655f || t in .70f..0.73f) .08f else 1f
    inArt { withTransform({ translate(0f, -up * 85f); scale(2f - sq, sq, Offset(560f, 940f)) }) {
      drawBuka(art, paths, skin, Offset(lx * 20f, ly * 18f), blink, tail = wave(t) * 3.5f + (if (happy) wave(hop) * 5f else 0f), arm = if (happy) wave(hop) * 13f else wave(t, 1f) * 2.5f)
    } }
  }
}

fun DrawScope.drawBuka(art: BukaArt, paths: List<Path>, skin: Color, look: Offset, blink: Float, tail: Float, arm: Float) {
  fun paint(rol: String) = when (rol) { "ana", "boya" -> skin; "acik" -> skin.tint(); "koyu" -> skin.dim(.26f); "beyaz" -> Color.White; "goz" -> Ink; "yanak" -> Color(0xFFFF7DB0); "ibik" -> if (skin == Sun) Coral else Sun; "sap" -> Color(0xFFFFB13D); else -> Color(0xFFD5DDEB) }
  art.parcalar.forEachIndexed { i, p ->
    withTransform({ when (p.grup) {
      "kuyruk" -> rotate(tail, Offset(470f, 830f))
      "kol" -> rotate(arm, Offset(610f, 700f))
      "goz" -> if (p.rol == "beyaz") scale(1f, blink, Offset(638f, 314f))
      "bebek" -> { scale(1f, blink, Offset(638f, 314f)); translate(look.x, look.y) }
      "uzakgoz" -> if (p.rol == "beyaz") scale(1f, blink, Offset(858f, 262f))
      "uzakbebek" -> { scale(1f, blink, Offset(858f, 262f)); translate(look.x * .5f, look.y * .6f) }
    } }) {
      if (p.cizgi > 0f) {
        if (p.kenar) drawPath(paths[i], Ink, style = Stroke(p.cizgi + EDGE * 2, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(paths[i], paint(p.rol), style = Stroke(p.cizgi, cap = StrokeCap.Round, join = StrokeJoin.Round))
      } else {
        drawPath(paths[i], paint(p.rol))
        if (p.kenar) drawPath(paths[i], Ink, style = Stroke(EDGE, join = StrokeJoin.Round))
      }
    }
  }
}

/** Yazı logosu: tombul harfler yaylanır, Buka U'nun içinde oturur ve göz kırpar. */
@Composable fun LogoView(art: LogoArt, buka: BukaArt, modifier: Modifier = Modifier) {
  val paths = remember(art) { art.harfler.map { PathData(it.d).toPath() } }
  val lights = remember(art) { art.harfler.map { PathData(it.isik).toPath() } }
  val holes = remember(art) { art.harfler.map { h -> h.delik?.let { PathData(it).toPath() } } }
  val fills = remember(art) { art.harfler.map { h -> h.govde?.let { PathData(it).toPath() } } }
  val sitting = remember(buka) { BukaArt(buka.parcalar.filter { it.grup != "kuyruk" && it.grup != "kol" }) }
  val body = remember(sitting) { sitting.parcalar.map { PathData(it.d).toPath() } }
  val t = cycle(3600)
  Canvas(modifier.aspectRatio(art.en / art.boy)) {
    val k = size.width / art.en
    fun brush(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun DrawScope.letter(i: Int, block: DrawScope.() -> Unit) { val h = art.harfler[i]
      withTransform({ translate(0f, wave(t + i * .16f) * 12f); rotate(h.aci + wave(t + i * .2f) * 1.4f, Offset(h.cx, h.cy)) }) { block() } }
    withTransform({ scale(k, k, Offset.Zero) }) {
      val (x, y, s) = art.buka
      // Harfler sırayla, her biri kendi konturuyla çizilir; Buka U harfinin içinde oturur
      art.harfler.forEachIndexed { i, h ->
        val color = h.renk.hex()
        letter(i) { drawPath(paths[i], Ink, style = brush(art.kalin + 46f)); if (i == 1) drawPath(paths[i], Color(0xFFFFE9A3)) }
        if (i == 1) {
          withTransform({ translate(x, y + wave(t + .16f) * 12f); scale(s, s, Offset.Zero) }) { drawBuka(sitting, body, Color(0xFF4CC96B), Offset(wave(t) * 12f, 0f), if (t in .55f..0.6f) .08f else 1f, 0f, 0f) }
          letter(i) { drawPath(paths[i], Ink, style = brush(art.kalin + 46f)) }
        }
        letter(i) {
          fills[i]?.let { drawPath(it, color) }
          drawPath(paths[i], color, style = brush(art.kalin))
          holes[i]?.let { drawPath(it, Ink, style = brush(art.delik)) }
          drawPath(lights[i], Color.White, .85f, brush(22f))
        }
      }
    }
  }
}
