import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/config.dart';

/// Firestore kuralı articles listesini tek sorguda 50 kayıtla sınırlar (notifications: 100); aşan sabit sayı
/// sorguyu PERMISSION_DENIED yapar (1.1.1'de arama bu yüzden "kullanılamıyor" diyordu).
void main() {
  test('haber (articles) sorgularında sabit limit 50yi aşmaz', () {
    final lines = File('lib/backend/news_repository.dart').readAsLinesSync();
    for (var i = 0; i < lines.length; i++) {
      final m = RegExp(r'\.limit\((\d+)\)').firstMatch(lines[i]);
      if (m == null) continue;
      final ctx = lines.sublist((i - 8).clamp(0, i), i + 1).join('\n');
      if (!ctx.contains("collection('articles')")) continue; // maçlar vb. sınırsız; bildirimler 100
      expect(int.parse(m.group(1)!), lessThanOrEqualTo(AppConfig.maxArticlesQuery), reason: 'satır ${i + 1}: ${lines[i].trim()}');
    }
    expect(AppConfig.pageSize, lessThanOrEqualTo(AppConfig.maxArticlesQuery));
  });
}
