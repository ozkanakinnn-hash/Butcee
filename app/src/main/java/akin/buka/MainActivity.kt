package akin.buka

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId

class MainActivity : ComponentActivity() {
  private val platform by lazy { AndroidPlatform(applicationContext, if (BuildConfig.BUILD_TYPE == "release") null else TestShop()) }

  @OptIn(ExperimentalComposeUiApi::class)
  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    setContent { Box(Modifier.semantics { testTagsAsResourceId = true }) { BukaApp(platform) } }
  }
  override fun onStop() { platform.stopAll(); super.onStop() }
}
