import 'package:fake_cloud_firestore/fake_cloud_firestore.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/pages/markets_page.dart';
import 'package:haber_akisi/services/price_alarms.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  test('fiyat alarmı: ekle → Firestore belgesine yazılır, sil → belge silinir, sınır 6', () async {
    SharedPreferences.setMockInitialValues({});
    final db = FakeFirebaseFirestore();
    final store = PriceAlarmStore.instance
      ..firestore = db
      ..tokenProvider = () async => 'tok';
    const a = PriceAlarm(asset: 'gram_gold', up: true, value: 3000);
    expect(await store.add(a), isTrue);
    final docs = (await db.collection('price_alarms').get()).docs;
    expect(docs, hasLength(1));
    expect(docs.first.id, matches(RegExp(r'^[a-f0-9]{32}$')));
    expect(docs.first.data()['token'], 'tok');
    expect(docs.first.data()['alarms'], [
      {'a': 'gram_gold', 'up': true, 'v': 3000.0},
    ]);
    expect(await store.add(a), isFalse, reason: 'aynısı iki kez eklenmez');
    for (var i = 1; i < 6; i++) {
      expect(await store.add(PriceAlarm(asset: 'usdtry', up: true, value: 40.0 + i)), isTrue);
    }
    expect(await store.add(const PriceAlarm(asset: 'usdtry', up: false, value: 30)), isFalse, reason: 'en çok 6');
    for (final x in [...store.alarms]) {
      await store.remove(x);
    }
    expect((await db.collection('price_alarms').get()).docs, isEmpty);
  });

  test('Türkçe sayı yazımı', () {
    expect(parseTrNumber('3.012,50'), 3012.5);
    expect(parseTrNumber('35,42'), 35.42);
    expect(parseTrNumber('3012.5'), 3012.5);
    expect(parseTrNumber('abc'), isNull);
  });
}
