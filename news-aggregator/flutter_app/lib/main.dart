import 'dart:ui';

import 'package:firebase_app_check/firebase_app_check.dart';
import 'package:firebase_core/firebase_core.dart';
import 'package:firebase_crashlytics/firebase_crashlytics.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_localizations/flutter_localizations.dart';

import 'ads/ads_service.dart';
import 'app_settings.dart';
import 'backend/remote_config.dart';
import 'utils/storage.dart';
import 'l10n/app_strings.dart';
import 'pages/root_shell.dart';
import 'backend/news_repository.dart';
import 'backend/schema/articles_record.dart';
import 'pages/article_detail_page.dart';
import 'pages/briefing_page.dart';
import 'pages/quakes_page.dart';
import 'pages/interests_page.dart';
import 'pages/match_detail_page.dart';
import 'services/analytics.dart';
import 'services/price_alarms.dart';
import 'services/library_store.dart';
import 'services/news_widget.dart';
import 'services/notification_service.dart';
import 'services/team_follow_sync.dart';
import 'theme.dart';

/// Çökme raporları (Firebase Crashlytics): yalnızca sürüm derlemelerinde gönderilir.
void _setupCrashReporting() {
  final crashlytics = FirebaseCrashlytics.instance;
  crashlytics.setCrashlyticsCollectionEnabled(kReleaseMode);
  FlutterError.onError = crashlytics.recordFlutterFatalError;
  PlatformDispatcher.instance.onError = (error, stack) {
    crashlytics.recordError(error, stack, fatal: true);
    return true;
  };
}

/// iOS Firebase seçenekleri (yalnızca iOS'ta ve değerler verilmişse); aksi halde null → plist/json kullanılır.
FirebaseOptions? _iosOptions() {
  if (defaultTargetPlatform != TargetPlatform.iOS) return null;
  const apiKey = String.fromEnvironment('FIREBASE_IOS_API_KEY');
  const appId = String.fromEnvironment('FIREBASE_IOS_APP_ID');
  const senderId = String.fromEnvironment('FIREBASE_IOS_SENDER_ID');
  const projectId = String.fromEnvironment('FIREBASE_IOS_PROJECT_ID', defaultValue: 'haber-68a3c');
  if (apiKey.isEmpty || appId.isEmpty || senderId.isEmpty) return null;
  return const FirebaseOptions(
    apiKey: apiKey,
    appId: appId,
    messagingSenderId: senderId,
    projectId: projectId,
    storageBucket: String.fromEnvironment('FIREBASE_IOS_STORAGE_BUCKET'),
    iosBundleId: 'akinai.app1',
  );
}

Future<void> main() async {
  // Başlık yazı tipinin lisansı (Ayarlar → Lisanslar)
  LicenseRegistry.addLicense(() async* {
    yield LicenseEntryWithLineBreaks(['Newsreader'], await rootBundle.loadString('assets/fonts/OFL.txt'));
  });
  WidgetsFlutterBinding.ensureInitialized();
  // Uçtan uca ekran (Android 15 / SDK 35+ önerisi): içerik sistem çubuklarının arkasına uzanır, boşlukları
  // Scaffold/AppBar/NavigationBar/SafeArea ayarlar. Çubuk renkleri ayarlanmaz (kullanımdan kaldırılmış API).
  SystemChrome.setEnabledSystemUIMode(SystemUiMode.edgeToEdge);
  final settings = await AppSettings.load();
  await LibraryStore.load(); // kaydedilenler, okuma geçmişi, gizlenen kaynaklar (cihazda)

  var firebaseReady = true;
  try {
    // Android: android/app/google-services.json. iOS: GoogleService-Info.plist varsa oradan, yoksa
    // derleme anında verilen --dart-define=FIREBASE_IOS_* değerlerinden (depo herkese açık; anahtar commit edilmez).
    await Firebase.initializeApp(options: _iosOptions());
    AppStorage.configure(); // Firestore ve görsel önbellek sınırları
    // Uzaktan ayarlar (app_config/main): paneller, duyuru, reklam, güncelleme uyarısı.
    RemoteConfigService.instance.start();
    RemoteConfigService.instance.addListener(
      () => AdsService.instance.remoteEnabled = RemoteConfigService.instance.value.adsEnabled,
    );
    _setupCrashReporting();
    Analytics.instance.start(enabled: settings.analyticsEnabled);
    PriceAlarmStore.instance.load().ignore();
    // App Check: Android'de Play Integrity, iOS'ta App Attest (yedek: DeviceCheck). Konsolda "zorunlu" yapılana
    // kadar yalnızca ölçülür; zorunlu kılma YALNIZCA mağaza dağıtımı başladığında açılmalı.
    FirebaseAppCheck.instance
        .activate(
          providerAndroid: kReleaseMode ? const AndroidPlayIntegrityProvider() : const AndroidDebugProvider(),
          providerApple: kReleaseMode
              ? const AppleAppAttestWithDeviceCheckFallbackProvider()
              : const AppleDebugProvider(),
        )
        .catchError((Object e) => debugPrint('App Check başlatılamadı: $e'));
  } catch (e) {
    debugPrint('Firebase başlatılamadı: $e');
    firebaseReady = false;
  }

  runApp(NewsApp(settings: settings, firebaseReady: firebaseReady));

  if (firebaseReady) {
    // Bildirim kanalları, dokunma yönlendirmesi ve konu abonelikleri (hata uygulamayı durdurmaz).
    NotificationService.instance.taps.listen(_openTarget);
    NotificationService.instance.init(settings).catchError((Object e) => debugPrint('Bildirim başlatılamadı: $e'));
    // Takip edilen takımlar → isimsiz sayaç (sunucu yalnızca bu takımların maçlarına canlı skor isteği harcar)
    TeamFollowSync(settings).start();
    // Android ana ekran widget'ı: açılışta ve uygulama her öne geldiğinde gündem başlıkları
    NewsWidget.refresh();
    AppLifecycleListener(onResume: NewsWidget.refresh);
  }
  // Reklamlar: önce onay (UMP), sonra AdMob. İlk kare çizildikten sonra; hata uygulamayı durdurmaz.
  // NO_ADS: yalnızca App Review ekran kaydı derlemesi (otomatik test, onay penceresine dokunamaz).
  if (!const bool.fromEnvironment('NO_ADS')) {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      AdsService.instance.init().catchError((Object e) => debugPrint('Reklamlar başlatılamadı: $e'));
    });
  }
}

/// Bildirime dokunulunca ilgili sayfayı aç.
final navigatorKey = GlobalKey<NavigatorState>();

void _openTarget(NotificationTarget target) {
  final nav = navigatorKey.currentState;
  if (nav == null) return;
  switch (target) {
    case ArticleTarget(:final url, :final title, :final source):
      // Haber detayı açılır; özet/görsel/kaynaklar sunucudaki kayıttan tamamlanır.
      nav.push(
        ArticleDetailPage.route(
          ArticlesRecord.local(id: url, title: title, originalUrl: url, sourceName: source),
          repository: const NewsRepository(),
        ),
      );
    case MatchTarget(:final fixtureId):
      nav.push(MaterialPageRoute<void>(builder: (_) => MatchDetailPage(fixtureId: fixtureId)));
    case BriefingTarget(:final id):
      nav.push(BriefingPage.route(id: id));
    case QuakesTarget():
      nav.push(QuakesPage.route());
  }
}

class NewsApp extends StatelessWidget {
  const NewsApp({super.key, required this.settings, this.firebaseReady = true});

  final AppSettings settings;
  final bool firebaseReady;

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: settings,
      builder: (context, _) => MaterialApp(
        navigatorKey: navigatorKey,
        navigatorObservers: Analytics.instance.observers,
        title: 'Haber Akışı',
        debugShowCheckedModeBanner: false,
        theme: AppTheme.light(),
        darkTheme: AppTheme.dark(),
        themeMode: settings.themeMode,
        locale: settings.locale,
        supportedLocales: AppSettings.supportedLocales,
        localizationsDelegates: const [
          GlobalMaterialLocalizations.delegate,
          GlobalWidgetsLocalizations.delegate,
          GlobalCupertinoLocalizations.delegate,
        ],
        home: _home(),
        // 1.1.2: paylaşılan haber bağlantısı (https://haberakisiapp.web.app/h/<id>) uygulamada açılır (Android App Links).
        onGenerateRoute: (route) => _sharedArticleRoute(route.name),
        onGenerateInitialRoutes: (name) => [
          MaterialPageRoute<void>(builder: (_) => _home()),
          ?_sharedArticleRoute(name),
        ],
      ),
    );
  }
}

extension on NewsApp {
  Widget _home() => !firebaseReady
      ? const _SetupRequiredPage()
      : settings.hasChosenInterests
      ? RootShell(settings: settings)
      // İlk açılış: ilgi alanı seçimi; "Devam et" kaydedince ana ekran açılır.
      : InterestsPage(
          settings: settings,
          onboarding: true,
          // Kurulumda bildirim izni de sorulur (Android 13+ sistem penceresi)
          requestNotifications: () => NotificationService.instance.requestPermission(),
        );

  /// `/h/<id>` → haber detayı (kurulum bitmemişse ya da Firebase yoksa açılmaz).
  Route<void>? _sharedArticleRoute(String? name) {
    final id = sharedArticleId(name);
    if (id == null || !firebaseReady || !settings.hasChosenInterests) return null;
    return MaterialPageRoute<void>(builder: (_) => SharedArticlePage(id: id));
  }
}

/// Paylaşım bağlantısındaki haber kimliği (`/h/abc` ya da tam adres); değilse null.
String? sharedArticleId(String? route) {
  if (route == null) return null;
  final uri = Uri.tryParse(route);
  final segs = uri?.pathSegments ?? const [];
  if (segs.length != 2 || segs.first != 'h') return null;
  final id = segs[1];
  return RegExp(r'^[A-Za-z0-9_-]{1,80}$').hasMatch(id) ? id : null;
}

/// Bağlantıdan açılan haber: belge okunur, sonra normal haber detayı gösterilir.
class SharedArticlePage extends StatefulWidget {
  const SharedArticlePage({super.key, required this.id, this.repository = const NewsRepository()});

  final String id;
  final NewsRepository repository;

  @override
  State<SharedArticlePage> createState() => _SharedArticlePageState();
}

class _SharedArticlePageState extends State<SharedArticlePage> {
  late final Future<ArticlesRecord?> _future = widget.repository.fetchArticle(widget.id).catchError((_) => null);

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    return FutureBuilder<ArticlesRecord?>(
      future: _future,
      builder: (context, snap) {
        final a = snap.data;
        if (a != null) return ArticleDetailPage(article: a, repository: widget.repository);
        return Scaffold(
          appBar: AppBar(),
          body: Center(
            child: snap.connectionState == ConnectionState.done
                ? Padding(
                    padding: const EdgeInsets.all(24),
                    child: Text(s.sharedNotFound, textAlign: TextAlign.center),
                  )
                : const CircularProgressIndicator(),
          ),
        );
      },
    );
  }
}

/// google-services.json eklenmeden derlenirse çökmek yerine yönlendirme gösterir.
class _SetupRequiredPage extends StatelessWidget {
  const _SetupRequiredPage();

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    return Scaffold(
      body: Center(
        child: Padding(
          padding: const EdgeInsets.all(32),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(Icons.cloud_off, size: 56),
              const SizedBox(height: 16),
              Text(s.setupRequired, style: Theme.of(context).textTheme.titleMedium, textAlign: TextAlign.center),
              const SizedBox(height: 8),
              Text(s.setupRequiredDesc, textAlign: TextAlign.center),
            ],
          ),
        ),
      ),
    );
  }
}
