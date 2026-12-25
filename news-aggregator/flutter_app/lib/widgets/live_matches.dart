import 'package:flutter/material.dart';

import '../backend/schema/football_records.dart';
import '../l10n/app_strings.dart';
import '../theme.dart';
import '../utils/time_ago.dart';
import 'news_row.dart';

/// Maç durumu: "67'", "Devre arası", "Bitti", "Bugün", "Yarın", "28 Aralık".
String matchStatusLabel(MatchRecord m, S s, {DateTime? now}) {
  if (m.status == 'HT') return s.halfTimeLong;
  if (m.isLive) return m.elapsed == null ? s.live : "${m.elapsed}'";
  if (m.isFinished) return s.finished;
  final n = now ?? DateTime.now();
  final k = m.kickoff.toLocal();
  final days = DateTime(k.year, k.month, k.day).difference(DateTime(n.year, n.month, n.day)).inDays;
  if (days == 0) return s.today;
  if (days == 1) return s.tomorrow;
  return s.dayMonth(k);
}

/// Maç kartları alt alta (canlı olanlar önce); akışla birlikte aşağı kayar.
class LiveMatchesStrip extends StatelessWidget {
  const LiveMatchesStrip({super.key, required this.matches, required this.onTap});

  final List<MatchRecord> matches;
  final void Function(MatchRecord) onTap;

  @override
  Widget build(BuildContext context) {
    if (matches.isEmpty) return const SizedBox.shrink();
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          for (var i = 0; i < matches.length; i++) ...[
            if (i > 0) const SizedBox(height: 10),
            MatchCard(match: matches[i], onTap: () => onTap(matches[i])),
          ],
        ],
      ),
    );
  }
}

/// Maç kartı: haber kartıyla aynı kutu; oynanan maçta şerit kırmızı.
class MatchCard extends StatelessWidget {
  const MatchCard({super.key, required this.match, required this.onTap, this.margin = EdgeInsets.zero});

  final MatchRecord match;
  final VoidCallback onTap;
  final EdgeInsets margin;

  @override
  Widget build(BuildContext context) => StripeCard(
    margin: margin,
    stripe: match.isLive ? AppTheme.breaking : HaberPalette.stripe,
    padding: const EdgeInsets.fromLTRB(12, 14, 12, 14),
    onTap: onTap,
    child: MatchBoard(match: match),
  );
}

/// Skor tablosu: iki yanda takım renginde kalkan ve ad, ortada büyük skor ve durum, altta goller.
class MatchBoard extends StatelessWidget {
  const MatchBoard({super.key, required this.match, this.now, this.goals = true});

  final MatchRecord match;
  final DateTime? now;
  final bool goals;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final m = match;
    Widget team(MatchTeam t) => Expanded(
      child: Column(
        children: [
          TeamShield(team: t),
          const SizedBox(height: 7),
          Text(
            t.name,
            maxLines: 2,
            textAlign: TextAlign.center,
            overflow: TextOverflow.ellipsis,
            style: TextStyle(color: p.text, fontSize: 14.5, fontWeight: FontWeight.w700, height: 1.2),
          ),
        ],
      ),
    );
    Widget goalList(MatchTeam t, bool end) => Expanded(
      child: Column(
        crossAxisAlignment: end ? CrossAxisAlignment.end : CrossAxisAlignment.start,
        children: [
          for (final g in m.goals.where((g) => g.teamId == t.id))
            Padding(
              padding: const EdgeInsets.only(top: 5),
              child: Text.rich(
                TextSpan(
                  children: [
                    TextSpan(
                      text: g.player,
                      style: TextStyle(color: p.text, fontWeight: FontWeight.w500),
                    ),
                    TextSpan(
                      text: [
                        ' ${g.minuteLabel}',
                        if (g.detail == 'Penalty') s.penaltyGoal,
                        if (g.detail == 'Own Goal') s.ownGoal,
                      ].join(', '),
                    ),
                  ],
                ),
                textAlign: end ? TextAlign.end : TextAlign.start,
                style: TextStyle(color: p.text2, fontSize: 13.5, height: 1.25),
              ),
            ),
        ],
      ),
    );
    return Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        Row(
          children: [
            team(m.home),
            Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                // Skor büyük yazı ayarında takım adlarını sıkıştırmasın
                MediaQuery.withClampedTextScaling(
                  maxScaleFactor: 1.1,
                  child: Text(
                    m.notStarted ? clockOf(m.kickoff, s) : '${m.homeGoals}–${m.awayGoals}',
                    style: TextStyle(
                      color: p.text,
                      fontSize: m.notStarted ? 28 : 44,
                      fontWeight: FontWeight.w800,
                      height: 1.1,
                      letterSpacing: -0.5,
                      fontFeatures: const [FontFeature.tabularFigures()],
                    ),
                  ),
                ),
                const SizedBox(height: 4),
                Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    if (m.isLive) ...[const LiveDot(), const SizedBox(width: 6)],
                    Text(
                      matchStatusLabel(m, s, now: now),
                      style: TextStyle(
                        color: m.isLive ? p.liveText : p.text2,
                        fontSize: 14,
                        fontWeight: m.isLive ? FontWeight.w700 : FontWeight.w500,
                      ),
                    ),
                  ],
                ),
              ],
            ),
            team(m.away),
          ],
        ),
        if (goals && m.goals.isNotEmpty) ...[
          const SizedBox(height: 12),
          Divider(height: 1, color: p.border),
          const SizedBox(height: 4),
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [goalList(m.home, false), const SizedBox(width: 14), goalList(m.away, true)],
          ),
        ],
      ],
    );
  }
}

/// Takım kalkanı: ilk iki takım rengi yan yana (kulüp logosu kullanılmaz).
class TeamShield extends StatelessWidget {
  const TeamShield({super.key, required this.team, this.size = 38});

  final MatchTeam team;
  final double size;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    final c = team.colors;
    final left = c.isEmpty ? p.surface2 : c.first;
    final right = c.length > 1 ? c[1] : left;
    return CustomPaint(size: Size(size, size * 1.12), painter: _ShieldPainter(left, right, p.text2));
  }
}

class _ShieldPainter extends CustomPainter {
  const _ShieldPainter(this.left, this.right, this.outline);

  final Color left;
  final Color right;
  final Color outline;

  @override
  void paint(Canvas canvas, Size size) {
    final w = size.width, h = size.height;
    final path = Path()
      ..moveTo(0, 0)
      ..lineTo(w, 0)
      ..lineTo(w, h * 0.62)
      ..lineTo(w / 2, h)
      ..lineTo(0, h * 0.62)
      ..close();
    canvas
      ..save()
      ..clipPath(path)
      ..drawRect(Rect.fromLTWH(0, 0, w / 2, h), Paint()..color = left)
      ..drawRect(Rect.fromLTWH(w / 2, 0, w / 2, h), Paint()..color = right)
      ..restore()
      // İnce çizgi: beyaz ya da lacivert takım rengi zeminde kaybolmasın
      ..drawPath(
        path,
        Paint()
          ..style = PaintingStyle.stroke
          ..strokeWidth = 1
          ..color = outline.withValues(alpha: 0.45),
      );
  }

  @override
  bool shouldRepaint(_ShieldPainter old) => old.left != left || old.right != right || old.outline != outline;
}

/// Canlı maç için yanıp sönen kırmızı nokta.
class LiveDot extends StatefulWidget {
  const LiveDot({super.key, this.size = 8});

  final double size;

  @override
  State<LiveDot> createState() => _LiveDotState();
}

class _LiveDotState extends State<LiveDot> with SingleTickerProviderStateMixin {
  late final _c = AnimationController(vsync: this, duration: const Duration(milliseconds: 900))..repeat(reverse: true);

  @override
  void dispose() {
    _c.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => FadeTransition(
    opacity: Tween(begin: 0.25, end: 1.0).animate(_c),
    child: Container(
      width: widget.size,
      height: widget.size,
      decoration: const BoxDecoration(color: AppTheme.breaking, shape: BoxShape.circle),
    ),
  );
}
