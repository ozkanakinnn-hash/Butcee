import 'dart:math' as math;

import 'package:flutter/material.dart';

import '../backend/news_repository.dart';
import '../backend/schema/extra_records.dart';
import '../l10n/app_strings.dart';
import '../services/weather_service.dart';
import '../widgets/market_panel.dart' show formatTr;
import '../widgets/responsive.dart';
import '../widgets/weather_card.dart';

/// Piyasalar sekmesi: Dolar, Euro (TCMB gösterge), gram ve ons altın (Truncgil) — güncel değer, değişim ve son 14
/// günün saatlik grafiği (sunucu: market.js → market/latest + market/history), altta hava durumu.
class MarketsPage extends StatelessWidget {
  const MarketsPage({super.key, this.repository = const NewsRepository(), this.weather});

  final NewsRepository repository;
  final WeatherService? weather;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final muted = theme.colorScheme.onSurfaceVariant;
    return Scaffold(
      appBar: AppBar(title: Text(s.markets)),
      body: ReadableWidth(
        child: StreamBuilder<MarketSnapshot?>(
          stream: repository.watchMarket(),
          builder: (context, snap) {
            if (snap.connectionState == ConnectionState.waiting && !snap.hasData) {
              return const Center(child: CircularProgressIndicator());
            }
            final m = snap.data;
            if (m == null || m.items.isEmpty) return Center(child: Text(s.marketUnavailable, style: TextStyle(color: muted)));
            return StreamBuilder<MarketHistory>(
              stream: repository.watchMarketHistory(),
              builder: (context, hs) {
                final h = hs.data ?? const MarketHistory.empty();
                return ListView(
                  key: const ValueKey('markets-list'),
                  padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
                  children: [
                    for (final it in m.items) MarketChartCard(item: it, points: h.series[it.id] ?? const []),
                    if (m.source.isNotEmpty)
                      Padding(
                        padding: const EdgeInsets.only(top: 4),
                        child: Text(m.source, style: theme.textTheme.bodySmall?.copyWith(color: muted)),
                      ),
                    if (weather != null) ...[
                      const SizedBox(height: 20),
                      WeatherCard(service: weather!, padding: EdgeInsets.zero),
                    ],
                  ],
                );
              },
            );
          },
        ),
      ),
    );
  }
}

/// Tek piyasa kalemi: değer, günlük değişim, 14 günlük çizgi grafik, en yüksek / en düşük.
class MarketChartCard extends StatelessWidget {
  const MarketChartCard({super.key, required this.item, required this.points});

  final MarketItem item;
  final List<(DateTime, double)> points;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final muted = theme.colorScheme.onSurfaceVariant;
    final ch = item.changePct ?? 0;
    final color = ch > 0 ? const Color(0xFF16A34A) : ch < 0 ? const Color(0xFFDC2626) : muted;
    final dec = item.id == 'usdtry' || item.id == 'eurtry' ? 3 : (item.value >= 1000 ? 0 : 2);
    String fmt(double v) => '${item.unit == '\$' ? '\$' : ''}${formatTr(v, dec)}${item.unit == '₺' ? ' ₺' : ''}';
    final values = points.map((p) => p.$2).toList();
    return Container(
      key: ValueKey('market-${item.id}'),
      margin: const EdgeInsets.only(bottom: 12),
      padding: const EdgeInsets.fromLTRB(16, 14, 16, 12),
      decoration: BoxDecoration(color: theme.colorScheme.surfaceContainer, borderRadius: BorderRadius.circular(18)),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.end,
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(item.label, style: theme.textTheme.labelLarge?.copyWith(color: muted)),
                    Text(fmt(item.value), style: theme.textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.w800)),
                  ],
                ),
              ),
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
                decoration: BoxDecoration(color: color.withValues(alpha: 0.12), borderRadius: BorderRadius.circular(8)),
                child: Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    if (ch != 0) Icon(ch > 0 ? Icons.arrow_drop_up_rounded : Icons.arrow_drop_down_rounded, color: color, size: 22),
                    Text(
                      item.changePct == null ? '–' : '%${formatTr(ch.abs(), 2)}',
                      style: theme.textTheme.labelLarge?.copyWith(color: color, fontWeight: FontWeight.w800),
                    ),
                  ],
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),
          if (values.length >= 2) ...[
            SizedBox(
              height: 72,
              width: double.infinity,
              child: CustomPaint(painter: SparklinePainter(values, color: values.last >= values.first ? const Color(0xFF16A34A) : const Color(0xFFDC2626))),
            ),
            const SizedBox(height: 8),
            Text(
              '${s.lastDays} · ${s.dayHigh} ${fmt(values.reduce(math.max))} · ${s.dayLow} ${fmt(values.reduce(math.min))}',
              style: theme.textTheme.bodySmall?.copyWith(color: muted),
            ),
          ] else
            Text(s.noHistoryYet, style: theme.textTheme.bodySmall?.copyWith(color: muted)),
        ],
      ),
    );
  }
}

/// Basit çizgi grafik (altı yarı saydam dolgulu).
class SparklinePainter extends CustomPainter {
  SparklinePainter(this.values, {required this.color});

  final List<double> values;
  final Color color;

  @override
  void paint(Canvas canvas, Size size) {
    if (values.length < 2) return;
    final lo = values.reduce(math.min);
    final hi = values.reduce(math.max);
    final span = (hi - lo).abs() < 1e-9 ? 1.0 : hi - lo;
    final path = Path();
    for (var i = 0; i < values.length; i++) {
      final x = size.width * i / (values.length - 1);
      final y = size.height - 4 - (size.height - 8) * (values[i] - lo) / span;
      i == 0 ? path.moveTo(x, y) : path.lineTo(x, y);
    }
    final fill = Path.from(path)
      ..lineTo(size.width, size.height)
      ..lineTo(0, size.height)
      ..close();
    canvas.drawPath(
      fill,
      Paint()
        ..shader = LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: [color.withValues(alpha: 0.25), color.withValues(alpha: 0.0)],
        ).createShader(Offset.zero & size),
    );
    canvas.drawPath(path, Paint()..color = color..strokeWidth = 2..style = PaintingStyle.stroke..strokeJoin = StrokeJoin.round);
  }

  @override
  bool shouldRepaint(SparklinePainter old) => old.values != values || old.color != color;
}
