/// Arama metnini sadeleştirir — sunucudaki `foldForSearch` (firebase/functions/src/text.js) ile AYNI kurallar:
/// İ/I → i, küçük harf, ç→c ğ→g ı→i ö→o ş→s ü→u (â î û dahil), harf/rakam dışı → boşluk.
String foldForSearch(String text) {
  const map = {
    'ç': 'c',
    'ğ': 'g',
    'ı': 'i',
    'ö': 'o',
    'ş': 's',
    'ü': 'u',
    'â': 'a',
    'î': 'i',
    'û': 'u',
    'é': 'e',
    'è': 'e',
    'ê': 'e',
    'ë': 'e',
    'á': 'a',
    'à': 'a',
    'ä': 'a',
    'í': 'i',
    'ó': 'o',
    'ô': 'o',
    'ú': 'u',
    'ñ': 'n',
  };
  final lower = text.replaceAll('İ', 'i').replaceAll('I', 'i').toLowerCase();
  final buf = StringBuffer();
  for (final ch in lower.split('')) {
    buf.write(map[ch] ?? ch);
  }
  return buf.toString().replaceAll(RegExp(r'[^a-z0-9]+'), ' ').trim();
}

/// Sunucu kelimelerin 3..10 harflik ön eklerini saklar.
const searchPrefixMax = 10;

/// Sorgudan Firestore'a gönderilecek anahtar (en uzun kelimenin ilk 10 harfi) ve
/// istemcide süzülecek tüm kelimeler. Anahtar 3 harften kısaysa null.
({String key, List<String> words})? searchPlan(String query) {
  final words = foldForSearch(query).split(' ').where((w) => w.length >= 3).toList();
  if (words.isEmpty) return null;
  final longest = words.reduce((a, b) => b.length > a.length ? b : a);
  final key = longest.length > searchPrefixMax ? longest.substring(0, searchPrefixMax) : longest;
  return (key: key, words: words);
}

/// Benzer haber aramak için başlığın en ayırt edici kelimesi: önce özel isimler (büyük harfle başlayan,
/// ilk kelime olmayan; kesme işaretinden sonrası atılır: "İzmir'de" → "izmir"), yoksa en uzun kelime.
/// Uygun kelime yoksa null.
String? relatedKeyword(String title) {
  const stop = {
    'son',
    'dakika',
    'flas',
    'gelisme',
    'aciklama',
    'acikladi',
    'icin',
    'olarak',
    'sonra',
    'kadar',
    'ilgili',
  };
  final tokens = title.split(RegExp(r'\s+')).where((t) => t.isNotEmpty).toList();
  String clean(String t) => foldForSearch(t.split(RegExp("['’]")).first);
  bool ok(String w) => w.length >= 4 && !stop.contains(w) && !RegExp(r'^\d+$').hasMatch(w) && !w.contains(' ');
  final proper = <String>[];
  for (var i = 1; i < tokens.length; i++) {
    final t = tokens[i];
    final first = t.characters0;
    if (first.isNotEmpty && first.toUpperCase() == first && first.toLowerCase() != first) {
      final w = clean(t);
      if (ok(w)) proper.add(w);
    }
  }
  if (proper.isNotEmpty) return proper.reduce((a, b) => b.length > a.length ? b : a);
  final words = tokens.map(clean).where(ok).toList();
  if (words.isEmpty) return null;
  final best = words.reduce((a, b) => b.length > a.length ? b : a);
  return best.length >= 5 ? best : null;
}

extension on String {
  String get characters0 => isEmpty ? '' : substring(0, 1);
}
