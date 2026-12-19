import 'package:flutter/foundation.dart';
import 'package:home_widget/home_widget.dart';

import '../backend/news_repository.dart';
import '../utils/briefing_slot.dart';

/// Android ana ekran widget'ını günceller: gündemin (briefings/latest) 3 başlığı + son deprem ve piyasa satırı.
/// iOS widget'ı (ios/HaberWidget, WidgetKit) veriyi sunucudan kendisi çeker; iOS'ta bu çağrı hiçbir şey yapmaz.
class NewsWidget {
  NewsWidget._();

  static const _android = 'akinai.app1.NewsWidgetProvider';
  static const _quake = 'akinai.app1.QuakeWidgetProvider';
  static const _market = 'akinai.app1.MarketWidgetProvider';

  /// Uygulama açılınca ve öne gelince çağrılır. Hata uygulamayı etkilemez. Üç widget: Gündem, Deprem, Piyasalar.
  static Future<void> refresh({NewsRepository repository = const NewsRepository()}) async {
    if (defaultTargetPlatform != TargetPlatform.android) return;
    final now = DateTime.now();
    final hm = '${now.hour.toString().padLeft(2, '0')}:${now.minute.toString().padLeft(2, '0')}';
    Map<String, dynamic>? w;
    try {
      w = await repository.fetchWidgetDoc().timeout(const Duration(seconds: 10));
    } catch (_) {}
    // Deprem ve piyasa widget'ları (gündem bülteninden bağımsız)
    if (w != null) {
      try {
        for (final e in {...quakeWidgetFields(w, now: now), ...marketWidgetFields(w)}.entries) {
          await HomeWidget.saveWidgetData<String>(e.key, e.value);
        }
        await HomeWidget.saveWidgetData<String>('m_time', hm);
        await HomeWidget.updateWidget(qualifiedAndroidName: _quake);
        await HomeWidget.updateWidget(qualifiedAndroidName: _market);
      } catch (e) {
        debugPrint('Deprem/piyasa widget güncellenemedi: $e');
      }
    }
    try {
      // Önbellekteki eski bülten değil, sunucudaki güncel bülten (eski bültenle widget doldurulmaz).
      final briefing = await repository.fetchBriefing().timeout(const Duration(seconds: 10));
      if (!isCurrentBriefing(briefing, now)) return;
      final items = ((briefing?['items'] as List?) ?? const []).whereType<Map>().map((m) => '${m['title'] ?? ''}');
      final lines = items.where((t) => t.isNotEmpty).take(3).toList();
      if (lines.isEmpty) return;
      for (var i = 0; i < 3; i++) {
        await HomeWidget.saveWidgetData<String>('w_line${i + 1}', i < lines.length ? '• ${lines[i]}' : '');
      }
      await HomeWidget.saveWidgetData<String>('w_extra', w == null ? '' : widgetExtraLine(w));
      await HomeWidget.saveWidgetData<String>('w_time', hm);
      await HomeWidget.updateWidget(qualifiedAndroidName: _android);
    } catch (e) {
      debugPrint('Widget güncellenemedi: $e');
    }
  }
}

String _tr(num v, int d) {
  final fixed = v.toStringAsFixed(d);
  final parts = fixed.split('.');
  final intPart = parts[0].replaceAllMapped(RegExp(r'\B(?=(\d{3})+(?!\d))'), (_) => '.');
  return parts.length > 1 ? '$intPart,${parts[1]}' : intPart;
}

/// Deprem widget'ı alanları (saf): q_mag "4,2", q_place, q_meta "12 dk önce · 7 km derinlik · Son 24 saatte 5 deprem".
Map<String, String> quakeWidgetFields(Map<String, dynamic> w, {DateTime? now}) {
  final q = w['quake'];
  final n = w['quakes24'] is num ? (w['quakes24'] as num).toInt() : 0;
  if (q is! Map || q['m'] is! num) {
    return {'q_mag': '–', 'q_place': 'Son 24 saatte 3 ve üzeri deprem yok', 'q_meta': ''};
  }
  final at = q['at'] is num ? DateTime.fromMillisecondsSinceEpoch((q['at'] as num).toInt()) : null;
  final mins = at == null ? null : (now ?? DateTime.now()).difference(at).inMinutes;
  final when = mins == null
      ? ''
      : mins < 60
      ? '$mins dk önce'
      : mins < 1440
      ? '${mins ~/ 60} sa önce'
      : '${mins ~/ 1440} gün önce';
  return {
    'q_mag': _tr(q['m'] as num, 1),
    'q_place': '${q['p'] ?? 'Türkiye'}',
    'q_meta': [
      when,
      if (q['d'] is num) '${q['d']} km derinlik',
      if (n > 0) 'Son 24 saatte $n deprem',
    ].where((e) => e.isNotEmpty).join(' · '),
  };
}

/// Piyasa widget'ı satırları (saf): "Dolar   35,42 ₺  ▲ %0,21".
Map<String, String> marketWidgetFields(Map<String, dynamic> w) {
  final m = w['market'] is Map ? w['market'] as Map : const {};
  String row(String id, String name, int d) {
    final it = m[id];
    if (it is! Map || it['v'] is! num) return '';
    final c = it['c'];
    final ch = c is num && c != 0 ? '  ${c > 0 ? '▲' : '▼'} %${_tr(c.abs(), 2)}' : '';
    return '$name  ${_tr(it['v'] as num, d)} ₺$ch';
  }

  return {
    'm_usd': row('usdtry', 'Dolar', 2),
    'm_eur': row('eurtry', 'Euro', 2),
    'm_gold': row('gram_gold', 'Gram altın', 0),
  };
}

/// "Deprem 3,4 · Gökçeada açıkları (1 sa önce) · Dolar 42,19 · Gram altın 5.612" (saf fonksiyon).
String widgetExtraLine(Map<String, dynamic> w, {DateTime? now}) {
  const tr = _tr;

  final out = <String>[];
  final q = w['quake'];
  if (q is Map && q['m'] is num) {
    final at = q['at'] is num ? DateTime.fromMillisecondsSinceEpoch((q['at'] as num).toInt()) : null;
    final mins = at == null ? null : (now ?? DateTime.now()).difference(at).inMinutes;
    final when = mins == null
        ? ''
        : mins < 60
        ? ' ($mins dk önce)'
        : ' (${mins ~/ 60} sa önce)';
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
