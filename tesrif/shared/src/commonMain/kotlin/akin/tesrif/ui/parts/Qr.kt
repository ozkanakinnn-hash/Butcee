package akin.tesrif.ui.parts

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import io.github.alexzhirkevich.qrose.toImageBitmap
import io.github.alexzhirkevich.qrose.QrCodePainter

/** QR kodu her zaman beyaz üstüne koyu basılır: koyu temada ve baskıda da okunur. */
@Composable fun QrCode(data: String, modifier: Modifier = Modifier) = Image(remember(data) { qrImage(data, 600) }, null, modifier)

fun qrImage(data: String, size: Int = 1200): ImageBitmap {
  val edge = size / 12; val code = QrCodePainter(data).toImageBitmap(size - 2 * edge, size - 2 * edge)
  return ImageBitmap(size, size).also { Canvas(it).run { drawRect(Rect(0f, 0f, size.toFloat(), size.toFloat()), Paint().apply { color = Color.White }); drawImage(code, Offset(edge.toFloat(), edge.toFloat()), Paint()) } }
}
