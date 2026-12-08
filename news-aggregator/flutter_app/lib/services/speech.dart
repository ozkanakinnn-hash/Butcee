import 'package:flutter/foundation.dart';
import 'package:flutter_tts/flutter_tts.dart';

/// Sesli dinleme: telefonun kendi metin okuma motoru (iPhone: AVSpeechSynthesizer, Android: TextToSpeech).
/// Ücretsiz, internet gerektirmez, veri dışarı gönderilmez. Aynı anda tek metin okunur; [speakingId] hangi içeriğin
/// okunduğunu söyler (düğme "Durdur"a döner). Motor yoksa / hata olursa sessizce kapanır.
class Speech {
  Speech._();
  static final Speech instance = Speech._();

  /// Testler için değiştirilebilir motor.
  @visibleForTesting
  static SpeechEngine? engineOverride;

  SpeechEngine? _engine;
  final ValueNotifier<String?> speakingId = ValueNotifier(null);

  SpeechEngine get _e => engineOverride ?? (_engine ??= _FlutterTtsEngine());

  Future<void> toggle(String id, String text, {bool english = false}) async {
    if (speakingId.value == id) return stop();
    await stop();
    final t = text.replaceAll(RegExp(r'\s+'), ' ').trim();
    if (t.isEmpty) return;
    speakingId.value = id;
    try {
      await _e.speak(t, language: english ? 'en-US' : 'tr-TR', onDone: () {
        if (speakingId.value == id) speakingId.value = null;
      });
    } catch (e) {
      debugPrint('Sesli dinleme başlatılamadı: $e');
      speakingId.value = null;
    }
  }

  Future<void> stop() async {
    speakingId.value = null;
    try {
      await _e.stop();
    } catch (_) {}
  }
}

/// Metin okuma motoru arayüzü (testte sahtesi kullanılır).
abstract class SpeechEngine {
  Future<void> speak(String text, {required String language, required VoidCallback onDone});
  Future<void> stop();
}

class _FlutterTtsEngine implements SpeechEngine {
  final FlutterTts _tts = FlutterTts();
  bool _ready = false;

  @override
  Future<void> speak(String text, {required String language, required VoidCallback onDone}) async {
    if (!_ready) {
      _ready = true;
      await _tts.setSpeechRate(defaultTargetPlatform == TargetPlatform.iOS ? 0.5 : 0.48);
      await _tts.setPitch(1.0);
      if (defaultTargetPlatform == TargetPlatform.iOS) {
        // Sessiz modda da duyulsun (yalnız uygulama içi okuma), müzik varsa kısılsın
        await _tts.setIosAudioCategory(IosTextToSpeechAudioCategory.playback, [IosTextToSpeechAudioCategoryOptions.duckOthers]);
      }
    }
    _tts.setCompletionHandler(onDone);
    _tts.setCancelHandler(onDone);
    _tts.setErrorHandler((_) => onDone());
    await _tts.setLanguage(language);
    await _tts.speak(text);
  }

  @override
  Future<void> stop() => _tts.stop();
}

/// Haber detayında okunacak metin: başlık, editör özeti (ana noktalar, neden önemli) ya da yayıncının kısa açıklaması.
String articleSpeechText({required String title, String brief = '', List<String> points = const [], String why = '', String summary = '', String source = ''}) {
  final parts = <String>[title];
  if (brief.isNotEmpty) {
    parts.add(brief);
    if (points.isNotEmpty) parts.add('Öne çıkanlar: ${points.join('. ')}.');
    if (why.isNotEmpty) parts.add('Neden önemli: $why');
  } else if (summary.isNotEmpty) {
    parts.add(source.isEmpty ? summary : '$source aktarıyor: $summary');
  }
  return parts.map((p) => p.trim()).where((p) => p.isNotEmpty).map((p) => RegExp(r'[.!?…]$').hasMatch(p) ? p : '$p.').join(' ');
}

/// Bülten: giriş, günün özeti ve başlıklar ("Birinci haber: …").
String briefingSpeechText({required String intro, String summary = '', List<String> titles = const []}) {
  const ord = ['Birinci', 'İkinci', 'Üçüncü', 'Dördüncü', 'Beşinci', 'Altıncı', 'Yedinci'];
  final parts = <String>[intro, if (summary.isNotEmpty) summary];
  for (final (i, t) in titles.where((t) => t.trim().isNotEmpty).indexed) {
    parts.add('${i < ord.length ? ord[i] : '${i + 1}.'} haber: ${t.trim()}');
  }
  return parts.map((p) => RegExp(r'[.!?…]$').hasMatch(p) ? p : '$p.').join(' ');
}
