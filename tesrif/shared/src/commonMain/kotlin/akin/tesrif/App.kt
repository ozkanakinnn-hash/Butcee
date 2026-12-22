@file:OptIn(ExperimentalComposeUiApi::class)

package akin.tesrif

import akin.tesrif.data.AppJson
import akin.tesrif.data.Backend
import akin.tesrif.data.FirebaseConfig
import akin.tesrif.data.UserStore
import akin.tesrif.i18n.LocalStrings
import akin.tesrif.logic.nowMillis
import akin.tesrif.model.Design
import akin.tesrif.platform.Platform
import akin.tesrif.resources.Res
import akin.tesrif.ui.screens.AccountScreen
import akin.tesrif.ui.screens.DesignsScreen
import akin.tesrif.ui.screens.EditScreen
import akin.tesrif.ui.screens.EventScreen
import akin.tesrif.ui.screens.GuestScreen
import akin.tesrif.ui.screens.HomeScreen
import akin.tesrif.ui.screens.NewScreen
import akin.tesrif.ui.screens.PasteScreen
import akin.tesrif.ui.screens.SettingsScreen
import akin.tesrif.ui.screens.ShareScreen
import akin.tesrif.ui.theme.LocalCalm
import akin.tesrif.ui.theme.LocalPalette
import akin.tesrif.ui.theme.LocalType
import akin.tesrif.ui.theme.Shape
import akin.tesrif.ui.theme.TesrifTheme
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.serialization.builtins.ListSerializer

val LocalApp = staticCompositionLocalOf<AppState> { error("AppState yok") }

suspend fun readDesigns(): List<Design> = AppJson.decodeFromString(ListSerializer(Design.serializer()), Res.readBytes("files/designs.json").decodeToString())

fun createAppState(platform: Platform, http: HttpClient, scope: CoroutineScope) = AppState(platform, UserStore(platform.files, scope), scope, ::nowMillis) { onSession ->
  Boot(readDesigns(), Backend(http, AppJson.decodeFromString(FirebaseConfig.serializer(), Res.readBytes("files/firebase.json").decodeToString()), now = ::nowMillis, onSession = onSession))
}

/** iOS girişi (Android durumu Activity dışında saklar). */
@Composable
fun TesrifApp(platform: Platform) {
  val scope = rememberCoroutineScope()
  TesrifRoot(remember { createAppState(platform, Backend.client(), scope).also { it.load() } })
}

@Composable
fun TesrifRoot(app: AppState) {
  val set = app.user.settings
  CompositionLocalProvider(LocalApp provides app, LocalStrings provides app.s) {
    TesrifTheme(set.dark ?: isSystemInDarkTheme(), set.reduceMotion) {
      Box(Modifier.fillMaxSize().background(LocalPalette.current.bg), Alignment.TopCenter) {
        if (app.ready) Shell()
        Snack(Modifier.align(Alignment.BottomCenter))
      }
    }
  }
}

@Composable
private fun Shell() {
  val app = LocalApp.current; val saved = rememberSaveableStateHolder(); val calm = LocalCalm.current
  BackHandler(app.stack.isNotEmpty()) { app.back() }
  AnimatedContent(app.stack.size to app.stack.lastOrNull(), Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter, transitionSpec = {
    val deeper = targetState.first > initialState.first
    if (calm) fadeIn(tween(1)) togetherWith fadeOut(tween(1))
    else (fadeIn(tween(200)) + slideInHorizontally(tween(240)) { if (deeper) it / 12 else -it / 12 }) togetherWith (fadeOut(tween(140)) + slideOutHorizontally(tween(240)) { if (deeper) -it / 12 else it / 12 })
  }) { (depth, place) ->
    saved.SaveableStateProvider("$depth-$place") {
      Box(Modifier.fillMaxSize().background(LocalPalette.current.bg).windowInsetsPadding(WindowInsets.statusBars), Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 640.dp).fillMaxSize()) { Place(place) }
      }
    }
  }
}

@Composable
private fun Place(place: Route?) {
  val app = LocalApp.current
  /** Silinmekte olan davetin ekranı kapanırken boş kalır. */
  @Composable fun with(code: String, body: @Composable (akin.tesrif.model.Event) -> Unit) { app.event(code)?.let { body(it) } }
  when (place) {
    null -> HomeScreen()
    Route.New -> NewScreen()
    is Route.Open -> with(place.code) { EventScreen(it) }
    is Route.Designs -> with(place.code) { DesignsScreen(it) }
    is Route.Edit -> with(place.code) { EditScreen(it, place.section) }
    is Route.Share -> with(place.code) { ShareScreen(it) }
    is Route.GuestPage -> with(place.code) { GuestScreen(it, place.key) }
    is Route.Paste -> with(place.code) { PasteScreen(it) }
    Route.Settings -> SettingsScreen()
    Route.Account -> AccountScreen()
  }
}

@Composable
private fun Snack(modifier: Modifier) {
  val app = LocalApp.current; val c = LocalPalette.current; val m = app.message ?: return
  LaunchedEffect(m) { delay(2500L + m.length * 45); if (app.message == m) app.message = null }
  Text(m, modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)).padding(start = 16.dp, end = 16.dp, bottom = 84.dp).widthIn(max = 520.dp).fillMaxWidth().clip(Shape.control).background(c.ink)
    .padding(horizontal = 18.dp, vertical = 14.dp).semantics { liveRegion = LiveRegionMode.Polite }.testTag("message"), style = LocalType.current.small, color = c.bg)
}
