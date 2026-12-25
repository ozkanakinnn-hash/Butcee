import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/material.dart';

import '../theme.dart';

import '../backend/schema/articles_record.dart';
import '../l10n/app_strings.dart';
import '../services/library_store.dart';
import '../utils/storage.dart';
import '../utils/time_ago.dart';
import 'article_actions.dart';
import 'news_row.dart';

/// Kitaplık ve arama kartı: akıştaki haber kartıyla aynı kutu; altta kaynak, zaman ve seçenekler.
class ArticleCard extends StatelessWidget {
  const ArticleCard({
    super.key,
    required this.article,
    required this.onTap,
    this.showActions = true,
    this.dimWhenRead = true,
  });

  final ArticlesRecord article;
  final VoidCallback onTap;

  /// "⋮" seçenekler menüsü (düzenleme kipinde gizlenir).
  final bool showActions;

  /// Okunan haberin başlığı soluk gösterilir (Geçmiş ekranında kapalı).
  final bool dimWhenRead;

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: LibraryStore.instance,
    builder: (context, _) {
      final p = HaberPalette.of(context);
      final a = article;
      final read = dimWhenRead && LibraryStore.instance.isRead(a);
      // Olayın lisanslı fotoğrafı; cihazdaki kayıtta (kitaplık) saklanan görsel. Yoksa boş kutu çizilmez.
      final photo = a.visual != null ? a.visual!.photoUrl ?? '' : (a.reference == null ? a.imageUrl : '');
      final meta = _Meta(article: a, time: timeAgo(a.publishedAt, S.of(context)), color: p.text2);
      return StripeCard(
        onTap: onTap,
        onLongPress: showActions ? () => showArticleOptions(context, a) : null,
        padding: EdgeInsets.fromLTRB(14, 12, showActions ? 6 : 12, showActions ? 7 : 12),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Row(
              children: [
                Expanded(
                  child: Text(
                    a.displayTitle,
                    maxLines: 4,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(
                      color: read ? p.text2 : p.text,
                      fontSize: 16.5,
                      fontWeight: FontWeight.w700,
                      height: 1.27,
                    ),
                  ),
                ),
                if (photo.isNotEmpty) ...[
                  const SizedBox(width: 12),
                  ClipRRect(
                    borderRadius: BorderRadius.circular(10),
                    child: NewsPhoto(url: photo, width: 72, height: 64),
                  ),
                ],
                SizedBox(width: showActions ? 6 : 0),
              ],
            ),
            SizedBox(height: showActions ? 4 : 8),
            if (showActions)
              Row(
                children: [
                  Expanded(child: meta),
                  ArticleCardActions(article: a, color: p.text2),
                ],
              )
            else
              meta,
          ],
        ),
      );
    },
  );
}

/// Kart altındaki seçenekler: kayıtlıysa küçük yer imi işareti + "⋮" (kaydet, paylaş, kaynağı gizle).
/// Kart eylemleri: kaydedildi işareti + ⋮ menüsü (kaydet, paylaş, kaynağı gizle…).
class ArticleCardActions extends StatelessWidget {
  const ArticleCardActions({super.key, required this.article, required this.color});

  final ArticlesRecord article;
  final Color color;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final saved = LibraryStore.instance.isSaved(article);
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        if (saved)
          Padding(
            padding: const EdgeInsets.only(left: 6),
            child: Icon(
              Icons.bookmark_rounded,
              key: ValueKey('saved-mark-${article.id}'),
              size: 16,
              color: Theme.of(context).colorScheme.primary,
              semanticLabel: s.savedArticles,
            ),
          ),
        IconButton(
          key: ValueKey('more-${article.id}'),
          constraints: const BoxConstraints.tightFor(width: 32, height: 28),
          padding: EdgeInsets.zero,
          iconSize: 20,
          visualDensity: VisualDensity.compact,
          tooltip: s.moreOptions,
          color: color,
          icon: const Icon(Icons.more_vert_rounded),
          onPressed: () => showArticleOptions(context, article),
        ),
      ],
    );
  }
}

/// "● Kaynak · 5 dk önce" satırı (kaynak logosu varsa küçük daire içinde).
class _Meta extends StatelessWidget {
  const _Meta({required this.article, required this.time, required this.color});

  final ArticlesRecord article;
  final String time;
  final Color color;

  @override
  Widget build(BuildContext context) {
    final style = Theme.of(context).textTheme.bodySmall?.copyWith(color: color, fontWeight: FontWeight.w500);
    return Row(
      children: [
        if (article.sourceLogoUrl.isNotEmpty) ...[
          ClipOval(
            child: CachedNetworkImage(
              cacheManager: AppStorage.images,
              imageUrl: article.sourceLogoUrl,
              width: 16,
              height: 16,
              memCacheWidth: 48,
              fadeInDuration: Duration.zero,
              fit: BoxFit.cover,
              errorWidget: (_, _, _) => const SizedBox(width: 16, height: 16),
            ),
          ),
          const SizedBox(width: 6),
        ],
        Flexible(
          child: Text(
            [article.sourceName, time].where((e) => e.isNotEmpty).join(', '),
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: style,
          ),
        ),
        if (article.alsoBy.length >= 2) ...[const SizedBox(width: 8), _SourcesChip(sources: article.alsoBy)],
      ],
    );
  }
}

/// "3 kaynakta" rozeti: dokununca aynı olayı veren yayıncıların listesi.
class _SourcesChip extends StatelessWidget {
  const _SourcesChip({required this.sources});

  final List<String> sources;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final scheme = Theme.of(context).colorScheme;
    return InkWell(
      borderRadius: BorderRadius.circular(10),
      onTap: () => showModalBottomSheet<void>(
        context: context,
        showDragHandle: true,
        builder: (ctx) => SafeArea(
          child: Padding(
            padding: const EdgeInsets.fromLTRB(20, 0, 20, 20),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(s.whoReported, style: Theme.of(ctx).textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w700)),
                const SizedBox(height: 4),
                Text(s.whoReportedDesc(sources.length), style: Theme.of(ctx).textTheme.bodySmall),
                const SizedBox(height: 12),
                Wrap(
                  spacing: 8,
                  runSpacing: 8,
                  children: [for (final src in sources) Chip(label: Text(src), visualDensity: VisualDensity.compact)],
                ),
              ],
            ),
          ),
        ),
      ),
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
        decoration: BoxDecoration(color: scheme.primaryContainer, borderRadius: BorderRadius.circular(10)),
        child: Text(
          s.inSources(sources.length),
          style: Theme.of(context).textTheme.labelSmall?.copyWith(color: scheme.onPrimaryContainer, fontWeight: FontWeight.w700),
        ),
      ),
    );
  }
}

/// Yeni gelen haberlerin görsellerini (ilk [count] tanesi) ekrana gelmeden önce diske indirir;
/// kaydırınca görsel beklemeden hazır olur. Hatalar sessizce yok sayılır.
void prefetchArticleImages(BuildContext context, Iterable<ArticlesRecord> articles, {int count = 10}) {
  final urls = <String>{
    for (final a in articles.take(count)) ...[if (a.imageUrl.isNotEmpty) a.imageUrl, if (a.sourceLogoUrl.isNotEmpty) a.sourceLogoUrl],
  };
  for (final url in urls) {
    // Ön yükleme hatası akışı etkilememeli (ör. "çevrimdışı" sayılmamalı).
    try {
      AppStorage.images.getSingleFile(url).ignore(); // önbellekte varsa indirmez
    } catch (_) {}
  }
}
