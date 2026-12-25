import 'package:cloud_firestore/cloud_firestore.dart';

/// `notifications/{id}` — botun gönderdiği bildirimlerin kaydı (Bildirimler sekmesi).
class NotificationRecord {
  NotificationRecord.fromSnapshot(DocumentSnapshot<Map<String, dynamic>> snap)
    : id = snap.id,
      topics = ((snap.data()?['topics'] as List?) ?? const []).cast<String>(),
      type = snap.data()?['type'] as String? ?? 'article',
      title = snap.data()?['title'] as String? ?? '',
      body = snap.data()?['body'] as String? ?? '',
      image = snap.data()?['image'] as String? ?? '',
      url = snap.data()?['url'] as String? ?? '',
      articleTitle = snap.data()?['article_title'] as String? ?? '',
      source = snap.data()?['source'] as String? ?? '',
      categoryId = snap.data()?['category_id'] as String? ?? '',
      fixtureId = int.tryParse('${snap.data()?['fixture_id'] ?? ''}'),
      channel = snap.data()?['channel'] as String? ?? '',
      sentAt = (snap.data()?['sent_at'] as Timestamp?)?.toDate();

  final String id;
  final List<String> topics;
  final String type;
  final String title;
  final String body;
  final String image;
  final String url;
  final String articleTitle;
  final String source;
  final String categoryId;
  final int? fixtureId;
  final String channel;
  final DateTime? sentAt;

  bool get isBreaking =>
      channel == 'breaking' || channel == 'breaking_alert' || channel == 'breaking_news' || categoryId == 'son-dakika';
  bool get isMatch => type == 'match';

  /// Bildirimin adı ("ÖNEMLİ GELİŞME", "Sabah Bülteni", "Öne Çıkanlar"…); eski kayıtlardaki emoji atılır.
  /// Tanınmayan ad (eski biçim: haber başlığı) gösterilmez.
  String? get kind {
    final t = title.replaceAll(RegExp(r'[^\p{L}\p{N} ]', unicode: true), '').trim();
    const known = {'SON DAKİKA', 'ÖNEMLİ GELİŞME', 'YENİ GELİŞME', 'DÜZELTME', 'Öne Çıkanlar'};
    return known.contains(t) || t.endsWith('Bülteni') ? t : null;
  }

  /// Kısa özet: gövdenin başlık ile kaynak satırları arasında kalan bölümü (yoksa boş).
  String get summary {
    final lines = body.split('\n').map((l) => l.trim()).where((l) => l.isNotEmpty).toList();
    return lines.length >= 3 ? lines.sublist(1, lines.length - 1).join(' ') : '';
  }

  /// Listede gösterilecek ana metin: haber başlığı veya maç bildirimi başlığı.
  String get headline => isMatch ? title : (articleTitle.isNotEmpty ? articleTitle : body.split('\n').first);
}

/// `market/latest` içindeki tek satır.
class MarketItem {
  MarketItem.fromMap(Map<String, dynamic> m)
    : id = m['id'] as String? ?? '',
      label = m['label'] as String? ?? '',
      unit = m['unit'] as String? ?? '',
      value = (m['value'] as num?)?.toDouble() ?? 0,
      changePct = (m['change_pct'] as num?)?.toDouble(),
      decimals = (m['decimals'] as num?)?.toInt() ?? 2;

  final String id;
  final String label;
  final String unit;
  final double value;
  final double? changePct;
  final int decimals;
}

class MarketSnapshot {
  MarketSnapshot.fromMap(Map<String, dynamic> d)
    : items = ((d['items'] as List?) ?? const [])
          .map((e) => MarketItem.fromMap(Map<String, dynamic>.from(e as Map)))
          .toList(),
      source = d['source'] as String? ?? '',
      updatedAt = (d['updated_at'] as Timestamp?)?.toDate();

  final List<MarketItem> items;
  final String source;
  final DateTime? updatedAt;
}

/// `app_config/gundem.items[]` — yapay zekâ editörünün seçtiği haber (sunucu: gundem-rapor.js, her turda yazılır).
/// [onem] ve [dogruluk] 0–100 puan; [sources] aynı olayı veren yayıncı sayısı.
class EditorPick {
  const EditorPick({
    required this.id,
    required this.title,
    this.url = '',
    this.source = '',
    this.sources = 0,
    this.categoryId = '',
    this.onem = 0,
    this.dogruluk = 0,
  });

  factory EditorPick.fromMap(Map m) => EditorPick(
    id: '${m['id'] ?? ''}',
    title: '${m['title'] ?? ''}',
    url: '${m['url'] ?? ''}',
    source: '${m['source'] ?? ''}',
    sources: (m['sources'] as num?)?.toInt() ?? 0,
    categoryId: '${m['category_id'] ?? ''}',
    onem: (m['onem'] as num?)?.toInt() ?? 0,
    dogruluk: (m['dogruluk'] as num?)?.toInt() ?? 0,
  );

  final String id;
  final String title;
  final String url;
  final String source;
  final int sources;
  final String categoryId;
  final int onem;
  final int dogruluk;

  /// Kullanıcının ilgi alanlarına uyanlar önce (sunucu sırası korunur), en fazla [max].
  static List<EditorPick> forInterests(List<EditorPick> all, List<String> interests, {int max = 5}) {
    final mine = all.where((p) => p.categoryId.isNotEmpty && interests.contains(p.categoryId));
    final rest = all.where((p) => !(p.categoryId.isNotEmpty && interests.contains(p.categoryId)));
    return [...mine, ...rest].take(max).toList();
  }
}

/// `market/history.series` — Piyasalar sekmesindeki grafikler için saatlik geçmiş (sunucu: market.js, son 14 gün).
class MarketHistory {
  MarketHistory.fromMap(Map<String, dynamic> d)
    : series = {
        for (final e in ((d['series'] as Map?) ?? const {}).entries)
          '${e.key}': [
            for (final p in (e.value as List? ?? const []))
              if (p is Map && p['t'] is num && p['v'] is num)
                (DateTime.fromMillisecondsSinceEpoch((p['t'] as num).toInt()), (p['v'] as num).toDouble()),
          ],
      };

  const MarketHistory.empty() : series = const {};

  final Map<String, List<(DateTime, double)>> series;
}
