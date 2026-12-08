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
      brief = ArticleBrief.tryParse(data['brief']);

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
  }) => ArticlesRecord._(null, {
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
  bool get isBreaking => breakingAt != null;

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

  /// Editör özeti (yoksa null: yayıncının kısa açıklaması alıntı olarak gösterilir).
  final ArticleBrief? brief;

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
