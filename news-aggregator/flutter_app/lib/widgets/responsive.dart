import 'package:flutter/material.dart';

/// iPad / tablet / yatay ekran yardımcıları.
class Breakpoints {
  Breakpoints._();

  /// Tablet sayılır (iPad'in kısa kenarı ≥ 600 pt).
  static bool isTablet(BuildContext context) => MediaQuery.sizeOf(context).shortestSide >= 600;

  /// Kenar menüsü (NavigationRail) ve geniş düzen için yeterli genişlik.
  static bool isWide(BuildContext context) => MediaQuery.sizeOf(context).width >= 840;

  /// Haber akışı iki sütun olacak kadar geniş mi?
  static bool twoColumns(double width) => width >= 900;
}

/// İçeriği okunabilir genişlikte ortalar: telefonda etkisi yok, iPad'de satırlar ekran boyu uzamaz.
class ReadableWidth extends StatelessWidget {
  const ReadableWidth({super.key, required this.child, this.maxWidth = 760});

  final Widget child;
  final double maxWidth;

  @override
  Widget build(BuildContext context) => Align(
    alignment: Alignment.topCenter,
    child: ConstrainedBox(
      constraints: BoxConstraints(maxWidth: maxWidth),
      child: child,
    ),
  );
}

/// Geniş ekranda listeyi ortalamak için yan boşluk (kaydırma tüm genişlikte çalışmaya devam eder).
double readableGutter(double width, {double maxWidth = 820}) => width > maxWidth ? (width - maxWidth) / 2 : 0;
