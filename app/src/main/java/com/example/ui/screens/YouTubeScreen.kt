package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YouTubeEmbed(embedPath: String, modifier: Modifier) {
  val ctx = LocalContext.current
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  val base = "https://ozkanakinnn-hash.github.io"
  val html = remember(embedPath) {
    val sep = if (embedPath.contains('?')) '&' else '?'
    """<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
<style>html,body{margin:0;padding:0;background:#000;height:100%;overflow:hidden}iframe{position:absolute;inset:0;width:100%;height:100%;border:0}</style></head>
<body><iframe src="https://www.youtube-nocookie.com/embed/$embedPath${sep}playsinline=1&rel=0&origin=$base"
referrerpolicy="strict-origin-when-cross-origin"
allow="accelerometer; autoplay; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe></body></html>"""
  }
  val webView = remember {
    WebView(ctx).apply {
      settings.javaScriptEnabled = true
      settings.domStorageEnabled = true
      settings.mediaPlaybackRequiresUserGesture = true
      setBackgroundColor(android.graphics.Color.BLACK)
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
  AndroidView(factory = { webView.also { it.loadDataWithBaseURL("$base/", html, "text/html", "utf-8", null) } }, modifier = modifier)
}
