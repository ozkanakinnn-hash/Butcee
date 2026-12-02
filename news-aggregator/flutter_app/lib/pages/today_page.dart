import 'package:flutter/material.dart';

import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/remote_config.dart';
import '../backend/schema/articles_record.dart';
import '../backend/schema/categories_record.dart';
import '../data/cities.dart';
import '../l10n/app_strings.dart';
import '../services/library_store.dart';
import '../theme.dart';
import '../utils/time_ago.dart';
import '../widgets/article_actions.dart';
import '../widgets/home_highlights.dart';
import '../widgets/info_strip.dart';
import '../widgets/responsive.dart';
import 'briefing_page.dart';
import 'city_picker_page.dart';
import 'home_layout_page.dart';
import 'library_page.dart';
import 'quakes_page.dart';
import 'story_page.dart';

/// "Bugün": kişisel haber panosu — yalnızca başka bir liste değil, kullanıcının gündemini takip edip
/// yönettiği merkez. Bölümler (sıra ve görünürlük) kullanıcı tarafından düzenlenir (Ayarlar → Ana sayfa düzeni);
/// varsayılan sıra uzaktan ayardan (`app_config/main.home_sections`) gelebilir.
class TodayPage extends StatefulWidget {
  const TodayPage({super.key, required this.settings, required this.repository, this.onOpenMarkets, this.now});

  final AppSettings settings;
  final NewsRepository repository;
  final VoidCallback? onOpenMarkets;
  final DateTime? now;

  @override
  State<TodayPage> createState() => _TodayPageState();
}

class _TodayPageState extends State<TodayPage> with AutomaticKeepAliveClientMixin {
  late Future<_TodayData> _data = _load();

  @override
  bool get wantKeepAlive => true;

  Future<_TodayData> _load() async {
    final repo = widget.repository;
    final settings = widget.settings;
    // Takip edilen alanlar (Son Dakika ve Gündem hariç; onların kendi sekmesi var), en fazla 4
    final followed = [
      for (final id in settings.interests)
        if (CategoriesRecord.known[id] case final c? when !c.isBreaking && c.id != 'gundem') c,
    ].take(4).toList();
    final byCat = <CategoriesRecord, List<ArticlesRecord>>{};
    await Future.wait([
      for (final c in followed)
        repo.latestInCategory(c, limit: 2).then((l) => byCat[c] = l).catchError((Object _) => <ArticlesRecord>[]),
    ]);
    List<ArticlesRecord> stories = const [];
    try {
      final picks = await repo.fetchEditorPicks();
      final arts = await repo.fetchArticlesByIds(picks.map((p) => p.id).toList());
      stories = arts.where((a) => a.storyItems.where((i) => !i.weak).length >= 2).take(3).toList();
    } catch (_) {}
    List<ArticlesRecord> local = const [];
    if (settings.city.isNotEmpty) {
      try {
        local = await repo.fetchCityArticles(settings.city, limit: 4);
      } catch (_) {}
    }
    return _TodayData(
      byCategory: [for (final c in followed) if ((byCat[c] ?? const []).isNotEmpty) (c, byCat[c]!)],
      stories: stories,
      local: local,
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
      listenable: Listenable.merge([widget.settings, LibraryStore.instance, RemoteConfigService.instance]),
      builder: (context, _) {
        final config = RemoteConfigService.instance.value;
        final sections = resolveHomeSections(
          userOrder: widget.settings.homeSectionOrder,
          userHidden: widget.settings.hiddenHomeSections,
          remoteOrder: config.homeSections,
          remoteHidden: {...config.hiddenSections, if (!config.showBriefing) 'briefing'},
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
                  _Greeting(now: widget.now, showWeather: widget.settings.weatherEnabled),
                  for (final id in sections) ?_section(context, id, data, loading: !snap.hasData),
                  Padding(
                    padding: const EdgeInsets.only(top: 16),
                    child: Center(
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

  Widget? _section(BuildContext context, String id, _TodayData? data, {required bool loading}) {
    final s = S.of(context);
    final settings = widget.settings;
    final now = widget.now ?? DateTime.now();
    switch (id) {
      case 'briefing':
        return Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 0),
          child: BriefingCard(evening: isEveningSlot(now)),
        );
      case 'picks':
        return _Card(
          child: EditorPicksSection(repository: widget.repository, interests: settings.interests, max: 4),
        );
      case 'interests':
        final rows = data?.byCategory ?? const [];
        if (rows.isEmpty) return loading ? const _CardSkeleton() : null;
        return _Card(
          key: const ValueKey('today-interests'),
          title: s.inYourInterests,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              for (final (c, list) in rows) ...[
                Padding(
                  padding: const EdgeInsets.only(top: 10, bottom: 2),
                  child: Text(
                    s.upper(c.localizedName(s.isEnglish)),
                    style: Theme.of(context).textTheme.labelSmall?.copyWith(
                      fontWeight: FontWeight.w800,
                      letterSpacing: 0.8,
                      color: Theme.of(context).colorScheme.primary,
                    ),
                  ),
                ),
                for (final a in list) _MiniRow(article: a, now: now),
              ],
            ],
          ),
        );
      case 'stories':
        final list = data?.stories ?? const [];
        if (list.isEmpty) return null;
        return _Card(
          key: const ValueKey('today-stories'),
          title: s.storyFiles,
          subtitle: s.storyFilesDesc,
          child: Column(children: [for (final a in list) _StoryRow(article: a, repository: widget.repository)]),
        );
      case 'local':
        final city = settings.city;
        if (city.isEmpty) {
          return _Card(
            key: const ValueKey('today-local'),
            title: s.localNews,
            child: ListTile(
              contentPadding: EdgeInsets.zero,
              leading: const Icon(Icons.location_city_rounded),
              title: Text(s.chooseCityTitle),
              subtitle: Text(s.chooseCityDesc),
              trailing: const Icon(Icons.chevron_right_rounded),
              onTap: () => Navigator.of(context).push(CityPickerPage.route(settings)).then((_) => _refresh()),
            ),
          );
        }
        final list = data?.local ?? const [];
        if (list.isEmpty && loading) return const _CardSkeleton();
        return _Card(
          key: const ValueKey('today-local'),
          title: s.upper(s.fromCity(cityName(city))),
          action: TextButton(
            onPressed: () => Navigator.of(context).push(CityPickerPage.route(settings)).then((_) => _refresh()),
            child: Text(s.change),
          ),
          child: list.isEmpty
              ? Padding(
                  padding: const EdgeInsets.symmetric(vertical: 8),
                  child: Text(s.noLocalNews, style: Theme.of(context).textTheme.bodySmall),
                )
              : Column(children: [for (final a in list) _MiniRow(article: a, now: now)]),
        );
      case 'continue':
        final history = LibraryStore.instance.history.take(3).toList();
        if (history.isEmpty) return null;
        return _Card(
          key: const ValueKey('today-continue'),
          title: s.continueReading,
          child: Column(children: [for (final e in history) _MiniRow(article: e.toRecord(), now: now)]),
        );
      case 'saved':
        final saved = LibraryStore.instance.saved;
        if (saved.isEmpty) return null;
        return _Card(
          key: const ValueKey('today-saved'),
          title: '${s.savedArticles} (${saved.length})',
          action: TextButton(
            onPressed: () => Navigator.of(context).push(MaterialPageRoute<void>(builder: (_) => const LibraryPage())),
            child: Text(s.seeAll),
          ),
          child: Column(children: [for (final e in saved.take(3)) _MiniRow(article: e.toRecord(), now: now)]),
        );
      case 'shortcuts':
        return Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 0),
          child: Row(
            children: [
              Expanded(
                child: SizedBox(
                  height: 64,
                  child: ShortcutTile(
                    key: const ValueKey('tile-quakes'),
                    icon: Icons.crisis_alert_outlined,
                    title: s.recentQuakes,
                    subtitle: s.quakesTileDesc,
                    onTap: () => Navigator.of(context).push(QuakesPage.route()),
                  ),
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: SizedBox(
                  height: 64,
                  child: ShortcutTile(
                    key: const ValueKey('tile-markets'),
                    icon: Icons.currency_exchange_rounded,
                    title: s.markets,
                    subtitle: s.marketsTileDesc,
                    onTap: widget.onOpenMarkets ?? () {},
                  ),
                ),
              ),
            ],
          ),
        );
    }
    return null;
  }
}

class _TodayData {
  const _TodayData({required this.byCategory, required this.stories, required this.local});

  final List<(CategoriesRecord, List<ArticlesRecord>)> byCategory;
  final List<ArticlesRecord> stories;
  final List<ArticlesRecord> local;
}

/// Tarih satırı + selamlama (serif) + hava.
class _Greeting extends StatelessWidget {
  const _Greeting({this.now, required this.showWeather});

  final DateTime? now;
  final bool showWeather;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final t = now ?? DateTime.now();
    final h = t.hour;
    final greet = h < 5 ? s.goodNight : (h < 12 ? s.goodMorning : (h < 18 ? s.goodAfternoon : s.goodEvening));
    return Padding(
      padding: const EdgeInsets.fromLTRB(20, 8, 20, 0),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            s.upper(s.longDate(t)),
            style: theme.textTheme.labelSmall?.copyWith(
              letterSpacing: 0.8,
              fontWeight: FontWeight.w600,
              color: theme.colorScheme.onSurfaceVariant,
            ),
          ),
          Row(
            children: [
              Expanded(
                child: Text(
                  greet,
                  style: theme.textTheme.headlineMedium?.copyWith(fontWeight: FontWeight.w700, color: theme.colorScheme.primary),
                ),
              ),
              if (showWeather) const WeatherChip(),
            ],
          ),
          const SizedBox(height: 6),
          Container(height: 2, color: theme.colorScheme.primary),
          const SizedBox(height: 2),
          Container(height: 1, color: theme.colorScheme.primary),
        ],
      ),
    );
  }
}

/// Pano kartı: beyaz yüzey, yuvarlak köşe; başlık küçük büyük harf (gazete) + sağda eylem.
class _Card extends StatelessWidget {
  const _Card({super.key, this.title, this.subtitle, this.action, required this.child});

  final String? title;
  final String? subtitle;
  final Widget? action;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final s = S.of(context);
    return Container(
      margin: const EdgeInsets.fromLTRB(16, 12, 16, 0),
      padding: const EdgeInsets.fromLTRB(16, 12, 16, 10),
      decoration: BoxDecoration(
        color: AppTheme.card(context),
        borderRadius: BorderRadius.circular(18),
        border: Border.all(color: theme.dividerColor),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          if (title != null)
            Row(
              children: [
                Expanded(
                  child: Text(
                    s.upper(title!),
                    style: theme.textTheme.labelLarge?.copyWith(
                      fontWeight: FontWeight.w900,
                      letterSpacing: 1.0,
                      color: theme.colorScheme.primary,
                    ),
                  ),
                ),
                ?action,
              ],
            ),
          if (subtitle != null)
            Text(subtitle!, style: theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.onSurfaceVariant)),
          child,
        ],
      ),
    );
  }
}

class _CardSkeleton extends StatelessWidget {
  const _CardSkeleton();

  @override
  Widget build(BuildContext context) => Container(
    height: 96,
    margin: const EdgeInsets.fromLTRB(16, 12, 16, 0),
    decoration: BoxDecoration(
      color: Theme.of(context).colorScheme.surfaceContainerHighest.withValues(alpha: 0.6),
      borderRadius: BorderRadius.circular(18),
    ),
  );
}

/// Kısa haber satırı: serif başlık + kaynak · zaman.
class _MiniRow extends StatelessWidget {
  const _MiniRow({required this.article, required this.now});

  final ArticlesRecord article;
  final DateTime now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final read = LibraryStore.instance.isRead(article);
    return InkWell(
      onTap: () => openArticle(context, article),
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: 7),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              article.title,
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
              style: theme.textTheme.titleMedium?.copyWith(
                fontSize: 16,
                fontWeight: FontWeight.w600,
                color: read ? theme.colorScheme.onSurfaceVariant : null,
              ),
            ),
            Text(
              [article.sourceName, timeAgo(article.publishedAt, s, now: now)].where((e) => e.isNotEmpty).join(' · '),
              style: theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.onSurfaceVariant),
            ),
          ],
        ),
      ),
    );
  }
}

/// Olay dosyası kartı satırı: başlık, yayıncılar, rakam farkı.
class _StoryRow extends StatelessWidget {
  const _StoryRow({required this.article, required this.repository});

  final ArticlesRecord article;
  final NewsRepository repository;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final items = article.storyItems.where((i) => !i.weak).toList();
    return InkWell(
      onTap: () => Navigator.of(context).push(StoryPage.route(article, repository: repository)),
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: 10),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              items.first.title,
              style: theme.textTheme.titleMedium?.copyWith(fontSize: 16, fontWeight: FontWeight.w700),
            ),
            const SizedBox(height: 6),
            Wrap(
              spacing: 6,
              runSpacing: 6,
              children: [
                for (final i in items.take(4))
                  Container(
                    padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 3),
                    decoration: BoxDecoration(
                      border: Border.all(color: theme.dividerColor),
                      borderRadius: BorderRadius.circular(6),
                    ),
                    child: Text(i.source, style: theme.textTheme.labelSmall?.copyWith(fontWeight: FontWeight.w600)),
                  ),
                if (items.length > 4) Text('+${items.length - 4}', style: theme.textTheme.labelSmall),
              ],
            ),
            if (article.storyConflict.isNotEmpty)
              Padding(
                padding: const EdgeInsets.only(top: 6),
                child: Text(
                  '${s.conflictTitle} · ${s.compare} ›',
                  style: theme.textTheme.bodySmall?.copyWith(color: const Color(0xFFC2410C), fontWeight: FontWeight.w600),
                ),
              ),
          ],
        ),
      ),
    );
  }
}
