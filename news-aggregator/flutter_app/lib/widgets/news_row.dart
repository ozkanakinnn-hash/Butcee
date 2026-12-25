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

/// Haber kartı kutusu: yuvarlak köşe, ince kenar, solda renkli şerit (X kartlarıyla aynı dil).
class StripeCard extends StatelessWidget {
  const StripeCard({
    super.key,
    required this.child,
    this.onTap,
    this.onLongPress,
    this.stripe = HaberPalette.stripe,
    this.margin = const EdgeInsets.fromLTRB(14, 5, 14, 5),
    this.padding = const EdgeInsets.fromLTRB(14, 12, 14, 13),
  });

  final Widget child;
  final VoidCallback? onTap;
  final VoidCallback? onLongPress;
  final Color stripe;
  final EdgeInsets margin;
  final EdgeInsets padding;

  static const _radius = Radius.circular(14);

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    return Padding(
      padding: margin,
      child: Stack(
        children: [
          Positioned(
            left: 0,
            top: 0,
            bottom: 0,
            width: 30,
            child: DecoratedBox(
              decoration: BoxDecoration(
                color: stripe,
                borderRadius: const BorderRadius.horizontal(left: _radius),
              ),
            ),
          ),
          Padding(
            padding: const EdgeInsets.only(left: 4),
            child: Material(
              color: p.card,
              shape: RoundedRectangleBorder(
                borderRadius: const BorderRadius.all(_radius),
                side: BorderSide(color: p.border),
              ),
              clipBehavior: Clip.antiAlias,
              child: InkWell(
                onTap: onTap,
                onLongPress: onLongPress,
                child: SizedBox(
                  width: double.infinity,
                  child: Padding(padding: padding, child: child),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

/// Haberin üst satırı: büyük harfli mavi kategori ya da taze son dakikada kırmızı "SON DAKİKA", yanında zaman.
/// Doğrulanmamış haberde kategori yerine yayıncı adı yazar (yayıncının başlığı olduğu belli olsun).
class NewsMeta extends StatelessWidget {
  const NewsMeta({super.key, required this.article, required this.now, this.lead = false, this.clock = false});

  final ArticlesRecord article;
  final DateTime now;

  /// Manşet: sonunda "N kaynak doğruladı".
  final bool lead;

  /// Geçen süre yerine saat ("14.05").
  final bool clock;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final a = article;
    final breaking = a.isFreshBreakingAt(now);
    // Son Dakika sayfasında, çizelgeye girdiği saat
    final at = (clock ? a.sdAt : null) ?? a.breakingAt ?? a.publishedAt;
    final label = breaking && !clock
        ? s.upper(s.breakingInline)
        : a.verified
        ? s.upper(CategoriesRecord.known[a.labelCategoryIdAt(now)]?.localizedName(s.isEnglish) ?? '')
        : a.sourceName;
    final rest = [
      clock || (breaking && lead) ? clockOf(at, s) : timeAgo(at, s, now: now),
      if (lead && (a.brief?.sourceCount ?? 0) >= 2) s.sourcesConfirmed(a.brief!.sourceCount),
    ].where((e) => e.isNotEmpty).join(', ');
    return Text.rich(
      TextSpan(
        children: [
          if (label.isNotEmpty)
            TextSpan(
              text: label,
              style: TextStyle(color: breaking && !clock ? p.liveText : p.accentLight, fontWeight: FontWeight.w700),
            ),
          if (rest.isNotEmpty) TextSpan(text: label.isEmpty ? rest : '   $rest'),
        ],
      ),
      maxLines: 1,
      overflow: TextOverflow.ellipsis,
      style: TextStyle(color: p.text2, fontSize: 12.5, height: 1.35),
    );
  }
}

/// Haber kartı: üst satır + kalın başlık, sağda (varsa) küçük fotoğraf.
/// Uzun basış: kaydet, paylaş, kaynağı gizle…
class NewsRow extends StatelessWidget {
  const NewsRow({
    super.key,
    required this.article,
    this.repository = const NewsRepository(),
    this.now,
    this.compact = false,
    this.clock = false,
    this.cardKey,
  });

  final ArticlesRecord article;
  final NewsRepository repository;
  final DateTime? now;

  /// Sıkı dizilim (Ayarlar): fotoğrafsız, daha kısa kart.
  final bool compact;

  /// Son Dakika zaman çizelgesi: saat gösterilir.
  final bool clock;
  final Key? cardKey;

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
          child: StripeCard(
            key: cardKey ?? ValueKey(own ? 'for-you-${a.id}' : 'headline-${a.id}'),
            stripe: a.isFreshBreakingAt(t) ? AppTheme.breaking : HaberPalette.stripe,
            padding: compact ? const EdgeInsets.fromLTRB(14, 9, 14, 10) : const EdgeInsets.fromLTRB(14, 12, 12, 13),
            onTap: () => own
                ? openArticle(context, a, repository: repository)
                : openPublisherPage(context, a.originalUrl, sourceName: a.sourceName, title: a.title, article: a),
            onLongPress: () => showArticleOptions(context, a),
            child: Row(
              children: [
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      NewsMeta(article: a, now: t, clock: clock),
                      const SizedBox(height: 4),
                      Text(
                        a.displayTitle,
                        maxLines: compact ? 2 : 4,
                        overflow: TextOverflow.ellipsis,
                        style: TextStyle(
                          color: read ? p.text2 : p.text,
                          fontSize: compact ? 15.5 : 17,
                          fontWeight: FontWeight.w700,
                          height: 1.27,
                        ),
                      ),
                    ],
                  ),
                ),
                if (photo != null) ...[
                  const SizedBox(width: 12),
                  ClipRRect(
                    borderRadius: BorderRadius.circular(10),
                    child: NewsPhoto(url: photo, width: 84, height: 76),
                  ),
                ],
              ],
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

/// Manşet: tam genişlik fotoğrafın üstüne binen büyük kart; uygun fotoğraf yoksa büyük yazılı kart + özetin başı.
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
    void open() => openArticle(context, a, repository: repository);
    final card = StripeCard(
      key: ValueKey('for-you-${a.id}'),
      stripe: a.isFreshBreakingAt(t) ? AppTheme.breaking : HaberPalette.stripe,
      margin: EdgeInsets.fromLTRB(14, photo == null ? 14 : 0, 14, 5),
      padding: const EdgeInsets.fromLTRB(16, 15, 16, 17),
      onTap: open,
      onLongPress: () => showArticleOptions(context, a),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          NewsMeta(article: a, now: t, lead: true),
          const SizedBox(height: 6),
          Text(
            a.displayTitle,
            style: TextStyle(
              color: p.text,
              fontSize: photo != null ? 23 : 27,
              fontWeight: FontWeight.w800,
              height: 1.2,
              letterSpacing: -0.3,
            ),
          ),
          if (photo == null && (a.brief?.text ?? '').isNotEmpty) ...[
            const SizedBox(height: 10),
            Text(snippet(a.brief!.text), style: TextStyle(color: p.text2, fontSize: 15.5, height: 1.42)),
          ],
        ],
      ),
    );
    if (photo == null) return card;
    final height = MediaQuery.sizeOf(context).width >= 600 ? 320.0 : 210.0;
    return Stack(
      children: [
        GestureDetector(
          onTap: open,
          child: NewsPhoto(url: photo, height: height),
        ),
        Padding(
          padding: EdgeInsets.only(top: height - 44),
          child: card,
        ),
      ],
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
