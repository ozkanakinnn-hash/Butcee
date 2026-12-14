package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.i18n.t
import com.example.ui.components.MidnightSubScreen
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard

/**
 * YouTube'un resmi gömülü oynatıcısı (IFrame, gizlilik modu youtube-nocookie.com) ekranda görünür bir pencerede.
 * YouTube kuralları gereği: reklamlar engellenmez, uygulama arka plana geçince / ekran kapanınca oynatma durur.
 */
@Composable
fun YouTubeScreen(title: String, description: String, embedPath: String, openUrl: String, onBack: () -> Unit, tag: String) {
  MidnightSubScreen(title, onBack = onBack) {
    Column(
      Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      YouTubeEmbed(embedPath, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp)).testTag("${tag}_player"))
      Column(Modifier.fillMaxWidth().glassCard(18.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(description, color = Midnight.text, fontSize = 14.sp)
        Text(t("Video YouTube'un resmi oynatıcısıyla gösterilir; içerik ve reklamlar YouTube'a aittir. Uygulamadan çıkınca oynatma durur."),
          color = Midnight.text2, fontSize = 12.sp)
      }
      val ctx = LocalContext.current
      OutlinedButton(
        onClick = { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(openUrl))) } catch (_: Exception) { } },
        modifier = Modifier.fillMaxWidth().testTag("${tag}_open_youtube")
      ) { Text(t("YouTube'da Aç (tam ekran)"), color = Midnight.light) }
    }
  }
}

/** Oynatıcı durumu: IFrame API'nin onReady / onError olaylarından gelir. */
private sealed interface PlayerState {
  data object Loading : PlayerState
  data object Ready : PlayerState
  data class Failed(val code: Int) : PlayerState
}

/** YouTube IFrame API hata kodları: kullanıcıya kısa açıklama (kod da gösterilir, destek için). */
private fun errorText(code: Int): String = when (code) {
  2 -> t("Video bağlantısı geçersiz.")
  5 -> t("Bu video uygulama içinde oynatılamıyor.")
  100 -> t("Video kaldırılmış ya da gizlenmiş.")
  101, 150 -> t("Video sahibi uygulama içinde oynatmaya izin vermiyor.")
  152, 153 -> t("YouTube oynatıcısı başlatılamadı.")
  -1 -> t("YouTube'a bağlanılamadı. İnternet bağlantınızı kontrol edin.")
  else -> t("Oynatıcı zamanında açılmadı.")
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
private fun YouTubeEmbed(embedPath: String, modifier: Modifier) {
  val ctx = LocalContext.current
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  // Gömülü oynatıcı, isteğin hangi uygulamadan geldiğini Referer'dan anlar; boş Referer'da oynatıcı açılmaz.
  val base = "https://ozkanakinnn-hash.github.io"
  var state by remember(embedPath) { mutableStateOf<PlayerState>(PlayerState.Loading) }
  val playlist = embedPath.substringAfter("list=", "").takeIf { embedPath.startsWith("videoseries") }
  val videoId = if (playlist == null) embedPath.substringBefore('?') else ""
  val html = remember(embedPath) {
    val target = if (playlist != null) "playerVars:{listType:'playlist',list:'$playlist',playsinline:1,rel:0,origin:'$base'}"
                 else "videoId:'$videoId',playerVars:{playsinline:1,rel:0,origin:'$base'}"
    """<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
<style>html,body{margin:0;padding:0;background:#000;height:100%;overflow:hidden}#p{position:absolute;inset:0;width:100%;height:100%}</style></head>
<body><div id="p"></div>
<script>
function onYouTubeIframeAPIReady(){
  new YT.Player('p',{width:'100%',height:'100%',$target,
    events:{onReady:function(){YtBridge.ready()},onError:function(e){YtBridge.error(e.data)}}});
}
var s=document.createElement('script');s.src='https://www.youtube.com/iframe_api';
s.onerror=function(){YtBridge.error(-1)};document.head.appendChild(s);
</script></body></html>"""
  }
  val webView = remember {
    WebView(ctx).apply {
      settings.javaScriptEnabled = true
      settings.domStorageEnabled = true
      settings.mediaPlaybackRequiresUserGesture = true
      setBackgroundColor(android.graphics.Color.BLACK)
      // Oynatıcı youtube.com çerçevesinde çalışır; WebView varsayılanı üçüncü taraf çerezleri reddeder.
      CookieManager.getInstance().setAcceptCookie(true)
      CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
      webChromeClient = WebChromeClient()
      webViewClient = object : WebViewClient() {
        // Oynatıcı içinden YouTube'a giden bağlantılar YouTube uygulamasında/tarayıcıda açılır
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
          if (!request.isForMainFrame) return false
          try { ctx.startActivity(Intent(Intent.ACTION_VIEW, request.url)) } catch (_: Exception) { }
          return true
        }
      }
    }
  }
  DisposableEffect(webView) {
    val main = Handler(Looper.getMainLooper())
    webView.addJavascriptInterface(object {
      @JavascriptInterface fun ready() { main.post { state = PlayerState.Ready } }
      @JavascriptInterface fun error(code: Int) { main.post { state = PlayerState.Failed(code) } }
    }, "YtBridge")
    onDispose { webView.removeJavascriptInterface("YtBridge") }
  }
  // 20 sn içinde hazır olmazsa siyah kutu yerine açıklama göster
  LaunchedEffect(embedPath) {
    delay(20_000)
    if (state == PlayerState.Loading) state = PlayerState.Failed(0)
  }
  DisposableEffect(lifecycle) {
    val obs = LifecycleEventObserver { _, e ->
      when (e) {
        Lifecycle.Event.ON_PAUSE -> webView.onPause()
        Lifecycle.Event.ON_RESUME -> webView.onResume()
        else -> {}
      }
    }
    lifecycle.addObserver(obs)
    onDispose {
      lifecycle.removeObserver(obs)
      webView.onPause(); webView.loadUrl("about:blank"); webView.destroy()
    }
  }
  Box(modifier.background(Color.Black)) {
    AndroidView(factory = { webView.also { it.loadDataWithBaseURL("$base/", html, "text/html", "utf-8", null) } },
      modifier = Modifier.fillMaxSize())
    when (val st = state) {
      PlayerState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center).size(34.dp), color = Midnight.light, strokeWidth = 3.dp)
      is PlayerState.Failed -> Column(
        Modifier.fillMaxSize().background(Midnight.bg).padding(16.dp).testTag("youtube_player_error"),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Text(errorText(st.code), color = Midnight.text, fontSize = 14.sp, textAlign = TextAlign.Center)
        Text(t("Aşağıdaki düğmeyle YouTube'da açabilirsiniz.") + if (st.code != 0) " (${st.code})" else "",
          color = Midnight.text2, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
      }
      PlayerState.Ready -> {}
    }
  }
}
