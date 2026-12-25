import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/schema/extra_records.dart';
import '../l10n/app_strings.dart';
import '../pages/notifications_page.dart';
import '../pages/search_page.dart';
import '../theme.dart';

// 1.2 arayüzünün ortak parçaları: lacivert üst bölüm, düz alt bar, bölüm başlığı.

/// Lacivert üst bölüm: başlık (ya da logo), sağda düğmeler, isteğe bağlı sekmeler. İki temada aynı.
class HaberHeader extends StatelessWidget {
  const HaberHeader({super.key, required this.title, this.logo = false, this.actions = const [], this.tabs});

  final String title;
  final bool logo;
  final List<Widget> actions;

  /// [TabBar] (altı çizgili metin sekmeleri).
  final Widget? tabs;

  @override
  Widget build(BuildContext context) => AnnotatedRegion<SystemUiOverlayStyle>(
    value: SystemUiOverlayStyle.light,
    child: ColoredBox(
      color: HaberPalette.header,
      child: SafeArea(
        bottom: false,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Padding(
              padding: EdgeInsets.fromLTRB(18, 6, 6, tabs == null ? 8 : 0),
              child: SizedBox(
                height: 48,
                child: Row(
                  children: [
                    Expanded(
                      child: Semantics(
                        header: true,
                        // Büyük yazı ayarında kesilmesin: sığmazsa küçülür
                        child: FittedBox(
                          fit: BoxFit.scaleDown,
                          alignment: Alignment.centerLeft,
                          child: Text(
                            title,
                            maxLines: 1,
                            style: const TextStyle(
                              fontFamily: AppTheme.serif,
                              fontSize: 26,
                              fontWeight: FontWeight.w700,
                              color: Colors.white,
                              letterSpacing: -0.3,
                            ),
                          ),
                        ),
                      ),
                    ),
                    ...actions,
                  ],
                ),
              ),
            ),
            ?tabs,
          ],
        ),
      ),
    ),
  );
}

/// Üst bölümde ara ve bildirim düğmeleri.
List<Widget> headerActions(BuildContext context, {required AppSettings settings, required NewsRepository repository}) {
  final s = S.of(context);
  void open(Widget page) => Navigator.of(context).push(MaterialPageRoute<void>(builder: (_) => page));
  return [
    IconButton(
      key: const ValueKey('home-search'),
      color: Colors.white,
      icon: const Icon(Icons.search_rounded, size: 26),
      tooltip: s.search,
      onPressed: () => open(SearchPage(settings: settings, repository: repository)),
    ),
    NotificationBell(
      settings: settings,
      repository: repository,
      tooltip: s.notifications,
      onTap: () => open(NotificationsPage(settings: settings, repository: repository)),
    ),
  ];
}

/// Bildirim zili: kullanıcının konularına giden son bildirim, en son "görülme" anından yeniyse nokta yanar.
class NotificationBell extends StatefulWidget {
  const NotificationBell({
    super.key,
    required this.settings,
    required this.repository,
    required this.tooltip,
    required this.onTap,
  });

  final AppSettings settings;
  final NewsRepository repository;
  final String tooltip;
  final VoidCallback onTap;

  @override
  State<NotificationBell> createState() => _NotificationBellState();
}

class _NotificationBellState extends State<NotificationBell> {
  late Stream<List<NotificationRecord>> _stream = _open();

  Stream<List<NotificationRecord>> _open() =>
      widget.repository.watchNotifications(widget.settings.desiredTopics, limit: 5).handleError((Object _) {});

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: widget.settings,
    builder: (context, _) => StreamBuilder<List<NotificationRecord>>(
      stream: _stream,
      builder: (context, snap) {
        final newest = (snap.data ?? const []).isEmpty ? null : snap.data!.first.sentAt;
        final seen = widget.settings.notificationsSeenAt;
        final unread = newest != null && (seen == null || newest.isAfter(seen));
        return IconButton(
          key: const ValueKey('home-notifications'),
          color: Colors.white,
          tooltip: widget.tooltip,
          onPressed: () {
            widget.onTap();
            // Konular değişmiş olabilir: döndükten sonra yeniden dinle.
            setState(() => _stream = _open());
          },
          icon: DotBadge(
            show: unread,
            dotKey: const ValueKey('unread-dot'),
            ring: HaberPalette.header,
            child: const Icon(Icons.notifications_none_rounded, size: 26),
          ),
        );
      },
    ),
  );
}

/// Simgenin sağ üstünde kırmızı nokta (okunmamış bildirim, süren canlı olay).
class DotBadge extends StatelessWidget {
  const DotBadge({super.key, required this.show, required this.child, required this.ring, this.dotKey});

  final bool show;
  final Widget child;
  final Color ring;
  final Key? dotKey;

  @override
  Widget build(BuildContext context) => Stack(
    clipBehavior: Clip.none,
    children: [
      child,
      if (show)
        Positioned(
          top: -1,
          right: -1,
          child: Container(
            key: dotKey,
            width: 10,
            height: 10,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              color: AppTheme.breaking,
              border: Border.all(color: ring, width: 1.5),
            ),
          ),
        ),
    ],
  );
}

/// Alt bar öğesi. [icon] / [selected] null ise Canlı Takip nabız çizgisi.
typedef HaberNavItem = ({Key key, IconData? icon, IconData? selected, String label, bool dot});

/// Düz, tam genişlik alt bar: simge + ad; seçili öğe mavi, canlı olayda kırmızı nokta.
class HaberNavBar extends StatelessWidget {
  const HaberNavBar({super.key, required this.items, required this.index, required this.onTap});

  final List<HaberNavItem> items;
  final int index;
  final ValueChanged<int> onTap;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    return DecoratedBox(
      decoration: BoxDecoration(
        color: p.nav,
        border: Border(top: BorderSide(color: p.border)),
      ),
      child: SafeArea(
        top: false,
        // Alt bar yazıları büyük yazı ayarında birbirine yapışmasın: en çok 1,15 büyür, sığmayan küçülür
        child: MediaQuery.withClampedTextScaling(
          maxScaleFactor: 1.15,
          child: SizedBox(
            height: 62,
            child: Row(
              children: [
                for (final (i, it) in items.indexed)
                  Expanded(
                    child: Semantics(
                      selected: i == index,
                      button: true,
                      label: it.label,
                      excludeSemantics: true,
                      onTap: () => onTap(i),
                      child: InkResponse(
                        key: it.key,
                        onTap: () => onTap(i),
                        radius: 44,
                        child: Column(
                          mainAxisAlignment: MainAxisAlignment.center,
                          children: [
                            DotBadge(
                              show: it.dot,
                              ring: p.nav,
                              dotKey: const ValueKey('nav-live-dot'),
                              child: navIcon(it, i == index, i == index ? p.accentLight : p.text2),
                            ),
                            const SizedBox(height: 4),
                            Padding(
                              padding: const EdgeInsets.symmetric(horizontal: 2),
                              child: FittedBox(
                                fit: BoxFit.scaleDown,
                                child: Text(
                                  it.label,
                                  maxLines: 1,
                                  style: TextStyle(
                                    fontSize: 12.5,
                                    color: i == index ? p.accentLight : p.text2,
                                    fontWeight: i == index ? FontWeight.w700 : FontWeight.w500,
                                  ),
                                ),
                              ),
                            ),
                          ],
                        ),
                      ),
                    ),
                  ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

Widget navIcon(HaberNavItem it, bool on, Color? color) => it.icon == null
    ? PulseIcon(color: color)
    : Icon(on ? it.selected : it.icon, size: 25, color: color);

/// Canlı Takip simgesi: nabız çizgisi.
class PulseIcon extends StatelessWidget {
  const PulseIcon({super.key, this.color, this.size = 25});

  final Color? color;
  final double size;

  @override
  Widget build(BuildContext context) => CustomPaint(
    size: Size.square(size),
    painter: _PulsePainter(color ?? IconTheme.of(context).color ?? Colors.white),
  );
}

class _PulsePainter extends CustomPainter {
  const _PulsePainter(this.color);
  final Color color;

  @override
  void paint(Canvas canvas, Size size) {
    final k = size.width / 24;
    canvas.drawPath(
      Path()
        ..moveTo(2 * k, 12 * k)
        ..lineTo(6 * k, 12 * k)
        ..lineTo(9 * k, 4 * k)
        ..lineTo(14 * k, 20 * k)
        ..lineTo(17 * k, 12 * k)
        ..lineTo(22 * k, 12 * k),
      Paint()
        ..color = color
        ..style = PaintingStyle.stroke
        ..strokeWidth = 2 * k
        ..strokeCap = StrokeCap.round
        ..strokeJoin = StrokeJoin.round,
    );
  }

  @override
  bool shouldRepaint(_PulsePainter old) => old.color != color;
}

/// Bölüm: 8 px yüzey bandıyla ayrılır; başlık solda, metin düğmesi sağda.
class SectionBlock extends StatelessWidget {
  const SectionBlock({
    super.key,
    required this.title,
    required this.child,
    this.action,
    this.actionKey,
    this.onAction,
    this.first = false,
    this.padded = true,
  });

  final String title;
  final Widget child;
  final String? action;
  final Key? actionKey;
  final VoidCallback? onAction;

  /// İlk bölümde üstte bant olmaz.
  final bool first;

  /// İçerik yan boşluklu mu (haber satırları kendi boşluğunu taşır).
  final bool padded;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (!first) ColoredBox(color: p.card, child: const SizedBox(height: 8)),
        Padding(
          padding: EdgeInsets.fromLTRB(18, 6, action == null ? 18 : 6, 0),
          child: ConstrainedBox(
            constraints: const BoxConstraints(minHeight: 44),
            child: Row(
              children: [
                Expanded(
                  child: Semantics(
                    header: true,
                    child: Text(
                      title,
                      style: TextStyle(color: p.text, fontSize: 17, fontWeight: FontWeight.w700),
                    ),
                  ),
                ),
                if (action != null)
                  TextButton(
                    key: actionKey,
                    onPressed: onAction,
                    child: Text(action!, style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w500)),
                  ),
              ],
            ),
          ),
        ),
        Padding(padding: padded ? const EdgeInsets.fromLTRB(18, 0, 18, 12) : EdgeInsets.zero, child: child),
      ],
    );
  }
}
