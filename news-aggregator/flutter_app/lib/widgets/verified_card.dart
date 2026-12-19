import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/material.dart';

import 'article_card.dart';

import '../backend/schema/articles_record.dart';
import '../l10n/app_strings.dart';
import '../utils/storage.dart';
import '../utils/time_ago.dart';

/// Doğrulama rozeti: "%92 doğrulandı" (yeşil ≥85, mavi ≥70).
class VerifyBadge extends StatelessWidget {
  const VerifyBadge({super.key, required this.score, this.dense = false});

  final int score;
  final bool dense;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final c = score >= 85 ? const Color(0xFF15803D) : const Color(0xFF1D4ED8);
    return Container(
      key: const ValueKey('verify-badge'),
      padding: EdgeInsets.symmetric(
        horizontal: dense ? 6 : 8,
        vertical: dense ? 2 : 3,
      ),
      decoration: BoxDecoration(
        color: c.withValues(alpha: 0.12),
        borderRadius: BorderRadius.circular(20),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(Icons.verified_rounded, size: dense ? 13 : 15, color: c),
          const SizedBox(width: 4),
          Text(
            s.verifiedPct(score),
            style: TextStyle(
              color: c,
              fontWeight: FontWeight.w800,
              fontSize: dense ? 11 : 12,
            ),
          ),
        ],
      ),
    );
  }
}

/// Telifsiz görsel + atıf satırı ("Temsili görsel · Fotoğraf: X / Pexels" ya da Wikimedia lisansı).
class StoryVisualImage extends StatelessWidget {
  const StoryVisualImage({
    super.key,
    required this.visual,
    this.aspect = 16 / 9,
    this.radius = 16,
    this.creditInside = true,
  });

  final StoryVisual visual;
  final double aspect;
  final double radius;

  /// Atıf görselin üstünde (akış kartı) ya da altında (detay).
  final bool creditInside;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final credit = [
      visual.representative ? s.representativeImage : s.archivePhoto,
      if (visual.credit.isNotEmpty) s.photoCredit(visual.credit),
      if (visual.license.isNotEmpty) visual.license,
    ].join(' · ');
    final img = ClipRRect(
      borderRadius: BorderRadius.circular(radius),
      child: AspectRatio(
        aspectRatio: aspect,
        child: Stack(
          fit: StackFit.expand,
          children: [
            CachedNetworkImage(
              cacheManager: AppStorage.images,
              imageUrl: visual.url,
              fit: BoxFit.cover,
              fadeInDuration: const Duration(milliseconds: 120),
              placeholder: (_, _) =>
                  ColoredBox(color: theme.colorScheme.surfaceContainerHighest),
              errorWidget: (_, _, _) =>
                  ColoredBox(color: theme.colorScheme.surfaceContainerHighest),
            ),
            if (creditInside && credit.isNotEmpty)
              Positioned(
                left: 8,
                bottom: 8,
                right: 8,
                child: Align(
                  alignment: Alignment.bottomLeft,
                  child: Container(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 6,
                      vertical: 2,
                    ),
                    decoration: BoxDecoration(
                      color: Colors.black.withValues(alpha: 0.55),
                      borderRadius: BorderRadius.circular(6),
                    ),
                    child: Text(
                      credit,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(color: Colors.white, fontSize: 10),
                    ),
                  ),
                ),
              ),
          ],
        ),
      ),
    );
    if (creditInside || credit.isEmpty) return img;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        img,
        Padding(
          padding: const EdgeInsets.only(top: 6),
          child: Text(
            credit,
            key: const ValueKey('visual-credit'),
            style: theme.textTheme.labelSmall?.copyWith(
              color: theme.colorScheme.onSurfaceVariant,
            ),
          ),
        ),
      ],
    );
  }
}

/// Doğrulanmış olay kartı (1.2 akışı): telifsiz görsel, kategori + doğrulama rozeti, yapay zekâ başlığı,
/// iki satır editör özeti, "6 kaynak · 12 dk önce".
class VerifiedStoryCard extends StatelessWidget {
  const VerifiedStoryCard({
    super.key,
    required this.article,
    required this.onTap,
    this.categoryName = '',
    this.now,
  });

  final ArticlesRecord article;
  final VoidCallback onTap;
  final String categoryName;
  final DateTime? now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final a = article;
    final muted = theme.colorScheme.onSurfaceVariant;
    final n = a.storyItems.where((i) => !i.weak).length;
    final sources = n >= 2 ? n : a.alsoBy.length;
    // iPad / geniş ekran: kart en fazla 720 pt, görsel daha yatay (çok büyük görünmesin)
    final wide = MediaQuery.sizeOf(context).width >= 600;
    return InkWell(
      key: ValueKey('vcard-${a.id}'),
      onTap: onTap,
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 720),
          child: Padding(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 14),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                if (a.visual != null) ...[
                  StoryVisualImage(
                    visual: a.visual!,
                    aspect: wide ? 21 / 9 : 16 / 9,
                  ),
                  const SizedBox(height: 10),
                ],
                Row(
                  children: [
                    if (categoryName.isNotEmpty)
                      Flexible(
                        child: Text(
                          s.upper(categoryName),
                          overflow: TextOverflow.ellipsis,
                          style: theme.textTheme.labelSmall?.copyWith(
                            color: a.isFreshBreaking
                                ? const Color(0xFFD62828)
                                : theme.colorScheme.primary,
                            fontWeight: FontWeight.w800,
                            letterSpacing: 1,
                          ),
                        ),
                      ),
                    const SizedBox(width: 8),
                    if (a.verify != null)
                      VerifyBadge(score: a.verify!.score, dense: true),
                  ],
                ),
                const SizedBox(height: 6),
                Text(
                  a.displayTitle,
                  style: theme.textTheme.titleLarge?.copyWith(
                    fontWeight: FontWeight.w800,
                    height: 1.2,
                  ),
                ),
                if (a.brief != null) ...[
                  const SizedBox(height: 6),
                  Text(
                    a.brief!.text,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: theme.textTheme.bodyMedium?.copyWith(
                      color: muted,
                      height: 1.4,
                    ),
                  ),
                ],
                const SizedBox(height: 4),
                Row(
                  children: [
                    Expanded(
                      child: Text(
                        [
                          if (sources >= 2) s.sourcesCount(sources),
                          timeAgo(a.publishedAt, s, now: now),
                        ].where((e) => e.isNotEmpty).join(' · '),
                        style: theme.textTheme.labelMedium?.copyWith(color: muted),
                      ),
                    ),
                    // Kaydet / paylaş / kaynağı gizle (eski karttaki işlevler korunur)
                    ArticleCardActions(article: a, color: muted),
                  ],
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
