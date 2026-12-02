import 'package:flutter/material.dart';

import '../app_settings.dart';
import '../data/cities.dart';
import '../l10n/app_strings.dart';
import '../services/weather_service.dart';
import '../utils/search_text.dart';
import '../widgets/responsive.dart';

/// İl seçimi (yerel haberler). Konum izni verilmişse hava servisinin bulduğu il önerilir; yoksa elle seçilir.
/// Seçim yalnızca cihazda saklanır.
class CityPickerPage extends StatefulWidget {
  const CityPickerPage({super.key, required this.settings});

  final AppSettings settings;

  static Route<void> route(AppSettings settings) =>
      MaterialPageRoute<void>(builder: (_) => CityPickerPage(settings: settings));

  @override
  State<CityPickerPage> createState() => _CityPickerPageState();
}

/// Hava servisinin yer adından il kimliği ("İzmir" → "izmir"); bulunamazsa boş.
String cityFromPlace(String place) {
  final folded = ' ${foldForSearch(place)} ';
  for (final (id, _) in turkishCities) {
    if (folded.contains(' $id ')) return id;
  }
  return '';
}

class _CityPickerPageState extends State<CityPickerPage> {
  String _filter = '';
  String _suggested = '';

  @override
  void initState() {
    super.initState();
    if (widget.settings.weatherEnabled) {
      WeatherService.shared
          .current()
          .then((w) {
            final id = w == null ? '' : cityFromPlace(w.place);
            if (mounted && id.isNotEmpty) setState(() => _suggested = id);
          })
          .catchError((Object _) {});
    }
  }

  Future<void> _choose(String id) async {
    await widget.settings.setCity(id);
    if (mounted) Navigator.of(context).pop();
  }

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final current = widget.settings.city;
    final q = foldForSearch(_filter);
    final list = [for (final c in turkishCities) if (q.isEmpty || foldForSearch(c.$2).contains(q)) c];
    return Scaffold(
      appBar: AppBar(title: Text(s.chooseCityTitle)),
      body: ReadableWidth(
        child: Column(
          children: [
            Padding(
              padding: const EdgeInsets.fromLTRB(16, 4, 16, 8),
              child: TextField(
                key: const ValueKey('city-search'),
                onChanged: (v) => setState(() => _filter = v),
                decoration: InputDecoration(
                  hintText: s.searchCity,
                  prefixIcon: const Icon(Icons.search_rounded),
                  filled: true,
                  border: OutlineInputBorder(borderRadius: BorderRadius.circular(14), borderSide: BorderSide.none),
                ),
              ),
            ),
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 20),
              child: Text(s.cityPrivacy, style: Theme.of(context).textTheme.bodySmall),
            ),
            Expanded(
              child: ListView(
                children: [
                  if (_suggested.isNotEmpty && _filter.isEmpty)
                    ListTile(
                      leading: const Icon(Icons.my_location_rounded),
                      title: Text(cityName(_suggested)),
                      subtitle: Text(s.fromYourLocation),
                      onTap: () => _choose(_suggested),
                    ),
                  if (current.isNotEmpty && _filter.isEmpty)
                    ListTile(
                      leading: const Icon(Icons.location_off_outlined),
                      title: Text(s.clearCity),
                      onTap: () => _choose(''),
                    ),
                  for (final (id, name) in list)
                    ListTile(
                      key: ValueKey('city-$id'),
                      title: Text(name),
                      trailing: id == current ? const Icon(Icons.check_rounded) : null,
                      onTap: () => _choose(id),
                    ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}
