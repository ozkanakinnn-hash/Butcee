import 'package:flutter_test/flutter_test.dart';
import 'package:haber_akisi/services/news_widget.dart';

void main() {
  test('Android widget alt satırı: son deprem ve piyasa', () {
    final now = DateTime(2026, 12, 8, 15);
    final line = widgetExtraLine({
      'quake': {'m': 3.4, 'p': 'Gökçeada açıkları', 'at': now.subtract(const Duration(minutes: 70)).millisecondsSinceEpoch},
      'market': {'usdtry': {'v': 42.185}, 'gram_gold': {'v': 5612.4}},
    }, now: now);
    expect(line, 'Deprem 3,4 · Gökçeada açıkları (1 sa önce) · Dolar 42,19 · Gram altın 5.612');
    expect(widgetExtraLine({}), '');
  });
}
