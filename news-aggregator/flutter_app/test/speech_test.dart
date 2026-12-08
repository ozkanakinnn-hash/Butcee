import 'package:fake_cloud_firestore/fake_cloud_firestore.dart';
import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/backend/schema/articles_record.dart';
import 'package:haber_akisi/pages/article_detail_page.dart';
import 'package:haber_akisi/services/library_store.dart';
import 'package:haber_akisi/services/speech.dart';
import 'package:haber_akisi/theme.dart';
import 'package:shared_preferences/shared_preferences.dart';

class _FakeEngine implements SpeechEngine {
  final spoken = <(String, String)>[];
  VoidCallback? done;
  int stops = 0;
  @override
  Future<void> speak(String text, {required String language, required VoidCallback onDone}) async {
    spoken.add((text, language));
    done = onDone;
  }

  @override
  Future<void> stop() async => stops++;
}

void main() {
  test('okunacak metin: başlık, editör özeti, öne çıkanlar, neden önemli; özet yoksa yayıncı açıklaması', () {
    expect(
      articleSpeechText(title: 'Çorum\'da deprem', brief: 'Sarsıntı 4,8 büyüklüğündeydi', points: ['Derinlik 7 km', 'Can kaybı yok'], why: 'Artçılara dikkat'),
      'Çorum\'da deprem. Sarsıntı 4,8 büyüklüğündeydi. Öne çıkanlar: Derinlik 7 km. Can kaybı yok. Neden önemli: Artçılara dikkat.',
    );
    expect(articleSpeechText(title: 'Faiz sabit', summary: 'Kurul faizi değiştirmedi.', source: 'AA'), 'Faiz sabit. AA aktarıyor: Kurul faizi değiştirmedi.');
    expect(
      briefingSpeechText(intro: 'Sabah gündemi', summary: 'Gün sakin başladı.', titles: ['Faiz sabit', 'Kar yağışı']),
      'Sabah gündemi. Gün sakin başladı. Birinci haber: Faiz sabit. İkinci haber: Kar yağışı.',
    );
  });

  testWidgets('haber detayında Dinle: Türkçe okur, ikinci dokunuş ve sayfadan çıkış durdurur', (tester) async {
    SharedPreferences.setMockInitialValues({});
    await LibraryStore.load();
    final engine = _FakeEngine();
    Speech.engineOverride = engine;
    addTearDown(() => Speech.engineOverride = null);
    final db = FakeFirebaseFirestore();
    await db.doc('articles/x1').set({
      'title': 'Faiz sabit',
      'original_url': 'https://ornek.com/x1',
      'source_name': 'AA',
      'brief': {'text': 'Merkez Bankası oranı değiştirmedi; politika faizi yüzde 40\'ta kaldı.', 'n': 3},
    });
    final a = ArticlesRecord.fromSnapshot(await db.doc('articles/x1').get());
    await tester.pumpWidget(MaterialApp(
      theme: AppTheme.light(),
      locale: const Locale('tr'),
      supportedLocales: const [Locale('tr'), Locale('en')],
      localizationsDelegates: const [GlobalMaterialLocalizations.delegate, GlobalWidgetsLocalizations.delegate, GlobalCupertinoLocalizations.delegate],
      home: ArticleDetailPage(article: a),
    ));
    await tester.pump();
    await tester.tap(find.byKey(const ValueKey('listen-article-x1')));
    await tester.pump();
    expect(engine.spoken.single.$2, 'tr-TR');
    expect(engine.spoken.single.$1, startsWith('Faiz sabit. Merkez Bankası oranı değiştirmedi'));
    expect(Speech.instance.speakingId.value, 'article-x1');
    expect(find.byIcon(Icons.stop_circle_outlined), findsOneWidget);
    await tester.tap(find.byKey(const ValueKey('listen-article-x1')));
    await tester.pump();
    expect(Speech.instance.speakingId.value, isNull);

    await tester.tap(find.byKey(const ValueKey('listen-article-x1')));
    await tester.pump();
    final stopsBefore = engine.stops;
    await tester.pumpWidget(const SizedBox());
    expect(engine.stops, greaterThan(stopsBefore), reason: 'sayfa kapanınca okuma durur');
    expect(Speech.instance.speakingId.value, isNull);
  });
}
