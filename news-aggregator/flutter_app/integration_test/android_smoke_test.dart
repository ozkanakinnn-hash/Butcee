// Android ekran akışı testi (güvenlik ağı / sürüm kapısı 3): uygulamayı gerçek Firebase verisiyle açar, tüm ana
// ekranları gezer, her ekranın görüntüsünü alır ve şunlardan biri olursa BAŞARISIZ olur:
//  - Flutter hatası (taşma, istisna, çizim hatası) — FlutterError.onError ile toplanır
//  - beklenen ekran açılmadı (adım başarısız)
//  - arama "kullanılamıyor" hatası verdi (Firestore kuralı/dizin sorunu)
// Çalıştırma (CI): .github/workflows/news-android-test.yml (emülatör, flutter drive).
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/main.dart' as app;
import 'package:integration_test/integration_test.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  final binding = IntegrationTestWidgetsFlutterBinding.ensureInitialized();

  testWidgets('Android: tüm ekranlar hatasız açılır', (t) async {
    final errors = <String>[];
    final failed = <String>[];
    final prevOnError = FlutterError.onError;

    Future<void> settle([int ms = 2500]) async {
      final end = DateTime.now().add(Duration(milliseconds: ms));
      while (DateTime.now().isBefore(end)) {
        await t.pump(const Duration(milliseconds: 100));
      }
    }

    var shotReady = false;
    Future<void> shot(String name) async {
      try {
        if (!shotReady) {
          await binding.convertFlutterSurfaceToImage();
          shotReady = true;
        }
        await t.pump();
        await binding.takeScreenshot(name);
      } catch (e) {
        debugPrint('[SMOKE] ekran görüntüsü alınamadı ($name): $e');
      }
    }

    Future<void> step(String name, Future<void> Function() body) async {
      try {
        await body();
        debugPrint('[SMOKE] ✔ $name');
      } catch (e) {
        failed.add('$name: $e');
        debugPrint('[SMOKE] ✘ $name: $e');
      }
    }

    Future<void> back() async {
      app.navigatorKey.currentState?.maybePop();
      await settle(1500);
    }

    Future<void> nav(String key) async {
      await t.tap(find.byKey(ValueKey('nav-$key')).first);
      await settle(3500);
    }

    final prefs = await SharedPreferences.getInstance();
    await prefs.setStringList('interests', ['son-dakika', 'gundem', 'ekonomi', 'dunya', 'teknoloji', 'spor']);
    await prefs.setBool('chose_interests', true);
    await prefs.setInt('notif_permission_asked', 1); // uygulama sayı olarak okur

    await app.main();
    // Uygulamanın kendi hata yakalayıcısı (Crashlytics) kurulduktan sonra araya gir: hatalar listeye de düşer
    final appOnError = FlutterError.onError;
    FlutterError.onError = (d) {
      errors.add(d.exceptionAsString().split('\n').first);
      appOnError?.call(d);
    };
    await settle(10000);

    await step('Bugün', () async {
      expect(find.byKey(const ValueKey('today-page')), findsOneWidget);
      await shot('01-bugun');
      await t.drag(find.byKey(const ValueKey('today-page')), const Offset(0, -900));
      await settle(2000);
      await shot('02-bugun-bulten');
    });

    await step('Haber detayı', () async {
      final story = find.byWidgetPredicate(
        (w) => '${w.key}'.contains('bulletin-story-') || '${w.key}'.contains('for-you-'),
      );
      await t.tap(story.first);
      await settle(3500);
      expect(find.byKey(const ValueKey('article-detail')), findsOneWidget);
      await shot('03-detay');
      await t.drag(find.byKey(const ValueKey('article-detail')), const Offset(0, -900));
      await settle(1500);
      await shot('04-detay-alt');
      await back();
    });

    await step('Gündem (Tüm haberler)', () async {
      await t.tap(find.byKey(const ValueKey('tab-gundem')).first);
      await settle(4000);
      final cards = find.byWidgetPredicate(
        (w) => '${w.key}'.startsWith("[<'headline-") || '${w.key}'.startsWith("[<'for-you-"),
      );
      expect(cards, findsWidgets);
      await shot('05-gundem');
    });

    await step('Ekonomi', () async {
      await t.tap(find.byKey(const ValueKey('tab-ekonomi')).first);
      await settle(3500);
      await shot('06-ekonomi');
      await t.tap(find.byKey(const ValueKey('tab-today')).first);
      await settle(2000);
    });

    await step('Son Dakika', () async {
      await nav('breaking');
      await shot('07-son-dakika');
    });
    await step('Canlı Takip', () async {
      await nav('live');
      await shot('08-canli');
      for (final (i, id) in ['quakes', 'markets', 'weather', 'scores'].indexed) {
        await t.tap(find.byKey(ValueKey('live-$id')).first);
        await settle(2500);
        await shot('09-${i + 1}-$id');
      }
    });
    await step('Sana Özel ve ayarlar', () async {
      await nav('me');
      await shot('10-sana-ozel');
      for (final id in ['saved', 'notifications', 'appearance', 'general', 'about']) {
        final row = find.byKey(ValueKey('me-$id'));
        await t.ensureVisible(row.first);
        await settle(500);
        await t.tap(row.first);
        await settle(2000);
        await shot('10-$id');
        await back();
      }
      await nav('news');
    });

    await step('Arama', () async {
      await t.tap(find.byKey(const ValueKey('home-search')).first);
      await settle(1500);
      await t.enterText(find.byType(TextField).first, 'deprem');
      await t.testTextInput.receiveAction(TextInputAction.search);
      await settle(4000);
      expect(find.textContaining('Arama şu an yapılamadı'), findsNothing);
      expect(find.textContaining('Search is unavailable'), findsNothing);
      await shot('11-arama');
      await back();
    });

    await step('Bildirimler', () async {
      await t.tap(find.byKey(const ValueKey('home-notifications')).first);
      await settle(3000);
      await shot('12-bildirimler');
      await back();
    });

    FlutterError.onError = prevOnError;
    debugPrint('[SMOKE] hatalar: ${errors.length} · başarısız adım: ${failed.length}');
    for (final e in errors.toSet()) {
      debugPrint('[SMOKE] HATA: $e');
    }
    expect(failed, isEmpty, reason: 'Başarısız adımlar:\n${failed.join('\n')}');
    expect(errors, isEmpty, reason: 'Flutter hataları:\n${errors.toSet().join('\n')}');
  });
}
