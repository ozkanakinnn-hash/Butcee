import 'package:flutter/material.dart';

import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/schema/articles_record.dart';
import '../l10n/app_strings.dart';
import '../widgets/article_actions.dart';

const _red = Color(0xFFE10600);

/// Alt menü "Son Dakika" sekmesi (1.1.3): ajans tarzı kronolojik zaman çizelgesi.
///
/// Sunucunun son dakika masası (src/sondakika-temizle.js) her olaya kalıcı `sd_at` (ilk son dakika anı) ve kademe
/// yazar. Ekran son 24 saatin son dakikalarını canlı dinler: şu an sürenler üstte "CANLI" işaretiyle, sonra en yeni
/// önce. Her satırda saat, FLAŞ / SON DAKİKA rozeti, başlık ve tek satır özet. Dokununca haber ayrıntısı açılır.
class BreakingPage extends StatelessWidget {
  const BreakingPage({super.key, required this.settings, this.repository = const NewsRepository(), this.now});

  final AppSettings settings;
  final NewsRepository repository;

  /// Testler için sabit saat.
  final DateTime? now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    return Scaffold(
      appBar: AppBar(
        title: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Icon(Icons.bolt_rounded, color: _red),
            const SizedBox(width: 6),
            Text(s.breakingShort),
          ],
        ),
      ),
      body: BreakingTimeline(repository: repository, now: now),
    );
  }
}

/// Zaman çizelgesi gövdesi (canlı akış). Ayrı tutuldu: testte akış verilerek çizilebilir.
class BreakingTimeline extends StatefulWidget {
  const BreakingTimeline({super.key, required this.repository, this.now, this.stream});

  final NewsRepository repository;
  final DateTime? now;
  final Stream<List<ArticlesRecord>>? stream;

  @override
  State<BreakingTimeline> createState() => _BreakingTimelineState();
}

class _BreakingTimelineState extends State<BreakingTimeline> {
  late Stream<List<ArticlesRecord>> _stream;

  @override
  void initState() {
    super.initState();
    _stream = _open();
  }

  Stream<List<ArticlesRecord>> _open() => widget.stream ?? widget.repository.watchBreakingTimeline(now: widget.now);

  Future<void> _refresh() async {
    setState(() => _stream = _open());
    await Future<void>.delayed(const Duration(milliseconds: 400));
  }

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    return StreamBuilder<List<ArticlesRecord>>(
      stream: _stream,
      builder: (context, snap) {
        if (snap.hasError) {
          return _Message(icon: Icons.cloud_off_rounded, text: s.breakingError, onRetry: _refresh);
        }
        final items = snap.data;
        if (items == null) return const Center(child: CircularProgressIndicator());
        final live = items.where((a) => a.isLiveBreaking).toList();
        final past = items.where((a) => !a.isLiveBreaking).toList();
        final rows = <Widget>[
          if (live.isEmpty) _NoLiveBanner(text: s.breakingNoneNow),
          for (var i = 0; i < live.length; i++)
            BreakingRow(article: live[i], live: true, first: i == 0, last: i == live.length - 1 && past.isEmpty),
          if (past.isNotEmpty) _SectionHeader(text: s.breakingLast24h),
          for (var i = 0; i < past.length; i++)
            BreakingRow(article: past[i], live: false, first: i == 0, last: i == past.length - 1),
          if (items.isEmpty) _Message(icon: Icons.bolt_outlined, text: s.breakingEmpty24h),
          const SizedBox(height: 24),
        ];
        return RefreshIndicator(
          onRefresh: _refresh,
          child: ListView(physics: const AlwaysScrollableScrollPhysics(), children: rows),
        );
      },
    );
  }
}

/// Tek satır: saat sütunu · kırmızı nokta ve dikey çizgi · rozet + başlık + tek satır özet.
class BreakingRow extends StatelessWidget {
  const BreakingRow({super.key, required this.article, required this.live, this.first = false, this.last = false});

  final ArticlesRecord article;
  final bool live;
  final bool first;
  final bool last;

  static String clock(DateTime? t) {
    if (t == null) return '';
    final l = t.toLocal();
    String two(int v) => v.toString().padLeft(2, '0');
    return '${two(l.hour)}:${two(l.minute)}';
  }

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final a = article;
    final at = a.sdAt ?? a.breakingAt ?? a.verifiedAt ?? a.publishedAt;
    final summary = (a.brief?.text ?? a.summary).replaceAll('\n', ' ').trim();
    final flash = a.isFlash;
    final muted = theme.colorScheme.onSurface.withValues(alpha: 0.6);
    return InkWell(
      onTap: () => openArticle(context, a),
      child: IntrinsicHeight(
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            SizedBox(
              width: 64,
              child: Padding(
                padding: const EdgeInsets.only(top: 14, left: 12),
                child: Text(
                  clock(at),
                  style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700, color: live ? _red : muted),
                ),
              ),
            ),
            SizedBox(
              width: 20,
              child: Column(
                children: [
                  Container(width: 2, height: 16, color: first ? Colors.transparent : _red.withValues(alpha: 0.35)),
                  Container(
                    width: live ? 12 : 9,
                    height: live ? 12 : 9,
                    decoration: BoxDecoration(
                      color: live ? _red : theme.colorScheme.surface,
                      border: Border.all(color: _red, width: 2),
                      shape: BoxShape.circle,
                    ),
                  ),
                  Expanded(child: Container(width: 2, color: last ? Colors.transparent : _red.withValues(alpha: 0.35))),
                ],
              ),
            ),
            Expanded(
              child: Padding(
                padding: const EdgeInsets.fromLTRB(10, 10, 16, 14),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Wrap(
                      spacing: 6,
                      runSpacing: 4,
                      children: [
                        _Badge(text: flash ? s.flashLabel : s.breakingLabel, filled: flash),
                        if (live) _Badge(text: s.liveLabel, filled: false, dot: true),
                      ],
                    ),
                    const SizedBox(height: 6),
                    Text(
                      a.displayTitle,
                      style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w700, height: 1.25),
                    ),
                    if (summary.isNotEmpty) ...[
                      const SizedBox(height: 4),
                      Text(summary, maxLines: 1, overflow: TextOverflow.ellipsis, style: theme.textTheme.bodyMedium?.copyWith(color: muted)),
                    ],
                  ],
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _Badge extends StatelessWidget {
  const _Badge({required this.text, required this.filled, this.dot = false});

  final String text;
  final bool filled;
  final bool dot;

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 2),
    decoration: BoxDecoration(
      color: filled ? _red : Colors.transparent,
      border: Border.all(color: _red, width: 1.2),
      borderRadius: BorderRadius.circular(4),
    ),
    child: Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        if (dot) ...[
          Container(width: 6, height: 6, decoration: const BoxDecoration(color: _red, shape: BoxShape.circle)),
          const SizedBox(width: 4),
        ],
        Text(
          text,
          style: TextStyle(fontSize: 11, fontWeight: FontWeight.w800, letterSpacing: 0.6, color: filled ? Colors.white : _red),
        ),
      ],
    ),
  );
}

class _SectionHeader extends StatelessWidget {
  const _SectionHeader({required this.text});

  final String text;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(16, 20, 16, 6),
    child: Text(
      text.toUpperCase(),
      style: Theme.of(context).textTheme.labelMedium?.copyWith(fontWeight: FontWeight.w800, letterSpacing: 1.1),
    ),
  );
}

class _NoLiveBanner extends StatelessWidget {
  const _NoLiveBanner({required this.text});

  final String text;

  @override
  Widget build(BuildContext context) => Container(
    margin: const EdgeInsets.fromLTRB(16, 12, 16, 4),
    padding: const EdgeInsets.all(14),
    decoration: BoxDecoration(
      color: Theme.of(context).colorScheme.surfaceContainerHighest.withValues(alpha: 0.5),
      borderRadius: BorderRadius.circular(12),
    ),
    child: Row(
      children: [
        const Icon(Icons.check_circle_outline_rounded, size: 20),
        const SizedBox(width: 10),
        Expanded(child: Text(text)),
      ],
    ),
  );
}

class _Message extends StatelessWidget {
  const _Message({required this.icon, required this.text, this.onRetry});

  final IconData icon;
  final String text;
  final Future<void> Function()? onRetry;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(32, 48, 32, 16),
    child: Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        Icon(icon, size: 40, color: Theme.of(context).colorScheme.onSurface.withValues(alpha: 0.4)),
        const SizedBox(height: 12),
        Text(text, textAlign: TextAlign.center),
        if (onRetry != null) ...[
          const SizedBox(height: 12),
          OutlinedButton(onPressed: onRetry, child: Text(S.of(context).retry)),
        ],
      ],
    ),
  );
}
