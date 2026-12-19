import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/services/news_widget.dart';

void main() {
  final now = DateTime(2026, 12, 19, 18);
  test('deprem widget alanları', () {
    final w = {
      'quake': {
        'm': 4.2,
        'p': 'Sındırgı (Balıkesir)',
        'at': now.subtract(const Duration(minutes: 12)).millisecondsSinceEpoch,
        'd': 7,
      },
      'quakes24': 5,
    };
    final f = quakeWidgetFields(w, now: now);
    expect(f['q_mag'], '4,2');
    expect(f['q_place'], 'Sındırgı (Balıkesir)');
    expect(f['q_meta'], '12 dk önce · 7 km derinlik · Son 24 saatte 5 deprem');
    expect(quakeWidgetFields({}, now: now)['q_mag'], '–');
  });

  test('piyasa widget alanları', () {
    final f = marketWidgetFields({
      'market': {
        'usdtry': {'v': 35.4231, 'c': 0.21},
        'eurtry': {'v': 37.1, 'c': -0.1},
        'gram_gold': {'v': 3012.4, 'c': null},
      },
    });
    expect(f['m_usd'], 'Dolar  35,42 ₺  ▲ %0,21');
    expect(f['m_eur'], 'Euro  37,10 ₺  ▼ %0,10');
    expect(f['m_gold'], 'Gram altın  3.012 ₺');
  });
}
