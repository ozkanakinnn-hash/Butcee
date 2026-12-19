import 'dart:math' as math;

import 'package:flutter/material.dart';

import '../backend/news_repository.dart';
import '../backend/schema/extra_records.dart';
import '../l10n/app_strings.dart';
import '../services/price_alarms.dart';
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
            if (m == null || m.items.isEmpty) {
              return Center(
                child: Text(s.marketUnavailable, style: TextStyle(color: muted)),
              );
            }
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
    final color = ch > 0
        ? const Color(0xFF16A34A)
        : ch < 0
        ? const Color(0xFFDC2626)
        : muted;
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
              ListenableBuilder(
                listenable: PriceAlarmStore.instance,
                builder: (context, _) {
                  final has = PriceAlarmStore.instance.forAsset(item.id).isNotEmpty;
                  return IconButton(
                    key: ValueKey('alarm-${item.id}'),
                    tooltip: s.priceAlarmAdd,
                    icon: Icon(has ? Icons.notifications_active_rounded : Icons.notifications_none_rounded),
                    color: has ? theme.colorScheme.primary : muted,
                    onPressed: () => showPriceAlarmSheet(context, item),
                  );
                },
              ),
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
                decoration: BoxDecoration(color: color.withValues(alpha: 0.12), borderRadius: BorderRadius.circular(8)),
                child: Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    if (ch != 0)
                      Icon(
                        ch > 0 ? Icons.arrow_drop_up_rounded : Icons.arrow_drop_down_rounded,
                        color: color,
                        size: 22,
                      ),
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
              child: CustomPaint(
                painter: SparklinePainter(
                  values,
                  color: values.last >= values.first ? const Color(0xFF16A34A) : const Color(0xFFDC2626),
                ),
              ),
            ),
            const SizedBox(height: 8),
            Text(
              '${s.lastDays} · ${s.dayHigh} ${fmt(values.reduce(math.max))} · ${s.dayLow} ${fmt(values.reduce(math.min))}',
              style: theme.textTheme.bodySmall?.copyWith(color: muted),
            ),
          ] else
            Text(s.noHistoryYet, style: theme.textTheme.bodySmall?.copyWith(color: muted)),
          // Kurulu alarmlar: dokununca silinir
          ListenableBuilder(
            listenable: PriceAlarmStore.instance,
            builder: (context, _) {
              final list = PriceAlarmStore.instance.forAsset(item.id);
              if (list.isEmpty) return const SizedBox.shrink();
              return Padding(
                padding: const EdgeInsets.only(top: 8),
                child: Wrap(
                  spacing: 6,
                  runSpacing: 6,
                  children: [
                    for (final a in list)
                      InputChip(
                        avatar: Icon(a.up ? Icons.trending_up_rounded : Icons.trending_down_rounded, size: 18),
                        label: Text('${a.up ? '≥' : '≤'} ${fmt(a.value)}'),
                        onDeleted: () => PriceAlarmStore.instance.remove(a),
                        deleteButtonTooltipMessage: s.priceAlarmRemove,
                      ),
                  ],
                ),
              );
            },
          ),
        ],
      ),
    );
  }
}

/// Fiyat alarmı kurma penceresi: yön (üstüne çıkınca / altına inince) + eşik.
Future<void> showPriceAlarmSheet(BuildContext context, MarketItem item) {
  final s = S.of(context);
  final messenger = ScaffoldMessenger.maybeOf(context);
  final dec = item.id == 'usdtry' || item.id == 'eurtry' ? 2 : 0;
  final ctrl = TextEditingController(text: formatTr(item.value, dec));
  var up = true;
  return showModalBottomSheet<void>(
    context: context,
    isScrollControlled: true,
    showDragHandle: true,
    builder: (ctx) => StatefulBuilder(
      builder: (ctx, setState) => Padding(
        padding: EdgeInsets.fromLTRB(20, 0, 20, 20 + MediaQuery.viewInsetsOf(ctx).bottom),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text(s.priceAlarmTitle(item.label), style: Theme.of(ctx).textTheme.titleLarge),
            const SizedBox(height: 14),
            SegmentedButton<bool>(
              segments: [
                ButtonSegment(value: true, icon: const Icon(Icons.trending_up_rounded), label: Text(s.priceAlarmUp)),
                ButtonSegment(
                  value: false,
                  icon: const Icon(Icons.trending_down_rounded),
                  label: Text(s.priceAlarmDown),
                ),
              ],
              selected: {up},
              onSelectionChanged: (v) => setState(() => up = v.first),
            ),
            const SizedBox(height: 14),
            TextField(
              key: const ValueKey('alarm-value'),
              controller: ctrl,
              keyboardType: const TextInputType.numberWithOptions(decimal: true),
              decoration: InputDecoration(
                labelText: s.priceAlarmValue,
                suffixText: item.unit,
                border: const OutlineInputBorder(),
              ),
            ),
            if (item.id == 'usdtry' || item.id == 'eurtry')
              Padding(
                padding: const EdgeInsets.only(top: 8),
                child: Text(s.priceAlarmTcmbNote, style: Theme.of(ctx).textTheme.bodySmall),
              ),
            const SizedBox(height: 16),
            FilledButton.icon(
              key: const ValueKey('alarm-save'),
              icon: const Icon(Icons.notifications_active_rounded),
              label: Text(s.priceAlarmSave),
              onPressed: () async {
                final v = parseTrNumber(ctrl.text);
                if (v == null || v <= 0) return;
                final store = PriceAlarmStore.instance;
                final full = store.alarms.length >= PriceAlarmStore.maxAlarms;
                final ok = await store.add(PriceAlarm(asset: item.id, up: up, value: v));
                if (ctx.mounted) Navigator.of(ctx).pop();
                messenger?.showSnackBar(
                  SnackBar(content: Text(ok ? s.priceAlarmSaved : (full ? s.priceAlarmFull : s.priceAlarmFailed))),
                );
              },
            ),
          ],
        ),
      ),
    ),
  );
}

/// "3.012,50" / "3012.5" → 3012.5 (Türkçe ve noktalı yazımı kabul eder).
double? parseTrNumber(String text) {
  var t = text.trim().replaceAll(' ', '');
  if (t.contains(',')) t = t.replaceAll('.', '').replaceAll(',', '.');
  return double.tryParse(t);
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
    canvas.drawPath(
      path,
      Paint()
        ..color = color
        ..strokeWidth = 2
        ..style = PaintingStyle.stroke
        ..strokeJoin = StrokeJoin.round,
    );
  }

  @override
  bool shouldRepaint(SparklinePainter old) => old.values != values || old.color != color;
}
