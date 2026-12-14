import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:fake_cloud_firestore/fake_cloud_firestore.dart';
import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/app_settings.dart';
import 'package:haber_akisi/backend/news_repository.dart';
import 'package:haber_akisi/backend/schema/articles_record.dart';
import 'package:haber_akisi/l10n/app_strings.dart';
import 'package:haber_akisi/pages/city_picker_page.dart';
import 'package:haber_akisi/pages/story_page.dart';
import 'package:haber_akisi/pages/today_page.dart';
import 'package:haber_akisi/services/ai_assistant.dart';
import 'package:haber_akisi/services/library_store.dart';
import 'package:haber_akisi/theme.dart';
import 'package:haber_akisi/widgets/premium.dart';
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

Future<FakeFirebaseFirestore> _seed() async {
  final db = FakeFirebaseFirestore();
  final now = DateTime.now();
  for (final (i, c) in const [('son-dakika', 'Son Dakika', 'breaking'), ('gundem', 'Gündem', ''), ('ekonomi', 'Ekonomi', '')].indexed) {
    await db.doc('categories/${c.$1}').set({'name': c.$2, 'order_index': i, 'special': c.$3});
  }
  await db.doc('articles/s1').set({
    'title': "İzmir'de fırtına: okullar tatil, 12 yaralı",
    'source_name': 'AA',
    'original_url': 'https://x/s1',
    'category_id': db.doc('categories/gundem'),
    'published_at': Timestamp.fromDate(now.subtract(const Duration(minutes: 30))),
    'cities': ['izmir'],
    'also_by': ['AA', 'NTV', 'Ege Postası'],
    'story_id': 's1',
    'story_items': [
      {'id': 's1', 's': 'AA', 't': "İzmir'de fırtına: okullar tatil, 12 yaralı", 'ms': now.millisecondsSinceEpoch},
      {'id': 's2', 's': 'NTV', 't': "Fırtına İzmir'i vurdu: 14 kişi yaralandı", 'ms': now.millisecondsSinceEpoch},
      {'id': 's3', 's': 'Spor Servisi', 't': 'İzmir derbisi ertelendi', 'ms': now.millisecondsSinceEpoch, 'w': 1},
    ],
    'story_conflict': {'yarali': ['12', '14']},
    'verified': true,
    'verified_at': Timestamp.fromDate(now.subtract(const Duration(minutes: 20))),
    'ai_title': "İzmir'de fırtına nedeniyle okullar tatil edildi",
    'visual': {'url': 'https://gorsel.test/s1.jpg', 'kind': 'wikimedia', 'rep': true},
    'brief': {'text': 'Fırtına özeti', 'n': 3},
    'verify': {'score': 86, 'groups': 3},
  });
  await db.doc('articles/e1').set({
    'title': 'Merkez Bankası faizi sabit tuttu',
    'source_name': 'BloombergHT',
    'original_url': 'https://x/e1',
    'category_id': db.doc('categories/ekonomi'),
    'published_at': Timestamp.fromDate(now.subtract(const Duration(minutes: 10))),
    'verified': true,
    'verified_at': Timestamp.fromDate(now.subtract(const Duration(minutes: 5))),
    'ai_title': 'Merkez Bankası politika faizini değiştirmedi',
    'visual': {'url': 'https://gorsel.test/e1.jpg', 'kind': 'pixabay', 'rep': true},
    'brief': {'text': 'Faiz özeti', 'n': 4},
    'verify': {'score': 90, 'groups': 4},
  });
  // Doğrulanmış ama görseli henüz seçilmemiş olay: "Senin İçin"e girmez
  await db.doc('articles/g1').set({
    'title': 'Görselsiz yayıncı başlığı',
    'source_name': 'NTV',
    'original_url': 'https://x/g1',
    'category_id': db.doc('categories/ekonomi'),
    'published_at': Timestamp.fromDate(now.subtract(const Duration(minutes: 2))),
    'verified': true,
    'verified_at': Timestamp.fromDate(now.subtract(const Duration(minutes: 1))),
    'ai_title': 'Görselsiz doğrulanmış olay',
    'brief': {'text': 'özet', 'n': 3},
    'verify': {'score': 88, 'groups': 3},
  });
  // Doğrulanmamış haber: panoda hiçbir yerde görünmez
  await db.doc('articles/ham').set({
    'title': 'Doğrulanmamış yayıncı başlığı',
    'source_name': 'X',
    'original_url': 'https://x/ham',
    'category_id': db.doc('categories/ekonomi'),
    'published_at': Timestamp.fromDate(now),
    'cities': ['izmir'],
  });
  await db.doc('app_config/gundem').set({
    'items': [
      {'id': 's1', 'title': "İzmir'de fırtına", 'source': 'AA', 'sources': 3, 'category_id': 'gundem', 'onem': 86},
    ],
  });
  return db;
}

void main() {
  setUp(() async {
    SharedPreferences.setMockInitialValues({
      'flutter.interests': ['son-dakika', 'gundem', 'ekonomi'],
      'flutter.home_city': 'izmir',
    });
    await LibraryStore.load();
  });

  test('pano bölümleri: kullanıcı sırası, yeni bölümler sona, gizlenenler çıkar', () {
    expect(resolveHomeSections().first, 'interests');
    expect(
      // 'picks' (eski Editörün seçimi) artık yok: kayıtlı sırada olsa da atlanır
      resolveHomeSections(userOrder: ['saved', 'picks'], userHidden: {'local'}, remoteHidden: {'stories'}).take(3),
      ['saved', 'interests', 'shortcuts'],
    );
    final all = resolveHomeSections(userOrder: ['saved', 'picks'], userHidden: {'local'}, remoteHidden: {'stories'});
    expect(all.contains('local'), isFalse);
    expect(all.contains('stories'), isFalse);
    expect(resolveHomeSections(remoteOrder: ['local', 'yok']).first, 'local');
  });

  test('günün bülteni başlığı saat dilimine göre değişir', () {
    final s = S.forLanguage('tr');
    String at(int h) => s.bulletinTitle(heroSceneFor(DateTime(2026, 12, 14, h)));
    expect(at(8), 'Sabah Bülteni');
    expect(at(13), 'Öğle Bülteni');
    expect(at(19), 'Akşam Bülteni');
    expect(at(23), 'Gece Bülteni');
    expect(at(3), 'Gece Bülteni');
  });

  test('il adı ekleri ve konumdan il', () {
    expect(S.ablative('İzmir'), "İzmir'den");
    expect(S.ablative('Ankara'), "Ankara'dan");
    expect(S.ablative('Kars'), "Kars'tan");
    expect(S.ablative('Van'), "Van'dan");
    expect(cityFromPlace('Manisa'), 'manisa');
    expect(cityFromPlace('İstanbul'), 'istanbul');
    expect(cityFromPlace('Bilinmeyen'), '');
  });

  testWidgets('olay dosyası: güçlü eşleşmeler, olası ilgili ve rakam farkı', (tester) async {
    final db = await _seed();
    final a = ArticlesRecord.fromSnapshot(await db.doc('articles/s1').get());
    await tester.pumpWidget(_app(StoryPage(article: a, repository: NewsRepository(firestore: db))));
    await tester.pump();
    expect(find.text('OLAY DOSYASI · 2 YAYINCI'), findsOneWidget);
    expect(find.byKey(const ValueKey('story-conflict')), findsOneWidget);
    expect(find.textContaining('12 / 14 yaralı'), findsOneWidget);
    expect(find.text('Olası ilgili haberler'), findsOneWidget);
    expect(find.byKey(const ValueKey('story-item-s2')), findsOneWidget);
  });

  testWidgets('Bugün panosu: karşılama, Senin İçin, olay dosyası, yerel — yalnız doğrulanmış', (tester) async {
    tester.view.physicalSize = const Size(800, 3000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final db = await _seed();
    final repo = NewsRepository(firestore: db);
    await repo.watchCategories().first;
    final settings = await AppSettings.load();
    await tester.pumpWidget(_app(Scaffold(body: TodayPage(settings: settings, repository: repo))));
    for (var i = 0; i < 10; i++) {
      await tester.pump(const Duration(seconds: 1));
    }
    expect(find.byKey(const ValueKey('greeting-hero')), findsOneWidget);
    expect(find.text('Editörün Seçimi'), findsNothing, reason: 'manşet bölümü kaldırıldı');
    expect(find.byKey(const ValueKey('today-for-you')), findsOneWidget);
    expect(find.text('SENİN İÇİN'), findsOneWidget);
    expect(find.byKey(const ValueKey('bulletin-header')), findsOneWidget);
    expect(find.textContaining('Yapay zekâ editörümüz yüzlerce haberi'), findsOneWidget);
    // Yapay zekâ başlıkları; yayıncı başlığı ve doğrulanmamış haber yok
    expect(find.text('Merkez Bankası politika faizini değiştirmedi'), findsWidgets);
    expect(find.text('Merkez Bankası faizi sabit tuttu'), findsNothing);
    expect(find.textContaining('Doğrulanmamış yayıncı başlığı'), findsNothing);
    expect(find.text('Görselsiz doğrulanmış olay'), findsNothing, reason: 'görselsiz olay Senin İçin\'e girmez');
    // Kartlar sırayla yer değiştirir: ilk kartta görsel sağda, ikincide solda
    final cards = find.byWidgetPredicate((w) => w is SizedBox && '${w.key}'.contains('for-you-thumb-'));
    expect(cards, findsNWidgets(2));
    final first = tester.getRect(cards.at(0));
    final second = tester.getRect(cards.at(1));
    expect(first.left, greaterThan(second.left));
    expect(find.byKey(const ValueKey('today-stories')), findsOneWidget);
    expect(find.byKey(const ValueKey('today-local')), findsOneWidget);
    expect(find.text("İZMİR'DEN HABERLER"), findsOneWidget);
    expect(find.byKey(const ValueKey('edit-home')), findsOneWidget);
  });

  test('AI asistanı: sunucu özeti varsa onu döner, yoksa sahte sonuç üretmez', () async {
    final db = FakeFirebaseFirestore();
    final ai = ServerAiAssistant(NewsRepository(firestore: db));
    expect(await ai.dailyDigest(), isA<AiUnavailable>());
    await db.doc('briefings/latest').set({'ai_summary': 'Günün özeti.'});
    final r = await ai.dailyDigest();
    expect(r, isA<AiText>());
    expect((r as AiText).text, 'Günün özeti.');
    final a = ArticlesRecord.local(id: 'x', title: 't', originalUrl: 'u');
    expect(await ai.summarize(a), isA<AiUnavailable>());
    expect(await ai.ask(a, 'neden?'), isA<AiUnavailable>());
  });
}
