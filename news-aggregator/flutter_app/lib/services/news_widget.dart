import 'package:flutter/foundation.dart';
import 'package:home_widget/home_widget.dart';

import '../backend/news_repository.dart';
import '../utils/briefing_slot.dart';

/// Android ana ekran widget'ını günceller: gündemin (briefings/latest) 3 başlığı + son deprem ve piyasa satırı.
/// iOS widget'ı (ios/HaberWidget, WidgetKit) veriyi sunucudan kendisi çeker; iOS'ta bu çağrı hiçbir şey yapmaz.
class NewsWidget {
  NewsWidget._();

  static const _android = 'akinai.app1.NewsWidgetProvider';

  /// Uygulama açılınca ve öne gelince çağrılır. Hata uygulamayı etkilemez.
  static Future<void> refresh({NewsRepository repository = const NewsRepository()}) async {
    if (defaultTargetPlatform != TargetPlatform.android) return;
    try {
      // Önbellekteki eski bülten değil, sunucudaki güncel bülten (eski bültenle widget doldurulmaz).
      final briefing = await repository.fetchBriefing().timeout(const Duration(seconds: 10));
      if (!isCurrentBriefing(briefing, DateTime.now())) return;
      final items = ((briefing?['items'] as List?) ?? const []).whereType<Map>().map((m) => '${m['title'] ?? ''}');
      final lines = items.where((t) => t.isNotEmpty).take(3).toList();
      if (lines.isEmpty) return;
      for (var i = 0; i < 3; i++) {
        await HomeWidget.saveWidgetData<String>('w_line${i + 1}', i < lines.length ? '• ${lines[i]}' : '');
      }
      // Son deprem ve piyasa (yoksa boş; hata widget'ı bozmaz)
      try {
        final w = await repository.fetchWidgetDoc().timeout(const Duration(seconds: 10));
        await HomeWidget.saveWidgetData<String>('w_extra', w == null ? '' : widgetExtraLine(w));
      } catch (_) {}
      final now = DateTime.now();
      await HomeWidget.saveWidgetData<String>(
        'w_time',
        '${now.hour.toString().padLeft(2, '0')}:${now.minute.toString().padLeft(2, '0')}',
      );
      await HomeWidget.updateWidget(qualifiedAndroidName: _android);
    } catch (e) {
      debugPrint('Widget güncellenemedi: $e');
    }
  }
}

/// "Deprem 3,4 · Gökçeada açıkları (1 sa önce) · Dolar 42,19 · Gram altın 5.612" (saf fonksiyon).
String widgetExtraLine(Map<String, dynamic> w, {DateTime? now}) {
  String tr(num v, int d) {
    final fixed = v.toStringAsFixed(d);
    final parts = fixed.split('.');
    final intPart = parts[0].replaceAllMapped(RegExp(r'\B(?=(\d{3})+(?!\d))'), (_) => '.');
    return parts.length > 1 ? '$intPart,${parts[1]}' : intPart;
  }

  final out = <String>[];
  final q = w['quake'];
  if (q is Map && q['m'] is num) {
    final at = q['at'] is num ? DateTime.fromMillisecondsSinceEpoch((q['at'] as num).toInt()) : null;
    final mins = at == null ? null : (now ?? DateTime.now()).difference(at).inMinutes;
    final when = mins == null ? '' : mins < 60 ? ' ($mins dk önce)' : ' (${mins ~/ 60} sa önce)';
    out.add('Deprem ${tr(q['m'] as num, 1)} · ${q['p'] ?? ''}$when');
  }
  final m = w['market'];
  if (m is Map) {
    final usd = m['usdtry'], gold = m['gram_gold'];
    if (usd is Map && usd['v'] is num) out.add('Dolar ${tr(usd['v'] as num, 2)}');
    if (gold is Map && gold['v'] is num) out.add('Gram altın ${tr(gold['v'] as num, 0)}');
  }
  return out.join(' · ');
}
