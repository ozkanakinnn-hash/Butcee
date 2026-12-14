import 'package:flutter/material.dart';

/// 1.1.1 premium tasarım paleti (merkezî): bileşenler renkleri buradan okur — `HaberPalette.of(context)`.
/// Koyu: referans tasarımın lacivert gece paleti. Açık: aynı yapının kâğıt/lacivert karşılığı (açık tema bozulmaz).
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
    required this.glow,
  });

  /// Referans: ana zemin #070B12, kart #101925, ikincil yüzey #142033, vurgu #2196F3, açık mavi #80CFFF,
  /// metin #F5F7FA / #AAB5C5, kenarlık #263A52.
  static const dark = HaberPalette(
    background: Color(0xFF070B12),
    card: Color(0xFF101925),
    surface2: Color(0xFF142033),
    accent: Color(0xFF2196F3),
    accentLight: Color(0xFF80CFFF),
    text: Color(0xFFF5F7FA),
    text2: Color(0xFFAAB5C5),
    border: Color(0xFF263A52),
    glow: Color(0x662196F3),
  );

  static const light = HaberPalette(
    background: Color(0xFFF6F8FB),
    card: Colors.white,
    surface2: Color(0xFFEAF1F9),
    accent: Color(0xFF1677D2),
    accentLight: Color(0xFF0B5CAD),
    text: Color(0xFF0E1726),
    text2: Color(0xFF5B6B80),
    border: Color(0xFFD9E3EE),
    glow: Color(0x331677D2),
  );

  final Color background;
  final Color card;
  final Color surface2;
  final Color accent;
  final Color accentLight;
  final Color text;
  final Color text2;
  final Color border;
  final Color glow;

  static HaberPalette of(BuildContext context) =>
      Theme.of(context).extension<HaberPalette>() ?? (Theme.of(context).brightness == Brightness.dark ? dark : light);

  /// Seçili kapsül / birincil düğme geçişi.
  LinearGradient get accentGradient => LinearGradient(
    colors: [accent, Color.lerp(accent, const Color(0xFF0D47A1), 0.45)!],
    begin: Alignment.topLeft,
    end: Alignment.bottomRight,
  );

  @override
  HaberPalette copyWith({Color? background, Color? card, Color? surface2, Color? accent, Color? accentLight, Color? text, Color? text2, Color? border, Color? glow}) =>
      HaberPalette(
        background: background ?? this.background,
        card: card ?? this.card,
        surface2: surface2 ?? this.surface2,
        accent: accent ?? this.accent,
        accentLight: accentLight ?? this.accentLight,
        text: text ?? this.text,
        text2: text2 ?? this.text2,
        border: border ?? this.border,
        glow: glow ?? this.glow,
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
      glow: l(glow, other.glow),
    );
  }
}

/// Uygulama teması: sade, yüksek kontrastlı; koyu modda lacivert gece paleti ([HaberPalette.dark]).
class AppTheme {
  AppTheme._();

  /// Marka paleti (logo ile aynı): lacivert = güven/ciddiyet, kırmızı YALNIZCA son dakika ve canlı için.
  static const navy = Color(0xFF0B1F3A);

  /// Vurgu rengi (seçili sekme, düğmeler, bağlantılar): açık modda lacivert, koyu modda okunur açık lacivert.
  static const accent = Color(0xFF16345F);
  static const accentDark = Color(0xFF7FA6E3);

  /// Son dakika, canlı maç ve "yeni" göstergeleri.
  static const breaking = Color(0xFFD62828);

  /// Başlık yazı tipi (haber başlıkları, sayfa başlıkları): gazete güvenilirliği. Gövde ve arayüz Roboto.
  static const serif = 'Newsreader';

  /// Açık modda kâğıt tonu zemin; kartlar beyaz (karma tasarım: A "Gazete" + B "Modern pano").
  static const paper = Color(0xFFFAF8F3);

  /// Kart yüzeyi (pano kartları).
  static Color card(BuildContext context) => HaberPalette.of(context).card;

  static ThemeData light() => _build(
    brightness: Brightness.light,
    background: paper,
    surfaceHigh: const Color(0xFFF0EDE6),
    onSurface: const Color(0xFF14171C),
    muted: const Color(0xFF6B7280),
    divider: const Color(0xFFE5E1D8),
    accentColor: accent,
  );

  static ThemeData dark() => _build(
    brightness: Brightness.dark,
    background: HaberPalette.dark.background,
    surfaceHigh: HaberPalette.dark.surface2,
    onSurface: HaberPalette.dark.text,
    muted: HaberPalette.dark.text2,
    divider: HaberPalette.dark.border,
    accentColor: HaberPalette.dark.accentLight,
  );

  static ThemeData _build({
    required Brightness brightness,
    required Color background,
    required Color surfaceHigh,
    required Color onSurface,
    required Color muted,
    required Color divider,
    required Color accentColor,
  }) {
    final dark = brightness == Brightness.dark;
    final scheme = ColorScheme.fromSeed(seedColor: navy, brightness: brightness).copyWith(
      primary: accentColor,
      onPrimary: dark ? navy : Colors.white,
      error: breaking,
      surface: background,
      onSurface: onSurface,
      onSurfaceVariant: muted,
      surfaceContainerLowest: background,
      surfaceContainerLow: background,
      surfaceContainer: surfaceHigh,
      surfaceContainerHigh: surfaceHigh,
      surfaceContainerHighest: surfaceHigh,
      outline: muted,
      outlineVariant: divider,
    );

    final base = ThemeData(useMaterial3: true, colorScheme: scheme, brightness: brightness);
    final plain = base.textTheme.apply(bodyColor: onSurface, displayColor: onSurface);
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
      extensions: [dark ? HaberPalette.dark : HaberPalette.light],
      scaffoldBackgroundColor: background,
      canvasColor: background,
      dividerColor: divider,
      textTheme: text,
      appBarTheme: AppBarTheme(
        backgroundColor: background,
        foregroundColor: onSurface,
        surfaceTintColor: Colors.transparent,
        scrolledUnderElevation: 0,
        elevation: 0,
        centerTitle: false,
        titleTextStyle: text.titleLarge?.copyWith(fontWeight: FontWeight.w800, letterSpacing: -0.3),
      ),
      tabBarTheme: TabBarThemeData(
        labelColor: Colors.white,
        unselectedLabelColor: muted,
        labelStyle: text.labelLarge?.copyWith(fontWeight: FontWeight.w700),
        unselectedLabelStyle: text.labelLarge?.copyWith(fontWeight: FontWeight.w600),
        indicatorSize: TabBarIndicatorSize.tab,
        indicator: BoxDecoration(color: dark ? HaberPalette.dark.accent : accent, borderRadius: BorderRadius.circular(20)),
        dividerHeight: 0,
        labelPadding: const EdgeInsets.symmetric(horizontal: 14),
        overlayColor: WidgetStateProperty.all(Colors.transparent),
        splashFactory: NoSplash.splashFactory,
      ),
      dividerTheme: DividerThemeData(color: divider, thickness: 1, space: 1),
      listTileTheme: ListTileThemeData(iconColor: muted, textColor: onSurface),
      iconTheme: IconThemeData(color: onSurface),
      progressIndicatorTheme: ProgressIndicatorThemeData(color: accentColor),
      snackBarTheme: SnackBarThemeData(
        behavior: SnackBarBehavior.floating,
        backgroundColor: surfaceHigh,
        contentTextStyle: text.bodyMedium?.copyWith(color: onSurface),
      ),
      popupMenuTheme: PopupMenuThemeData(color: surfaceHigh, surfaceTintColor: Colors.transparent),
      navigationBarTheme: NavigationBarThemeData(
        backgroundColor: background,
        surfaceTintColor: Colors.transparent,
        indicatorColor: accentColor.withValues(alpha: 0.16),
        iconTheme: WidgetStateProperty.resolveWith(
          (states) => IconThemeData(size: 28, color: states.contains(WidgetState.selected) ? accentColor : onSurface),
        ),
      ),
      drawerTheme: DrawerThemeData(backgroundColor: background, surfaceTintColor: Colors.transparent, width: 320),
      bottomSheetTheme: BottomSheetThemeData(backgroundColor: background, surfaceTintColor: Colors.transparent),
    );
  }
}
