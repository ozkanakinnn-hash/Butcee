import 'dart:async';
import 'dart:math' as math;

import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/material.dart';

import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/schema/articles_record.dart';
import '../backend/schema/categories_record.dart';
import '../backend/schema/extra_records.dart';
import '../l10n/app_strings.dart';
import '../services/library_store.dart';
import '../services/weather_service.dart';
import '../theme.dart';
import '../utils/storage.dart';
import '../utils/time_ago.dart';
import 'article_actions.dart';
import 'category_icons.dart';

// 1.1.1 premium tasarım bileşenleri (referans: lacivert gece teması). Renkler yalnızca [HaberPalette]'ten okunur.

/// Üst çubuk için dairesel, koyu zeminli ikon düğmesi; [dot] okunmamış göstergesi.
class PremiumIconButton extends StatelessWidget {
  const PremiumIconButton({super.key, required this.icon, required this.tooltip, required this.onTap, this.dot = false, this.filled = true});

  final IconData icon;
  final String tooltip;
  final VoidCallback onTap;
  final bool dot;
  final bool filled;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    return Tooltip(
      message: tooltip,
      child: Semantics(
        button: true,
        label: tooltip,
        child: InkResponse(
          onTap: onTap,
          radius: 26,
          child: SizedBox(
            width: 48,
            height: 48,
            child: Stack(
              alignment: Alignment.center,
              children: [
                Container(
                  width: 44,
                  height: 44,
                  decoration: filled
                      ? BoxDecoration(
                          shape: BoxShape.circle,
                          color: p.card,
                          border: Border.all(color: p.border),
                        )
                      : null,
                  child: Icon(icon, color: p.text, size: 24),
                ),
                if (dot)
                  Positioned(
                    top: 7,
                    right: 8,
                    child: Container(
                      key: const ValueKey('unread-dot'),
                      width: 10,
                      height: 10,
                      decoration: BoxDecoration(
                        shape: BoxShape.circle,
                        color: p.accent,
                        border: Border.all(color: p.background, width: 1.5),
                        boxShadow: [BoxShadow(color: p.glow, blurRadius: 6)],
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

/// Bildirim zili: kullanıcının konularına giden son bildirim, en son "görülme" anından yeniyse nokta yanar.
class NotificationBell extends StatefulWidget {
  const NotificationBell({super.key, required this.settings, required this.repository, required this.tooltip, required this.onTap});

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
        return PremiumIconButton(
          key: const ValueKey('home-notifications'),
          icon: Icons.notifications_none_rounded,
          tooltip: widget.tooltip,
          dot: unread,
          onTap: () {
            widget.onTap();
            // Konular değişmiş olabilir: döndükten sonra yeniden dinle.
            setState(() => _stream = _open());
          },
        );
      },
    ),
  );
}

/// Yatay kaydırılan kategori kapsülleri (TabController'a bağlı). Seçili: mavi geçiş + hafif ışık; diğerleri lacivert.
class CategoryChipBar extends StatefulWidget {
  const CategoryChipBar({super.key, required this.items});

  final List<({Key key, String label, IconData? icon})> items;

  @override
  State<CategoryChipBar> createState() => _CategoryChipBarState();
}

class _CategoryChipBarState extends State<CategoryChipBar> {
  TabController? _controller;
  final _keys = <GlobalKey>[];

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    final c = DefaultTabController.of(context);
    if (!identical(c, _controller)) {
      _controller?.removeListener(_changed);
      _controller = c..addListener(_changed);
    }
  }

  @override
  void dispose() {
    _controller?.removeListener(_changed);
    super.dispose();
  }

  void _changed() {
    if (!mounted) return;
    setState(() {});
    final i = _controller!.index;
    if (i < _keys.length) {
      final ctx = _keys[i].currentContext;
      if (ctx != null) Scrollable.ensureVisible(ctx, alignment: 0.3, duration: const Duration(milliseconds: 250));
    }
  }

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    while (_keys.length < widget.items.length) {
      _keys.add(GlobalKey());
    }
    final selected = _controller?.index ?? 0;
    return SizedBox(
      height: 52,
      child: ListView.separated(
        scrollDirection: Axis.horizontal,
        padding: const EdgeInsets.fromLTRB(16, 4, 16, 6),
        itemCount: widget.items.length,
        separatorBuilder: (_, _) => const SizedBox(width: 10),
        itemBuilder: (context, i) {
          final it = widget.items[i];
          final on = i == selected;
          return Semantics(
            key: _keys[i],
            selected: on,
            button: true,
            child: GestureDetector(
              key: it.key,
              behavior: HitTestBehavior.opaque,
              onTap: () => _controller?.animateTo(i),
              child: AnimatedContainer(
                duration: const Duration(milliseconds: 180),
                padding: const EdgeInsets.symmetric(horizontal: 16),
                alignment: Alignment.center,
                decoration: BoxDecoration(
                  gradient: on ? p.accentGradient : null,
                  color: on ? null : p.card,
                  borderRadius: BorderRadius.circular(22),
                  border: Border.all(color: on ? p.accentLight.withValues(alpha: 0.55) : p.border),
                  boxShadow: on ? [BoxShadow(color: p.glow, blurRadius: 14, spreadRadius: 0.5)] : null,
                ),
                child: Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    if (it.icon != null) ...[
                      Icon(it.icon, size: 18, color: on ? Colors.white : p.text),
                      const SizedBox(width: 6),
                    ],
                    Text(
                      it.label,
                      style: TextStyle(
                        fontSize: 15,
                        fontWeight: on ? FontWeight.w700 : FontWeight.w600,
                        color: on ? Colors.white : p.text,
                      ),
                    ),
                  ],
                ),
              ),
            ),
          );
        },
      ),
    );
  }
}

/// Saat dilimine göre selamlama: 05–12 Günaydın, 12–18 İyi günler, 18–22 İyi akşamlar, 22–05 İyi geceler.
String greetingFor(DateTime t, S s) {
  final h = t.hour;
  if (h >= 5 && h < 12) return s.goodMorning;
  if (h >= 12 && h < 18) return s.goodAfternoon;
  if (h >= 18 && h < 22) return s.goodEvening;
  return s.goodNight;
}

/// Günün saatine göre karşılama sahnesi (selamlamayla aynı dilimler):
/// 05–12 sabah · 12–18 öğle · 18–22 akşam · 22–05 gece.
String heroSceneFor(DateTime t) {
  final h = t.hour;
  if (h >= 5 && h < 12) return 'sabah';
  if (h >= 12 && h < 18) return 'ogle';
  if (h >= 18 && h < 22) return 'aksam';
  return 'gece';
}

/// Karşılama alanı: tarih, serif selamlama, açıklama, sağ üstte hava kapsülü; arkada günün saatine göre değişen
/// Galata/Boğaz sahnesi (okunabilirlik için soldan koyu geçiş). Dakikada bir saat dilimi denetlenir: açık kalan
/// uygulamada da sahne ve selamlama kendiliğinden değişir.
class GreetingHero extends StatefulWidget {
  const GreetingHero({super.key, this.now, required this.showWeather, this.onWeatherTap});

  /// Testler ve tanıtım ekranları için sabit an; null ise cihaz saati.
  final DateTime? now;
  final bool showWeather;
  final VoidCallback? onWeatherTap;

  @override
  State<GreetingHero> createState() => _GreetingHeroState();
}

class _GreetingHeroState extends State<GreetingHero> {
  Timer? _tick;
  late String _slot = heroSceneFor(_now);
  late int _day = _now.day;

  DateTime get _now => widget.now ?? DateTime.now();

  @override
  void initState() {
    super.initState();
    if (widget.now == null) {
      _tick = Timer.periodic(const Duration(minutes: 1), (_) {
        final n = DateTime.now();
        if (heroSceneFor(n) != _slot || n.day != _day) {
          setState(() {
            _slot = heroSceneFor(n);
            _day = n.day;
          });
        }
      });
    }
  }

  @override
  void dispose() {
    _tick?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final t = _now;
    final scene = heroSceneFor(t);
    final dark = Theme.of(context).brightness == Brightness.dark;
    final base = dark ? p.background : const Color(0xFF0B1A2E);
    // Sahne üstünde metin her temada beyaz (sol taraf koyu geçişle örtülür).
    const ink = Colors.white;
    final ink2 = Colors.white.withValues(alpha: 0.82);
    return Container(
      key: const ValueKey('greeting-hero'),
      margin: dark ? EdgeInsets.zero : const EdgeInsets.fromLTRB(12, 4, 12, 0),
      height: 214,
      clipBehavior: Clip.antiAlias,
      decoration: BoxDecoration(color: base, borderRadius: BorderRadius.circular(dark ? 0 : 22)),
      child: Stack(
        fit: StackFit.expand,
        children: [
          AnimatedSwitcher(
            duration: const Duration(milliseconds: 700),
            child: SizedBox.expand(
              key: ValueKey('hero-scene-$scene'),
              child: CustomPaint(painter: NewsSkyPainter(scene: scene, accent: p.accentLight)),
            ),
          ),
          CustomPaint(painter: _HeroScrim(base: base)),
          Padding(
            padding: const EdgeInsets.fromLTRB(20, 14, 16, 16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Padding(
                      padding: const EdgeInsets.only(top: 10),
                      child: Icon(Icons.calendar_today_outlined, size: 18, color: ink2),
                    ),
                    const SizedBox(width: 8),
                    Expanded(
                      child: Padding(
                        padding: const EdgeInsets.only(top: 9),
                        child: Text(
                          s.longDate(t),
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: TextStyle(color: ink2, fontSize: 15, fontWeight: FontWeight.w500),
                        ),
                      ),
                    ),
                    if (widget.showWeather) WeatherPill(onTap: widget.onWeatherTap),
                  ],
                ),
                const SizedBox(height: 2),
                FittedBox(
                  fit: BoxFit.scaleDown,
                  alignment: Alignment.centerLeft,
                  child: ShaderMask(
                    blendMode: BlendMode.srcIn,
                    shaderCallback: (r) => const LinearGradient(colors: [Color(0xFFBFE6FF), Color(0xFF80CFFF)]).createShader(r),
                    child: Text(
                      greetingFor(t, s),
                      key: const ValueKey('greeting-text'),
                      style: const TextStyle(
                        fontFamily: AppTheme.serif,
                        fontSize: 46,
                        fontWeight: FontWeight.w700,
                        height: 1.1,
                        letterSpacing: -0.6,
                      ),
                    ),
                  ),
                ),
                // İnce fırça çizgisi (referanstaki alt vurgu)
                CustomPaint(size: const Size(150, 10), painter: _SwooshPainter(color: p.accentLight)),
                const SizedBox(height: 8),
                SizedBox(
                  width: 290,
                  child: Text(
                    s.todayIntro,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(
                      color: ink,
                      fontSize: 15.5,
                      height: 1.35,
                      shadows: [Shadow(color: Color(0xAA000000), blurRadius: 10)],
                    ),
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

/// Okunabilirlik katmanı: soldan zemine koyulaşan geçiş + alttan zemine kaynaşma.
class _HeroScrim extends CustomPainter {
  const _HeroScrim({required this.base});
  final Color base;

  @override
  void paint(Canvas canvas, Size size) {
    final rect = Offset.zero & size;
    canvas.drawRect(
      rect,
      Paint()
        ..shader = LinearGradient(
          colors: [base, base.withValues(alpha: 0.9), base.withValues(alpha: 0.45), base.withValues(alpha: 0.0)],
          stops: const [0.0, 0.34, 0.58, 0.82],
        ).createShader(rect),
    );
    final bottom = Rect.fromLTRB(0, size.height * 0.78, size.width, size.height);
    canvas.drawRect(
      bottom,
      Paint()
        ..shader = LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: [base.withValues(alpha: 0), base.withValues(alpha: 0.9)],
        ).createShader(bottom),
    );
  }

  @override
  bool shouldRepaint(covariant _HeroScrim old) => old.base != base;
}

class _SwooshPainter extends CustomPainter {
  const _SwooshPainter({required this.color});
  final Color color;

  @override
  void paint(Canvas canvas, Size size) {
    final paint = Paint()
      ..shader = LinearGradient(colors: [color, color.withValues(alpha: 0)]).createShader(Offset.zero & size)
      ..strokeWidth = 2.6
      ..style = PaintingStyle.stroke
      ..strokeCap = StrokeCap.round;
    final path = Path()
      ..moveTo(2, size.height * 0.8)
      ..quadraticBezierTo(size.width * 0.45, size.height * 0.05, size.width, size.height * 0.35);
    canvas.drawPath(path, paint);
  }

  @override
  bool shouldRepaint(covariant _SwooshPainter old) => old.color != color;
}

/// Karşılama sahnesi (vektör, görsel dosyası yok): günün saatine göre gökyüzü, güneş/ay, sade bir Türkiye silueti
/// (kuleler, yayın kulesi, köprü) ve uygulamanın fikri — birbirine bağlı kaynak noktaları (ince takımyıldız).
class NewsSkyPainter extends CustomPainter {
  const NewsSkyPainter({required this.scene, required this.accent});

  /// sabah · ogle · aksam · gece ([heroSceneFor]).
  final String scene;
  final Color accent;

  static const _skies = {
    'sabah': [Color(0xFF1D3B6B), Color(0xFF5E7FB8), Color(0xFFE9A98B), Color(0xFFF6D3A6)],
    'ogle': [Color(0xFF0F4C8F), Color(0xFF2F7CC9), Color(0xFF6FB1E8), Color(0xFFB9DDF7)],
    'aksam': [Color(0xFF1A1645), Color(0xFF4B2A6B), Color(0xFFB4506A), Color(0xFFF08A4B)],
    'gece': [Color(0xFF050914), Color(0xFF0A1630), Color(0xFF13254A), Color(0xFF1B3260)],
  };

  @override
  void paint(Canvas canvas, Size size) {
    final w = size.width;
    final h = size.height;
    final rect = Offset.zero & size;
    final night = scene == 'gece';
    canvas.drawRect(
      rect,
      Paint()
        ..shader = LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: _skies[scene] ?? _skies['gece']!,
          stops: const [0.0, 0.45, 0.78, 1.0],
        ).createShader(rect),
    );

    final rnd = math.Random(11);
    // Yıldızlar (gece) / ince bulut çizgileri (gündüz)
    if (night) {
      final star = Paint()..color = Colors.white;
      for (var i = 0; i < 46; i++) {
        final o = Offset(w * (0.35 + rnd.nextDouble() * 0.65), h * rnd.nextDouble() * 0.6);
        star.color = Colors.white.withValues(alpha: 0.25 + rnd.nextDouble() * 0.6);
        canvas.drawCircle(o, 0.5 + rnd.nextDouble() * 0.9, star);
      }
    } else {
      final cloud = Paint()
        ..color = Colors.white.withValues(alpha: scene == 'ogle' ? 0.35 : 0.22)
        ..strokeWidth = 3
        ..strokeCap = StrokeCap.round;
      for (final (x, y, l) in [(0.55, 0.18, 0.16), (0.62, 0.23, 0.10), (0.80, 0.12, 0.13)]) {
        canvas.drawLine(Offset(w * x, h * y), Offset(w * (x + l), h * y), cloud);
      }
    }

    // Güneş / ay: saate göre konum
    final (sx, sy) = switch (scene) {
      'sabah' => (0.62, 0.62),
      'ogle' => (0.70, 0.20),
      'aksam' => (0.86, 0.70),
      _ => (0.88, 0.20),
    };
    final sun = Offset(w * sx, h * sy);
    final glowColor = night ? const Color(0xFFBFD8FF) : (scene == 'ogle' ? const Color(0xFFFFF4C2) : const Color(0xFFFFC07A));
    canvas.drawCircle(
      sun,
      h * 0.42,
      Paint()..shader = RadialGradient(colors: [glowColor.withValues(alpha: 0.55), glowColor.withValues(alpha: 0)]).createShader(Rect.fromCircle(center: sun, radius: h * 0.42)),
    );
    if (night) {
      // Hilal
      final r = h * 0.075;
      final moon = Path()
        ..addOval(Rect.fromCircle(center: sun, radius: r))
        ..addOval(Rect.fromCircle(center: sun.translate(r * 0.45, -r * 0.2), radius: r * 0.85))
        ..fillType = PathFillType.evenOdd;
      canvas.save();
      canvas.clipPath(Path()..addOval(Rect.fromCircle(center: sun, radius: r)));
      canvas.drawPath(moon, Paint()..color = const Color(0xFFF3F6FF));
      canvas.restore();
    } else {
      canvas.drawCircle(sun, h * 0.065, Paint()..color = glowColor);
    }

    // Kaynak ağı: ince takımyıldız — birbirine bağlı kaynak noktaları (merkezde işaret yok)
    final nodes = [
      Offset(w * 0.60, h * 0.16),
      Offset(w * 0.69, h * 0.30),
      Offset(w * 0.80, h * 0.20),
      Offset(w * 0.92, h * 0.30),
      Offset(w * 0.86, h * 0.46),
      Offset(w * 0.73, h * 0.50),
      Offset(w * 0.64, h * 0.42),
    ];
    final links = [(0, 1), (1, 2), (2, 3), (3, 4), (4, 5), (5, 6), (6, 1), (1, 5), (2, 4)];
    final line = Paint()
      ..color = accent.withValues(alpha: night ? 0.30 : 0.38)
      ..strokeWidth = 0.9
      ..style = PaintingStyle.stroke;
    for (final (a, b) in links) {
      canvas.drawLine(nodes[a], nodes[b], line);
    }
    for (final (i, n) in nodes.indexed) {
      final big = i == 1 || i == 4;
      canvas.drawCircle(n, big ? 7 : 5, Paint()..color = accent.withValues(alpha: 0.14));
      canvas.drawCircle(n, big ? 2.6 : 1.9, Paint()..color = Colors.white.withValues(alpha: 0.9));
    }

    // Sade siluet: köprü, binalar, yayın kulesi
    final silColor = night ? const Color(0xFF060A14) : Color.lerp(const Color(0xFF0B1426), (_skies[scene] ?? _skies['gece']!)[1], 0.15)!;
    final sil = Paint()..color = silColor;
    final ground = h * 0.86;
    // Köprü (ince kablo + kuleler)
    final bridge = Paint()
      ..color = silColor.withValues(alpha: 0.8)
      ..strokeWidth = 1.2
      ..style = PaintingStyle.stroke;
    final b1 = Offset(w * 0.46, ground - h * 0.16);
    final b2 = Offset(w * 0.66, ground - h * 0.16);
    canvas.drawLine(Offset(b1.dx, ground), b1, bridge..strokeWidth = 2);
    canvas.drawLine(Offset(b2.dx, ground), b2, bridge);
    canvas.drawPath(
      Path()
        ..moveTo(w * 0.38, ground - h * 0.06)
        ..quadraticBezierTo(w * 0.42, ground - h * 0.12, b1.dx, b1.dy)
        ..quadraticBezierTo(w * 0.56, ground - h * 0.03, b2.dx, b2.dy)
        ..quadraticBezierTo(w * 0.70, ground - h * 0.12, w * 0.74, ground - h * 0.06),
      bridge..strokeWidth = 1,
    );
    canvas.drawLine(Offset(w * 0.38, ground - h * 0.04), Offset(w * 0.74, ground - h * 0.04), bridge..strokeWidth = 1.6);
    // Bina dizisi
    final city = Path()..moveTo(w * 0.70, h);
    var x = w * 0.70;
    while (x < w) {
      final bw = w * (0.014 + rnd.nextDouble() * 0.022);
      final bh = h * (0.08 + rnd.nextDouble() * 0.16);
      city
        ..lineTo(x, ground - bh)
        ..lineTo(x + bw, ground - bh);
      x += bw;
    }
    city
      ..lineTo(w, h)
      ..close();
    canvas.drawPath(city, sil);
    // Yayın kulesi (haber konseptine uygun): incelen gövde, anten, tepe ışığı ve hafif sinyal halkaları
    final tx = w * 0.82;
    final towerTop = ground - h * 0.50;
    canvas.drawPath(
      Path()
        ..moveTo(tx - 7, h)
        ..lineTo(tx - 2.2, towerTop + h * 0.08)
        ..lineTo(tx + 2.2, towerTop + h * 0.08)
        ..lineTo(tx + 7, h)
        ..close()
        ..addRect(Rect.fromLTRB(tx - 5, towerTop + h * 0.16, tx + 5, towerTop + h * 0.19))
        ..addRect(Rect.fromLTRB(tx - 0.8, towerTop, tx + 0.8, towerTop + h * 0.08)),
      sil,
    );
    canvas.drawCircle(Offset(tx, towerTop), 1.8, Paint()..color = const Color(0xFFFF5A5A));
    final signal = Paint()
      ..color = accent.withValues(alpha: 0.35)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.1;
    for (final r in [8.0, 14.0]) {
      canvas.drawArc(Rect.fromCircle(center: Offset(tx, towerTop), radius: r), -math.pi * 0.85, math.pi * 0.7, false, signal);
    }
    // Zemin: siluetin altı (sol tarafta yazı alanına taşmaz)
    canvas.drawRect(Rect.fromLTRB(w * 0.70, ground, w, h), Paint()..color = silColor);
    // Pencere ışıkları (akşam/gece)
    if (scene == 'aksam' || night) {
      final lights = Paint()..color = const Color(0xFFFFCB7D).withValues(alpha: 0.9);
      for (var i = 0; i < 30; i++) {
        canvas.drawCircle(Offset(w * (0.71 + rnd.nextDouble() * 0.29), ground - h * rnd.nextDouble() * 0.12), 0.9, lights);
      }
    }
  }

  @override
  bool shouldRepaint(covariant NewsSkyPainter old) => old.scene != scene || old.accent != accent;
}

/// Hava durumu kapsülü (mevcut altyapı: [WeatherService]).
class WeatherPill extends StatefulWidget {
  const WeatherPill({super.key, this.onTap});
  final VoidCallback? onTap;

  @override
  State<WeatherPill> createState() => _WeatherPillState();
}

class _WeatherPillState extends State<WeatherPill> {
  Future<Weather?>? _future;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _future ??= WeatherService.shared.current(locale: Localizations.localeOf(context)).catchError((_) => null);
  }

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    return FutureBuilder<Weather?>(
      future: _future,
      builder: (context, snap) {
        final w = snap.data;
        if (w == null) return const SizedBox(height: 40);
        final hour = DateTime.now().hour;
        final d = describeWeather(w.baseSymbol, night: hour < 6 || hour >= 19);
        final place = w.place.isEmpty ? (s.isEnglish ? d.en : d.tr) : w.place;
        return Tooltip(
          message: '${s.isEnglish ? d.en : d.tr} · ${s.weatherSource}',
          child: GestureDetector(
            key: const ValueKey('weather-pill'),
            onTap: widget.onTap,
            child: Container(
              constraints: const BoxConstraints(minHeight: 40, maxWidth: 170),
              padding: const EdgeInsets.symmetric(horizontal: 12),
              decoration: BoxDecoration(
                color: const Color(0xCC0E1726),
                borderRadius: BorderRadius.circular(20),
                border: Border.all(color: Colors.white.withValues(alpha: 0.16)),
              ),
              child: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Icon(d.icon, size: 20, color: const Color(0xFFFFD27A)),
                  const SizedBox(width: 6),
                  Flexible(
                    child: Text(
                      '$place ${w.temperature.round()}°C',
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(color: Colors.white, fontWeight: FontWeight.w600, fontSize: 14.5),
                    ),
                  ),
                  if (widget.onTap != null) const Icon(Icons.chevron_right_rounded, size: 18, color: Colors.white),
                ],
              ),
            ),
          ),
        );
      },
    );
  }
}

/// Olay görseli (lisanslı) ya da kategoriye uygun nötr yer tutucu. Temsili görsel "Temsili" etiketiyle işaretlenir
/// (olayın kendi fotoğrafı gibi sunulmaz).
class StoryThumb extends StatelessWidget {
  const StoryThumb({super.key, required this.article, this.radius = 14, this.showRepLabel = true, this.iconSize = 34});

  final ArticlesRecord article;
  final double radius;
  final bool showRepLabel;
  final double iconSize;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    final s = S.of(context);
    final v = article.visual;
    final cat = CategoriesRecord.known[article.categoryId?.id];
    final placeholder = DecoratedBox(
      decoration: BoxDecoration(
        gradient: LinearGradient(colors: [p.surface2, p.card], begin: Alignment.topLeft, end: Alignment.bottomRight),
      ),
      child: Center(child: Icon(iconForCategory(cat?.iconName), size: iconSize, color: p.accentLight.withValues(alpha: 0.7))),
    );
    return ClipRRect(
      borderRadius: BorderRadius.circular(radius),
      child: Stack(
        fit: StackFit.expand,
        children: [
          if (v == null)
            placeholder
          else
            CachedNetworkImage(
              cacheManager: AppStorage.images,
              imageUrl: v.url,
              fit: BoxFit.cover,
              memCacheWidth: 640,
              fadeInDuration: const Duration(milliseconds: 120),
              placeholder: (_, _) => placeholder,
              errorWidget: (_, _, _) => placeholder,
            ),
          if (v != null && v.representative && showRepLabel)
            Positioned(
              left: 6,
              bottom: 6,
              child: Container(
                padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 1.5),
                decoration: BoxDecoration(color: Colors.black.withValues(alpha: 0.6), borderRadius: BorderRadius.circular(5)),
                child: Text(s.representativeShort, style: const TextStyle(color: Colors.white, fontSize: 9.5, fontWeight: FontWeight.w600)),
              ),
            ),
        ],
      ),
    );
  }
}

String _meta(S s, ArticlesRecord a, {int onem = 0}) => [
  if (a.sourceName.isNotEmpty) a.sourceName,
  if ((a.brief?.sourceCount ?? 0) >= 2) s.inSources(a.brief!.sourceCount),
  if (onem > 0) '${s.importance} $onem',
].join('  •  ');

/// Yapay zekâ editörünün seçimi: büyük manşet kartı; birden çoksa yatay kaydırma + sayfa noktaları.
class EditorPickCarousel extends StatefulWidget {
  const EditorPickCarousel({super.key, required this.picks, required this.repository});

  final List<VerifiedPick> picks;
  final NewsRepository repository;

  @override
  State<EditorPickCarousel> createState() => _EditorPickCarouselState();
}

class _EditorPickCarouselState extends State<EditorPickCarousel> {
  final _page = PageController();
  int _index = 0;

  @override
  void dispose() {
    _page.dispose();
    super.dispose();
  }

  void _about() {
    final s = S.of(context);
    showModalBottomSheet<void>(
      context: context,
      showDragHandle: true,
      builder: (_) => SafeArea(
        child: Padding(
          padding: const EdgeInsets.fromLTRB(20, 0, 20, 24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(s.aboutAiEditor, style: Theme.of(context).textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w800)),
              const SizedBox(height: 10),
              Text(s.aboutAiEditorText, style: Theme.of(context).textTheme.bodyMedium?.copyWith(height: 1.5)),
            ],
          ),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    final picks = widget.picks;
    if (picks.isEmpty) return const SizedBox.shrink();
    return Column(
      key: const ValueKey('editor-pick-carousel'),
      children: [
        SizedBox(
          height: 206,
          child: PageView.builder(
            controller: _page,
            itemCount: picks.length,
            onPageChanged: (i) => setState(() => _index = i),
            itemBuilder: (context, i) => Padding(
              padding: const EdgeInsets.symmetric(horizontal: 14),
              child: _PickHero(pick: picks[i], repository: widget.repository, onInfo: _about),
            ),
          ),
        ),
        if (picks.length > 1)
          Padding(
            padding: const EdgeInsets.only(top: 10),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                for (var i = 0; i < picks.length; i++)
                  AnimatedContainer(
                    duration: const Duration(milliseconds: 200),
                    margin: const EdgeInsets.symmetric(horizontal: 3),
                    width: i == _index ? 20 : 8,
                    height: 5,
                    decoration: BoxDecoration(
                      color: i == _index ? p.accent : p.text2.withValues(alpha: 0.4),
                      borderRadius: BorderRadius.circular(3),
                    ),
                  ),
              ],
            ),
          ),
      ],
    );
  }
}

class _PickHero extends StatelessWidget {
  const _PickHero({required this.pick, required this.repository, required this.onInfo});

  final VerifiedPick pick;
  final NewsRepository repository;
  final VoidCallback onInfo;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final a = pick.article;
    return Semantics(
      button: true,
      label: '${s.editorPickLabel}: ${a.displayTitle}',
      child: GestureDetector(
        onTap: () => openArticle(context, a, repository: repository),
        child: Container(
          clipBehavior: Clip.antiAlias,
          decoration: BoxDecoration(
            color: p.card,
            borderRadius: BorderRadius.circular(22),
            border: Border.all(color: p.accent.withValues(alpha: 0.75), width: 1.2),
            boxShadow: [BoxShadow(color: p.glow, blurRadius: 18, spreadRadius: -2)],
          ),
          child: Stack(
            fit: StackFit.expand,
            children: [
              // Görsel sağda; sola doğru karta kaynaşır
              Positioned(
                top: 0,
                bottom: 0,
                right: 0,
                width: MediaQuery.sizeOf(context).width * 0.58,
                child: ShaderMask(
                  blendMode: BlendMode.dstIn,
                  shaderCallback: (r) => const LinearGradient(colors: [Colors.transparent, Colors.black], stops: [0.0, 0.45]).createShader(r),
                  child: StoryThumb(article: a, radius: 0, showRepLabel: false, iconSize: 64),
                ),
              ),
              DecoratedBox(
                decoration: BoxDecoration(
                  gradient: LinearGradient(
                    colors: [const Color(0xFF0A1220), const Color(0xF00A1220), const Color(0x330A1220)],
                    stops: const [0.0, 0.5, 1.0],
                  ),
                ),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 14, 10, 14),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        Container(
                          padding: const EdgeInsets.fromLTRB(8, 5, 12, 5),
                          decoration: BoxDecoration(
                            color: p.accent.withValues(alpha: 0.22),
                            borderRadius: BorderRadius.circular(16),
                            border: Border.all(color: p.accent.withValues(alpha: 0.5)),
                          ),
                          child: Row(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Icon(Icons.auto_awesome, size: 17, color: p.accentLight),
                              const SizedBox(width: 6),
                              Text(s.editorPickLabel, style: const TextStyle(color: Colors.white, fontWeight: FontWeight.w700, fontSize: 14.5)),
                            ],
                          ),
                        ),
                        const Spacer(),
                        IconButton(
                          key: const ValueKey('ai-editor-info'),
                          tooltip: s.aboutAiEditor,
                          visualDensity: VisualDensity.compact,
                          onPressed: onInfo,
                          icon: const Icon(Icons.info_outline_rounded, color: Colors.white70, size: 20),
                        ),
                      ],
                    ),
                    const Spacer(),
                    Text(
                      a.displayTitle,
                      maxLines: 3,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(color: Colors.white, fontSize: 22, fontWeight: FontWeight.w800, height: 1.2, letterSpacing: -0.2),
                    ),
                    const SizedBox(height: 8),
                    Row(
                      children: [
                        Expanded(
                          child: Text(
                            _meta(s, a, onem: pick.onem),
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: const TextStyle(color: Color(0xFFC9D3E0), fontSize: 13.5),
                          ),
                        ),
                        if (a.visual?.representative ?? false)
                          Text(s.representativeShort, style: const TextStyle(color: Colors.white60, fontSize: 10.5)),
                      ],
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

/// Bölüm başlığı: solda mavi çizgi, büyük başlık + açıklama, sağda "Tümü →".
class PremiumSectionHeader extends StatelessWidget {
  const PremiumSectionHeader({super.key, required this.title, this.subtitle, this.onSeeAll});

  final String title;
  final String? subtitle;
  final VoidCallback? onSeeAll;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    final s = S.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(14, 22, 14, 10),
      child: Row(
        children: [
          Container(width: 4, height: subtitle == null ? 26 : 44, decoration: BoxDecoration(color: p.accent, borderRadius: BorderRadius.circular(2))),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(title, style: TextStyle(color: p.text, fontSize: 26, fontWeight: FontWeight.w800, height: 1.15)),
                if (subtitle != null)
                  Text(subtitle!, maxLines: 1, overflow: TextOverflow.ellipsis, style: TextStyle(color: p.text2, fontSize: 14.5)),
              ],
            ),
          ),
          if (onSeeAll != null)
            Semantics(
              button: true,
              child: InkWell(
                key: const ValueKey('for-you-all'),
                borderRadius: BorderRadius.circular(22),
                onTap: onSeeAll,
                child: Container(
                  constraints: const BoxConstraints(minHeight: 44),
                  padding: const EdgeInsets.symmetric(horizontal: 16),
                  decoration: BoxDecoration(
                    color: p.card,
                    borderRadius: BorderRadius.circular(22),
                    border: Border.all(color: p.border),
                  ),
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Text(s.all, style: TextStyle(color: p.text, fontWeight: FontWeight.w700, fontSize: 15)),
                      const SizedBox(width: 6),
                      Icon(Icons.arrow_forward_rounded, size: 18, color: p.text),
                    ],
                  ),
                ),
              ),
            ),
        ],
      ),
    );
  }
}

/// "Senin İçin" kartı: solda görsel, sağda kategori · zaman, başlık, kaynak · kaynak sayısı · önem; kaydet ikonu.
class ForYouCard extends StatelessWidget {
  const ForYouCard({super.key, required this.article, required this.repository, this.onem = 0, this.now});

  final ArticlesRecord article;
  final NewsRepository repository;
  final int onem;
  final DateTime? now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final a = article;
    final cat = CategoriesRecord.known[a.categoryId?.id];
    final breaking = a.isBreaking;
    final catColor = p.accentLight;
    return Padding(
      padding: const EdgeInsets.fromLTRB(14, 0, 14, 12),
      child: Material(
        color: p.card,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(18), side: BorderSide(color: p.border)),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          key: ValueKey('for-you-${a.id}'),
          onTap: () => openArticle(context, a, repository: repository),
          child: Padding(
            padding: const EdgeInsets.all(10),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                SizedBox(width: 128, height: 96, child: StoryThumb(article: a)),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        children: [
                          Icon(breaking ? Icons.bolt_rounded : iconForCategory(cat?.iconName), size: 16, color: catColor),
                          const SizedBox(width: 4),
                          Flexible(
                            child: Text(
                              breaking ? s.breakingShort : (cat?.localizedName(s.isEnglish) ?? ''),
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: TextStyle(color: catColor, fontWeight: FontWeight.w700, fontSize: 13.5),
                            ),
                          ),
                          Text(
                            '  •  ${timeAgo(a.breakingAt ?? a.publishedAt, s, now: now)}',
                            style: TextStyle(color: p.text2, fontSize: 13),
                          ),
                          const Spacer(),
                          _SaveButton(article: a),
                        ],
                      ),
                      Text(
                        a.displayTitle,
                        maxLines: 3,
                        overflow: TextOverflow.ellipsis,
                        style: TextStyle(color: p.text, fontSize: 16.5, fontWeight: FontWeight.w700, height: 1.25),
                      ),
                      const SizedBox(height: 4),
                      Text(
                        _meta(s, a, onem: onem),
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: TextStyle(color: p.text2, fontSize: 13),
                      ),
                    ],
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

class _SaveButton extends StatelessWidget {
  const _SaveButton({required this.article});
  final ArticlesRecord article;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    return ListenableBuilder(
      listenable: LibraryStore.instance,
      builder: (context, _) {
        final saved = LibraryStore.instance.isSaved(article);
        return SizedBox(
          width: 36,
          height: 30,
          child: IconButton(
            key: ValueKey('save-${article.id}'),
            padding: EdgeInsets.zero,
            tooltip: saved ? s.unsave : s.save,
            onPressed: () => toggleSavedWithFeedback(context, article),
            icon: Icon(saved ? Icons.bookmark_rounded : Icons.bookmark_border_rounded, color: saved ? p.accentLight : p.text, size: 24),
          ),
        );
      },
    );
  }
}

/// Alt menü: yuvarlak köşeli lacivert panel; seçili öğede mavi kapsül, hafif ışık ve küçük alt çizgi.
class PremiumBottomNav extends StatelessWidget {
  const PremiumBottomNav({super.key, required this.items, required this.index, required this.onTap});

  final List<({Key key, IconData icon, IconData selected, String label})> items;
  final int index;
  final ValueChanged<int> onTap;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    return SafeArea(
      top: false,
      minimum: const EdgeInsets.only(bottom: 6),
      child: Container(
        margin: const EdgeInsets.fromLTRB(10, 4, 10, 4),
        height: 70,
        decoration: BoxDecoration(
          color: p.card,
          borderRadius: BorderRadius.circular(24),
          border: Border.all(color: p.border),
          boxShadow: const [BoxShadow(color: Color(0x40000000), blurRadius: 16, offset: Offset(0, 4))],
        ),
        child: Row(
          children: [
            for (var i = 0; i < items.length; i++)
              Expanded(
                child: Semantics(
                  selected: i == index,
                  button: true,
                  label: items[i].label,
                  child: InkWell(
                    key: items[i].key,
                    borderRadius: BorderRadius.circular(20),
                    onTap: () => onTap(i),
                    child: _NavItem(item: items[i], on: i == index),
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

class _NavItem extends StatelessWidget {
  const _NavItem({required this.item, required this.on});
  final ({Key key, IconData icon, IconData selected, String label}) item;
  final bool on;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    final color = on ? p.accentLight : p.text;
    return Column(
      mainAxisAlignment: MainAxisAlignment.center,
      children: [
        AnimatedContainer(
          duration: const Duration(milliseconds: 180),
          width: 54,
          height: 32,
          decoration: BoxDecoration(
            color: on ? p.accent.withValues(alpha: 0.28) : Colors.transparent,
            borderRadius: BorderRadius.circular(16),
            boxShadow: on ? [BoxShadow(color: p.glow, blurRadius: 12)] : null,
          ),
          child: Icon(on ? item.selected : item.icon, color: color, size: 24),
        ),
        const SizedBox(height: 3),
        FittedBox(
          fit: BoxFit.scaleDown,
          child: Text(
            item.label,
            maxLines: 1,
            style: TextStyle(color: color, fontSize: 12.5, fontWeight: on ? FontWeight.w700 : FontWeight.w500),
          ),
        ),
        const SizedBox(height: 2),
        AnimatedContainer(
          duration: const Duration(milliseconds: 180),
          width: on ? 18 : 0,
          height: 2.5,
          decoration: BoxDecoration(color: p.accent, borderRadius: BorderRadius.circular(2)),
        ),
      ],
    );
  }
}
