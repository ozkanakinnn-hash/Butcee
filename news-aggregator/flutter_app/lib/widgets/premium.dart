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
import '../pages/article_detail_page.dart';
import 'article_actions.dart';
import 'category_icons.dart';

// 1.1.1 premium tasarım bileşenleri (referans: lacivert gece teması). Renkler yalnızca [HaberPalette]'ten okunur.

/// Üst çubuk için dairesel, koyu zeminli ikon düğmesi; [dot] okunmamış göstergesi.
class PremiumIconButton extends StatelessWidget {
  const PremiumIconButton({
    super.key,
    required this.icon,
    required this.tooltip,
    required this.onTap,
    this.dot = false,
    this.filled = true,
  });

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
    final base = dark ? p.background : const Color(0xFF16181D);
    // Sahne üstünde metin her temada beyaz (sol taraf koyu geçişle örtülür).
    const ink = Colors.white;
    final ink2 = Colors.white.withValues(alpha: 0.82);
    // Küçük ekranda karşılama alanı kısalır (ilk haber ekranda görünsün); yazı büyütmesi burada en çok 1,15
    final small = MediaQuery.sizeOf(context).height < 720;
    return MediaQuery.withClampedTextScaling(
      maxScaleFactor: 1.15,
      child: Container(
        key: const ValueKey('greeting-hero'),
        margin: dark ? EdgeInsets.zero : const EdgeInsets.fromLTRB(12, 4, 12, 0),
        height: small ? 182 : 214,
        clipBehavior: Clip.antiAlias,
        decoration: BoxDecoration(color: base, borderRadius: BorderRadius.circular(dark ? 0 : 22)),
        child: Stack(
          fit: StackFit.expand,
          children: [
            // Günün saatine göre Galata/Boğaz fotoğrafı, sağa yaslı; sol taraf koyu geçişle yazıya yer açar
            // Kutunun kendi genişliğinin %72'si (iPad'de okunur genişlikteki kutuya göre; ekran genişliğine göre değil)
            Positioned.fill(
              child: Align(
                alignment: Alignment.centerRight,
                child: FractionallySizedBox(
                  widthFactor: 0.72,
                  heightFactor: 1,
                  child: AnimatedSwitcher(
                    duration: const Duration(milliseconds: 700),
                    // Fotoğrafın kendisi de soldan yumuşakça belirir (sert kenar yok)
                    child: ShaderMask(
                      key: ValueKey('hero-scene-$scene'),
                      blendMode: BlendMode.dstIn,
                      shaderCallback: (r) => const LinearGradient(
                        colors: [Color(0x00000000), Color(0x33000000), Color(0xAA000000), Color(0xFF000000)],
                        stops: [0.0, 0.22, 0.48, 0.72],
                      ).createShader(r),
                      child: Image.asset(
                        'assets/images/hero/$scene.jpg',
                        fit: BoxFit.cover,
                        alignment: const Alignment(0.6, 0),
                        filterQuality: FilterQuality.medium,
                        errorBuilder: (_, _, _) => CustomPaint(
                          painter: NewsSkyPainter(scene: scene, accent: p.accentLight),
                        ),
                      ),
                    ),
                  ),
                ),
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
                          // Tarih kesilmesin ("Cumar…"): sığmazsa küçülür
                          child: FittedBox(
                            fit: BoxFit.scaleDown,
                            alignment: Alignment.centerLeft,
                            child: Text(
                              s.longDate(t),
                              maxLines: 1,
                              style: TextStyle(color: ink2, fontSize: 15, fontWeight: FontWeight.w500),
                            ),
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
                      shaderCallback: (r) =>
                          const LinearGradient(colors: [Color(0xFFFFFFFF), Color(0xFFE6E7EA)]).createShader(r),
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
                  CustomPaint(
                    size: const Size(150, 10),
                    painter: _SwooshPainter(color: p.accentLight),
                  ),
                  // Küçük ekranda tanıtım cümlesi yer kaplamasın (karşılama + tarih yeterli)
                  if (!small) ...[
                    const SizedBox(height: 8),
                    SizedBox(
                      width: math.min(290, MediaQuery.sizeOf(context).width * 0.72),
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
                ],
              ),
            ),
          ],
        ),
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
          // Uzun, çok duraklı geçiş: yazı alanı okunur, fotoğrafa doğru yavaşça açılır
          colors: [
            base,
            base.withValues(alpha: 0.92),
            base.withValues(alpha: 0.72),
            base.withValues(alpha: 0.42),
            base.withValues(alpha: 0.16),
            base.withValues(alpha: 0.0),
          ],
          stops: const [0.0, 0.26, 0.42, 0.58, 0.74, 0.92],
        ).createShader(rect),
    );
    final bottom = Rect.fromLTRB(0, size.height * 0.55, size.width, size.height);
    canvas.drawRect(
      bottom,
      Paint()
        ..shader = LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: [base.withValues(alpha: 0), base.withValues(alpha: 0.35), base],
          stops: const [0.0, 0.55, 1.0],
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

/// Karşılama sahnesi (vektör, görsel dosyası yok): günün saatine göre arka plan; sağda hafif eğik bir gazete
/// (manşet, fotoğraf alanı, sütunlar) ve önünde süzülen "SON DAKİKA" bildirim kartı — haber uygulaması olduğu
/// ilk bakışta anlaşılır. Gerçek haber içeriği yok (yalnızca biçim çizgileri).
class NewsSkyPainter extends CustomPainter {
  const NewsSkyPainter({required this.scene, required this.accent});

  /// sabah · ogle · aksam · gece ([heroSceneFor]).
  final String scene;
  final Color accent;

  static const _skies = {
    'sabah': [Color(0xFF14284A), Color(0xFF3F5F94), Color(0xFFD99A86)],
    'ogle': [Color(0xFF0C3E78), Color(0xFF1F6FBF), Color(0xFF6DB3EA)],
    'aksam': [Color(0xFF16123A), Color(0xFF47286A), Color(0xFFC4566A)],
    'gece': [Color(0xFF050914), Color(0xFF0B1834), Color(0xFF172C55)],
  };

  @override
  void paint(Canvas canvas, Size size) {
    final w = size.width;
    final h = size.height;
    final rect = Offset.zero & size;
    final night = scene == 'gece';
    final sky = _skies[scene] ?? _skies['gece']!;
    canvas.drawRect(
      rect,
      Paint()
        ..shader = LinearGradient(
          begin: Alignment.topRight,
          end: Alignment.bottomLeft,
          colors: sky,
          stops: const [0.0, 0.55, 1.0],
        ).createShader(rect),
    );
    // Yumuşak ışık (sabah/akşam güneş, öğle parlaklık, gece ay ışığı)
    final glowAt = Offset(w * (scene == 'aksam' ? 0.95 : 0.70), h * (scene == 'ogle' ? 0.05 : 0.85));
    final glow = switch (scene) {
      'sabah' => const Color(0xFFFFC59A),
      'ogle' => const Color(0xFFFFF6D0),
      'aksam' => const Color(0xFFFF9A5A),
      _ => const Color(0xFF9FC2FF),
    };
    canvas.drawCircle(
      glowAt,
      h * 0.9,
      Paint()
        ..shader = RadialGradient(
          colors: [
            glow.withValues(alpha: night ? 0.22 : 0.42),
            glow.withValues(alpha: 0),
          ],
        ).createShader(Rect.fromCircle(center: glowAt, radius: h * 0.9)),
    );
    if (night) {
      final rnd = math.Random(5);
      for (var i = 0; i < 36; i++) {
        canvas.drawCircle(
          Offset(w * (0.4 + rnd.nextDouble() * 0.6), h * rnd.nextDouble() * 0.7),
          0.5 + rnd.nextDouble() * 0.8,
          Paint()..color = Colors.white.withValues(alpha: 0.2 + rnd.nextDouble() * 0.5),
        );
      }
    }

    // ── Gazete ──
    final paper = night ? const Color(0xFFDCD6C8) : const Color(0xFFF7F3EA);
    final ink = const Color(0xFF1B2330);
    final gw = math.min(h * 0.74, w * 0.36);
    final gh = gw * 1.3;
    canvas.save();
    canvas.translate(w * 0.88, h * 0.46);
    canvas.rotate(-0.10);
    final page = RRect.fromRectAndRadius(
      Rect.fromCenter(center: Offset.zero, width: gw, height: gh),
      const Radius.circular(4),
    );
    canvas.drawRRect(
      page.shift(const Offset(6, 8)),
      Paint()
        ..color = Colors.black.withValues(alpha: 0.35)
        ..maskFilter = const MaskFilter.blur(BlurStyle.normal, 8),
    );
    canvas.drawRRect(page, Paint()..color = paper);
    // Katlama çizgisi
    canvas.drawLine(
      Offset(-gw / 2, gh * 0.06),
      Offset(gw / 2, gh * 0.06),
      Paint()
        ..color = Colors.black.withValues(alpha: 0.06)
        ..strokeWidth = 2,
    );
    final left = -gw / 2 + gw * 0.08;
    final right = gw / 2 - gw * 0.08;
    var y = -gh / 2 + gh * 0.07;
    // Künye: "GAZETE" yerine marka dışı, yalın biçim: büyük serif başlık
    final tp = TextPainter(
      text: TextSpan(
        text: 'GÜNDEM',
        style: TextStyle(
          fontFamily: AppTheme.serif,
          fontSize: gh * 0.11,
          fontWeight: FontWeight.w700,
          color: ink,
          letterSpacing: 1.5,
        ),
      ),
      textDirection: TextDirection.ltr,
    )..layout();
    tp.paint(canvas, Offset(-tp.width / 2, y));
    y += tp.height + gh * 0.01;
    final rule = Paint()
      ..color = ink
      ..strokeWidth = 1.4;
    canvas.drawLine(Offset(left, y), Offset(right, y), rule);
    canvas.drawLine(Offset(left, y + 3), Offset(right, y + 3), rule..strokeWidth = 0.6);
    y += gh * 0.045;
    // Manşet çubukları
    final bar = Paint()..color = ink;
    canvas.drawRRect(RRect.fromLTRBR(left, y, right, y + gh * 0.045, const Radius.circular(2)), bar);
    y += gh * 0.065;
    canvas.drawRRect(
      RRect.fromLTRBR(left, y, left + (right - left) * 0.7, y + gh * 0.045, const Radius.circular(2)),
      bar,
    );
    y += gh * 0.08;
    // Fotoğraf alanı (soyut: dağ/ufuk + güneş) ve yanında sütun satırları
    final photo = Rect.fromLTRB(left, y, left + (right - left) * 0.56, y + gh * 0.30);
    canvas.drawRect(
      photo,
      Paint()
        ..shader = LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: [sky[1], sky[2]],
        ).createShader(photo),
    );
    canvas.drawPath(
      Path()
        ..moveTo(photo.left, photo.bottom)
        ..lineTo(photo.left + photo.width * 0.35, photo.top + photo.height * 0.45)
        ..lineTo(photo.left + photo.width * 0.6, photo.top + photo.height * 0.7)
        ..lineTo(photo.left + photo.width * 0.8, photo.top + photo.height * 0.5)
        ..lineTo(photo.right, photo.top + photo.height * 0.75)
        ..lineTo(photo.right, photo.bottom)
        ..close(),
      Paint()..color = ink.withValues(alpha: 0.75),
    );
    canvas.drawCircle(
      Offset(photo.left + photo.width * 0.75, photo.top + photo.height * 0.28),
      photo.height * 0.1,
      Paint()..color = Colors.white.withValues(alpha: 0.85),
    );
    final text = Paint()
      ..color = ink.withValues(alpha: 0.32)
      ..strokeWidth = 2.2
      ..strokeCap = StrokeCap.round;
    for (var k = 0; k < 7; k++) {
      final ly = photo.top + 4 + k * (photo.height - 8) / 6;
      canvas.drawLine(Offset(photo.right + 8, ly), Offset(right - (k == 6 ? 18 : 0), ly), text);
    }
    y = photo.bottom + gh * 0.05;
    for (var k = 0; k < 6 && y < gh / 2 - 6; k++) {
      final mid = (left + right) / 2;
      canvas.drawLine(Offset(left, y), Offset(mid - 6, y), text);
      canvas.drawLine(Offset(mid + 6, y), Offset(right, y), text);
      y += gh * 0.045;
    }
    canvas.restore();

    // ── Süzülen "SON DAKİKA" bildirim kartı ──
    // Sağ altta, açıklama metninin altında (yazının üstüne binmez)
    final cw = w * 0.34;
    final ch = h * 0.20;
    final card = RRect.fromRectAndRadius(Rect.fromLTWH(w * 0.62, h * 0.66, cw, ch), const Radius.circular(12));
    canvas.drawRRect(
      card.shift(const Offset(0, 5)),
      Paint()
        ..color = Colors.black.withValues(alpha: 0.35)
        ..maskFilter = const MaskFilter.blur(BlurStyle.normal, 10),
    );
    canvas.drawRRect(card, Paint()..color = const Color(0xF2101925));
    canvas.drawRRect(
      card,
      Paint()
        ..color = accent.withValues(alpha: 0.55)
        ..style = PaintingStyle.stroke
        ..strokeWidth = 1,
    );
    final pill = TextPainter(
      text: const TextSpan(
        text: 'SON DAKİKA',
        style: TextStyle(
          fontFamily: 'Roboto',
          color: Colors.white,
          fontSize: 9.5,
          fontWeight: FontWeight.w800,
          letterSpacing: 0.6,
        ),
      ),
      textDirection: TextDirection.ltr,
    )..layout();
    final pr = RRect.fromLTRBR(
      card.left + 10,
      card.top + 9,
      card.left + 10 + pill.width + 12,
      card.top + 9 + pill.height + 5,
      const Radius.circular(6),
    );
    canvas.drawRRect(pr, Paint()..color = const Color(0xFFE10600));
    pill.paint(canvas, Offset(pr.left + 6, pr.top + 2.5));
    final line = Paint()
      ..color = Colors.white.withValues(alpha: 0.85)
      ..strokeWidth = 3
      ..strokeCap = StrokeCap.round;
    canvas.drawLine(Offset(card.left + 12, pr.bottom + 11), Offset(card.right - 14, pr.bottom + 11), line);
    canvas.drawLine(
      Offset(card.left + 12, pr.bottom + 20),
      Offset(card.left + cw * 0.62, pr.bottom + 20),
      line..color = Colors.white.withValues(alpha: 0.45),
    );
    // Canlı yayın noktası
    canvas.drawCircle(Offset(card.right - 14, pr.center.dy), 4, Paint()..color = const Color(0xFFE10600));
    canvas.drawCircle(Offset(card.right - 14, pr.center.dy), 7, Paint()..color = const Color(0x55E53935));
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

/// Olay görseli (lisanslı) ya da kategoriye uygun nötr yer tutucu. Kartta etiket yok; temsili olduğu ve fotoğraf
/// hakkı haber detayında fotoğrafın altındaki künye satırında yazar.
class StoryThumb extends StatelessWidget {
  const StoryThumb({super.key, required this.article, this.radius = 14, this.iconSize = 34});

  final ArticlesRecord article;
  final double radius;
  final double iconSize;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    final v = article.visual;
    final cat = CategoriesRecord.known[article.categoryId?.id];
    final placeholder = DecoratedBox(
      decoration: BoxDecoration(
        gradient: LinearGradient(colors: [p.surface2, p.card], begin: Alignment.topLeft, end: Alignment.bottomRight),
      ),
      child: Center(
        child: Icon(iconForCategory(cat?.iconName), size: iconSize, color: p.accentLight.withValues(alpha: 0.7)),
      ),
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
              // 1.1.2: küçük resimde etiket yok (profesyonel düzen); "Temsili görsel" ve fotoğraf hakkı haber
              // detayında, fotoğrafın altındaki künye satırında yazar.
            ),
        ],
      ),
    );
  }
}

// 1.1.2: kartta yayıncı adı yok (olay birden çok kaynaktan derlendi); kaynak haber detayında "Daha fazlası için"
String _meta(S s, ArticlesRecord a, {int onem = 0}) => [
  if ((a.brief?.sourceCount ?? 0) >= 2)
    s.verifiedInSources(a.brief!.sourceCount)
  else if (!a.verified && a.sourceName.isNotEmpty)
    a.sourceName,
  if (onem > 0) '${s.importance} $onem',
].join('  •  ');

/// Bölüm başlığı: solda mavi çizgi, büyük başlık + açıklama, sağda "Tümü →".
class PremiumSectionHeader extends StatelessWidget {
  const PremiumSectionHeader({super.key, required this.title, this.subtitle, this.kicker, this.onSeeAll});

  final String title;
  final String? subtitle;

  /// Başlığın üstündeki küçük etiket (ör. "SENİN İÇİN").
  final String? kicker;
  final VoidCallback? onSeeAll;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    final s = S.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(14, 22, 14, 10),
      child: Row(
        children: [
          Container(
            width: 4,
            height: subtitle == null && kicker == null ? 26 : 44,
            decoration: BoxDecoration(color: p.accent, borderRadius: BorderRadius.circular(2)),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (kicker != null)
                  Text(
                    s.upper(kicker!),
                    style: TextStyle(
                      color: p.accentLight,
                      fontSize: 12.5,
                      fontWeight: FontWeight.w800,
                      letterSpacing: 1.0,
                    ),
                  ),
                Text(
                  title,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(color: p.text, fontSize: 26, fontWeight: FontWeight.w800, height: 1.15),
                ),
                if (subtitle != null)
                  Text(
                    subtitle!,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(color: p.text2, fontSize: 14.5),
                  ),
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
                      Text(
                        s.all,
                        style: TextStyle(color: p.text, fontWeight: FontWeight.w700, fontSize: 15),
                      ),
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

/// Günün bülteni başlığı (Bugün → Senin İçin): "SENİN İÇİN" etiketi, saat dilimine göre değişen başlık
/// (Sabah / Öğle / Akşam / Gece Bülteni), yapay zekâ editörü açıklaması ve "Tümü →". Dakikada bir dilim denetlenir.
class BulletinHeader extends StatefulWidget {
  const BulletinHeader({super.key, this.now, this.onSeeAll});

  final DateTime? now;
  final VoidCallback? onSeeAll;

  @override
  State<BulletinHeader> createState() => _BulletinHeaderState();
}

class _BulletinHeaderState extends State<BulletinHeader> {
  Timer? _tick;
  late String _slot = heroSceneFor(widget.now ?? DateTime.now());

  @override
  void initState() {
    super.initState();
    if (widget.now == null) {
      _tick = Timer.periodic(const Duration(minutes: 1), (_) {
        final slot = heroSceneFor(DateTime.now());
        if (slot != _slot) setState(() => _slot = slot);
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
    final slot = widget.now == null ? _slot : heroSceneFor(widget.now!);
    return Column(
      key: const ValueKey('bulletin-header'),
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        PremiumSectionHeader(title: s.bulletinTitle(slot), kicker: s.forYouTitle, onSeeAll: widget.onSeeAll),
        Padding(
          padding: const EdgeInsets.fromLTRB(30, 0, 18, 12),
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Padding(
                padding: const EdgeInsets.only(top: 2),
                child: Icon(Icons.auto_awesome, size: 16, color: p.accentLight),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  s.editorPicksDesc,
                  key: const ValueKey('bulletin-desc'),
                  style: TextStyle(color: p.text2, fontSize: 14, height: 1.4),
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }
}

/// "Senin İçin" kartı: solda görsel, sağda kategori · zaman, başlık, kaynak · kaynak sayısı · önem; kaydet ikonu.
/// Tüm haberler (Android): henüz doğrulanmamış güncel haber — yayıncı başlığı, kaynak ve saat. Yayıncı fotoğrafı ve
/// özeti kullanılmaz; dokununca haber kaynağın sayfasında (uygulama içinde) açılır.
class HeadlineCard extends StatelessWidget {
  const HeadlineCard({super.key, required this.article, this.now});

  final ArticlesRecord article;
  final DateTime? now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final a = article;
    final t = now ?? DateTime.now();
    final cat = CategoriesRecord.known[a.labelCategoryIdAt(t)];
    final breaking = a.isFreshBreakingAt(t);
    return Padding(
      padding: const EdgeInsets.fromLTRB(14, 0, 14, 10),
      child: Material(
        color: p.card,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(16),
          side: BorderSide(color: p.border),
        ),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          key: ValueKey('headline-${a.id}'),
          onTap: () => openPublisherPage(context, a.originalUrl, sourceName: a.sourceName, title: a.title, article: a),
          onLongPress: () => showArticleOptions(context, a),
          child: Padding(
            padding: const EdgeInsets.fromLTRB(14, 12, 10, 12),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Container(
                  width: 40,
                  height: 40,
                  decoration: BoxDecoration(
                    color: (breaking ? AppTheme.breaking : p.accent).withValues(alpha: 0.14),
                    borderRadius: BorderRadius.circular(12),
                  ),
                  child: Icon(
                    breaking ? Icons.bolt_rounded : iconForCategory(cat?.iconName),
                    size: 21,
                    color: breaking ? AppTheme.breaking : p.accentLight,
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        [
                          if (breaking) s.breakingShort,
                          a.sourceName,
                          timeAgo(a.breakingAt ?? a.publishedAt, s, now: t),
                        ].where((e) => e.isNotEmpty).join('  •  '),
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: TextStyle(
                          color: breaking ? AppTheme.breaking : p.text2,
                          fontSize: 12.5,
                          fontWeight: FontWeight.w600,
                        ),
                      ),
                      const SizedBox(height: 3),
                      Text(
                        a.title,
                        maxLines: 3,
                        overflow: TextOverflow.ellipsis,
                        style: TextStyle(color: p.text, fontSize: 15.5, fontWeight: FontWeight.w600, height: 1.3),
                      ),
                    ],
                  ),
                ),
                Icon(Icons.open_in_new_rounded, size: 16, color: p.text2),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// Bültenin yapay zekâ özeti (başlığın altında, kartların üstünde).
class BulletinLead extends StatelessWidget {
  const BulletinLead({super.key, required this.text});

  final String text;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    return Padding(
      key: const ValueKey('bulletin-lead'),
      padding: const EdgeInsets.fromLTRB(14, 2, 14, 12),
      child: Container(
        padding: const EdgeInsets.fromLTRB(14, 12, 14, 12),
        decoration: BoxDecoration(
          color: p.accent.withValues(alpha: 0.10),
          borderRadius: BorderRadius.circular(16),
          border: Border.all(color: p.accent.withValues(alpha: 0.25)),
        ),
        child: Text(
          text,
          maxLines: 6,
          overflow: TextOverflow.ellipsis,
          style: TextStyle(color: p.text, fontSize: 15, height: 1.4),
        ),
      ),
    );
  }
}

class ForYouCard extends StatelessWidget {
  const ForYouCard({
    super.key,
    required this.article,
    required this.repository,
    this.onem = 0,
    this.now,
    this.imageRight = false,
    this.summary = '',
  });

  final ArticlesRecord article;

  /// Bülten kartı: başlığın altında yapay zekâ özetinden kısa bölüm (boşsa gösterilmez).
  final String summary;

  /// Kartlar sırayla yer değiştirir: görsel sağda / solda (Bugün → Senin İçin).
  final bool imageRight;
  final NewsRepository repository;
  final int onem;
  final DateTime? now;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final a = article;
    final now = DateTime.now();
    final cat = CategoriesRecord.known[a.labelCategoryIdAt(now)];
    final breaking = a.isFreshBreakingAt(now);
    final catColor = p.accentLight;
    return Padding(
      padding: const EdgeInsets.fromLTRB(14, 0, 14, 12),
      child: Material(
        color: p.card,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(18),
          side: BorderSide(color: p.border),
        ),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          key: ValueKey('for-you-${a.id}'),
          onTap: () => openArticle(context, a, repository: repository),
          // Uzun basış: paylaş, kaynağı gizle, favori… (eski karttaki ⋮ menüsü)
          onLongPress: () => showArticleOptions(context, a),
          child: Padding(
            padding: const EdgeInsets.all(10),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              textDirection: imageRight ? TextDirection.rtl : TextDirection.ltr,
              children: [
                SizedBox(
                  key: ValueKey('for-you-thumb-${a.id}'),
                  width: summary.isEmpty ? 128 : 124,
                  height: summary.isEmpty ? 96 : 150,
                  child: StoryThumb(article: a),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(
                    textDirection: TextDirection.ltr,
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        children: [
                          Icon(
                            breaking ? Icons.bolt_rounded : iconForCategory(cat?.iconName),
                            size: 16,
                            color: catColor,
                          ),
                          const SizedBox(width: 4),
                          Text(
                            breaking ? s.breakingShort : (cat?.localizedName(s.isEnglish) ?? ''),
                            maxLines: 1,
                            style: TextStyle(color: catColor, fontWeight: FontWeight.w700, fontSize: 13.5),
                          ),
                          Expanded(
                            child: Text(
                              '  •  ${timeAgo(a.breakingAt ?? a.publishedAt, s, now: now)}',
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: TextStyle(color: p.text2, fontSize: 13),
                            ),
                          ),
                          _SaveButton(article: a),
                        ],
                      ),
                      Text(
                        a.displayTitle,
                        maxLines: 3,
                        overflow: TextOverflow.ellipsis,
                        style: TextStyle(color: p.text, fontSize: 16.5, fontWeight: FontWeight.w700, height: 1.25),
                      ),
                      if (summary.isNotEmpty) ...[
                        const SizedBox(height: 5),
                        Text(
                          summary,
                          maxLines: 3,
                          overflow: TextOverflow.ellipsis,
                          style: TextStyle(color: p.text2, fontSize: 14, height: 1.32),
                        ),
                      ],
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
            icon: Icon(
              saved ? Icons.bookmark_rounded : Icons.bookmark_border_rounded,
              color: saved ? p.accentLight : p.text,
              size: 24,
            ),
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
        // Alt menü yazıları büyük yazı ayarında birbirine yapışmasın: en çok 1,15 büyür, her etiket kendi alanında küçülür
        child: MediaQuery.withClampedTextScaling(
          maxScaleFactor: 1.15,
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
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 3),
          child: FittedBox(
            fit: BoxFit.scaleDown,
            child: Text(
              item.label,
              maxLines: 1,
              style: TextStyle(color: color, fontSize: 12.5, fontWeight: on ? FontWeight.w700 : FontWeight.w500),
            ),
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
