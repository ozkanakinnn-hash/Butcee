import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:fake_cloud_firestore/fake_cloud_firestore.dart';
import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/app_settings.dart';
import 'package:haber_akisi/backend/news_repository.dart';
import 'package:haber_akisi/backend/schema/articles_record.dart';
import 'package:haber_akisi/backend/schema/categories_record.dart';
import 'package:haber_akisi/backend/schema/extra_records.dart';
import 'package:haber_akisi/pages/article_detail_page.dart';
import 'package:haber_akisi/pages/home_page.dart';
import 'package:haber_akisi/pages/search_page.dart';
import 'package:haber_akisi/services/library_store.dart';
import 'package:haber_akisi/theme.dart';
import 'package:haber_akisi/utils/search_text.dart';
import 'package:haber_akisi/widgets/home_highlights.dart';
import 'package:shared_preferences/shared_preferences.dart';

Widget _app(Widget home) => MaterialApp(
  theme: AppTheme.light(),
  locale: const Locale('tr'),
  supportedLocales: AppSettings.supportedLocales,
  localizationsDelegates: const [
    GlobalMaterialLocalizations.delegate,
    GlobalWidgetsLocalizations.delegate,
    GlobalCupertinoLocalizations.delegate,
  ],
  home: home,
);

Future<List<CategoriesRecord>> _categories(FakeFirebaseFirestore db, List<(String, String, String)> rows) async {
  for (final (i, r) in rows.indexed) {
    await db.doc('categories/${r.$1}').set({'name': r.$2, 'order_index': i, 'special': r.$3});
  }
  return (await db.collection('categories').orderBy('order_index').get()).docs.map(CategoriesRecord.fromSnapshot).toList();
}

void main() {
  setUp(() async {
    SharedPreferences.setMockInitialValues({});
    await LibraryStore.load();
  });

  testWidgets('haber detayı: başlık, özet, kaynaklar, kaydet ve "tamamını oku"', (tester) async {
    final a = ArticlesRecord.local(
      id: 'a1',
      title: 'Merkez Bankası faizi sabit tuttu',
      summary: 'Para Politikası Kurulu politika faizini yüzde 40 seviyesinde sabit bıraktı.',
      originalUrl: 'https://ornek.com/haber',
      sourceName: 'AA',
      publishedAt: DateTime(2026, 12, 2, 14, 0),
    );
    await tester.pumpWidget(_app(ArticleDetailPage(article: a, now: DateTime(2026, 12, 2, 14, 30))));
    await tester.pump();

    expect(find.text('Merkez Bankası faizi sabit tuttu'), findsOneWidget);
    expect(find.byKey(const ValueKey('detail-summary')), findsOneWidget);
    expect(find.textContaining('Bugün, 14.00', findRichText: true), findsOneWidget);
    // 1.1.1 (Apple 4.2.2): doğrulanmamış haberde yayıncının açıklaması/fotoğrafı GÖSTERİLMEZ, yalnız kaynağa yönlendirme
    expect(find.textContaining('yüzde 40'), findsNothing);
    expect(find.byKey(const ValueKey('detail-excerpt')), findsNothing);
    expect(find.textContaining('henüz birden çok bağımsız kaynakla doğrulanmış'), findsOneWidget);
    expect(find.text('Daha fazlası için kaynağa bakın'), findsOneWidget);
    expect(find.text('AA sitesinde, uygulama içinde'), findsOneWidget);
    expect(find.text('Bu haberi şimdilik tek yayıncı verdi.'), findsOneWidget);

    await tester.tap(find.byKey(const ValueKey('detail-save')));
    await tester.pump();
    expect(LibraryStore.instance.isSaved(a), isTrue);
  });

  testWidgets('haber detayı: editör özeti (kendi cümleleri), öne çıkanlar, neden önemli; yayıncı fotoğrafı yok', (tester) async {
    final db = FakeFirebaseFirestore();
    await db.doc('articles/b1').set({
      'title': 'Çorum\'da deprem',
      'summary': 'Yayıncının uzun açıklaması burada.',
      'image_url': 'https://ornek.com/g.jpg',
      'original_url': 'https://ornek.com/b1',
      'source_name': 'TRT Haber',
      'brief': {
        'text': 'Çorum\'da öğle saatlerinde 4,8 büyüklüğünde bir sarsıntı yaşandı; can kaybı bildirilmedi.',
        'points': ['Derinlik 7 kilometre'],
        'why': 'Bölgede artçılara karşı dikkat gerekiyor.',
        'n': 3,
        'srcs': ['TRT Haber', 'NTV', 'Hürriyet'],
      },
    });
    final a = ArticlesRecord.fromSnapshot(await db.doc('articles/b1').get());
    expect(a.brief!.points, ['Derinlik 7 kilometre']);
    await tester.pumpWidget(_app(ArticleDetailPage(article: a)));
    await tester.pump();
    expect(find.textContaining('4,8 büyüklüğünde', findRichText: true), findsOneWidget);
    expect(find.byKey(const ValueKey('detail-excerpt')), findsNothing, reason: 'özet varken yayıncı metni gösterilmez');
    expect(find.textContaining('Yayıncının uzun açıklaması'), findsNothing);
    expect(find.text('Derinlik 7 kilometre'), findsOneWidget);
    expect(find.byKey(const ValueKey('detail-why')), findsOneWidget);
    expect(find.byKey(const ValueKey('detail-source-bar')), findsOneWidget);
    expect(find.text('3 kaynak doğruladı'), findsOneWidget);
    expect(find.text('TRT Haber, NTV, Hürriyet'), findsOneWidget);
    expect(find.byKey(const ValueKey('detail-thumb')), findsNothing, reason: 'yayıncı fotoğrafı kullanılmaz');
    expect(find.text('Görsel: TRT Haber'), findsNothing);
  });

  testWidgets('haber detayı: büyük yazı boyunda taşma yok', (tester) async {
    tester.view.physicalSize = const Size(320, 640);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    AppSettings.readingScale.value = AppSettings.readingScales.last;
    addTearDown(() => AppSettings.readingScale.value = 1);
    final a = ArticlesRecord.local(id: 'p1', title: 'Uzun başlıklı bir deprem haberi', originalUrl: 'https://x/p1', sourceName: 'NTV');
    await tester.pumpWidget(_app(ArticleDetailPage(article: a)));
    await tester.pump();
    expect(tester.takeException(), isNull);
  });

  test('sekme sırası: Son Dakika, Gündem, sonra seçilen sırayla', () async {
    final db = FakeFirebaseFirestore();
    final all = await _categories(db, [
      ('ekonomi', 'Ekonomi', ''),
      ('son-dakika', 'Son Dakika', 'breaking'),
      ('spor', 'Spor', ''),
      ('gundem', 'Gündem', ''),
    ]);
    final tabs = orderTabs(all, ['spor', 'gundem', 'ekonomi', 'son-dakika', 'yok']);
    expect(tabs.map((c) => c.id), ['son-dakika', 'gundem', 'spor', 'ekonomi']);
  });

  test('editör seçimi: ilgi alanına uyanlar önce', () {
    const picks = [
      EditorPick(id: '1', title: 'a', categoryId: 'gundem'),
      EditorPick(id: '2', title: 'b', categoryId: 'ekonomi'),
      EditorPick(id: '3', title: 'c', categoryId: 'spor'),
    ];
    expect(EditorPick.forInterests(picks, ['spor', 'ekonomi'], max: 2).map((p) => p.id), ['2', '3']);
  });

  test('benzer haber anahtar kelimesi: özel isim önce, ekler atılır', () {
    expect(relatedKeyword("Fırtına İzmir'de çatıları uçurdu"), 'izmir');
    expect(relatedKeyword('enflasyon rakamları açıklandı'), 'enflasyon');
    expect(relatedKeyword('son dakika'), isNull);
  });

  testWidgets('ana ekran öne çıkanlar: bülten kartı + editörün seçimi (ilgi alanı etiketli)', (tester) async {
    final db = FakeFirebaseFirestore();
    await _categories(db, [('ekonomi', 'Ekonomi', '')]);
    await db.doc('app_config/gundem').set({
      'items': [
        {'id': 'x1', 'title': 'Yayıncı başlığı 1', 'source': 'AA', 'sources': 4, 'category_id': 'gundem', 'onem': 80},
        {'id': 'x2', 'title': 'Yayıncı başlığı 2', 'source': 'BloombergHT', 'sources': 5, 'category_id': 'ekonomi', 'onem': 77},
      ],
    });
    // 1.1.1: editörün seçimi yalnız doğrulanmış olaylardan, yapay zekâ başlığıyla
    for (final (id, cat, t, n) in [('x1', 'gundem', 'Genel haber', 4), ('x2', 'ekonomi', 'Borsa rekor kırdı', 5)]) {
      await db.doc('articles/$id').set({
        'title': 'Yayıncı $id',
        'ai_title': t,
        'source_name': id == 'x1' ? 'AA' : 'BloombergHT',
        'category_id': db.doc('categories/$cat'),
        'verified': true,
        'verified_at': Timestamp.fromDate(DateTime(2026, 12, 14, 10)),
        'brief': {'text': 'özet', 'n': n},
        'verify': {'score': 85, 'groups': n},
      });
    }
    final repo = NewsRepository(firestore: db);
    await repo.watchCategories().first; // kategori adları önbelleğe
    await tester.pumpWidget(
      _app(
        Scaffold(
          body: SingleChildScrollView(
            child: HomeHighlights(
              showBriefing: true,
              showWeather: false,
              repository: repo,
              interests: const ['ekonomi'],
              onOpenMarkets: () {},
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.byKey(const ValueKey('highlight-briefing')), findsOneWidget);
    expect(find.byKey(const ValueKey('editor-picks')), findsOneWidget);
    expect(find.text('EDİTÖRÜN SEÇİMİ'), findsOneWidget);
    expect(find.text('SENİN İÇİN · EKONOMİ'), findsOneWidget);
    // İlgi alanına uyan önce
    final y1 = tester.getTopLeft(find.text('Borsa rekor kırdı')).dy;
    final y2 = tester.getTopLeft(find.text('Genel haber')).dy;
    expect(y1, lessThan(y2));
    expect(find.byKey(const ValueKey('tile-live')), findsNothing);
  });

  testWidgets('iPad genişliğinde öne çıkanlar taşmadan çizilir', (tester) async {
    tester.view.physicalSize = const Size(2360, 1640);
    tester.view.devicePixelRatio = 2;
    addTearDown(tester.view.reset);
    final db = FakeFirebaseFirestore();
    await tester.pumpWidget(
      _app(
        Scaffold(
          body: SingleChildScrollView(
            child: HomeHighlights(
              showBriefing: true,
              showWeather: false,
              repository: NewsRepository(firestore: db),
              interests: const [],
              onOpenMarkets: () {},
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(tester.takeException(), isNull);
    expect(find.byKey(const ValueKey('tile-markets')), findsOneWidget);
  });

  test('fake firestore: haber kimlikle okunur', () async {
    final db = FakeFirebaseFirestore();
    await db.doc('articles/k1').set({'title': 'T', 'original_url': 'https://u', 'published_at': Timestamp.now()});
    final repo = NewsRepository(firestore: db);
    expect((await repo.fetchArticle('k1'))?.title, 'T');
    expect((await repo.fetchArticleByUrl('https://u'))?.id, 'k1');
  });

  test('arama süzgeçleri: kategori, kaynak, tarih', () async {
    final db = FakeFirebaseFirestore();
    final now = DateTime(2026, 12, 2, 12);
    Future<ArticlesRecord> art(String id, String cat, String src, DateTime at) async {
      await db.doc('articles/$id').set({
        'title': id,
        'source_name': src,
        'category_id': db.doc('categories/$cat'),
        'published_at': Timestamp.fromDate(at),
      });
      return ArticlesRecord.fromSnapshot(await db.doc('articles/$id').get());
    }

    final list = [
      await art('a', 'ekonomi', 'AA', now.subtract(const Duration(hours: 1))),
      await art('b', 'spor', 'NTV', now.subtract(const Duration(days: 2))),
      await art('c', 'ekonomi', 'NTV', now.subtract(const Duration(days: 5))),
    ];
    expect(filterSearchResults(list, categoryId: 'ekonomi', now: now).map((a) => a.id), ['a', 'c']);
    expect(filterSearchResults(list, source: 'NTV', now: now).map((a) => a.id), ['b', 'c']);
    expect(filterSearchResults(list, range: SearchRange.today, now: now).map((a) => a.id), ['a']);
    expect(filterSearchResults(list, range: SearchRange.days3, now: now).map((a) => a.id), ['a', 'b']);
    expect(filterSearchResults(list, categoryId: 'spor', range: SearchRange.today, now: now), isEmpty);
  });
}
