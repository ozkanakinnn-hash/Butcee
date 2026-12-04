package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class DavetimSemanticColors(
    val isDark: Boolean,
    val coralAccent: Color,
    val coralDeep: Color,
    val blushAccent: Color,
    val champagneFoil: Color,
    val goldAccent: Color,
    val goldDeep: Color,
    val cardBorder: Color,
    val subtleSurface: Color,
    val sageText: Color,
    val sageContainer: Color,
    val amberText: Color,
    val amberContainer: Color,
    val crimsonText: Color,
    val crimsonContainer: Color
)

@Immutable
data class CategoryAtmosphere(
    val categoryName: String,
    val primaryAccent: Color,
    val softContainer: Color,
    val borderTint: Color,
    val onSoftContainer: Color,
    val moodLabel: String
)

fun categoryAtmosphereFor(eventType: String?, isDark: Boolean = false): CategoryAtmosphere {
    val norm = eventType?.trim()?.lowercase().orEmpty()
    return when {
        norm.contains("düğün") || norm.contains("nikâh") || norm.contains("nikah") -> CategoryAtmosphere(
            categoryName = eventType ?: "Düğün",
            primaryAccent = if (isDark) DarkEditorialCoral else EditorialCoralAccent,
            softContainer = if (isDark) Color(0xFF352A25) else Color(0xFFF6EBE4),
            borderTint = if (isDark) Color(0xFF5C473C) else EditorialBlushAccent,
            onSoftContainer = if (isDark) DarkEditorialTitle else EditorialTitleDark,
            moodLabel = "Şampanya & Romantik Krem"
        )
        norm.contains("nişan") || norm.contains("söz") || norm.contains("teklif") -> CategoryAtmosphere(
            categoryName = eventType ?: "Nişan",
            primaryAccent = if (isDark) Color(0xFFE07A86) else EngagementRosewood,
            softContainer = if (isDark) Color(0xFF39252A) else Color(0xFFF5E3E6),
            borderTint = if (isDark) Color(0xFF5D3A42) else Color(0xFFE7C4CA),
            onSoftContainer = if (isDark) DarkEditorialTitle else EditorialTitleDark,
            moodLabel = "Pudra, Bordo & Bej"
        )
        norm.contains("kına") || norm.contains("bekârlığa") || norm.contains("bekarliga") -> CategoryAtmosphere(
            categoryName = eventType ?: "Kına",
            primaryAccent = if (isDark) OttomanGold else OttomanBurgundy,
            softContainer = if (isDark) Color(0xFF381A22) else Color(0xFFF7E4E8),
            borderTint = if (isDark) Color(0xFF6B3945) else Color(0xFFE2BFC7),
            onSoftContainer = if (isDark) DarkEditorialTitle else EditorialTitleDark,
            moodLabel = "Kadife Bordo & Altın"
        )
        norm.contains("baby") || norm.contains("cinsiyet") -> CategoryAtmosphere(
            categoryName = eventType ?: "Baby Shower",
            primaryAccent = if (isDark) Color(0xFF9AC5EA) else BabySky,
            softContainer = if (isDark) Color(0xFF222D38) else Color(0xFFEDF3F9),
            borderTint = if (isDark) Color(0xFF3C4E60) else Color(0xFFD2E1EE),
            onSoftContainer = if (isDark) DarkEditorialTitle else EditorialTitleDark,
            moodLabel = "Bebek Mavisi, Pudra & Krem"
        )
        norm.contains("mezuniyet") || norm.contains("kurumsal") || norm.contains("açılış") -> CategoryAtmosphere(
            categoryName = eventType ?: "Mezuniyet",
            primaryAccent = if (isDark) Color(0xFF91AEE8) else GraduationNavy,
            softContainer = if (isDark) Color(0xFF1F2737) else Color(0xFFE9EDF5),
            borderTint = if (isDark) Color(0xFF3B4965) else Color(0xFFD0D8E8),
            onSoftContainer = if (isDark) DarkEditorialTitle else EditorialTitleDark,
            moodLabel = "Modern Lacivert & Altın"
        )
        norm.contains("doğum") -> CategoryAtmosphere(
            categoryName = eventType ?: "Doğum günü",
            primaryAccent = if (isDark) DarkEditorialCoral else EditorialCoralAccent,
            softContainer = if (isDark) Color(0xFF382722) else Color(0xFFFCEBE6),
            borderTint = if (isDark) Color(0xFF604138) else Color(0xFFF5C9BE),
            onSoftContainer = if (isDark) DarkEditorialTitle else EditorialTitleDark,
            moodLabel = "Pastel & Canlı Mercan"
        )
        else -> CategoryAtmosphere(
            categoryName = eventType ?: "Özel Etkinlik",
            primaryAccent = if (isDark) DarkEditorialCoral else EditorialCoralAccent,
            softContainer = if (isDark) DarkEditorialElevated else EditorialSecondaryBg,
            borderTint = if (isDark) DarkEditorialBorder else EditorialBlushAccent,
            onSoftContainer = if (isDark) DarkEditorialTitle else EditorialTitleDark,
            moodLabel = "Romantik Editoryal"
        )
    }
}

private val LightSemanticColors = DavetimSemanticColors(
    isDark = false,
    coralAccent = EditorialCoralAccent,
    coralDeep = EditorialCoralPressed,
    blushAccent = EditorialBlushAccent,
    champagneFoil = ChampagneGold,
    goldAccent = EditorialCoralAccent,
    goldDeep = EditorialCoralPressed,
    cardBorder = EditorialHairline,
    subtleSurface = EditorialSecondaryBg,
    sageText = SageSuccess,
    sageContainer = SageContainer,
    amberText = AmberPending,
    amberContainer = AmberContainer,
    crimsonText = ErrorCrimson,
    crimsonContainer = ErrorContainerRose
)

private val DarkSemanticColors = DavetimSemanticColors(
    isDark = true,
    coralAccent = DarkEditorialCoral,
    coralDeep = DarkEditorialCoral,
    blushAccent = DarkEditorialBlush,
    champagneFoil = OttomanGold,
    goldAccent = DarkEditorialCoral,
    goldDeep = DarkEditorialCoral,
    cardBorder = DarkEditorialBorder,
    subtleSurface = DarkEditorialElevated,
    sageText = DarkSageText,
    sageContainer = DarkSageContainer,
    amberText = DarkAmberText,
    amberContainer = DarkAmberContainer,
    crimsonText = DarkErrorText,
    crimsonContainer = DarkErrorContainer
)

private val LocalDavetimColors = staticCompositionLocalOf { LightSemanticColors }

object DavetimThemeExtras {
    val colors: DavetimSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalDavetimColors.current
}

private val DavetimLightColors = lightColorScheme(
    primary = EditorialCoralAccent,
    onPrimary = Color.White,
    primaryContainer = EditorialBlushAccent,
    onPrimaryContainer = EditorialTitleDark,
    secondary = EditorialSecondaryText,
    onSecondary = Color.White,
    secondaryContainer = EditorialSecondaryBg,
    onSecondaryContainer = EditorialTitleDark,
    tertiary = ChampagneGold,
    onTertiary = Color.White,
    background = EditorialBackground,
    onBackground = EditorialTitleDark,
    surface = EditorialCardWhite,
    onSurface = EditorialTitleDark,
    surfaceVariant = EditorialSecondaryBg,
    onSurfaceVariant = EditorialSecondaryText,
    surfaceContainerLow = EditorialBackground,
    surfaceContainer = EditorialCardWhite,
    surfaceContainerHigh = EditorialSecondaryBg,
    outline = EditorialHairline,
    outlineVariant = EditorialHairline,
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorContainerRose,
    onErrorContainer = ErrorCrimson
)

private val DavetimDarkColors = darkColorScheme(
    primary = DarkEditorialCoral,
    onPrimary = DarkEditorialBg,
    primaryContainer = DarkEditorialBlush,
    onPrimaryContainer = DarkEditorialTitle,
    secondary = DarkEditorialMuted,
    onSecondary = DarkEditorialBg,
    secondaryContainer = DarkEditorialElevated,
    onSecondaryContainer = DarkEditorialTitle,
    tertiary = OttomanGold,
    onTertiary = DarkEditorialBg,
    background = DarkEditorialBg,
    onBackground = DarkEditorialTitle,
    surface = DarkEditorialSurface,
    onSurface = DarkEditorialTitle,
    surfaceVariant = DarkEditorialElevated,
    onSurfaceVariant = DarkEditorialMuted,
    surfaceContainerLow = DarkEditorialBg,
    surfaceContainer = DarkEditorialSurface,
    surfaceContainerHigh = DarkEditorialElevated,
    outline = DarkEditorialBorder,
    outlineVariant = DarkEditorialBorder,
    error = DarkErrorText,
    onError = Color(0xFF420808),
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkErrorText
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
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalDavetimColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DavetimTypography,
            shapes = DavetimShapes,
            content = content
        )
    }
}
