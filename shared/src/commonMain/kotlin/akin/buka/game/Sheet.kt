package akin.buka.game

import akin.buka.model.ART
import akin.buka.model.Level
import akin.buka.model.PathData
import akin.buka.ui.Ink
import akin.buka.ui.hex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntSize

const val OUTLINE = 24f

/**
 * Boyama kağıdı, üç kat: beyaz zemin, boya ve çizgiler. Boya görünen bölgenin yoluyla kırpılır, bu yüzden çizginin dışına taşmaz.
 * Bitmap kullanılır: çocuk ne kadar karalarsa karalasın çizim hızı değişmez.
 */
class Sheet(private val level: Level, private val palette: Map<String, Color>, val px: Int) {
  private val k = px / ART
  private val paths = level.shapes.map { PathData(it.d).toPath(k) }
  private val paintLayer = ImageBitmap(px, px); private val paintCanvas = Canvas(paintLayer)
  private val lineLayer = ImageBitmap(px, px)
  private val brush = Paint().apply { isAntiAlias = true; strokeCap = StrokeCap.Round; strokeWidth = Session.BRUSH * 2 * k; style = PaintingStyle.Stroke }

  init {
    val c = Canvas(lineLayer)
    val pen = Paint().apply { isAntiAlias = true; color = Ink; style = PaintingStyle.Stroke; strokeCap = StrokeCap.Round; strokeJoin = StrokeJoin.Round }
    val erase = Paint().apply { isAntiAlias = true; blendMode = BlendMode.Clear }
    level.shapes.forEachIndexed { i, s ->
      if (s.isFill) c.drawPath(paths[i], if (s.isRegion) erase else Paint().apply { isAntiAlias = true; color = s.renk!!.hex() })
      if (s.kenar || !s.isFill) c.drawPath(paths[i], pen.apply { strokeWidth = OUTLINE * s.kalin * k })
    }
  }

  private inline fun inRegion(canvas: Canvas, region: Int, block: () -> Unit) {
    canvas.save()
    canvas.clipPath(paths[region])
    for (j in region + 1 until paths.size) if (level.shapes[j].isFill) canvas.clipPath(paths[j], ClipOp.Difference)
    block()
    canvas.restore()
  }

  fun paint(region: Int, color: String, a: Offset, b: Offset) = inRegion(paintCanvas, region) {
    brush.color = palette.getValue(color)
    paintCanvas.drawLine(a * k, if (a == b) b * k + Offset(.1f, 0f) else b * k, brush)
  }

  /** Bölge bitince kalan boşlukları çocuğun rengiyle doldurur; boyadıklarının üstüne yazmaz. */
  fun fillRest(region: Int, color: String) = inRegion(paintCanvas, region) {
    paintCanvas.drawRect(Rect(0f, 0f, px.toFloat(), px.toFloat()), Paint().apply { this.color = palette.getValue(color); blendMode = BlendMode.DstOver })
  }

  fun clear() = paintCanvas.drawRect(Rect(0f, 0f, px.toFloat(), px.toFloat()), Paint().apply { blendMode = BlendMode.Clear })

  /** [floods]: bölge → (renk, merkez, yarıçap 0..1). */
  fun DrawScope.draw(lineAlpha: Float, floods: List<Triple<Int, Color, Pair<Offset, Float>>>) {
    // Yollar bitmap ölçüsündedir; ekrandaki ölçüye çevrilir
    withTransform({ scale(size.width / px, size.width / px, Offset.Zero) }) {
      level.shapes.forEachIndexed { i, s -> if (s.isRegion) drawPath(paths[i], Color.White, alpha = lineAlpha) }
      for ((r, c, f) in floods) clipPath(paths[r]) { drawCircle(c, f.second * px * 1.3f, f.first * k) }
    }
    drawImage(paintLayer, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
    if (lineAlpha > 0f) drawImage(lineLayer, dstSize = IntSize(size.width.toInt(), size.height.toInt()), alpha = lineAlpha)
  }
}

/** Küçük, durağan resim: albüm ve hedef kartı. [colors] boşsa resim beyazdır. */
fun DrawScope.drawStill(level: Level, paths: List<Path>, palette: Map<String, Color>, colors: Map<Int, String>) {
  level.shapes.forEachIndexed { i, s ->
    if (s.isFill) drawPath(paths[i], if (s.isRegion) colors[i]?.let(palette::getValue) ?: Color.White else s.renk!!.hex())
    if (s.kenar || !s.isFill) drawPath(paths[i], Ink, style = androidx.compose.ui.graphics.drawscope.Stroke(OUTLINE * s.kalin, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}
