import 'package:flutter/material.dart';

import '../backend/news_repository.dart';
import '../l10n/app_strings.dart';
import '../theme.dart';
import '../utils/time_ago.dart';
import '../widgets/news_row.dart';
import '../widgets/responsive.dart';

/// Deprem sekmesi: son 24 saatte Türkiye ve yakın çevresindeki depremler (M≥3). Kaynak: AFAD (yedek EMSC);
/// sunucu (earthquake.js) `quakes/latest` belgesine yazar. Özet kartı (sayı + en büyüğü), büyüklük süzgeci,
/// liste ve dokununca ayrıntı + güvenlik hatırlatması. Veri uygulamanın kendi sunucusundan gelir (web sayfası değil).
class QuakesPage extends StatefulWidget {
  const QuakesPage({super.key, this.repository = const NewsRepository(), this.now, this.embedded = false});

  final NewsRepository repository;

  /// Testler için sabit saat.
  final DateTime? now;

  /// Canlı Takip içinde: üst çubuk yok.
  final bool embedded;

  static Route<void> route() => MaterialPageRoute<void>(builder: (_) => const QuakesPage());

  @override
  State<QuakesPage> createState() => _QuakesPageState();
}

/// Büyüklüğe göre renk: 3–3.9 sarı, 4–4.9 turuncu, 5+ kırmızı.
Color quakeColor(double mag) => mag >= 5
    ? AppTheme.breaking
    : mag >= 4
    ? const Color(0xFFEA580C)
    : const Color(0xFFCA8A04);

class _QuakesPageState extends State<QuakesPage> {
  late final Stream<Map<String, dynamic>?> _stream = widget.repository.watchQuakes();
  double _min = 0;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final now = widget.now ?? DateTime.now();
    final body = ReadableWidth(
      child: StreamBuilder<Map<String, dynamic>?>(
        stream: _stream,
        builder: (context, snap) {
          final data = snap.data;
          if (snap.connectionState == ConnectionState.waiting && data == null) {
            return const Center(child: CircularProgressIndicator());
          }
          final hours = (data?['hours'] as num?)?.toInt() ?? 24;
          final all = ((data?['items'] as List?) ?? const []).whereType<Map>().map(Quake.fromMap).toList();
          final shown = all.where((q) => q.mag >= _min).toList();
          final strongest = all.isEmpty ? null : all.reduce((a, b) => b.mag > a.mag ? b : a);
          return ListView(
            key: const ValueKey('quakes-list'),
            padding: const EdgeInsets.only(bottom: 24),
            children: [
              if (strongest != null) _SummaryCard(count: all.length, hours: hours, strongest: strongest, now: now),
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 4, 16, 4),
                child: Wrap(
                  spacing: 8,
                  children: [
                    for (final (v, label) in [(0.0, s.allMagnitudes), (4.0, 'M4+'), (5.0, 'M5+')])
                      ChoiceChip(
                        key: ValueKey('quake-filter-$v'),
                        label: Text(label),
                        selected: _min == v,
                        onSelected: (_) => setState(() => _min = v),
                      ),
                  ],
                ),
              ),
              if (shown.isEmpty)
                Padding(
                  padding: const EdgeInsets.all(32),
                  child: Center(child: Text(s.quakesEmpty)),
                )
              else
                StripeCard(
                  padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 4),
                  child: Column(
                    children: [for (final (i, q) in shown.indexed) QuakeRow(quake: q, now: now, divider: i > 0)],
                  ),
                ),
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 16, 16, 0),
                child: Text(
                  '${s.quakeSource}: ${data?['provider'] ?? 'AFAD'}',
                  style: theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.onSurfaceVariant),
                ),
              ),
            ],
          );
        },
      ),
    );
    return widget.embedded
        ? body
        : Scaffold(
            appBar: AppBar(title: Text(s.quakesTab)),
            body: body,
          );
  }
}

/// `quakes/latest.items[]` kaydı.
class Quake {
  Quake.fromMap(Map m)
    : id = '${m['id'] ?? ''}',
      mag = (m['mag'] as num?)?.toDouble() ?? 0,
      place = '${m['place'] ?? ''}'.trim(),
      at = DateTime.fromMillisecondsSinceEpoch((m['time_ms'] as num?)?.toInt() ?? 0),
      depth = (m['depth'] as num?)?.toDouble(),
      source = '${m['source'] ?? ''}';

  final String id;
  final double mag;
  final String place;
  final DateTime at;
  final double? depth;
  final String source;

  String get placeOrDefault => place.isEmpty ? 'Türkiye' : place;
}

/// "3,1" (Türkçe) / "3.1".
String magText(double mag, S s) => s.isEnglish ? mag.toStringAsFixed(1) : mag.toStringAsFixed(1).replaceAll('.', ',');

/// "17 saat önce, 9 km derinlik" / "Dün 09.32, 11 km derinlik".
String _when(Quake q, S s, DateTime now) {
  final at = q.at.toLocal();
  final sameDay = DateUtils.isSameDay(at, now) || now.difference(at).inHours < 12;
  return [
    sameDay ? timeAgo(q.at, s, now: now) : '${s.yesterdayTitle} ${clockOf(q.at, s)}',
    if (q.depth != null) s.depthKm(q.depth!.round()),
  ].join(', ');
}

class _SummaryCard extends StatelessWidget {
  const _SummaryCard({required this.count, required this.hours, required this.strongest, required this.now});

  final int count;
  final int hours;
  final Quake strongest;
  final DateTime now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    return StripeCard(
      key: const ValueKey('quake-summary'),
      margin: const EdgeInsets.fromLTRB(14, 14, 14, 5),
      stripe: strongest.mag >= 5 ? AppTheme.breaking : HaberPalette.stripe,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            s.quakesSummary(count, hours),
            style: TextStyle(color: p.text, fontSize: 17, fontWeight: FontWeight.w700),
          ),
          const SizedBox(height: 10),
          Text(
            s.upper(s.strongestQuake),
            style: TextStyle(color: p.accentLight, fontSize: 12.5, fontWeight: FontWeight.w700),
          ),
          QuakeRow(quake: strongest, now: now, large: true),
        ],
      ),
    );
  }
}

/// Deprem satırı: büyüklük, yer, zaman ve derinlik. Dokununca ayrıntı ve güvenlik hatırlatması.
class QuakeRow extends StatelessWidget {
  const QuakeRow({super.key, required this.quake, required this.now, this.divider = false, this.large = false});

  final Quake quake;
  final DateTime now;
  final bool divider;
  final bool large;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final q = quake;
    return InkWell(
      key: large ? null : ValueKey('quake-${q.id}'),
      onTap: () => _showQuake(context, q, now),
      child: Container(
        padding: const EdgeInsets.symmetric(vertical: 9),
        decoration: divider
            ? BoxDecoration(
                border: Border(top: BorderSide(color: p.border)),
              )
            : null,
        child: Row(
          children: [
            _Mag(mag: q.mag, size: large ? 34 : 21),
            const SizedBox(width: 16),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    q.placeOrDefault,
                    style: TextStyle(color: p.text, fontSize: 15.5, fontWeight: FontWeight.w500, height: 1.25),
                  ),
                  const SizedBox(height: 2),
                  Text(_when(q, s, now), style: TextStyle(color: p.text2, fontSize: 13.5)),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

/// Büyüklük; 5 ve üzeri kırmızı.
class _Mag extends StatelessWidget {
  const _Mag({required this.mag, required this.size});

  final double mag;
  final double size;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    return Text(
      magText(mag, S.of(context)),
      style: TextStyle(
        color: mag >= 5 ? p.liveText : p.text,
        fontSize: size,
        fontWeight: FontWeight.w800,
        fontFeatures: const [FontFeature.tabularFigures()],
      ),
    );
  }
}

Future<void> _showQuake(BuildContext context, Quake q, DateTime now) {
  final s = S.of(context);
  final p = HaberPalette.of(context);
  return showModalBottomSheet<void>(
    context: context,
    showDragHandle: true,
    isScrollControlled: true,
    builder: (ctx) => SafeArea(
      child: SingleChildScrollView(
        padding: const EdgeInsets.fromLTRB(20, 0, 20, 20),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                _Mag(mag: q.mag, size: 40),
                const SizedBox(width: 16),
                Expanded(
                  child: Text(
                    q.placeOrDefault,
                    style: TextStyle(color: p.text, fontSize: 20, fontWeight: FontWeight.w700, height: 1.25),
                  ),
                ),
              ],
            ),
            const SizedBox(height: 16),
            _Row(
              label: s.quakeTime,
              value: '${clockOf(q.at, s)}, ${timeAgo(q.at, s, now: now)}',
            ),
            if (q.depth != null) _Row(label: s.quakeDepth, value: '${q.depth!.round()} km'),
            if (q.source.isNotEmpty) _Row(label: s.quakeSource, value: q.source),
            const SizedBox(height: 14),
            Text(s.quakeSafety, style: TextStyle(color: p.text2, fontSize: 14, height: 1.45)),
          ],
        ),
      ),
    ),
  );
}

class _Row extends StatelessWidget {
  const _Row({required this.label, required this.value});

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 4),
      child: Row(
        children: [
          SizedBox(
            width: 90,
            child: Text(label, style: theme.textTheme.bodyMedium?.copyWith(color: theme.colorScheme.onSurfaceVariant)),
          ),
          Expanded(
            child: Text(value, style: theme.textTheme.bodyMedium?.copyWith(fontWeight: FontWeight.w600)),
          ),
        ],
      ),
    );
  }
}
