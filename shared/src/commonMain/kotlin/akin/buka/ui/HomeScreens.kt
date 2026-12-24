package akin.buka.ui

import akin.buka.Game
import akin.buka.Screen
import akin.buka.game.drawStill
import akin.buka.model.Level
import akin.buka.model.PathData
import akin.buka.platform.Sfx
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Buka'ya dokununca sırayla bu renklere bürünür. */
private val SKINS = listOf("yesil", "mavi", "mor", "pembe", "kirmizi", "turuncu", "sari")

@Composable private fun SoundButton(game: Game) = ToyButton(if (game.progress.sound) Icon.SOUND else Icon.MUTE, if (game.progress.sound) game.text.soundOff else game.text.soundOn, "sound") { game.toggleSound() }

@Composable fun HomeScreen(game: Game) {
  var skin by remember { mutableIntStateOf(0) }
  BoxWithConstraints(Modifier.fillMaxSize().testTag("home_screen")) {
    Jungle(Modifier.fillMaxSize(), .66f)
    val h = maxHeight; val buka = minOf(maxWidth * .86f, h * .43f)
    // Buka tepenin üstünde durur
    Box(Modifier.align(Alignment.TopCenter).offset(y = h * .715f - buka * .93f).size(buka).testTag("home_buka")
      .semantics { contentDescription = "Buka"; role = Role.Button }
      .pointerInput(Unit) { detectTapGestures(onPress = { skin++; game.sfx(Sfx.BOING) }) }) {
      BukaView(game.art.buka, game.art.book.colors.getValue(SKINS[skin % SKINS.size]).hex.hex(), Modifier.fillMaxSize())
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Row(Modifier.fillMaxWidth(), Arrangement.End) { SoundButton(game) }
      LogoView(game.art.logo, game.art.buka, Modifier.width(minOf(this@BoxWithConstraints.maxWidth * .82f, h * .38f)))
      Spacer(Modifier.weight(1f))
      Row(Modifier.padding(bottom = 12.dp), Arrangement.spacedBy(18.dp), Alignment.Bottom) {
        Spacer(Modifier.width(74.dp))
        Pulse { ToyButton(Icon.PLAY, game.text.play, "play", 122.dp, Coral) { game.sfx(Sfx.TAP); game.playNext() } }
        ToyButton(Icon.GRID, game.text.album, "home_album", 74.dp) { game.sfx(Sfx.TAP); game.screen = Screen.Album }
      }
    }
  }
}

/** İlk [akin.buka.FREE] resim ve boyanmış her resim açıktır; kilitlisi küçük kilitle görünür. Biten resim onun renkleriyle durur. */
@Composable fun AlbumScreen(game: Game) = Box(Modifier.fillMaxSize().testTag("album_screen")) {
  Jungle(Modifier.fillMaxSize(), .84f)
  val palette = remember { game.art.book.colors.mapValues { it.value.hex.hex() } }
  Column(Modifier.fillMaxSize().safeDrawingPadding().padding(top = 14.dp)) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
      ToyButton(Icon.HOME, game.text.home, "home") { game.sfx(Sfx.TAP); game.screen = Screen.Home }
      Label(game.text.album, 34.sp)
      SoundButton(game)
    }
    LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.fillMaxSize().testTag("album_list"), rememberLazyGridState(remember { game.albumStart }), contentPadding = PaddingValues(18.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      itemsIndexed(game.levels, key = { _, l -> l.id }) { i, l -> Card(game, l, i, palette) }
      item(span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), Alignment.Center) { TextButton(game.text.grownUps, "grown_ups_album", color = Paper, size = 17.sp) { game.sfx(Sfx.TAP); game.openGate() } } }
    }
  }
}

@Composable private fun Card(game: Game, l: Level, i: Int, palette: Map<String, androidx.compose.ui.graphics.Color>) {
  val free = game.isOpen(i); val colors = game.progress.done[l.id]; val paths = remember(l.id) { l.shapes.map { PathData(it.d).toPath() } }
  val shape = RoundedCornerShape(30.dp); var down by remember { mutableStateOf(false) }
  val k by animateFloatAsState(if (down) .94f else 1f, spring(.5f, 900f))
  fun open() { game.sfx(Sfx.TAP); game.open(i) }
  Column(Modifier.graphicsLayer { scaleX = k; scaleY = k }.clip(shape).background(if (colors != null) l.ground.hex() else Paper).border(4.5.dp, Ink, shape).testTag("level_${l.id}")
    .semantics(mergeDescendants = true) { contentDescription = if (free) game.name(l) else "${game.name(l)}, ${game.text.locked}"; role = Role.Button; onClick { open(); true } }
    .pointerInput(l.id) { detectTapGestures(onPress = { down = true; tryAwaitRelease(); down = false }, onTap = { open() }) }.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Box {
      Canvas(Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer { alpha = if (free) 1f else .38f }) { inArt { drawStill(l, paths, palette, colors ?: emptyMap()); l.face?.let { drawFace(it, if (colors != null) 1f else 0f) } } }
      if (!free) LockBadge(Modifier.align(Alignment.TopEnd))
    }
    Label(game.name(l), 19.sp, Modifier.padding(top = 6.dp, bottom = 2.dp))
  }
}
