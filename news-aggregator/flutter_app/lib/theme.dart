import 'package:flutter/material.dart';

/// Marka paleti (Aralık 2026, "Hızlı. Doğru. Sade."): koyu antrasit + beyaz + kırmızı. Bileşenler renkleri buradan
/// okur — `HaberPalette.of(context)`. Koyu: antrasit zemin; açık: beyaz/nötr gri zemin, kırmızı vurgu.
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

  /// Koyu: zemin #111317, kart #1B1E24, ikincil yüzey #23262E, vurgu kırmızı #E10600 (okunur açık ton #FF5A52),
  /// metin #FFFFFF / #A9AEB8, kenarlık #343842.
  static const dark = HaberPalette(
    background: Color(0xFF111317),
    card: Color(0xFF1B1E24),
    surface2: Color(0xFF23262E),
    accent: Color(0xFFE10600),
    accentLight: Color(0xFFFF5A52),
    text: Color(0xFFFFFFFF),
    text2: Color(0xFFA9AEB8),
    border: Color(0xFF343842),
    glow: Color(0x66E10600),
  );

  static const light = HaberPalette(
    background: Color(0xFFF7F7F8),
    card: Colors.white,
    surface2: Color(0xFFEEEFF2),
    accent: Color(0xFFE10600),
    accentLight: Color(0xFFC40500),
    text: Color(0xFF16181D),
    text2: Color(0xFF5F6570),
    border: Color(0xFFE1E3E8),
    glow: Color(0x33E10600),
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
    colors: [accent, Color.lerp(accent, const Color(0xFF7A0300), 0.45)!],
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

/// Uygulama teması: sade, yüksek kontrastlı; koyu modda antrasit palet ([HaberPalette.dark]).
class AppTheme {
  AppTheme._();

  /// Marka paleti (logo ile aynı): koyu antrasit = zemin/ciddiyet, kırmızı = marka vurgusu ve son dakika.
  /// Ad geriye uyumluluk için `navy` kaldı; değeri antrasittir.
  static const navy = Color(0xFF16181D);

  /// Vurgu rengi (seçili sekme, düğmeler, bağlantılar): açık modda koyu kırmızı (beyazda okunur), koyu modda açık kırmızı.
  static const accent = Color(0xFFC40500);
  static const accentDark = Color(0xFFFF5A52);

  /// Son dakika, canlı maç ve "yeni" göstergeleri.
  static const breaking = Color(0xFFE10600);

  /// Başlık yazı tipi (haber başlıkları, sayfa başlıkları): gazete güvenilirliği. Gövde ve arayüz Roboto.
  static const serif = 'Newsreader';

  /// Açık modda nötr açık gri zemin; kartlar beyaz.
  static const paper = Color(0xFFF7F7F8);

  /// Kart yüzeyi (pano kartları).
  static Color card(BuildContext context) => HaberPalette.of(context).card;

  static ThemeData light() => _build(
    brightness: Brightness.light,
    background: paper,
    surfaceHigh: const Color(0xFFEEEFF2),
    onSurface: const Color(0xFF16181D),
    muted: const Color(0xFF5F6570),
    divider: const Color(0xFFE1E3E8),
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
      onPrimary: Colors.white,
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
