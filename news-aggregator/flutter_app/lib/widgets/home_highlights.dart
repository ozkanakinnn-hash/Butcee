import 'package:flutter/material.dart';

import '../backend/news_repository.dart';
import '../backend/schema/articles_record.dart';
import '../backend/schema/categories_record.dart';
import '../backend/schema/extra_records.dart';
import '../l10n/app_strings.dart';
import '../pages/article_detail_page.dart';
import '../pages/briefing_page.dart';
import '../pages/library_page.dart';
import '../pages/quakes_page.dart';
import 'info_strip.dart';
import 'responsive.dart';

/// "Tümü" sekmesinin en üstü — uygulamanın kendi özellikleri öne çıkar:
/// büyük "5 dakikada gündem" kartı, yapay zekâ editörünün seçimi (ilgi alanlarına göre),
/// kısayollar (depremler, piyasalar, kitaplık) + hava.
class HomeHighlights extends StatelessWidget {
  const HomeHighlights({
    super.key,
    required this.showBriefing,
    required this.showWeather,
    required this.onOpenMarkets,
    required this.repository,
    required this.interests,
    this.now,
  });

  final NewsRepository repository;
  final List<String> interests;

  final bool showBriefing;
  final bool showWeather;

  /// Piyasa + hava paneli (ana ekrandaki yan çekmece).
  final VoidCallback onOpenMarkets;

  final DateTime? now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final evening = isEveningSlot(now ?? DateTime.now());
    final tiles = <Widget>[
      ShortcutTile(
        key: const ValueKey('tile-quakes'),
        icon: Icons.crisis_alert_outlined,
        title: s.recentQuakes,
        subtitle: s.quakesTileDesc,
        onTap: () => Navigator.of(context).push(QuakesPage.route()),
      ),
      ShortcutTile(
        key: const ValueKey('tile-markets'),
        icon: Icons.currency_exchange_rounded,
        title: s.markets,
        subtitle: s.marketsTileDesc,
        onTap: onOpenMarkets,
      ),
      ShortcutTile(
        key: const ValueKey('tile-library'),
        icon: Icons.bookmarks_outlined,
        title: s.myLibrary,
        subtitle: s.libraryTileDesc,
        onTap: () => Navigator.of(context).push(MaterialPageRoute<void>(builder: (_) => const SavedPage())),
      ),
    ];

    return LayoutBuilder(
      builder: (context, c) {
        final wide = Breakpoints.twoColumns(c.maxWidth);
        return Padding(
          padding: const EdgeInsets.fromLTRB(16, 8, 16, 4),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              if (showBriefing && wide)
                // iPad: bülten kartı solda, kısayollar sağda 2×2.
                IntrinsicHeight(
                  child: Row(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      Expanded(child: BriefingCard(evening: evening)),
                      const SizedBox(width: 12),
                      Expanded(child: _grid(tiles)),
                    ],
                  ),
                )
              else ...[
                if (showBriefing) ...[BriefingCard(evening: evening), const SizedBox(height: 10)],
                wide
                    ? _grid(tiles)
                    : SizedBox(
                        height: 76,
                        child: ListView.separated(
                          scrollDirection: Axis.horizontal,
                          itemCount: tiles.length,
                          separatorBuilder: (_, _) => const SizedBox(width: 10),
                          itemBuilder: (_, i) => SizedBox(width: 172, child: tiles[i]),
                        ),
                      ),
              ],
              EditorPicksSection(repository: repository, interests: interests, max: wide ? 5 : 3),
              if (showWeather)
                const Align(
                  alignment: Alignment.centerLeft,
                  child: Padding(padding: EdgeInsets.only(top: 8), child: WeatherChip()),
                ),
            ],
          ),
        );
      },
    );
  }

  Widget _grid(List<Widget> tiles) => Column(
    mainAxisAlignment: MainAxisAlignment.spaceBetween,
    children: [
      for (var i = 0; i < tiles.length; i++) ...[
        if (i > 0) const SizedBox(height: 8),
        SizedBox(height: 64, child: tiles[i]),
      ],
    ],
  );
}

class BriefingCard extends StatelessWidget {
  const BriefingCard({super.key, required this.evening});

  final bool evening;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final dark = theme.brightness == Brightness.dark;
    // Koyu temada da lacivert kart + beyaz yazı (marka rengi)
    final fg = dark ? Colors.white : scheme.onPrimary;
    return Material(
      key: const ValueKey('highlight-briefing'),
      color: dark ? const Color(0xFF16345F) : scheme.primary,
      borderRadius: BorderRadius.circular(18),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: () => Navigator.of(context).push(BriefingPage.route()),
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Row(
            children: [
              Icon(evening ? Icons.nights_stay_rounded : Icons.wb_twilight_rounded, color: fg, size: 34),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text(
                      evening ? s.briefingCardTitleEvening : s.briefingCardTitleMorning,
                      style: theme.textTheme.titleMedium?.copyWith(color: fg, fontWeight: FontWeight.w800),
                    ),
                    const SizedBox(height: 4),
                    Text(
                      s.briefingCardDesc,
                      style: theme.textTheme.bodySmall?.copyWith(color: fg.withValues(alpha: 0.85), height: 1.3),
                    ),
                  ],
                ),
              ),
              Icon(Icons.chevron_right_rounded, color: fg),
            ],
          ),
        ),
      ),
    );
  }
}

class ShortcutTile extends StatelessWidget {
  const ShortcutTile({super.key, required this.icon, required this.title, required this.subtitle, required this.onTap});

  final IconData icon;
  final String title;
  final String subtitle;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Material(
      color: scheme.surfaceContainerHighest.withValues(alpha: 0.6),
      borderRadius: BorderRadius.circular(16),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
          child: Row(
            children: [
              Icon(icon, color: scheme.primary, size: 26),
              const SizedBox(width: 10),
              Expanded(
                child: Column(
                  mainAxisAlignment: MainAxisAlignment.center,
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      title,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800),
                    ),
                    Text(
                      subtitle,
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                      style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant, height: 1.2),
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// "Editörün seçimi": sunucudaki yapay zekâ editörünün önem/doğruluk puanıyla seçtiği haberler.
/// Kullanıcının ilgi alanlarına uyanlar önce ve "Senin için" etiketiyle. Seçim yoksa görünmez.
class EditorPicksSection extends StatefulWidget {
  const EditorPicksSection({super.key, required this.repository, required this.interests, this.max = 5});

  final NewsRepository repository;
  final List<String> interests;
  final int max;

  @override
  State<EditorPicksSection> createState() => _EditorPicksSectionState();
}

class _EditorPicksSectionState extends State<EditorPicksSection> {
  late final Stream<List<EditorPick>> _stream = widget.repository.watchEditorPicks().handleError((Object _) {});

  void _open(EditorPick p) => Navigator.of(context).push(
    ArticleDetailPage.route(
      ArticlesRecord.local(id: p.id, title: p.title, originalUrl: p.url, sourceName: p.source),
      repository: widget.repository,
      pick: p,
    ),
  );

  @override
  Widget build(BuildContext context) => StreamBuilder<List<EditorPick>>(
    stream: _stream,
    builder: (context, snap) {
      final picks = EditorPick.forInterests(snap.data ?? const [], widget.interests, max: widget.max);
      if (picks.isEmpty) return const SizedBox.shrink();
      final s = S.of(context);
      final theme = Theme.of(context);
      final scheme = theme.colorScheme;
      return Padding(
        key: const ValueKey('editor-picks'),
        padding: const EdgeInsets.only(top: 14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Row(
              children: [
                Icon(Icons.auto_awesome_rounded, size: 18, color: scheme.primary),
                const SizedBox(width: 6),
                Text(
                  s.upper(s.editorPicksTitle),
                  style: theme.textTheme.labelLarge?.copyWith(
                    fontWeight: FontWeight.w900,
                    letterSpacing: 1.0,
                    color: scheme.primary,
                  ),
                ),
              ],
            ),
            const SizedBox(height: 2),
            Text(s.editorPicksDesc, style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
            const SizedBox(height: 6),
            for (var i = 0; i < picks.length; i++)
              _PickRow(
                rank: i + 1,
                pick: picks[i],
                mine: widget.interests.contains(picks[i].categoryId),
                onTap: () => _open(picks[i]),
              ),
          ],
        ),
      );
    },
  );
}

class _PickRow extends StatelessWidget {
  const _PickRow({required this.rank, required this.pick, required this.mine, required this.onTap});

  final int rank;
  final EditorPick pick;
  final bool mine;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final muted = scheme.onSurfaceVariant;
    final cat = CategoriesRecord.known[pick.categoryId]?.localizedName(s.isEnglish) ?? '';
    final meta = [
      if (pick.source.isNotEmpty) pick.source,
      if (pick.sources >= 2) s.inSources(pick.sources),
      '${s.importance} ${pick.onem}',
    ].join(' · ');
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(10),
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: 10),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            SizedBox(
              width: 30,
              child: Text(
                '$rank',
                style: theme.textTheme.headlineSmall?.copyWith(
                  fontWeight: FontWeight.w900,
                  color: scheme.primary.withValues(alpha: 0.55),
                  height: 1.0,
                ),
              ),
            ),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  if (mine && cat.isNotEmpty)
                    Padding(
                      padding: const EdgeInsets.only(bottom: 3),
                      child: Text(
                        s.upper('${s.forYou} · $cat'),
                        style: theme.textTheme.labelSmall?.copyWith(
                          color: scheme.primary,
                          fontWeight: FontWeight.w800,
                          letterSpacing: 0.6,
                        ),
                      ),
                    ),
                  Text(
                    pick.title,
                    maxLines: 3,
                    overflow: TextOverflow.ellipsis,
                    style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700, height: 1.28),
                  ),
                  const SizedBox(height: 3),
                  Text(meta, style: theme.textTheme.bodySmall?.copyWith(color: muted)),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}
