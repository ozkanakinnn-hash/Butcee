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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.delay
import com.example.R
import com.example.i18n.t
import com.example.i18n.tx
import com.example.ui.components.MidnightSubScreen
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard

/**
 * Kur'an Dinle / Kâbe Canlı: video uygulamanın içindeki pencerede oynar.
 *  - android-youtube-player (YouTube IFrame API sarmalayıcısı). 1.2.0–1.2.1'deki kendi WebView oynatıcımız birçok cihazda siyah kaldı.
 *  - Pencere hiçbir zaman boş siyah kalmaz: görüntü gelene kadar kapak görseli ve dönen halka durur, video kendiliğinden başlar.
 *  - Yayın kapalıysa sıradaki yedek yayın ([alternatives]) denenir; o da olmazsa kısa açıklama + "Tekrar dene" + YouTube düğmesi.
 *  - Remote Config "video_in_app" = false → herkes için doğrudan kapak kartı (güncelleme gerekmeden).
 */
@Composable
fun YouTubeScreen(
  title: String, description: String, embedPath: String, openUrl: String, onBack: () -> Unit, tag: String,
  inApp: Boolean = remember { com.example.util.VideoLinks.inAppPlayer },
  alternatives: List<String> = emptyList(),
) {
  val ctx = LocalContext.current
  val open = { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(openUrl))) } catch (_: Exception) { } }
  val live = !embedPath.startsWith("videoseries")
  val sources = remember(embedPath, alternatives) { listOf(embedPath) + alternatives }
  var index by remember(sources) { mutableIntStateOf(0) }
  var attempt by remember(sources) { mutableIntStateOf(0) }
  var failed by remember(sources) { mutableStateOf<String?>(null) }
  MidnightSubScreen(title, onBack = onBack) {
    Column(
      Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      if (inApp && failed == null) {
        androidx.compose.runtime.key(index, attempt) {
          InAppPlayer(sources[index], live, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp)).testTag("${tag}_player")) { e ->
            android.util.Log.w("YouTubeScreen", "oynatılamadı: ${sources[index]} $e")
            if (index < sources.lastIndex) index++ else failed = e
          }
        }
      } else {
        Poster(live, open, Modifier.testTag("${tag}_player"))
        failed?.let {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(it, color = Midnight.text, fontSize = 14.sp, modifier = Modifier.testTag("youtube_player_error"))
            OutlinedButton(onClick = { index = 0; attempt++; failed = null }, modifier = Modifier.fillMaxWidth().testTag("${tag}_retry")) {
              Text(tx("Tekrar dene", "Try again"), color = Midnight.light)
            }
          }
        }
      }
      Column(Modifier.fillMaxWidth().glassCard(18.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(description, color = Midnight.text, fontSize = 14.sp)
        Text(t("Video YouTube'un resmi oynatıcısıyla gösterilir; içerik ve reklamlar YouTube'a aittir."), color = Midnight.text2, fontSize = 12.sp)
      }
      OutlinedButton(onClick = open, modifier = Modifier.fillMaxWidth().testTag("${tag}_open_youtube")) {
        Text(t("YouTube'da Aç (tam ekran)"), color = Midnight.light)
      }
    }
  }
}

private fun errorText(e: PlayerConstants.PlayerError): String = when (e) {
  PlayerConstants.PlayerError.VIDEO_NOT_FOUND -> tx("Bu yayın şu an kapalı.", "This broadcast is offline right now.")
  PlayerConstants.PlayerError.VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER ->
    tx("Yayının sahibi başka uygulamalarda oynatmaya izin vermiyor.", "The owner does not allow playback in other apps.")
  else -> tx("Video şu an açılamadı.", "The video could not be opened right now.")
}

@Composable
private fun InAppPlayer(embedPath: String, live: Boolean, modifier: Modifier, onFail: (String) -> Unit) {
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  val playlist = embedPath.substringAfter("list=", "").takeIf { embedPath.startsWith("videoseries") }
  val videoId = if (playlist == null) embedPath.substringBefore('?') else ""
  var ready by remember { mutableStateOf(false) }
  // Kapak yalnız görüntü geldiğinde (ya da oynatıcı dokunma beklediğinde) kalkar; önceden hazır olur olmaz kalkıyor, siyah pencere kalıyordu
  var visible by remember { mutableStateOf(false) }
  val fail by rememberUpdatedState(onFail)
  LaunchedEffect(Unit) {
    delay(20_000)
    if (!ready) fail(tx("Video açılamadı. İnternet bağlantını kontrol et.", "The video could not be opened. Check your internet connection."))
  }
  // Kendiliğinden başlatma engellendiyse YouTube'un kendi oynat düğmesi görünsün
  LaunchedEffect(ready) { if (ready) { delay(8_000); visible = true } }
  Box(modifier.background(Color.Black)) {
    AndroidView(
      modifier = Modifier.fillMaxSize(),
      factory = { c ->
        YouTubePlayerView(c).apply {
          enableAutomaticInitialization = false
          lifecycle.addObserver(this)
          val opts = IFramePlayerOptions.Builder(c).controls(1).rel(0).fullscreen(0).ivLoadPolicy(3).autoplay(1).apply {
            if (playlist != null) { listType("playlist"); list(playlist) }
          }.build()
          initialize(object : AbstractYouTubePlayerListener() {
            override fun onReady(youTubePlayer: YouTubePlayer) {
              ready = true
              if (playlist == null) youTubePlayer.loadVideo(videoId, 0f) else youTubePlayer.play()
            }
            override fun onStateChange(youTubePlayer: YouTubePlayer, state: PlayerConstants.PlayerState) {
              if (state == PlayerConstants.PlayerState.PLAYING || state == PlayerConstants.PlayerState.PAUSED || state == PlayerConstants.PlayerState.VIDEO_CUED) visible = true
            }
            override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) {
              fail(errorText(error))
            }
          }, true, opts)
        }
      },
      onRelease = { v -> lifecycle.removeObserver(v); v.release() },
    )
    if (!visible) Box(Modifier.fillMaxSize()) {
      Image(painterResource(if (live) R.drawable.home_hero_2030 else R.drawable.home_hero_0500), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
      Box(Modifier.fillMaxSize().background(Color(0x99061530)))
      Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CircularProgressIndicator(Modifier.size(34.dp), color = Color.White, strokeWidth = 3.dp)
        Text(if (live) tx("Yayına bağlanılıyor…", "Connecting to the broadcast…") else tx("Kur'an yükleniyor…", "Loading the recitation…"), color = Color.White, fontSize = 14.sp)
      }
    }
  }
}

@Composable
private fun Poster(live: Boolean, open: () -> Unit, modifier: Modifier) {
  Box(
    modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp)).clickable(onClick = open),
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
}
