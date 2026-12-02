import 'package:cloud_firestore/cloud_firestore.dart';

/// `categories` koleksiyonu — FlutterFlow'un ürettiği `CategoriesRecord` ile aynı alan adları.
class CategoriesRecord {
  CategoriesRecord._(this.reference, Map<String, dynamic> data)
    : name = data['name'] as String? ?? '',
      nameEn = data['name_en'] as String? ?? '',
      iconName = data['icon_name'] as String? ?? '',
      orderIndex = (data['order_index'] as num?)?.toInt() ?? 0,
      placeholderImageUrl = data['placeholder_image_url'] as String? ?? '',
      special = data['special'] as String? ?? '';

  static CollectionReference<Map<String, dynamic>> get collection =>
      FirebaseFirestore.instance.collection('categories');

  factory CategoriesRecord.fromSnapshot(DocumentSnapshot<Map<String, dynamic>> snap) =>
      CategoriesRecord._(snap.reference, snap.data() ?? const {});

  final DocumentReference<Map<String, dynamic>> reference;
  final String name;
  final String nameEn;
  final String iconName;
  final int orderIndex;
  final String placeholderImageUrl;

  /// Özel liste türü. 'breaking' = Son Dakika: kategori filtresi yerine breaking_at alanına göre listelenir.
  final String special;

  String get id => reference.id;

  /// Uygulamanın gördüğü son kategori listesi (haber detayında kategori adını göstermek için).
  static final Map<String, CategoriesRecord> known = {};
  bool get isBreaking => special == 'breaking';

  String localizedName(bool english) => english && nameEn.isNotEmpty ? nameEn : name;
}
