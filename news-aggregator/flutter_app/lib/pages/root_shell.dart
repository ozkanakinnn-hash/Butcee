import 'package:flutter/material.dart';

import '../ads/ad_widgets.dart';
import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../l10n/app_strings.dart';
import '../widgets/responsive.dart';
import '../backend/remote_config.dart';
import '../services/weather_service.dart';
import 'home_page.dart';
import 'library_page.dart';
import 'markets_page.dart';
import 'quakes_page.dart';
import 'scores_page.dart';

/// Alt menü (1.1.0): Gündem · Deprem · Skorlar · Piyasalar · Kitaplık. Ara ve Bildirimler Gündem'in üst çubuğunda,
/// İlgi alanları menüde. Uygulamanın kendi verileri (deprem, canlı skor, piyasa) birinci düzey sekmelerde.
/// Sekmeler durumunu korur (IndexedStack). Piyasa uzaktan kapatılırsa (app_config/main.show_market) sekmesi gizlenir.
class RootShell extends StatefulWidget {
  const RootShell({super.key, required this.settings, this.repository = const NewsRepository()});

  final AppSettings settings;
  final NewsRepository repository;

  @override
  State<RootShell> createState() => _RootShellState();
}

class _Tab {
  const _Tab(this.key, this.icon, this.selected, this.label, this.page);
  final String key;
  final IconData icon;
  final IconData selected;
  final String label;
  final Widget page;
}

class _RootShellState extends State<RootShell> {
  int _index = 0;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final tabs = [
      _Tab('news', Icons.newspaper_outlined, Icons.newspaper_rounded, s.newsTab, HomePage(settings: widget.settings, repository: widget.repository)),
      _Tab('quakes', Icons.sensors_outlined, Icons.sensors_rounded, s.quakesTab, QuakesPage(repository: widget.repository)),
      _Tab('scores', Icons.sports_soccer_outlined, Icons.sports_soccer_rounded, s.scoresTab, ScoresPage(settings: widget.settings, repository: widget.repository)),
      if (RemoteConfigService.instance.value.showMarket)
        _Tab('markets', Icons.show_chart_rounded, Icons.insights_rounded, s.markets, MarketsPage(repository: widget.repository, weather: WeatherService.shared)),
      _Tab('library', Icons.bookmarks_outlined, Icons.bookmarks_rounded, s.myLibrary, const LibraryPage(embedded: true)),
    ];
    final index = _index.clamp(0, tabs.length - 1);
    final body = IndexedStack(index: index, children: [for (final t in tabs) t.page]);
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
                onDestinationSelected: (i) => setState(() => _index = i),
                labelType: NavigationRailLabelType.all,
                groupAlignment: -0.9,
                destinations: [
                  for (final t in tabs)
                    NavigationRailDestination(icon: Icon(t.icon), selectedIcon: Icon(t.selected), label: Text(t.label)),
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
          NavigationBar(
            selectedIndex: index,
            onDestinationSelected: (i) => setState(() => _index = i),
            labelBehavior: NavigationDestinationLabelBehavior.alwaysShow,
            height: 68,
            destinations: [
              for (final t in tabs)
                NavigationDestination(key: ValueKey('nav-${t.key}'), icon: Icon(t.icon), selectedIcon: Icon(t.selected), label: t.label),
            ],
          ),
        ],
      ),
    );
  }
}
