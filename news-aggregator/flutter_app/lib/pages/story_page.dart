import 'package:flutter/material.dart';

import '../backend/news_repository.dart';
import '../backend/schema/articles_record.dart';
import '../l10n/app_strings.dart';
import '../theme.dart';
import '../utils/time_ago.dart';
import '../widgets/responsive.dart';
import 'article_detail_page.dart';

/// Olay dosyası: aynı olayı veren yayıncıların başlıkları yan yana (kaynak karşılaştırması).
///
/// Veri sunucudan gelir (`articles.story_items`): her yayıncının başlığı, saati ve haber kimliği.
/// Yanlış eşleşmeye karşı sunucu zayıf eşleşmeleri `w` ile işaretler → burada "Olası ilgili" başlığı altında ayrı.
/// Kaynaklar arasında farklı verilen sayılar (`story_conflict`) başlıklarda vurgulanır.
class StoryPage extends StatelessWidget {
  const StoryPage({super.key, required this.article, this.repository, this.now});

  final ArticlesRecord article;
  final NewsRepository? repository;
  final DateTime? now;

  static Route<void> route(ArticlesRecord article, {NewsRepository? repository}) =>
      MaterialPageRoute<void>(builder: (_) => StoryPage(article: article, repository: repository));

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final items = article.storyItems;
    final strong = items.where((i) => !i.weak).toList();
    final weak = items.where((i) => i.weak).toList();
    final values = {for (final v in article.storyConflict.values) ...v};
    final headline = strong.isNotEmpty ? strong.first.title : article.title;

    return Scaffold(
      appBar: AppBar(title: Text(s.storyFile)),
      body: ListView(
        key: const ValueKey('story-page'),
        padding: EdgeInsets.only(bottom: 24 + MediaQuery.paddingOf(context).bottom),
        children: [
          ReadableWidth(
            maxWidth: 720,
            child: Padding(
              padding: const EdgeInsets.fromLTRB(20, 4, 20, 0),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Text(
                    s.upper(s.storyFileKicker(strong.length)),
                    style: theme.textTheme.labelMedium?.copyWith(
                      color: theme.colorScheme.primary,
                      fontWeight: FontWeight.w800,
                      letterSpacing: 1.0,
                    ),
                  ),
                  const SizedBox(height: 6),
                  Text(headline, style: theme.textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.w700, height: 1.18)),
                  const SizedBox(height: 10),
                  Text(s.storyFileDesc, style: theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.onSurfaceVariant)),
                  if (article.storyConflict.isNotEmpty) ...[
                    const SizedBox(height: 14),
                    ConflictNote(conflict: article.storyConflict),
                  ],
                  const SizedBox(height: 8),
                  for (final (i, item) in strong.indexed)
                    StoryItemRow(
                      item: item,
                      first: i == 0,
                      highlight: values,
                      now: now,
                      onTap: () => _open(context, item),
                    ),
                  if (weak.isNotEmpty) ...[
                    const SizedBox(height: 20),
                    Text(
                      s.possiblyRelated,
                      style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800),
                    ),
                    Text(
                      s.possiblyRelatedDesc,
                      style: theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.onSurfaceVariant),
                    ),
                    for (final item in weak)
                      StoryItemRow(item: item, highlight: const {}, now: now, onTap: () => _open(context, item)),
                  ],
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }

  /// Yayıncının haberini aç: tam kayıt sunucudan (yoksa başlıkla) → haber detayı → yayıncının sitesi.
  Future<void> _open(BuildContext context, StoryItem item) async {
    final nav = Navigator.of(context);
    ArticlesRecord? full;
    try {
      full = await repository?.fetchArticle(item.id);
    } catch (_) {}
    nav.push(
      ArticleDetailPage.route(
        full ?? ArticlesRecord.local(id: item.id, title: item.title, originalUrl: '', sourceName: item.source, publishedAt: item.at),
        repository: repository,
      ),
    );
  }
}

/// "Kaynaklar arasında farklı rakamlar: yaralı 12 / 14" uyarısı.
class ConflictNote extends StatelessWidget {
  const ConflictNote({super.key, required this.conflict});

  final Map<String, List<String>> conflict;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final dark = theme.brightness == Brightness.dark;
    final parts = [for (final e in conflict.entries) '${s.unitName(e.key)} ${e.value.join(' / ')}'];
    return Container(
      key: const ValueKey('story-conflict'),
      padding: const EdgeInsets.fromLTRB(12, 10, 12, 10),
      decoration: BoxDecoration(
        color: dark ? const Color(0xFF2A1A0E) : const Color(0xFFFFF7ED),
        border: const Border(left: BorderSide(color: Color(0xFFEA580C), width: 3)),
        borderRadius: BorderRadius.circular(6),
      ),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Icon(Icons.compare_arrows_rounded, size: 18, color: Color(0xFFEA580C)),
          const SizedBox(width: 8),
          Expanded(
            child: Text(
              '${s.conflictTitle}: ${parts.join(' · ')}. ${s.conflictHint}',
              style: theme.textTheme.bodySmall?.copyWith(
                color: dark ? const Color(0xFFFDBA74) : const Color(0xFF9A3412),
                fontWeight: FontWeight.w600,
                height: 1.35,
              ),
            ),
          ),
        ],
      ),
    );
  }
}

/// Tek yayıncının satırı: kaynak + saat solda, başlık sağda (farklı sayılar vurgulu).
class StoryItemRow extends StatelessWidget {
  const StoryItemRow({
    super.key,
    required this.item,
    required this.highlight,
    required this.onTap,
    this.first = false,
    this.now,
  });

  final StoryItem item;
  final Set<String> highlight;
  final VoidCallback onTap;
  final bool first;
  final DateTime? now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final muted = theme.colorScheme.onSurfaceVariant;
    final at = item.at;
    String two(int v) => v.toString().padLeft(2, '0');
    final time = at == null ? '' : '${two(at.toLocal().hour)}:${two(at.toLocal().minute)}';
    final titleStyle = theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w600, height: 1.28, fontSize: 16);
    return InkWell(
      key: ValueKey('story-item-${item.id}'),
      onTap: onTap,
      child: Container(
        padding: const EdgeInsets.symmetric(vertical: 12),
        decoration: BoxDecoration(border: Border(bottom: BorderSide(color: theme.dividerColor))),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            SizedBox(
              width: 96,
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    item.source,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: theme.textTheme.labelLarge?.copyWith(fontWeight: FontWeight.w800, color: theme.colorScheme.primary),
                  ),
                  if (time.isNotEmpty)
                    Text(
                      first ? '$time · ${s.firstReport}' : time,
                      style: theme.textTheme.labelSmall?.copyWith(color: muted),
                    ),
                  if (at != null && now != null)
                    Text(timeAgo(at, s, now: now), style: theme.textTheme.labelSmall?.copyWith(color: muted)),
                ],
              ),
            ),
            const SizedBox(width: 10),
            Expanded(child: Text.rich(_highlighted(item.title, highlight, titleStyle, theme), style: titleStyle)),
            Icon(Icons.chevron_right_rounded, color: muted),
          ],
        ),
      ),
    );
  }

  /// Başlıktaki çelişen sayıları işaretler (ör. "12 yaralı" ↔ "14 yaralı").
  static TextSpan _highlighted(String title, Set<String> values, TextStyle? style, ThemeData theme) {
    if (values.isEmpty) return TextSpan(text: title);
    final pattern = RegExp(r'\d+(?:[.,]\d+)?');
    final spans = <InlineSpan>[];
    var last = 0;
    for (final m in pattern.allMatches(title)) {
      final v = m.group(0)!.replaceAll(',', '.');
      if (!values.contains(v)) continue;
      spans.add(TextSpan(text: title.substring(last, m.start)));
      spans.add(
        TextSpan(
          text: m.group(0),
          style: TextStyle(
            backgroundColor: theme.brightness == Brightness.dark ? const Color(0xFF5B4A0A) : const Color(0xFFFDE68A),
            fontWeight: FontWeight.w800,
          ),
        ),
      );
      last = m.end;
    }
    spans.add(TextSpan(text: title.substring(last)));
    return TextSpan(children: spans);
  }
}

/// Haber detayında kısa kaynak karşılaştırması (ilk 3 yayıncı) + "Olay dosyasını aç".
class StoryPreview extends StatelessWidget {
  const StoryPreview({super.key, required this.article, this.repository});

  final ArticlesRecord article;
  final NewsRepository? repository;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final strong = article.storyItems.where((i) => !i.weak).toList();
    if (strong.length < 2) return const SizedBox.shrink();
    final values = {for (final v in article.storyConflict.values) ...v};
    return Container(
      key: const ValueKey('detail-story-preview'),
      padding: const EdgeInsets.fromLTRB(16, 14, 16, 6),
      decoration: BoxDecoration(
        color: AppTheme.card(context),
        borderRadius: BorderRadius.circular(18),
        border: Border.all(color: theme.dividerColor),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text(
            s.upper(s.sourceComparison(strong.length)),
            style: theme.textTheme.labelMedium?.copyWith(
              color: theme.colorScheme.primary,
              fontWeight: FontWeight.w800,
              letterSpacing: 1.0,
            ),
          ),
          if (article.storyConflict.isNotEmpty) ...[
            const SizedBox(height: 10),
            ConflictNote(conflict: article.storyConflict),
          ],
          for (final (i, item) in strong.take(3).indexed)
            StoryItemRow(
              item: item,
              first: i == 0,
              highlight: values,
              onTap: () => StoryPage(article: article, repository: repository)._open(context, item),
            ),
          TextButton.icon(
            key: const ValueKey('open-story'),
            onPressed: () => Navigator.of(context).push(StoryPage.route(article, repository: repository)),
            icon: const Icon(Icons.layers_outlined),
            label: Text(s.openStoryFile(strong.length)),
          ),
        ],
      ),
    );
  }
}
