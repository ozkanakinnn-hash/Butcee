import 'package:flutter/material.dart';

import '../app_settings.dart';
import '../backend/news_repository.dart';
import '../backend/remote_config.dart';
import '../backend/schema/extra_records.dart';
import '../data/cities.dart';
import '../l10n/app_strings.dart';
import '../services/weather_service.dart';
import '../theme.dart';
import 'market_panel.dart' show formatTr;

/// Kullanıcının havası: konum izni varsa bulunduğu yer, yoksa seçtiği ilin merkezi. İkisi de yoksa null.
Future<Weather?> homeWeather(AppSettings settings, Locale locale) async {
  if (!settings.weatherEnabled) return null;
  final city = settings.city;
  final center = cityCenters[city];
  try {
    final here = await WeatherService.shared.current(locale: locale);
    if (here != null) return here;
  } catch (_) {} // konum alınamadı → seçilen il
  if (center == null) return null;
  try {
    return await WeatherService.shared.forCity(city, cityName(city), center);
  } catch (_) {
    return null;
  }
}

/// Bugün'ün üstünde tek satır veri şeridi: "İstanbul 19°   Dolar 51,55 %0,08   Gram altın 6.029 −%0,11".
/// Dokununca Canlı Takip'te ilgili bölüm açılır. Verisi olmayan parça yer kaplamaz.
class DataStrip extends StatefulWidget {
  const DataStrip({super.key, required this.settings, required this.repository, this.onOpen});

  final AppSettings settings;
  final NewsRepository repository;

  /// 'weather' ya da 'markets'.
  final void Function(String section)? onOpen;

  @override
  State<DataStrip> createState() => _DataStripState();
}

class _DataStripState extends State<DataStrip> {
  late final Stream<MarketSnapshot?> _market = widget.repository.watchMarket();
  Future<Weather?>? _weather;
  String _key = '';

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final p = HaberPalette.of(context);
    final key = '${widget.settings.weatherEnabled}/${widget.settings.city}';
    if (_weather == null || key != _key) {
      _key = key;
      _weather = homeWeather(widget.settings, Localizations.localeOf(context));
    }
    Widget part(String section, List<InlineSpan> spans) => InkWell(
      onTap: widget.onOpen == null ? null : () => widget.onOpen!(section),
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: 12, horizontal: 9),
        child: Text.rich(
          TextSpan(children: spans),
          maxLines: 1,
          style: TextStyle(color: p.text2, fontSize: 13.5),
        ),
      ),
    );
    TextSpan strong(String v) => TextSpan(
      text: v,
      style: TextStyle(color: p.text, fontWeight: FontWeight.w500),
    );
    return StreamBuilder<MarketSnapshot?>(
      stream: RemoteConfigService.instance.value.showMarket ? _market : null,
      builder: (context, ms) => FutureBuilder<Weather?>(
        future: _weather,
        builder: (context, ws) {
          final w = ws.data;
          final parts = [
            if (w != null) part('weather', [TextSpan(text: w.place.isEmpty ? s.weatherShort : w.place), const TextSpan(text: ' '), strong('${w.temperature.round()}°')]),
            for (final id in const ['usdtry', 'gram_gold'])
              for (final it in ms.data?.items ?? const <MarketItem>[])
                if (it.id == id)
                  part('markets', [
                    TextSpan(text: '${it.label} '),
                    strong(marketValue(it)),
                    if (it.changePct != null)
                      TextSpan(
                        text: ' ${marketChange(it.changePct!)}',
                        style: TextStyle(color: changeColor(p, it.changePct!)),
                      ),
                  ]),
          ];
          if (parts.isEmpty) return const SizedBox.shrink();
          return ColoredBox(
            key: const ValueKey('data-strip'),
            color: p.card,
            child: LayoutBuilder(
              builder: (context, box) => SingleChildScrollView(
                scrollDirection: Axis.horizontal,
                child: ConstrainedBox(
                  constraints: BoxConstraints(minWidth: box.maxWidth),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 9),
                    child: Row(
                      mainAxisAlignment: parts.length > 1 ? MainAxisAlignment.spaceBetween : MainAxisAlignment.start,
                      children: parts,
                    ),
                  ),
                ),
              ),
            ),
          );
        },
      ),
    );
  }
}

/// "51,55" (döviz) / "6.029" (altın).
String marketValue(MarketItem it) => formatTr(it.value, it.value >= 1000 ? 0 : 2);

/// "%0,08" / "−%0,11".
String marketChange(double pct) => '${pct < 0 ? '−' : ''}%${formatTr(pct.abs(), 2)}';

Color changeColor(HaberPalette p, double pct) => pct > 0 ? p.up : (pct < 0 ? p.down : p.text2);
