import 'package:flutter/material.dart';
import 'package:shared_preferences/shared_preferences.dart';

/// Ana akıştaki haber dizilimi.
enum FeedLayout {
  /// İlk haber büyük kart, diğerleri sağda küçük görselli liste (varsayılan)
  standard,

  /// Her haber büyük görselli kart
  large,

  /// Görselsiz, yalnızca başlık ve kaynak (en çok haber sığar)
  compact,
}

/// Kullanıcı tercihleri: dil, tema ve ilgi alanları (sıralı kategori kimlikleri).
/// SharedPreferences'ta, yalnızca cihazda saklanır.
class AppSettings extends ChangeNotifier {
  AppSettings._(this._prefs);

  static const _languageKey = 'language';
  static const _themeKey = 'theme_mode';
  static const _interestsKey = 'interests';
  static const _newsNotifKey = 'notify_news';
  static const _matchNotifKey = 'notify_matches';

  /// Yerel (Kotlin) "Daha az bildirim" düğmesi de bu anahtarı yazar: FlutterSharedPreferences → flutter.notif_level
  static const notifLevelKey = 'notif_level';
  static const _bulletinKey = 'notify_bulletins';
  static const _weatherKey = 'weather_card';
  static const _teamsKey = 'followed_teams';
  static const _topicsKey = 'subscribed_topics';
  static const _layoutKey = 'feed_layout';
  static const _observanceKey = 'notify_observances';
  static const _analyticsKey = 'analytics_enabled';
  static const _localQuakeKey = 'notify_local_quakes';
  static const _quakeKey = 'notify_earthquakes';
  // Android tarafı (LiveScoreNotifier.kt) aynı anahtarı "flutter.liveScorePanel" olarak okur — adı değiştirme.
  static const _liveScoreKey = 'liveScorePanel';
  static const _recentSearchKey = 'recent_searches';
  static const _cityKey = 'home_city';
  static const _sectionsKey = 'home_sections';
  static const _hiddenSectionsKey = 'home_hidden_sections';

  /// "Bugün" panosunun bölümleri (varsayılan sıra). Uzaktan ayar (`app_config/main.home_sections`) değiştirebilir.
  /// 1.2: kaydedilenler ve geçmiş Sana Özel'de, deprem ve piyasa Canlı Takip'te; burada tekrar edilmez.
  static const homeSectionIds = ['interests', 'local', 'stories'];

  /// Futbol takım seçimi bu ilgi alanına bağlıdır.
  static const footballCategoryId = 'futbol';

  /// Takip edilebilecek en fazla takım (Firestore arrayContainsAny sınırı 10).
  static const maxTeams = 10;
  static const supportedLocales = [Locale('tr'), Locale('en')];

  /// İlk açılışta önerilen ilgi alanları (kullanıcı değiştirebilir).
  static const defaultInterests = ['son-dakika', 'gundem', 'ekonomi', 'spor', 'teknoloji'];

  final SharedPreferences _prefs;

  static Future<AppSettings> load() async {
    final s = AppSettings._(await SharedPreferences.getInstance());
    readingScale.value = s._prefs.getDouble(_readingScaleKey) ?? 1.0;
    return s;
  }

  // ── Yazı boyu (haber sayfası) ────────────────────────────────────────────
  static const _readingScaleKey = 'reading_scale';
  static const readingScales = [1.0, 1.15, 1.3];

  /// Haber sayfasının yazı boyu çarpanı; sayfa ayar nesnesi olmadan da dinleyebilsin diye ortak.
  static final readingScale = ValueNotifier<double>(1.0);

  Future<void> setReadingScale(double v) async {
    readingScale.value = v;
    await _prefs.setDouble(_readingScaleKey, v);
    notifyListeners();
  }

  // ── Dil ──────────────────────────────────────────────────────────────────
  Locale? get locale {
    final code = _prefs.getString(_languageKey);
    return code == null ? null : Locale(code);
  }

  Future<void> setLocale(Locale? value) async {
    if (value == null) {
      await _prefs.remove(_languageKey);
    } else {
      await _prefs.setString(_languageKey, value.languageCode);
    }
    notifyListeners();
  }

  // ── Tema ─────────────────────────────────────────────────────────────────
  /// 1.1.1: varsayılan koyu (lacivert gece teması); "Sistem" ve "Açık" ayarlardan seçilebilir.
  ThemeMode get themeMode => switch (_prefs.getString(_themeKey)) {
    'light' => ThemeMode.light,
    'system' => ThemeMode.system,
    _ => ThemeMode.dark,
  };

  Future<void> setThemeMode(ThemeMode mode) async {
    await _prefs.setString(_themeKey, mode.name);
    notifyListeners();
  }

  // ── İlgi alanları ────────────────────────────────────────────────────────
  /// Kullanıcı hiç seçim yapmadıysa false (ilk açılışta seçim ekranı gösterilir).
  bool get hasChosenInterests => _prefs.containsKey(_interestsKey);

  /// Takip edilen kategorilerin sıralı kimlikleri. Seçim yapılmadıysa önerilenler.
  List<String> get interests => _prefs.getStringList(_interestsKey) ?? List.of(defaultInterests);

  Future<void> setInterests(List<String> ids) async {
    await _prefs.setStringList(_interestsKey, List.unmodifiable(ids));
    notifyListeners();
  }

  // ── Bildirimler ──────────────────────────────────────────────────────────
  /// İlgi alanı haber bildirimleri (varsayılan açık; sistem izni ayrıca gerekir).
  bool get newsNotifications => _prefs.getBool(_newsNotifKey) ?? true;
  Future<void> setNewsNotifications(bool v) async {
    await _prefs.setBool(_newsNotifKey, v);
    notifyListeners();
  }

  /// Bildirim yoğunluğu (sunucu bu seviyeye göre gönderir). Varsayılan: Dengeli.
  NotifLevel get notifLevel =>
      NotifLevel.values.firstWhere((l) => l.name == _prefs.getString(notifLevelKey), orElse: () => NotifLevel.balanced);
  Future<void> setNotifLevel(NotifLevel v) async {
    await _prefs.setString(notifLevelKey, v.name);
    notifyListeners();
  }

  /// Deprem uyarıları (M≥4,5, sunucu 'deprem' konusuna gönderir). Varsayılan açık.
  bool get earthquakeAlerts => _prefs.getBool(_quakeKey) ?? true;
  Future<void> setEarthquakeAlerts(bool v) async {
    await _prefs.setBool(_quakeKey, v);
    notifyListeners();
  }

  /// Bölgemdeki depremler: seçili ilin merkezine 100 km içindeki 3,5 ve üzeri depremler (sunucu: `deprem_il_<il>` konusu).
  /// Varsayılan açık; il seçilmemişse etkisiz.
  bool get localQuakeAlerts => _prefs.getBool(_localQuakeKey) ?? true;
  Future<void> setLocalQuakeAlerts(bool v) async {
    await _prefs.setBool(_localQuakeKey, v);
    notifyListeners();
  }

  /// Sabah ve akşam "5 dakikada gündem".
  bool get bulletins => _prefs.getBool(_bulletinKey) ?? true;
  Future<void> setBulletins(bool v) async {
    await _prefs.setBool(_bulletinKey, v);
    notifyListeners();
  }

  /// Bildirim düğmesi gibi uygulama dışından yapılan değişiklikleri okur (uygulama öne gelince).
  Future<void> reloadFromDisk() async {
    final before = notifLevel;
    await _prefs.reload();
    if (notifLevel != before) notifyListeners();
  }

  /// Takip edilen takımların maç/gol bildirimleri.
  bool get matchNotifications => _prefs.getBool(_matchNotifKey) ?? true;
  Future<void> setMatchNotifications(bool v) async {
    await _prefs.setBool(_matchNotifKey, v);
    notifyListeners();
  }

  // ── Konum / hava durumu ──────────────────────────────────────────────────
  /// Ana ekrandaki hava durumu kartı (konum izni verildiğinde açılır).
  bool get weatherEnabled => _prefs.getBool(_weatherKey) ?? false;
  Future<void> setWeatherEnabled(bool v) async {
    await _prefs.setBool(_weatherKey, v);
    notifyListeners();
  }

  // ── Yerel haberler ───────────────────────────────────────────────────────
  /// Kullanıcının ili (kimlik: "izmir"); boşsa yerel bölüm il seçimi ister.
  String get city => _prefs.getString(_cityKey) ?? '';
  Future<void> setCity(String id) async {
    if (id.isEmpty) {
      await _prefs.remove(_cityKey);
    } else {
      await _prefs.setString(_cityKey, id);
    }
    notifyListeners();
  }

  // ── Bildirimler: en son görülen an (zildeki okunmamış noktası) ─────────
  static const _notifSeenKey = 'notifications_seen_at';
  DateTime? get notificationsSeenAt {
    final ms = _prefs.getInt(_notifSeenKey);
    return ms == null ? null : DateTime.fromMillisecondsSinceEpoch(ms);
  }

  Future<void> markNotificationsSeen([DateTime? at]) async {
    await _prefs.setInt(_notifSeenKey, (at ?? DateTime.now()).millisecondsSinceEpoch);
    notifyListeners();
  }

  // ── Ana sayfa düzeni ("Bugün" panosu) ───────────────────────────────────
  /// Kullanıcının bölüm sırası; hiç düzenlemediyse null (uzaktan/varsayılan sıra geçerli).
  List<String>? get homeSectionOrder => _prefs.getStringList(_sectionsKey);
  Set<String> get hiddenHomeSections => (_prefs.getStringList(_hiddenSectionsKey) ?? const []).toSet();

  Future<void> setHomeSections(List<String> order, Set<String> hidden) async {
    await _prefs.setStringList(_sectionsKey, order);
    await _prefs.setStringList(_hiddenSectionsKey, hidden.toList());
    notifyListeners();
  }

  Future<void> resetHomeSections() async {
    await _prefs.remove(_sectionsKey);
    await _prefs.remove(_hiddenSectionsKey);
    notifyListeners();
  }

  // ── Futbol ───────────────────────────────────────────────────────────────
  bool get followsFootball => interests.contains(footballCategoryId);

  /// Takip edilen takım kimlikleri (`galatasaray`, `besiktas` …).
  List<String> get followedTeams => _prefs.getStringList(_teamsKey) ?? const [];

  Future<void> setFollowedTeams(List<String> ids) async {
    await _prefs.setStringList(_teamsKey, ids.take(maxTeams).toList());
    notifyListeners();
  }

  /// Bildirim konuları: ilgi alanları → `news_<id>`, seviye → `lvl_*` (+ `calm`), bülten, takımlar → `team_<id>`.
  Set<String> get desiredTopics => {
    if (newsNotifications) ...{for (final id in interests) 'news_$id', ...notifLevel.topics, if (bulletins) 'bulletin'},
    if (matchNotifications && followsFootball)
      for (final t in followedTeams) 'team_$t',
    // Türkiye milli maçları: futbol ilgisi seçili ve canlı skor paneli açık olanlara (sunucu: football.js NATIONAL_TOPIC)
    if (followsFootball && liveScorePanel) 'national_tr',
    if (earthquakeAlerts) 'deprem',
    if (localQuakeAlerts && city.isNotEmpty) 'deprem_il_$city',
  };

  /// En son abone olunan konular (fark hesaplamak için; NotificationService kullanır).
  Set<String> get subscribedTopics => (_prefs.getStringList(_topicsKey) ?? const []).toSet();
  Future<void> setSubscribedTopics(Set<String> topics) => _prefs.setStringList(_topicsKey, topics.toList());

  // ── Haber dizilimi ───────────────────────────────────────────────────────
  /// Sade: iki dizilim (standart / kompakt). Eski "büyük kart" seçimi standarda döner.
  FeedLayout get feedLayout {
    final l = FeedLayout.values.firstWhere(
      (l) => l.name == _prefs.getString(_layoutKey),
      orElse: () => FeedLayout.standard,
    );
    return l == FeedLayout.large ? FeedLayout.standard : l;
  }

  Future<void> setFeedLayout(FeedLayout layout) async {
    await _prefs.setString(_layoutKey, layout.name);
    notifyListeners();
  }

  // ── Son aramalar ─────────────────────────────────────────────────────────
  List<String> get recentSearches => _prefs.getStringList(_recentSearchKey) ?? const [];

  Future<void> addRecentSearch(String q) async {
    final t = q.trim();
    if (t.isEmpty) return;
    final list = [t, ...recentSearches.where((e) => e.toLowerCase() != t.toLowerCase())].take(8).toList();
    await _prefs.setStringList(_recentSearchKey, list);
  }

  Future<void> clearRecentSearches() => _prefs.remove(_recentSearchKey);

  // ── Bayram ve anma günleri ───────────────────────────────────────────────
  /// Resmi bayramlarda kutlama, anma günlerinde anma bildirimi. Haber uygulamasında beklenmediği için varsayılan
  /// KAPALI (açmış kullanıcının seçimi korunur).
  /// Anonim kullanım istatistikleri (Firebase Analytics); varsayılan açık, Ayarlar'dan kapatılabilir.
  bool get analyticsEnabled => _prefs.getBool(_analyticsKey) ?? true;
  Future<void> setAnalyticsEnabled(bool v) async {
    await _prefs.setBool(_analyticsKey, v);
    notifyListeners();
  }

  bool get observanceNotifications => _prefs.getBool(_observanceKey) ?? false;
  Future<void> setObservanceNotifications(bool v) async {
    await _prefs.setBool(_observanceKey, v);
    notifyListeners();
  }

  /// Maç boyunca bildirim alanında sabit, kendini güncelleyen canlı skor paneli (Android).
  bool get liveScorePanel => _prefs.getBool(_liveScoreKey) ?? true;
  Future<void> setLiveScorePanel(bool v) async {
    await _prefs.setBool(_liveScoreKey, v);
    notifyListeners();
  }
}

/// Bildirim yoğunluğu → abone olunacak seviye konuları (sunucu: src/notify.js).
enum NotifLevel {
  important(['lvl_important', 'calm']),
  balanced(['lvl_balanced', 'calm']),
  all(['lvl_all']);

  const NotifLevel(this.topics);
  final List<String> topics;
}

/// Panoda gösterilecek bölümler, sırasıyla. Kullanıcının sırası önce; bilinmeyen kimlikler atılır,
/// yeni eklenen bölümler (uzaktan ya da varsayılan sıradaki) sona eklenir. Kullanıcının ve uzaktan gizlenenler çıkar.
List<String> resolveHomeSections({
  List<String>? userOrder,
  Set<String> userHidden = const {},
  List<String> remoteOrder = const [],
  Set<String> remoteHidden = const {},
}) {
  const known = AppSettings.homeSectionIds;
  final base = [
    for (final id in remoteOrder)
      if (known.contains(id)) id,
    for (final id in known)
      if (!remoteOrder.contains(id)) id,
  ];
  final order = userOrder == null
      ? base
      : [
          for (final id in userOrder)
            if (known.contains(id)) id,
          for (final id in base)
            if (!userOrder.contains(id)) id,
        ];
  return [
    for (final id in order)
      if (!userHidden.contains(id) && !remoteHidden.contains(id)) id,
  ];
}
