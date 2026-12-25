import 'package:flutter/material.dart';

import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/remote_config.dart';
import '../backend/schema/articles_record.dart';
import '../data/cities.dart';
import '../l10n/app_strings.dart';
import '../services/live_signals.dart';
import '../services/speech.dart' show briefingSpeechText;
import '../theme.dart';
import '../utils/time_ago.dart';
import '../widgets/info_strip.dart';
import '../widgets/listen_button.dart';
import '../widgets/news_row.dart';
import '../widgets/observance_banner.dart';
import '../widgets/premium.dart' show heroSceneFor;
import '../widgets/remote_banner.dart';
import '../widgets/responsive.dart';
import '../widgets/shell.dart';
import 'briefing_page.dart' show BriefingPage;
import 'city_picker_page.dart';
import 'home_layout_page.dart';
import 'story_page.dart';

/// "Bugün": günün manşeti ve haberleri. Üstten alta: duyuru, süren büyük deprem / canlı maç uyarısı, veri şeridi,
/// manşet, bülten bandı, günün haberleri, yerel haberler, olay dosyaları. Son üç bölümün sırası ve görünürlüğü
/// kullanıcıya ait (Bugün sayfasını düzenle); her parça uzaktan da kapatılabilir (`app_config/main`).
class TodayPage extends StatefulWidget {
  const TodayPage({
    super.key,
    required this.settings,
    required this.repository,
    this.signals,
    this.onOpenLive,
    this.onSeeAll,
    this.now,
  });

  final AppSettings settings;
  final NewsRepository repository;

  /// Süren büyük deprem ve canlı maç (kabuktan gelir; yoksa uyarı gösterilmez).
  final LiveSignals? signals;

  /// Canlı Takip'te bir bölümü açar: quakes, scores, markets, weather.
  final void Function(String section)? onOpenLive;

  /// "Tümü": doğrulanmış olayların tam akışı (Gündem sekmesi).
  final VoidCallback? onSeeAll;
  final DateTime? now;

  @override
  State<TodayPage> createState() => _TodayPageState();
}

class _TodayPageState extends State<TodayPage> with AutomaticKeepAliveClientMixin {
  late Future<_TodayData> _data = _load();
  late String _city = widget.settings.city;
  late String _interests = widget.settings.interests.join(',');

  @override
  bool get wantKeepAlive => true;

  @override
  void initState() {
    super.initState();
    widget.settings.addListener(_onSettings);
  }

  @override
  void dispose() {
    widget.settings.removeListener(_onSettings);
    super.dispose();
  }

  /// İl ya da ilgi alanı değişince pano kendini yeniler (elle çekmeye gerek kalmaz).
  void _onSettings() {
    final interests = widget.settings.interests.join(',');
    if (_city == widget.settings.city && _interests == interests) return;
    _city = widget.settings.city;
    _interests = interests;
    if (mounted) _refresh();
  }

  Future<_TodayData> _load() async {
    final repo = widget.repository;
    final settings = widget.settings;
    // Panodaki her şey doğrulanmış olaylardan (yapay zekâ başlığı); yayıncı başlığı yok.
    List<VerifiedPick> picks = const [];
    var failed = false;
    try {
      picks = await repo.fetchVerifiedPicks();
    } catch (_) {
      failed = true;
    }
    final now = widget.now ?? DateTime.now();
    // Manşet: şu an süren son dakika; yoksa editör sıralamasının ilki. Kalanlar: ilgi alanına uyanlar önce,
    // her grupta editörün sırası korunur.
    final interests = settings.interests.toSet();
    bool mine(VerifiedPick p) =>
        interests.contains(p.article.categoryId?.id) || (p.article.isBreaking && interests.contains('son-dakika'));
    final live = picks.where((p) => p.article.isLiveBreaking && p.article.isFreshBreakingAt(now));
    final lead = live.isNotEmpty ? live.first : picks.firstOrNull;
    final others = picks.where((p) => p != lead);
    final list = [...others.where(mine), ...others.where((p) => !mine(p))].map((p) => p.article).toList();
    final stories = picks
        .map((p) => p.article)
        .where((a) => a.storyItems.where((i) => !i.weak).length >= 2)
        .take(3)
        .toList();
    List<ArticlesRecord> local = const [];
    if (settings.city.isNotEmpty) {
      try {
        local = await repo.fetchCityArticles(settings.city, limit: 10);
      } catch (_) {}
    }
    // Günün bülteni (sabah/öğle/akşam/gece): 14 saatten eskiyse gösterilmez.
    Map<String, dynamic>? briefing;
    try {
      final b = await repo.fetchBriefing();
      final created = (b?['created_ms'] as num?)?.toInt() ?? 0;
      final count = ((b?['items'] as List?) ?? const []).whereType<Map>().length;
      if (b != null &&
          count >= 3 &&
          now.millisecondsSinceEpoch - created < const Duration(hours: 14).inMilliseconds) {
        briefing = b;
      }
    } catch (_) {}
    return _TodayData(
      lead: lead?.article,
      articles: list,
      stories: stories,
      local: local,
      briefing: briefing,
      failed: failed,
    );
  }

  Future<void> _refresh() async {
    final f = _load();
    setState(() => _data = f);
    await f;
  }

  @override
  Widget build(BuildContext context) {
    super.build(context);
    return ListenableBuilder(
      listenable: Listenable.merge([widget.settings, RemoteConfigService.instance, ?widget.signals]),
      builder: (context, _) {
        final config = RemoteConfigService.instance.value;
        final now = widget.now ?? DateTime.now();
        final sections = resolveHomeSections(
          userOrder: widget.settings.homeSectionOrder,
          userHidden: widget.settings.hiddenHomeSections,
          remoteOrder: config.homeSections,
          remoteHidden: config.hiddenSections,
        );
        final gutter = readableGutter(MediaQuery.sizeOf(context).width, maxWidth: 760);
        return RefreshIndicator(
          onRefresh: _refresh,
          child: FutureBuilder<_TodayData>(
            future: _data,
            builder: (context, snap) {
              final data = snap.data;
              return ListView(
                key: const ValueKey('today-page'),
                padding: EdgeInsets.fromLTRB(gutter, 0, gutter, 24),
                physics: const AlwaysScrollableScrollPhysics(),
                children: [
                  const RemoteBanner(),
                  const ObservanceBanner(),
                  if (widget.signals != null) LiveAlertBar(signals: widget.signals!, onOpen: widget.onOpenLive),
                  if (config.showDataStrip)
                    DataStrip(settings: widget.settings, repository: widget.repository, onOpen: widget.onOpenLive),
                  if (data == null)
                    const _Skeleton()
                  else ...[
                    if (config.showLead && data.lead != null)
                      LeadStory(
                        key: const ValueKey('today-lead'),
                        article: data.lead!,
                        repository: widget.repository,
                        now: now,
                        allowPhoto: config.leadPhoto,
                      ),
                    if (config.showBriefing && data.briefing != null) _BulletinBand(briefing: data.briefing!, now: now),
                    if (data.lead == null) _Empty(failed: data.failed, onRetry: _refresh),
                    for (final (i, id) in sections.indexed) ?_section(context, id, data, config, now, first: i == 0),
                  ],
                  Center(
                    child: Padding(
                      padding: const EdgeInsets.only(top: 12),
                      child: TextButton.icon(
                        key: const ValueKey('edit-home'),
                        icon: const Icon(Icons.tune_rounded),
                        label: Text(S.of(context).editHome),
                        onPressed: () => Navigator.of(context).push(HomeLayoutPage.route(widget.settings)),
                      ),
                    ),
                  ),
                ],
              );
            },
          ),
        );
      },
    );
  }

  Widget? _section(
    BuildContext context,
    String id,
    _TodayData data,
    RemoteConfig config,
    DateTime now, {
    required bool first,
  }) {
    final s = S.of(context);
    final settings = widget.settings;
    Widget rows(List<ArticlesRecord> list) => Column(
      children: [
        for (final a in list)
          NewsRow(
            article: a,
            repository: widget.repository,
            now: now,
            compact: settings.feedLayout == FeedLayout.compact,
          ),
      ],
    );
    switch (id) {
      case 'interests':
        final all = [if (!config.showLead) ?data.lead, ...data.articles];
        final list = all.take(config.todayCount).toList();
        if (list.isEmpty) return null;
        return Column(
          key: const ValueKey('today-for-you'),
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            // Başta: manşetin devamı, ayrı başlık gerekmez. Kullanıcı alta taşıdıysa bölüm başlığıyla.
            if (first)
              rows(list)
            else
              SectionBlock(title: s.sectionName('interests'), padded: false, child: rows(list)),
            if (widget.onSeeAll != null)
              Padding(
                padding: const EdgeInsets.fromLTRB(18, 4, 18, 14),
                child: OutlinedButton(
                  key: const ValueKey('today-see-all'),
                  onPressed: widget.onSeeAll,
                  child: Text(s.allNews),
                ),
              ),
          ],
        );
      case 'stories':
        if (data.stories.isEmpty) return null;
        return SectionBlock(
          key: const ValueKey('today-stories'),
          title: s.storyFiles,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text(s.storyFilesDesc, style: TextStyle(color: HaberPalette.of(context).text2, fontSize: 14)),
              for (final (i, a) in data.stories.indexed)
                _StoryRow(article: a, repository: widget.repository, divider: i > 0),
            ],
          ),
        );
      case 'local':
        // Manşette ya da listede duran haber yerelde ikinci kez gösterilmez
        final above = {
          data.lead?.id,
          if (!settings.hiddenHomeSections.contains('interests')) ...data.articles.take(config.todayCount).map((a) => a.id),
        };
        final local = data.local.where((a) => !above.contains(a.id)).take(4).toList();
        if (local.isEmpty && data.local.isNotEmpty) return null;
        void pick() => Navigator.of(context).push(CityPickerPage.route(settings));
        final city = settings.city;
        if (city.isEmpty) {
          return SectionBlock(
            key: const ValueKey('today-local'),
            title: s.localNews,
            action: s.chooseCityTitle,
            onAction: pick,
            child: Text(s.chooseCityDesc, style: TextStyle(color: HaberPalette.of(context).text2, fontSize: 14.5)),
          );
        }
        return SectionBlock(
          key: const ValueKey('today-local'),
          title: s.fromCity(cityName(city)),
          action: s.change,
          onAction: pick,
          padded: local.isEmpty,
          child: local.isEmpty
              ? Text(s.noLocalNews, style: TextStyle(color: HaberPalette.of(context).text2, fontSize: 14.5))
              : rows(local),
        );
    }
    return null;
  }
}

class _TodayData {
  const _TodayData({
    required this.lead,
    required this.articles,
    required this.stories,
    required this.local,
    required this.briefing,
    required this.failed,
  });

  final ArticlesRecord? lead;

  /// Manşet dışındaki doğrulanmış olaylar, gösterim sırasıyla.
  final List<ArticlesRecord> articles;
  final List<ArticlesRecord> stories;
  final List<ArticlesRecord> local;

  /// Güncel bülten (`briefings/latest`).
  final Map<String, dynamic>? briefing;
  final bool failed;
}

/// Süren önemli olay: büyük deprem ya da takip edilen takımın canlı maçı. Dokununca Canlı Takip açılır.
class LiveAlertBar extends StatelessWidget {
  const LiveAlertBar({super.key, required this.signals, this.onOpen});

  final LiveSignals signals;
  final void Function(String section)? onOpen;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final q = signals.bigQuake;
    final m = signals.myLiveMatch;
    Widget bar(String section, String strong, String text) => Material(
      color: AppTheme.breaking,
      child: InkWell(
        key: ValueKey('live-alert-$section'),
        onTap: onOpen == null ? null : () => onOpen!(section),
        child: Padding(
          padding: const EdgeInsets.fromLTRB(18, 12, 12, 12),
          child: Row(
            children: [
              Text(
                strong,
                style: const TextStyle(
                  color: Colors.white,
                  fontSize: 20,
                  fontWeight: FontWeight.w700,
                  fontFeatures: [FontFeature.tabularFigures()],
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Text(
                  text,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(color: Colors.white, fontSize: 15, height: 1.3),
                ),
              ),
              const Icon(Icons.chevron_right_rounded, color: Colors.white),
            ],
          ),
        ),
      ),
    );
    return Column(
      children: [
        if (q != null)
          bar(
            'quakes',
            q.mag.toStringAsFixed(1).replaceAll('.', s.isEnglish ? '.' : ','),
            '${s.quakeAlertTitle}: ${q.placeOrDefault}, ${timeAgo(q.at, s, now: signals.now)}',
          ),
        if (m != null)
          bar(
            'scores',
            '${m.homeGoals}–${m.awayGoals}',
            '${m.home.name} – ${m.away.name}, ${m.status == 'HT' ? s.halfTimeLong : "${m.elapsed ?? ''}'"}',
          ),
      ],
    );
  }
}

/// Bülten bandı: "Öğle Bülteni / Günün 5 haberi" + Dinle, Oku.
class _BulletinBand extends StatelessWidget {
  const _BulletinBand({required this.briefing, required this.now});

  final Map<String, dynamic> briefing;
  final DateTime now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final b = briefing;
    final id = '${b['id'] ?? ''}';
    final items = ((b['items'] as List?) ?? const []).whereType<Map>().toList();
    final slot = bulletinSlotName('${b['slot'] ?? ''}');
    void open() => Navigator.of(context).push(BriefingPage.route(id: id.isEmpty ? null : id));
    return StripeCard(
      key: const ValueKey('today-bulletin'),
      onTap: open,
      child: SizedBox(
        width: double.infinity,
        child: Padding(
          padding: EdgeInsets.zero,
          // Büyük yazıda düğmeler alta geçer, metin sıkışmaz
          child: Wrap(
            alignment: WrapAlignment.spaceBetween,
            crossAxisAlignment: WrapCrossAlignment.center,
            spacing: 12,
            runSpacing: 6,
            children: [
              Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    s.bulletinTitle(slot.isEmpty ? heroSceneFor(now) : slot),
                    style: TextStyle(color: p.text, fontSize: 16, fontWeight: FontWeight.w700),
                  ),
                  Text(s.todaysStories(items.length), style: TextStyle(color: p.text2, fontSize: 13.5, height: 1.35)),
                ],
              ),
              Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  ListenButton(
                    id: 'briefing-$id',
                    outlined: true,
                    text: briefingSpeechText(
                      intro: '',
                      summary: '${b['ai_summary'] ?? ''}'.trim(),
                      titles: [for (final e in items.take(7)) '${e['title'] ?? ''}'],
                    ),
                  ),
                  const SizedBox(width: 8),
                  OutlinedButton(key: const ValueKey('bulletin-read'), onPressed: open, child: Text(s.read)),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// Yüklenirken manşet ve satırların yeri (sayfa zıplamasın).
class _Skeleton extends StatelessWidget {
  const _Skeleton();

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    Widget line(double w, double h) => Align(
      alignment: Alignment.centerLeft,
      child: FractionallySizedBox(
        widthFactor: w,
        child: Container(
          height: h,
          margin: const EdgeInsets.only(bottom: 8),
          decoration: BoxDecoration(color: p.card, borderRadius: BorderRadius.circular(4)),
        ),
      ),
    );
    return Column(
      children: [
        Container(height: 186, color: p.card),
        for (var i = 0; i < 4; i++)
          Padding(
            padding: const EdgeInsets.fromLTRB(18, 16, 18, 4),
            child: Column(children: [line(0.4, 12), line(1, 18), line(0.7, 18)]),
          ),
      ],
    );
  }
}

class _Empty extends StatelessWidget {
  const _Empty({required this.failed, required this.onRetry});

  final bool failed;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(32, 48, 32, 32),
      child: Column(
        children: [
          Text(failed ? s.loadError : s.noVerifiedInCategory, textAlign: TextAlign.center),
          TextButton(onPressed: onRetry, child: Text(s.retry)),
        ],
      ),
    );
  }
}

/// Olay dosyası satırı: başlık, yayıncılar, varsa rakam farkı.
class _StoryRow extends StatelessWidget {
  const _StoryRow({required this.article, required this.repository, required this.divider});

  final ArticlesRecord article;
  final NewsRepository repository;
  final bool divider;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final sources = {for (final i in article.storyItems) if (!i.weak) i.source}.toList();
    return InkWell(
      onTap: () => Navigator.of(context).push(StoryPage.route(article, repository: repository)),
      child: Container(
        padding: const EdgeInsets.symmetric(vertical: 11),
        decoration: divider ? BoxDecoration(border: Border(top: BorderSide(color: p.border))) : null,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              article.displayTitle,
              style: TextStyle(
                color: p.text,
                fontSize: 18.5,
                fontWeight: FontWeight.w600,
                height: 1.2,
              ),
            ),
            const SizedBox(height: 4),
            Text(
              [sources.take(4).join(', '), if (sources.length > 4) '+${sources.length - 4}'].join(' '),
              style: TextStyle(color: p.text2, fontSize: 13.5),
            ),
            if (article.storyConflict.isNotEmpty)
              Padding(
                padding: const EdgeInsets.only(top: 4),
                child: Text(
                  s.conflictTitle,
                  style: TextStyle(color: p.accentLight, fontSize: 13.5, fontWeight: FontWeight.w500),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

/// Sunucu dilim anahtarı → başlık dilimi (am → sabah, noon → ogle, pm → aksam, night → gece).
String bulletinSlotName(String key) => switch (key) {
  'am' => 'sabah',
  'noon' => 'ogle',
  'pm' => 'aksam',
  'night' => 'gece',
  _ => '',
};
