import 'package:flutter/material.dart';

import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/schema/categories_record.dart';
import '../l10n/app_strings.dart';
import 'home_page.dart';

/// Alt menü "Son Dakika" sekmesi (1.1.1): yalnız doğrulanmış son dakika olayları (yapay zekâ başlığı + lisanslı
/// görsel), en yeni doğrulanan önce. Kategori Firestore'daki `special: breaking` kaydından bulunur.
class BreakingPage extends StatelessWidget {
  const BreakingPage({super.key, required this.settings, this.repository = const NewsRepository()});

  final AppSettings settings;
  final NewsRepository repository;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    return Scaffold(
      appBar: AppBar(
        title: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Icon(Icons.bolt_rounded, color: Color(0xFFE10600)),
            const SizedBox(width: 6),
            Text(s.breakingShort),
          ],
        ),
      ),
      body: StreamBuilder<List<CategoriesRecord>>(
        stream: repository.watchCategories(),
        builder: (context, snap) {
          final all = snap.data;
          if (all == null) return const Center(child: CircularProgressIndicator());
          final breaking = all.where((c) => c.isBreaking).firstOrNull;
          return ArticleFeed(
            key: const PageStorageKey('feed-breaking-tab'),
            repository: repository,
            layout: settings.feedLayout,
            category: breaking,
            briefCards: true,
          );
        },
      ),
    );
  }
}
