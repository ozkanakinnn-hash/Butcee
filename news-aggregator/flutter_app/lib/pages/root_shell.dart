import 'package:flutter/material.dart';

import '../ads/ad_widgets.dart';
import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../l10n/app_strings.dart';
import '../widgets/premium.dart';
import '../widgets/responsive.dart';
import '../backend/remote_config.dart';
import '../services/weather_service.dart';
import 'home_page.dart';
import 'library_page.dart';
import 'markets_page.dart';
import 'quakes_page.dart';
import 'breaking_page.dart';

/// Alt menü (1.1.1): Gündem · Deprem · Son Dakika · Piyasalar · Kitaplık (Skorlar menüde). Ara ve Bildirimler Gündem'in üst çubuğunda,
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
      _Tab('news', Icons.dashboard_outlined, Icons.dashboard_rounded, s.newsTab, HomePage(settings: widget.settings, repository: widget.repository)),
      _Tab('quakes', Icons.sensors_outlined, Icons.sensors_rounded, s.quakesTab, QuakesPage(repository: widget.repository)),
      // 1.1.1: Skorlar menüye taşındı; yerinde doğrulanmış son dakika olayları
      _Tab('breaking', Icons.bolt_outlined, Icons.bolt_rounded, s.breakingShort, BreakingPage(settings: widget.settings, repository: widget.repository)),
      if (RemoteConfigService.instance.value.showMarket)
        _Tab('markets', Icons.trending_up_rounded, Icons.trending_up_rounded, s.markets, MarketsPage(repository: widget.repository, weather: WeatherService.shared)),
      _Tab('library', Icons.bookmark_border_rounded, Icons.bookmark_rounded, s.myLibrary, const LibraryPage(embedded: true)),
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
          // Yuvarlak köşeli lacivert panel; Android sistem çubuğuyla çakışmaz (SafeArea).
          PremiumBottomNav(
            index: index,
            onTap: (i) => setState(() => _index = i),
            items: [
              for (final t in tabs) (key: ValueKey('nav-${t.key}'), icon: t.icon, selected: t.selected, label: t.label),
            ],
          ),
        ],
      ),
    );
  }
}
