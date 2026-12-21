import 'package:flutter/material.dart';

import '../theme.dart';

import '../backend/news_repository.dart';
import '../l10n/app_strings.dart';
import '../utils/time_ago.dart';
import '../widgets/responsive.dart';

/// Deprem sekmesi: son 24 saatte Türkiye ve yakın çevresindeki depremler (M≥3). Kaynak: AFAD (yedek EMSC);
/// sunucu (earthquake.js) `quakes/latest` belgesine yazar. Özet kartı (sayı + en büyüğü), büyüklük süzgeci,
/// liste ve dokununca ayrıntı + güvenlik hatırlatması. Veri uygulamanın kendi sunucusundan gelir (web sayfası değil).
class QuakesPage extends StatefulWidget {
  const QuakesPage({super.key, this.repository = const NewsRepository(), this.now});

  final NewsRepository repository;

  /// Testler için sabit saat.
  final DateTime? now;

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
    return Scaffold(
      appBar: AppBar(title: Text(s.quakesTab)),
      body: ReadableWidth(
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
                _SummaryCard(count: all.length, hours: hours, strongest: strongest, now: now),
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
                  Padding(padding: const EdgeInsets.all(32), child: Center(child: Text(s.quakesEmpty)))
                else
                  for (final q in shown) _QuakeTile(quake: q, now: now),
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
      ),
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

String _hm(DateTime t) {
  final l = t.toLocal();
  return '${l.hour.toString().padLeft(2, '0')}:${l.minute.toString().padLeft(2, '0')}';
}

class _SummaryCard extends StatelessWidget {
  const _SummaryCard({required this.count, required this.hours, required this.strongest, required this.now});

  final int count;
  final int hours;
  final Quake? strongest;
  final DateTime now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final q = strongest;
    return Container(
      key: const ValueKey('quake-summary'),
      margin: const EdgeInsets.fromLTRB(16, 8, 16, 8),
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(color: theme.colorScheme.surfaceContainer, borderRadius: BorderRadius.circular(18)),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(s.quakesSummary(count, hours), style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
          if (q != null) ...[
            const SizedBox(height: 12),
            Row(
              children: [
                _MagBadge(mag: q.mag, size: 56),
                const SizedBox(width: 14),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(s.upper(s.strongestQuake), style: theme.textTheme.labelSmall?.copyWith(letterSpacing: 1, fontWeight: FontWeight.w800, color: theme.colorScheme.primary)),
                      Text(q.placeOrDefault, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
                      Text(
                        [_hm(q.at), timeAgo(q.at, s, now: now), if (q.depth != null) '${q.depth!.round()} km'].join(' · '),
                        style: theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.onSurfaceVariant),
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ],
        ],
      ),
    );
  }
}

class _MagBadge extends StatelessWidget {
  const _MagBadge({required this.mag, this.size = 44});

  final double mag;
  final double size;

  @override
  Widget build(BuildContext context) {
    final c = quakeColor(mag);
    return Container(
      width: size,
      height: size,
      alignment: Alignment.center,
      decoration: BoxDecoration(color: c.withValues(alpha: 0.14), shape: BoxShape.circle, border: Border.all(color: c, width: 2)),
      child: Text(
        mag.toStringAsFixed(1),
        style: TextStyle(fontWeight: FontWeight.w900, color: c, fontSize: size * 0.34),
      ),
    );
  }
}

class _QuakeTile extends StatelessWidget {
  const _QuakeTile({required this.quake, required this.now});

  final Quake quake;
  final DateTime now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final q = quake;
    return ListTile(
      key: ValueKey('quake-${q.id}'),
      leading: _MagBadge(mag: q.mag),
      title: Text(q.placeOrDefault, maxLines: 2, overflow: TextOverflow.ellipsis),
      subtitle: Text([_hm(q.at), timeAgo(q.at, s, now: now), if (q.depth != null) '${q.depth!.round()} km'].join(' · ')),
      trailing: const Icon(Icons.chevron_right_rounded),
      onTap: () => showModalBottomSheet<void>(
        context: context,
        showDragHandle: true,
        builder: (ctx) => SafeArea(
          child: Padding(
            padding: const EdgeInsets.fromLTRB(20, 0, 20, 20),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    _MagBadge(mag: q.mag, size: 60),
                    const SizedBox(width: 14),
                    Expanded(child: Text(q.placeOrDefault, style: theme.textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w800))),
                  ],
                ),
                const SizedBox(height: 16),
                _Row(label: s.quakeTime, value: '${_hm(q.at)} · ${timeAgo(q.at, s, now: now)}'),
                if (q.depth != null) _Row(label: s.quakeDepth, value: '${q.depth!.round()} km'),
                if (q.source.isNotEmpty) _Row(label: s.quakeSource, value: q.source),
                const SizedBox(height: 12),
                Container(
                  padding: const EdgeInsets.all(12),
                  decoration: BoxDecoration(color: theme.colorScheme.primaryContainer.withValues(alpha: 0.5), borderRadius: BorderRadius.circular(12)),
                  child: Text(s.quakeSafety, style: theme.textTheme.bodySmall?.copyWith(height: 1.4)),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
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
          SizedBox(width: 90, child: Text(label, style: theme.textTheme.bodyMedium?.copyWith(color: theme.colorScheme.onSurfaceVariant))),
          Expanded(child: Text(value, style: theme.textTheme.bodyMedium?.copyWith(fontWeight: FontWeight.w600))),
        ],
      ),
    );
  }
}
