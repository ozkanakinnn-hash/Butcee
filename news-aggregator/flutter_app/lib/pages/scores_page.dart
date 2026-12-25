import 'package:flutter/material.dart';

import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/schema/football_records.dart';
import '../l10n/app_strings.dart';
import '../widgets/live_matches.dart';
import '../widgets/news_row.dart';
import '../widgets/responsive.dart';
import 'match_detail_page.dart';
import 'team_picker_page.dart';

/// Skorlar sekmesi: Dün / Bugün / Yarın maçları (sunucu: football-job.js `matches` koleksiyonu, canlı skor turu).
/// Takip edilen takımların maçları önce ("Takımlarım"), sonra canlılar ve diğerleri lige göre. Dokununca maç detayı.
class ScoresPage extends StatefulWidget {
  const ScoresPage({
    super.key,
    required this.settings,
    this.repository = const NewsRepository(),
    this.now,
    this.embedded = false,
  });

  final AppSettings settings;
  final NewsRepository repository;
  final DateTime? now;

  /// Canlı Takip içinde: üst çubuk yok.
  final bool embedded;

  @override
  State<ScoresPage> createState() => _ScoresPageState();
}

class _ScoresPageState extends State<ScoresPage> {
  int _day = 0; // -1 dün, 0 bugün, 1 yarın
  late Stream<List<MatchRecord>> _stream = _streamFor(_day);

  Stream<List<MatchRecord>> _streamFor(int day) {
    final n = widget.now ?? DateTime.now();
    final start = DateTime(n.year, n.month, n.day).add(Duration(days: day));
    return widget.repository.watchMatchesBetween(start, start.add(const Duration(days: 1)));
  }

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final body = ReadableWidth(
      child: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 6),
            child: SegmentedButton<int>(
              key: const ValueKey('scores-day'),
              showSelectedIcon: false,
              segments: [
                ButtonSegment(value: -1, label: Text(s.yesterdayMatches)),
                ButtonSegment(value: 0, label: Text(s.todayMatches)),
                ButtonSegment(value: 1, label: Text(s.tomorrowMatches)),
              ],
              selected: {_day},
              onSelectionChanged: (v) => setState(() {
                _day = v.first;
                _stream = _streamFor(_day);
              }),
            ),
          ),
          Expanded(
            child: ListenableBuilder(
              listenable: widget.settings,
              builder: (context, _) => StreamBuilder<List<MatchRecord>>(
                stream: _stream,
                builder: (context, snap) {
                  if (!snap.hasData) return const Center(child: CircularProgressIndicator());
                  final followed = widget.settings.followedTeams.toSet();
                  final all = snap.data!;
                  final mine = all.where((m) => followed.contains(m.home.id) || followed.contains(m.away.id)).toList();
                  final rest = all.where((m) => !mine.contains(m)).toList();
                  final byLeague = <String, List<MatchRecord>>{};
                  for (final m in rest) {
                    byLeague.putIfAbsent(m.leagueName.isEmpty ? 'Süper Lig' : m.leagueName, () => []).add(m);
                  }
                  Widget header(String t) => Padding(
                    padding: const EdgeInsets.fromLTRB(16, 16, 16, 6),
                    child: Text(t, style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
                  );
                  Widget card(MatchRecord m) => MatchCard(
                    key: ValueKey('score-${m.fixtureId}'),
                    match: m,
                    margin: const EdgeInsets.fromLTRB(14, 5, 14, 5),
                    onTap: () => Navigator.of(context).push(
                      MaterialPageRoute<void>(
                        builder: (_) => MatchDetailPage(fixtureId: m.fixtureId, repository: widget.repository),
                      ),
                    ),
                  );
                  return ListView(
                    key: const ValueKey('scores-list'),
                    padding: const EdgeInsets.only(bottom: 24),
                    children: [
                      if (followed.isEmpty)
                        StripeCard(
                          key: const ValueKey('scores-choose-teams'),
                          onTap: () => Navigator.of(context).push(
                            MaterialPageRoute<void>(
                              builder: (_) => TeamPickerPage(settings: widget.settings, repository: widget.repository),
                            ),
                          ),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(s.chooseTeams, style: theme.textTheme.titleMedium?.copyWith(fontSize: 16.5)),
                              const SizedBox(height: 3),
                              Text(s.chooseTeamsCta, style: TextStyle(color: theme.colorScheme.onSurfaceVariant)),
                            ],
                          ),
                        ),
                      if (all.isEmpty)
                        Padding(
                          padding: const EdgeInsets.all(32),
                          child: Center(child: Text(s.noMatchesDay)),
                        ),
                      if (mine.isNotEmpty) ...[header(s.myTeamsMatches), for (final m in mine) card(m)],
                      for (final e in byLeague.entries) ...[header(e.key), for (final m in e.value) card(m)],
                    ],
                  );
                },
              ),
            ),
          ),
        ],
      ),
    );
    return widget.embedded
        ? body
        : Scaffold(
            appBar: AppBar(title: Text(s.scoresTab)),
            body: body,
          );
  }
}
