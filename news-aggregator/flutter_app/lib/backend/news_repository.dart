import 'dart:convert';

import 'package:cloud_firestore/cloud_firestore.dart';

import '../config.dart';
import 'remote_config.dart';
import 'schema/articles_record.dart';
import 'schema/categories_record.dart';
import 'schema/extra_records.dart';
import 'schema/football_records.dart';
import '../utils/search_text.dart';

/// Bir sayfa haber + sonraki sayfa için imleç.
class ArticlePage {
  const ArticlePage(this.items, this.lastDocument, this.hasMore);

  final List<ArticlesRecord> items;
  final DocumentSnapshot<Map<String, dynamic>>? lastDocument;
  final bool hasMore;
}

/// Firestore sorguları tek yerde. (FlutterFlow'daki "Backend Query" ayarlarının kod karşılığı.)
class NewsRepository {
  const NewsRepository({this.firestore});

  /// Testlerde sahte Firestore verilebilir; boşsa uygulamanın Firestore'u kullanılır.
  final FirebaseFirestore? firestore;

  FirebaseFirestore get _db => firestore ?? FirebaseFirestore.instance;

  /// "5 dakikada gündem": [id] boşsa en sonuncusu (briefings/latest).
  Stream<Map<String, dynamic>?> watchBriefing([String? id]) =>
      _db.doc('briefings/${(id == null || id.isEmpty) ? 'latest' : id}').snapshots().map((d) => d.data());

  /// Bülteni önce SUNUCUDAN okur (önbellekteki dünkü bülten gelmesin); çevrimdışıysa önbellekten.
  Future<Map<String, dynamic>?> fetchBriefing([String? id]) async {
    final ref = _db.doc('briefings/${(id == null || id.isEmpty) ? 'latest' : id}');
    try {
      return (await ref.get(const GetOptions(source: Source.server))).data();
    } catch (_) {
      return (await ref.get(const GetOptions(source: Source.cache))).data();
    }
  }

  /// Son depremler (quakes/latest; sunucu 2 dakikada bir yeniler).
  Stream<Map<String, dynamic>?> watchQuakes() => _db.doc('quakes/latest').snapshots().map((d) => d.data());

  /// Kategori sekmeleri: order_index'e göre sıralı, canlı dinlenir.
  Stream<List<CategoriesRecord>> watchCategories() =>
      _db.collection('categories').orderBy('order_index').snapshots().map((qs) {
        final list = qs.docs.map(CategoriesRecord.fromSnapshot).toList();
        CategoriesRecord.known
          ..clear()
          ..addAll({for (final c in list) c.id: c});
        return list;
      });

  /// Haber akışı: en yeni önce, sayfa sayfa (sonsuz kaydırma).
  /// [category] null ise "Tümü" sekmesi. Kategori filtresi için
  /// (category_id ASC, published_at DESC) birleşik dizini gerekir — firestore.indexes.json.
  ///
  /// [fromCache]: yalnızca cihazdaki önbellekten (ağ beklemeden, açılışta anında göstermek için).
  ///
  /// Son Dakika ([CategoriesRecord.isBreaking]): orderBy('breaking_at') yalnızca bu alana sahip
  /// haberleri döndürür; tek alanlı otomatik dizin yeterlidir.
  Future<ArticlePage> fetchArticles({
    CategoriesRecord? category,
    DocumentSnapshot<Map<String, dynamic>>? startAfter,
    int pageSize = AppConfig.pageSize,
    bool fromCache = false,
    bool? verified,
  }) async {
    // 1.2: yalnız doğrulanmış olaylar (yapay zekâ özeti + telifsiz görsel). Sunucu henüz hiç doğrulanmış olay
    // yazmadıysa (ilk kurulum) uygulama boş kalmasın diye eski akışa düşülür.
    final useVerified = verified ?? RemoteConfigService.instance.value.verifiedFeed;
    if (useVerified) {
      final v = await _fetchVerified(category: category, startAfter: startAfter, pageSize: pageSize, fromCache: fromCache);
      if (v.items.isNotEmpty || startAfter != null || fromCache) return v;
    }
    Query<Map<String, dynamic>> base = _db.collection('articles');
    final breakingTab = category != null && category.isBreaking;
    if (breakingTab) {
      base = base.orderBy('breaking_at', descending: true);
    } else {
      if (category != null) base = base.where('category_id', isEqualTo: category.reference);
      base = base.orderBy('published_at', descending: true);
    }
    // Son Dakika olarak işaretlenmiş haberler Gündem'de gösterilmez; elenenler yüzünden sayfa kısa kalmasın diye
    // en fazla 3 tur doldurulur. Yalnızca Gündem'de gizlenir (Gündem ile Son Dakika aynı haberleri tekrar etmesin). Konu sekmelerinde
    // (Ekonomi, Spor…) son dakika olan haber de görünür; yoksa bu sekmeler boş kalıyordu.
    final hideBreaking = category != null && !breakingTab && category.id == 'gundem';
    // Tümü akışında yalnızca konu sekmesine ait haberler (Investing vb.) gösterilmez — son dakika değilse.
    final allFeed = category == null;
    final filtering = hideBreaking || allFeed;
    final items = <ArticlesRecord>[];
    // Aşama 8: Gündem'in ilk sayfasında editörün seçtiği haberler (sunucu: app_config/gundem, önem puanı ≥ 75) en üstte.
    final picked = <String>{};
    if (hideBreaking && startAfter == null && !fromCache) {
      for (final a in await _editorPicks()) {
        if (a.isBreaking || !picked.add(a.id)) continue;
        items.add(a);
      }
    }
    var cursor = startAfter;
    var hasMore = true;
    for (var round = 0; round < 3 && hasMore && items.length < pageSize; round++) {
      var q = base.limit(pageSize);
      if (cursor != null) q = q.startAfterDocument(cursor);
      final snap = await q.get(fromCache ? const GetOptions(source: Source.cache) : null);
      final page = snap.docs.map(ArticlesRecord.fromSnapshot);
      items.addAll(
        hideBreaking
            ? page.where((a) => !a.isBreaking && !picked.contains(a.id))
            : allFeed
            ? page.where((a) => a.showInAllFeed)
            : breakingTab
            ? page.where((a) => a.isBreaking) // sunucu zaten süzer; cihazda da garantiye al
            : page,
      );
      if (snap.docs.isNotEmpty) cursor = snap.docs.last;
      hasMore = snap.docs.length == pageSize;
      if (!filtering) break;
    }
    return ArticlePage(items, cursor, hasMore);
  }

  /// Doğrulanmış olaylar: `verified == true` (olayın lider haberi; aynı olay tek kart), en yeni doğrulanan önce.
  /// Dizinler: (verified, verified_at) ve (verified, category_id, verified_at).
  Future<ArticlePage> _fetchVerified({
    CategoriesRecord? category,
    DocumentSnapshot<Map<String, dynamic>>? startAfter,
    int pageSize = AppConfig.pageSize,
    bool fromCache = false,
  }) async {
    Query<Map<String, dynamic>> q = _db.collection('articles').where('verified', isEqualTo: true);
    if (category != null) q = q.where('category_id', isEqualTo: category.reference);
    q = q.orderBy('verified_at', descending: true).limit(pageSize);
    if (startAfter != null) q = q.startAfterDocument(startAfter);
    final snap = await q.get(fromCache ? const GetOptions(source: Source.cache) : null);
    final items = snap.docs.map(ArticlesRecord.fromSnapshot).toList();
    return ArticlePage(items, snap.docs.isEmpty ? startAfter : snap.docs.last, snap.docs.length == pageSize);
  }

  /// Editör seçimi (app_config/gundem): önem puanı 75 ve üstü, en fazla 10 haber, sunucudaki sırayla.
  /// Belge yoksa ya da okunamazsa boş liste (Gündem eskisi gibi çalışır).
  Future<List<ArticlesRecord>> _editorPicks() async {
    try {
      final doc = await _db.doc('app_config/gundem').get();
      final raw = (doc.data()?['items'] as List?) ?? const [];
      final ids = <String>[];
      for (final e in raw) {
        if (e is Map && e['id'] is String && ((e['onem'] as num?) ?? 0) >= 75) ids.add(e['id'] as String);
      }
      if (ids.isEmpty) return const [];
      final snap = await _db.collection('articles').where(FieldPath.documentId, whereIn: ids.take(10).toList()).get();
      final byId = {for (final d in snap.docs) d.id: ArticlesRecord.fromSnapshot(d)};
      return [
        for (final id in ids)
          if (byId[id] != null) byId[id]!,
      ];
    } catch (_) {
      return const [];
    }
  }

  /// Yapay zekâ editörünün seçimi (app_config/gundem), sunucudaki önem sırasıyla.
  Stream<List<EditorPick>> watchEditorPicks() => _db.doc('app_config/gundem').snapshots().map((d) {
    final raw = (d.data()?['items'] as List?) ?? const [];
    return [
      for (final e in raw)
        if (e is Map && e['id'] is String && '${e['title'] ?? ''}'.isNotEmpty) EditorPick.fromMap(e),
    ];
  });

  /// Editörün seçimi, tek sefer okuma (pano).
  Future<List<EditorPick>> fetchEditorPicks() async {
    final d = await _db.doc('app_config/gundem').get();
    final raw = (d.data()?['items'] as List?) ?? const [];
    return [
      for (final e in raw)
        if (e is Map && e['id'] is String && '${e['title'] ?? ''}'.isNotEmpty) EditorPick.fromMap(e),
    ];
  }

  /// Tek haber (editör seçiminden açılınca). Bulunamazsa null.
  Future<ArticlesRecord?> fetchArticle(String id) async {
    if (id.isEmpty) return null;
    final d = await _db.collection('articles').doc(id).get();
    return d.exists ? ArticlesRecord.fromSnapshot(d) : null;
  }

  /// Birden çok haberi kimlikle okur (en fazla 30; sırayı korur).
  Future<List<ArticlesRecord>> fetchArticlesByIds(List<String> ids) async {
    final list = ids.where((e) => e.isNotEmpty).toSet().take(30).toList();
    if (list.isEmpty) return const [];
    final out = <String, ArticlesRecord>{};
    for (var i = 0; i < list.length; i += 10) {
      final part = list.sublist(i, (i + 10).clamp(0, list.length));
      final snap = await _db.collection('articles').where(FieldPath.documentId, whereIn: part).get();
      for (final d in snap.docs) {
        out[d.id] = ArticlesRecord.fromSnapshot(d);
      }
    }
    return [for (final id in list) if (out[id] != null) out[id]!];
  }

  /// Yerel haberler: bir ilde geçen son haberler (dizin: cities array-contains + published_at desc).
  Future<List<ArticlesRecord>> fetchCityArticles(String city, {int limit = 10}) async {
    if (city.isEmpty) return const [];
    final snap = await _db
        .collection('articles')
        .where('cities', arrayContains: city)
        .orderBy('published_at', descending: true)
        .limit(limit)
        .get();
    return snap.docs.map(ArticlesRecord.fromSnapshot).toList();
  }

  /// Bir kategorinin son haberleri ("Takip ettiğin alanlar" bölümü).
  Future<List<ArticlesRecord>> latestInCategory(CategoriesRecord c, {int limit = 3}) async {
    final page = await fetchArticles(category: c, pageSize: limit);
    return page.items.take(limit).toList();
  }

  /// Bildirimden açılan haberin tam kaydı (özet, görsel, kaynaklar). Bulunamazsa null.
  Future<ArticlesRecord?> fetchArticleByUrl(String url) async {
    if (url.isEmpty) return null;
    final snap = await _db.collection('articles').where('original_url', isEqualTo: url).limit(1).get();
    return snap.docs.isEmpty ? null : ArticlesRecord.fromSnapshot(snap.docs.first);
  }

  /// Haber detayındaki "Aynı konuda diğer haberler": başlığın en ayırt edici kelimesiyle arama.
  Future<List<ArticlesRecord>> relatedArticles(ArticlesRecord a, {int limit = 4}) async {
    final word = relatedKeyword(a.title);
    if (word == null) return const [];
    final found = await searchArticles(word, limit: 20);
    final seen = <String>{a.title.trim().toLowerCase()};
    return found.where((x) => x.id != a.id && seen.add(x.title.trim().toLowerCase())).take(limit).toList();
  }

  /// Süper Lig takımları (bu sezon ligde olanlar, Türkçe alfabeye göre).
  Stream<List<TeamRecord>> watchTeams() => _db.collection('football_teams').snapshots().map((qs) {
    final list = qs.docs.map(TeamRecord.fromSnapshot).where((t) => t.active).toList();
    list.sort((a, b) => foldForSearch(a.name).compareTo(foldForSearch(b.name)));
    return list;
  });

  /// Takip edilen takımların son/sıradaki maçları (bot 3 günden eskileri siler).
  /// arrayContainsAny en fazla 10 değer alır; sıralama istemcide yapılır (ek dizin gerekmez).
  Stream<List<MatchRecord>> watchMatches(List<String> teamIds) {
    if (teamIds.isEmpty) return Stream.value(const []);
    return _db
        .collection('matches')
        .where('team_ids', arrayContainsAny: teamIds.take(10).toList())
        .limit(30)
        .snapshots()
        .map((qs) {
          final list = qs.docs.map(MatchRecord.fromSnapshot).toList();
          // Canlı olanlar önce, sonra başlama saatine göre (yakın olan önce)
          final now = DateTime.now();
          list.sort((a, b) {
            if (a.isLive != b.isLive) return a.isLive ? -1 : 1;
            return a.kickoff.difference(now).abs().compareTo(b.kickoff.difference(now).abs());
          });
          return list;
        });
  }

  Stream<MatchRecord?> watchMatch(int fixtureId) =>
      _db.doc('matches/$fixtureId').snapshots().map((d) => d.exists ? MatchRecord.fromSnapshot(d) : null);

  /// Haberlerde arama: en uzun kelimenin ön ekiyle `array-contains` sorgusu (birleşik dizin:
  /// search_keywords + published_at DESC), diğer kelimeler istemcide başlık+kaynakta süzülür.
  Future<List<ArticlesRecord>> searchArticles(String query, {int limit = 40}) async {
    final plan = searchPlan(query);
    if (plan == null) return const [];
    final snap = await _db
        .collection('articles')
        .where('search_keywords', arrayContains: plan.key)
        .orderBy('published_at', descending: true)
        .limit(limit)
        .get();
    return snap.docs.map(ArticlesRecord.fromSnapshot).where((a) {
      final hay = foldForSearch('${a.title} ${a.sourceName}');
      return plan.words.every(hay.contains);
    }).toList();
  }

  /// Kullanıcının konularına giden son bildirimler (en yeni önce; belge kimliği ters zaman damgası).
  Stream<List<NotificationRecord>> watchNotifications(Set<String> topics, {int limit = 60}) {
    if (topics.isEmpty) return Stream.value(const []);
    return _db
        .collection('notifications')
        .where('topics', arrayContainsAny: topics.take(30).toList())
        .limit(limit)
        .snapshots()
        .map((qs) {
          // Sunucu kimlikleri zaten yeniden eskiye sıralar; cihazda da garantiye al.
          final list = qs.docs.map(NotificationRecord.fromSnapshot).toList();
          final epoch = DateTime.fromMillisecondsSinceEpoch(0);
          list.sort((a, b) => (b.sentAt ?? epoch).compareTo(a.sentAt ?? epoch));
          return list;
        });
  }

  /// Skorlar sekmesi: başlama saati verilen aralıktaki tüm maçlar (bot bugünün fikstürünü yazar, 3 günden eskileri siler).
  /// Tek alanlı aralık sorgusu: ek dizin gerekmez.
  Stream<List<MatchRecord>> watchMatchesBetween(DateTime from, DateTime to) => _db
      .collection('matches')
      .where('kickoff', isGreaterThanOrEqualTo: Timestamp.fromDate(from))
      .where('kickoff', isLessThan: Timestamp.fromDate(to))
      .limit(60)
      .snapshots()
      .map((qs) {
        final list = qs.docs.map(MatchRecord.fromSnapshot).toList();
        list.sort((a, b) {
          if (a.isLive != b.isLive) return a.isLive ? -1 : 1;
          return a.kickoff.compareTo(b.kickoff);
        });
        return list;
      });

  /// Widget özeti (sunucu: widget-doc.js → app_config/widget.json): başlıklar, son deprem, piyasa, canlı maç.
  Future<Map<String, dynamic>?> fetchWidgetDoc() async {
    final d = await _db.doc('app_config/widget').get();
    final raw = d.data()?['json'];
    if (raw is! String || raw.isEmpty) return null;
    final v = jsonDecode(raw);
    return v is Map<String, dynamic> ? v : null;
  }

  /// Piyasa grafikleri için saatlik geçmiş (son 14 gün).
  Stream<MarketHistory> watchMarketHistory() => _db
      .doc('market/history')
      .snapshots()
      .map((d) => d.exists ? MarketHistory.fromMap(d.data()!) : const MarketHistory.empty());

  /// Piyasa verileri (bot 30 dakikada bir günceller).
  Stream<MarketSnapshot?> watchMarket() =>
      _db.doc('market/latest').snapshots().map((d) => d.exists ? MarketSnapshot.fromMap(d.data()!) : null);
}
