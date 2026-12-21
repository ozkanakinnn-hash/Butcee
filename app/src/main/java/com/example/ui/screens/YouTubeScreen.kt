package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.i18n.t
import com.example.ui.components.MidnightSubScreen
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard

/**
 * Kur'an Dinle / Kâbe Canlı: kapak kartı + YouTube uygulamasında açma.
 * Gömülü WebView oynatıcı (1.2.0 ve 1.2.1) birçok cihazda siyah kaldı; YouTube'un kendi uygulaması her cihazda çalışır.
 * Bağlantılar uzaktan değiştirilebilir (VideoLinks).
 */
@Composable
fun YouTubeScreen(title: String, description: String, embedPath: String, openUrl: String, onBack: () -> Unit, tag: String) {
  val ctx = LocalContext.current
  val open = { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(openUrl))) } catch (_: Exception) { } }
  val live = !embedPath.startsWith("videoseries")
  MidnightSubScreen(title, onBack = onBack) {
    Column(
      Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Box(
        Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp))
          .clickable(onClick = open).testTag("${tag}_player"),
        contentAlignment = Alignment.Center
      ) {
        Image(painterResource(if (live) R.drawable.home_hero_2030 else R.drawable.home_hero_0500), null,
          contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33000000), Color(0xB3061530)))))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Box(Modifier.size(64.dp).background(Midnight.selectedBrush, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.PlayArrow, contentDescription = t("Oynat"), tint = Color.White, modifier = Modifier.size(38.dp))
          }
          Text(if (live) t("Canlı yayını izle") else t("Kur'an dinle"), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
      }
      Column(Modifier.fillMaxWidth().glassCard(18.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(description, color = Midnight.text, fontSize = 14.sp)
        Text(t("Yayın YouTube uygulamasında açılır; içerik ve reklamlar YouTube'a aittir."), color = Midnight.text2, fontSize = 12.sp)
      }
      Button(onClick = open, modifier = Modifier.fillMaxWidth().testTag("${tag}_open_youtube")) { Text(t("YouTube'da Aç")) }
    }
  }
}
