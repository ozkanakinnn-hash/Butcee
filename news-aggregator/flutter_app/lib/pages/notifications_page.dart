import 'dart:async';

import 'package:flutter/material.dart';

import '../widgets/news_row.dart';
import '../widgets/responsive.dart';

import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/schema/categories_record.dart';
import '../backend/schema/extra_records.dart';
import '../l10n/app_strings.dart';
import '../utils/time_ago.dart';
import '../theme.dart';
import '../backend/schema/articles_record.dart';
import 'article_detail_page.dart';
import 'match_detail_page.dart';
import 'settings_page.dart';

/// Gönderilen bildirimler (yalnızca kullanıcının ilgi alanları ve takımları; son 7 gün).
class NotificationsPage extends StatefulWidget {
  const NotificationsPage({super.key, required this.settings, this.repository = const NewsRepository()});

  final AppSettings settings;
  final NewsRepository repository;

  @override
  State<NotificationsPage> createState() => _NotificationsPageState();
}

class _NotificationsPageState extends State<NotificationsPage> {
  late Set<String> _topics = widget.settings.desiredTopics;
  late Stream<List<NotificationRecord>> _stream = widget.repository.watchNotifications(_topics);
  late final Stream<List<CategoriesRecord>> _categories = widget.repository.watchCategories();

  @override
  void initState() {
    super.initState();
    // Liste açıldı: zildeki "okunmamış" noktası söner.
    unawaited(widget.settings.markNotificationsSeen());
    widget.settings.addListener(_onSettings);
  }

  @override
  void dispose() {
    widget.settings.removeListener(_onSettings);
    super.dispose();
  }

  void _onSettings() {
    final t = widget.settings.desiredTopics;
    if (t.length != _topics.length || !t.containsAll(_topics)) {
      setState(() {
        _topics = t;
        _stream = widget.repository.watchNotifications(t);
      });
    }
  }

  void _open(NotificationRecord n) {
    final nav = Navigator.of(context);
    if (n.isMatch && n.fixtureId != null) {
      nav.push(
        MaterialPageRoute<void>(
          builder: (_) => MatchDetailPage(fixtureId: n.fixtureId!, repository: widget.repository),
        ),
      );
    } else if (n.url.isNotEmpty) {
      nav.push(
        ArticleDetailPage.route(
          ArticlesRecord.local(id: n.url, title: n.headline, originalUrl: n.url, sourceName: n.source),
          repository: widget.repository,
        ),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final muted = HaberPalette.of(context).text2;

    return Scaffold(
      appBar: AppBar(
        title: Text(s.notifications),
        actions: [
          IconButton(
            icon: const Icon(Icons.settings_outlined),
            tooltip: s.settings,
            onPressed: () =>
                Navigator.of(context).push(SettingsPage.route(widget.settings, SettingsSection.notifications)),
          ),
        ],
      ),
      body: ReadableWidth(
        child: StreamBuilder<List<CategoriesRecord>>(
          stream: _categories,
          builder: (context, catSnap) {
            final names = {
              for (final c in catSnap.data ?? const <CategoriesRecord>[]) c.id: c.localizedName(s.isEnglish),
            };
            return StreamBuilder<List<NotificationRecord>>(
              stream: _stream,
              builder: (context, snap) {
                if (_topics.isEmpty) {
                  return Padding(
                    padding: const EdgeInsets.all(24),
                    child: Text(s.notificationsOff, style: TextStyle(color: muted)),
                  );
                }
                if (!snap.hasData) return const Center(child: CircularProgressIndicator());
                final list = snap.data!;
                if (list.isEmpty) {
                  return Padding(
                    padding: const EdgeInsets.all(24),
                    child: Text(s.noNotifications, style: TextStyle(color: muted)),
                  );
                }
                final p = HaberPalette.of(context);
                return ListView.builder(
                  padding: const EdgeInsets.only(top: 9, bottom: 24),
                  itemCount: list.length,
                  itemBuilder: (context, i) {
                    final n = list[i];
                    final label = n.isMatch
                        ? s.matchLabel
                        : (n.kind ?? (n.isBreaking ? s.breakingLabel : names[n.categoryId] ?? ''));
                    final text = n.isMatch ? n.body : n.summary;
                    return StripeCard(
                      onTap: () => _open(n),
                      stripe: n.isBreaking ? AppTheme.breaking : HaberPalette.stripe,
                      child: SizedBox(
                        width: double.infinity,
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text.rich(
                              TextSpan(
                                children: [
                                  if (label.isNotEmpty)
                                    TextSpan(
                                      text: s.upper(label),
                                      style: TextStyle(
                                        color: n.isBreaking ? p.liveText : p.accentLight,
                                        fontWeight: FontWeight.w700,
                                      ),
                                    ),
                                  TextSpan(
                                    text:
                                        '${label.isEmpty ? '' : '   '}${[timeAgo(n.sentAt, s), if (!n.isMatch) n.source].where((e) => e.isNotEmpty).join(', ')}',
                                  ),
                                ],
                              ),
                              style: TextStyle(color: p.text2, fontSize: 12.5, height: 1.35),
                            ),
                            const SizedBox(height: 4),
                            Text(
                              n.headline,
                              style: TextStyle(
                                color: p.text,
                                fontSize: 16.5,
                                fontWeight: FontWeight.w700,
                                height: 1.27,
                              ),
                            ),
                            if (text.isNotEmpty) ...[
                              const SizedBox(height: 4),
                              Text(text, style: TextStyle(color: p.text2, fontSize: 14.5, height: 1.4)),
                            ],
                          ],
                        ),
                      ),
                    );
                  },
                );
              },
            );
          },
        ),
      ),
    );
  }
}
