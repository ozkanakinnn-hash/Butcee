// App Review için ekran kaydı akışı (iPhone simülatöründe, gerçek Firebase verisiyle) — 1.1.1 arayüzü.
// Çalıştırma: .github/workflows/news-ios-review-video.yml (kayıt simctl recordVideo ile alınır).
// Kurulum ekranı ve bildirim izni penceresi atlanır (sistem penceresi otomatik testte kapatılamaz);
// uygulama doğrudan ana ekranla açılır. Adımlar canlı (gerçek zamanlı) oynatılır ki videoda izlenebilsin.
// Gösterilenler: Bugün (günün bülteni) → doğrulanmış olay detayı (yapay zekâ özeti, Neden önemli?, doğrulama,
// Kaynaklar) → kategori kapsülleri → Son Dakika → Deprem → Piyasalar → Kitaplığım → arama → bildirimler → Skorlar.
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/main.dart' as app;
import 'package:integration_test/integration_test.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  final binding = IntegrationTestWidgetsFlutterBinding.ensureInitialized();
  binding.framePolicy = LiveTestWidgetsFlutterBindingFramePolicy.fullyLive;

  Future<void> wait(WidgetTester t, int ms) async {
    final end = DateTime.now().add(Duration(milliseconds: ms));
    while (DateTime.now().isBefore(end)) {
      await t.pump(const Duration(milliseconds: 50));
    }
  }

  Future<void> step(String name, Future<void> Function() body) async {
    try {
      await body();
      debugPrint('[REVIEW] ✔ $name');
    } catch (e) {
      debugPrint('[REVIEW] ✘ $name: $e');
    }
  }

  Future<void> back(WidgetTester t) async {
    app.navigatorKey.currentState?.maybePop();
    await wait(t, 1800);
  }

  Future<void> nav(WidgetTester t, String key) async {
    await t.tap(find.byKey(ValueKey('nav-$key')).first);
    await wait(t, 3500);
  }

  testWidgets('review flow', (t) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setStringList('interests', ['son-dakika', 'gundem', 'ekonomi', 'dunya', 'teknoloji', 'spor']);
    await prefs.setBool('chose_interests', true);
    await prefs.setInt('notif_permission_asked', 1); // uygulama sayı olarak okur
    await prefs.setString('language', 'en');
    await prefs.setBool('weather_card', true);

    await app.main();
    await wait(t, 9000); // bülten yüklensin

    await step('Bugün: günün bülteni', () async {
      final list = find.byKey(const ValueKey('today-page'));
      await t.drag(list, const Offset(0, -500));
      await wait(t, 2200);
      await t.drag(list, const Offset(0, -700));
      await wait(t, 2200);
      await t.drag(list, const Offset(0, 1200));
      await wait(t, 1500);
    });

    await step('doğrulanmış olay: yapay zekâ özeti ve kaynaklar', () async {
      final cards = find.byWidgetPredicate((w) => '${w.key}'.contains('for-you-'));
      for (var i = 0; i < 20 && cards.evaluate().isEmpty; i++) {
        await wait(t, 500);
      }
      await t.tap(cards.first);
      await wait(t, 4000);
      final detail = find.byKey(const ValueKey('article-detail'));
      await t.drag(detail, const Offset(0, -500));
      await wait(t, 3500);
      await t.drag(detail, const Offset(0, -700));
      await wait(t, 3500);
      await back(t);
    });

    await step('yapay zekâ editörü açıklaması ve kategori kapsülleri', () async {
      for (final key in ['tab-gundem', 'tab-ekonomi', 'tab-today']) {
        final chip = find.byKey(ValueKey(key));
        if (chip.evaluate().isNotEmpty) {
          await t.tap(chip.first);
          await wait(t, 2800);
        }
      }
    });

    await step('Son Dakika', () async {
      await nav(t, 'breaking');
      await t.drag(find.byType(Scrollable).last, const Offset(0, -600));
      await wait(t, 2500);
    });

    await step('Canlı Takip: deprem, piyasa, hava, skorlar', () async {
      await nav(t, 'live');
      for (final id in ['quakes', 'markets', 'weather', 'scores']) {
        final tab = find.byKey(ValueKey('live-$id'));
        if (tab.evaluate().isEmpty) continue;
        await t.tap(tab.first);
        await wait(t, 2800);
      }
    });

    await step('Sana Özel: kaydedilenler', () async {
      await nav(t, 'me');
      await t.tap(find.byKey(const ValueKey('me-saved')).first);
      await wait(t, 2500);
      await back(t);
      await nav(t, 'news');
    });

    await step('arama', () async {
      await t.tap(find.byKey(const ValueKey('home-search')).first);
      await wait(t, 1500);
      await t.enterText(find.byType(TextField).first, 'ekonomi');
      await wait(t, 4500);
      await back(t);
    });

    await step('bildirimler', () async {
      await t.tap(find.byKey(const ValueKey('home-notifications')).first);
      await wait(t, 4000);
      await back(t);
    });
  }, timeout: const Timeout(Duration(minutes: 6)));
}
