import 'package:flutter/material.dart';

/// Uygulama teması: sade, yüksek kontrastlı; koyu modda tam siyah (#000000) zemin.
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
  static Color card(BuildContext context) =>
      Theme.of(context).brightness == Brightness.dark ? const Color(0xFF121214) : Colors.white;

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
    background: Colors.black,
    surfaceHigh: const Color(0xFF1C1C1E),
    onSurface: const Color(0xFFF5F5F7),
    muted: const Color(0xFF8E8E93),
    divider: const Color(0xFF1F1F22),
    accentColor: accentDark,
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
        indicator: BoxDecoration(color: dark ? const Color(0xFF1E3A66) : accent, borderRadius: BorderRadius.circular(20)),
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
