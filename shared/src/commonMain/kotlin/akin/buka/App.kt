package akin.buka

import akin.buka.ui.AlbumScreen
import akin.buka.ui.HomeScreen
import akin.buka.ui.LocalCalm
import akin.buka.ui.Mint
import akin.buka.ui.MoreScreen
import akin.buka.ui.OfferScreen
import akin.buka.ui.PlayScreen
import akin.buka.platform.Platform
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

@Composable fun BukaApp(platform: Platform) {
  var game by remember { mutableStateOf<Game?>(null) }
  LaunchedEffect(Unit) { game = Game(platform, Game.loadArt()); Game.loadSounds(platform) }
  Box(Modifier.fillMaxSize().background(Mint)) { game?.let { BukaRoot(it) } }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable fun BukaRoot(game: Game) = CompositionLocalProvider(LocalCalm provides game.platform.reduceMotion) {
  BackHandler(game.screen != Screen.Home) { game.screen = Screen.Home }
  // Tablette her şey büyür: düğmeler telefondaki kadar kolay basılsın
  BoxWithConstraints(Modifier.fillMaxSize()) { val d = LocalDensity.current; val k = if (maxWidth >= 600.dp && maxHeight >= 800.dp) 1.45f else 1f
  CompositionLocalProvider(LocalDensity provides Density(d.density * k, 1f)) { AnimatedContent(game.screen, transitionSpec = { (fadeIn(tween(260)) + scaleIn(tween(300), .94f)) togetherWith fadeOut(tween(160)) }) { s ->
    when (s) {
      Screen.Home -> HomeScreen(game)
      Screen.Album -> AlbumScreen(game)
      Screen.More -> MoreScreen(game)
      Screen.Gate -> MoreScreen(game, gateOnly = true)
      Screen.Offer -> OfferScreen(game)
      is Screen.Play -> PlayScreen(game, s)
    }
  } } }
}
