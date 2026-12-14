import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:fake_cloud_firestore/fake_cloud_firestore.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/backend/news_repository.dart';
import 'package:haber_akisi/backend/schema/articles_record.dart';
import 'package:haber_akisi/backend/schema/categories_record.dart';
import 'package:haber_akisi/utils/search_text.dart';

/// 1.1.1 (Apple 4.2.2): uygulama YALNIZ doğrulanmış olayları gösterir; yayıncı başlığıyla eski akış yoktur.
void main() {
  late FakeFirebaseFirestore db;
  late NewsRepository repo;
  late Map<String, CategoriesRecord> cats;

  Future<void> add(String id, String cat, int hour, {bool verified = false, int score = 85, String story = ''}) =>
      db.doc('articles/$id').set({
        'title': 'Yayıncı başlığı $id',
        'category_id': db.doc('categories/$cat'),
        'published_at': Timestamp.fromDate(DateTime(2026, 12, 14, hour)),
        if (story.isNotEmpty) 'story_id': story,
        if (verified) ...{
          'verified': true,
          'verified_at': Timestamp.fromDate(DateTime(2026, 12, 14, hour, 5)),
          'ai_title': 'AI başlığı $id',
          'brief': {'text': 'Özet $id', 'n': 3},
          'verify': {'score': score, 'groups': 3},
        },
      });

  setUp(() async {
    db = FakeFirebaseFirestore();
    await db.doc('categories/gundem').set({'name': 'Gündem', 'order_index': 1});
    await db.doc('categories/son-dakika').set({'name': 'Son Dakika', 'order_index': 0, 'special': 'breaking'});
    await db.doc('categories/ekonomi').set({'name': 'Ekonomi', 'order_index': 2});
    await add('dogrulanmamis', 'gundem', 13); // yayıncı başlığı: hiçbir sekmede görünmez
    await add('sd', 'son-dakika', 12, verified: true);
    await add('eko', 'ekonomi', 10, verified: true, score: 92, story: 'olay-eko');
    await add('eko-ham', 'ekonomi', 11);
    repo = NewsRepository(firestore: db);
    cats = {for (final c in await repo.watchCategories().first) c.id: c};
  });

  Future<List<String>> ids(CategoriesRecord? c) async => (await repo.fetchArticles(category: c)).items.map((a) => a.id).toList();

  test('akış yalnız doğrulanmış olaylardan; Gündem tüm doğrulanmışları, konu sekmesi kendi kategorisini gösterir', () async {
    expect(await ids(cats['gundem']), ['sd', 'eko']);
    expect(await ids(null), ['sd', 'eko']);
    expect(await ids(cats['son-dakika']), ['sd']);
    expect(await ids(cats['ekonomi']), ['eko']);
    final all = (await repo.fetchArticles(category: cats['gundem'])).items;
    expect(all.every((a) => a.hasVerifiedContent && a.displayTitle.startsWith('AI başlığı')), isTrue);
  });

  test('editör seçimi: yapay zekâ editörünün sırası (olaydaki herhangi bir haberle eşleşir), sonra doğrulama puanı', () async {
    await db.doc('app_config/gundem').set({
      'items': [
        {'id': 'olay-eko', 'title': 'Yayıncı başlığı', 'onem': 91},
        {'id': 'dogrulanmamis', 'title': 'Yayıncı başlığı', 'onem': 99},
      ],
    });
    final picks = await repo.fetchVerifiedPicks();
    expect(picks.map((p) => p.article.id), ['eko', 'sd']);
    expect(picks.first.onem, 91);
    expect(picks.first.toEditorPick().title, 'AI başlığı eko', reason: 'yayıncı başlığı değil');
    expect(picks.last.onem, 0);
  });

  test('sıralama (saf): editör listesi dışındakiler doğrulama puanına göre', () {
    ArticlesRecord a(String id, int score) => ArticlesRecord.local(
      id: id,
      title: id,
      originalUrl: 'https://x/$id',
      extra: {
        'brief': {'text': 't', 'n': 2},
        'verify': {'score': score},
      },
    );
    final ranked = rankVerifiedPicks([a('d1', 80), a('d2', 95), a('d3', 88)], {'d3': (rank: 0, onem: 70)});
    expect(ranked.map((p) => p.article.id), ['d3', 'd2', 'd1']);
  });

  test('arama ve yerel haberler yalnız doğrulanmış olayları döndürür', () async {
    final key = searchPlan('başlığı')!.key;
    await db.doc('articles/eko').update({'search_keywords': [key], 'cities': ['izmir']});
    await db.doc('articles/eko-ham').update({'search_keywords': [key], 'cities': ['izmir']});
    expect((await repo.searchArticles('başlığı')).map((a) => a.id), ['eko']);
    expect((await repo.fetchCityArticles('izmir')).map((a) => a.id), ['eko']);
  });
}
