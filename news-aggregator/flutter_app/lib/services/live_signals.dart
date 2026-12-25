import 'dart:async';

import 'package:flutter/material.dart';

import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/remote_config.dart';
import '../backend/schema/football_records.dart';
import '../pages/quakes_page.dart' show Quake;

/// Canlı Takip'in ortak verisi: son depremler ve bugünün maçları. Alt bardaki kırmızı nokta, ana sayfadaki uyarı
/// şeridi ve Canlı Takip'in sırası aynı veriden hesaplanır (tek dinleme).
class LiveSignals extends ChangeNotifier {
  LiveSignals({required this.settings, this.repository = const NewsRepository(), this.now});

  final AppSettings settings;
  final NewsRepository repository;

  /// Testler için sabit saat.
  final DateTime? now;

  /// Büyük deprem bu süre boyunca öne çıkar.
  static const quakeFresh = Duration(hours: 6);

  final _subs = <StreamSubscription<Object?>>[];
  List<Quake> quakes = const [];
  bool quakesLoaded = false;
  List<MatchRecord> _matches = const [];

  DateTime get _now => now ?? DateTime.now();

  /// Dinlemeyi (yeniden) başlatır. Uygulama öne gelince de çağrılır: gün değiştiyse maç aralığı yenilenir.
  void start() {
    for (final s in _subs) {
      s.cancel();
    }
    _subs.clear();
    final n = _now;
    final today = DateTime(n.year, n.month, n.day);
    _subs
      ..add(
        repository.watchQuakes().listen((d) {
          quakes = [for (final e in (d?['items'] as List?) ?? const []) if (e is Map) Quake.fromMap(e)]
            ..sort((a, b) => b.at.compareTo(a.at));
          quakesLoaded = true;
          notifyListeners();
        }, onError: (Object _) {}),
      )
      ..add(
        // Gece yarısını geçen maçlar için dün akşam da alınır
        repository
            .watchMatchesBetween(today.subtract(const Duration(hours: 4)), today.add(const Duration(days: 1)))
            .listen((l) {
              _matches = l;
              notifyListeners();
            }, onError: (Object _) {}),
      );
  }

  @override
  void dispose() {
    for (final s in _subs) {
      s.cancel();
    }
    super.dispose();
  }

  bool _mine(MatchRecord m) =>
      settings.followedTeams.contains(m.home.id) || settings.followedTeams.contains(m.away.id);

  /// Bugünün gösterilebilir maçları: skoru güncellenmeyen maç gizlenir; takip edilenler, sonra canlılar önce.
  List<MatchRecord> get matches {
    final n = _now;
    final stale = RemoteConfigService.instance.value.liveStaleMinutes;
    int rank(MatchRecord m) => (_mine(m) ? 0 : 4) + (m.isLive ? 0 : (m.notStarted ? 1 : 2));
    final list = [
      for (final m in _matches)
        if (!m.isStale(n, minutes: stale) && (m.isLive || DateUtils.isSameDay(m.kickoff.toLocal(), n))) m,
    ];
    list.sort((a, b) {
      final r = rank(a).compareTo(rank(b));
      return r != 0 ? r : a.kickoff.compareTo(b.kickoff);
    });
    return list;
  }

  List<MatchRecord> get myMatches => matches.where(_mine).toList();

  /// Takip edilen takımın şu an oynanan maçı.
  MatchRecord? get myLiveMatch {
    if (!RemoteConfigService.instance.value.showLiveScores) return null;
    for (final m in myMatches) {
      if (m.isLive) return m;
    }
    return null;
  }

  /// Son 6 saatin en büyük önemli depremi (eşik uzaktan: quake_alert_min).
  Quake? get bigQuake {
    final min = RemoteConfigService.instance.value.quakeAlertMin;
    Quake? best;
    for (final q in quakes) {
      final age = _now.difference(q.at);
      if (q.mag < min || age > quakeFresh || age.isNegative && age.abs() > const Duration(minutes: 10)) continue;
      if (best == null || q.mag > best.mag) best = q;
    }
    return best;
  }

  /// Alt barda kırmızı nokta.
  bool get hot => bigQuake != null || myLiveMatch != null;

  /// Bölüm sırası: o an önemli olan en üste çıkar (büyük deprem, sonra canlı maç).
  List<String> order(List<String> sections) => [
    if (bigQuake != null && sections.contains('quakes')) 'quakes',
    if (matches.any((m) => m.isLive) && sections.contains('scores')) 'scores',
    for (final s in sections)
      if (!(s == 'quakes' && bigQuake != null) && !(s == 'scores' && matches.any((m) => m.isLive))) s,
  ];
}

