import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:url_launcher/url_launcher.dart';

import '../backend/news_repository.dart';
import '../backend/schema/articles_record.dart';
import '../backend/schema/categories_record.dart';
import '../backend/schema/extra_records.dart';
import '../l10n/app_strings.dart';
import '../services/library_store.dart';
import '../services/speech.dart';
import '../theme.dart';
import '../widgets/listen_button.dart';
import '../widgets/verified_card.dart';
import '../utils/storage.dart';
import '../utils/time_ago.dart';
import '../widgets/article_actions.dart';
import '../widgets/responsive.dart';
import 'article_webview_page.dart';
import 'story_page.dart';

/// Uygulama içi haber detayı (uygulamanın kendi içeriği; ilk dokunuşta web sayfası açılmaz):
/// kategori + başlık (görsel sağda, kaynak adıyla), kaynak ve saat, **Editör özeti** (yapay zekâ editörünün kendi
/// cümleleriyle: özet, öne çıkanlar, neden önemli), "Bu haberi kimler verdi?" / kaynak karşılaştırması, aynı konudaki
/// diğer haberler. "Haberin tamamını oku" yayıncının sayfasını uygulama içinde açar (iPhone: Safari görünümü).
///
/// Telif: yayıncı metni kopyalanmaz. Editör özeti yoksa yalnızca yayıncının RSS'teki kısa açıklaması, kaynağıyla
/// birlikte alıntı olarak (en fazla ~280 karakter) gösterilir.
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

  @override
  void dispose() {
    // Sayfadan çıkınca bu haberin okunması durur
    if (Speech.instance.speakingId.value == 'article-${_a.id}') Speech.instance.stop();
    super.dispose();
  }

  Future<void> _loadExtras() async {
    final repo = widget.repository;
    if (repo == null) return;
    // Bildirimden, editör seçiminden ya da cihaz kaydından açıldıysa (özet/görsel eksik olabilir) tam kaydı getir.
    // Cihaz kaydından açıldıysa da tam kayıt getirilir (editör özeti sunucuda sonradan yazılır)
    if (_a.reference == null) {
      try {
        final full = widget.pick != null
            ? await repo.fetchArticle(widget.pick!.id) ?? await repo.fetchArticleByUrl(_a.originalUrl)
            : (_a.id.isNotEmpty ? await repo.fetchArticle(_a.id) : null) ?? await repo.fetchArticleByUrl(_a.originalUrl);
        if (full != null && mounted) setState(() => _a = full);
      } catch (_) {}
    }
    try {
      final related = await repo.relatedArticles(_a);
      if (mounted) setState(() => _related = related);
    } catch (_) {} // arama dizini yoksa / çevrimdışıysa bölüm görünmez
  }

  Future<void> _openFull() => openPublisherPage(context, _a.originalUrl, sourceName: _a.sourceName, title: _a.title, article: _a);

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

    final kicker = <String>{
      if (a.isBreaking) s.breakingLabel,
      if (category != null) category.localizedName(s.isEnglish).toLocaleUpperCase(s),
    }.toList(); // "SON DAKİKA · SON DAKİKA" tekrarı olmasın

    return Scaffold(
      appBar: AppBar(
        title: Text(a.sourceName.isEmpty ? s.appName : a.sourceName, maxLines: 1, overflow: TextOverflow.ellipsis),
        actions: [
          ListenButton(
            id: 'article-${a.id}',
            compact: true,
            text: articleSpeechText(
              title: a.title,
              brief: a.brief?.text ?? '',
              points: a.brief?.points ?? const [],
              why: a.brief?.why ?? '',
              summary: a.summary,
              source: a.sourceName,
            ),
          ),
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
                    if (a.visual != null) ...[
                      StoryVisualImage(key: const ValueKey('detail-visual'), visual: a.visual!, creditInside: false),
                      const SizedBox(height: 16),
                    ],
                    Row(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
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
                                a.displayTitle,
                                style: theme.textTheme.headlineSmall?.copyWith(
                                  fontWeight: FontWeight.w800,
                                  height: 1.22,
                                  letterSpacing: -0.2,
                                ),
                              ),
                            ],
                          ),
                        ),
                        if (a.visual == null && a.imageUrl.isNotEmpty) ...[
                          const SizedBox(width: 14),
                          _Thumb(url: a.imageUrl, credit: a.sourceName),
                        ],
                      ],
                    ),
                    const SizedBox(height: 12),
                    _SourceLine(article: a, now: now),
                    if (a.verify != null) ...[
                      const SizedBox(height: 12),
                      Row(
                        children: [
                          VerifyBadge(score: a.verify!.score),
                          const SizedBox(width: 8),
                          Expanded(
                            child: Text(
                              s.verifyDetail(a.verify!.groups, a.verify!.agencies),
                              style: theme.textTheme.bodySmall?.copyWith(color: muted),
                            ),
                          ),
                        ],
                      ),
                    ],
                    if (widget.pick != null) ...[const SizedBox(height: 16), _EditorScore(pick: widget.pick!)],
                    const SizedBox(height: 16),
                    const Divider(height: 1),
                    const SizedBox(height: 16),
                    if (a.brief != null)
                      BriefCard(brief: a.brief!)
                    else if (a.summary.isNotEmpty)
                      _PublisherExcerpt(text: a.summary, source: a.sourceName)
                    else
                      Text(
                        s.noSummary,
                        key: const ValueKey('detail-summary'),
                        style: theme.textTheme.bodyLarge?.copyWith(height: 1.55, color: muted),
                      ),
                    const SizedBox(height: 20),
                    _ReadFullButton(source: a.sourceName, onTap: _openFull),
                    const SizedBox(height: 28),
                    if (a.verify != null && a.storyItems.where((i) => !i.weak).isNotEmpty)
                      SourcesList(article: a, repository: widget.repository)
                    else if (a.storyItems.where((i) => !i.weak).length >= 2)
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
                    Text(a.verify != null ? s.contentNoticeVerified : s.contentNotice, style: theme.textTheme.bodySmall?.copyWith(color: muted)),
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

/// Başlığın sağındaki küçük görsel; altında kaynak adı (görselin sahibi).
class _Thumb extends StatelessWidget {
  const _Thumb({required this.url, required this.credit});

  final String url;
  final String credit;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final w = MediaQuery.sizeOf(context).width >= 600 ? 150.0 : 112.0;
    return SizedBox(
      width: w,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          ClipRRect(
            key: const ValueKey('detail-thumb'),
            borderRadius: BorderRadius.circular(12),
            child: AspectRatio(
              aspectRatio: 1,
              child: CachedNetworkImage(
                cacheManager: AppStorage.images,
                imageUrl: url,
                fit: BoxFit.cover,
                memCacheWidth: (w * 3).toInt(),
                fadeInDuration: const Duration(milliseconds: 120),
                placeholder: (_, _) => ColoredBox(color: theme.colorScheme.surfaceContainerHighest),
                errorWidget: (_, _, _) => ColoredBox(color: theme.colorScheme.surfaceContainerHighest),
              ),
            ),
          ),
          if (credit.isNotEmpty)
            Padding(
              padding: const EdgeInsets.only(top: 4),
              child: Text(
                s.imageCredit(credit),
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                textAlign: TextAlign.end,
                style: theme.textTheme.labelSmall?.copyWith(color: theme.colorScheme.onSurfaceVariant, fontSize: 10),
              ),
            ),
        ],
      ),
    );
  }
}

/// Editör özeti kutusu: kendi cümleleriyle özet, öne çıkanlar, neden önemli; derlendiği yayıncı sayısı.
class BriefCard extends StatelessWidget {
  const BriefCard({super.key, required this.brief});

  final ArticleBrief brief;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final muted = scheme.onSurfaceVariant;
    return Column(
      key: const ValueKey('detail-brief'),
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Row(
          children: [
            Icon(Icons.auto_awesome_rounded, size: 18, color: scheme.primary),
            const SizedBox(width: 6),
            Text(
              s.upper(s.editorBrief),
              style: theme.textTheme.labelMedium?.copyWith(color: scheme.primary, fontWeight: FontWeight.w800, letterSpacing: 1.0),
            ),
          ],
        ),
        const SizedBox(height: 10),
        Text(brief.text, key: const ValueKey('detail-summary'), style: theme.textTheme.bodyLarge?.copyWith(height: 1.55, fontSize: 17)),
        if (brief.points.isNotEmpty) ...[
          const SizedBox(height: 16),
          Text(s.keyPoints, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w800)),
          const SizedBox(height: 6),
          for (final p in brief.points)
            Padding(
              padding: const EdgeInsets.only(bottom: 6),
              child: Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Padding(
                    padding: const EdgeInsets.only(top: 8, right: 10),
                    child: Container(width: 6, height: 6, decoration: BoxDecoration(color: scheme.primary, shape: BoxShape.circle)),
                  ),
                  Expanded(child: Text(p, style: theme.textTheme.bodyMedium?.copyWith(height: 1.45))),
                ],
              ),
            ),
        ],
        if (brief.why.isNotEmpty) ...[
          const SizedBox(height: 12),
          Container(
            key: const ValueKey('detail-why'),
            padding: const EdgeInsets.fromLTRB(14, 12, 14, 12),
            decoration: BoxDecoration(
              color: scheme.primaryContainer.withValues(alpha: 0.45),
              borderRadius: BorderRadius.circular(12),
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(s.whyItMatters, style: theme.textTheme.labelLarge?.copyWith(fontWeight: FontWeight.w800, color: scheme.primary)),
                const SizedBox(height: 4),
                Text(brief.why, style: theme.textTheme.bodyMedium?.copyWith(height: 1.45)),
              ],
            ),
          ),
        ],
        const SizedBox(height: 12),
        Text(
          [s.briefCompiled(brief.sourceCount), if (brief.sources.isNotEmpty) brief.sources.take(5).join(', ')].join('\n'),
          style: theme.textTheme.bodySmall?.copyWith(color: muted, height: 1.4),
        ),
      ],
    );
  }
}

/// Editör özeti yoksa: yayıncının RSS'teki kısa açıklaması, kaynağıyla alıntı olarak (kısaltılmış).
class _PublisherExcerpt extends StatelessWidget {
  const _PublisherExcerpt({required this.text, required this.source});

  final String text;
  final String source;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final t = text.length <= 280 ? text : '${text.substring(0, 279).trimRight()}…';
    return Container(
      key: const ValueKey('detail-excerpt'),
      padding: const EdgeInsets.fromLTRB(14, 4, 4, 4),
      decoration: BoxDecoration(border: Border(left: BorderSide(color: scheme.outlineVariant, width: 3))),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(s.publisherExcerpt, style: theme.textTheme.labelMedium?.copyWith(color: scheme.onSurfaceVariant, fontWeight: FontWeight.w700)),
          const SizedBox(height: 6),
          Text('“$t”', key: const ValueKey('detail-summary'), style: theme.textTheme.bodyLarge?.copyWith(height: 1.55, fontStyle: FontStyle.italic)),
          if (source.isNotEmpty) ...[
            const SizedBox(height: 6),
            Text('— $source', style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
          ],
        ],
      ),
    );
  }
}

/// "Haberin tamamını oku": yayıncının sayfası uygulama içinde (iPhone: Safari görünümü).
class _ReadFullButton extends StatelessWidget {
  const _ReadFullButton({required this.source, required this.onTap});

  final String source;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    return OutlinedButton(
      key: const ValueKey('detail-read-full'),
      style: OutlinedButton.styleFrom(
        minimumSize: const Size.fromHeight(56),
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
      ),
      onPressed: onTap,
      child: Row(
        children: [
          const Icon(Icons.article_outlined),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(s.readFullStory, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
                Text(s.readFullStoryAt(source), style: theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.onSurfaceVariant)),
              ],
            ),
          ),
          const Icon(Icons.chevron_right_rounded),
        ],
      ),
    );
  }
}

/// Yayıncının sayfasını uygulama içinde açar: iPhone/iPad'de Apple'ın Safari görünümü (SFSafariViewController),
/// Android'de uygulama içi tarayıcı ekranı. Safari görünümü açılamazsa uygulama içi ekrana düşer.
Future<void> openPublisherPage(BuildContext context, String url, {String sourceName = '', String title = '', ArticlesRecord? article}) async {
  final uri = Uri.tryParse(url);
  if (uri == null || !uri.hasScheme) return;
  if (article != null) LibraryStore.instance.markRead(article);
  if (!kIsWeb && defaultTargetPlatform == TargetPlatform.iOS) {
    try {
      if (await launchUrl(uri, mode: LaunchMode.inAppBrowserView)) return;
    } catch (_) {}
  }
  if (!context.mounted) return;
  await Navigator.of(context).push(ArticleWebViewPage.route(url: url, sourceName: sourceName, articleTitle: title, article: article));
}

/// "Kaynaklar": olayı veren her yayıncının kendi başlığı ve saati; dokununca haberin tamamı yayıncının sayfasında,
/// uygulama içinde açılır (iPhone: Safari görünümü, Android: uygulama içi tarayıcı). Rakam farkları uyarı olarak üstte.
class SourcesList extends StatelessWidget {
  const SourcesList({super.key, required this.article, this.repository});

  final ArticlesRecord article;
  final NewsRepository? repository;

  Future<void> _open(BuildContext context, StoryItem item) async {
    var url = item.id == article.id ? article.originalUrl : '';
    if (url.isEmpty) {
      try {
        url = (await repository?.fetchArticle(item.id))?.originalUrl ?? '';
      } catch (_) {}
    }
    if (url.isEmpty || !context.mounted) return;
    await openPublisherPage(context, url, sourceName: item.source, title: item.title);
  }

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final muted = theme.colorScheme.onSurfaceVariant;
    final items = article.storyItems.where((i) => !i.weak).toList();
    String hm(DateTime? t) => t == null ? '' : '${t.toLocal().hour.toString().padLeft(2, '0')}:${t.toLocal().minute.toString().padLeft(2, '0')}';
    return Container(
      key: const ValueKey('detail-sources'),
      padding: const EdgeInsets.fromLTRB(16, 14, 8, 6),
      decoration: BoxDecoration(
        color: AppTheme.card(context),
        borderRadius: BorderRadius.circular(18),
        border: Border.all(color: theme.dividerColor),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text(
            '${s.upper(s.sourcesSection)} · ${items.length}',
            style: theme.textTheme.labelMedium?.copyWith(color: theme.colorScheme.primary, fontWeight: FontWeight.w800, letterSpacing: 1),
          ),
          const SizedBox(height: 2),
          Text(s.sourcesSectionDesc, style: theme.textTheme.bodySmall?.copyWith(color: muted)),
          if (article.storyConflict.isNotEmpty) ...[
            const SizedBox(height: 10),
            Padding(padding: const EdgeInsets.only(right: 8), child: ConflictNote(conflict: article.storyConflict)),
          ],
          const SizedBox(height: 4),
          for (final it in items)
            InkWell(
              key: ValueKey('source-${it.id}'),
              onTap: () => _open(context, it),
              child: Padding(
                padding: const EdgeInsets.symmetric(vertical: 10),
                child: Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            [it.source, hm(it.at)].where((e) => e.isNotEmpty).join(' · '),
                            style: theme.textTheme.labelLarge?.copyWith(fontWeight: FontWeight.w800, color: theme.colorScheme.primary),
                          ),
                          const SizedBox(height: 2),
                          Text(it.title, style: theme.textTheme.bodyMedium?.copyWith(height: 1.35)),
                        ],
                      ),
                    ),
                    Padding(padding: const EdgeInsets.only(left: 6, top: 2), child: Icon(Icons.open_in_new_rounded, size: 18, color: muted)),
                  ],
                ),
              ),
            ),
        ],
      ),
    );
  }
}

extension on String {
  /// Türkçe büyük harf (i → İ) — dil İngilizceyse normal büyük harf.
  String toLocaleUpperCase(S s) => s.isEnglish ? toUpperCase() : replaceAll('i', 'İ').toUpperCase();
}
