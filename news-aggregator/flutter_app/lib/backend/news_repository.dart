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
  const NewsRepository({this.firestore, this.fullFeed});

  /// Testlerde sahte Firestore verilebilir; boşsa uygulamanın Firestore'u kullanılır.
  final FirebaseFirestore? firestore;

  /// "Tüm haberler" akışı (Android): doğrulanmış olaylar + diğer güncel haberler (yayıncı başlığı, kaynak, saat).
  /// null → [AppConfig.fullFeed] (Android'de açık, iOS'ta kapalı: Apple 4.2.2 gereği yalnız doğrulanmış olaylar).
  final bool? fullFeed;
  bool get _full => fullFeed ?? (AppConfig.fullFeed && RemoteConfigService.instance.value.fullFeed);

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
  /// Son Dakika zaman çizelgesi: son 7 günde (sessiz günde sayfa boş kalmasın) son dakikaya girmiş olaylar (`sd_at`, sunucunun son dakika masası
  /// yazar; kalıcı), en yeni önce, canlı dinleme. Tek alanlı aralık sorgusu → ek dizin gerekmez. Şu an süren son
  /// dakikalar [ArticlesRecord.isLiveBreaking] ile işaretlenir.
  Stream<List<ArticlesRecord>> watchBreakingTimeline({DateTime? now, int limit = 40}) {
    final since = (now ?? DateTime.now()).subtract(const Duration(days: 7));
    return _db
        .collection('articles')
        .where('sd_at', isGreaterThanOrEqualTo: Timestamp.fromDate(since))
        .orderBy('sd_at', descending: true)
        .limit(limit)
        .snapshots()
        .map((qs) => sortBreakingTimeline(qs.docs.map(ArticlesRecord.fromSnapshot).where((a) => a.verified).toList()));
  }

  Stream<Map<String, dynamic>?> watchQuakes() => _db.doc('quakes/latest').snapshots().map((d) => d.data());

  /// Dolu kategoriler (sunucu bakım turunda yazar: son 3 günde doğrulanmış olayı olanlar). Belge yoksa null →
  /// tüm sekmeler gösterilir (geriye uyumlu).
  Stream<Set<String>?> watchFilledCategories() => _db.doc('app_config/kategoriler').snapshots().map((d) {
        final raw = d.data()?['dolu'];
        return raw is List ? raw.whereType<String>().toSet() : null;
      });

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
  }) {
    // 1.1.1 (Apple 4.2.2): uygulama YALNIZCA doğrulanmış olayları gösterir (yapay zekâ başlığı + özeti + lisanslı
    // görsel). Yayıncı başlığı/fotoğrafıyla eski akış yoktur; doğrulanmış olay yoksa sekme boş durum gösterir.
    // Gündem = tüm doğrulanmış olaylar; diğer sekmeler kendi kategorisi.
    final cat = category == null || category.id == 'gundem' ? null : category;
    if (_full) return _fetchLatest(category: cat, startAfter: startAfter, pageSize: pageSize, fromCache: fromCache);
    return _fetchVerified(category: cat, startAfter: startAfter, pageSize: pageSize, fromCache: fromCache);
  }

  /// Tüm haberler (Android): en yeni önce. Son Dakika sekmesi `breaking_at`, kategori sekmeleri `category_id`
  /// (dizin: category_id + published_at). Aynı olayın doğrulanmış kaydı dışındaki haberleri (AI başlığı yazılmış ama
  /// lider olmayan) gösterilmez: olay tek kartta toplanır. Gündem'de yalnız konu sekmesine ait haberler (Investing vb.)
  /// görünmez; elenenler yüzünden sayfa kısa kalmasın diye en çok 3 tur doldurulur.
  Future<ArticlePage> _fetchLatest({
    CategoriesRecord? category,
    DocumentSnapshot<Map<String, dynamic>>? startAfter,
    int pageSize = AppConfig.pageSize,
    bool fromCache = false,
  }) async {
    Query<Map<String, dynamic>> base = _db.collection('articles');
    final breakingTab = category != null && category.isBreaking;
    if (breakingTab) {
      base = base.orderBy('breaking_at', descending: true);
    } else {
      if (category != null) base = base.where('category_id', isEqualTo: category.reference);
      base = base.orderBy('published_at', descending: true);
    }
    bool keep(ArticlesRecord a) {
      if (a.aiTitle.isNotEmpty && !a.verified) return false; // olayın lideri ayrı kartta
      if (breakingTab) return a.isBreaking;
      if (category == null) return a.showInAllFeed;
      return true;
    }

    final items = <ArticlesRecord>[];
    var cursor = startAfter;
    var hasMore = true;
    for (var round = 0; round < 3 && hasMore && items.length < pageSize; round++) {
      var q = base.limit(pageSize);
      if (cursor != null) q = q.startAfterDocument(cursor);
      final snap = await q.get(fromCache ? const GetOptions(source: Source.cache) : null);
      items.addAll(snap.docs.map(ArticlesRecord.fromSnapshot).where(keep));
      if (snap.docs.isNotEmpty) cursor = snap.docs.last;
      hasMore = snap.docs.length == pageSize;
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
    if (category != null && category.reference.id == 'gundem') {
      // Son dakika kaynaklarının gündem haberleri "son-dakika" kategorisiyle kayıtlı: Gündem ikisini birlikte gösterir
      q = q.where('category_id', whereIn: [category.reference, _db.collection('categories').doc('son-dakika')]);
    } else if (category != null) {
      q = q.where('category_id', isEqualTo: category.reference);
    }
    q = q.orderBy('verified_at', descending: true).limit(pageSize);
    if (startAfter != null) q = q.startAfterDocument(startAfter);
    final snap = await q.get(fromCache ? const GetOptions(source: Source.cache) : null);
    final items = snap.docs.map(ArticlesRecord.fromSnapshot).toList();
    return ArticlePage(items, snap.docs.isEmpty ? startAfter : snap.docs.last, snap.docs.length == pageSize);
  }

  /// Yapay zekâ editörünün seçimi — YALNIZ doğrulanmış olaylardan. Sıra: sunucudaki yapay zekâ editörünün önem
  /// sırası (app_config/gundem; olayın herhangi bir haberi listedeyse eşleşir), kalanlar doğrulama puanına göre.
  /// Başlık her zaman yapay zekâ başlığıdır (yayıncı başlığı değil).
  Future<List<VerifiedPick>> fetchVerifiedPicks({int limit = 30}) async {
    final page = await _fetchVerified(pageSize: limit);
    final stories = page.items.where((a) => a.hasVerifiedContent).toList();
    final order = <String, ({int rank, int onem})>{};
    try {
      final doc = await _db.doc('app_config/gundem').get();
      final raw = (doc.data()?['items'] as List?) ?? const [];
      for (final (i, e) in raw.indexed) {
        if (e is Map && e['id'] is String) {
          order.putIfAbsent(e['id'] as String, () => (rank: i, onem: (e['onem'] as num?)?.toInt() ?? 0));
        }
      }
    } catch (_) {} // editör listesi okunamazsa doğrulama puanı sırası
    return rankVerifiedPicks(stories, order);
  }

  /// Eski arayüz uyumluluğu: editör seçimleri (yalnız doğrulanmış olaylar, yapay zekâ başlığıyla).
  Future<List<EditorPick>> fetchEditorPicks() async => [for (final p in await fetchVerifiedPicks()) p.toEditorPick()];

  Stream<List<EditorPick>> watchEditorPicks() => Stream.fromFuture(fetchEditorPicks());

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
      final snap = await _db.collection('articles').where(FieldPath.documentId, whereIn: part).limit(part.length).get();
      for (final d in snap.docs) {
        out[d.id] = ArticlesRecord.fromSnapshot(d);
      }
    }
    return [
      for (final id in list)
        if (out[id] != null) out[id]!,
    ];
  }

  /// Yerel haberler: bir ilde geçen son haberler (dizin: cities array-contains + published_at desc).
  Future<List<ArticlesRecord>> fetchCityArticles(String city, {int limit = 10}) async {
    if (city.isEmpty) return const [];
    final snap = await _db
        .collection('articles')
        .where('cities', arrayContains: city)
        .orderBy('published_at', descending: true)
        .limit(AppConfig.maxArticlesQuery)
        .get();
    // Yalnız doğrulanmış olaylar (yayıncı başlığı listelenmez)
    return snap.docs
        .map(ArticlesRecord.fromSnapshot)
        .where((a) => a.verified && a.hasVerifiedContent)
        .take(limit)
        .toList();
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
    final word = relatedKeyword(a.displayTitle);
    if (word == null) return const [];
    final found = await searchArticles(word, limit: 20);
    final seen = <String>{a.displayTitle.trim().toLowerCase()};
    return found.where((x) => x.id != a.id && seen.add(x.displayTitle.trim().toLowerCase())).take(limit).toList();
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
    // 1.1.2: doğrudan doğrulanmış olaylarda aranır (verified + search_keywords + verified_at bileşik dizini).
    // Eskiden önce tüm haberlerden en yeni 50 eşleşme alınıp sonra süzülüyordu; sık kelimelerde ("altın",
    // "deprem") 50'nin hiçbiri doğrulanmış çıkmadığı için arama boş dönüyordu.
    final snap = await _db
        .collection('articles')
        .where('verified', isEqualTo: true)
        .where('search_keywords', arrayContains: plan.key)
        .orderBy('verified_at', descending: true)
        .limit(AppConfig.maxArticlesQuery)
        .get();
    return snap.docs
        .map(ArticlesRecord.fromSnapshot)
        .where((a) {
          if (!a.hasVerifiedContent) return false;
          final hay = foldForSearch('${a.title} ${a.aiTitle} ${a.sourceName}');
          return plan.words.every(hay.contains);
        })
        .take(limit)
        .toList();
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

/// Yapay zekâ editörünün seçtiği doğrulanmış olay (Bugün manşeti / Senin İçin).
class VerifiedPick {
  const VerifiedPick({required this.article, this.onem = 0, this.rank = 999});

  final ArticlesRecord article;

  /// Yapay zekâ editörünün önem puanı (0: listede yok).
  final int onem;
  final int rank;

  int get sources => article.brief?.sourceCount ?? article.verify?.groups ?? 0;

  EditorPick toEditorPick() => EditorPick(
    id: article.id,
    title: article.displayTitle,
    url: article.originalUrl,
    source: article.sourceName,
    sources: sources,
    categoryId: article.categoryId?.id ?? '',
    onem: onem,
    dogruluk: article.verify?.score ?? 0,
  );
}

/// Sıralama (saf, test edilir): yapay zekâ editörünün listesindekiler onun sırasıyla önce; olayın lider kaydı ya da
/// olaydaki herhangi bir haber listedeyse eşleşir. Kalanlar doğrulama puanı (eşitse yenilik) sırasıyla.
List<VerifiedPick> rankVerifiedPicks(List<ArticlesRecord> stories, Map<String, ({int rank, int onem})> order) {
  ({int rank, int onem})? match(ArticlesRecord a) {
    ({int rank, int onem})? best;
    for (final id in [a.id, a.storyId, ...a.storyItems.map((i) => i.id)]) {
      final o = order[id];
      if (o != null && (best == null || o.rank < best.rank)) best = o;
    }
    return best;
  }

  final picks = [
    for (final a in stories)
      if (match(a) case final m?) VerifiedPick(article: a, onem: m.onem, rank: m.rank) else VerifiedPick(article: a),
  ];
  picks.sort((x, y) {
    final r = x.rank.compareTo(y.rank);
    if (r != 0) return r;
    final v = (y.article.verify?.score ?? 0).compareTo(x.article.verify?.score ?? 0);
    if (v != 0) return v;
    return (y.article.publishedAt ?? DateTime(0)).compareTo(x.article.publishedAt ?? DateTime(0));
  });
  return picks;
}


/// Zaman çizelgesi sırası: şu an süren son dakikalar üstte, sonra en yeni son dakika önce.
List<ArticlesRecord> sortBreakingTimeline(List<ArticlesRecord> items) {
  final list = [...items];
  list.sort((a, b) {
    if (a.isLiveBreaking != b.isLiveBreaking) return a.isLiveBreaking ? -1 : 1;
    final ta = a.sdAt ?? a.breakingAt ?? a.verifiedAt ?? a.publishedAt ?? DateTime(2000);
    final tb = b.sdAt ?? b.breakingAt ?? b.verifiedAt ?? b.publishedAt ?? DateTime(2000);
    return tb.compareTo(ta);
  });
  return list;
}
