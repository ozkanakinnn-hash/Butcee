import 'package:flutter/material.dart';

import '../config.dart';

import 'package:share_plus/share_plus.dart';

import '../ads/ads_service.dart';
import '../backend/remote_config.dart';
import '../backend/schema/articles_record.dart';
import '../l10n/app_strings.dart';
import '../backend/news_repository.dart';
import '../pages/article_detail_page.dart';
import '../services/analytics.dart';
import '../services/library_store.dart';

/// Haberi açar: okuma geçmişine ekler, uygulama içi haber detayını gösterir (özet, kaynaklar, benzer haberler;
/// "Haberin tamamını yayıncıda oku" → uygulama içi tarayıcı); kapanınca (aralıklı) geçiş reklamı.
/// [repository] null ise (testler) sunucudan ek bilgi okunmaz.
Future<void> openArticle(
  BuildContext context,
  ArticlesRecord a, {
  NewsRepository? repository = const NewsRepository(),
}) async {
  LibraryStore.instance.markRead(a).ignore();
  Analytics.instance.articleOpen(verified: a.verified, category: a.categoryId?.id ?? '');
  await Navigator.of(context).push(ArticleDetailPage.route(a, repository: repository));
  AdsService.instance.onArticleClosed();
}

/// Kaydet / kaydedilenlerden çıkar + kısa bilgi çubuğu (çıkarınca "Geri al").
Future<void> toggleSavedWithFeedback(BuildContext context, ArticlesRecord a) async {
  final s = S.of(context);
  final messenger = ScaffoldMessenger.maybeOf(context);
  final nowSaved = await LibraryStore.instance.toggleSaved(a);
  messenger
    ?..hideCurrentSnackBar()
    ..showSnackBar(
      SnackBar(
        content: Text(nowSaved ? s.savedToast : s.unsavedToast),
        behavior: SnackBarBehavior.floating,
        duration: const Duration(seconds: 2),
        action: nowSaved ? null : SnackBarAction(label: s.undo, onPressed: () => LibraryStore.instance.toggleSaved(a)),
      ),
    );
}

Future<void> toggleFavoriteWithFeedback(BuildContext context, ArticlesRecord a) async {
  final s = S.of(context);
  final messenger = ScaffoldMessenger.maybeOf(context);
  final now = await LibraryStore.instance.toggleFavorite(a);
  messenger
    ?..hideCurrentSnackBar()
    ..showSnackBar(
      SnackBar(
        content: Text(now ? s.favoriteAdded : s.favoriteRemoved),
        behavior: SnackBarBehavior.floating,
        duration: const Duration(seconds: 2),
      ),
    );
}

/// Paylaşım metni (saf; test edilir). Doğrulanmış olay: yapay zekâ başlığı + özetin ilk cümlesi + Haber Akışı
/// sayfası (uygulama yüklüyse uygulamada, değilse web'de açılır). Diğerleri: başlık + yayıncı bağlantısı + indirme.
String shareTextFor(ArticlesRecord a, S s) {
  if (a.verified && a.hasVerifiedContent && RemoteConfigService.instance.value.shareLinks) {
    final text = a.brief!.text.trim();
    final m = RegExp(r'^(.{40,220}?[.!?])(\s|$)').firstMatch(text);
    final first = m?.group(1) ?? '';
    return [
      a.displayTitle,
      if (first.isNotEmpty) ...['', first],
      '',
      '${AppConfig.siteUrl}/h/${a.id}',
    ].join('\n');
  }
  return [a.displayTitle, a.originalUrl, '', s.sharedVia(AppConfig.downloadUrl)].join('\n');
}

Future<void> shareArticle(BuildContext context, ArticlesRecord a) async {
  Analytics.instance.share(verified: a.verified);
  final box = context.findRenderObject() as RenderBox?;
  await SharePlus.instance.share(
    ShareParams(
      text: shareTextFor(a, S.of(context)),
      subject: a.displayTitle,
      sharePositionOrigin: box == null ? null : box.localToGlobal(Offset.zero) & box.size,
    ),
  );
}

/// Haber kartındaki "⋮" menüsü: kaydet, paylaş, bu kaynağı gizle.
Future<void> showArticleOptions(BuildContext context, ArticlesRecord a) {
  final s = S.of(context);
  final library = LibraryStore.instance;
  final messenger = ScaffoldMessenger.maybeOf(context);
  return showModalBottomSheet<void>(
    context: context,
    showDragHandle: true,
    isScrollControlled: true,
    builder: (sheet) {
      final saved = library.isSaved(a);
      return SafeArea(
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Padding(
                padding: const EdgeInsets.fromLTRB(24, 0, 24, 8),
                child: Text(
                  a.title,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                  style: Theme.of(sheet).textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700),
                ),
              ),
              ListTile(
                key: const ValueKey('option-save'),
                leading: Icon(saved ? Icons.bookmark_remove_outlined : Icons.bookmark_add_outlined),
                title: Text(saved ? s.unsave : s.save),
                onTap: () {
                  Navigator.of(sheet).pop();
                  toggleSavedWithFeedback(context, a);
                },
              ),
              ListTile(
                key: const ValueKey('option-favorite'),
                leading: Icon(library.isFavorite(a) ? Icons.star_rounded : Icons.star_border_rounded),
                title: Text(library.isFavorite(a) ? s.removeFavorite : s.addFavorite),
                onTap: () {
                  Navigator.of(sheet).pop();
                  toggleFavoriteWithFeedback(context, a);
                },
              ),
              ListTile(
                key: const ValueKey('option-read'),
                leading: Icon(library.isRead(a) ? Icons.mark_email_unread_outlined : Icons.done_all_rounded),
                title: Text(library.isRead(a) ? s.markUnread : s.markRead),
                onTap: () {
                  Navigator.of(sheet).pop();
                  library.isRead(a) ? library.markUnread(a) : library.markRead(a);
                },
              ),
              ListTile(
                leading: const Icon(Icons.share_outlined),
                title: Text(s.share),
                onTap: () {
                  Navigator.of(sheet).pop();
                  shareArticle(context, a);
                },
              ),
              if (a.sourceName.isNotEmpty)
                ListTile(
                  key: const ValueKey('option-mute'),
                  leading: const Icon(Icons.visibility_off_outlined),
                  title: Text(s.muteSource(a.sourceName)),
                  subtitle: Text(s.muteSourceHint),
                  onTap: () {
                    Navigator.of(sheet).pop();
                    library.muteSource(a.sourceName);
                    messenger
                      ?..hideCurrentSnackBar()
                      ..showSnackBar(
                        SnackBar(
                          content: Text(s.sourceMuted(a.sourceName)),
                          behavior: SnackBarBehavior.floating,
                          action: SnackBarAction(label: s.undo, onPressed: () => library.unmuteSource(a.sourceName)),
                        ),
                      );
                  },
                ),
              const SizedBox(height: 8),
            ],
          ),
        ),
      );
    },
  );
}
