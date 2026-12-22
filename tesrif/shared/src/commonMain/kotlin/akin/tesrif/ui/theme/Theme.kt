package akin.tesrif.ui.theme

import akin.tesrif.platform.SystemBars
import akin.tesrif.resources.Res
import akin.tesrif.resources.baloo
import akin.tesrif.resources.cormorant
import akin.tesrif.resources.figtree
import akin.tesrif.resources.figtree_semibold
import akin.tesrif.resources.marcellus
import akin.tesrif.resources.vibes
import akin.tesrif.resources.yeseva
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font

/** Nar: beyaz zemin, nar kırmızısı (ekranda tek ana eylem), firuze (olumlu durum: yayında, geliyor). */
@Immutable
data class Palette(
  val bg: Color, val surface: Color, val soft: Color, val line: Color, val ink: Color, val muted: Color,
  val nar: Color, val onNar: Color, /** Zemin üstünde okunabilen nar yazısı */ val narText: Color, val narSoft: Color,
  val teal: Color, val tealSoft: Color, val warn: Color, val dark: Boolean,
)
val LightPalette = Palette(
  bg = Color(0xFFFFFAFA), surface = Color(0xFFFFFFFF), soft = Color(0xFFF7ECEE), line = Color(0xFFE6D0D5), ink = Color(0xFF2A0F17), muted = Color(0xFF6D4D56),
  nar = Color(0xFFA30F33), onNar = Color.White, narText = Color(0xFFA30F33), narSoft = Color(0xFFFBE6EA), teal = Color(0xFF0D6F75), tealSoft = Color(0xFFDDF0F0), warn = Color(0xFF8A5200), dark = false,
)
val DarkPalette = Palette(
  bg = Color(0xFF1D0A10), surface = Color(0xFF2B131B), soft = Color(0xFF3A1D26), line = Color(0xFF563540), ink = Color(0xFFFFF0F2), muted = Color(0xFFD3AFB8),
  nar = Color(0xFFFF9DB1), onNar = Color(0xFF3D0212), narText = Color(0xFFFFA9BA), narSoft = Color(0xFF4A1A27), teal = Color(0xFF7FD6DA), tealSoft = Color(0xFF123C40), warn = Color(0xFFF2BE6A), dark = true,
)

@Immutable data class Type(val hero: TextStyle, val title: TextStyle, val section: TextStyle, val strong: TextStyle, val body: TextStyle, val small: TextStyle, val label: TextStyle)
/** Davetiyelerdeki isim yazıları; designs.json'daki font adıyla bulunur. */
@Immutable class CardFonts(private val map: Map<String, FontFamily>) { operator fun get(name: String) = map[name] ?: map.getValue("cormorant") }

val LocalPalette = staticCompositionLocalOf { LightPalette }
val LocalType = staticCompositionLocalOf<Type> { error("Tema yok") }
val LocalCardFonts = staticCompositionLocalOf<CardFonts> { error("Tema yok") }
val LocalCalm = staticCompositionLocalOf { false }

object Shape {
  val card = RoundedCornerShape(10.dp)
  val control = RoundedCornerShape(14.dp)
  val panel = RoundedCornerShape(18.dp)
  val pill = RoundedCornerShape(50)
}

@Composable
fun TesrifTheme(dark: Boolean, calm: Boolean, content: @Composable () -> Unit) {
  val c = if (dark) DarkPalette else LightPalette
  val display = FontFamily(Font(Res.font.yeseva))
  val text = FontFamily(Font(Res.font.figtree, FontWeight.Normal), Font(Res.font.figtree_semibold, FontWeight.SemiBold))
  val fonts = CardFonts(mapOf("vibes" to FontFamily(Font(Res.font.vibes)), "cormorant" to FontFamily(Font(Res.font.cormorant)), "marcellus" to FontFamily(Font(Res.font.marcellus)), "yeseva" to display, "baloo" to FontFamily(Font(Res.font.baloo)), "figtree" to text))
  val type = Type(
    hero = TextStyle(fontFamily = display, fontSize = 34.sp, lineHeight = 40.sp),
    title = TextStyle(fontFamily = display, fontSize = 26.sp, lineHeight = 32.sp),
    section = TextStyle(fontFamily = text, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 25.sp),
    strong = TextStyle(fontFamily = text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    body = TextStyle(fontFamily = text, fontSize = 16.sp, lineHeight = 23.sp),
    small = TextStyle(fontFamily = text, fontSize = 14.sp, lineHeight = 19.sp),
    label = TextStyle(fontFamily = text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 17.sp),
  )
  val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = c.nar, onPrimary = c.onNar, background = c.bg, onBackground = c.ink, surface = c.surface, onSurface = c.ink, surfaceVariant = c.soft, onSurfaceVariant = c.muted, outline = c.line, outlineVariant = c.line,
    error = c.narText, onError = c.onNar, surfaceContainerLow = c.bg, surfaceContainer = c.surface, surfaceContainerHigh = c.surface, surfaceContainerHighest = c.soft, secondaryContainer = c.narSoft, onSecondaryContainer = c.ink,
  )
  SystemBars(dark)
  CompositionLocalProvider(LocalPalette provides c, LocalType provides type, LocalCardFonts provides fonts, LocalCalm provides calm) {
    MaterialTheme(colorScheme = scheme, typography = Typography().let { d -> d.copy(bodyLarge = type.body, bodyMedium = type.body, bodySmall = type.small, titleLarge = type.section, labelLarge = type.strong, headlineSmall = type.section) }, content = content)
  }
}
