import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:fake_cloud_firestore/fake_cloud_firestore.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/backend/news_repository.dart';
import 'package:haber_akisi/backend/schema/articles_record.dart';
import 'package:haber_akisi/l10n/app_strings.dart';
import 'package:haber_akisi/main.dart';
import 'package:haber_akisi/widgets/article_actions.dart';

Future<ArticlesRecord> _art(FakeFirebaseFirestore db, String id, Map<String, dynamic> data) async {
  await db.doc('articles/$id').set(data);
  return ArticlesRecord.fromSnapshot(await db.doc('articles/$id').get());
}

void main() {
  test('Son Dakika etiketi yalnız 3 saat; eskisi kategoriyle (son-dakika → gündem)', () async {
    final db = FakeFirebaseFirestore();
    final now = DateTime(2026, 12, 19, 18);
    final a = await _art(db, 'x', {
      'title': 'T',
      'category_id': db.doc('categories/son-dakika'),
      'breaking_at': Timestamp.fromDate(now.subtract(const Duration(hours: 7))),
    });
    expect(a.isBreaking, isTrue);
    expect(a.isFreshBreakingAt(now), isFalse);
    expect(a.labelCategoryIdAt(now), 'gundem');
    expect(a.isFreshBreakingAt(now.subtract(const Duration(hours: 6))), isTrue);
  });

  test('paylaşım: doğrulanmış olayda AI başlık, ilk cümle ve Haber Akışı sayfası; yayıncı bağlantısı yok', () async {
    final db = FakeFirebaseFirestore();
    final a = await _art(db, 'abc', {
      'title': 'Yayıncı başlığı',
      'ai_title': 'Yapay zekâ başlığı',
      'original_url': 'https://yayinci.example/h',
      'verified': true,
      'brief': {'text': 'Bu birinci cümle yeterince uzun bir açıklamadır. İkinci cümle.', 'n': 3},
    });
    final t = shareTextFor(a, S.forLanguage('tr'));
    expect(t, startsWith('Yapay zekâ başlığı\n\nBu birinci cümle yeterince uzun bir açıklamadır.'));
    expect(t, endsWith('https://haberakisiapp.web.app/h/abc'));
    expect(t, isNot(contains('yayinci.example')));
  });

  test('uygulama bağlantısı: /h/<id> ayrıştırılır, diğer yollar açılmaz', () {
    expect(sharedArticleId('/h/abc_1-2'), 'abc_1-2');
    expect(sharedArticleId('https://haber-68a3c.web.app/h/xyz'), 'xyz');
    expect(sharedArticleId('https://haberakisiapp.web.app/h/xyz'), 'xyz');
    expect(sharedArticleId('/gizlilik'), isNull);
    expect(sharedArticleId('/h/'), isNull);
    expect(sharedArticleId('/h/a/b'), isNull);
    expect(sharedArticleId('/h/<script>'), isNull);
  });

  test('arama yalnız doğrulanmış olaylarda: sık kelimede yayıncı haberleri sonucu boğmaz', () async {
    final db = FakeFirebaseFirestore();
    for (var i = 0; i < 60; i++) {
      await db.doc('articles/p$i').set({
        'title': 'Altın fiyatı $i',
        'search_keywords': ['alt', 'alti', 'altin'],
        'published_at': Timestamp.fromDate(DateTime(2026, 12, 19, 12, i)),
      });
    }
    await db.doc('articles/v1').set({
      'title': 'Altın yükseldi',
      'ai_title': 'Altında yükseliş sürüyor',
      'search_keywords': ['alt', 'alti', 'altin'],
      'verified': true,
      'verified_at': Timestamp.fromDate(DateTime(2026, 12, 19, 9)),
      'published_at': Timestamp.fromDate(DateTime(2026, 12, 19, 9)),
      'brief': {'text': 'Gram altın güne yükselişle başladı ve rekor tazeledi.', 'n': 3},
    });
    final r = await NewsRepository(firestore: db).searchArticles('altın');
    expect(r.map((a) => a.id), ['v1']);
  });

  test('Tüm haberler (Android): doğrulanmış olay + diğer güncel haberler; aynı olayın lider dışı haberi gizli', () async {
    final db = FakeFirebaseFirestore();
    Future<void> put(String id, int min, Map<String, dynamic> extra) => db.doc('articles/$id').set({
      'title': 'Haber $id',
      'source_name': 'AA',
      'published_at': Timestamp.fromDate(DateTime(2026, 12, 19, 12, min)),
      ...extra,
    });
    await put('lider', 50, {'verified': true, 'ai_title': 'Olay', 'brief': {'text': 'Özet metni yeterince uzun bir cümle.'}});
    await put('kardes', 49, {'ai_title': 'Olay', 'brief': {'text': 'Özet'}});
    await put('yeni', 48, {});
    final full = await NewsRepository(firestore: db, fullFeed: true).fetchArticles();
    expect(full.items.map((a) => a.id), ['lider', 'yeni']);
    final ios = await NewsRepository(firestore: db, fullFeed: false).fetchArticles();
    expect(ios.items.where((a) => a.id == 'yeni'), isEmpty, reason: 'iOS yalnız doğrulanmış');
  });
}
