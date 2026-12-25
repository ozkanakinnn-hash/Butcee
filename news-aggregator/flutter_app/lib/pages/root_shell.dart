import 'package:flutter/material.dart';

import '../ads/ad_widgets.dart';
import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/remote_config.dart';
import '../l10n/app_strings.dart';
import '../services/live_signals.dart';
import '../widgets/responsive.dart';
import '../widgets/shell.dart';
import 'breaking_page.dart';
import 'home_page.dart';
import 'live_page.dart';
import 'me_page.dart';

/// Alt menü (1.2): Gündem · Son Dakika · Canlı Takip · Sana Özel. Sıra, görünürlük ve adlar uzaktan değişebilir
/// (app_config/main: tabs, tab_labels). Sekmeler durumunu korur (IndexedStack).
class RootShell extends StatefulWidget {
  const RootShell({super.key, required this.settings, this.repository = const NewsRepository()});

  final AppSettings settings;
  final NewsRepository repository;

  @override
  State<RootShell> createState() => _RootShellState();
}

class _RootShellState extends State<RootShell> with WidgetsBindingObserver {
  String _tab = 'news';
  final _liveSection = ValueNotifier<String?>(null);
  late final _signals = LiveSignals(settings: widget.settings, repository: widget.repository)..start();

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _signals.dispose();
    _liveSection.dispose();
    super.dispose();
  }

  /// Uygulama öne gelince: gün değişmiş olabilir, bugünün maçları yeniden dinlenir.
  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) _signals.start();
  }

  void _openLive(String section) {
    setState(() => _tab = 'live');
    // Aynı bölüm ikinci kez istenirse de haber verilsin
    _liveSection.value = null;
    _liveSection.value = section;
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: Listenable.merge([RemoteConfigService.instance, _signals]),
    builder: (context, _) {
      final s = S.of(context);
      final config = RemoteConfigService.instance.value;
      final keys = config.visibleTabs;
      final index = keys.contains(_tab) ? keys.indexOf(_tab) : 0;
      final items = <HaberNavItem>[
        for (final k in keys)
          (
            key: ValueKey('nav-$k'),
            icon: switch (k) {
              'news' => Icons.dashboard_outlined,
              'breaking' => Icons.bolt_outlined,
              'me' => Icons.star_border_rounded,
              _ => null,
            },
            selected: switch (k) {
              'news' => Icons.dashboard_rounded,
              'breaking' => Icons.bolt_rounded,
              'me' => Icons.star_rounded,
              _ => null,
            },
            label:
                config.tabLabels[k] ??
                switch (k) {
                  'news' => s.newsTab,
                  'breaking' => s.breakingShort,
                  'live' => s.liveTab,
                  _ => s.meTab,
                },
            dot: k == 'live' && _signals.hot,
          ),
      ];
      void go(int i) => setState(() => _tab = keys[i]);
      final body = IndexedStack(
        index: index,
        children: [
          for (final k in keys)
            KeyedSubtree(
              key: ValueKey('tab-body-$k'),
              child: switch (k) {
                'news' => HomePage(
                  settings: widget.settings,
                  repository: widget.repository,
                  signals: _signals,
                  onOpenLive: keys.contains('live') ? _openLive : null,
                ),
                'breaking' => BreakingPage(settings: widget.settings, repository: widget.repository),
                'live' => LivePage(
                  settings: widget.settings,
                  repository: widget.repository,
                  signals: _signals,
                  open: _liveSection,
                ),
                _ => MePage(settings: widget.settings),
              },
            ),
        ],
      );
      // iPad / geniş ekran: alt menü yerine solda kenar menüsü.
      if (Breakpoints.isWide(context)) {
        return Scaffold(
          body: Row(
            children: [
              SafeArea(
                right: false,
                child: NavigationRail(
                  key: const ValueKey('nav-rail'),
                  selectedIndex: index,
                  onDestinationSelected: go,
                  labelType: NavigationRailLabelType.all,
                  groupAlignment: -0.9,
                  destinations: [
                    for (final it in items)
                      NavigationRailDestination(
                        icon: Badge(isLabelVisible: it.dot, smallSize: 9, child: navIcon(it, false, null)),
                        selectedIcon: Badge(isLabelVisible: it.dot, smallSize: 9, child: navIcon(it, true, null)),
                        label: Text(it.label),
                      ),
                  ],
                ),
              ),
              const VerticalDivider(width: 1),
              Expanded(child: body),
            ],
          ),
          bottomNavigationBar: const BottomBannerAd(),
        );
      }
      return Scaffold(
        body: body,
        bottomNavigationBar: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const BottomBannerAd(),
            HaberNavBar(items: items, index: index, onTap: go),
          ],
        ),
      );
    },
  );
}
