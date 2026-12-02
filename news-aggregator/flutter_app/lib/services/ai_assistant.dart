import '../backend/news_repository.dart';
import '../backend/schema/articles_record.dart';

/// Yapay zekâ haber asistanı — modüler hazırlık (ayrı geliştirme aşaması).
///
/// İlkeler:
///  - API anahtarı uygulamaya GÖMÜLMEZ. Gerçek AI işleri sunucuda (Cloud Functions + ücretsiz Gemini kotası) yapılır;
///    ileride soru-cevap bir callable fonksiyonla (App Check zorunlu, cihaz başına günlük sınır) eklenir.
///  - AI çalışmıyorsa SAHTE sonuç üretilmez: [AiResult.unavailable] döner, arayüz "şu an kullanılamıyor" der.
///  - Bu sürümde kullanıcıya AI düğmesi gösterilmez; yalnızca sunucunun zaten ürettiği bülten özeti okunur.
sealed class AiResult {
  const AiResult();
}

class AiText extends AiResult {
  const AiText(this.text, {this.source = 'server'});

  final String text;

  /// Metnin nereden geldiği (ör. "server": sunucu özeti).
  final String source;
}

class AiUnavailable extends AiResult {
  const AiUnavailable(this.reason);

  final String reason;
}

abstract interface class AiAssistant {
  /// Tek haber özeti.
  Future<AiResult> summarize(ArticlesRecord article);

  /// Günlük gündem özeti.
  Future<AiResult> dailyDigest();

  /// Haber hakkında soru-cevap.
  Future<AiResult> ask(ArticlesRecord article, String question);
}

/// İlk uygulama: yalnızca sunucunun hâlihazırda ürettiği bülten özetini (`briefings/latest.ai_summary`) okur.
/// Diğer yetenekler henüz yok → dürüstçe "kullanılamıyor".
class ServerAiAssistant implements AiAssistant {
  const ServerAiAssistant(this.repository);

  final NewsRepository repository;

  @override
  Future<AiResult> dailyDigest() async {
    try {
      final b = await repository.fetchBriefing();
      final text = '${b?['ai_summary'] ?? ''}'.trim();
      return text.isEmpty ? const AiUnavailable('no_summary') : AiText(text);
    } catch (_) {
      return const AiUnavailable('offline');
    }
  }

  @override
  Future<AiResult> summarize(ArticlesRecord article) async => const AiUnavailable('not_implemented');

  @override
  Future<AiResult> ask(ArticlesRecord article, String question) async => const AiUnavailable('not_implemented');
}
