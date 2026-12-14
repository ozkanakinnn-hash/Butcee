import 'dart:convert';

import 'package:fake_cloud_firestore/fake_cloud_firestore.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/backend/schema/articles_record.dart';
import 'package:haber_akisi/services/library_store.dart';

void main() {
  test('çevrimdışı okuma: kaydedilen haberin editör özeti, başlığı, doğrulama ve görseli cihazda kalır', () async {
    final db = FakeFirebaseFirestore();
    await db.doc('articles/v1').set({
      'title': 'Yayıncı başlığı',
      'original_url': 'https://ornek.com/v1',
      'source_name': 'AA',
      'ai_title': 'Kendi başlığımız',
      'brief': {'text': 'Kendi özetimiz burada yer alıyor.', 'points': ['Bir'], 'why': 'Çünkü', 'n': 4, 'srcs': ['AA', 'NTV']},
      'verify': {'score': 88, 'groups': 4, 'agencies': 1},
      'visual': {'url': 'https://upload.wikimedia.org/x.jpg', 'kind': 'wikimedia', 'credit': 'Ali', 'license': 'CC0'},
    });
    final a = ArticlesRecord.fromSnapshot(await db.doc('articles/v1').get());
    final saved = LibraryEntry.fromJson(jsonDecode(jsonEncode(LibraryEntry.from(a).toJson())) as Map<String, dynamic>);
    final back = saved.toRecord();
    expect(back.displayTitle, 'Kendi başlığımız');
    expect(back.brief!.text, 'Kendi özetimiz burada yer alıyor.');
    expect(back.brief!.points, ['Bir']);
    expect(back.verify!.score, 88);
    expect(back.visual!.license, 'CC0');
    expect(back.reference, isNull);
  });
}
