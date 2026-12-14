package com.example.ui.components

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Kış süsü yalnız Ocak ayında. Testte/önizlemede [forceSnow] ile açılabilir. */
object SnowSeason {
  @Volatile var forceSnow: Boolean? = null
  fun active(cal: Calendar = Calendar.getInstance()): Boolean = forceSnow ?: (cal.get(Calendar.MONTH) == Calendar.JANUARY)
}

private class Flake(val x: Float, val speed: Float, val r: Float, val drift: Float, val phase: Float, val alpha: Float, val y0: Float)

/**
 * Ekranın üstünde yavaşça yağan kar (dokunmaları engellemez). Sistemde animasyonlar kapalıysa
 * (Erişilebilirlik → animasyonları kaldır) taneler hareketsiz durur.
 */
@Composable
fun SnowfallOverlay(modifier: Modifier = Modifier, count: Int = 55, exclude: () -> androidx.compose.ui.geometry.Rect? = { null }) {
  val ctx = LocalContext.current
  val animate = remember {
    Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
  }
  val flakes = remember {
    val rnd = Random(7)
    List(count) {
      Flake(rnd.nextFloat(), 0.025f + rnd.nextFloat() * 0.035f, 1.2f + rnd.nextFloat() * 2.4f,
        0.008f + rnd.nextFloat() * 0.018f, rnd.nextFloat() * 6.28f, 0.45f + rnd.nextFloat() * 0.5f, rnd.nextFloat())
    }
  }
  var t by remember { mutableLongStateOf(0L) }
  if (animate) LaunchedEffect(Unit) {
    val start = withFrameNanos { it }
    while (true) withFrameNanos { t = it - start }
  }
  Canvas(modifier.fillMaxSize()) {
    val sec = t / 1_000_000_000f
    val ex = exclude()
    flakes.forEach { f ->
      val y = ((f.y0 + sec * f.speed) % 1f) * (size.height + 20f) - 10f
      val x = (f.x + sin(sec * 0.6f + f.phase) * f.drift) * size.width
      if (ex != null && ex.contains(Offset(x, y))) return@forEach   // Kur'an ayetinin üstüne yağmaz
      drawCircle(Color.White.copy(alpha = f.alpha), radius = f.r.dp.toPx(), center = Offset(x, y))
    }
  }
}

/**
 * Kartın/düğmenin üst kenarında biriken kar: dalgalı beyaz şerit, kenarın biraz üstüne taşar.
 * [corner] kartın köşe yarıçapı (kar köşeden sonra başlar), [seed] her kartta farklı dalga.
 */
fun Modifier.snowCap(enabled: Boolean, corner: Dp = 24.dp, seed: Int = 1, thickness: Dp = 7.dp): Modifier =
  if (!enabled) this else drawWithContent {
    drawContent()
    val c = corner.toPx() * 0.7f
    val th = thickness.toPx()
    val w = size.width
    val rnd = Random(seed)
    val path = Path().apply {
      moveTo(c, 2.dp.toPx())
      var x = c
      // üst dalgalar (yığın tepeleri)
      while (x < w - c) {
        val step = (18 + rnd.nextInt(22)).dp.toPx().coerceAtMost(w - c - x).coerceAtLeast(1f)
        val peak = th * (0.55f + rnd.nextFloat() * 0.6f)
        quadraticTo(x + step / 2, -peak, x + step, -th * 0.25f)
        x += step
      }
      lineTo(w - c, 2.dp.toPx())
      // alt kenar: kartın üstüne hafifçe sarkan damlalar
      var bx = w - c
      while (bx > c) {
        val step = (14 + rnd.nextInt(18)).dp.toPx().coerceAtMost(bx - c).coerceAtLeast(1f)
        val drip = 2.dp.toPx() + rnd.nextFloat() * 3.dp.toPx()
        quadraticTo(bx - step / 2, drip + 2.dp.toPx(), bx - step, 2.dp.toPx())
        bx -= step
      }
      close()
    }
    drawPath(path, Brush.verticalGradient(listOf(Color.White, Color(0xFFDDEBFA)), startY = -th, endY = th))
    // ince parıltı
    drawPath(path, Color.White.copy(alpha = 0.35f), style = androidx.compose.ui.graphics.drawscope.Stroke(0.8.dp.toPx()))
    @Suppress("UNUSED_EXPRESSION") PI
  }
