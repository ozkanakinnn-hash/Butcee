package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DavetimLightColors = lightColorScheme(
    primary = WarmGold,
    onPrimary = Color.White,
    primaryContainer = ChampagneSurface,
    onPrimaryContainer = EspressoDark,
    secondary = MochaSecondary,
    onSecondary = Color.White,
    secondaryContainer = BlushRose,
    onSecondaryContainer = EspressoDark,
    tertiary = DeepGold,
    onTertiary = Color.White,
    background = CreamBackground,
    onBackground = EspressoDark,
    surface = AlabasterSurface,
    onSurface = EspressoDark,
    surfaceVariant = ChampagneSurface,
    onSurfaceVariant = TaupeMuted,
    outline = ChampagneBorder,
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorContainerRose,
    onErrorContainer = ErrorCrimson
)

private val DavetimDarkColors = darkColorScheme(
    primary = BrightGold,
    onPrimary = DarkEspressoBg,
    primaryContainer = Color(0xFF423023),
    onPrimaryContainer = DarkChampagneText,
    secondary = Color(0xFFD6A89E),
    onSecondary = DarkEspressoBg,
    secondaryContainer = Color(0xFF3E2926),
    onSecondaryContainer = DarkChampagneText,
    tertiary = WarmGold,
    onTertiary = DarkEspressoBg,
    background = DarkEspressoBg,
    onBackground = DarkChampagneText,
    surface = DarkMochaSurface,
    onSurface = DarkChampagneText,
    surfaceVariant = Color(0xFF342620),
    onSurfaceVariant = DarkMutedTaupe,
    outline = Color(0xFF534035),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

val DavetimShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DavetimTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DavetimDarkColors else DavetimLightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DavetimTypography,
        shapes = DavetimShapes,
        content = content
    )
}
