import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/material.dart';

import '../backend/news_repository.dart';
import '../backend/schema/articles_record.dart';
import '../backend/schema/categories_record.dart';
import '../l10n/app_strings.dart';
import '../pages/article_detail_page.dart' show openPublisherPage;
import '../services/library_store.dart';
import '../theme.dart';
import '../utils/storage.dart';
import '../utils/time_ago.dart';
import 'article_actions.dart';

/// Haberin üst satırı: kategori (mavi) ya da taze son dakikada "Son dakika" (kırmızı), sonra virgülle zaman.
/// Doğrulanmamış haberde kategori yerine yayıncı adı yazar (yayıncının başlığı olduğu belli olsun).
class NewsMeta extends StatelessWidget {
  const NewsMeta({super.key, required this.article, required this.now, this.lead = false});

  final ArticlesRecord article;
  final DateTime now;

  /// Manşet: süren son dakikada saat, sonunda "N kaynak doğruladı".
  final bool lead;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final a = article;
    final breaking = a.isFreshBreakingAt(now);
    final at = a.breakingAt ?? a.publishedAt;
    final label = breaking
        ? s.breakingInline
        : a.verified
        ? (CategoriesRecord.known[a.labelCategoryIdAt(now)]?.localizedName(s.isEnglish) ?? '')
        : a.sourceName;
    final rest = [
      breaking && lead ? clockOf(at, s) : timeAgo(at, s, now: now),
      if (lead && (a.brief?.sourceCount ?? 0) >= 2) s.sourcesConfirmed(a.brief!.sourceCount),
    ].where((e) => e.isNotEmpty).join(', ');
    return Text.rich(
      TextSpan(
        children: [
          if (label.isNotEmpty)
            TextSpan(
              text: label,
              style: TextStyle(
                color: breaking ? p.liveText : p.accentLight,
                fontWeight: breaking ? FontWeight.w700 : FontWeight.w500,
              ),
            ),
          if (rest.isNotEmpty) TextSpan(text: label.isEmpty ? rest : ', $rest'),
        ],
      ),
      maxLines: 1,
      overflow: TextOverflow.ellipsis,
      style: TextStyle(color: p.text2, fontSize: 13.5, height: 1.35),
    );
  }
}

/// Haber satırı: üst satır + serif başlık, sağda (varsa) küçük fotoğraf, üstte ince ayraç. Kutu yok.
/// Uzun basış: kaydet, paylaş, kaynağı gizle…
class NewsRow extends StatelessWidget {
  const NewsRow({
    super.key,
    required this.article,
    this.repository = const NewsRepository(),
    this.now,
    this.divider = true,
    this.compact = false,
  });

  final ArticlesRecord article;
  final NewsRepository repository;
  final DateTime? now;
  final bool divider;

  /// Sıkı dizilim (Ayarlar): fotoğrafsız, daha kısa satır.
  final bool compact;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    final a = article;
    final t = now ?? DateTime.now();
    // Doğrulanmış olay uygulamada, diğer haber yayıncının sayfasında açılır
    final own = a.verified && a.hasVerifiedContent;
    final photo = compact || !own ? null : a.visual?.photoUrl;
    return ListenableBuilder(
      listenable: LibraryStore.instance,
      builder: (context, _) {
        final read = LibraryStore.instance.isRead(a);
        return Semantics(
          button: true,
          child: InkWell(
            key: ValueKey(own ? 'for-you-${a.id}' : 'headline-${a.id}'),
            onTap: () => own
                ? openArticle(context, a, repository: repository)
                : openPublisherPage(context, a.originalUrl, sourceName: a.sourceName, title: a.title, article: a),
            onLongPress: () => showArticleOptions(context, a),
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: 18),
              child: DecoratedBox(
                decoration: BoxDecoration(
                  border: divider ? Border(top: BorderSide(color: p.border)) : null,
                ),
                child: Padding(
                  padding: EdgeInsets.symmetric(vertical: compact ? 9 : 12),
                  child: Row(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            NewsMeta(article: a, now: t),
                            const SizedBox(height: 2),
                            Text(
                              a.displayTitle,
                              maxLines: compact ? 2 : 4,
                              overflow: TextOverflow.ellipsis,
                              style: TextStyle(
                                fontFamily: AppTheme.serif,
                                color: read ? p.text2 : p.text,
                                fontSize: compact ? 17 : 18.5,
                                fontWeight: FontWeight.w600,
                                height: 1.2,
                              ),
                            ),
                          ],
                        ),
                      ),
                      if (photo != null) ...[
                        const SizedBox(width: 14),
                        ClipRRect(
                          borderRadius: BorderRadius.circular(8),
                          child: NewsPhoto(url: photo, width: 84, height: 68),
                        ),
                      ],
                    ],
                  ),
                ),
              ),
            ),
          ),
        );
      },
    );
  }
}

/// Fotoğraf: yüklenene kadar (ve yüklenemezse) düz yüzey rengi; yer kaymaz.
class NewsPhoto extends StatelessWidget {
  const NewsPhoto({super.key, required this.url, this.width, required this.height});

  final String url;
  final double? width;
  final double height;

  @override
  Widget build(BuildContext context) {
    final blank = ColoredBox(color: HaberPalette.of(context).card);
    return SizedBox(
      width: width ?? double.infinity,
      height: height,
      child: CachedNetworkImage(
        cacheManager: AppStorage.images,
        imageUrl: url,
        fit: BoxFit.cover,
        memCacheWidth: width == null ? 1200 : 320,
        fadeInDuration: const Duration(milliseconds: 120),
        placeholder: (_, _) => blank,
        errorWidget: (_, _, _) => blank,
      ),
    );
  }
}

/// Manşet: uygun fotoğraf varsa tam genişlik fotoğraf + başlık; yoksa büyük yazılı manşet + özetin başı.
class LeadStory extends StatelessWidget {
  const LeadStory({
    super.key,
    required this.article,
    this.repository = const NewsRepository(),
    this.now,
    this.allowPhoto = true,
  });

  final ArticlesRecord article;
  final NewsRepository repository;
  final DateTime? now;
  final bool allowPhoto;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    final a = article;
    final t = now ?? DateTime.now();
    final v = a.visual;
    // Sunucu "manşete uygun değil" derse (visual.lead == false) fotoğraf kullanılmaz
    final photo = allowPhoto && v != null && v.leadOk ? v.photoUrl : null;
    TextStyle title(double size, double height) => TextStyle(
      fontFamily: AppTheme.serif,
      color: p.text,
      fontSize: size,
      fontWeight: FontWeight.w600,
      height: height,
      letterSpacing: -0.2,
    );
    return InkWell(
      key: ValueKey('for-you-${a.id}'),
      onTap: () => openArticle(context, a, repository: repository),
      onLongPress: () => showArticleOptions(context, a),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          if (photo != null) NewsPhoto(url: photo, height: MediaQuery.sizeOf(context).width >= 600 ? 300 : 186),
          Padding(
            padding: photo != null ? const EdgeInsets.fromLTRB(18, 11, 18, 14) : const EdgeInsets.fromLTRB(18, 18, 18, 18),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                NewsMeta(article: a, now: t, lead: true),
                SizedBox(height: photo != null ? 3 : 6),
                Text(a.displayTitle, style: photo != null ? title(25, 1.13) : title(32, 1.08)),
                if (photo == null && (a.brief?.text ?? '').isNotEmpty) ...[
                  const SizedBox(height: 10),
                  Text(
                    snippet(a.brief!.text),
                    style: TextStyle(color: p.text2, fontSize: 16, height: 1.4),
                  ),
                ],
              ],
            ),
          ),
        ],
      ),
    );
  }
}

/// Özetin ilk bir-iki cümlesi (en çok ~180 karakter).
String snippet(String text) {
  final t = text.trim();
  if (t.length <= 180) return t;
  final cut = t.substring(0, 180);
  final dot = cut.lastIndexOf(RegExp(r'[.!?]\s'));
  return dot >= 60 ? cut.substring(0, dot + 1) : '${cut.substring(0, cut.lastIndexOf(' '))}…';
}
