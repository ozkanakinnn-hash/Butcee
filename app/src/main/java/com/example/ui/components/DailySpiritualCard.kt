package com.example.ui.components

import com.example.i18n.t
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SpiritualItem

@Composable
fun DailySpiritualCard(
  item: SpiritualItem,
  modifier: Modifier = Modifier
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  var selectedTab by remember { mutableIntStateOf(0) }
  var shareMenuOpen by remember { mutableStateOf(false) }
  val tabs = listOf("Ayet", "Hadis", "Dua").map { t(it) }
  val shape = RoundedCornerShape(26.dp)
  val white = Color.White
  val soft = Color(0xFFCFE3FF)
  val gold = Color(0xFFF3D58A)
  val amiri = remember { FontFamily(Font(R.font.amiri_regular)) }
  val playfair = remember { FontFamily(Font(R.font.playfair_display_italic)) }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp)
      .shadow(10.dp, shape, ambientColor = Color(0xFF168BFA), spotColor = Color(0xFF000814))
      .clip(shape)
      .border(1.dp, Brush.verticalGradient(listOf(Color(0x8855C8FF), Color(0x221B5792))), shape)
      .testTag("daily_spiritual_card")
  ) {
    // Kodla çizilen telifsiz arka plan: gece göğü, yıldızlar, hilal, geometrik desen, cami silueti
    SpiritualSky(selectedTab, Modifier.matchParentSize())

    Column(Modifier.fillMaxWidth().padding(18.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(painterResource(R.drawable.ic_quran_mushaf), t("Manevi İklim"), tint = gold, modifier = Modifier.size(20.dp))
          Spacer(Modifier.width(8.dp))
          Text(t("Günün Manevi İklimi"), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = white)
        }
        // Paylaş menüsü: Instagram Hikâyesi + diğer uygulamalar
        Box {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .background(Color.White.copy(alpha = 0.12f))
              .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
              .clickable { shareMenuOpen = true }
              .padding(horizontal = 10.dp, vertical = 6.dp)
              .testTag("share_spiritual_button"),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Default.Share, t("Sosyal Medyada Paylaş"), tint = white, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(t("Paylaş"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = white, maxLines = 1)
          }
          DropdownMenu(expanded = shareMenuOpen, onDismissRequest = { shareMenuOpen = false }) {
            DropdownMenuItem(
              text = { Text(t("Instagram Hikayesi"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
              onClick = {
                shareMenuOpen = false
                com.example.util.StoryImageGenerator.shareToInstagramStory(context, item, selectedTab)
              },
              modifier = Modifier.testTag("share_instagram_story")
            )
            DropdownMenuItem(
              text = { Text(t("Diğer Uygulamalar"), fontSize = 13.sp) },
              onClick = {
                shareMenuOpen = false
                com.example.util.StoryImageGenerator.shareSpiritualStory(context, item, selectedTab)
              },
              modifier = Modifier.testTag("share_other_apps")
            )
          }
        }
      }

      Spacer(Modifier.height(14.dp))

      // Sekmeler: Ayet, Hadis, Dua (cam görünümlü)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(Color(0xFF000814).copy(alpha = 0.35f))
          .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
          .padding(4.dp)
      ) {
        tabs.forEachIndexed { index, tabTitle ->
          val isSelected = selectedTab == index
          Box(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(10.dp))
              .then(if (isSelected) Modifier.background(Brush.linearGradient(listOf(Color(0xFF16B9FF), Color(0xFF168BFA)))) else Modifier)
              .clickable { selectedTab = index }
              .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              tabTitle, fontSize = 12.sp,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              color = if (isSelected) white else soft.copy(alpha = 0.8f)
            )
          }
        }
      }

      Spacer(Modifier.height(18.dp))

      AnimatedContent(targetState = selectedTab, label = "tab_animation") { tab ->
        val (arabic, text, source) = when (tab) {
          0 -> Triple(item.verseArabic, item.verseTurkish, item.verseSource)
          1 -> Triple("", item.hadithTurkish, item.hadithSource)
          else -> Triple("", item.prayerTurkish, item.prayerSource)
        }
        Column(
          Modifier.fillMaxWidth().heightIn(min = 150.dp).padding(horizontal = 4.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center
        ) {
          if (arabic.isNotBlank()) {
            Text(
              arabic, fontFamily = amiri, fontSize = 22.sp, lineHeight = 36.sp, color = gold,
              textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
          }
          if (text.isNotBlank()) {
            Text(
              "“$text”", fontFamily = playfair, fontSize = 17.sp, lineHeight = 25.sp, color = white,
              textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
              style = androidx.compose.ui.text.TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 2f), 8f))
            )
          }
          Spacer(Modifier.height(12.dp))
          Box(Modifier.width(48.dp).height(1.5.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, gold, Color.Transparent))))
          Spacer(Modifier.height(8.dp))
          Text(source, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = soft, textAlign = TextAlign.Center)
        }
      }
      Spacer(Modifier.height(56.dp))   // alttaki cami silueti için boşluk
    }
  }
}

/**
 * Günün Manevi İklimi arka planı — tamamen kodla çizilir (telif yok):
 * sekmeye göre tonu değişen gece göğü, yıldızlar, hilal, soluk sekiz köşeli yıldız deseni ve alt kenarda cami silueti.
 */
@Composable
private fun SpiritualSky(tab: Int, modifier: Modifier) {
  val palettes = listOf(
    listOf(Color(0xFF041029), Color(0xFF0A2A5E), Color(0xFF12407F)),   // Ayet: gece mavisi
    listOf(Color(0xFF03161F), Color(0xFF0A3A4A), Color(0xFF0F5560)),   // Hadis: gece yeşili-turkuaz
    listOf(Color(0xFF0B0A26), Color(0xFF23205A), Color(0xFF3A2D74))    // Dua: alacakaranlık moru
  )
  val cols = palettes[tab.coerceIn(0, 2)]
  Canvas(modifier) {
    val w = size.width; val h = size.height
    drawRect(Brush.verticalGradient(cols))
    // Ufuk ışıltısı
    drawRect(Brush.radialGradient(listOf(Color(0x5555C8FF), Color.Transparent), center = Offset(w * 0.5f, h * 1.05f), radius = w * 0.75f))
    // Soluk geometrik desen
    val step = 64.dp.toPx()
    var y = step / 2
    var row = 0
    while (y < h) {
      var x = if (row % 2 == 0) step / 2 else step
      while (x < w + step) {
        drawPath(eightStar(Offset(x, y), step * 0.32f), Color.White.copy(alpha = 0.035f), style = Stroke(1.dp.toPx()))
        x += step
      }
      y += step * 0.866f; row++
    }
    // Yıldızlar (sabit tohumlu)
    val rnd = java.util.Random(7L + tab)
    repeat(46) {
      val sx = rnd.nextFloat() * w
      val sy = rnd.nextFloat() * h * 0.7f
      val r = (0.6f + rnd.nextFloat() * 1.4f).dp.toPx()
      drawCircle(Color.White.copy(alpha = 0.25f + rnd.nextFloat() * 0.6f), r, Offset(sx, sy))
    }
    // Hilal (sağ üst) ve ışıması
    val mr = 17.dp.toPx()
    val mc = Offset(w - 46.dp.toPx(), h - 118.dp.toPx())
    drawCircle(Brush.radialGradient(listOf(Color(0x40F3D58A), Color.Transparent), center = mc, radius = mr * 3f), mr * 3f, mc)
    val moon = Path().apply { addOval(androidx.compose.ui.geometry.Rect(mc, mr)) }
    val cut = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(mc.x + mr * 0.45f, mc.y - mr * 0.25f), mr * 0.9f)) }
    drawPath(Path.combine(PathOperation.Difference, moon, cut), Color(0xFFF3D58A).copy(alpha = 0.85f))
    // Cami silueti (alt kenar)
    drawPath(mosqueSilhouette(w, h, 56.dp.toPx()), Color(0xFF000814).copy(alpha = 0.55f))
    // Alt kenarda okunabilirlik için hafif koyulaşma
    drawRect(Brush.verticalGradient(0.75f to Color.Transparent, 1f to Color(0x66000814)))
  }
}

private fun eightStar(c: Offset, r: Float): Path = Path().apply {
  for (k in 0 until 16) {
    val a = Math.PI / 8 * k - Math.PI / 2
    val rr = if (k % 2 == 0) r else r * 0.62f
    val x = c.x + rr * kotlin.math.cos(a).toFloat()
    val y = c.y + rr * kotlin.math.sin(a).toFloat()
    if (k == 0) moveTo(x, y) else lineTo(x, y)
  }
  close()
}

/** Ortada büyük kubbe, iki yanda yarım kubbeler ve dört minare; zemin şeridiyle tek parça. */
private fun mosqueSilhouette(w: Float, h: Float, mh: Float): Path {
  val base = h
  val cx = w / 2f
  val p = Path()
  val ground = base - mh * 0.28f
  p.addRect(androidx.compose.ui.geometry.Rect(0f, ground, w, base))
  // gövde
  val bw = mh * 2.6f
  p.addRect(androidx.compose.ui.geometry.Rect(cx - bw / 2, base - mh * 0.62f, cx + bw / 2, base))
  // ana kubbe
  val dr = mh * 0.62f
  p.addOval(androidx.compose.ui.geometry.Rect(cx - dr, base - mh * 0.62f - dr * 0.9f, cx + dr, base - mh * 0.62f + dr * 0.9f))
  // alem
  p.addRect(androidx.compose.ui.geometry.Rect(cx - mh * 0.02f, base - mh * 0.62f - dr * 0.9f - mh * 0.18f, cx + mh * 0.02f, base - mh * 0.62f - dr * 0.9f))
  // yan kubbeler
  for (s in listOf(-1f, 1f)) {
    val sx = cx + s * bw * 0.36f
    val sr = mh * 0.3f
    p.addOval(androidx.compose.ui.geometry.Rect(sx - sr, base - mh * 0.62f - sr * 0.8f, sx + sr, base - mh * 0.62f + sr * 0.8f))
  }
  // minareler
  for (mx in listOf(cx - bw * 0.62f, cx - bw * 0.82f, cx + bw * 0.62f, cx + bw * 0.82f)) {
    val tall = if (kotlin.math.abs(mx - cx) > bw * 0.7f) mh * 1.35f else mh * 1.6f
    val mw = mh * 0.07f
    p.addRect(androidx.compose.ui.geometry.Rect(mx - mw, base - tall, mx + mw, base))
    p.moveTo(mx - mw * 1.3f, base - tall); p.lineTo(mx, base - tall - mh * 0.28f); p.lineTo(mx + mw * 1.3f, base - tall); p.close()
    p.addRect(androidx.compose.ui.geometry.Rect(mx - mw * 1.8f, base - tall * 0.72f, mx + mw * 1.8f, base - tall * 0.72f + mw))
  }
  return p
}
