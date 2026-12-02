import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/material.dart';

import '../backend/news_repository.dart';
import '../backend/schema/articles_record.dart';
import '../backend/schema/categories_record.dart';
import '../backend/schema/extra_records.dart';
import '../l10n/app_strings.dart';
import '../services/library_store.dart';
import '../utils/storage.dart';
import '../utils/time_ago.dart';
import '../widgets/article_actions.dart';
import '../widgets/responsive.dart';
import 'article_webview_page.dart';
import 'story_page.dart';

/// Uygulama içi haber detayı: kapak görseli, kategori, başlık, kaynak ve saat, yayıncının özeti,
/// "Bu haberi kimler verdi?" (aynı olayı veren yayıncılar), aynı konudaki diğer haberler,
/// Kaydet / Paylaş / Kaynağı gizle ve en altta "Haberin tamamını yayıncıda oku" (uygulama içi tarayıcı).
///
/// Haber metni kopyalanmaz: yalnızca başlık + RSS özeti gösterilir, tamamı yayıncının sitesinde açılır.
class ArticleDetailPage extends StatefulWidget {
  const ArticleDetailPage({super.key, required this.article, this.repository, this.pick, this.now});

  final ArticlesRecord article;

  /// Yapay zekâ editörünün seçiminden açıldıysa puanları ("Editör değerlendirmesi" kutusu).
  final EditorPick? pick;

  /// Verilirse eksik bilgiler (bildirimden açılan haberin özeti) ve benzer haberler sunucudan okunur.
  final NewsRepository? repository;

  /// Testler için sabit saat.
  final DateTime? now;

  static Route<void> route(ArticlesRecord article, {NewsRepository? repository, EditorPick? pick}) =>
      MaterialPageRoute<void>(
        builder: (_) => ArticleDetailPage(article: article, repository: repository, pick: pick),
      );

  @override
  State<ArticleDetailPage> createState() => _ArticleDetailPageState();
}

class _ArticleDetailPageState extends State<ArticleDetailPage> {
  /// Oturum boyunca hatırlanan yazı boyutu çarpanı.
  static double _textScale = 1.0;
  static const _scales = [1.0, 1.15, 1.3];

  late ArticlesRecord _a = widget.article;
  List<ArticlesRecord> _related = const [];

  @override
  void initState() {
    super.initState();
    _loadExtras();
  }

  Future<void> _loadExtras() async {
    final repo = widget.repository;
    if (repo == null) return;
    // Bildirimden, editör seçiminden ya da cihaz kaydından açıldıysa (özet/görsel eksik olabilir) tam kaydı getir.
    if (_a.reference == null && _a.summary.isEmpty) {
      try {
        final full = widget.pick != null
            ? await repo.fetchArticle(widget.pick!.id) ?? await repo.fetchArticleByUrl(_a.originalUrl)
            : await repo.fetchArticleByUrl(_a.originalUrl);
        if (full != null && mounted) setState(() => _a = full);
      } catch (_) {}
    }
    try {
      final related = await repo.relatedArticles(_a);
      if (mounted) setState(() => _related = related);
    } catch (_) {} // arama dizini yoksa / çevrimdışıysa bölüm görünmez
  }

  Future<void> _openFull() => Navigator.of(
    context,
  ).push(ArticleWebViewPage.route(url: _a.originalUrl, sourceName: _a.sourceName, articleTitle: _a.title, article: _a));

  void _cycleTextSize() {
    final i = _scales.indexOf(_textScale);
    setState(() => _textScale = _scales[(i + 1) % _scales.length]);
  }

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final muted = scheme.onSurfaceVariant;
    final a = _a;
    final category = CategoriesRecord.known[a.categoryId?.id];
    final now = widget.now ?? DateTime.now();

    final kicker = [
      if (a.isBreaking) s.breakingLabel,
      if (category != null) category.localizedName(s.isEnglish).toLocaleUpperCase(s),
    ];

    return Scaffold(
      appBar: AppBar(
        title: Text(a.sourceName.isEmpty ? s.appName : a.sourceName, maxLines: 1, overflow: TextOverflow.ellipsis),
        actions: [
          IconButton(
            key: const ValueKey('detail-text-size'),
            icon: const Icon(Icons.format_size_rounded),
            tooltip: s.textSize,
            onPressed: _cycleTextSize,
          ),
          ListenableBuilder(
            listenable: LibraryStore.instance,
            builder: (context, _) {
              final saved = LibraryStore.instance.isSaved(a);
              return IconButton(
                key: const ValueKey('detail-save'),
                icon: Icon(saved ? Icons.bookmark_rounded : Icons.bookmark_border_rounded),
                tooltip: saved ? s.unsave : s.save,
                onPressed: () => toggleSavedWithFeedback(context, a),
              );
            },
          ),
          ListenableBuilder(
            listenable: LibraryStore.instance,
            builder: (context, _) {
              final fav = LibraryStore.instance.isFavorite(a);
              return IconButton(
                key: const ValueKey('detail-favorite'),
                icon: Icon(fav ? Icons.star_rounded : Icons.star_border_rounded),
                tooltip: fav ? s.removeFavorite : s.addFavorite,
                onPressed: () => toggleFavoriteWithFeedback(context, a),
              );
            },
          ),
          Builder(
            builder: (context) => IconButton(
              icon: const Icon(Icons.ios_share_rounded),
              tooltip: s.share,
              onPressed: () => shareArticle(context, a),
            ),
          ),
          IconButton(
            icon: const Icon(Icons.more_vert_rounded),
            tooltip: s.moreOptions,
            onPressed: () => showArticleOptions(context, a),
          ),
        ],
      ),
      body: MediaQuery(
        data: MediaQuery.of(context)
            .copyWith(textScaler: TextScaler.linear(MediaQuery.textScalerOf(context).scale(1) * _textScale)),
        child: ListView(
          key: const ValueKey('article-detail'),
          padding: EdgeInsets.only(bottom: 24 + MediaQuery.paddingOf(context).bottom),
          children: [
            ReadableWidth(
              maxWidth: 720,
              child: Padding(
                padding: const EdgeInsets.fromLTRB(20, 8, 20, 0),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    if (a.imageUrl.isNotEmpty) ...[
                      ClipRRect(
                        borderRadius: BorderRadius.circular(16),
                        child: AspectRatio(
                          aspectRatio: 16 / 9,
                          child: CachedNetworkImage(
                            cacheManager: AppStorage.images,
                            imageUrl: a.imageUrl,
                            fit: BoxFit.cover,
                            fadeInDuration: const Duration(milliseconds: 120),
                            placeholder: (_, _) => ColoredBox(color: scheme.surfaceContainerHighest),
                            errorWidget: (_, _, _) => ColoredBox(color: scheme.surfaceContainerHighest),
                          ),
                        ),
                      ),
                      const SizedBox(height: 16),
                    ],
                    if (kicker.isNotEmpty) ...[
                      Text(
                        kicker.join('  ·  '),
                        style: theme.textTheme.labelMedium?.copyWith(
                          color: a.isBreaking ? const Color(0xFFD62828) : scheme.primary,
                          fontWeight: FontWeight.w800,
                          letterSpacing: 0.8,
                        ),
                      ),
                      const SizedBox(height: 8),
                    ],
                    Text(
                      a.title,
                      style: theme.textTheme.headlineSmall?.copyWith(
                        fontWeight: FontWeight.w800,
                        height: 1.22,
                        letterSpacing: -0.2,
                      ),
                    ),
                    const SizedBox(height: 12),
                    _SourceLine(article: a, now: now),
                    if (widget.pick != null) ...[const SizedBox(height: 16), _EditorScore(pick: widget.pick!)],
                    const SizedBox(height: 16),
                    const Divider(height: 1),
                    const SizedBox(height: 16),
                    Text(
                      a.summary.isNotEmpty ? a.summary : s.noSummary,
                      key: const ValueKey('detail-summary'),
                      style: theme.textTheme.bodyLarge?.copyWith(
                        height: 1.55,
                        color: a.summary.isNotEmpty ? null : muted,
                      ),
                    ),
                    const SizedBox(height: 24),
                    FilledButton.icon(
                      key: const ValueKey('detail-read-full'),
                      style: FilledButton.styleFrom(
                        minimumSize: const Size.fromHeight(52),
                        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
                      ),
                      icon: const Icon(Icons.open_in_new_rounded),
                      label: Text(s.readFullAt(a.sourceName), textAlign: TextAlign.center),
                      onPressed: _openFull,
                    ),
                    const SizedBox(height: 28),
                    if (a.storyItems.where((i) => !i.weak).length >= 2)
                      StoryPreview(article: a, repository: widget.repository)
                    else
                      _WhoReported(article: a),
                    if (_related.isNotEmpty) ...[
                      const SizedBox(height: 28),
                      Text(s.relatedNews, style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
                      const SizedBox(height: 4),
                      for (final r in _related)
                        ListTile(
                          contentPadding: EdgeInsets.zero,
                          title: Text(
                            r.title,
                            maxLines: 2,
                            overflow: TextOverflow.ellipsis,
                            style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700),
                          ),
                          subtitle: Text(
                            [r.sourceName, timeAgo(r.publishedAt, s, now: now)].where((e) => e.isNotEmpty).join(' · '),
                          ),
                          trailing: const Icon(Icons.chevron_right_rounded),
                          onTap: () =>
                              Navigator.of(context)
                                  .pushReplacement(ArticleDetailPage.route(r, repository: widget.repository)),
                        ),
                    ],
                    const SizedBox(height: 24),
                    Text(s.contentNotice, style: theme.textTheme.bodySmall?.copyWith(color: muted)),
                  ],
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

/// Kaynak logosu + adı, yayın saati (tam tarih ve göreli).
class _SourceLine extends StatelessWidget {
  const _SourceLine({required this.article, required this.now});

  final ArticlesRecord article;
  final DateTime now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final muted = theme.colorScheme.onSurfaceVariant;
    final date = article.publishedAt?.toLocal();
    String two(int v) => v.toString().padLeft(2, '0');
    final when = date == null
        ? ''
        : '${two(date.day)}.${two(date.month)}.${date.year} ${two(date.hour)}:${two(date.minute)} · ${timeAgo(date, s, now: now)}';
    return Row(
      children: [
        CircleAvatar(
          radius: 16,
          backgroundColor: theme.colorScheme.surfaceContainerHighest,
          child: article.sourceLogoUrl.isEmpty
              ? Icon(Icons.newspaper_rounded, size: 18, color: muted)
              : ClipOval(
                  child: CachedNetworkImage(
                    cacheManager: AppStorage.images,
                    imageUrl: article.sourceLogoUrl,
                    width: 32,
                    height: 32,
                    memCacheWidth: 96,
                    fit: BoxFit.cover,
                    errorWidget: (_, _, _) => Icon(Icons.newspaper_rounded, size: 18, color: muted),
                  ),
                ),
        ),
        const SizedBox(width: 10),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              if (article.sourceName.isNotEmpty)
                Text(article.sourceName, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
              if (when.isNotEmpty) Text(s.publishedOn(when), style: theme.textTheme.bodySmall?.copyWith(color: muted)),
            ],
          ),
        ),
      ],
    );
  }
}

/// Yapay zekâ editörünün puanları: önem, doğruluk (kaynaklar arası teyit), yayıncı sayısı.
class _EditorScore extends StatelessWidget {
  const _EditorScore({required this.pick});

  final EditorPick pick;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    Widget meter(String label, int v) => Expanded(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text('$label  $v/100', style: theme.textTheme.labelMedium?.copyWith(fontWeight: FontWeight.w700)),
          const SizedBox(height: 4),
          ClipRRect(
            borderRadius: BorderRadius.circular(4),
            child: LinearProgressIndicator(value: v.clamp(0, 100) / 100, minHeight: 6),
          ),
        ],
      ),
    );
    return Container(
      key: const ValueKey('detail-editor-score'),
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        border: Border.all(color: scheme.primary.withValues(alpha: 0.35)),
        borderRadius: BorderRadius.circular(14),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Icon(Icons.auto_awesome_rounded, size: 18, color: scheme.primary),
              const SizedBox(width: 6),
              Expanded(
                child: Text(
                  s.editorAssessment,
                  style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800),
                ),
              ),
              if (pick.sources > 0) Text(s.inSources(pick.sources), style: theme.textTheme.labelMedium),
            ],
          ),
          const SizedBox(height: 10),
          Row(
            children: [meter(s.importance, pick.onem), const SizedBox(width: 16), meter(s.reliability, pick.dogruluk)],
          ),
          const SizedBox(height: 8),
          Text(s.editorAssessmentHint, style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
        ],
      ),
    );
  }
}

/// "Bu haberi kimler verdi?": aynı olayı veren yayıncılar (sunucu 2+ kaynakta yazar).
class _WhoReported extends StatelessWidget {
  const _WhoReported({required this.article});

  final ArticlesRecord article;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final sources = article.alsoBy;
    return Container(
      key: const ValueKey('detail-who-reported'),
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: scheme.surfaceContainerHighest.withValues(alpha: 0.5),
        borderRadius: BorderRadius.circular(16),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Icon(Icons.fact_check_outlined, size: 20, color: scheme.primary),
              const SizedBox(width: 8),
              Expanded(
                child: Text(s.whoReported, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800)),
              ),
              if (sources.length >= 2)
                Container(
                  padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
                  decoration: BoxDecoration(color: scheme.primaryContainer, borderRadius: BorderRadius.circular(10)),
                  child: Text(
                    s.inSources(sources.length),
                    style: theme.textTheme.labelSmall?.copyWith(
                      color: scheme.onPrimaryContainer,
                      fontWeight: FontWeight.w700,
                    ),
                  ),
                ),
            ],
          ),
          const SizedBox(height: 8),
          if (sources.length >= 2) ...[
            Text(s.whoReportedDesc(sources.length), style: theme.textTheme.bodySmall),
            const SizedBox(height: 10),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [for (final src in sources) Chip(label: Text(src), visualDensity: VisualDensity.compact)],
            ),
          ] else
            Text(s.singleSource, style: theme.textTheme.bodySmall),
        ],
      ),
    );
  }
}

extension on String {
  /// Türkçe büyük harf (i → İ) — dil İngilizceyse normal büyük harf.
  String toLocaleUpperCase(S s) => s.isEnglish ? toUpperCase() : replaceAll('i', 'İ').toUpperCase();
}
