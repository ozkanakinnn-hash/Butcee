import 'dart:convert';
import 'dart:math';

import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:firebase_messaging/firebase_messaging.dart';
import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

/// Tek fiyat alarmı: [asset] (usdtry, eurtry, gram_gold, gold_oz), [up] true → değer [value]'nun üstüne çıkınca,
/// false → altına inince. Sunucu tetiklenen alarmı bildirip siler (tek seferlik).
@immutable
class PriceAlarm {
  const PriceAlarm({required this.asset, required this.up, required this.value});

  final String asset;
  final bool up;
  final double value;

  Map<String, Object> toMap() => {'a': asset, 'up': up, 'v': value};

  static PriceAlarm? fromMap(Object? m) {
    if (m is! Map) return null;
    final a = m['a'];
    final v = m['v'];
    if (a is! String || v is! num) return null;
    return PriceAlarm(asset: a, up: m['up'] == true, value: v.toDouble());
  }

  @override
  bool operator ==(Object other) =>
      other is PriceAlarm && other.asset == asset && other.up == up && other.value == value;

  @override
  int get hashCode => Object.hash(asset, up, value);
}

/// Fiyat alarmları: cihazda saklanır ve Firestore `price_alarms/{kurulum kimliği}` belgesine yazılır (sunucu okur).
/// En çok [maxAlarms]. Bildirim jetonu yalnız bu belge için; kişisel bilgi yok.
class PriceAlarmStore extends ChangeNotifier {
  PriceAlarmStore._();

  static final instance = PriceAlarmStore._();
  static const maxAlarms = 6;
  static const _listKey = 'price_alarms';
  static const _idKey = 'price_alarm_id';

  /// Testlerde sahte Firestore ve jeton verilebilir.
  FirebaseFirestore? firestore;
  Future<String?> Function()? tokenProvider;

  List<PriceAlarm> _alarms = const [];
  List<PriceAlarm> get alarms => _alarms;
  List<PriceAlarm> forAsset(String asset) => _alarms.where((a) => a.asset == asset).toList();

  Future<SharedPreferences> get _prefs => SharedPreferences.getInstance();

  Future<String> _installId() async {
    final p = await _prefs;
    var id = p.getString(_idKey);
    if (id == null || !RegExp(r'^[a-f0-9]{32}$').hasMatch(id)) {
      final r = Random.secure();
      id = List.generate(32, (_) => r.nextInt(16).toRadixString(16)).join();
      await p.setString(_idKey, id);
    }
    return id;
  }

  DocumentReference<Map<String, dynamic>> _doc(String id) =>
      (firestore ?? FirebaseFirestore.instance).collection('price_alarms').doc(id);

  /// Cihazdaki listeyi yükler, sunucudakiyle eşitler (tetiklenip silinenler listeden düşer).
  Future<void> load() async {
    final p = await _prefs;
    final raw = p.getString(_listKey);
    if (raw != null) {
      _alarms = [for (final e in (jsonDecode(raw) as List)) ?PriceAlarm.fromMap(e)];
      notifyListeners();
    }
    if (_alarms.isEmpty) return;
    try {
      final snap = await _doc(await _installId()).get();
      final server = [for (final e in ((snap.data()?['alarms'] as List?) ?? const [])) ?PriceAlarm.fromMap(e)];
      if (!listEquals(server, _alarms)) {
        _alarms = server;
        await p.setString(_listKey, jsonEncode([for (final a in _alarms) a.toMap()]));
        notifyListeners();
      }
    } catch (_) {} // çevrimdışı: cihazdaki liste
  }

  /// Ekler; sınır doluysa false.
  Future<bool> add(PriceAlarm a) async {
    if (_alarms.length >= maxAlarms || _alarms.contains(a)) return false;
    return _save([..._alarms, a]);
  }

  Future<bool> remove(PriceAlarm a) => _save(_alarms.where((x) => x != a).toList());

  Future<bool> _save(List<PriceAlarm> next) async {
    final p = await _prefs;
    final id = await _installId();
    try {
      if (next.isEmpty) {
        await _doc(id).delete();
      } else {
        final token = await (tokenProvider ?? () => FirebaseMessaging.instance.getToken())();
        if (token == null || token.isEmpty) return false;
        await _doc(id).set({
          'token': token,
          'alarms': [for (final a in next) a.toMap()],
          'updated': FieldValue.serverTimestamp(),
        });
      }
    } catch (_) {
      return false;
    }
    _alarms = next;
    await p.setString(_listKey, jsonEncode([for (final a in _alarms) a.toMap()]));
    notifyListeners();
    return true;
  }
}
