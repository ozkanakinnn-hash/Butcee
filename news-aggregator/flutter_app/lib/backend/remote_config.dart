import 'dart:async';

import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:flutter/foundation.dart';

/// Uzaktan ayarlar: Firestore `app_config/main` belgesi (Firebase Console'dan düzenlenir, uygulama
/// güncellemesi gerekmez). Belge yoksa veya bir alan eksikse varsayılan değer kullanılır.
///
/// ```
/// app_config/main {
///   show_live_scores: true,     // canlı skor şeridi
///   show_market: true,          // sağ menüdeki piyasa paneli
///   show_briefing: true,        // "5 dakikada gündem" kartı
///   ads_enabled: true,          // tüm reklamlar
///   announcement: "",           // ana sayfada duyuru şeridi (boşsa gizli)
///   announcement_url: "",       // duyuruya dokununca açılacak adres (isteğe bağlı)
///   announcement_level: "info", // info | warning
///   min_build: 0,               // bu derleme numarasından eskiler "güncelle" uyarısı görür
///   update_url: "",             // güncelleme bağlantısı (Play Store sayfası)
///   live_stale_minutes: 20,     // skoru bu kadar dakikadır güncellenmeyen canlı maç gizlenir
///   home_sections: [...],       // "Bugün" panosunun varsayılan bölüm sırası (briefing, picks, interests,
///                               //   stories, local, continue, saved, shortcuts) — kullanıcı kendi sırasını seçebilir
///   home_hidden_sections: [...],// herkes için gizlenecek bölümler (ör. sorunlu bir bölümü geçici kapatmak)
///   full_feed: false,           // Android "Tüm haberler" akışı (yayıncı başlıkları); varsayılan kapalı: yalnız doğrulanmış olaylar
///   bulletin_paper: true,       // Bugün'de gazete düzeninde bülten (false → eski kartlı seçki)
///   share_links: true,          // paylaşımda Haber Akışı sayfası bağlantısı (false → yayıncı bağlantısı)
///   // 1.2 arayüzü:
///   tabs: [...],                // alt bar sırası (news, breaking, live, me); listede olmayan gizlenir, news ve me kalır
///   tab_labels: {live: "…"},    // sekme adını değiştirmek için
///   live_sections: [...],       // Canlı Takip bölümleri ve sırası (quakes, scores, markets, weather)
///   show_lead: true,            // Bugün'ün üstündeki günün manşeti
///   lead_photo: true,           // manşette fotoğraf (false → yazılı manşet)
///   show_data_strip: true,      // hava · dolar · altın şeridi
///   quake_alert_min: 5,         // bu büyüklükten itibaren ana sayfada uyarı, Canlı Takip'te üst sıra
///   today_count: 15,            // Bugün'deki haber sayısı
/// }
/// ```
@immutable
class RemoteConfig {
  const RemoteConfig({
    this.showLiveScores = true,
    this.showMarket = true,
    this.showBriefing = true,
    this.adsEnabled = true,
    this.announcement = '',
    this.announcementUrl = '',
    this.announcementWarning = false,
    this.minBuild = 0,
    this.updateUrl = '',
    this.liveStaleMinutes = 20,
    this.homeSections = const [],
    this.hiddenSections = const {},
    this.verifiedFeed = true,
    this.fullFeed = false,
    this.bulletinPaper = true,
    this.shareLinks = true,
    this.tabs = const [],
    this.tabLabels = const {},
    this.liveSections = const [],
    this.showLead = true,
    this.leadPhoto = true,
    this.showDataStrip = true,
    this.quakeAlertMin = 5,
    this.todayCount = 15,
  });

  factory RemoteConfig.fromMap(Map<String, dynamic>? d) {
    if (d == null) return const RemoteConfig();
    bool flag(String k, bool def) => d[k] is bool ? d[k] as bool : def;
    String text(String k) => (d[k] is String ? d[k] as String : '').trim();
    int number(String k, int def) => d[k] is num ? (d[k] as num).toInt() : def;
    List<String> list(String k) => [
      if (d[k] is List)
        for (final e in d[k] as List)
          if (e is String) e,
    ];
    return RemoteConfig(
      showLiveScores: flag('show_live_scores', true),
      showMarket: flag('show_market', true),
      showBriefing: flag('show_briefing', true),
      adsEnabled: flag('ads_enabled', true),
      announcement: text('announcement'),
      announcementUrl: text('announcement_url'),
      announcementWarning: text('announcement_level') == 'warning',
      minBuild: number('min_build', 0),
      updateUrl: text('update_url'),
      liveStaleMinutes: number('live_stale_minutes', 20).clamp(5, 240),
      homeSections: [
        for (final e in (d['home_sections'] as List?) ?? const [])
          if (e is String) e,
      ],
      hiddenSections: {
        for (final e in (d['home_hidden_sections'] as List?) ?? const [])
          if (e is String) e,
      },
      verifiedFeed: flag('verified_feed', true),
      fullFeed: flag('full_feed', false),
      bulletinPaper: flag('bulletin_paper', true),
      shareLinks: flag('share_links', true),
      tabs: list('tabs'),
      tabLabels: {
        if (d['tab_labels'] is Map)
          for (final e in (d['tab_labels'] as Map).entries)
            if (e.value is String && (e.value as String).trim().isNotEmpty) '${e.key}': (e.value as String).trim(),
      },
      liveSections: list('live_sections'),
      showLead: flag('show_lead', true),
      leadPhoto: flag('lead_photo', true),
      showDataStrip: flag('show_data_strip', true),
      quakeAlertMin: d['quake_alert_min'] is num ? (d['quake_alert_min'] as num).toDouble().clamp(3, 9) : 5,
      todayCount: number('today_count', 15).clamp(5, 30),
    );
  }

  /// 1.2: akışta yalnız doğrulanmış olaylar (sunucu: editor-ozet.js `verified`). Uzaktan kapatılabilir (app_config/main.verified_feed).
  final bool verifiedFeed;

  /// Uzaktan kapatma düğmeleri (1.1.2 güvenlik ağı): yeni özellik sorun çıkarırsa güncelleme beklemeden kapatılır.
  final bool fullFeed;
  final bool bulletinPaper;
  final bool shareLinks;

  final bool showLiveScores;
  final bool showMarket;
  final bool showBriefing;
  final bool adsEnabled;
  final String announcement;
  final String announcementUrl;
  final bool announcementWarning;
  final int minBuild;
  final String updateUrl;
  final int liveStaleMinutes;
  final List<String> homeSections;
  final Set<String> hiddenSections;

  // ── 1.2 arayüzü (alan açıklamaları yukarıda) ──
  final List<String> tabs;
  final Map<String, String> tabLabels;
  final List<String> liveSections;
  final bool showLead;
  final bool leadPhoto;
  final bool showDataStrip;
  final double quakeAlertMin;
  final int todayCount;

  /// Alt bar sekmeleri: uzaktan verilen sıra; bilinmeyen kimlik atılır. Gündem ve Sana Özel her zaman bulunur
  /// (ayarlara ulaşılamayan bir uygulama kalmasın).
  static const defaultTabs = ['news', 'breaking', 'live', 'me'];
  List<String> get visibleTabs {
    final out = <String>[];
    for (final t in tabs.isEmpty ? defaultTabs : tabs) {
      if (defaultTabs.contains(t) && !out.contains(t)) out.add(t);
    }
    if (!out.contains('news')) out.insert(0, 'news');
    if (!out.contains('me')) out.add('me');
    return out;
  }

  /// Canlı Takip bölümleri; Piyasa ve Skorlar eski düğmelerle de (show_market, show_live_scores) kapatılabilir.
  static const defaultLiveSections = ['quakes', 'markets', 'weather', 'scores'];
  List<String> get visibleLiveSections {
    final out = <String>[];
    for (final t in liveSections.isEmpty ? defaultLiveSections : liveSections) {
      if (!defaultLiveSections.contains(t) || out.contains(t)) continue;
      if (t == 'markets' && !showMarket || t == 'scores' && !showLiveScores) continue;
      out.add(t);
    }
    return out;
  }

  /// Bu derleme güncellenmeli mi?
  bool needsUpdate(int build) => minBuild > 0 && build > 0 && build < minBuild;
}

/// `app_config/main` belgesini canlı dinler; son değeri tutar.
class RemoteConfigService extends ValueNotifier<RemoteConfig> {
  RemoteConfigService._() : super(const RemoteConfig());

  static final instance = RemoteConfigService._();

  StreamSubscription<DocumentSnapshot<Map<String, dynamic>>>? _sub;

  /// Firebase başlatıldıktan sonra bir kez çağrılır. Hata olursa varsayılanlar geçerli kalır.
  void start({FirebaseFirestore? firestore}) {
    if (_sub != null) return;
    _sub = (firestore ?? FirebaseFirestore.instance)
        .doc('app_config/main')
        .snapshots()
        .listen((d) => value = RemoteConfig.fromMap(d.data()), onError: (Object e) => debugPrint('Uzaktan ayar: $e'));
  }

  /// Testler için.
  @visibleForTesting
  void debugSet(RemoteConfig config) => value = config;
}
