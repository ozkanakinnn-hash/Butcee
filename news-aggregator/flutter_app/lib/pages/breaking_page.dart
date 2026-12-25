import 'package:flutter/material.dart';

import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/schema/articles_record.dart';
import '../l10n/app_strings.dart';
import '../theme.dart';
import '../utils/time_ago.dart';
import '../widgets/article_actions.dart';
import '../widgets/news_row.dart';
import '../widgets/responsive.dart';
import '../widgets/shell.dart';

/// "Son Dakika" sekmesi: ajans tarzı zaman çizelgesi.
///
/// Sunucunun son dakika masası (src/sondakika-temizle.js) her olaya kalıcı `sd_at` (ilk son dakika anı) ve kademe
/// yazar. Şu an sürenler üstte kırmızı blokta; altında son bir hafta, güne göre bölünmüş, en yeni önce. Kırmızı yalnız
/// süren olayda kullanılır. Dokununca haber sayfası açılır.
class BreakingPage extends StatelessWidget {
  const BreakingPage({super.key, required this.settings, this.repository = const NewsRepository(), this.now});

  final AppSettings settings;
  final NewsRepository repository;

  /// Testler için sabit saat.
  final DateTime? now;

  @override
  Widget build(BuildContext context) => Scaffold(
    body: Column(
      children: [
        HaberHeader(
          title: S.of(context).breakingShort,
          actions: headerActions(context, settings: settings, repository: repository),
        ),
        Expanded(
          child: BreakingTimeline(repository: repository, now: now),
        ),
      ],
    ),
  );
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
  late Stream<List<ArticlesRecord>> _stream = _open();

  Stream<List<ArticlesRecord>> _open() => widget.stream ?? widget.repository.watchBreakingTimeline(now: widget.now);

  Future<void> _refresh() async {
    setState(() => _stream = _open());
    await Future<void>.delayed(const Duration(milliseconds: 400));
  }

  static DateTime? _at(ArticlesRecord a) => (a.sdAt ?? a.breakingAt ?? a.verifiedAt ?? a.publishedAt)?.toLocal();

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final now = (widget.now ?? DateTime.now()).toLocal();
    return StreamBuilder<List<ArticlesRecord>>(
      stream: _stream,
      builder: (context, snap) {
        if (snap.hasError) return _Message(text: s.breakingError, onRetry: _refresh);
        final items = snap.data;
        if (items == null) return const Center(child: CircularProgressIndicator());
        final rows = <Widget>[for (final a in items.where((a) => a.isLiveBreaking)) _LiveBlock(article: a, at: _at(a))];
        String? day;
        for (final a in items.where((a) => !a.isLiveBreaking)) {
          final label = _dayLabel(s, _at(a), now);
          if (label != day) {
            rows.add(_DayHeader(text: label));
          }
          rows.add(
            NewsRow(
              article: a,
              repository: widget.repository,
              now: now,
              clock: true,
              cardKey: ValueKey('breaking-${a.id}'),
            ),
          );
          day = label;
        }
        if (items.isEmpty) rows.add(_Message(text: s.breakingQuiet));
        return RefreshIndicator(
          onRefresh: _refresh,
          child: ListView(
            physics: const AlwaysScrollableScrollPhysics(),
            padding: EdgeInsets.fromLTRB(
              readableGutter(MediaQuery.sizeOf(context).width, maxWidth: 760),
              0,
              readableGutter(MediaQuery.sizeOf(context).width, maxWidth: 760),
              24,
            ),
            children: rows,
          ),
        );
      },
    );
  }

  static String _dayLabel(S s, DateTime? at, DateTime now) {
    if (at == null) return s.earlier;
    final diff = DateUtils.dateOnly(now).difference(DateUtils.dateOnly(at)).inDays;
    if (diff <= 0) return s.today;
    if (diff == 1) return s.yesterdayTitle;
    return '${s.weekday(at)}, ${s.dayMonth(at)}';
  }
}

/// Şu an süren olay: kırmızı blok, saat, büyük başlık ve özet.
class _LiveBlock extends StatelessWidget {
  const _LiveBlock({required this.article, required this.at});

  final ArticlesRecord article;
  final DateTime? at;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final a = article;
    final summary = (a.brief?.text ?? '').replaceAll('\n', ' ').trim();
    return Padding(
      padding: const EdgeInsets.fromLTRB(14, 14, 14, 5),
      child: Material(
        color: AppTheme.breaking,
        borderRadius: BorderRadius.circular(14),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          key: ValueKey('breaking-live-${a.id}'),
          onTap: () => openArticle(context, a),
          child: Padding(
            padding: const EdgeInsets.fromLTRB(16, 13, 16, 16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  s.rightNow(clockOf(at, s)),
                  style: const TextStyle(color: Colors.white, fontSize: 13.5, fontWeight: FontWeight.w700),
                ),
                const SizedBox(height: 3),
                Text(
                  a.displayTitle,
                  style: const TextStyle(color: Colors.white, fontSize: 22, fontWeight: FontWeight.w800, height: 1.16),
                ),
                if (summary.isNotEmpty) ...[
                  const SizedBox(height: 6),
                  Text(
                    summary,
                    maxLines: 4,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(color: Colors.white, fontSize: 14.5, height: 1.4),
                  ),
                ],
              ],
            ),
          ),
        ),
      ),
    );
  }
}

class _DayHeader extends StatelessWidget {
  const _DayHeader({required this.text});

  final String text;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    return Semantics(
      header: true,
      child: Container(
        padding: const EdgeInsets.fromLTRB(18, 16, 18, 6),
        child: Text(
          text,
          style: TextStyle(color: p.text2, fontSize: 14, fontWeight: FontWeight.w700),
        ),
      ),
    );
  }
}

class _Message extends StatelessWidget {
  const _Message({required this.text, this.onRetry});

  final String text;
  final Future<void> Function()? onRetry;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(32, 48, 32, 16),
    child: Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text(text, textAlign: TextAlign.center),
        if (onRetry != null) ...[
          const SizedBox(height: 12),
          Center(
            child: OutlinedButton(onPressed: onRetry, child: Text(S.of(context).retry)),
          ),
        ],
      ],
    ),
  );
}
