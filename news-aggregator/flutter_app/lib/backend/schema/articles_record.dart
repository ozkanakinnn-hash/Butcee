import 'package:cloud_firestore/cloud_firestore.dart';

/// `articles` koleksiyonu (Cloud Function'ın RSS'ten çektiği haberler).
class ArticlesRecord {
  ArticlesRecord._(this.reference, Map<String, dynamic> data, {String? id})
    : id = id ?? reference?.id ?? '',
      title = data['title'] as String? ?? '',
      summary = data['summary'] as String? ?? '',
      imageUrl = data['image_url'] as String? ?? '',
      originalUrl = data['original_url'] as String? ?? '',
      sourceName = data['source_name'] as String? ?? '',
      sourceLogoUrl = data['source_logo_url'] as String? ?? '',
      categoryId = data['category_id'] as DocumentReference<Map<String, dynamic>>?,
      publishedAt = (data['published_at'] as Timestamp?)?.toDate(),
      contentHash = data['content_hash'] as String? ?? '',
      breakingAt = (data['breaking_at'] as Timestamp?)?.toDate(),
      verifiedAt = (data['verified_at'] as Timestamp?)?.toDate(),
      sdAt = (data['sd_at'] as Timestamp?)?.toDate(),
      sdKademe = data['sd_kademe'] as String? ?? '',
      sdSeviye = data['sd_seviye'] as String? ?? '',
      topicOnly = data['topic_only'] as bool? ?? false,
      alsoBy = ((data['also_by'] as List?) ?? const []).whereType<String>().toList(),
      storyId = data['story_id'] as String? ?? '',
      storyItems = [
        for (final e in (data['story_items'] as List?) ?? const [])
          if (e is Map) StoryItem.fromMap(e),
      ],
      storyConflict = {
        for (final e in ((data['story_conflict'] as Map?) ?? const {}).entries)
          if (e.value is List) '${e.key}': [for (final v in e.value as List) '$v'],
      },
      cities = ((data['cities'] as List?) ?? const []).whereType<String>().toList(),
      brief = ArticleBrief.tryParse(data['brief']),
      aiTitle = data['ai_title'] as String? ?? '',
      verified = data['verified'] == true,
      verify = StoryVerification.tryParse(data['verify']),
      visual = StoryVisual.tryParse(data['visual']);

  static CollectionReference<Map<String, dynamic>> get collection => FirebaseFirestore.instance.collection('articles');

  factory ArticlesRecord.fromSnapshot(DocumentSnapshot<Map<String, dynamic>> snap) =>
      ArticlesRecord._(snap.reference, snap.data() ?? const {});

  /// Cihazda saklanan kopyadan (Kaydedilenler / Geçmiş) — Firestore gerekmez.
  factory ArticlesRecord.local({
    required String id,
    required String title,
    required String originalUrl,
    String summary = '',
    String imageUrl = '',
    String sourceName = '',
    String sourceLogoUrl = '',
    DateTime? publishedAt,
    Map<String, dynamic> extra = const {},
  }) => ArticlesRecord._(null, {
    // Çevrimdışı okuma: kaydedilen haberin editör özeti, yapay zekâ başlığı, doğrulama ve görseli (bkz. offlineExtra)
    ...extra,
    'title': title,
    'summary': summary,
    'image_url': imageUrl,
    'original_url': originalUrl,
    'source_name': sourceName,
    'source_logo_url': sourceLogoUrl,
    if (publishedAt != null) 'published_at': Timestamp.fromDate(publishedAt),
  }, id: id);

  /// Cihazda saklanan (kaydedilen / geçmiş) haberlerde null.
  final DocumentReference<Map<String, dynamic>>? reference;

  /// Belge kimliği (normalleştirilmiş adresin özeti); cihazdaki kayıtlarda da aynı kimlik kullanılır.
  final String id;
  final String title;
  final String summary;
  final String imageUrl;
  final String originalUrl;
  final String sourceName;
  final String sourceLogoUrl;
  final DocumentReference<Map<String, dynamic>>? categoryId;
  final DateTime? publishedAt;
  final String contentHash;

  /// Son Dakika olarak işaretlendiyse zamanı.
  final DateTime? breakingAt;

  /// Doğrulanma (yayına girme) zamanı.
  final DateTime? verifiedAt;

  /// Son dakika masası (sunucu): ilk son dakika anı ve kademesi ('flas' | 'son_dakika'); kalıcı geçmiş.
  final DateTime? sdAt;
  final String sdKademe;

  /// Şu an süren son dakikanın kademesi (son dakika bitince boşalır).
  final String sdSeviye;

  /// Şu an son dakikada mı (Son Dakika kategorisinde)?
  bool get isLiveBreaking => categoryId?.id == 'son-dakika';

  /// Gösterilecek kademe: FLAŞ mı?
  bool get isFlash => (sdSeviye.isNotEmpty ? sdSeviye : sdKademe) == 'flas';
  bool get isBreaking => breakingAt != null;

  /// Arayüzde "Son Dakika" etiketi yalnız taze haberde (3 saat). Eski son dakika haberi kendi kategorisiyle
  /// (son-dakika kategorisindeyse "Gündem" ile) görünür; saatlerce "Son Dakika" denmez.
  static const freshBreaking = Duration(hours: 3);
  bool isFreshBreakingAt(DateTime now) {
    final at = breakingAt ?? (categoryId?.id == 'son-dakika' ? publishedAt : null);
    return at != null && now.difference(at) < freshBreaking;
  }

  bool get isFreshBreaking => isFreshBreakingAt(DateTime.now());

  /// Etikette gösterilecek kategori kimliği: eskimiş son dakika → gündem.
  String? labelCategoryIdAt(DateTime now) {
    final id = categoryId?.id;
    return id == 'son-dakika' && !isFreshBreakingAt(now) ? 'gundem' : id;
  }

  /// Yalnızca kendi konu sekmesinde gösterilir (ör. Investing → yalnızca Ekonomi); son dakikaysa her yerde.
  final bool topicOnly;

  /// "Bu haberi kimler verdi?": aynı olayı veren yayıncılar (sunucu 2+ kaynakta yazar). Boşsa tek kaynak.
  final List<String> alsoBy;

  /// Olay dosyası (sunucu 2+ yayıncıda yazar): aynı olayı veren yayıncıların başlıkları. Boşsa karşılaştırma yok.
  final String storyId;
  final List<StoryItem> storyItems;

  /// Kaynaklar arasında farklı verilen sayılar: birim → değerler (ör. "yarali": ["12", "14"]).
  final Map<String, List<String>> storyConflict;

  /// Haberde geçen iller (yerel haberler).
  final List<String> cities;

  /// Cihazda saklanacak (JSON'a uygun) özet alanları: internetsiz okumada detay ekranı bunlarla dolar.
  Map<String, dynamic> get offlineExtra => {
    if (brief != null)
      'brief': {'text': brief!.text, 'points': brief!.points, 'why': brief!.why, 'n': brief!.sourceCount, 'srcs': brief!.sources},
    if (aiTitle.isNotEmpty) 'ai_title': aiTitle,
    if (verify != null) 'verify': {'score': verify!.score, 'groups': verify!.groups, 'agencies': verify!.agencies, 'notes': verify!.notes},
    if (visual != null)
      'visual': {'url': visual!.url, 'kind': visual!.kind, 'credit': visual!.credit, 'license': visual!.license, 'source_url': visual!.sourceUrl, 'rep': ?visual!.rep},
  };

  /// Editör özeti (yoksa null: yayıncının kısa açıklaması alıntı olarak gösterilir).
  final ArticleBrief? brief;

  /// Yapay zekâ editörünün kendi cümlesiyle başlığı (yoksa yayıncı başlığı gösterilir).
  final String aiTitle;

  /// Olayın lider kaydı doğrulanmış akışta mı (sunucu: verified == true).
  final bool verified;

  /// Uygulamada gösterilebilir doğrulanmış olay içeriği var mı (yapay zekâ başlığı + editör özeti)?
  /// Yoksa yayıncı başlığı/fotoğrafı/özeti GÖSTERİLMEZ (Apple 4.2.2: toplayıcı görünümü yok).
  bool get hasVerifiedContent => brief != null && (verified || verify != null);
  String get displayTitle => aiTitle.isNotEmpty ? aiTitle : title;

  /// Doğrulama (sunucu: puan.js dogrulukPuani): puan ve gerekçeler. Yalnız %80+ olaylar akışa girer.
  final StoryVerification? verify;

  /// Telifsiz görsel (Wikimedia Commons / Pexels / kendi çizimimiz) ve atıf; yayıncı fotoğrafı kullanılmaz.
  final StoryVisual? visual;

  /// "Tümü" akışında görünür mü?
  bool get showInAllFeed => !topicOnly || isBreaking;
}

/// Editör özeti: yapay zekâ editörünün, olayı veren yayıncıların başlıklarından KENDİ CÜMLELERİYLE yazdığı kısa özet
/// (sunucu: src/editor-ozet.js). Yayıncı metni kopyalanmaz; kaynak listesi özetle birlikte gösterilir.
class ArticleBrief {
  const ArticleBrief({required this.text, this.points = const [], this.why = '', this.sourceCount = 0, this.sources = const [], this.at});

  static ArticleBrief? tryParse(Object? v) {
    if (v is! Map) return null;
    final text = '${v['text'] ?? ''}'.trim();
    if (text.isEmpty) return null;
    return ArticleBrief(
      text: text,
      points: [for (final p in (v['points'] as List?) ?? const []) if ('$p'.trim().isNotEmpty) '$p'.trim()],
      why: '${v['why'] ?? ''}'.trim(),
      sourceCount: (v['n'] as num?)?.toInt() ?? 0,
      sources: [for (final x in (v['srcs'] as List?) ?? const []) '$x'],
      at: v['at'] is Timestamp ? (v['at'] as Timestamp).toDate() : null,
    );
  }

  final String text;
  final List<String> points;
  final String why;
  final int sourceCount;
  final List<String> sources;
  final DateTime? at;
}

/// `articles.verify`: doğruluk puanı (0–100), bağımsız yayıncı (medya grubu) ve ajans sayısı, gerekçeler.
class StoryVerification {
  const StoryVerification({required this.score, this.groups = 0, this.agencies = 0, this.notes = const []});

  static StoryVerification? tryParse(Object? v) {
    if (v is! Map || v['score'] is! num) return null;
    return StoryVerification(
      score: (v['score'] as num).toInt(),
      groups: (v['groups'] as num?)?.toInt() ?? 0,
      agencies: (v['agencies'] as num?)?.toInt() ?? 0,
      notes: [for (final n in (v['notes'] as List?) ?? const []) '$n'],
    );
  }

  final int score;
  final int groups;
  final int agencies;
  final List<String> notes;
}

/// `articles.visual`: telifsiz görsel. [kind]: wikimedia (özgür lisans, atıf zorunlu) · pexels (temsili) · cizim (kendi).
class StoryVisual {
  const StoryVisual({required this.url, required this.kind, this.credit = '', this.license = '', this.sourceUrl = '', this.rep, this.leadOk = true});

  static StoryVisual? tryParse(Object? v) {
    if (v is! Map || '${v['url'] ?? ''}'.isEmpty) return null;
    return StoryVisual(
      url: '${v['url']}',
      kind: '${v['kind'] ?? ''}',
      credit: '${v['credit'] ?? ''}',
      license: '${v['license'] ?? ''}',
      sourceUrl: '${v['source_url'] ?? ''}',
      rep: v['rep'] is bool ? v['rep'] as bool : null,
      leadOk: v['lead'] != false,
    );
  }

  final String url;
  final String kind;
  final String credit;
  final String license;
  final String sourceUrl;

  /// Sunucu: konuyu temsil eden fotoğraf (true) ya da olaydaki kurum / yer / kişinin kendi arşiv fotoğrafı (false).
  final bool? rep;

  /// Sunucu "manşete uygun değil" derse false (alan yoksa uygun sayılır).
  final bool leadOk;

  /// Gösterilecek fotoğraf; marka başlık kartı ('kart') fotoğraf değildir, başlığı ikinci kez yazar → null.
  String? get photoUrl => kind == 'kart' ? null : url;

  /// Olayın kendisini göstermeyen fotoğraf: "Temsili görsel"; kurum / yer / kişinin kendisi: "Arşiv fotoğrafı".
  bool get representative => rep ?? kind != 'wikimedia';
}

/// Olay dosyasındaki tek yayıncının haberi.
class StoryItem {
  const StoryItem({required this.id, required this.source, required this.title, this.at, this.weak = false});

  factory StoryItem.fromMap(Map m) => StoryItem(
    id: '${m['id'] ?? ''}',
    source: '${m['s'] ?? ''}',
    title: '${m['t'] ?? ''}',
    at: m['ms'] is num ? DateTime.fromMillisecondsSinceEpoch((m['ms'] as num).toInt()) : null,
    weak: m['w'] == 1 || m['w'] == true,
  );

  final String id;
  final String source;
  final String title;
  final DateTime? at;

  /// Başlık örtüşmesi zayıf: "olası ilgili" olarak ayrı gösterilir.
  final bool weak;
}
