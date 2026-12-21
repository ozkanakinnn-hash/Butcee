import 'dart:async';

import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:flutter/material.dart';

import '../ads/ad_widgets.dart';
import '../ads/ads_config.dart';
import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/remote_config.dart';
import '../backend/schema/articles_record.dart';
import '../backend/schema/categories_record.dart';
import '../backend/schema/football_records.dart';
import '../services/library_store.dart';
import '../services/weather_service.dart';
import '../widgets/live_matches.dart';
import '../widgets/observance_banner.dart';
import '../widgets/market_panel.dart';
import '../widgets/info_strip.dart';
import '../widgets/responsive.dart';
import '../widgets/remote_banner.dart';
import '../l10n/app_strings.dart';
import '../widgets/article_card.dart';
import '../widgets/offline_banner.dart';
import '../widgets/category_icons.dart';
import '../widgets/premium.dart';
import '../theme.dart';
import 'match_detail_page.dart';
import 'notifications_page.dart';
import 'search_page.dart';
import 'today_page.dart';
import 'team_picker_page.dart';

/// Ana ekran: üstte "Tümü" + kullanıcının ilgi alanları (seçtiği sırayla), altında haber akışı.
class HomePage extends StatelessWidget {
  const HomePage({super.key, required this.settings, this.repository = const NewsRepository()});

  final AppSettings settings;
  final NewsRepository repository;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    return StreamBuilder<Set<String>?>(
      stream: repository.watchFilledCategories(),
      builder: (context, filled) => StreamBuilder<List<CategoriesRecord>>(
      stream: repository.watchCategories(),
      builder: (context, snapshot) {
        final all = snapshot.data ?? const <CategoriesRecord>[];
        return ListenableBuilder(
          listenable: settings,
          builder: (context, _) {
            // 1.1.1: Son Dakika alt menüde ayrı sekme; üst kapsüllerde tekrar edilmez.
            // Aralık 2026: son günlerde doğrulanmış olayı olmayan kategorinin sekmesi gösterilmez (boş sayfa yok).
            final tabs = filledTabs(orderTabs(all, settings.interests).where((c) => !c.isBreaking).toList(), filled.data);
            // Sekme listesi değişirse TabController yeniden kurulsun.
            final gundemIndex = tabs.indexWhere((c) => c.id == 'gundem');
            // Sekme listesi değişirse TabController yeniden kurulsun.
            return DefaultTabController(
              key: ValueKey(tabs.map((c) => c.id).join(',')),
              length: tabs.length + 1,
              child: Scaffold(
                endDrawer: MarketPanel(settings: settings, repository: repository, weather: WeatherService.shared),
                body: SafeArea(
                  bottom: false,
                  child: Column(
                    children: [
                      _TopBar(settings: settings, repository: repository),
                      CategoryChipBar(
                        items: [
                          (key: const ValueKey('tab-today'), label: s.todayTab, icon: Icons.calendar_today_outlined),
                          for (final c in tabs)
                            (
                              key: ValueKey('tab-${c.id}'),
                              label: c.localizedName(s.isEnglish),
                              icon: c.isBreaking
                                  ? Icons.bolt_rounded
                                  : (c.id == 'gundem' ? null : iconForCategory(c.iconName)),
                            ),
                        ],
                      ),
                      Expanded(
                        child: TabBarView(
                          children: [
                            Builder(
                              builder: (context) => TodayPage(
                                key: const PageStorageKey('today'),
                                settings: settings,
                                repository: repository,
                                onOpenMarkets: () => Scaffold.of(context).openEndDrawer(),
                                // "Tümü": doğrulanmış olayların tam akışı (Gündem sekmesi)
                                onSeeAll: () =>
                                    DefaultTabController.of(context).animateTo(gundemIndex >= 0 ? gundemIndex + 1 : 1),
                              ),
                            ),
                            for (final c in tabs)
                              Builder(
                                builder: (context) => ArticleFeed(
                                  key: PageStorageKey('feed-${c.id}'),
                                  repository: repository,
                                  layout: settings.feedLayout,
                                  category: c,
                                  onGoAgenda: c.id == 'gundem' || gundemIndex < 0
                                      ? null
                                      : () => DefaultTabController.of(context).animateTo(gundemIndex + 1),
                                  header: c.id == AppSettings.footballCategoryId
                                      ? _FootballHeader(settings: settings, repository: repository)
                                      : (c.id == 'gundem'
                                            ? _AllHeader(settings: settings, repository: repository)
                                            : null),
                                ),
                              ),
                          ],
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            );
          },
        );
      },
      ),
    );
  }
}

/// Saf: dolu kategoriler biliniyorsa yalnız onların sekmeleri (+ Gündem ve futbol: canlı skor başlığı her zaman dolu).
List<CategoriesRecord> filledTabs(List<CategoriesRecord> tabs, Set<String>? filled) {
  if (filled == null) return tabs;
  return tabs.where((c) => c.id == 'gundem' || c.id == AppSettings.footballCategoryId || filled.contains(c.id)).toList();
}

/// Üst çubuk: solda logo (serif "Haber Akışı"), sağda dairesel Ara ve Bildirim (okunmamış noktası) + Menü.
class _TopBar extends StatelessWidget {
  const _TopBar({required this.settings, required this.repository});

  final AppSettings settings;
  final NewsRepository repository;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(18, 6, 6, 2),
      child: Row(
        children: [
          Expanded(
            child: Semantics(
              header: true,
              // Büyük yazı/küçük ekranda "Haber Ak…" diye kesilmesin: sığmazsa küçülür
              child: FittedBox(
                fit: BoxFit.scaleDown,
                alignment: Alignment.centerLeft,
                child: Text(
                  s.appName,
                  maxLines: 1,
                  style: TextStyle(
                    fontFamily: AppTheme.serif,
                    fontSize: 27,
                    fontWeight: FontWeight.w700,
                    color: p.text,
                    letterSpacing: -0.4,
                  ),
                ),
              ),
            ),
          ),
          PremiumIconButton(
            key: const ValueKey('home-search'),
            icon: Icons.search_rounded,
            tooltip: s.search,
            onTap: () => Navigator.of(context).push(
              MaterialPageRoute<void>(
                builder: (_) => SearchPage(settings: settings, repository: repository),
              ),
            ),
          ),
          const SizedBox(width: 6),
          NotificationBell(
            settings: settings,
            repository: repository,
            tooltip: s.notifications,
            onTap: () => Navigator.of(context).push(
              MaterialPageRoute<void>(
                builder: (_) => NotificationsPage(settings: settings, repository: repository),
              ),
            ),
          ),
          Builder(
            builder: (context) => PremiumIconButton(
              icon: Icons.menu_rounded,
              tooltip: s.menu,
              filled: false,
              onTap: () => Scaffold.of(context).openEndDrawer(),
            ),
          ),
        ],
      ),
    );
  }
}

/// Sekme sırası: Son Dakika, Gündem, sonra kullanıcının seçtiği ilgi alanları (seçtiği sırayla). "Tümü" en sonda eklenir.
List<CategoriesRecord> orderTabs(List<CategoriesRecord> all, List<String> interests) {
  final byId = {for (final c in all) c.id: c};
  final chosen = [
    for (final id in interests)
      if (byId[id] != null) byId[id]!,
  ];
  int rank(CategoriesRecord c) => c.isBreaking ? 0 : (c.id == 'gundem' ? 1 : 2);
  final indexed = chosen.indexed.toList()
    ..sort((a, b) {
      final r = rank(a.$2).compareTo(rank(b.$2));
      return r != 0 ? r : a.$1.compareTo(b.$1);
    });
  return [for (final e in indexed) e.$2];
}

/// Öne çıkanlar (ilk sekmenin üstü) ya da "Tümü" sekmesinin üstü: duyurular + takip edilen takımların canlı maçları.
class _AllHeader extends StatelessWidget {
  const _AllHeader({required this.settings, required this.repository});

  final AppSettings settings;
  final NewsRepository repository;

  @override
  Widget build(BuildContext context) => ValueListenableBuilder<RemoteConfig>(
    // Paneller ve duyuru `app_config/main` belgesinden yönetilir (uygulama güncellemesi gerekmez).
    valueListenable: RemoteConfigService.instance,
    builder: (context, config, _) => Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        const RemoteBanner(),
        const ObservanceBanner(),
        InfoStrip(showWeather: settings.weatherEnabled, showBriefing: config.showBriefing),
        // Canlı maçlar yalnızca "Tümü" ve Futbol sekmesinde (ön planda haberler kalsın).
        if (config.showLiveScores && settings.followsFootball && settings.followedTeams.isNotEmpty)
          _MatchesStream(
            settings: settings,
            repository: repository,
            // Tümü sekmesinde yalnızca canlı veya bugünkü maçlar
            filter: (m) => m.isLive || DateUtils.isSameDay(m.kickoff.toLocal(), DateTime.now()),
          ),
      ],
    ),
  );
}

/// "Futbol" sekmesinin üstü: takım seçimi + maçlar.
class _FootballHeader extends StatelessWidget {
  const _FootballHeader({required this.settings, required this.repository});

  final AppSettings settings;
  final NewsRepository repository;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final teams = settings.followedTeams;
    return Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(8, 4, 8, 0),
          child: TextButton.icon(
            style: TextButton.styleFrom(alignment: Alignment.centerLeft),
            icon: const Icon(Icons.shield_outlined),
            label: Text(teams.isEmpty ? s.chooseTeams : '${s.myTeams} · ${s.teamsSelected(teams.length)}'),
            onPressed: () => Navigator.of(context).push(
              MaterialPageRoute<void>(
                builder: (_) => TeamPickerPage(settings: settings, repository: repository),
              ),
            ),
          ),
        ),
        if (teams.isNotEmpty)
          ValueListenableBuilder<RemoteConfig>(
            valueListenable: RemoteConfigService.instance,
            builder: (context, config, _) => config.showLiveScores
                ? _MatchesStream(settings: settings, repository: repository)
                : const SizedBox.shrink(),
          ),
      ],
    );
  }
}

class _MatchesStream extends StatefulWidget {
  const _MatchesStream({required this.settings, required this.repository, this.filter});

  final AppSettings settings;
  final NewsRepository repository;
  final bool Function(MatchRecord)? filter;

  @override
  State<_MatchesStream> createState() => _MatchesStreamState();
}

class _MatchesStreamState extends State<_MatchesStream> {
  late List<String> _teams = widget.settings.followedTeams;
  late Stream<List<MatchRecord>> _stream = widget.repository.watchMatches(_teams);

  @override
  void didUpdateWidget(covariant _MatchesStream old) {
    super.didUpdateWidget(old);
    final teams = widget.settings.followedTeams;
    if (teams.join(',') != _teams.join(',')) {
      _teams = teams;
      _stream = widget.repository.watchMatches(teams);
    }
  }

  @override
  Widget build(BuildContext context) => StreamBuilder<List<MatchRecord>>(
    stream: _stream,
    builder: (context, snap) {
      // Sunucu skoru güncelleyemiyorsa yanlış/eski skor göstermek yerine o maç gizlenir.
      final now = DateTime.now();
      final staleMin = RemoteConfigService.instance.value.liveStaleMinutes;
      final list = (snap.data ?? const <MatchRecord>[])
          .where((m) => !m.isStale(now, minutes: staleMin))
          .where(widget.filter ?? (_) => true)
          .toList();
      return LiveMatchesStrip(
        matches: list,
        onTap: (m) => Navigator.of(context).push(
          MaterialPageRoute<void>(
            builder: (_) => MatchDetailPage(fixtureId: m.fixtureId, repository: widget.repository),
          ),
        ),
      );
    },
  );
}

/// Tek bir sekmenin haber listesi: sonsuz kaydırma (20'şer) + aşağı çekip yenileme.
class ArticleFeed extends StatefulWidget {
  const ArticleFeed({
    super.key,
    required this.repository,
    this.category,
    this.header,
    this.layout = FeedLayout.standard,
    this.onGoAgenda,
    this.briefCards = true,
  });

  /// Tüm akışlar (Gündem, kategoriler, Son Dakika): görsel hep solda, sağda başlık + yapay zekâ özetinden kısa bölüm.
  /// false → eski düzen (görsel sırayla sağda/solda, özetsiz).
  final bool briefCards;

  /// Haber dizilimi (Ayarlar → Haber dizilimi).
  final FeedLayout layout;

  /// Boş kategoride "Gündeme git" (doğrulanmış olayların tam akışı).
  final VoidCallback? onGoAgenda;

  final NewsRepository repository;
  final CategoriesRecord? category;

  /// Listenin en üstünde gösterilecek içerik (hava durumu, canlı skorlar).
  final Widget? header;

  @override
  State<ArticleFeed> createState() => _ArticleFeedState();
}

/// Günlük akış: yalnızca son [maxAge] içindeki haberler ve en fazla [max] haber (eski haber yığını olmasın).
/// Bu sürede hiç haber yoksa sekme boş kalmasın diye en yeni [fallback] haber gösterilir.
/// Dönen `full` true ise sınıra ulaşıldı (daha fazla sayfa istenmez).
({List<ArticlesRecord> items, bool full}) dailyFeed(
  List<ArticlesRecord> all,
  DateTime now, {
  int max = 30,
  Duration maxAge = const Duration(hours: 24),
  int fallback = 10,
}) {
  final cutoff = now.subtract(maxAge);
  final fresh = all.where((a) => (a.breakingAt ?? a.publishedAt ?? now).isAfter(cutoff)).toList();
  final reachedOld = fresh.length < all.length;
  if (fresh.isEmpty) return (items: all.take(fallback).toList(), full: true);
  if (fresh.length >= max) return (items: fresh.take(max).toList(), full: true);
  return (items: fresh, full: reachedOld);
}

class _ArticleFeedState extends State<ArticleFeed> with AutomaticKeepAliveClientMixin {
  final _scroll = ScrollController();
  final _items = <ArticlesRecord>[];
  DocumentSnapshot<Map<String, dynamic>>? _cursor;
  bool _hasMore = true;
  bool _loading = false;
  Object? _error;

  @override
  bool get wantKeepAlive => true; // Sekmeler arası geçişte liste ve kaydırma konumu korunur.

  @override
  void initState() {
    super.initState();
    _scroll.addListener(_onScroll);
    _loadMore();
  }

  @override
  void dispose() {
    _scroll.dispose();
    super.dispose();
  }

  void _onScroll() {
    if (_scroll.position.extentAfter < 600) _loadMore();
  }

  Future<void> _loadMore() async {
    if (_loading || !_hasMore) return;
    final first = _cursor == null && _items.isEmpty;
    setState(() {
      _loading = true;
      _error = null;
    });
    if (first) unawaited(_showCachedFirstPage());
    try {
      final page = await widget.repository.fetchArticles(category: widget.category, startAfter: first ? null : _cursor);
      if (!mounted) return;
      setState(() {
        final combined = [if (!first) ..._items, ...page.items]; // önbellekten gösterilen sayfa güncel sayfayla değişir
        final daily = dailyFeed(combined, DateTime.now());
        _items
          ..clear()
          ..addAll(daily.items);
        _cursor = page.lastDocument;
        _hasMore = page.hasMore && !daily.full;
      });
      prefetchArticleImages(context, page.items);
    } catch (e) {
      if (mounted) setState(() => _error = e);
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  /// Açılışta ağ cevabını beklemeden, cihazdaki önbellekte kalan son haberleri hemen gösterir.
  Future<void> _showCachedFirstPage() async {
    try {
      final page = await widget.repository.fetchArticles(category: widget.category, fromCache: true);
      if (!mounted || _cursor != null || _items.isNotEmpty || page.items.isEmpty) return;
      setState(() => _items.addAll(dailyFeed(page.items, DateTime.now()).items));
      prefetchArticleImages(context, page.items);
    } catch (_) {} // önbellek boşsa sorun değil
  }

  /// Aşağı çekip yenileme: listeyi sıfırlayıp ilk sayfayı yeniden çeker.
  Future<void> _refresh() async {
    try {
      final page = await widget.repository.fetchArticles(category: widget.category);
      if (!mounted) return;
      setState(() {
        final daily = dailyFeed(page.items, DateTime.now());
        _items
          ..clear()
          ..addAll(daily.items);
        _cursor = page.lastDocument;
        _hasMore = page.hasMore && !daily.full;
        _error = null;
      });
    } catch (e) {
      if (mounted) setState(() => _error = e);
    }
  }

  @override
  Widget build(BuildContext context) {
    super.build(context);
    final s = S.of(context);
    final icon = iconForCategory(widget.category?.iconName);

    if (_items.isEmpty) {
      if (_loading) return const Center(child: CircularProgressIndicator());
      return RefreshIndicator(
        onRefresh: _refresh,
        child: ListView(
          physics: const AlwaysScrollableScrollPhysics(),
          children: [
            ?widget.header,
            const SizedBox(height: 120),
            Icon(_error != null ? Icons.cloud_off : Icons.verified_outlined, size: 48),
            const SizedBox(height: 12),
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 32),
              child: Text(_error != null ? s.loadError : s.noVerifiedInCategory, textAlign: TextAlign.center),
            ),
            if (_error != null)
              Center(
                child: TextButton(onPressed: _loadMore, child: Text(s.retry)),
              )
            else if (widget.onGoAgenda != null)
              Center(
                child: TextButton(
                  key: const ValueKey('go-agenda'),
                  onPressed: widget.onGoAgenda,
                  child: Text(s.goToAgenda),
                ),
              ),
          ],
        ),
      );
    }

    return ListenableBuilder(listenable: LibraryStore.instance, builder: (context, _) => _list(context, s, icon));
  }

  Widget _list(BuildContext context, S s, IconData icon) {
    // Kullanıcının gizlediği kaynaklar akışta gösterilmez.
    final items = _items.where(LibraryStore.instance.isVisible).toList();
    // İnternet yokken önbellekteki haberler gösteriliyorsa üstte bilgi şeridi.
    final offline = _error != null;
    // iPad / geniş ekran: satırlar ekran boyu uzamasın, akış ortada okunabilir genişlikte.
    final gutter = readableGutter(MediaQuery.sizeOf(context).width);
    return RefreshIndicator(
      onRefresh: _refresh,
      child: ListView.separated(
        controller: _scroll,
        padding: EdgeInsets.symmetric(horizontal: gutter),
        physics: const AlwaysScrollableScrollPhysics(),
        itemCount: items.length + 2,
        separatorBuilder: (_, _) => const SizedBox.shrink(),
        itemBuilder: (context, index) {
          if (index == 0) {
            if (!offline) return widget.header ?? const SizedBox.shrink();
            return Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                OfflineBanner(onRetry: _refresh),
                ?widget.header,
              ],
            );
          }
          final i = index - 1;
          if (i == items.length) return _footer(s);
          final a = items[i];
          // Doğrulanmış olay: görselli, yapay zekâ başlıklı kart (görsel sırayla solda / sağda). Tüm haberler akışında
          // (Android) diğer güncel haberler: yayıncı başlığı + kaynak + saat (fotoğrafsız), dokununca kaynağında açılır.
          final Widget card = a.verified && a.hasVerifiedContent
              ? ForYouCard(
                  article: a,
                  repository: widget.repository,
                  imageRight: !widget.briefCards && i.isOdd,
                  summary: widget.briefCards ? bulletinSnippet(a.brief?.text ?? '') : '',
                )
              : HeadlineCard(article: a);
          // Her N haberden sonra akış içi doğal reklam (yüklenemezse yer kaplamaz).
          if ((i + 1) % AdsConfig.nativeEvery != 0) return card;
          return Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              card,
              NativeAdSlot(key: ValueKey('native-ad-$i')),
            ],
          );
        },
      ),
    );
  }

  Widget _footer(S s) {
    if (_error != null) {
      return Center(
        child: TextButton(onPressed: _loadMore, child: Text(s.retry)),
      );
    }
    if (_hasMore) {
      return const Padding(
        padding: EdgeInsets.all(24),
        child: Center(child: SizedBox(width: 24, height: 24, child: CircularProgressIndicator(strokeWidth: 2))),
      );
    }
    return Padding(
      padding: const EdgeInsets.all(24),
      child: Center(child: Text(s.endOfFeed, style: Theme.of(context).textTheme.bodySmall)),
    );
  }
}
