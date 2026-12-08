import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:fake_cloud_firestore/fake_cloud_firestore.dart';
import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/app_settings.dart';
import 'package:haber_akisi/backend/news_repository.dart';
import 'package:haber_akisi/pages/markets_page.dart';
import 'package:haber_akisi/pages/quakes_page.dart';
import 'package:haber_akisi/pages/scores_page.dart';
import 'package:haber_akisi/theme.dart';
import 'package:shared_preferences/shared_preferences.dart';

Widget _app(Widget child) => MaterialApp(
  theme: AppTheme.light(),
  locale: const Locale('tr'),
  supportedLocales: const [Locale('tr'), Locale('en')],
  localizationsDelegates: const [GlobalMaterialLocalizations.delegate, GlobalWidgetsLocalizations.delegate, GlobalCupertinoLocalizations.delegate],
  home: child,
);

void main() {
  final now = DateTime(2026, 12, 8, 15, 0);

  testWidgets('Deprem sekmesi: özet, en büyüğü, büyüklük süzgeci, ayrıntı', (tester) async {
    final db = FakeFirebaseFirestore();
    await db.doc('quakes/latest').set({
      'provider': 'AFAD',
      'hours': 24,
      'items': [
        {'id': 'a', 'mag': 3.2, 'place': 'Simav (Kütahya)', 'time_ms': now.subtract(const Duration(minutes: 30)).millisecondsSinceEpoch, 'depth': 6.0, 'source': 'AFAD'},
        {'id': 'b', 'mag': 4.6, 'place': 'Sındırgı (Balıkesir)', 'time_ms': now.subtract(const Duration(hours: 2)).millisecondsSinceEpoch, 'depth': 10.0, 'source': 'AFAD'},
      ],
    });
    await tester.pumpWidget(_app(QuakesPage(repository: NewsRepository(firestore: db), now: now)));
    await tester.pumpAndSettle();
    expect(find.text('Son 24 saatte 2 deprem (M3 ve üzeri)'), findsOneWidget);
    expect(find.text('Sındırgı (Balıkesir)'), findsNWidgets(2), reason: 'özet + liste');
    await tester.tap(find.byKey(const ValueKey('quake-filter-4.0')));
    await tester.pumpAndSettle();
    expect(find.byKey(const ValueKey('quake-a')), findsNothing);
    expect(find.byKey(const ValueKey('quake-b')), findsOneWidget);
    await tester.tap(find.byKey(const ValueKey('quake-b')));
    await tester.pumpAndSettle();
    expect(find.textContaining('Çök, kapan, tutun'), findsOneWidget);
  });

  testWidgets('Skorlar sekmesi: takımlarım önce, diğerleri lige göre; takım seçme çağrısı', (tester) async {
    SharedPreferences.setMockInitialValues({'flutter.followed_teams': ['yesil-fk']});
    final settings = await AppSettings.load();
    final db = FakeFirebaseFirestore();
    Map<String, dynamic> match(int id, String home, String away, {bool live = false}) => {
      'fixture_id': id,
      'kickoff': Timestamp.fromDate(DateTime(now.year, now.month, now.day, 14)),
      'status': {'short': live ? '2H' : 'NS', 'elapsed': live ? 60 : null},
      'league': {'name': 'Süper Lig', 'round': '13. Hafta'},
      'home': {'id': home, 'name': home, 'short': home.substring(0, 3).toUpperCase(), 'colors': ['#111111']},
      'away': {'id': away, 'name': away, 'short': away.substring(0, 3).toUpperCase(), 'colors': ['#222222']},
      'goals': {'home': 1, 'away': 0},
      'team_ids': [home, away],
      'is_live': live,
      'is_finished': false,
    };
    await db.doc('matches/1').set(match(1, 'yesil-fk', 'mavi-sk', live: true));
    await db.doc('matches/2').set(match(2, 'mor-spor', 'gri-fk'));
    await tester.pumpWidget(_app(ScoresPage(settings: settings, repository: NewsRepository(firestore: db), now: now)));
    // Canlı maç noktası sürekli yanıp söner (pumpAndSettle bitmez): birkaç kare ilerlet
    for (var i = 0; i < 5; i++) {
      await tester.pump(const Duration(milliseconds: 100));
    }
    expect(find.text('TAKIMLARIM'), findsOneWidget);
    expect(find.text('SÜPER LİG'), findsOneWidget);
    final mine = tester.getTopLeft(find.byKey(const ValueKey('score-1')));
    final other = tester.getTopLeft(find.byKey(const ValueKey('score-2')));
    expect(mine.dy, lessThan(other.dy));
    expect(find.byKey(const ValueKey('scores-choose-teams')), findsNothing);
  });

  testWidgets('Piyasalar sekmesi: değer, değişim, grafik ve en yüksek/düşük', (tester) async {
    final db = FakeFirebaseFirestore();
    await db.doc('market/latest').set({
      'items': [
        {'id': 'usdtry', 'label': 'Dolar', 'unit': '₺', 'value': 42.185, 'change_pct': 0.21, 'decimals': 4},
        {'id': 'eurtry', 'label': 'Euro', 'unit': '₺', 'value': 48.7, 'change_pct': -0.1, 'decimals': 4},
      ],
      'source': 'TCMB',
    });
    await db.doc('market/history').set({
      'series': {
        'usdtry': [
          {'t': 1, 'v': 41.5},
          {'t': 2, 'v': 42.3},
          {'t': 3, 'v': 42.185},
        ],
      },
    });
    await tester.pumpWidget(_app(MarketsPage(repository: NewsRepository(firestore: db))));
    await tester.pumpAndSettle();
    expect(find.text('42,185 ₺'), findsOneWidget);
    expect(find.textContaining('En yüksek 42,300 ₺'), findsOneWidget);
    expect(find.byType(CustomPaint), findsWidgets);
    expect(find.textContaining('Grafik için veri birikiyor'), findsOneWidget, reason: 'Euro geçmişi yok');
  });
}
