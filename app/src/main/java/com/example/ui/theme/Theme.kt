package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.data.AppColorTheme

// ─────────────────────────── MIDNIGHT BLUE (iOS ile aynı palet) ───────────────────────────
// Eski 3 renk teması (Saray/İznik/Zümrüt) kaldırıldı; kayıtlı tercih silinmez, yok sayılır.
private val MidnightDark = darkColorScheme(
  primary = Midnight.accent,
  onPrimary = Color.White,
  primaryContainer = Color(0xFF0B2246),
  onPrimaryContainer = Color(0xFFF4F8FF),
  secondary = Color(0xFF55C8FF),
  onSecondary = Color(0xFF06152F),
  secondaryContainer = Color(0xFF0B2246),
  onSecondaryContainer = Color(0xFFF4F8FF),
  tertiary = Color(0xFF55C8FF),
  onTertiary = Color(0xFF06152F),
  background = Color(0xFF06152F),
  onBackground = Color(0xFFF4F8FF),
  surface = Color(0xFF102D55),
  onSurface = Color(0xFFF4F8FF),
  surfaceVariant = Color(0xFF0B2246),
  onSurfaceVariant = Color(0xFFA9C4E5),
  surfaceContainer = Color(0xFF0E2850),
  surfaceContainerHigh = Color(0xFF133461),
  surfaceContainerLow = Color(0xFF0B2246),
  outline = Color(0xFF1B5792),
  outlineVariant = Color(0xFF1B5792).copy(alpha = 0.5f),
  error = Color(0xFFFF8A80)
)

private val MidnightLight = lightColorScheme(
  primary = Midnight.accent,
  onPrimary = Color.White,
  primaryContainer = Color(0xFFE9F1FC),
  onPrimaryContainer = Color(0xFF0B1E3A),
  secondary = Color(0xFF0B6FD8),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFE9F1FC),
  onSecondaryContainer = Color(0xFF0B1E3A),
  tertiary = Color(0xFF0B6FD8),
  onTertiary = Color.White,
  background = Color(0xFFEEF4FC),
  onBackground = Color(0xFF0B1E3A),
  surface = Color.White,
  onSurface = Color(0xFF0B1E3A),
  surfaceVariant = Color(0xFFE9F1FC),
  onSurfaceVariant = Color(0xFF4A6385),
  surfaceContainer = Color(0xFFF4F8FE),
  surfaceContainerHigh = Color.White,
  surfaceContainerLow = Color(0xFFE9F1FC),
  outline = Color(0xFFC3D6EE),
  outlineVariant = Color(0xFFC3D6EE).copy(alpha = 0.6f),
  error = Color(0xFFD93025)
)

@Suppress("UNUSED_PARAMETER")
fun colorSchemeFor(theme: AppColorTheme, dark: Boolean): ColorScheme = if (dark) MidnightDark else MidnightLight

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  colorTheme: AppColorTheme = AppColorTheme.SARAY,
  content: @Composable () -> Unit
) {
  val colorScheme = colorSchemeFor(colorTheme, darkTheme)
  val view = LocalView.current

  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as Activity).window
      // Kenardan kenara (edge-to-edge): çubuklar şeffaf, renk içerikten gelir.
      // Window.setStatusBarColor/setNavigationBarColor Android 15'te kullanımdan kalktı.
      val insetsController = WindowCompat.getInsetsController(window, view)
      insetsController.isAppearanceLightStatusBars = !darkTheme
      insetsController.isAppearanceLightNavigationBars = !darkTheme
    }
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    content = content
  )
}

/** Uygulamanın o anki teması koyu mu? (Sistem ayarı değil, kullanıcının seçtiği tema.) */
@Composable @androidx.compose.runtime.ReadOnlyComposable
fun isAppInDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f
