package akin.tesrif.ui.parts

import akin.tesrif.LocalApp
import akin.tesrif.i18n.Strings
import akin.tesrif.logic.whenText
import akin.tesrif.model.Design
import akin.tesrif.model.Event
import akin.tesrif.model.Invite
import akin.tesrif.resources.Res
import akin.tesrif.ui.theme.LocalCardFonts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

fun hex(s: String) = Color(0xFF000000 or s.removePrefix("#").toLong(16))

/** Tasarım görselleri. Küçükleri hep, büyüklerin son üçü bellekte tutulur. */
object Art {
  private val small = HashMap<String, ImageBitmap>()
  private val full = LinkedHashMap<String, ImageBitmap>()
  fun cached(id: String, thumb: Boolean): ImageBitmap? = if (thumb) small[id] else full[id] ?: small[id]
  private fun shrink(src: ImageBitmap): ImageBitmap {
    val w = 324; val h = w * src.height / src.width
    return ImageBitmap(w, h).also { Canvas(it).drawImageRect(src, dstSize = IntSize(w, h), paint = Paint().apply { filterQuality = FilterQuality.Medium }) }
  }
  suspend fun load(id: String, thumb: Boolean, run: suspend (() -> ImageBitmap) -> ImageBitmap): ImageBitmap {
    (if (thumb) small[id] else full[id])?.let { return it }
    val bytes = Res.readBytes("files/art/$id.webp")
    val img = run { bytes.decodeToImageBitmap().let { if (thumb) shrink(it) else it } }
    if (thumb) small[id] = img else { full[id] = img; while (full.size > 3) full.remove(full.keys.first()) }
    return img
  }
}

@Composable
fun rememberCover(e: Event): ImageBitmap? { val app = LocalApp.current; return remember(e.code, e.coverRev, e.invite.cover) { app.cover(e) } }

/** Davetiye kartı (9:16). Ölçüler web/public/style.css ile aynıdır: genişliğin yüzdesi; sığmazsa yazılar birlikte küçülür. */
@Composable
fun InviteCard(i: Invite, d: Design, cover: ImageBitmap?, modifier: Modifier = Modifier, thumb: Boolean = false, onReady: (() -> Unit)? = null) {
  val app = LocalApp.current
  var art by remember(d.id, thumb) { mutableStateOf(Art.cached(d.id, thumb)) }
  LaunchedEffect(d.id, thumb) { art = Art.load(d.id, thumb) { app.background(it) }; onReady?.invoke() }
  val s = remember(i.lang) { Strings(i.lang == "en") }
  val said = listOf(i.lead, i.names.joinToString(" ${s.and} "), i.mainCeremony?.let { whenText(it.start, s.en) }.orEmpty()).filter { it.isNotEmpty() }.joinToString(", ")
  BoxWithConstraints(modifier.aspectRatio(9f / 16f).clipToBounds().background(hex(d.bg)).clearAndSetSemantics { contentDescription = said }) {
    val w = maxWidth; val h = maxHeight; val wPx = constraints.maxWidth.toFloat()
    art?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    d.slot?.let { (x, y, sw, sh) ->
      Box(Modifier.absoluteOffset(w * x, h * y).size(w * sw, h * sh).clip(RoundedCornerShape(topStart = w * .362f, topEnd = w * .362f)), Alignment.Center) {
        if (cover != null) Image(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Line(i.names.joinToString(" ") { it.take(1) }, "cormorant", 12f, wPx, 1f, hex(d.sub))
      }
    }
    val (x, y, bw, bh) = d.box
    SubcomposeLayout(Modifier.absoluteOffset(w * x, h * y).size(w * bw, h * bh)) { c ->
      var k = 1f; var placed: androidx.compose.ui.layout.Placeable? = null
      for (n in 0 until 22) {
        val m = subcompose(n) { Words(i, d, s, wPx, k) }.first()
        if (m.minIntrinsicWidth(Constraints.Infinity) <= c.maxWidth && m.minIntrinsicHeight(c.maxWidth) <= c.maxHeight || n == 21) { placed = m.measure(Constraints(minWidth = c.maxWidth, maxWidth = c.maxWidth)); break }
        k *= .93f
      }
      layout(c.maxWidth, c.maxHeight) { placed?.let { it.place(0, (c.maxHeight - it.height) / 2) } }
    }
  }
}

private operator fun androidx.compose.ui.unit.Dp.times(f: Float) = androidx.compose.ui.unit.Dp(value * f)

/** [cqw]: kart genişliğinin yüzdesi. Kullanıcının yazı ölçeği davetiyeyi değiştirmez. */
@Composable
private fun Line(text: String, font: String, cqw: Float, w: Float, k: Float, color: Color, modifier: Modifier = Modifier, line: Float = 1.3f, bold: Boolean = false) {
  val size = with(LocalDensity.current) { (cqw / 100 * w * k).toSp() }
  Text(text, modifier, style = TextStyle(fontFamily = LocalCardFonts.current[font], fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal, fontSize = size, lineHeight = size * line, color = color, textAlign = TextAlign.Center))
}

@Composable
private fun Words(i: Invite, d: Design, s: Strings, w: Float, k: Float) {
  val ink = hex(d.ink); val sub = hex(d.sub); val dp = with(LocalDensity.current) { (w / 100 * k).toDp() }
  val n = when (d.font) { "vibes" -> 14f; "cormorant" -> 12f; "marcellus" -> 9.6f; "yeseva" -> 9.4f; else -> 10.6f }
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    if (i.lead.isNotBlank()) Line(i.lead.trim(), "figtree", 3.4f, w, k, sub, Modifier.padding(bottom = dp * 2.4f), 1.55f, true)
    i.names.forEachIndexed { x, name ->
      if (x > 0) Line(s.and, "figtree", 4f, w, k, sub, line = 1.5f, bold = true)
      Line(name, d.font, n, w, k, ink, line = 1.12f)
    }
    if (i.msg.isNotBlank()) Line(i.msg.trim(), "figtree", 3.4f, w, k, ink, Modifier.padding(vertical = dp * 3.4f), 1.42f)
    if (i.fam1.isNotBlank() || i.fam2.isNotBlank()) Row(Modifier.padding(bottom = dp * 3f), Arrangement.spacedBy(dp * 6f)) { listOf(i.fam1, i.fam2).filter { it.isNotBlank() }.forEach { Line(it.trim(), "figtree", 3.4f, w, k, sub, line = 1.5f) } }
    i.mainCeremony?.let { c ->
      whenText(c.start, s.en).takeIf { it.isNotEmpty() }?.let { Line(it, "figtree", 4f, w, k, ink, line = 1.5f, bold = true) }
      if (c.venue.isNotBlank()) Line(c.venue.trim(), "figtree", 3.4f, w, k, sub, Modifier.padding(top = dp), 1.5f)
    }
  }
}
