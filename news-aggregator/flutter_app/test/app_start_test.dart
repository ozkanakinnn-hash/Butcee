import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/app_settings.dart';
import 'package:haber_akisi/l10n/app_strings.dart';
import 'package:haber_akisi/main.dart';
import 'package:haber_akisi/pages/interests_page.dart';
import 'package:shared_preferences/shared_preferences.dart';

/// Gerçek uygulama kabuğu (NewsApp) açılır mı? 1.1.2'de `home` ile `onGenerateInitialRoutes` birlikte verilmişti:
/// geliştirme derlemesi açılışta hata veriyor, ekran testleri kabuğu kurmadığı için görmüyordu.
void main() {
  testWidgets('uygulama kabuğu hatasız açılır', (t) async {
    SharedPreferences.setMockInitialValues({'locale': 'tr'});
    final settings = await AppSettings.load();
    await t.pumpWidget(NewsApp(settings: settings, firebaseReady: false));
    await t.pump();
    expect(t.takeException(), isNull);
    expect(find.text(S.of(t.element(find.byType(Scaffold).first)).setupRequired), findsOneWidget);
  });

  testWidgets('ilk açılışta ilgi alanı seçilince ana ekrana geçilir', (t) async {
    SharedPreferences.setMockInitialValues({});
    final settings = await AppSettings.load();
    await t.pumpWidget(NewsApp(settings: settings));
    await t.pump();
    t.takeException(); // testte Firebase yok: sayfa içi veri okuma hatası bu testin konusu değil
    expect(find.byType(InterestsPage, skipOffstage: false), findsOneWidget);
    await settings.setInterests(['gundem']);
    await t.pump();
    t.takeException();
    expect(find.byType(InterestsPage, skipOffstage: false), findsNothing);
    await t.pumpWidget(const SizedBox());
    t.takeException();
  });
}
