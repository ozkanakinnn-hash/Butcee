// ignore_for_file: invalid_use_of_visible_for_testing_member
// Play Store tanıtım görselleri için UYGULAMANIN GERÇEK EKRANLARINI yakalar.
//
// Uygulama widget'ları (RootShell, HomePage, MarketPanel, SettingsPage…) sahte Firestore verisiyle gerçekten
// çalıştırılır ve her ekran PNG olarak yazılır. Üretilen dosyalar tanitim-gorselleri/olustur.js ile telefon
// çerçevesine yerleştirilir.
//
// Çalıştırma (flutter_app dizininde):
//   PROMO_OUT=/çıktı/klasörü PROMO_IMAGES=/görseller/images.json \
//     flutter test tool/promo/capture.dart
//
// Not: Dosya adı `_test.dart` ile bitmediği için normal `flutter test` koşusuna dahil olmaz.

import 'dart:convert';
import 'dart:math' as math;
import 'dart:io';
import 'dart:ui' as ui;

import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:file/local.dart' as fs;
import 'package:fake_cloud_firestore/fake_cloud_firestore.dart';
import 'package:flutter/material.dart';
import 'package:flutter/rendering.dart';
import 'package:flutter/services.dart';
import 'package:flutter_cache_manager/flutter_cache_manager.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/app_settings.dart';
import 'package:haber_akisi/backend/news_repository.dart';
import 'package:haber_akisi/backend/schema/articles_record.dart';
import 'package:haber_akisi/backend/schema/categories_record.dart';
import 'package:haber_akisi/backend/schema/extra_records.dart';
import 'package:haber_akisi/pages/article_detail_page.dart';
import 'package:haber_akisi/pages/home_layout_page.dart';
import 'package:haber_akisi/pages/story_page.dart';
import 'package:haber_akisi/pages/interests_page.dart';
import 'package:haber_akisi/pages/library_page.dart';
import 'package:haber_akisi/pages/markets_page.dart';
import 'package:haber_akisi/pages/match_detail_page.dart';
import 'package:haber_akisi/pages/quakes_page.dart';
import 'package:haber_akisi/pages/scores_page.dart';
import 'package:haber_akisi/pages/notifications_page.dart';
import 'package:haber_akisi/pages/root_shell.dart';
import 'package:haber_akisi/pages/settings_page.dart';
import 'package:haber_akisi/services/library_store.dart';
import 'package:haber_akisi/services/weather_service.dart';
import 'package:haber_akisi/theme.dart';
import 'package:haber_akisi/pages/search_page.dart';
import 'package:haber_akisi/utils/search_text.dart';
import 'package:haber_akisi/utils/storage.dart';
import 'package:haber_akisi/widgets/premium.dart';
import 'package:haber_akisi/widgets/verified_card.dart';
import 'package:shared_preferences/shared_preferences.dart';

/// Telefon ekranı (mantıksal piksel) ve yoğunluk: 720×1500 PNG.
/// Test ortamında GPU yok; 3x yoğunlukta piksele dökme dakikalar sürüyordu. 2x, çerçeveye yerleşen
/// ~684 piksel genişlik için fazlasıyla yeterli.
/// iOS (App Store) için: PROMO_W=402 PROMO_H=874 PROMO_DPR=3 → 1206×2622 (iPhone 6,3").
final _screen = Size(double.parse(Platform.environment['PROMO_W'] ?? '360'), double.parse(Platform.environment['PROMO_H'] ?? '750'));
final _dpr = double.parse(Platform.environment['PROMO_DPR'] ?? '2');
final _city = Platform.environment['PROMO_CITY'] ?? 'İstanbul';

final _outDir = Platform.environment['PROMO_OUT'] ?? 'build/promo';
final _captureKey = GlobalKey();

void main() {
  // Her ekran AYRI bir işlemde yakalanır: widget ağacının sökülmesi bu ortamda dakikalar sürdüğü için
  // dosya yazılır yazılmaz exit(0) ile çıkılır (tool/promo/yakala.sh hepsini sırayla çalıştırır).
  final only = Platform.environment['PROMO_ONLY'] ?? '01-akis';
  final sw = Stopwatch();

  testWidgets('tanıtım ekranı: $only', (tester) async {
    sw.start();
    debugDisableShadows = true;
    await _loadFonts();
    AppStorage.images = _FileCache(_localImages());
    WeatherService.shared = _FixedWeather();
    Directory(_outDir).createSync(recursive: true);
    SharedPreferences.setMockInitialValues({
      'flutter.interests': ['son-dakika', 'gundem', 'ekonomi', 'futbol', 'teknoloji', 'bilim'],
      'flutter.chose_interests': true,
      'flutter.followed_teams': ['yesil-fk', 'mavi-sk', 'kirmizi-spor'],
      'flutter.weather_card': true,
      'flutter.notify_news': true,
      'flutter.notify_matches': true,
      'flutter.notif_level': 'balanced',
      'flutter.notify_bulletins': true,
      'flutter.liveScorePanel': true,
      'flutter.language': 'tr',
      'flutter.recent_searches': ['altın', 'derbi', 'ulaşım'],
      'flutter.home_city': 'izmir',
      ..._libraryPrefs(),
    });
    _mockPlugins();
    final settings = await AppSettings.load();
    await LibraryStore.load();
    final db = FakeFirebaseFirestore();
    await _seed(db);
    await _seedLiveDocs(db);
    final repo = NewsRepository(firestore: db);

    switch (only) {
      case '01-akis':
        await _shot(tester, only, _app(RootShell(settings: settings, repository: repo)));
      case '02-canli-skor':
        await _shot(tester, only, _app(MatchDetailPage(fixtureId: 9001, repository: repo)));
      case '03-bildirim-ayarlari':
        await _shot(tester, only, _app(SettingsPage(settings: settings)), after: (t) async {
          await t.drag(find.byType(Scrollable).first, const Offset(0, -265));
          await _settle(t);
        });
      case '04-piyasa-hava':
        await _shot(tester, only, _app(RootShell(settings: settings, repository: repo)), after: (t) async {
          await t.tap(find.byIcon(Icons.menu_rounded));
          await _settle(t);
        });
      case '05-ilgi-alanlari':
        await _shot(tester, only, _app(InterestsPage(settings: settings, repository: repo)));
      case '06-bildirimler':
        await _shot(tester, only, _app(NotificationsPage(settings: settings, repository: repo)));
      case '07-akis-koyu':
        await _shot(tester, only, _app(RootShell(settings: settings, repository: repo), dark: true));
      case '08-arama':
        await _shot(tester, only, _app(SearchPage(settings: settings, repository: repo)), after: (t) async {
          await t.enterText(find.byType(TextField), 'altın');
          await t.pump(const Duration(milliseconds: 600)); // arama gecikmesi (debounce)
          await _settle(t);
        });
      case '09-son-dakika':
        await _shot(tester, only, _app(RootShell(settings: settings, repository: repo)), after: (t) async {
          await t.tap(find.text('Son Dakika').first);
          await _settle(t);
        });
      // ── 1.0.1: Kitaplığım ──
      case '10-kaydedilenler':
        await _shot(tester, only, _app(const SavedPage()));
      case '11-gecmis':
        await _shot(tester, only, _app(const HistoryPage()));
      case '12-haber-menusu':
        await _shot(tester, only, _app(RootShell(settings: settings, repository: repo)), after: (t) async {
          await t.drag(find.byType(Scrollable).at(1), const Offset(0, -520));
          await _settle(t);
          await t.tap(find.byKey(const ValueKey('more-a2')));
          await _settle(t);
        });
      case '13-kitapligim':
        await _shot(tester, only, _app(SettingsPage(settings: settings)));
      case '14-gizlenen-kaynaklar':
        await _shot(tester, only, _app(const MutedSourcesPage()));
      case '15-cevrimdisi':
        await _shot(tester, only, _app(RootShell(settings: settings, repository: _OfflineRepo(db))));
      case '16-menu':
        await _shot(tester, only, _app(RootShell(settings: settings, repository: repo)), after: (t) async {
          await t.tap(find.byIcon(Icons.menu_rounded));
          await _settle(t);
          await t.drag(find.byType(Scrollable).last, const Offset(0, -600));
          await _settle(t);
        });
      // ── 1.0.5: haber detayı, editör seçimi, iPad ──
      case '17-haber-detayi':
        await repo.watchCategories().first;
        final a1 = ArticlesRecord.fromSnapshot(await db.doc('articles/a1').get());
        await _shot(tester, only, _app(ArticleDetailPage(article: a1, repository: repo)));
      case '18-editor-secimi':
        await repo.watchCategories().first;
        final a7 = ArticlesRecord.fromSnapshot(await db.doc('articles/a7').get());
        await _shot(
          tester,
          only,
          _app(
            ArticleDetailPage(
              article: a7,
              repository: repo,
              pick: const EditorPick(id: 'a7', title: '', sources: 3, categoryId: 'ekonomi', onem: 81, dogruluk: 74),
            ),
          ),
        );
      // ── 1.1.0: editör özetli haber detayı (görsel sağda) ve özet yokken yayıncı alıntısı ──
      case '30-detay-ozet':
        await repo.watchCategories().first;
        final a1 = ArticlesRecord.fromSnapshot(await db.doc('articles/a1').get());
        await _shot(tester, only, _app(ArticleDetailPage(article: a1, repository: repo)));
      case '31-detay-ozet-alt':
        await repo.watchCategories().first;
        final a1 = ArticlesRecord.fromSnapshot(await db.doc('articles/a1').get());
        await _shot(tester, only, _app(ArticleDetailPage(article: a1, repository: repo)), after: (t) async {
          await t.drag(find.byKey(const ValueKey('article-detail')), const Offset(0, -520));
          await _settle(t);
        });
      case '32-detay-alinti':
        await repo.watchCategories().first;
        final a7 = ArticlesRecord.fromSnapshot(await db.doc('articles/a7').get());
        await _shot(tester, only, _app(ArticleDetailPage(article: a7, repository: repo)));
      // ── 1.1.0: yeni alt menü sekmeleri ──
      case '33-deprem':
        await _shot(tester, only, _app(QuakesPage(repository: repo)));
      case '34-skorlar':
        await _shot(tester, only, _app(ScoresPage(settings: settings, repository: repo)));
      case '35-piyasalar':
        await _shot(tester, only, _app(MarketsPage(repository: repo)));
      // ── 1.2 taslağı: yalnız doğrulanmış olaylar, yapay zekâ özeti, telifsiz görsel ──
      case '40-dogrulanmis-akis':
        await repo.watchCategories().first;
        final list = [for (final id in ['a1', 'a7', 'a4', 'a3']) ArticlesRecord.fromSnapshot(await db.doc('articles/$id').get())];
        final names = {'a1': 'Gündem', 'a7': 'Ekonomi', 'a4': 'Teknoloji', 'a3': 'Futbol'};
        await _shot(
          tester,
          only,
          _app(
            Scaffold(
              appBar: AppBar(title: const Text('Haber Akışı')),
              body: ListView.separated(
                itemCount: list.length,
                separatorBuilder: (_, _) => const Divider(height: 1),
                itemBuilder: (context, i) => VerifiedStoryCard(article: list[i], categoryName: names[list[i].id]!, onTap: () {}),
              ),
            ),
          ),
        );
      // ── Canlı veri: PROMO_LIVE=live.json (sunucudaki gerçek doğrulanmış olaylar), PROMO_IMAGES=images.json ──
      // Alt menü sekmeleri RootShell içinde (ör. 56-nav-quakes, 57-nav-markets, 58-nav-library)
      case final String n when n.contains('-nav-'):
        final key = n.split('-nav-').last;
        await _shot(tester, only, _app(RootShell(settings: settings, repository: repo), dark: true), after: (t) async {
          await t.tap(find.byKey(ValueKey('nav-$key')).first);
          await _settle(t);
        });
      case '55-son-dakika-sekme':
        await _shot(tester, only, _app(RootShell(settings: settings, repository: repo), dark: true), after: (t) async {
          await t.tap(find.byKey(const ValueKey('nav-breaking')));
          await _settle(t);
        });
      case '50-canli-akis':
        await _shot(tester, only, _app(RootShell(settings: settings, repository: repo), dark: true));
      case '51-canli-detay' || '52-canli-detay-alt' || '53-canli-detay-2' || '54-canli-akis-liste':
        await repo.watchCategories().first;
        final ids = _liveIds;
        if (only == '54-canli-akis-liste') {
          final list = [for (final id in ids.take(6)) ArticlesRecord.fromSnapshot(await db.doc('articles/$id').get())];
          await _shot(
            tester,
            only,
            _app(
              Scaffold(
                appBar: AppBar(title: const Text('Haber Akışı')),
                body: ListView.separated(
                  itemCount: list.length,
                  separatorBuilder: (_, _) => const Divider(height: 1),
                  itemBuilder: (context, i) => VerifiedStoryCard(article: list[i], categoryName: 'Gündem', onTap: () {}),
                ),
              ),
            ),
          );
          break;
        }
        final pick = int.tryParse(Platform.environment['PROMO_PICK'] ?? '') ?? (only == '53-canli-detay-2' ? 1 : 0);
        final a = ArticlesRecord.fromSnapshot(await db.doc('articles/${ids[pick]}').get());
        await _shot(tester, only, _app(ArticleDetailPage(article: a, repository: repo)), after: only != '52-canli-detay-alt'
            ? null
            : (t) async {
                await t.drag(find.byKey(const ValueKey('article-detail')), const Offset(0, -700));
                await _settle(t);
              });
      // Karşılama sahnesi: günün dört saati (05–12 · 12–18 · 18–22 · 22–05)
      case '60-sahneler':
        await _shot(
          tester,
          only,
          _app(
            Scaffold(
              body: ListView(
                children: [
                  for (final h in [8, 14, 19, 23])
                    Padding(
                      padding: const EdgeInsets.only(bottom: 8),
                      child: GreetingHero(now: DateTime(2026, 12, 14, h), showWeather: false),
                    ),
                ],
              ),
            ),
            dark: true,
          ),
        );
      case '41-detay-v2':
        await repo.watchCategories().first;
        final a1 = ArticlesRecord.fromSnapshot(await db.doc('articles/a1').get());
        await _shot(tester, only, _app(ArticleDetailPage(article: a1, repository: repo)));
      case '42-detay-kaynaklar':
        await repo.watchCategories().first;
        final a1 = ArticlesRecord.fromSnapshot(await db.doc('articles/a1').get());
        await _shot(tester, only, _app(ArticleDetailPage(article: a1, repository: repo)), after: (t) async {
          await t.drag(find.byKey(const ValueKey('article-detail')), const Offset(0, -1100));
          await _settle(t);
        });
      case '20-olay-dosyasi':
        await repo.watchCategories().first;
        final a1 = ArticlesRecord.fromSnapshot(await db.doc('articles/a1').get());
        await _shot(tester, only, _app(StoryPage(article: a1, repository: repo)));
      case '21-pano-alt':
        await _shot(tester, only, _app(RootShell(settings: settings, repository: repo)), after: (t) async {
          await t.drag(find.byKey(const ValueKey('today-page')), const Offset(0, -700));
          await _settle(t);
        });
      case '22-kitaplik':
        await _shot(tester, only, _app(const LibraryPage()));
      case '23-pano-duzeni':
        await _shot(tester, only, _app(HomeLayoutPage(settings: settings)));
      case '24-arama-suzgec':
        await _shot(tester, only, _app(SearchPage(settings: settings, repository: repo)), after: (t) async {
          await t.enterText(find.byType(TextField), 'altın');
          await t.pump(const Duration(milliseconds: 600));
          await _settle(t);
        });
      case '19-ipad':
        // PROMO_W=1180 PROMO_H=820 ile (iPad Air yatay)
        await _shot(tester, only, _app(RootShell(settings: settings, repository: repo)));
      default:
        throw ArgumentError('Bilinmeyen ekran: $only');
    }
    debugPrint('[PROMO] $only bitti (${sw.elapsedMilliseconds} ms)');
    // Doğrudan çık: testin kapanışı (ağacın sökülmesi) bu ortamda dakikalar sürüyor.
    // Not: testWidgets gövdesi sahte zaman bölgesinde çalışır; burada Future.delayed BEKLENMEZ (asla dönmez).
    exit(0);
  });
}

/// Kitaplık örnek verisi (cihazdaki SharedPreferences biçiminde): kaydedilenler, okuma geçmişi, gizlenen kaynaklar.
Map<String, Object> _libraryPrefs() {
  const img = 'https://gorsel.local';
  final now = DateTime.now();
  Map<String, Object> e(String id, String title, String source, String logo, String image, int pubMin, DateTime at) => {
    'id': id,
    't': title,
    'u': 'https://ornek.local/$id',
    if (image.isNotEmpty) 'i': image,
    'src': source,
    'l': logo,
    'p': now.subtract(Duration(minutes: pubMin)).millisecondsSinceEpoch,
    'at': at.millisecondsSinceEpoch,
  };
  final a1 = e('a1', 'Şehir içi ulaşımda yeni dönem: kart yerine telefonla geçiş bugün başladı', 'Haber Ajansı',
      '$img/logo-a.png', '$img/haber-sehir.jpg', 6, now.subtract(const Duration(minutes: 3)));
  final a2 = e('a2', 'Piyasalarda gün sonu: altın yükselişini sürdürdü, kurlar yatay seyretti', 'Ekonomi Gazetesi',
      '$img/logo-b.png', '$img/haber-ekonomi.jpg', 22, now.subtract(const Duration(minutes: 15)));
  final a3 = e('a3', 'Ligde haftanın maçı nefes kesti: üç puan uzatma dakikalarında geldi', 'Spor Servisi',
      '$img/logo-c.png', '$img/haber-futbol.jpg', 48, now.subtract(const Duration(minutes: 40)));
  final a4 = e('a4', 'Yerli yazılım girişimi yeni yatırım turunu tamamladı', 'Teknoloji Masası', '$img/logo-a.png',
      '$img/haber-teknoloji.jpg', 75, now.subtract(const Duration(hours: 2)));
  final a6 = e('a6', 'Araştırma: düzenli yürüyüş uyku kalitesini belirgin biçimde artırıyor', 'Bilim Bülteni',
      '$img/logo-b.png', '', 130, now.subtract(const Duration(days: 1, hours: 2)));
  final a7 = e('a7', 'Altın fiyatları haftaya rekorla başladı: gram altında yeni zirve', 'Ekonomi Gazetesi',
      '$img/logo-b.png', '$img/haber-altin.jpg', 160, now.subtract(const Duration(days: 1, hours: 5)));
  // PROMO_LIVE: kitaplık sunucudaki gerçek doğrulanmış olaylarla (yapay zekâ başlığı + lisanslı görsel)
  final livePath = Platform.environment['PROMO_LIVE'];
  if (livePath != null) {
    final live = (jsonDecode(File(livePath).readAsStringSync()) as List).cast<Map>().where((m) => m['visual'] != null && m['ai_title'] != null).toList();
    int ms(Object? v) => v is Map && v['__ts'] is int ? v['__ts'] as int : now.millisecondsSinceEpoch;
    Map<String, Object> le(Map m, int i) => {
      'id': m['__id'] as String,
      't': m['ai_title'] as String,
      'u': (m['original_url'] ?? '') as String,
      'i': ((m['visual'] as Map)['url'] ?? '') as String,
      'src': (m['source_name'] ?? '') as String,
      'p': ms(m['published_at']),
      'at': now.subtract(Duration(minutes: 5 + i * 37)).millisecondsSinceEpoch,
      'x': {
        'ai_title': m['ai_title'],
        if (m['brief'] is Map) 'brief': {'text': (m['brief'] as Map)['text'], 'n': (m['brief'] as Map)['n']},
        'visual': m['visual'],
      },
    };
    final entries = [for (final (i, m) in live.take(5).indexed) le(m, i)];
    return {
      'flutter.library_saved': jsonEncode(entries),
      'flutter.library_history': jsonEncode(entries.reversed.toList()),
      'flutter.library_muted_sources': <String>[],
    };
  }
  return {
    'flutter.library_saved': jsonEncode([a1, a7, a4, a6]),
    'flutter.library_history': jsonEncode([a3, a2, a4, a6, a7]),
    'flutter.library_muted_sources': ['Magazin Dünyası', 'Tık Haber'],
  };
}

/// İnternet yokmuş gibi: ağdan çekme hata verir, önbellekten (burada sahte veritabanından) okuma çalışır.
class _OfflineRepo extends NewsRepository {
  const _OfflineRepo(FakeFirebaseFirestore db) : super(firestore: db);

  @override
  Future<ArticlePage> fetchArticles({
    CategoriesRecord? category,
    DocumentSnapshot<Map<String, dynamic>>? startAfter,
    int pageSize = 20,
    bool fromCache = false,
  }) {
    if (!fromCache) return Future.error(StateError('çevrimdışı'));
    return super.fetchArticles(category: category, startAfter: startAfter, pageSize: pageSize);
  }
}

Widget _app(Widget home, {bool dark = false}) => MaterialApp(
  debugShowCheckedModeBanner: false,
  // PROMO_DARK=1: tüm ekranlar koyu (1.1.1 varsayılanı)
  // PROMO_DARK=0 her şeyi açık yapar (kalite denetimi); 1 her şeyi koyu
  theme: Platform.environment['PROMO_DARK'] == '0' ? AppTheme.light() : dark || Platform.environment['PROMO_DARK'] == '1' ? AppTheme.dark() : AppTheme.light(),
  locale: const Locale('tr'),
  supportedLocales: AppSettings.supportedLocales,
  localizationsDelegates: const [
    GlobalMaterialLocalizations.delegate,
    GlobalWidgetsLocalizations.delegate,
    GlobalCupertinoLocalizations.delegate,
  ],
  // PROMO_TEXT=1.3 gibi: sistem yazı boyutu (erişilebilirlik denetimi)
  builder: (context, child) {
    final f = double.tryParse(Platform.environment['PROMO_TEXT'] ?? '');
    if (f == null) return child!;
    return MediaQuery(data: MediaQuery.of(context).copyWith(textScaler: TextScaler.linear(f)), child: child!);
  },
  home: home,
);

/// Ekranı kurar, yerleşmesini bekler ve PNG yazar.
Future<void> _shot(
  WidgetTester tester,
  String name,
  Widget app, {
  Future<void> Function(WidgetTester)? after,
}) async {
  tester.view.devicePixelRatio = _dpr;
  tester.view.physicalSize = _screen * _dpr;
  addTearDown(tester.view.reset);

  await tester.pumpWidget(RepaintBoundary(key: _captureKey, child: app));
  await _settle(tester);
  if (after != null) await after(tester);
  // Görseller yerel dosyadan okunup çözülsün: gerçek I/O yalnızca runAsync içinde ilerler, çizim ise
  // kare başına olur → ikisi dönüşümlü çalıştırılır.
  for (var i = 0; i < 12; i++) {
    await tester.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 80)));
    await tester.pump(const Duration(milliseconds: 100));
  }

  debugPrint('[PROMO]   · $name yakalanıyor');
  final boundary = _captureKey.currentContext!.findRenderObject()! as RenderRepaintBoundary;
  final image = await boundary.toImage(pixelRatio: _dpr);
  final bytes = await image.toByteData(format: ui.ImageByteFormat.png);
  File('$_outDir/$name.png').writeAsBytesSync(bytes!.buffer.asUint8List());
  image.dispose();
  debugPrint('[PROMO]   · $name yazıldı');
  // Ağ/akış hataları (eklentisiz ortam) görüntüyü engellemesin
  tester.takeException();
}

/// pumpAndSettle sonsuz animasyonlarda takılır; sabit sayıda kare yeterli.
Future<void> _settle(WidgetTester tester) async {
  for (var i = 0; i < 8; i++) {
    await tester.pump(const Duration(milliseconds: 120));
  }
}

/// Ayarlar ekranı konum iznini sorar; test ortamında eklenti yok → "izin verildi" döndürülür.
void _mockPlugins() {
  TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(
    const MethodChannel('flutter.baseflow.com/geolocator'),
    (call) async => call.method == 'checkPermission' ? 2 : null, // 2 = whileInUse
  );
}

// ── Fontlar ────────────────────────────────────────────────────────────────
/// Test ortamı varsayılan olarak kutu font kullanır; Flutter SDK'nın Roboto ve Material simgelerini yükler.
Future<void> _loadFonts() async {
  final root = Platform.environment['FLUTTER_ROOT'] ??
      File(Platform.resolvedExecutable).parent.parent.parent.parent.path;
  final dir = Directory('$root/bin/cache/artifacts/material_fonts');
  if (!dir.existsSync()) {
    throw StateError('Font klasörü bulunamadı: ${dir.path} (FLUTTER_ROOT tanımlayın)');
  }
  Future<void> load(String family, List<String> files) async {
    final loader = FontLoader(family);
    for (final f in files) {
      final file = File('${dir.path}/$f');
      if (file.existsSync()) loader.addFont(Future.value(file.readAsBytesSync().buffer.asByteData()));
    }
    await loader.load();
  }

  await load('Roboto', [
    'Roboto-Regular.ttf',
    'Roboto-Medium.ttf',
    'Roboto-Bold.ttf',
    'Roboto-Black.ttf',
    'Roboto-Light.ttf',
    'Roboto-Italic.ttf',
  ]);
  await load('MaterialIcons', ['MaterialIcons-Regular.otf']);
  // Uygulamanın başlık yazı tipi (pubspec fonts) — testte kendiliğinden yüklenmez
  final serif = FontLoader('Newsreader');
  for (final w in ['500', '600', '700']) {
    final f = File('assets/fonts/Newsreader-$w.ttf');
    if (f.existsSync()) serif.addFont(Future.value(f.readAsBytesSync().buffer.asByteData()));
  }
  await serif.load();
}

// ── Görseller ──────────────────────────────────────────────────────────────
Map<String, String> _localImages() {
  final path = Platform.environment['PROMO_IMAGES'];
  if (path == null) {
    // Varsayılan: depodaki telifsiz çizimler (tool/promo/images) → https://gorsel.local/<dosya>
    final dir = Directory('tool/promo/images');
    if (!dir.existsSync()) return const {};
    return {
      for (final f in dir.listSync().whereType<File>())
        'https://gorsel.local/${f.uri.pathSegments.last}': f.absolute.path,
    };
  }
  return (jsonDecode(File(path).readAsStringSync()) as Map).cast<String, String>();
}

/// Uygulamanın görsel önbelleği yerine: URL → yerel dosya.
class _FileCache implements BaseCacheManager {
  _FileCache(this.files);

  final Map<String, String> files;

  @override
  Stream<FileResponse> getFileStream(
    String url, {
    String? key,
    Map<String, String>? headers,
    bool withProgress = false,
  }) async* {
    final path = files[url];
    if (path == null) return;
    yield FileInfo(const fs.LocalFileSystem().file(path), FileSource.Cache, DateTime.now().add(const Duration(days: 1)), url);
  }

  @override
  dynamic noSuchMethod(Invocation invocation) =>
      throw UnimplementedError('${invocation.memberName} tanıtım görseli aracında kullanılmıyor');
}

class _FixedWeather extends WeatherService {
  @override
  Future<Weather?> current({Locale? locale}) async =>
      Weather(place: _city, temperature: 19, symbol: 'partlycloudy_day');
}

/// Sunucunun yazdığı arama anahtarları: kelimelerin 3–10 harflik ön ekleri (katlanmış).
List<String> _keywords(String text) => {
  for (final w in foldForSearch(text).split(' '))
    for (var n = 3; n <= w.length && n <= 10; n++) w.substring(0, n),
}.toList();

// ── Sahte veri ─────────────────────────────────────────────────────────────
/// Gerçek haber/yayıncı/oyuncu adı KULLANILMAZ (telif ve kişilik hakkı): hepsi temsilidir.
Future<void> _seed(FakeFirebaseFirestore db) async {
  const categories = [
    ('son-dakika', 'Son Dakika', 'bolt', 0, 'breaking'),
    ('gundem', 'Gündem', 'newspaper', 1, ''),
    ('ekonomi', 'Ekonomi', 'trending_up', 2, ''),
    ('futbol', 'Futbol', 'sports_soccer', 3, ''),
    ('dunya', 'Dünya', 'public', 4, ''),
    ('teknoloji', 'Teknoloji', 'devices', 5, ''),
    ('saglik', 'Sağlık', 'health', 6, ''),
    ('bilim', 'Bilim', 'science', 7, ''),
    ('kultur-sanat', 'Kültür-Sanat', 'palette', 8, ''),
    ('otomobil', 'Otomobil', 'car', 9, ''),
    ('basketbol', 'Basketbol', 'sports_basketball', 10, ''),
    ('seyahat', 'Seyahat', 'flight', 11, ''),
  ];
  for (final (id, name, icon, order, special) in categories) {
    await db.doc('categories/$id').set({
      'name': name,
      'name_en': name,
      'icon_name': icon,
      'order_index': order,
      'special': special,
      'placeholder_image_url': '',
    });
  }

  final now = DateTime.now();
  const img = 'https://gorsel.local';
  final articles = <(String, String, String, String, String, int, bool)>[
    (
      'a1',
      'Şehir içi ulaşımda yeni dönem: kart yerine telefonla geçiş bugün başladı',
      'Uygulamalı geçiş sistemi ilk etapta üç hatta devreye alındı; yıl sonunda tüm ağa yayılacak.',
      '$img/haber-sehir.jpg',
      'gundem',
      6,
      true,
    ),
    (
      'a2',
      'Piyasalarda gün sonu: altın yükselişini sürdürdü, kurlar yatay seyretti',
      '',
      '$img/haber-ekonomi.jpg',
      'ekonomi',
      22,
      true,
    ),
    (
      'a3',
      'Ligde haftanın maçı nefes kesti: üç puan uzatma dakikalarında geldi',
      '',
      '$img/haber-futbol.jpg',
      'futbol',
      48,
      true,
    ),
    (
      'a4',
      'Yerli yazılım girişimi yeni yatırım turunu tamamladı',
      '',
      '$img/haber-teknoloji.jpg',
      'teknoloji',
      75,
      false,
    ),
    (
      'a5',
      'Basketbolda derbi öncesi kadro açıklandı',
      '',
      '$img/haber-basketbol.jpg',
      'basketbol',
      96,
      false,
    ),
    (
      'a7',
      'Altın fiyatları haftaya rekorla başladı: gram altında yeni zirve',
      '',
      '$img/haber-altin.jpg',
      'ekonomi',
      160,
      true,
    ),
    (
      'a6',
      'Araştırma: düzenli yürüyüş uyku kalitesini belirgin biçimde artırıyor',
      '',
      '',
      'bilim',
      130,
      false,
    ),
  ];
  const sources = [
    ('Haber Ajansı', '$img/logo-a.png'),
    ('Ekonomi Gazetesi', '$img/logo-b.png'),
    ('Spor Servisi', '$img/logo-c.png'),
    ('Teknoloji Masası', '$img/logo-a.png'),
    ('Spor Servisi', '$img/logo-c.png'),
    ('Ekonomi Gazetesi', '$img/logo-b.png'),
    ('Bilim Bülteni', '$img/logo-b.png'),
  ];
  for (var i = 0; i < articles.length; i++) {
    final (id, title, summary, image, cat, minutesAgo, breaking) = articles[i];
    final (source, logo) = sources[i];
    final at = now.subtract(Duration(minutes: minutesAgo));
    await db.doc('articles/$id').set({
      'title': title,
      'summary': summary,
      'image_url': image,
      'original_url': 'https://ornek.local/$id',
      'source_name': source,
      'source_logo_url': logo,
      'category_id': db.doc('categories/$cat'),
      'published_at': Timestamp.fromDate(at),
      'content_hash': id,
      'search_keywords': _keywords('$title $source'),
      if (breaking) 'breaking_at': Timestamp.fromDate(at),
      if (id == 'a1') 'also_by': ['Haber Ajansı', 'Şehir Gazetesi', 'Ulusal TV', 'Yerel Haber'],
      if (id == 'a1') 'cities': ['izmir'],
      if (id == 'a1') 'story_id': 'a1',
      if (id == 'a1')
        'story_items': [
          {'id': 'a1', 's': 'Haber Ajansı', 't': title, 'ms': at.millisecondsSinceEpoch},
          {'id': 'a1b', 's': 'Ulusal TV', 't': 'Telefonla geçiş dönemi başladı: ilk gün 120 bin yolcu', 'ms': at.add(const Duration(minutes: 8)).millisecondsSinceEpoch},
          {'id': 'a1c', 's': 'Şehir Gazetesi', 't': 'Kartsız ulaşım bugün başladı, ilk gün 135 bin yolcu kullandı', 'ms': at.add(const Duration(minutes: 15)).millisecondsSinceEpoch},
          {'id': 'a1d', 's': 'Yerel Haber', 't': 'Ulaşımda yeni sistem: üç hatta telefonla geçiş', 'ms': at.add(const Duration(minutes: 21)).millisecondsSinceEpoch},
        ],
      if (id == 'a1') 'story_conflict': {'bin': ['120', '135']},
      if (id == 'a7') 'also_by': ['Ekonomi Gazetesi', 'Finans Servisi', 'Haber Ajansı'],
      // 1.1.0: editör özeti (sunucu: editor-ozet.js; yayıncı başlıklarından kendi cümleleriyle)
      if (id == 'a1')
        'brief': {
          'text': 'İzmir\'de toplu ulaşımda kartsız dönem bugün başladı. Yolcular artık üç hatta telefonlarını '
              'okutarak geçiş yapabiliyor. Yayıncılar ilk gün kullanan yolcu sayısını farklı veriyor: kaynaklara göre '
              '120 bin ile 135 bin arasında.',
          'points': ['Telefonla geçiş şimdilik üç hatta geçerli', 'İlk gün kullanan yolcu sayısı kaynaklara göre 120–135 bin', 'Kartla geçiş de sürüyor'],
          'why': 'Kent içinde her gün toplu ulaşım kullananların biniş şeklini doğrudan değiştiriyor.',
          'n': 4,
          'srcs': ['Haber Ajansı', 'Ulusal TV', 'Şehir Gazetesi', 'Yerel Haber'],
          'at': Timestamp.fromDate(at.add(const Duration(minutes: 30))),
        },
      // 1.2 taslağı: doğrulanmış olay (yapay zekâ başlığı, doğrulama, telifsiz görsel)
      ...?{
        'a1': {
          'ai_title': 'İzmir\'de toplu ulaşımda kartsız dönem başladı',
          'verify': {'score': 92, 'groups': 4, 'agencies': 1, 'notes': ['4 bağımsız güvenilir yayıncı', 'ajans/kamu kaynağı']},
          'visual': {'url': '$img/haber-sehir.jpg', 'kind': 'pexels', 'credit': 'Deniz Kaya / Pexels'},
        },
        'a7': {
          'ai_title': 'Gram altın haftanın ilk gününde yeni zirveyi gördü',
          'verify': {'score': 86, 'groups': 3, 'agencies': 1, 'notes': []},
          'visual': {'url': '$img/haber-altin.jpg', 'kind': 'wikimedia', 'credit': 'Wikimedia Commons', 'license': 'CC BY-SA 4.0'},
          'brief': {
            'text': 'Gram altın haftaya yükselişle başladı ve yeni bir zirve gördü. Yayıncılar, küresel belirsizliklerin değerli metallere talebi artırdığını aktarıyor.',
            'points': ['Gram altında yeni zirve', 'Ons altın da yükselişte'],
            'why': 'Birikimini altında tutanların varlık değerini doğrudan etkiliyor.',
            'n': 3,
            'srcs': ['Ekonomi Gazetesi', 'Finans Servisi', 'Haber Ajansı'],
          },
        },
        'a3': {
          'ai_title': 'Haftanın maçında galibiyet uzatmada geldi',
          'verify': {'score': 80, 'groups': 3, 'agencies': 1, 'notes': []},
          'visual': {'url': '$img/haber-futbol.jpg', 'kind': 'pexels', 'credit': 'Mert Aydın / Pexels'},
          'brief': {'text': 'Ligin zirve yarışını ilgilendiren karşılaşmada üç puanı getiren gol uzatma dakikalarında geldi. Sonuçla puan farkı ikiye indi.', 'n': 3},
        },
        'a4': {
          'ai_title': 'Yerli yazılım girişimi yeni yatırım aldı',
          'verify': {'score': 84, 'groups': 4, 'agencies': 0, 'notes': []},
          'visual': {'url': '$img/haber-teknoloji.jpg', 'kind': 'pexels', 'credit': 'Ece Demir / Pexels'},
          'brief': {'text': 'Türkiye merkezli bir yazılım girişimi yeni yatırım turunu tamamladı. Şirket, kaynağı yurt dışı büyümesinde kullanacağını açıkladı.', 'n': 4},
        },
      }[id],
      if (id == 'a7')
        'summary': 'Gram altın haftanın ilk işlem gününde yeni zirveyi gördü. Uzmanlar küresel belirsizliklerin '
            'değerli metallere talebi artırdığını belirtiyor.',
    });
  }

  await _seedLive(db);

  // 1.0.5: yapay zekâ editörünün seçimi (sunucu: gundem-rapor.js → app_config/gundem)
  await db.doc('app_config/gundem').set({
    'updated_ms': now.millisecondsSinceEpoch,
    'items': [
      {'id': 'a1', 'title': articles[0].$2, 'url': 'https://ornek.local/a1', 'source': 'Haber Ajansı', 'sources': 4, 'category_id': 'gundem', 'onem': 86, 'dogruluk': 78},
      {'id': 'a7', 'title': articles[5].$2, 'url': 'https://ornek.local/a7', 'source': 'Ekonomi Gazetesi', 'sources': 3, 'category_id': 'ekonomi', 'onem': 81, 'dogruluk': 74},
      {'id': 'a4', 'title': articles[3].$2, 'url': 'https://ornek.local/a4', 'source': 'Teknoloji Masası', 'sources': 2, 'category_id': 'teknoloji', 'onem': 76, 'dogruluk': 70},
    ],
  });

  for (final (id, name, short, colors) in const [
    ('yesil-fk', 'Yeşil FK', 'YFK', ['#1b8f4a', '#ffffff']),
    ('mavi-sk', 'Mavi SK', 'MSK', ['#1d4ed8', '#ffffff']),
  ]) {
    await db.doc('football_teams/$id').set({'name': name, 'short': short, 'colors': colors, 'active': true});
  }

  await db.doc('matches/9001').set({
    'fixture_id': 9001,
    'kickoff': Timestamp.fromDate(now.subtract(const Duration(minutes: 67))),
    'status': {'short': '2H', 'elapsed': 67},
    'league': {'id': 1, 'name': 'Süper Lig', 'round': '13. Hafta'},
    'home': {'id': 'yesil-fk', 'name': 'Yeşil FK', 'short': 'YFK', 'colors': ['#1b8f4a', '#ffffff']},
    'away': {'id': 'mavi-sk', 'name': 'Mavi SK', 'short': 'MSK', 'colors': ['#1d4ed8', '#ffffff']},
    'goals': {'home': 2, 'away': 1},
    'goal_events': [
      {'minute': 21, 'extra': 0, 'team_id': 'yesil-fk', 'player': 'A. Yılmaz', 'detail': 'Normal Goal'},
      {'minute': 39, 'extra': 0, 'team_id': 'mavi-sk', 'player': 'C. Şahin', 'detail': 'Normal Goal'},
      {'minute': 58, 'extra': 0, 'team_id': 'yesil-fk', 'player': 'M. Arslan', 'detail': 'Penalty'},
    ],
    'team_ids': ['yesil-fk', 'mavi-sk'],
    'is_live': true,
    'is_finished': false,
  });

  await db.doc('matches/9002').set({
    'fixture_id': 9002,
    'kickoff': Timestamp.fromDate(now.subtract(const Duration(minutes: 41))),
    'status': {'short': '1H', 'elapsed': 41},
    'league': {'id': 1, 'name': 'Süper Lig', 'round': '13. Hafta'},
    'home': {'id': 'sari-sk', 'name': 'Sarı SK', 'short': 'SSK', 'colors': ['#f2c200', '#1a1a1a']},
    'away': {'id': 'kirmizi-spor', 'name': 'Kırmızı Spor', 'short': 'KRS', 'colors': ['#c62828', '#ffffff']},
    'goals': {'home': 0, 'away': 1},
    'goal_events': [
      {'minute': 28, 'extra': 0, 'team_id': 'kirmizi-spor', 'player': 'E. Demir', 'detail': 'Normal Goal'},
    ],
    'team_ids': ['sari-sk', 'kirmizi-spor'],
    'is_live': true,
    'is_finished': false,
  });

  await db.doc('market/latest').set({
    'items': [
      {'id': 'usdtry', 'label': 'Dolar', 'unit': '₺', 'value': 42.185, 'change_pct': 0.21, 'decimals': 4},
      {'id': 'eurtry', 'label': 'Euro', 'unit': '₺', 'value': 48.732, 'change_pct': -0.12, 'decimals': 4},
      {'id': 'gram_gold', 'label': 'Gram Altın', 'unit': '₺', 'value': 5612.4, 'change_pct': 0.84, 'decimals': 2},
      {'id': 'gold_oz', 'label': 'Ons Altın', 'unit': r'$', 'value': 4138.25, 'change_pct': 0.56, 'decimals': 2},
    ],
    'source': 'Döviz: TCMB gösterge kurları · Altın: Truncgil Finans',
    'source_updated': '15:30',
    'updated_at': Timestamp.fromDate(now),
  });

  // 1.1.0: Piyasalar sekmesi grafikleri (14 gün, saatlik) — deterministik örnek eğri
  final hist = <String, List<Map<String, Object>>>{};
  for (final (id, base, amp, drift) in const [('usdtry', 41.6, 0.12, 0.6), ('eurtry', 48.9, 0.25, -0.3), ('gram_gold', 5420.0, 60.0, 190.0), ('gold_oz', 4040.0, 35.0, 95.0)]) {
    hist[id] = [
      for (var h = 14 * 24; h >= 0; h -= 2)
        {
          't': now.subtract(Duration(hours: h)).millisecondsSinceEpoch,
          'v': base + drift * (1 - h / (14 * 24)) + amp * math.sin(h / 9) + amp * 0.4 * math.sin(h / 2.3),
        },
    ];
  }
  await db.doc('market/history').set({'series': hist});

  // 1.1.0: Deprem sekmesi (son 24 saat)
  final quakes = [
    ('q1', 4.6, 'Sındırgı (Balıkesir)', 38, 10.2),
    ('q2', 3.4, 'Ege Denizi - Gökçeada açıkları', 74, 14.8),
    ('q3', 3.1, 'Kovancılar (Elazığ)', 125, 7.1),
    ('q4', 3.8, 'Akdeniz - Kaş açıkları (Antalya)', 260, 22.4),
    ('q5', 3.0, 'Simav (Kütahya)', 410, 5.9),
    ('q6', 3.2, 'Yüreğir (Adana)', 655, 9.3),
  ];
  await db.doc('quakes/latest').set({
    'provider': 'AFAD',
    'hours': 24,
    'items': [
      for (final (id, mag, place, minAgo, depth) in quakes)
        {'id': id, 'mag': mag, 'place': place, 'time_ms': now.subtract(Duration(minutes: minAgo)).millisecondsSinceEpoch, 'depth': depth, 'source': 'AFAD'},
    ],
  });

  // 1.1.0: Skorlar sekmesi — bugün başlayacak ve biten maçlar
  final dayStart = DateTime(now.year, now.month, now.day);
  for (final (id, h, status, hs, as_, home, away, live, fin) in [
    (9003, 20, 'NS', 0, 0, ('lacivert-fk', 'Lacivert FK', 'LFK', '#1e3a8a'), ('turuncu-sk', 'Turuncu SK', 'TSK', '#ea580c'), false, false),
    (9004, 13, 'FT', 3, 0, ('mor-spor', 'Mor Spor', 'MOR', '#7c3aed'), ('gri-fk', 'Gri FK', 'GFK', '#6b7280'), false, true),
  ]) {
    await db.doc('matches/$id').set({
      'fixture_id': id,
      'kickoff': Timestamp.fromDate(dayStart.add(Duration(hours: h))),
      'status': {'short': status, 'elapsed': fin ? 90 : null},
      'league': {'id': 1, 'name': 'Süper Lig', 'round': '13. Hafta'},
      'home': {'id': home.$1, 'name': home.$2, 'short': home.$3, 'colors': [home.$4, '#ffffff']},
      'away': {'id': away.$1, 'name': away.$2, 'short': away.$3, 'colors': [away.$4, '#ffffff']},
      'goals': {'home': hs, 'away': as_},
      'goal_events': const [],
      'team_ids': [home.$1, away.$1],
      'is_live': live,
      'is_finished': fin,
    });
  }

  final notifications = [
    ('n1', 'SON DAKİKA', 'Şehir içi ulaşımda yeni dönem: kart yerine telefonla geçiş', 'news_son-dakika', 'breaking_news', 'article', 6),
    ('n2', 'Sabah Bülteni', '• Ulaşımda yeni dönem\n• Altın yükselişini sürdürdü\n• Ligde haftanın maçı nefes kesti', 'bulletin', 'news', 'article', 190),
    ('n3', 'GOL! Yeşil FK 2-1 Mavi SK', "58' M. Arslan (pen.)", 'team_yesil-fk', 'goal_alert', 'match', 9),
    ('n4', '3 yeni haber', 'Ekonomi: Altın yükselişini sürdürdü\nTeknoloji: Yerli girişim yatırım aldı', 'news_ekonomi', 'news', 'article', 65),
  ];
  for (final (id, title, body, topic, channel, type, minutesAgo) in notifications) {
    await db.doc('notifications/$id').set({
      'topics': [topic],
      'type': type,
      'title': title,
      'body': body,
      'article_title': type == 'article' ? body.split('\n').first : '',
      'source': 'Haber Ajansı',
      'url': 'https://ornek.local/$id',
      'category_id': topic.startsWith('news_') ? topic.substring(5) : '',
      'channel': channel,
      'fixture_id': type == 'match' ? 9001 : '',
      'sent_at': Timestamp.fromDate(now.subtract(Duration(minutes: minutesAgo))),
    });
  }
}

// ── Canlı veri (yalnız tanıtım/inceleme ekranı için; uygulamaya girmez) ──
final _liveIds = <String>[];

Object? _liveValue(Object? v, FakeFirebaseFirestore db) {
  if (v is Map) {
    if (v.containsKey('__ts')) return Timestamp.fromMillisecondsSinceEpoch(v['__ts'] as int);
    if (v.containsKey('__ref')) return db.doc(v['__ref'] as String);
    return {for (final e in v.entries) e.key as String: _liveValue(e.value, db)};
  }
  if (v is List) return [for (final x in v) _liveValue(x, db)];
  return v;
}

Future<void> _seedLive(FakeFirebaseFirestore db) async {
  final path = Platform.environment['PROMO_LIVE'];
  if (path == null) return;
  // Örnek doğrulanmış olaylar canlı akışa karışmasın.
  for (final id in ['a1', 'a3', 'a4', 'a7']) {
    await db.doc('articles/$id').update({'verified': false});
  }
  final names = {'spor': 'Spor', 'dunya': 'Dünya', 'ekonomi': 'Ekonomi', 'son-dakika': 'Son Dakika'};
  for (final e in names.entries) {
    final c = await db.doc('categories/${e.key}').get();
    if (!c.exists) {
      await db.doc('categories/${e.key}').set({'name': e.value, 'name_en': e.value, 'icon_name': 'newspaper', 'order_index': 20, 'special': '', 'placeholder_image_url': ''});
    }
  }
  final list = (jsonDecode(File(path).readAsStringSync()) as List).cast<Map>();
  for (final raw in list) {
    final id = raw['__id'] as String;
    final data = (_liveValue(raw, db) as Map<String, Object?>)..remove('__id');
    await db.doc('articles/$id').set(data);
    _liveIds.add(id);
  }
}

/// Örnek deprem/piyasa yerine gerçek veri (_seed'in en sonunda; PROMO_LIVE_DOCS = {"quakes/latest": {...}, ...}).
Future<void> _seedLiveDocs(FakeFirebaseFirestore db) async {
  // Gerçek deprem ve piyasa verisi (PROMO_LIVE_DOCS = {"quakes/latest": {...}, ...})
  final docsPath = Platform.environment['PROMO_LIVE_DOCS'];
  if (docsPath != null) {
    final docs = (jsonDecode(File(docsPath).readAsStringSync()) as Map).cast<String, Object?>();
    for (final e in docs.entries) {
      await db.doc(e.key).set((_liveValue(e.value, db) as Map).cast<String, Object?>());
    }
  }
}
