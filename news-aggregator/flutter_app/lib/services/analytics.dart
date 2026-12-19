import 'package:firebase_analytics/firebase_analytics.dart';
import 'package:flutter/widgets.dart';

/// Kullanım ölçümü (Firebase Analytics): hangi ekranların kullanıldığı ve temel eylemler (haber açma, paylaşma,
/// kaynağa gitme, bülten, arama). Kişisel veri, haber metni ya da arama sözcüğü gönderilmez; yalnız sayılar ve
/// tür bilgisi. Firebase yoksa (test, kurulum hatası) hiçbir şey yapmaz. Ayarlar'dan kapatılabilir.
class Analytics {
  Analytics._();

  static final instance = Analytics._();

  FirebaseAnalytics? _fa;

  /// Firebase başlatıldıktan sonra çağrılır.
  void start({bool enabled = true}) {
    try {
      _fa = FirebaseAnalytics.instance;
      _fa!.setAnalyticsCollectionEnabled(enabled).ignore();
    } catch (_) {
      _fa = null;
    }
  }

  /// Ayarlar → "Kullanım istatistikleri" anahtarı.
  Future<void> setEnabled(bool v) async {
    try {
      await _fa?.setAnalyticsCollectionEnabled(v);
    } catch (_) {}
  }

  /// Ekran geçişleri (MaterialApp.navigatorObservers).
  List<NavigatorObserver> get observers => _fa == null ? const [] : [FirebaseAnalyticsObserver(analytics: _fa!)];

  void _log(String name, [Map<String, Object>? params]) {
    final fa = _fa;
    if (fa == null) return;
    fa.logEvent(name: name, parameters: params).catchError((_) {});
  }

  void articleOpen({required bool verified, String category = ''}) =>
      _log('article_open', {'verified': verified ? 1 : 0, if (category.isNotEmpty) 'category': category});
  void share({required bool verified}) => _log('share', {'verified': verified ? 1 : 0});
  void sourceOpen() => _log('source_open');
  void bulletinOpen(String slot) => _log('bulletin_view', {if (slot.isNotEmpty) 'slot': slot});
  void search({required int results}) => _log('search', {'has_results': results > 0 ? 1 : 0});
  void tab(String name) => _log('tab_select', {'tab': name});
}
