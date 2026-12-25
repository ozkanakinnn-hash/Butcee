import 'dart:math' as math;

import 'package:flutter/material.dart';

import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/remote_config.dart';
import '../backend/schema/extra_records.dart';
import '../backend/schema/football_records.dart';
import '../l10n/app_strings.dart';
import '../services/live_signals.dart';
import '../services/weather_service.dart';
import '../theme.dart';
import '../widgets/info_strip.dart';
import '../widgets/live_matches.dart';
import '../widgets/news_row.dart';
import '../widgets/responsive.dart';
import '../widgets/shell.dart';
import 'city_picker_page.dart';
import 'markets_page.dart';
import 'match_detail_page.dart';
import 'quakes_page.dart';
import 'scores_page.dart';
import 'team_picker_page.dart';

/// Canlı Takip: deprem, skor, piyasa ve hava tek sekmede. "Hepsi"nde o an önemli olan bölüm (büyük deprem, oynanan
/// maç) kendiliğinden en üste çıkar. Bölümler uzaktan sıralanır/gizlenir (app_config/main.live_sections).
class LivePage extends StatelessWidget {
  const LivePage({
    super.key,
    required this.settings,
    required this.signals,
    this.repository = const NewsRepository(),
    this.open,
    this.now,
  });

  final AppSettings settings;
  final NewsRepository repository;
  final LiveSignals signals;

  /// Dışarıdan bölüm açma isteği (uyarı şeridi, veri şeridi).
  final ValueNotifier<String?>? open;
  final DateTime? now;

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: RemoteConfigService.instance,
    builder: (context, _) {
      final sections = RemoteConfigService.instance.value.visibleLiveSections;
      // Bölüm listesi değişirse sekmeler yeniden kurulur
      return _LiveTabs(key: ValueKey(sections.join(',')), page: this, sections: sections);
    },
  );
}

String liveSectionName(S s, String id) => switch (id) {
  'quakes' => s.quakesTab,
  'scores' => s.scoresTab,
  'markets' => s.market,
  _ => s.weatherShort,
};

class _LiveTabs extends StatefulWidget {
  const _LiveTabs({super.key, required this.page, required this.sections});

  final LivePage page;
  final List<String> sections;

  @override
  State<_LiveTabs> createState() => _LiveTabsState();
}

class _LiveTabsState extends State<_LiveTabs> with SingleTickerProviderStateMixin {
  late final _tabs = TabController(length: widget.sections.length + 1, vsync: this);

  @override
  void initState() {
    super.initState();
    widget.page.open?.addListener(_onOpen);
    // Sekme ilk kez bir istekle açılıyorsa
    final first = widget.page.open?.value;
    if (first != null && widget.sections.contains(first)) _tabs.index = widget.sections.indexOf(first) + 1;
  }

  @override
  void dispose() {
    widget.page.open?.removeListener(_onOpen);
    _tabs.dispose();
    super.dispose();
  }

  void _onOpen() {
    final id = widget.page.open?.value;
    if (id != null) _go(id);
  }

  void _go(String id) {
    final i = widget.sections.indexOf(id);
    if (i >= 0) _tabs.animateTo(i + 1);
  }

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final w = widget.page;
    return Scaffold(
      body: Column(
        children: [
          HaberHeader(
            title: s.liveTab,
            actions: headerActions(context, settings: w.settings, repository: w.repository),
            tabs: TabBar(
              controller: _tabs,
              isScrollable: true,
              tabAlignment: TabAlignment.start,
              padding: const EdgeInsets.symmetric(horizontal: 7),
              tabs: [
                Tab(key: const ValueKey('live-all'), text: s.everything),
                for (final id in widget.sections) Tab(key: ValueKey('live-$id'), text: liveSectionName(s, id)),
              ],
            ),
          ),
          Expanded(
            child: TabBarView(
              controller: _tabs,
              children: [
                _Everything(page: w, sections: widget.sections, onOpen: _go),
                for (final id in widget.sections)
                  switch (id) {
                    'quakes' => QuakesPage(repository: w.repository, now: w.now, embedded: true),
                    'scores' => ScoresPage(settings: w.settings, repository: w.repository, now: w.now, embedded: true),
                    'markets' => MarketsPage(repository: w.repository, embedded: true),
                    _ => ReadableWidth(
                      child: ListView(
                        key: const ValueKey('weather-list'),
                        padding: const EdgeInsets.symmetric(vertical: 9),
                        children: [WeatherPanel(settings: w.settings, days: true, now: w.now)],
                      ),
                    ),
                  },
              ],
            ),
          ),
        ],
      ),
    );
  }
}

/// Bölüm kutusu: haber kartıyla aynı dil; büyük harfli mavi ad, sağda metin düğmesi.
class LivePanel extends StatelessWidget {
  const LivePanel({super.key, required this.title, required this.child, this.action, this.onAction, this.hot = false});

  final String title;
  final String? action;
  final VoidCallback? onAction;
  final Widget child;

  /// Şu an önemli: şerit ve ad kırmızı.
  final bool hot;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    return StripeCard(
      stripe: hot ? AppTheme.breaking : HaberPalette.stripe,
      padding: EdgeInsets.fromLTRB(14, 4, action == null ? 14 : 4, 12),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          ConstrainedBox(
            constraints: const BoxConstraints(minHeight: 42),
            child: Row(
              children: [
                Expanded(
                  child: Semantics(
                    header: true,
                    child: Text(
                      s.upper(title),
                      style: TextStyle(
                        color: hot ? p.liveText : p.accentLight,
                        fontSize: 13,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                  ),
                ),
                if (action != null)
                  TextButton(
                    onPressed: onAction,
                    child: Text(action!, style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w500)),
                  ),
              ],
            ),
          ),
          Padding(
            padding: EdgeInsets.only(right: action == null ? 0 : 10),
            child: child,
          ),
        ],
      ),
    );
  }
}

class _Everything extends StatefulWidget {
  const _Everything({required this.page, required this.sections, required this.onOpen});

  final LivePage page;
  final List<String> sections;
  final ValueChanged<String> onOpen;

  @override
  State<_Everything> createState() => _EverythingState();
}

class _EverythingState extends State<_Everything> with AutomaticKeepAliveClientMixin {
  late final Stream<MarketSnapshot?> _market = widget.page.repository.watchMarket();

  @override
  bool get wantKeepAlive => true;

  @override
  Widget build(BuildContext context) {
    super.build(context);
    final w = widget.page;
    return ListenableBuilder(
      listenable: Listenable.merge([w.signals, w.settings]),
      builder: (context, _) => ReadableWidth(
        child: ListView(
          key: const ValueKey('live-list'),
          padding: const EdgeInsets.symmetric(vertical: 9),
          children: [
            for (final id in w.signals.order(widget.sections))
              KeyedSubtree(
                key: ValueKey('live-section-$id'),
                child: switch (id) {
                  'quakes' => _quakes(context),
                  'scores' => _scores(context),
                  'markets' => _markets(context),
                  _ => WeatherPanel(settings: w.settings, now: w.now, onMore: () => widget.onOpen('weather')),
                },
              ),
          ],
        ),
      ),
    );
  }

  Widget _quakes(BuildContext context) {
    final s = S.of(context);
    final signals = widget.page.signals;
    final now = widget.page.now ?? DateTime.now();
    final big = signals.bigQuake;
    final list = [?big, ...signals.quakes.where((q) => q != big)].take(3).toList();
    return LivePanel(
      title: s.quakesTab,
      hot: big != null,
      action: list.isEmpty ? null : s.all,
      onAction: () => widget.onOpen('quakes'),
      child: list.isEmpty
          ? _note(context, signals.quakesLoaded ? s.noQuakesNow : '…')
          : Column(
              children: [for (final (i, q) in list.indexed) QuakeRow(quake: q, now: now, divider: i > 0)],
            ),
    );
  }

  Widget _scores(BuildContext context) {
    final s = S.of(context);
    final w = widget.page;
    final followed = w.settings.followedTeams.isNotEmpty;
    final mine = w.signals.myMatches;
    // Takım seçilmemişse: oynanan maçlar, yoksa günün ilk maçları
    final list = mine.isNotEmpty
        ? mine.take(3).toList()
        : (followed ? <MatchRecord>[] : w.signals.matches.take(2).toList());
    final any = w.signals.matches.isNotEmpty;
    return LivePanel(
      title: s.scoresTab,
      hot: list.any((m) => m.isLive),
      action: followed || any ? s.allMatches : s.pickTeam,
      onAction: () => followed || any ? widget.onOpen('scores') : _pickTeam(context),
      child: list.isEmpty
          ? _note(context, followed ? s.noTeamMatchToday : s.noMatchToday)
          : Column(
              children: [
                for (final (i, m) in list.indexed) ...[
                  if (i > 0) const Divider(height: 25),
                  InkWell(
                    key: ValueKey('live-match-${m.fixtureId}'),
                    onTap: () => Navigator.of(context).push(
                      MaterialPageRoute<void>(
                        builder: (_) => MatchDetailPage(fixtureId: m.fixtureId, repository: w.repository),
                      ),
                    ),
                    child: MatchBoard(match: m, now: w.now),
                  ),
                ],
                if (!followed)
                  Align(
                    alignment: Alignment.centerLeft,
                    child: TextButton(
                      style: TextButton.styleFrom(padding: EdgeInsets.zero),
                      onPressed: () => _pickTeam(context),
                      child: Text(s.chooseTeams),
                    ),
                  ),
              ],
            ),
    );
  }

  void _pickTeam(BuildContext context) => Navigator.of(context).push(
    MaterialPageRoute<void>(
      builder: (_) => TeamPickerPage(settings: widget.page.settings, repository: widget.page.repository),
    ),
  );

  Widget _markets(BuildContext context) {
    final s = S.of(context);
    return StreamBuilder<MarketSnapshot?>(
      stream: _market,
      builder: (context, snap) {
        final items = snap.data?.items ?? const <MarketItem>[];
        if (items.isEmpty) return const SizedBox.shrink();
        return LivePanel(
          title: s.market,
          action: s.setAlarm,
          onAction: () => widget.onOpen('markets'),
          child: LayoutBuilder(
            builder: (context, box) {
              // Dar ekranda ya da büyük yazıda tek sütun
              final two = box.maxWidth / MediaQuery.textScalerOf(context).scale(1) >= 290;
              return Wrap(
                spacing: 22,
                runSpacing: 12,
                children: [
                  for (final it in items.take(4))
                    SizedBox(
                      width: two ? (box.maxWidth - 22) / 2 : box.maxWidth,
                      child: _MarketCell(item: it),
                    ),
                ],
              );
            },
          ),
        );
      },
    );
  }

  Widget _note(BuildContext context, String text) => Padding(
    padding: const EdgeInsets.only(bottom: 4),
    child: Text(text, style: TextStyle(color: HaberPalette.of(context).text2, fontSize: 14.5, height: 1.4)),
  );
}

class _MarketCell extends StatelessWidget {
  const _MarketCell({required this.item});

  final MarketItem item;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    return InkWell(
      key: ValueKey('live-market-${item.id}'),
      onTap: () => showPriceAlarmSheet(context, item),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Expanded(
            child: Padding(
              padding: const EdgeInsets.only(top: 2),
              child: Text(item.label, style: TextStyle(color: p.text2, fontSize: 14.5)),
            ),
          ),
          const SizedBox(width: 6),
          Column(
            crossAxisAlignment: CrossAxisAlignment.end,
            children: [
              Text(
                marketValue(item),
                style: TextStyle(
                  color: p.text,
                  fontSize: 17,
                  fontWeight: FontWeight.w700,
                  fontFeatures: const [FontFeature.tabularFigures()],
                ),
              ),
              if (item.changePct != null)
                Text(
                  marketChange(item.changePct!),
                  style: TextStyle(color: changeColor(p, item.changePct!), fontSize: 13),
                ),
            ],
          ),
        ],
      ),
    );
  }
}

/// Hava: şimdi + önümüzdeki saatler; [days] ile sonraki günler de. İl seçilmemiş ve konum izni yoksa il seçtirir.
class WeatherPanel extends StatefulWidget {
  const WeatherPanel({super.key, required this.settings, this.days = false, this.now, this.onMore});

  final AppSettings settings;
  final bool days;
  final DateTime? now;

  /// Günlük tahmine geçiş (Hepsi'nde).
  final VoidCallback? onMore;

  @override
  State<WeatherPanel> createState() => _WeatherPanelState();
}

class _WeatherPanelState extends State<WeatherPanel> {
  Future<Weather?>? _future;
  String _key = '';

  Future<void> _choose() async {
    final st = widget.settings;
    await Navigator.of(context).push(CityPickerPage.route(st));
    if (st.city.isNotEmpty) await st.setWeatherEnabled(true);
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: widget.settings,
    builder: (context, _) {
      final s = S.of(context);
      final p = HaberPalette.of(context);
      final key = '${widget.settings.weatherEnabled}/${widget.settings.city}';
      if (_future == null || key != _key) {
        _key = key;
        _future = homeWeather(widget.settings, Localizations.localeOf(context));
      }
      return FutureBuilder<Weather?>(
        future: _future,
        builder: (context, snap) {
          final w = snap.data;
          if (w == null) {
            final waiting = snap.connectionState != ConnectionState.done;
            final noPlace = widget.settings.city.isEmpty || !widget.settings.weatherEnabled;
            return LivePanel(
              title: s.weatherShort,
              action: !waiting && noPlace ? s.choose : null,
              onAction: _choose,
              child: Text(
                waiting ? '…' : (noPlace ? s.chooseCityForWeather : s.weatherUnavailable),
                style: TextStyle(color: p.text2, fontSize: 14.5, height: 1.4),
              ),
            );
          }
          final now = widget.now ?? DateTime.now();
          String name(String symbol, DateTime at) {
            final d = describeWeather(symbol.split('_').first, night: _night(at));
            return s.isEnglish ? d.en : d.tr;
          }

          final hours = w.hours.where((h) => h.at.isAfter(now)).take(widget.days ? 24 : 8).toList();
          return LivePanel(
            title: s.weatherShort,
            action: widget.days ? s.change : s.all,
            onAction: widget.days ? _choose : widget.onMore,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Row(
                  children: [
                    Text(
                      '${w.temperature.round()}°',
                      style: TextStyle(color: p.text, fontSize: 38, fontWeight: FontWeight.w800, height: 1.1),
                    ),
                    const SizedBox(width: 16),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          if (w.place.isNotEmpty)
                            Text(
                              w.place,
                              style: TextStyle(color: p.text, fontSize: 16, fontWeight: FontWeight.w700),
                            ),
                          Text(name(w.symbol, now), style: TextStyle(color: p.text2, fontSize: 14)),
                        ],
                      ),
                    ),
                  ],
                ),
                if (hours.isNotEmpty) ...[
                  const SizedBox(height: 12),
                  SingleChildScrollView(
                    scrollDirection: Axis.horizontal,
                    child: Row(
                      children: [
                        for (final h in hours)
                          Padding(
                            padding: const EdgeInsets.only(right: 20),
                            child: Column(
                              children: [
                                Text(
                                  '${h.at.toLocal().hour.toString().padLeft(2, '0')}.00',
                                  style: TextStyle(color: p.text2, fontSize: 12.5),
                                ),
                                const SizedBox(height: 5),
                                Icon(
                                  describeWeather(h.symbol.split('_').first, night: _night(h.at)).icon,
                                  size: 22,
                                  color: p.accentLight,
                                ),
                                const SizedBox(height: 5),
                                Text(
                                  '${h.temperature.round()}°',
                                  style: TextStyle(color: p.text, fontSize: 15, fontWeight: FontWeight.w700),
                                ),
                              ],
                            ),
                          ),
                      ],
                    ),
                  ),
                ],
                if (widget.days) ..._days(context, w, now),
                const SizedBox(height: 10),
                Text(s.weatherSource, style: TextStyle(color: p.text2, fontSize: 12)),
              ],
            ),
          );
        },
      );
    },
  );

  static bool _night(DateTime at) {
    final h = at.toLocal().hour;
    return h < 6 || h >= 19;
  }

  /// Sonraki günler: en yüksek / en düşük sıcaklık, öğleye en yakın noktanın durumu.
  List<Widget> _days(BuildContext context, Weather w, DateTime now) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final byDay = <DateTime, List<WeatherPoint>>{};
    for (final h in w.hours) {
      byDay.putIfAbsent(DateUtils.dateOnly(h.at.toLocal()), () => []).add(h);
    }
    final days = byDay.entries.where((e) => e.key.isAfter(DateUtils.dateOnly(now)) && e.value.length >= 3).take(6);
    return [
      if (days.isNotEmpty) const SizedBox(height: 14),
      for (final e in days)
        () {
          final temps = e.value.map((h) => h.temperature);
          final noon = e.value.reduce(
            (a, b) => (b.at.toLocal().hour - 13).abs() < (a.at.toLocal().hour - 13).abs() ? b : a,
          );
          final d = describeWeather(noon.symbol.split('_').first, night: false);
          return Container(
            padding: const EdgeInsets.symmetric(vertical: 10),
            decoration: BoxDecoration(
              border: Border(top: BorderSide(color: p.border)),
            ),
            child: Row(
              children: [
                Expanded(
                  child: Text(s.weekday(e.key), style: TextStyle(color: p.text, fontSize: 15)),
                ),
                Icon(d.icon, size: 21, color: p.accentLight, semanticLabel: s.isEnglish ? d.en : d.tr),
                const SizedBox(width: 18),
                Text(
                  '${temps.reduce(math.max).round()}°',
                  style: TextStyle(color: p.text, fontSize: 15, fontWeight: FontWeight.w700),
                ),
                SizedBox(
                  width: 40,
                  child: Text(
                    '${temps.reduce(math.min).round()}°',
                    textAlign: TextAlign.end,
                    style: TextStyle(color: p.text2, fontSize: 15),
                  ),
                ),
              ],
            ),
          );
        }(),
    ];
  }
}
