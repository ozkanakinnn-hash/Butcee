package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Midnight Blue tasarım sistemi (iOS `Core/Theme.swift` → `enum Midnight` ile aynı değerler).
 * Koyu/açık değerler, kullanıcının seçtiği moda göre [isAppInDarkTheme] ile seçilir.
 */
object Midnight {
  val accent = Color(0xFF168BFA)          // Ana vurgu (dolgu)

  val bg @Composable @ReadOnlyComposable get() = pick(0xFF06152F, 0xFFEEF4FC)
  val bg2 @Composable @ReadOnlyComposable get() = pick(0xFF081C3B, 0xFFE2ECF9)
  val card @Composable @ReadOnlyComposable get() = pick(0xFF102D55, 0xFFFFFFFF)
  val well @Composable @ReadOnlyComposable get() = pick(0xFF0B2246, 0xFFE9F1FC)
  val border @Composable @ReadOnlyComposable get() = pick(0xFF1B5792, 0xFFC3D6EE)
  val light @Composable @ReadOnlyComposable get() = pick(0xFF55C8FF, 0xFF0B6FD8)   // Vurgu metni / ikon
  val bright @Composable @ReadOnlyComposable get() = pick(0xFF16B9FF, 0xFF0A84F0)
  val text @Composable @ReadOnlyComposable get() = pick(0xFFF4F8FF, 0xFF0B1E3A)
  val text2 @Composable @ReadOnlyComposable get() = pick(0xFFA9C4E5, 0xFF4A6385)
  val danger @Composable @ReadOnlyComposable get() = pick(0xFFFF8A80, 0xFFD93025)
  val success = Color(0xFF34C77B)

  /** Seçili öğe dolgusu: açık maviden ana maviye. */
  val selectedBrush = Brush.linearGradient(listOf(Color(0xFF16B9FF), Color(0xFF168BFA)))

  @Composable @ReadOnlyComposable
  private fun pick(dark: Long, light: Long) = if (isAppInDarkTheme()) Color(dark) else Color(light)
}

/**
 * Cam kart: yarı saydam gradyan zemin + ışıklı ince kenar + yumuşak gölge.
 * [glow] öne çıkan kartlar için mavi ışıma.
 */
fun Modifier.glassCard(radius: Dp = 22.dp, glow: Boolean = false): Modifier = composed {
  val shape = RoundedCornerShape(radius)
  val dark = isAppInDarkTheme()
  val card = Midnight.card
  val bg2 = Midnight.bg2
  val light = Midnight.light
  val border = Midnight.border
  this
    .shadow(
      elevation = if (glow) 14.dp else if (dark) 8.dp else 4.dp,
      shape = shape,
      ambientColor = if (glow) Midnight.accent else Color.Black,
      spotColor = if (glow) Midnight.accent.copy(alpha = 0.5f) else if (dark) Color.Black else Color(0xFF1F406F).copy(alpha = 0.25f)
    )
    .clip(shape)
    .background(Brush.linearGradient(listOf(card.copy(alpha = if (dark) 0.94f else 1f), bg2.copy(alpha = if (dark) 0.9f else 0.6f)),
      start = Offset.Zero, end = Offset.Infinite))
    .border(1.dp, Brush.linearGradient(listOf(light.copy(alpha = if (glow) 0.6f else 0.34f), border.copy(alpha = 0.55f), border.copy(alpha = 0.22f))), shape)
}

/** Kart içi gömme alan (ör. sayaç kutuları). */
fun Modifier.wellBox(radius: Dp = 14.dp, shape: Shape = RoundedCornerShape(radius)): Modifier = composed {
  this.clip(shape).background(Midnight.well).border(1.dp, Midnight.border.copy(alpha = 0.45f), shape)
}

/** Ekranların arkasındaki ortak gece mavisi zemin (iOS MidnightBackdrop). */
@Composable
fun MidnightBackdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
  val bg = Midnight.bg
  val bg2 = Midnight.bg2
  Box(
    modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(bg2, bg, bg)))
      .background(Brush.radialGradient(listOf(Midnight.accent.copy(alpha = 0.16f), Color.Transparent), center = Offset(900f, 0f), radius = 1100f))
      .background(Brush.radialGradient(listOf(Midnight.bright.copy(alpha = 0.06f), Color.Transparent), center = Offset(0f, 1700f), radius = 950f)),
    content = content
  )
}
