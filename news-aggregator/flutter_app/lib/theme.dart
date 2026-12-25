import 'package:flutter/material.dart';
import 'package:flutter/services.dart' show SystemUiOverlayStyle;

/// Marka paleti (1.2, "lacivert"): üst bölüm iki temada da lacivert, vurgu mavi. Kırmızı yalnız şu an süren son
/// dakika ve canlı maç için. Bileşenler renkleri buradan okur: `HaberPalette.of(context)`.
@immutable
class HaberPalette extends ThemeExtension<HaberPalette> {
  const HaberPalette({
    required this.background,
    required this.card,
    required this.surface2,
    required this.accent,
    required this.accentLight,
    required this.text,
    required this.text2,
    required this.border,
    required this.nav,
    required this.liveText,
    required this.up,
    required this.down,
  });

  static const dark = HaberPalette(
    background: Color(0xFF0A1322),
    card: Color(0xFF111F35),
    surface2: Color(0xFF1A2B45),
    accent: Color(0xFF1257A8),
    accentLight: Color(0xFF6BB3F8),
    text: Color(0xFFF5F7FA),
    text2: Color(0xFFA9B6C8),
    border: Color(0xFF1F2F48),
    nav: Color(0xFF0D192B),
    liveText: Color(0xFFFF6A6E),
    up: Color(0xFF4CC38A),
    down: Color(0xFFF08A8A),
  );

  static const light = HaberPalette(
    background: Colors.white,
    card: Color(0xFFEEF4FA),
    surface2: Color(0xFFE2EBF5),
    accent: Color(0xFF1257A8),
    accentLight: Color(0xFF1257A8),
    text: Color(0xFF0B1F3A),
    text2: Color(0xFF51647C),
    border: Color(0xFFD9E2EC),
    nav: Colors.white,
    liveText: Color(0xFFC4161C),
    up: Color(0xFF177245),
    down: Color(0xFFB3261E),
  );

  /// Üst bölüm (uygulama çubuğu ve sekmeler): iki temada aynı.
  static const header = Color(0xFF0B1F3A);
  static const headerMuted = Color(0xFFB3C4D9);
  static const headerAccent = Color(0xFF6BB3F8);

  final Color background;

  /// Bant ve kutu yüzeyi (bölüm ayracı, bülten bandı).
  final Color card;
  final Color surface2;

  /// Dolu düğme zemini (üstünde beyaz yazı).
  final Color accent;

  /// Bağlantı, kategori adı ve seçili öğe rengi.
  final Color accentLight;
  final Color text;
  final Color text2;
  final Color border;

  /// Alt bar zemini.
  final Color nav;

  /// Son dakika / canlı yazısı (zemin üstünde okunur kırmızı). Dolgu için [AppTheme.breaking].
  final Color liveText;

  /// Yükselen / düşen değer.
  final Color up;
  final Color down;

  static HaberPalette of(BuildContext context) =>
      Theme.of(context).extension<HaberPalette>() ?? (Theme.of(context).brightness == Brightness.dark ? dark : light);

  @override
  HaberPalette copyWith({
    Color? background,
    Color? card,
    Color? surface2,
    Color? accent,
    Color? accentLight,
    Color? text,
    Color? text2,
    Color? border,
    Color? nav,
    Color? liveText,
    Color? up,
    Color? down,
  }) => HaberPalette(
    background: background ?? this.background,
    card: card ?? this.card,
    surface2: surface2 ?? this.surface2,
    accent: accent ?? this.accent,
    accentLight: accentLight ?? this.accentLight,
    text: text ?? this.text,
    text2: text2 ?? this.text2,
    border: border ?? this.border,
    nav: nav ?? this.nav,
    liveText: liveText ?? this.liveText,
    up: up ?? this.up,
    down: down ?? this.down,
  );

  @override
  HaberPalette lerp(ThemeExtension<HaberPalette>? other, double t) {
    if (other is! HaberPalette) return this;
    Color l(Color a, Color b) => Color.lerp(a, b, t)!;
    return HaberPalette(
      background: l(background, other.background),
      card: l(card, other.card),
      surface2: l(surface2, other.surface2),
      accent: l(accent, other.accent),
      accentLight: l(accentLight, other.accentLight),
      text: l(text, other.text),
      text2: l(text2, other.text2),
      border: l(border, other.border),
      nav: l(nav, other.nav),
      liveText: l(liveText, other.liveText),
      up: l(up, other.up),
      down: l(down, other.down),
    );
  }
}

/// Uygulama teması: lacivert, sade, yüksek kontrastlı.
class AppTheme {
  AppTheme._();

  /// Marka laciverti (üst bölüm, bildirim rengi).
  static const navy = HaberPalette.header;

  /// Son dakika ve canlı maç dolgusu (üstünde beyaz yazı).
  static const breaking = Color(0xFFD92B32);

  /// Başlık yazı tipi (haber başlıkları, sayfa başlıkları): gazete güvenilirliği. Gövde ve arayüz Roboto.
  static const serif = 'Newsreader';

  /// Kart yüzeyi (pano kartları).
  static Color card(BuildContext context) => HaberPalette.of(context).card;

  static ThemeData light() => _build(Brightness.light, HaberPalette.light);
  static ThemeData dark() => _build(Brightness.dark, HaberPalette.dark);

  static ThemeData _build(Brightness brightness, HaberPalette p) {
    final dark = brightness == Brightness.dark;
    final scheme = ColorScheme.fromSeed(seedColor: p.accent, brightness: brightness).copyWith(
      primary: p.accentLight,
      onPrimary: dark ? p.background : Colors.white,
      primaryContainer: p.surface2,
      onPrimaryContainer: p.text,
      secondaryContainer: p.surface2,
      onSecondaryContainer: p.text,
      error: breaking,
      onError: Colors.white,
      surface: p.background,
      onSurface: p.text,
      onSurfaceVariant: p.text2,
      surfaceContainerLowest: p.background,
      surfaceContainerLow: p.background,
      surfaceContainer: p.card,
      surfaceContainerHigh: p.card,
      surfaceContainerHighest: p.surface2,
      outline: p.text2,
      outlineVariant: p.border,
    );

    final base = ThemeData(useMaterial3: true, colorScheme: scheme, brightness: brightness);
    final plain = base.textTheme.apply(bodyColor: p.text, displayColor: p.text);
    TextStyle? serif(TextStyle? t) => t?.copyWith(fontFamily: AppTheme.serif, letterSpacing: -0.2);
    // Haber başlıkları serif (Newsreader); arayüz metinleri (etiket, gövde, küçük başlık) sans.
    final text = plain.copyWith(
      displayLarge: serif(plain.displayLarge),
      displayMedium: serif(plain.displayMedium),
      displaySmall: serif(plain.displaySmall),
      headlineLarge: serif(plain.headlineLarge),
      headlineMedium: serif(plain.headlineMedium),
      headlineSmall: serif(plain.headlineSmall),
      titleLarge: serif(plain.titleLarge),
      titleMedium: serif(plain.titleMedium)?.copyWith(fontSize: 17.5, height: 1.25),
    );

    return base.copyWith(
      extensions: [p],
      scaffoldBackgroundColor: p.background,
      canvasColor: p.background,
      dividerColor: p.border,
      textTheme: text,
      // Üst bölüm iki temada da lacivert, yazı beyaz
      appBarTheme: AppBarTheme(
        backgroundColor: HaberPalette.header,
        foregroundColor: Colors.white,
        surfaceTintColor: Colors.transparent,
        systemOverlayStyle: SystemUiOverlayStyle.light,
        scrolledUnderElevation: 0,
        elevation: 0,
        centerTitle: false,
        iconTheme: const IconThemeData(color: Colors.white),
        titleTextStyle: text.titleLarge?.copyWith(color: Colors.white, fontSize: 24, fontWeight: FontWeight.w700),
      ),
      // Altı çizgili metin sekmeleri (lacivert üst bölümde)
      tabBarTheme: TabBarThemeData(
        labelColor: Colors.white,
        unselectedLabelColor: HaberPalette.headerMuted,
        labelStyle: text.labelLarge?.copyWith(fontSize: 15, fontWeight: FontWeight.w700),
        unselectedLabelStyle: text.labelLarge?.copyWith(fontSize: 15, fontWeight: FontWeight.w500),
        indicatorSize: TabBarIndicatorSize.label,
        indicator: const UnderlineTabIndicator(borderSide: BorderSide(color: HaberPalette.headerAccent, width: 3)),
        dividerHeight: 0,
        labelPadding: const EdgeInsets.symmetric(horizontal: 11),
        overlayColor: WidgetStateProperty.all(Colors.transparent),
        splashFactory: NoSplash.splashFactory,
      ),
      dividerTheme: DividerThemeData(color: p.border, thickness: 1, space: 1),
      listTileTheme: ListTileThemeData(iconColor: p.text2, textColor: p.text),
      iconTheme: IconThemeData(color: p.text),
      progressIndicatorTheme: ProgressIndicatorThemeData(color: p.accentLight),
      snackBarTheme: SnackBarThemeData(
        behavior: SnackBarBehavior.floating,
        backgroundColor: p.surface2,
        contentTextStyle: text.bodyMedium?.copyWith(color: p.text),
        actionTextColor: p.accentLight,
      ),
      popupMenuTheme: PopupMenuThemeData(color: p.card, surfaceTintColor: Colors.transparent),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          backgroundColor: p.accent,
          foregroundColor: Colors.white,
          disabledBackgroundColor: p.surface2,
          disabledForegroundColor: p.text2,
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
        ),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          foregroundColor: p.accentLight,
          side: BorderSide(color: p.accentLight),
          padding: const EdgeInsets.symmetric(horizontal: 14),
          textStyle: text.labelLarge?.copyWith(fontWeight: FontWeight.w700),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
        ),
      ),
      navigationRailTheme: NavigationRailThemeData(
        backgroundColor: p.nav,
        indicatorColor: Colors.transparent,
        selectedIconTheme: IconThemeData(color: p.accentLight),
        unselectedIconTheme: IconThemeData(color: p.text2),
        selectedLabelTextStyle: text.labelMedium?.copyWith(color: p.accentLight, fontWeight: FontWeight.w700),
        unselectedLabelTextStyle: text.labelMedium?.copyWith(color: p.text2),
      ),
      bottomSheetTheme: BottomSheetThemeData(backgroundColor: p.background, surfaceTintColor: Colors.transparent),
    );
  }
}
