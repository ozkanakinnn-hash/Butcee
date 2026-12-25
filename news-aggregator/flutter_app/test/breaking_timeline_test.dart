import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:fake_cloud_firestore/fake_cloud_firestore.dart';
import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/app_settings.dart';
import 'package:haber_akisi/backend/news_repository.dart';
import 'package:haber_akisi/l10n/app_strings.dart';
import 'package:haber_akisi/pages/breaking_page.dart';
import 'package:haber_akisi/theme.dart';
import 'package:haber_akisi/utils/time_ago.dart';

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
    await add('gecen-hafta', 'Geçen haftaki olay', minAgo: 8 * 24 * 60);
    await add('dogrulanmamis', 'Teyitsiz iddia', minAgo: 10, verified: false);
    return db;
  }

  test('zaman çizelgesi: son 7 gün, yalnız doğrulanmış; canlı üstte, sonra en yeni önce', () async {
    final db = await seed();
    final list = await NewsRepository(firestore: db).watchBreakingTimeline(now: now).first;
    expect(list.map((a) => a.id).toList(), ['canli', 'orta', 'eski', 'cok-eski']);
    expect(list.first.isLiveBreaking, isTrue);
    expect(list.first.isFlash, isTrue);
    expect(list[1].isFlash, isFalse);
  });

  testWidgets('ekran: süren haber kırmızı kutuda, öncekiler gün gün ve saatiyle', (tester) async {
    final db = await seed();
    await tester.pumpWidget(_app(BreakingTimeline(repository: NewsRepository(firestore: db), now: now)));
    await tester.pumpAndSettle();
    expect(find.byKey(const ValueKey('breaking-live-canli')), findsOneWidget);
    expect(find.byKey(const ValueKey('breaking-orta')), findsOneWidget);
    expect(find.text('Konya’da bina çöktü'), findsOneWidget);
    expect(find.text('Teyitsiz iddia'), findsNothing);
    final s = S.forLanguage('tr');
    expect(find.textContaining(clockOf(now.subtract(const Duration(minutes: 30)), s)), findsOneWidget);
    expect(find.textContaining(clockOf(now.subtract(const Duration(minutes: 200)), s), findRichText: true), findsOneWidget);
  });

  testWidgets('ekran: hiç son dakika yoksa boş durum yazısı', (tester) async {
    await tester.pumpWidget(_app(BreakingTimeline(repository: const NewsRepository(), stream: Stream.value(const []), now: now)));
    await tester.pumpAndSettle();
    expect(find.text('Son bir haftada son dakika haberi olmadı.'), findsOneWidget);
  });
}
