import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:url_launcher/url_launcher.dart';

import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/schema/articles_record.dart';
import '../backend/schema/categories_record.dart';
import '../backend/schema/extra_records.dart';
import '../l10n/app_strings.dart';
import '../services/analytics.dart';
import '../services/library_store.dart';
import '../services/speech.dart';
import '../theme.dart';
import '../widgets/listen_button.dart';
import '../widgets/news_row.dart';
import '../widgets/shell.dart';
import '../utils/time_ago.dart';
import '../widgets/article_actions.dart';
import '../widgets/responsive.dart';
import 'article_webview_page.dart';
import 'story_page.dart';

/// Uygulama içi haber detayı (uygulamanın kendi içeriği; ilk dokunuşta web sayfası açılmaz):
/// fotoğraf, kategori ve tarih, başlık, özet, kaç kaynağın doğruladığı ("Kaynakları aç" yayıncıların kendi
/// başlıklarını listeler), öne çıkanlar, neden önemli, benzer haberler. Kaynağa dokununca yayıncının sayfası uygulama
/// içinde açılır (iPhone: Safari görünümü).
///
/// Telif ve Apple 4.2.2: yayıncı metni ve fotoğrafı gösterilmez. Editör özeti olmayan (doğrulanmamış) haberde yalnız
/// başlık, kaynak ve "haberin tamamını oku" yönlendirmesi vardır.
class ArticleDetailPage extends StatefulWidget {
  const ArticleDetailPage({super.key, required this.article, this.repository, this.pick, this.now});

  final ArticlesRecord article;

  /// Yapay zekâ editörünün seçiminden açıldıysa seçim kaydı (tam haber bununla bulunur).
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
            : (_a.id.isNotEmpty ? await repo.fetchArticle(_a.id) : null) ??
                  await repo.fetchArticleByUrl(_a.originalUrl);
        if (full != null && mounted) setState(() => _a = full);
      } catch (_) {}
    }
    try {
      final related = await repo.relatedArticles(_a);
      if (mounted) setState(() => _related = related);
    } catch (_) {} // arama dizini yoksa / çevrimdışıysa bölüm görünmez
  }

  Future<void> _openFull() =>
      openPublisherPage(context, _a.originalUrl, sourceName: _a.sourceName, title: _a.title, article: _a);

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final a = _a;
    final now = widget.now ?? DateTime.now();
    final photo = a.visual?.photoUrl;
    final sources = a.storyItems.where((i) => !i.weak).toList();
    Widget heading(String text) => Padding(
      padding: const EdgeInsets.only(top: 20, bottom: 6),
      child: Semantics(
        header: true,
        child: Text(text, style: TextStyle(color: p.text, fontSize: 16, fontWeight: FontWeight.w700)),
      ),
    );
    final body = TextStyle(color: p.text, fontSize: 17, height: 1.55);

    return Scaffold(
      appBar: AppBar(
        actions: [
          ListenButton(
            id: 'article-${a.id}',
            compact: true,
            text: articleSpeechText(
              title: a.displayTitle,
              brief: a.brief?.text ?? '',
              points: a.brief?.points ?? const [],
              why: a.brief?.why ?? '',
              summary: a.summary,
              source: a.sourceName,
            ),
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
          Builder(
            builder: (context) => IconButton(
              icon: const Icon(Icons.share_outlined),
              tooltip: s.share,
              onPressed: () => shareArticle(context, a),
            ),
          ),
          const SizedBox(width: 4),
        ],
      ),
      // Yazı boyu: Sana Özel → Yazı boyu (kalıcı ayar)
      body: ValueListenableBuilder<double>(
        valueListenable: AppSettings.readingScale,
        builder: (context, scale, child) => MediaQuery(
          data: MediaQuery.of(context)
              .copyWith(textScaler: TextScaler.linear(MediaQuery.textScalerOf(context).scale(1) * scale)),
          child: child!,
        ),
        child: ListView(
          key: const ValueKey('article-detail'),
          padding: EdgeInsets.only(bottom: 24 + MediaQuery.paddingOf(context).bottom),
          children: [
            ReadableWidth(
              maxWidth: 720,
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  if (photo != null) ...[
                    NewsPhoto(
                      key: const ValueKey('detail-visual'),
                      url: photo,
                      height: MediaQuery.sizeOf(context).width >= 600 ? 360 : 220,
                    ),
                    if (_credit(a.visual!, s).isNotEmpty)
                      Padding(
                        padding: const EdgeInsets.fromLTRB(18, 6, 18, 0),
                        child: Text(
                          _credit(a.visual!, s),
                          key: const ValueKey('visual-credit'),
                          style: TextStyle(color: p.text2, fontSize: 12),
                        ),
                      ),
                  ],
                  Padding(
                    padding: const EdgeInsets.fromLTRB(18, 14, 18, 0),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.stretch,
                      children: [
                        _DateLine(article: a, now: now),
                        const SizedBox(height: 5),
                        Text(
                          a.displayTitle,
                          style: TextStyle(
                            fontFamily: AppTheme.serif,
                            color: p.text,
                            fontSize: 28,
                            fontWeight: FontWeight.w600,
                            height: 1.12,
                            letterSpacing: -0.2,
                          ),
                        ),
                        const SizedBox(height: 14),
                        // Yayıncının özeti/fotoğrafı gösterilmez; doğrulanmamış haberde yalnız kaynağa yönlendirme.
                        if (a.brief != null) ...[
                          Text(a.brief!.text, key: const ValueKey('detail-summary'), style: body),
                          const SizedBox(height: 16),
                          _SourceBar(
                            count: a.brief!.sourceCount,
                            names: a.brief!.sources.isNotEmpty
                                ? a.brief!.sources
                                : {for (final i in sources) i.source}.toList(),
                            onOpen: sources.isEmpty ? _openFull : () => _showSources(context),
                          ),
                          if (a.storyConflict.isNotEmpty) ...[
                            const SizedBox(height: 14),
                            ConflictNote(conflict: a.storyConflict),
                          ],
                          if (a.brief!.points.isNotEmpty) ...[
                            heading(s.keyPoints),
                            for (final x in a.brief!.points)
                              Padding(
                                padding: const EdgeInsets.only(bottom: 7),
                                child: Row(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Padding(
                                      padding: const EdgeInsets.only(top: 9, right: 11),
                                      child: Container(
                                        width: 6,
                                        height: 6,
                                        decoration: BoxDecoration(color: p.accentLight, shape: BoxShape.circle),
                                      ),
                                    ),
                                    Expanded(child: Text(x, style: body.copyWith(fontSize: 16, height: 1.45))),
                                  ],
                                ),
                              ),
                          ],
                          if (a.brief!.why.isNotEmpty) ...[
                            heading(s.whyItMatters),
                            Text(
                              a.brief!.why,
                              key: const ValueKey('detail-why'),
                              style: body.copyWith(fontSize: 16, height: 1.5),
                            ),
                          ],
                        ] else ...[
                          Text(
                            s.notVerifiedYet,
                            key: const ValueKey('detail-summary'),
                            style: body.copyWith(color: p.text2, fontSize: 16),
                          ),
                          const SizedBox(height: 18),
                          _ReadFullButton(source: a.sourceName, onTap: _openFull),
                          const SizedBox(height: 22),
                          if (sources.length >= 2)
                            StoryPreview(article: a, repository: widget.repository)
                          else
                            _WhoReported(article: a),
                        ],
                      ],
                    ),
                  ),
                  if (_related.isNotEmpty) ...[
                    const SizedBox(height: 22),
                    SectionBlock(
                      title: s.relatedNews,
                      padded: false,
                      child: Column(
                        children: [
                          for (final (i, r) in _related.indexed)
                            NewsRow(
                              article: r,
                              repository: widget.repository ?? const NewsRepository(),
                              now: now,
                              divider: i > 0,
                            ),
                        ],
                      ),
                    ),
                  ],
                  Padding(
                    padding: const EdgeInsets.fromLTRB(18, 22, 18, 0),
                    child: Text(
                      a.brief != null ? s.contentNoticeShort : s.contentNotice,
                      key: const ValueKey('content-notice'),
                      style: TextStyle(color: p.text2, fontSize: 12.5, height: 1.45),
                    ),
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  static String _credit(StoryVisual v, S s) => [
    if (v.credit.isNotEmpty) s.photoCredit(v.credit),
    if (v.license.isNotEmpty) v.license,
  ].join(', ');

  Future<void> _showSources(BuildContext context) => showModalBottomSheet<void>(
    context: context,
    showDragHandle: true,
    isScrollControlled: true,
    builder: (sheet) => DraggableScrollableSheet(
      expand: false,
      initialChildSize: 0.6,
      maxChildSize: 0.92,
      builder: (_, scroll) => SingleChildScrollView(
        controller: scroll,
        padding: EdgeInsets.fromLTRB(18, 0, 18, 20 + MediaQuery.paddingOf(context).bottom),
        child: SourcesList(article: _a, repository: widget.repository),
      ),
    ),
  );
}

/// "Dünya, 25 Aralık, 12.09" (doğrulanmamış haberde yayıncı adıyla).
class _DateLine extends StatelessWidget {
  const _DateLine({required this.article, required this.now});

  final ArticlesRecord article;
  final DateTime now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final a = article;
    final breaking = a.isFreshBreakingAt(now);
    final cat = CategoriesRecord.known[a.labelCategoryIdAt(now)]?.localizedName(s.isEnglish) ?? '';
    final label = breaking
        ? s.breakingInline
        : a.brief != null && cat.isNotEmpty
        ? cat
        : a.sourceName;
    final at = (a.breakingAt ?? a.publishedAt)?.toLocal();
    final day = at == null
        ? ''
        : DateUtils.isSameDay(at, now.toLocal())
        ? s.today
        : at.year == now.year
        ? s.dayMonth(at)
        : '${s.dayMonth(at)} ${at.year}';
    final rest = [day, clockOf(at, s)].where((e) => e.isNotEmpty).join(', ');
    return Text.rich(
      TextSpan(
        children: [
          if (label.isNotEmpty)
            TextSpan(
              text: label,
              style: TextStyle(color: breaking ? p.liveText : p.accentLight, fontWeight: FontWeight.w600),
            ),
          if (rest.isNotEmpty) TextSpan(text: label.isEmpty ? rest : ', $rest'),
        ],
      ),
      style: TextStyle(color: p.text2, fontSize: 14),
    );
  }
}

/// "2 kaynak doğruladı / TRT Haber, NTV" + "Kaynakları aç".
class _SourceBar extends StatelessWidget {
  const _SourceBar({required this.count, required this.names, required this.onOpen});

  final int count;
  final List<String> names;
  final VoidCallback onOpen;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final shown = names.take(4).join(', ');
    return Container(
      key: const ValueKey('detail-source-bar'),
      padding: const EdgeInsets.symmetric(vertical: 10),
      decoration: BoxDecoration(
        border: Border(top: BorderSide(color: p.border), bottom: BorderSide(color: p.border)),
      ),
      child: Row(
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (count >= 2)
                  Text(
                    s.sourcesConfirmed(count),
                    style: TextStyle(color: p.text, fontSize: 15, fontWeight: FontWeight.w500),
                  ),
                if (shown.isNotEmpty)
                  Text(
                    names.length > 4 ? '$shown +${names.length - 4}' : shown,
                    style: TextStyle(color: p.text2, fontSize: 13.5, height: 1.4),
                  ),
              ],
            ),
          ),
          const SizedBox(width: 12),
          OutlinedButton(key: const ValueKey('detail-open-sources'), onPressed: onOpen, child: Text(s.openSources)),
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
                Text(
                  s.readFullStoryAt(source),
                  style: theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.onSurfaceVariant),
                ),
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
Future<void> openPublisherPage(
  BuildContext context,
  String url, {
  String sourceName = '',
  String title = '',
  ArticlesRecord? article,
}) async {
  Analytics.instance.sourceOpen();
  final uri = Uri.tryParse(url);
  if (uri == null || !uri.hasScheme) return;
  if (article != null) LibraryStore.instance.markRead(article);
  if (!kIsWeb && defaultTargetPlatform == TargetPlatform.iOS) {
    try {
      if (await launchUrl(uri, mode: LaunchMode.inAppBrowserView)) return;
    } catch (_) {}
  }
  if (!context.mounted) return;
  await Navigator.of(context)
      .push(ArticleWebViewPage.route(url: url, sourceName: sourceName, articleTitle: title, article: article));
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
    String hm(DateTime? t) => t == null
        ? ''
        : '${t.toLocal().hour.toString().padLeft(2, '0')}.${t.toLocal().minute.toString().padLeft(2, '0')}';
    return Container(
      key: const ValueKey('detail-sources'),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text(
            s.sourcesSection,
            style: TextStyle(color: theme.colorScheme.onSurface, fontSize: 18, fontWeight: FontWeight.w700),
          ),
          const SizedBox(height: 2),
          Text(s.sourcesSectionDesc, style: theme.textTheme.bodySmall?.copyWith(color: muted)),
          if (article.storyConflict.isNotEmpty) ...[
            const SizedBox(height: 10),
            Padding(
              padding: const EdgeInsets.only(right: 8),
              child: ConflictNote(conflict: article.storyConflict),
            ),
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
                            [it.source, hm(it.at)].where((e) => e.isNotEmpty).join(', '),
                            style: theme.textTheme.labelLarge?.copyWith(
                              fontWeight: FontWeight.w800,
                              color: theme.colorScheme.primary,
                            ),
                          ),
                          const SizedBox(height: 2),
                          Text(it.title, style: theme.textTheme.bodyMedium?.copyWith(height: 1.35)),
                        ],
                      ),
                    ),
                    Padding(
                      padding: const EdgeInsets.only(left: 6, top: 2),
                      child: Icon(Icons.open_in_new_rounded, size: 18, color: muted),
                    ),
                  ],
                ),
              ),
            ),
        ],
      ),
    );
  }
}
