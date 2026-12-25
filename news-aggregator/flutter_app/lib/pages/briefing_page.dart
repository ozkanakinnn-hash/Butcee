import 'package:flutter/material.dart';

import '../app_settings.dart';
import '../widgets/responsive.dart';
import '../backend/news_repository.dart';
import '../backend/schema/categories_record.dart';
import '../backend/schema/football_records.dart';
import '../l10n/app_strings.dart';
import '../services/speech.dart';
import '../theme.dart';
import '../widgets/listen_button.dart';
import '../widgets/live_matches.dart';
import '../widgets/news_row.dart';
import '../utils/briefing_slot.dart';
import '../backend/schema/articles_record.dart';
import 'article_detail_page.dart';
import 'match_detail_page.dart';

/// Bülten sayfası (Sabah 08.30, Öğle 12.30, Akşam 19.00, Gece 22.30): tarih ve dinle → günün özeti → haber kartları
/// → ilgi alanların → bugünün maçları. Kartlar akıştaki haber kartıyla aynı kutudadır.
///
/// Bildirimden açılınca [id] o bültenin kimliğidir. [id] yoksa son bülten açılır; şu anki dilime ait değilse
/// (sunucu henüz yazmadıysa) dünkü bülten "bugünkü" gibi GÖSTERİLMEZ — "hazırlanıyor" yazar.
class BriefingPage extends StatefulWidget {
  const BriefingPage({super.key, this.id, this.repository = const NewsRepository(), this.now});

  final String? id;
  final NewsRepository repository;

  /// Testler için sabit saat.
  final DateTime? now;

  static Route<void> route({String? id}) => MaterialPageRoute<void>(builder: (_) => BriefingPage(id: id));

  @override
  State<BriefingPage> createState() => _BriefingPageState();
}

class _BriefingPageState extends State<BriefingPage> {
  late final Stream<Map<String, dynamic>?> _briefing = widget.repository.watchBriefing(widget.id);
  late final Stream<List<CategoriesRecord>> _categories = widget.repository.watchCategories();
  AppSettings? _settings;
  Stream<List<MatchRecord>>? _matches;
  bool _showPrevious = false;

  @override
  void initState() {
    super.initState();
    AppSettings.load().then((s) {
      if (!mounted) return;
      setState(() {
        _settings = s;
        if (s.followsFootball && s.followedTeams.isNotEmpty) _matches = widget.repository.watchMatches(s.followedTeams);
      });
    });
  }

  @override
  void dispose() {
    if ((Speech.instance.speakingId.value ?? '').startsWith('briefing-')) Speech.instance.stop();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final now = widget.now ?? DateTime.now();
    return StreamBuilder<Map<String, dynamic>?>(
      stream: _briefing,
      builder: (context, snap) {
        final raw = snap.data;
        Widget page(String title, Widget body) => Scaffold(
          appBar: AppBar(title: Text(title)),
          body: ReadableWidth(child: body),
        );
        if (snap.connectionState == ConnectionState.waiting && raw == null) {
          return page('', const Center(child: CircularProgressIndicator()));
        }
        // Belirli bir bülten istenmediyse yalnızca şu anki dilimin bülteni gösterilir.
        final stale = widget.id == null && raw != null && !isCurrentBriefing(raw, now);
        final data = stale && !_showPrevious ? null : raw;
        final items = ((data?['items'] as List?) ?? const []).whereType<Map>().toList();
        final byCategory = (data?['by_category'] as Map?) ?? const {};
        final aiSummary = '${data?['ai_summary'] ?? ''}'.trim();
        final day = _parseDay(data?['day']) ?? istanbulTime(now);
        final slot = '${data?['slot'] ?? expectedBriefingId(now).split('-').last}';
        final title = s.bulletinTitle(bulletinSlotName(slot));

        return page(
          title,
          StreamBuilder<List<CategoriesRecord>>(
            stream: _categories,
            builder: (context, cats) {
              final names = {
                for (final c in cats.data ?? const <CategoriesRecord>[]) c.id: c.localizedName(s.isEnglish),
              };
              final shown = items.map((e) => '${e['id']}').toSet();
              final interestSections = <Widget>[];
              for (final id in _settings?.interests ?? const <String>[]) {
                if (byCategory[id] is! List) continue;
                final list = (byCategory[id] as List)
                    .whereType<Map>()
                    .where((e) => !shown.contains('${e['id']}'))
                    .toList();
                if (list.isEmpty) continue;
                interestSections
                  ..add(_SectionHeader(title: names[id] ?? id))
                  ..addAll([for (final e in list) _Card(item: e, kicker: names[id])]);
              }

              return ListView(
                // Uçtan uca ekranda son satır gezinme çubuğunun altında kalmasın
                padding: EdgeInsets.only(bottom: 32 + MediaQuery.paddingOf(context).bottom),
                children: [
                  Padding(
                    padding: const EdgeInsets.fromLTRB(18, 14, 18, 5),
                    child: Row(
                      children: [
                        Expanded(
                          child: Text(
                            s.longDate(day),
                            style: TextStyle(color: HaberPalette.of(context).text2, fontSize: 14.5),
                          ),
                        ),
                        if (items.isNotEmpty)
                          ListenButton(
                            id: 'briefing-${data?['id'] ?? ''}',
                            label: s.listenBriefing,
                            text: briefingSpeechText(
                              intro: '$title.',
                              summary: aiSummary,
                              titles: [for (final e in items.take(7)) '${e['title'] ?? ''}'],
                            ),
                          ),
                      ],
                    ),
                  ),
                  if (data == null) ...[
                    _Preparing(text: stale ? s.briefingPreparing : s.briefingEmpty),
                    if (stale)
                      Center(
                        child: TextButton(
                          onPressed: () => setState(() => _showPrevious = true),
                          child: Text(s.briefingShowPrevious),
                        ),
                      ),
                  ] else if (items.isEmpty)
                    _Preparing(text: s.briefingEmpty)
                  else ...[
                    if (aiSummary.isNotEmpty) _DaySummary(text: aiSummary),
                    for (final (i, e) in items.indexed)
                      _Card(item: e, kicker: names['${e['category_id']}'], lead: i == 0),
                  ],
                  if (data != null) ...interestSections,
                  if (_matches != null) _TodayMatches(stream: _matches!, repository: widget.repository),
                ],
              );
            },
          ),
        );
      },
    );
  }

  static DateTime? _parseDay(Object? v) => v is String ? DateTime.tryParse(v) : null;
}

/// Bültendeki habere dokununca önce uygulamanın kendi detay ekranı (editör özeti, kaynaklar) açılır;
/// yayıncının sayfası oradaki "Haberin tamamını oku" ile. Kimlik yoksa (eski bülten) doğrudan yayıncı sayfası.
void _open(BuildContext context, Map item) {
  final url = '${item['url'] ?? ''}';
  final id = '${item['id'] ?? ''}';
  if (id.isNotEmpty) {
    Navigator.of(context).push(
      ArticleDetailPage.route(
        ArticlesRecord.local(
          id: id,
          title: '${item['title'] ?? ''}',
          originalUrl: url,
          sourceName: '${item['source'] ?? ''}',
          imageUrl: '${item['image'] ?? ''}',
        ),
        repository: const NewsRepository(),
      ),
    );
    return;
  }
  if (url.isEmpty) return;
  openPublisherPage(context, url, sourceName: '${item['source'] ?? ''}', title: '${item['title'] ?? ''}');
}

int _sourceCount(Map item) =>
    (item['source_count'] as num?)?.toInt() ?? ((item['sources'] as List?) ?? const []).length;

bool _isBreaking(Map item) => item['category_id'] == 'son-dakika';

/// Bülten haberi: kategori, başlık, (ilk haberde) spot ve yayıncı sayısı; sağda varsa fotoğraf.
class _Card extends StatelessWidget {
  const _Card({required this.item, this.kicker, this.lead = false});

  final Map item;
  final String? kicker;
  final bool lead;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final breaking = _isBreaking(item);
    final label = breaking ? s.breakingInline : kicker ?? '';
    final n = _sourceCount(item);
    final source = '${item['source'] ?? ''}';
    final image = '${item['image'] ?? ''}';
    final summary = lead ? '${item['summary'] ?? ''}'.trim() : '';
    return StripeCard(
      stripe: breaking ? AppTheme.breaking : HaberPalette.stripe,
      onTap: () => _open(context, item),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text.rich(
                      TextSpan(
                        children: [
                          if (label.isNotEmpty)
                            TextSpan(
                              text: '${s.upper(label)}   ',
                              style: TextStyle(
                                color: breaking ? p.liveText : p.accentLight,
                                fontWeight: FontWeight.w700,
                              ),
                            ),
                          TextSpan(text: n >= 2 ? s.sourcesConfirmed(n) : source),
                        ],
                      ),
                      style: TextStyle(color: p.text2, fontSize: 12.5, height: 1.35),
                    ),
                    const SizedBox(height: 4),
                    Text(
                      '${item['title'] ?? ''}',
                      style: TextStyle(
                        color: p.text,
                        fontSize: lead ? 20 : 16.5,
                        fontWeight: lead ? FontWeight.w800 : FontWeight.w700,
                        height: 1.25,
                      ),
                    ),
                  ],
                ),
              ),
              if (image.isNotEmpty) ...[
                const SizedBox(width: 12),
                ClipRRect(
                  borderRadius: BorderRadius.circular(10),
                  child: NewsPhoto(url: image, width: 84, height: 76),
                ),
              ],
            ],
          ),
          if (summary.isNotEmpty) ...[
            const SizedBox(height: 8),
            Text(snippet(summary), style: TextStyle(color: p.text2, fontSize: 15, height: 1.42)),
          ],
        ],
      ),
    );
  }
}

/// Günün özeti (yapay zekâ).
class _DaySummary extends StatelessWidget {
  const _DaySummary({required this.text});
  final String text;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(18, 8, 18, 14),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            s.briefingDaySummary,
            style: TextStyle(color: p.text, fontSize: 17, fontWeight: FontWeight.w700),
          ),
          const SizedBox(height: 6),
          Text(text, style: TextStyle(color: p.text, fontSize: 16, height: 1.5)),
          const SizedBox(height: 6),
          Text(s.briefingAiNote, style: TextStyle(color: p.text2, fontSize: 13)),
        ],
      ),
    );
  }
}

/// Bölüm başlığı (ilgi alanı adı, maçlar).
class _SectionHeader extends StatelessWidget {
  const _SectionHeader({required this.title});
  final String title;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(18, 22, 18, 5),
    child: Semantics(
      header: true,
      child: Text(
        title,
        style: TextStyle(color: HaberPalette.of(context).text, fontSize: 18, fontWeight: FontWeight.w700),
      ),
    ),
  );
}

class _Preparing extends StatelessWidget {
  const _Preparing({required this.text});
  final String text;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.symmetric(vertical: 32, horizontal: 24),
    child: Column(
      children: [
        Icon(Icons.schedule_rounded, color: HaberPalette.of(context).text2),
        const SizedBox(height: 10),
        Text(text, textAlign: TextAlign.center, style: Theme.of(context).textTheme.bodyLarge),
      ],
    ),
  );
}

/// Takip edilen takımların bugünkü maçları (saat ya da canlı skor).
class _TodayMatches extends StatelessWidget {
  const _TodayMatches({required this.stream, required this.repository});
  final Stream<List<MatchRecord>> stream;
  final NewsRepository repository;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    return StreamBuilder<List<MatchRecord>>(
      stream: stream,
      builder: (context, snap) {
        final today = DateTime.now();
        final list =
            (snap.data ?? const <MatchRecord>[]).where((m) => DateUtils.isSameDay(m.kickoff.toLocal(), today)).toList()
              ..sort((a, b) => a.kickoff.compareTo(b.kickoff));
        return Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            _SectionHeader(title: s.briefingMatches),
            if (list.isEmpty)
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 18),
                child: Text(
                  s.briefingNoMatches,
                  style: TextStyle(color: HaberPalette.of(context).text2, fontSize: 14.5),
                ),
              )
            else
              for (final m in list)
                MatchCard(
                  match: m,
                  margin: const EdgeInsets.fromLTRB(14, 5, 14, 5),
                  onTap: () => Navigator.of(context).push(
                    MaterialPageRoute<void>(
                      builder: (_) => MatchDetailPage(fixtureId: m.fixtureId, repository: repository),
                    ),
                  ),
                ),
          ],
        );
      },
    );
  }
}
