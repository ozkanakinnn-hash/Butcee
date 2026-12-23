import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:fake_cloud_firestore/fake_cloud_firestore.dart';
import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/app_settings.dart';
import 'package:haber_akisi/backend/news_repository.dart';
import 'package:haber_akisi/pages/breaking_page.dart';
import 'package:haber_akisi/theme.dart';

Widget _app(Widget home) => MaterialApp(
  theme: AppTheme.light(),
  locale: const Locale('tr'),
  supportedLocales: AppSettings.supportedLocales,
  localizationsDelegates: const [
    GlobalMaterialLocalizations.delegate,
    GlobalWidgetsLocalizations.delegate,
    GlobalCupertinoLocalizations.delegate,
  ],
  home: Scaffold(body: home),
);

void main() {
  final now = DateTime.utc(2026, 12, 23, 9);

  Future<FakeFirebaseFirestore> seed() async {
    final db = FakeFirebaseFirestore();
    Future<void> add(String id, String title, {required int minAgo, String cat = 'gundem', String kademe = 'son_dakika', String seviye = '', bool verified = true}) =>
        db.doc('articles/$id').set({
          'title': title,
          'ai_title': title,
          'verified': verified,
          'category_id': db.doc('categories/$cat'),
          'sd_at': Timestamp.fromDate(now.subtract(Duration(minutes: minAgo))),
          'sd_kademe': kademe,
          if (seviye.isNotEmpty) 'sd_seviye': seviye,
          'brief': {'text': '$title ayrıntısı.', 'n': 4},
        });
    await add('eski', 'Asgari ücret açıklandı', minAgo: 600);
    await add('canli', 'Konya’da bina çöktü', minAgo: 30, cat: 'son-dakika', kademe: 'flas', seviye: 'flas');
    await add('orta', 'Merkez Bankası faizi sabit tuttu', minAgo: 200);
    await add('cok-eski', 'Dünkü olay', minAgo: 26 * 60);
    await add('dogrulanmamis', 'Teyitsiz iddia', minAgo: 10, verified: false);
    return db;
  }

  test('zaman çizelgesi: son 24 saat, yalnız doğrulanmış; canlı üstte, sonra en yeni önce', () async {
    final db = await seed();
    final list = await NewsRepository(firestore: db).watchBreakingTimeline(now: now).first;
    expect(list.map((a) => a.id).toList(), ['canli', 'orta', 'eski']);
    expect(list.first.isLiveBreaking, isTrue);
    expect(list.first.isFlash, isTrue);
    expect(list[1].isFlash, isFalse);
  });

  testWidgets('ekran: CANLI ve FLAŞ rozetleri, saat, son 24 saat bölümü', (tester) async {
    final db = await seed();
    await tester.pumpWidget(_app(BreakingTimeline(repository: NewsRepository(firestore: db), now: now)));
    await tester.pumpAndSettle();
    expect(find.text('CANLI'), findsOneWidget);
    expect(find.text('FLAŞ'), findsOneWidget);
    expect(find.text('SON DAKİKA'), findsNWidgets(2));
    expect(find.text('SON 24 SAAT'), findsOneWidget);
    expect(find.text('Konya’da bina çöktü'), findsOneWidget);
    expect(find.text('Teyitsiz iddia'), findsNothing);
    expect(find.text(BreakingRow.clock(now.subtract(const Duration(minutes: 30)))), findsOneWidget);
  });

  testWidgets('ekran: süren son dakika yoksa bilgi notu, hiç yoksa boş durum', (tester) async {
    await tester.pumpWidget(_app(BreakingTimeline(repository: const NewsRepository(), stream: Stream.value(const []), now: now)));
    await tester.pumpAndSettle();
    expect(find.textContaining('Şu an süren son dakika yok'), findsOneWidget);
    expect(find.text('Son 24 saatte son dakika haberi olmadı.'), findsOneWidget);
  });
}
