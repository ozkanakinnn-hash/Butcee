import 'dart:async';

import 'package:flutter/material.dart';

import '../widgets/responsive.dart';

import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/schema/articles_record.dart';
import '../backend/schema/categories_record.dart';
import '../l10n/app_strings.dart';
import '../services/library_store.dart';
import '../utils/search_text.dart';
import '../widgets/article_actions.dart';
import '../widgets/article_card.dart';

/// Arama sonuçlarının tarih süzgeci.
enum SearchRange { any, today, days3, days7 }

/// Arama sonuçlarını cihazda süzer (Firestore sorgusu değişmez → yeni dizin gerekmez).
List<ArticlesRecord> filterSearchResults(
  List<ArticlesRecord> list, {
  String? categoryId,
  String? source,
  SearchRange range = SearchRange.any,
  DateTime? now,
}) {
  final t = now ?? DateTime.now();
  final DateTime? since = switch (range) {
    SearchRange.any => null,
    SearchRange.today => DateTime(t.year, t.month, t.day),
    SearchRange.days3 => t.subtract(const Duration(days: 3)),
    SearchRange.days7 => t.subtract(const Duration(days: 7)),
  };
  return list.where((a) {
    if (categoryId != null && a.categoryId?.id != categoryId) return false;
    if (source != null && a.sourceName != source) return false;
    if (since != null && (a.publishedAt == null || a.publishedAt!.isBefore(since))) return false;
    return true;
  }).toList();
}

/// Haberlerde arama (son 30 günün haberleri, başlık ve kaynak adında) + kategori / kaynak / tarih süzgeci.
class SearchPage extends StatefulWidget {
  const SearchPage({super.key, required this.settings, this.repository = const NewsRepository()});

  final AppSettings settings;
  final NewsRepository repository;

  @override
  State<SearchPage> createState() => _SearchPageState();
}

class _SearchPageState extends State<SearchPage> {
  final _controller = TextEditingController();
  Timer? _debounce;
  String _query = '';
  Future<List<ArticlesRecord>>? _results;
  String? _category;
  String? _source;
  SearchRange _range = SearchRange.any;

  bool get _filtered => _category != null || _source != null || _range != SearchRange.any;

  @override
  void dispose() {
    _debounce?.cancel();
    _controller.dispose();
    super.dispose();
  }

  void _onChanged(String v) {
    _debounce?.cancel();
    _debounce = Timer(const Duration(milliseconds: 450), () => _run(v));
  }

  void _run(String v, {bool remember = false}) {
    setState(() {
      _query = v.trim();
      _results = searchPlan(_query) == null ? null : widget.repository.searchArticles(_query, limit: 50);
    });
    if (remember && searchPlan(_query) != null) widget.settings.addRecentSearch(_query);
  }

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final muted = theme.colorScheme.onSurfaceVariant;

    return Scaffold(
      appBar: AppBar(title: Text(s.search)),
      body: ReadableWidth(child: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 4, 16, 8),
            child: TextField(
              controller: _controller,
              textInputAction: TextInputAction.search,
              onChanged: _onChanged,
              onSubmitted: (v) => _run(v, remember: true),
              decoration: InputDecoration(
                hintText: s.searchHint,
                suffixIcon: _query.isEmpty
                    ? const Icon(Icons.search_rounded)
                    : IconButton(
                        icon: const Icon(Icons.close_rounded),
                        onPressed: () {
                          _controller.clear();
                          _run('');
                        },
                      ),
                filled: true,
                fillColor: theme.colorScheme.surfaceContainer,
                contentPadding: const EdgeInsets.symmetric(horizontal: 20, vertical: 16),
                border: OutlineInputBorder(borderRadius: BorderRadius.circular(18), borderSide: BorderSide.none),
              ),
            ),
          ),
          Expanded(child: _body(s, muted)),
        ],
      )),
    );
  }

  Widget _body(S s, Color muted) {
    if (_results == null) {
      if (_query.isNotEmpty) {
        return Padding(
          padding: const EdgeInsets.all(24),
          child: Text(s.searchMinChars, style: TextStyle(color: muted)),
        );
      }
      final recent = widget.settings.recentSearches;
      if (recent.isEmpty) return const SizedBox.shrink();
      return ListView(
        children: [
          ListTile(
            title: Text(s.recentSearches, style: const TextStyle(fontWeight: FontWeight.w700)),
            trailing: TextButton(
              onPressed: () async {
                await widget.settings.clearRecentSearches();
                setState(() {});
              },
              child: Text(s.clear),
            ),
          ),
          for (final q in recent)
            ListTile(
              leading: const Icon(Icons.history_rounded),
              title: Text(q),
              onTap: () {
                _controller.text = q;
                _run(q, remember: true);
              },
            ),
        ],
      );
    }
    return FutureBuilder<List<ArticlesRecord>>(
      future: _results,
      builder: (context, snap) {
        if (snap.connectionState != ConnectionState.done) return const Center(child: CircularProgressIndicator());
        if (snap.hasError) {
          // En olası neden: birleşik dizin henüz oluşturulmadı/oluşuyor.
          return _EmptyState(
            icon: Icons.cloud_off_rounded,
            title: s.searchErrorTitle,
            body: s.searchIndexNotReady,
            action: TextButton(onPressed: () => _run(_query), child: Text(s.retry)),
          );
        }
        final all = (snap.data ?? const <ArticlesRecord>[]).where(LibraryStore.instance.isVisible).toList();
        final list = filterSearchResults(all, categoryId: _category, source: _source, range: _range);
        final filters = _filterBar(s, all);
        if (list.isEmpty) {
          return ListView(
            children: [
              filters,
              _EmptyState(
                icon: Icons.search_off_rounded,
                title: s.noResultsTitle(_query),
                body: _filtered ? s.noResultsFiltered : s.noResultsHint,
                action: _filtered
                    ? TextButton(onPressed: _clearFilters, child: Text(s.clearFilters))
                    : null,
              ),
            ],
          );
        }
        return ListView.separated(
          itemCount: list.length + 1,
          separatorBuilder: (_, i) => i == 0 ? const SizedBox.shrink() : const Divider(indent: 20, endIndent: 20),
          itemBuilder: (context, index) {
            if (index == 0) return filters;
            final a = list[index - 1];
            return ArticleCard(
              article: a,
              onTap: () {
                widget.settings.addRecentSearch(_query);
                openArticle(context, a);
              },
            );
          },
        );
      },
    );
  }

  void _clearFilters() => setState(() {
    _category = null;
    _source = null;
    _range = SearchRange.any;
  });

  /// Süzgeç çipleri: kategori, kaynak (sonuçlarda geçenler), tarih.
  Widget _filterBar(S s, List<ArticlesRecord> all) {
    final cats = <String>{for (final a in all) if (a.categoryId != null) a.categoryId!.id};
    final sources = <String>{for (final a in all) if (a.sourceName.isNotEmpty) a.sourceName}.toList()..sort();
    String catName(String id) => CategoriesRecord.known[id]?.localizedName(s.isEnglish) ?? id;
    String rangeName(SearchRange r) => switch (r) {
      SearchRange.any => s.anyTime,
      SearchRange.today => s.today,
      SearchRange.days3 => s.last3Days,
      SearchRange.days7 => s.last7Days,
    };
    Widget menu<T>({
      required Key key,
      required String label,
      required bool active,
      required List<(T?, String)> items,
      required void Function(T?) onSelected,
    }) => Padding(
      padding: const EdgeInsets.only(right: 8),
      child: PopupMenuButton<(T?,)>(
        key: key,
        onSelected: (v) => setState(() => onSelected(v.$1)),
        itemBuilder: (_) => [for (final (v, name) in items) PopupMenuItem(value: (v,), child: Text(name))],
        child: Chip(
          avatar: Icon(Icons.filter_list_rounded, size: 16, color: active ? Theme.of(context).colorScheme.onPrimary : null),
          label: Text(label),
          backgroundColor: active ? Theme.of(context).colorScheme.primary : null,
          labelStyle: TextStyle(color: active ? Theme.of(context).colorScheme.onPrimary : null, fontWeight: FontWeight.w600),
          visualDensity: VisualDensity.compact,
        ),
      ),
    );
    return SizedBox(
      height: 48,
      child: ListView(
        scrollDirection: Axis.horizontal,
        padding: const EdgeInsets.symmetric(horizontal: 16),
        children: [
          menu<String>(
            key: const ValueKey('filter-category'),
            label: _category == null ? s.categoryFilter : catName(_category!),
            active: _category != null,
            items: [(null, s.all), for (final c in cats) (c, catName(c))],
            onSelected: (v) => _category = v,
          ),
          menu<String>(
            key: const ValueKey('filter-source'),
            label: _source ?? s.sourceFilter,
            active: _source != null,
            items: [(null, s.all), for (final x in sources) (x, x)],
            onSelected: (v) => _source = v,
          ),
          menu<SearchRange>(
            key: const ValueKey('filter-date'),
            label: _range == SearchRange.any ? s.dateFilter : rangeName(_range),
            active: _range != SearchRange.any,
            items: [for (final r in SearchRange.values) (r, rangeName(r))],
            onSelected: (v) => _range = v ?? SearchRange.any,
          ),
          if (_filtered) TextButton(onPressed: _clearFilters, child: Text(s.clearFilters)),
        ],
      ),
    );
  }
}

class _EmptyState extends StatelessWidget {
  const _EmptyState({required this.icon, required this.title, required this.body, this.action});

  final IconData icon;
  final String title;
  final String body;
  final Widget? action;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(32, 48, 32, 24),
      child: Column(
        children: [
          Icon(icon, size: 44, color: theme.colorScheme.onSurfaceVariant),
          const SizedBox(height: 12),
          Text(title, textAlign: TextAlign.center, style: theme.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
          const SizedBox(height: 6),
          Text(body, textAlign: TextAlign.center, style: theme.textTheme.bodyMedium?.copyWith(color: theme.colorScheme.onSurfaceVariant)),
          ?action,
        ],
      ),
    );
  }
}
