package akin.tesrif.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** 24×24 çizgi simgeler. Bir kısmı Lucide'den (ISC lisansı). */
object Icons {
  val envelope = icon("M3 6.500h18v12H3z", "M3 7l9 6.500L21 7")
  val people = icon("M9 11a3.500 3.500 0 1 0 0-7a3.500 3.500 0 0 0 0 7z", "M2.500 20c0-3.600 2.900-6 6.500-6s6.500 2.400 6.500 6", "M16 4.300a3.500 3.500 0 0 1 0 6.400", "M18 14.500c2.100 0.800 3.500 2.700 3.500 5.500")
  val checklist = icon("M4 6l1.500 1.500L8 5", "M4 12.500l1.500 1.500L8 11.500", "M4 19l1.500 1.500L8 18", "M12 6.500h8", "M12 13h8", "M12 19.500h8")
  val gear = icon("M10.40 5.08L10.58 2.51L13.42 2.51L13.60 5.08L15.76 5.98L17.71 4.28L19.72 6.29L18.02 8.24L18.92 10.40L21.49 10.58L21.49 13.42L18.92 13.60L18.02 15.76L19.72 17.71L17.71 19.72L15.76 18.02L13.60 18.92L13.42 21.49L10.58 21.49L10.40 18.92L8.24 18.02L6.29 19.72L4.28 17.71L5.98 15.76L5.08 13.60L2.51 13.42L2.51 10.58L5.08 10.40L5.98 8.24L4.28 6.29L6.29 4.28L8.24 5.98z", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0")
  val back = icon("M19 12H5", "M12 19l-7-7l7-7")
  val chevron = icon("M9 6l6 6l-6 6")
  val prev = icon("M15 6l-6 6l6 6")
  val check = icon("M20 6L9 17l-5-5")
  val plus = icon("M12 5v14", "M5 12h14")
  val minus = icon("M5 12h14")
  val close = icon("M18 6L6 18", "M6 6l12 12")
  val search = icon("M4 11a7 7 0 1 0 14 0a7 7 0 1 0-14 0", "M21 21l-4.900-4.900")
  val share = icon("M12 15V3", "M7.500 7.500L12 3l4.500 4.500", "M5 12v7a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-7")
  val send = icon("M21 3L10.500 13.500", "M21 3l-6.500 18l-4-7.500L3 9.500z")
  val trash = icon("M4 7h16", "M9 7V4h6v3", "M6 7l1 14h10l1-14", "M10 11v6", "M14 11v6")
  val dots = icon("M12 5h0.010", "M12 12h0.010", "M12 19h0.010", width = 3f)
  val image = icon("M4 4h16v16H4z", "M4 16l4.500-4.500l4 4L15 13l5 4.500", "M14.500 8.500h0.010")
  val link = icon("M10 14a4.500 4.500 0 0 0 6.400 0l3-3a4.500 4.500 0 0 0-6.400-6.400l-1 1", "M14 10a4.500 4.500 0 0 0-6.400 0l-3 3a4.500 4.500 0 0 0 6.400 6.400l1-1")
  val refresh = icon("M20 11a8 8 0 0 0-14.500-3.500L4 9.500", "M4 4.500v5h5", "M4 13a8 8 0 0 0 14.500 3.500l1.500-2", "M20 19.500v-5h-5")
  val palette = icon("M12 21a9 9 0 1 1 9-9c0 2.500-2 3.500-4 3.500h-2a2 2 0 0 0-1.300 3.500c0.500 0.600 0.100 2-1.700 2z", "M7.500 12h0.010", "M9.500 8h0.010", "M14.500 8h0.010")
  val text = icon("M5 6h14", "M12 6v13", "M9.500 19h5")
  val pin = icon("M12 21s7-6.200 7-11.500A7 7 0 0 0 5 9.500C5 14.800 12 21 12 21z", "M9.500 9.500a2.500 2.500 0 1 0 5 0a2.500 2.500 0 1 0-5 0")
  val reply = icon("M4 5h16v11H9.500L5.500 19.500V16H4z", "M9 10.500l2 2l4-4")
  val gift = icon("M4 11h16v9H4z", "M3 7.500h18V11H3z", "M12 7.500V20", "M12 7.500C9 7.500 7 6.500 7.500 4.800S11 4 12 7.500z", "M12 7.500c3 0 5-1 4.500-2.700S13 4 12 7.500z")
  val phone = icon("M6 3.500h3l1.500 4.500l-2 1.500a12 12 0 0 0 6 6l1.500-2l4.500 1.500v3a2 2 0 0 1-2.200 2A17 17 0 0 1 4 5.700A2 2 0 0 1 6 3.500z")
  val eye = icon("M2 12s3.600-7 10-7s10 7 10 7s-3.600 7-10 7S2 12 2 12z", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0")
  val calendar = icon("M4 6h16v14H4z", "M4 10h16", "M8 3v5", "M16 3v5")
  val copy = icon("M9 9h11v11H9z", "M15 9V4H4v11h5")
  val person = icon("M12 11.500a4 4 0 1 0 0-8a4 4 0 0 0 0 8z", "M4.500 20.500c0-4 3.300-6.500 7.500-6.500s7.500 2.500 7.500 6.500")
  /** Logodaki kuşaklı zarfın düğümü */
  val bow = icon("M12 12C8 6 3.500 6.500 3.500 9.500S8 14 12 12z", "M12 12c4-6 8.500-5.500 8.500-2.500S16 14 12 12z", "M12 12l-3.500 8", "M12 12l3.500 8")

  private fun icon(vararg paths: String, width: Float = 1.8f): ImageVector =
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
      paths.forEach { addPath(PathParser().parsePathString(it).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = width, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) }
    }.build()
}
