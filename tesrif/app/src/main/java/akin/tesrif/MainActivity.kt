package akin.tesrif

import akin.tesrif.data.Backend
import akin.tesrif.platform.AndroidPlatform
import akin.tesrif.ui.parts.LocalSheetModifier
import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class TesrifApplication : Application() {
  val platform by lazy { AndroidPlatform(this, BuildConfig.VERSION_NAME) }
  /** Uygulama açık kaldığı sürece tek durum: ekran dönünce gezinme ve süren yayımlama korunur. */
  val state by lazy { createAppState(platform, Backend.client(), CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)).also { it.load() } }
}

@OptIn(ExperimentalComposeUiApi::class)
class MainActivity : ComponentActivity() {
  private val host get() = application as TesrifApplication

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    host.platform.attach(this)
    // Etiketler resource-id olarak görünür: emülatör denemesi ve Play'in otomatik testi ekranı tanır
    val tags = Modifier.semantics { testTagsAsResourceId = true }
    setContent { CompositionLocalProvider(LocalSheetModifier provides tags) { Box(tags) { TesrifRoot(host.state) } } }
  }

  override fun onDestroy() { host.platform.detach(this); super.onDestroy() }
}
