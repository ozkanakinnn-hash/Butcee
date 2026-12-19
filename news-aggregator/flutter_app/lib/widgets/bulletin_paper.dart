import 'package:flutter/material.dart';

import '../backend/news_repository.dart';
import '../backend/schema/articles_record.dart';
import '../backend/schema/categories_record.dart';
import '../l10n/app_strings.dart';
import '../pages/article_detail_page.dart';
import '../theme.dart';
import '../utils/time_ago.dart';
import 'article_actions.dart';
import 'category_icons.dart';
import 'premium.dart';

/// Günün bülteni — tek bir gazete sayfası gibi (Bugün ekranında aşağı kaydırılır):
/// künye (bülten adı, tarih), yapay zekâ özeti, ardından tüm haberler alt alta. Her haberde görsel (sırayla solda /
/// sağda), yapay zekâ başlığı, özetin tamamı, öne çıkanlar ve tıklanabilir kaynak bağlantısı.
class BulletinPaper extends StatelessWidget {
  const BulletinPaper({
    super.key,
    required this.articles,
    required this.repository,
    this.lead = '',
    this.slot = '',
    this.now,
  });

  final List<ArticlesRecord> articles;
  final NewsRepository repository;
  final String lead;

  /// sabah / ogle / aksam / gece (boşsa saate göre).
  final String slot;
  final DateTime? now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final t = now ?? DateTime.now();
    final title = s.bulletinTitle(slot.isEmpty ? heroSceneFor(t) : slot);
    return Container(
      key: const ValueKey('bulletin-paper'),
      margin: const EdgeInsets.fromLTRB(12, 4, 12, 16),
      decoration: BoxDecoration(
        color: p.card,
        borderRadius: BorderRadius.circular(22),
        border: Border.all(color: p.border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          // Künye
          Padding(
            padding: const EdgeInsets.fromLTRB(18, 18, 18, 10),
            child: Column(
              children: [
                Text(
                  s.upper(s.appName),
                  style: TextStyle(color: p.accentLight, fontSize: 12, fontWeight: FontWeight.w800, letterSpacing: 2.4),
                ),
                const SizedBox(height: 4),
                Text(
                  title,
                  textAlign: TextAlign.center,
                  style: TextStyle(
                    fontFamily: AppTheme.serif,
                    color: p.text,
                    fontSize: 32,
                    fontWeight: FontWeight.w700,
                  ),
                ),
                const SizedBox(height: 6),
                Text(
                  '${s.longDate(t)}  ·  ${s.bulletinCount(articles.length)}',
                  textAlign: TextAlign.center,
                  style: TextStyle(color: p.text2, fontSize: 13),
                ),
              ],
            ),
          ),
          _Rule(color: p.text, thick: true),
          if (lead.isNotEmpty)
            Padding(
              padding: const EdgeInsets.fromLTRB(18, 14, 18, 14),
              child: Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Padding(
                    padding: const EdgeInsets.only(top: 3),
                    child: Icon(Icons.auto_awesome, size: 18, color: p.accentLight),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          s.bulletinLeadTitle,
                          style: TextStyle(
                            color: p.accentLight,
                            fontSize: 12.5,
                            fontWeight: FontWeight.w800,
                            letterSpacing: 1,
                          ),
                        ),
                        const SizedBox(height: 4),
                        Text(lead, style: TextStyle(color: p.text, fontSize: 16, height: 1.45)),
                      ],
                    ),
                  ),
                ],
              ),
            ),
          if (lead.isNotEmpty) _Rule(color: p.border),
          for (final (i, a) in articles.indexed) ...[
            _BulletinStory(article: a, index: i, repository: repository, now: t),
            if (i < articles.length - 1) _Rule(color: p.border),
          ],
          const SizedBox(height: 6),
        ],
      ),
    );
  }
}

class _Rule extends StatelessWidget {
  const _Rule({required this.color, this.thick = false});
  final Color color;
  final bool thick;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.symmetric(horizontal: 18),
    child: Container(height: thick ? 2 : 1, color: thick ? color.withValues(alpha: 0.7) : color),
  );
}

class _BulletinStory extends StatelessWidget {
  const _BulletinStory({required this.article, required this.index, required this.repository, required this.now});

  final ArticlesRecord article;
  final int index;
  final NewsRepository repository;
  final DateTime now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final a = article;
    final cat = CategoriesRecord.known[a.labelCategoryIdAt(now)];
    final brief = a.brief;
    final imageRight = index.isOdd;
    final head = Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      textDirection: imageRight ? TextDirection.rtl : TextDirection.ltr,
      children: [
        if (a.visual != null) ...[
          SizedBox(width: 128, height: 96, child: StoryThumb(article: a, radius: 12)),
          const SizedBox(width: 12),
        ],
        Expanded(
          child: Column(
            textDirection: TextDirection.ltr,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Text(
                    '${index + 1}',
                    style: TextStyle(color: p.accentLight, fontSize: 13, fontWeight: FontWeight.w800),
                  ),
                  const SizedBox(width: 6),
                  Icon(iconForCategory(cat?.iconName), size: 14, color: p.accentLight),
                  const SizedBox(width: 3),
                  Flexible(
                    child: Text(
                      [
                        cat?.localizedName(s.isEnglish) ?? '',
                        timeAgo(a.publishedAt, s, now: now),
                      ].where((e) => e.isNotEmpty).join('  •  '),
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(color: p.text2, fontSize: 12.5, fontWeight: FontWeight.w600),
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 4),
              Text(
                a.displayTitle,
                style: TextStyle(
                  fontFamily: AppTheme.serif,
                  color: p.text,
                  fontSize: 19,
                  fontWeight: FontWeight.w700,
                  height: 1.22,
                ),
              ),
            ],
          ),
        ),
      ],
    );
    return InkWell(
      key: ValueKey('bulletin-story-${a.id}'),
      onTap: () => openArticle(context, a, repository: repository),
      onLongPress: () => showArticleOptions(context, a),
      child: Padding(
        padding: const EdgeInsets.fromLTRB(18, 16, 18, 14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            head,
            if (brief != null && brief.text.isNotEmpty) ...[
              const SizedBox(height: 10),
              // Özetin tamamı (kısaltılmaz)
              Text(brief.text, style: TextStyle(color: p.text, fontSize: 15.5, height: 1.5)),
            ],
            if (brief != null && brief.points.isNotEmpty) ...[
              const SizedBox(height: 8),
              for (final pt in brief.points)
                Padding(
                  padding: const EdgeInsets.only(bottom: 4),
                  child: Row(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Padding(
                        padding: const EdgeInsets.only(top: 7, right: 8),
                        child: Container(
                          width: 5,
                          height: 5,
                          decoration: BoxDecoration(color: p.accentLight, shape: BoxShape.circle),
                        ),
                      ),
                      Expanded(
                        child: Text(pt, style: TextStyle(color: p.text2, fontSize: 14.5, height: 1.4)),
                      ),
                    ],
                  ),
                ),
            ],
            const SizedBox(height: 10),
            Row(
              children: [
                if (a.originalUrl.isNotEmpty)
                  Expanded(
                    child: Align(
                      alignment: Alignment.centerLeft,
                      child: InkWell(
                        key: ValueKey('bulletin-source-${a.id}'),
                        borderRadius: BorderRadius.circular(8),
                        onTap: () => openPublisherPage(
                          context,
                          a.originalUrl,
                          sourceName: a.sourceName,
                          title: a.displayTitle,
                          article: a,
                        ),
                        child: Padding(
                          padding: const EdgeInsets.symmetric(vertical: 4),
                          child: Row(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Icon(Icons.link_rounded, size: 17, color: p.accentLight),
                              const SizedBox(width: 5),
                              Flexible(
                                child: Text(
                                  s.moreAtSource(a.sourceName),
                                  maxLines: 1,
                                  overflow: TextOverflow.ellipsis,
                                  style: TextStyle(
                                    color: p.accentLight,
                                    fontSize: 14,
                                    fontWeight: FontWeight.w700,
                                    decoration: TextDecoration.underline,
                                    decorationColor: p.accentLight.withValues(alpha: 0.5),
                                  ),
                                ),
                              ),
                            ],
                          ),
                        ),
                      ),
                    ),
                  )
                else
                  const Spacer(),
              ],
            ),
          ],
        ),
      ),
    );
  }
}
