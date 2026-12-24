package akin.buka.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Çizim verisi tools/resimler.py tarafından üretilir; bütün resimler [ART] x [ART] birimlik alandadır. */
const val ART = 1000f

@Serializable data class ColorDef(val hex: String, val tr: String, val en: String)
@Serializable data class Shape(val tur: String, val d: String, val ad: String? = null, val renk: String? = null, val kalin: Float = 1f, val kenar: Boolean = true) {
  val isRegion get() = tur == "bolge"
  val isFill get() = tur != "cizgi"
}
@Serializable data class FaceDef(val x: Float, val y: Float, val s: Float, val ara: Float = 1f, val agiz: Boolean = true, val yanak: Boolean = true)
@Serializable data class Level(
  val id: String, val tr: String, val en: String,
  @SerialName("canlan") val motion: String,
  @SerialName("zemin") val ground: String,
  @SerialName("palet") val palette: List<String>,
  @SerialName("sekiller") val shapes: List<Shape>,
  @SerialName("izler") val traces: List<String>,
  @SerialName("yuz") val face: FaceDef? = null,
  @SerialName("parlak") val shine: String? = null,
) {
  val regions get() = shapes.filter { it.isRegion }
}
@Serializable data class LevelBook(@SerialName("renkler") val colors: Map<String, ColorDef>, @SerialName("seviyeler") val levels: List<Level>)

@Serializable data class BukaPart(val rol: String, val d: String, val grup: String, val kenar: Boolean = true, val cizgi: Float = 0f)
@Serializable data class BukaArt(val parcalar: List<BukaPart>)
@Serializable data class LogoLetter(val d: String, val isik: String, val renk: String, val aci: Float, val cx: Float, val cy: Float, val delik: String? = null, val govde: String? = null)
@Serializable data class LogoArt(val en: Float, val boy: Float, val kalin: Float, val delik: Float, val buka: List<Float>, val harfler: List<LogoLetter>)

val ArtJson = Json { ignoreUnknownKeys = true }

/** Yalnızca mutlak M, L, C, Z komutlarını okur; çizim araçları başka komut üretmez. */
class PathData(d: String) {
  private class Cmd(val type: Char, val v: FloatArray)
  private val cmds = ArrayList<Cmd>()

  init {
    var i = 0
    while (i < d.length) {
      val c = d[i++]
      if (c == ' ') continue
      val n = when (c) { 'M', 'L' -> 2; 'C' -> 6; 'Z' -> 0; else -> error("Bilinmeyen yol komutu: $c") }
      val v = FloatArray(n)
      for (k in 0 until n) {
        while (d[i] == ' ') i++
        val s = i
        while (i < d.length && (d[i] == '-' || d[i] == '.' || d[i] in '0'..'9')) i++
        v[k] = d.substring(s, i).toFloat()
      }
      cmds += Cmd(c, v)
    }
  }

  fun toPath(scale: Float = 1f): Path = Path().apply {
    for (c in cmds) { val v = c.v; when (c.type) {
      'M' -> moveTo(v[0] * scale, v[1] * scale)
      'L' -> lineTo(v[0] * scale, v[1] * scale)
      'C' -> cubicTo(v[0] * scale, v[1] * scale, v[2] * scale, v[3] * scale, v[4] * scale, v[5] * scale)
      else -> close()
    } }
  }

  /** Eğrileri kısa doğrulara böler; her alt yol ayrı liste. */
  fun flatten(steps: Int = 16): List<List<Offset>> {
    val out = ArrayList<MutableList<Offset>>()
    for (c in cmds) { val v = c.v; when (c.type) {
      'M' -> out += mutableListOf(Offset(v[0], v[1]))
      'L' -> out.last() += Offset(v[0], v[1])
      'C' -> { val p = out.last().last(); for (k in 1..steps) { val t = k / steps.toFloat(); val u = 1 - t
        out.last() += Offset(u * u * u * p.x + 3 * u * u * t * v[0] + 3 * u * t * t * v[2] + t * t * t * v[4], u * u * u * p.y + 3 * u * u * t * v[1] + 3 * u * t * t * v[3] + t * t * t * v[5]) } }
      else -> out.last() += out.last().first()
    } }
    return out
  }
}

fun List<List<Offset>>.contains(x: Float, y: Float): Boolean {
  var inside = false
  for (poly in this) { var j = poly.lastIndex; for (i in poly.indices) {
    val a = poly[i]; val b = poly[j]
    if ((a.y > y) != (b.y > y) && x < (b.x - a.x) * (y - a.y) / (b.y - a.y) + a.x) inside = !inside
    j = i
  } }
  return inside
}

/** Yol boyunca eşit aralıklı noktalar. */
fun List<Offset>.resample(gap: Float): List<Offset> {
  val out = arrayListOf(first()); var left = gap
  for (i in 1 until size) {
    var a = this[i - 1]; val b = this[i]; var len = (b - a).getDistance()
    while (len >= left) { a += (b - a) * (left / len); out += a; len = (b - a).getDistance(); left = gap }
    left -= len
  }
  return out
}
