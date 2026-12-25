import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:fake_cloud_firestore/fake_cloud_firestore.dart';
import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/app_settings.dart';
import 'package:haber_akisi/backend/news_repository.dart';
import 'package:haber_akisi/pages/live_page.dart';
import 'package:haber_akisi/pages/me_page.dart';
import 'package:haber_akisi/pages/settings_page.dart';
import 'package:haber_akisi/services/library_store.dart';
import 'package:haber_akisi/services/live_signals.dart';
import 'package:haber_akisi/services/weather_service.dart';
import 'package:haber_akisi/theme.dart';
import 'package:shared_preferences/shared_preferences.dart';

/// Yeni sekmeler: Canlı Takip ve Sana Özel.
class _Weather extends WeatherService {
  @override
  Future<Weather?> current({Locale? locale}) async => null;
}

Widget _app(Widget home, {double text = 1, bool dark = true}) => MaterialApp(
  theme: dark ? AppTheme.dark() : AppTheme.light(),
  locale: const Locale('tr'),
  supportedLocales: AppSettings.supportedLocales,
  localizationsDelegates: const [
    GlobalMaterialLocalizations.delegate,
    GlobalWidgetsLocalizations.delegate,
    GlobalCupertinoLocalizations.delegate,
  ],
  builder: (context, child) => MediaQuery(
    data: MediaQuery.of(context).copyWith(textScaler: TextScaler.linear(text)),
    child: child!,
  ),
  home: home,
);

void main() {
  final now = DateTime(2026, 12, 25, 15);

  Future<FakeFirebaseFirestore> seed({double mag = 3.1}) async {
    final db = FakeFirebaseFirestore();
    await db.doc('quakes/latest').set({
      'provider': 'AFAD',
      'items': [
        {'id': 'q1', 'mag': mag, 'place': 'Simav (Kütahya)', 'time_ms': now.subtract(const Duration(hours: 1)).millisecondsSinceEpoch, 'depth': 7},
      ],
    });
    await db.doc('market/latest').set({
      'items': [
        {'id': 'usdtry', 'label': 'Dolar', 'unit': '₺', 'value': 42.18, 'change_pct': 0.21, 'decimals': 2},
        {'id': 'gram', 'label': 'Gram Altın', 'unit': '₺', 'value': 6029, 'change_pct': -0.11, 'decimals': 0},
      ],
    });
    await db.doc('matches/1').set({
      'fixture_id': 1,
      'kickoff': Timestamp.fromDate(now.subtract(const Duration(hours: 1))),
      'status': {'short': '2H', 'elapsed': 67},
      'league': {'name': 'Süper Lig', 'round': '13. Hafta'},
      'home': {'id': 'yesil-fk', 'name': 'Yeşil Futbol Kulübü', 'short': 'YFK', 'colors': ['#1E8E4A', '#FFFFFF']},
      'away': {'id': 'mavi-sk', 'name': 'Mavi Spor Kulübü', 'short': 'MSK', 'colors': ['#1F4ED8']},
      'goals': {'home': 2, 'away': 1},
      'team_ids': ['yesil-fk', 'mavi-sk'],
      'is_live': true,
      'is_finished': false,
      'updated_at': Timestamp.fromDate(now),
    });
    return db;
  }

  setUp(() async {
    SharedPreferences.setMockInitialValues({
      'flutter.interests': ['gundem', 'ekonomi'],
      'flutter.home_city': 'izmir',
      'flutter.followed_teams': ['yesil-fk'],
      'flutter.weather_card': true,
    });
    WeatherService.shared = _Weather();
    await LibraryStore.load();
  });

  Future<(LiveSignals, AppSettings, NewsRepository)> live(WidgetTester tester, {double mag = 3.1}) async {
    final settings = await AppSettings.load();
    final repo = NewsRepository(firestore: await seed(mag: mag));
    final signals = LiveSignals(settings: settings, repository: repo, now: now)..start();
    return (signals, settings, repo);
  }

  Future<void> frames(WidgetTester tester) async {
    for (var i = 0; i < 8; i++) {
      await tester.pump(const Duration(milliseconds: 100));
    }
  }

  testWidgets('Canlı Takip: canlı maç üstte; sekmeye dokununca bölüm açılır', (tester) async {
    tester.view.physicalSize = const Size(390, 1800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final (signals, settings, repo) = await live(tester);
    await tester.pumpWidget(_app(LivePage(settings: settings, signals: signals, repository: repo, now: now)));
    await frames(tester);
    expect(find.text('2–1'), findsOneWidget);
    expect(find.text('3,1'), findsOneWidget);
    expect(find.text('Hava durumu şu an alınamadı.'), findsOneWidget);
    final scores = tester.getTopLeft(find.byKey(const ValueKey('live-section-scores'))).dy;
    final quakes = tester.getTopLeft(find.byKey(const ValueKey('live-section-quakes'))).dy;
    expect(scores, lessThan(quakes), reason: 'oynanan maç öne çıkar');
    await tester.tap(find.byKey(const ValueKey('live-quakes')));
    await frames(tester);
    expect(find.byKey(const ValueKey('quake-summary')), findsOneWidget);
    expect(find.byType(AppBar), findsNothing, reason: 'gömülü sayfada ikinci üst çubuk yok');
    await tester.pumpWidget(const SizedBox());
    signals.dispose();
  });

  for (final dark in [true, false]) {
    testWidgets('dar ekran ve büyük yazı: Canlı Takip taşmaz (${dark ? 'koyu' : 'açık'})', (tester) async {
      tester.view.physicalSize = const Size(320, 640);
      tester.view.devicePixelRatio = 1;
      addTearDown(tester.view.reset);
      final (signals, settings, repo) = await live(tester, mag: 5.4);
      await tester.pumpWidget(_app(LivePage(settings: settings, signals: signals, repository: repo, now: now), text: 1.5, dark: dark));
      await frames(tester);
      expect(tester.takeException(), isNull);
      for (final id in ['quakes', 'markets', 'weather', 'scores']) {
        await tester.ensureVisible(find.byKey(ValueKey('live-$id')));
        await tester.tap(find.byKey(ValueKey('live-$id')));
        await frames(tester);
        expect(tester.takeException(), isNull, reason: id);
      }
      await tester.pumpWidget(const SizedBox());
      signals.dispose();
    });
  }

  testWidgets('Sana Özel: değerler görünür, satırlar açılır, yazı boyu kaydedilir', (tester) async {
    tester.view.physicalSize = const Size(320, 1700);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    addTearDown(() => AppSettings.readingScale.value = 1);
    final settings = await AppSettings.load();
    await tester.pumpWidget(_app(MePage(settings: settings), text: 1.3));
    await tester.pumpAndSettle();
    expect(tester.takeException(), isNull);
    expect(find.text('2 konu'), findsOneWidget);
    expect(find.text('İzmir'), findsOneWidget);
    await tester.tap(find.byKey(const ValueKey('me-text-size')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(ValueKey('text-size-${AppSettings.readingScales.last}')));
    await tester.pumpAndSettle();
    expect(AppSettings.readingScale.value, AppSettings.readingScales.last);
    await tester.tapAt(const Offset(10, 10));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const ValueKey('me-appearance')));
    await tester.pumpAndSettle();
    expect(find.byType(SettingsPage), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets('ayar bölümleri dar ekranda açılır', (tester) async {
    tester.view.physicalSize = const Size(320, 700);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final settings = await AppSettings.load();
    for (final v in SettingsSection.values) {
      await tester.pumpWidget(_app(SettingsPage(key: ValueKey(v), settings: settings, section: v), text: 1.3));
      await tester.pump(const Duration(milliseconds: 300));
      expect(tester.takeException(), isNull, reason: v.name);
    }
  });
}
