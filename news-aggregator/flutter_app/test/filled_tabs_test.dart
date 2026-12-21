import 'package:fake_cloud_firestore/fake_cloud_firestore.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/backend/news_repository.dart';
import 'package:haber_akisi/pages/home_page.dart';

void main() {
  test('boş kategori sekmesi gizlenir; Gündem ve futbol her zaman kalır; belge yoksa hepsi görünür', () async {
    final db = FakeFirebaseFirestore();
    for (final (i, id) in ['gundem', 'futbol', 'teknoloji', 'egitim', 'magazin'].indexed) {
      await db.collection('categories').doc(id).set({'name': id, 'order_index': i});
    }
    final repo = NewsRepository(firestore: db);
    final cats = await repo.watchCategories().first;
    expect(await repo.watchFilledCategories().first, isNull);
    expect(filledTabs(cats, null).length, 5);
    await db.doc('app_config/kategoriler').set({'dolu': ['gundem', 'teknoloji']});
    final dolu = await repo.watchFilledCategories().first;
    expect(filledTabs(cats, dolu).map((c) => c.id).toList(), ['gundem', 'futbol', 'teknoloji']);
  });
}
