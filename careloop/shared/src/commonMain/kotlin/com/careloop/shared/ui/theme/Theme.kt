// PORT-MANUAL: durum çubuğu rengi iOS tarafında sistem tarafından yönetilir.
package com.careloop.shared.ui.theme

import com.careloop.shared.model.*
import com.careloop.shared.logic.*
import com.careloop.shared.i18n.*
import com.careloop.shared.data.*
import com.careloop.shared.compat.*
import com.careloop.shared.security.*
import com.careloop.shared.family.*
import com.careloop.shared.reports.*
import com.careloop.shared.platform.*
import com.careloop.shared.ui.*
import com.careloop.shared.ui.screens.*
import com.careloop.shared.ui.components.*
import com.careloop.shared.ui.viewmodel.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CareLoopLightColorScheme = lightColorScheme(
    primary = SoftCarePrimaryDeep,
    onPrimary = Color.White,
    primaryContainer = SoftCareMint,
    onPrimaryContainer = SoftCareDarkPetrol,
    secondary = SoftCareDarkPetrol,
    onSecondary = Color.White,
    secondaryContainer = SoftCareMintSoft,
    onSecondaryContainer = SoftCareDarkPetrol,
    tertiary = SoftCareWarning,
    onTertiary = Color(0xFF2E1900),
    tertiaryContainer = SoftCareWarningContainerLight,
    onTertiaryContainer = SoftCareWarningTextLight,
    background = SoftCareLightBg,
    onBackground = SoftCareLightText,
    surface = SoftCareLightSurface,
    onSurface = SoftCareLightText,
    surfaceVariant = SoftCareLightSurfaceVariant,
    onSurfaceVariant = SoftCareLightMuted,
    error = StatusAlert,
    onError = Color.White,
    errorContainer = StatusAlertContainerLight,
    onErrorContainer = Color(0xFF6B1113),
    outline = Color(0xFFC5DBD7),
    outlineVariant = Color(0xFFDDECE8)
)

private val CareLoopDarkColorScheme = darkColorScheme(
    primary = SoftCarePrimaryDark,
    onPrimary = Color(0xFF042B27),
    primaryContainer = SoftCareDarkPetrol,
    onPrimaryContainer = SoftCareMint,
    secondary = SoftCareMint,
    onSecondary = SoftCareDarkPetrol,
    secondaryContainer = Color(0xFF1A3C41),
    onSecondaryContainer = SoftCareMint,
    tertiary = SoftCareWarning,
    onTertiary = Color(0xFF2E1900),
    tertiaryContainer = SoftCareWarningContainerDark,
    onTertiaryContainer = Color(0xFFFFDFB8),
    background = SoftCareDarkBg,
    onBackground = SoftCareDarkText,
    surface = SoftCareDarkSurface,
    onSurface = SoftCareDarkText,
    surfaceVariant = SoftCareDarkSurfaceVariant,
    onSurfaceVariant = SoftCareDarkMuted,
    error = StatusAlertDark,
    onError = Color(0xFF560006),
    errorContainer = StatusAlertContainerDark,
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF2D4548),
    outlineVariant = Color(0xFF223538)
)

val CareLoopShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalCareLoopUiMode = staticCompositionLocalOf { UiMode.STANDARD }

object CareLoopTheme {
    val extended: CareLoopExtendedColors
        @Composable get() = LocalCareLoopColors.current

    val uiMode: UiMode
        @Composable get() = LocalCareLoopUiMode.current
}

@Composable
fun CareLoopTheme(
    themeMode: String = "system",
    largeAccessibilityMode: Boolean = false,
    uiMode: UiMode = if (largeAccessibilityMode) UiMode.SIMPLE else UiMode.STANDARD,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) CareLoopDarkColorScheme else CareLoopLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(
        LocalCareLoopColors provides extendedColors,
        LocalCareLoopUiMode provides uiMode
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildCareLoopTypography(largeAccessibilityMode = largeAccessibilityMode),
            shapes = CareLoopShapes,
            content = content
        )
    }
}
