'use strict';

/**
 * Yerel haberler: başlık + özetten 81 il tespiti (uygulamadaki "Yerel" bölümü için `articles.cities`).
 * - Kimlikler sadeleştirilmiş ad: "izmir", "kahramanmaras", "sanliurfa"…
 * - Ek almış hâller ("İzmir'de", "Ankara'nın") katlamadan sonra ayrı kelime olur ("izmir de") → kelime eşleşmesi yeter.
 * - Gündelik kelimeyle karışan iller (Ordu=ordu/askerî birlik, Aydın, Van, Batman, Tokat, Ağrı, Muş, Kars, Bolu,
 *   Sinop yerine kesin değil; yalnızca Ordu…) YALNIZCA büyük harfle ve kesme işaretli ya da kalıp hâlinde
 *   ("Van'da", "Van Gölü", "Aydın ili") sayılır.
 * - Kaynağa `sources.city` yazılırsa (yerel gazete) o kaynağın tüm haberleri o ile sayılır.
 */

const { foldForSearch } = require('./text');

// [kimlik, görünen ad, ek arama kelimeleri]
const CITIES = [
  ['adana', 'Adana'], ['adiyaman', 'Adıyaman'], ['afyonkarahisar', 'Afyonkarahisar', ['afyon']], ['agri', 'Ağrı'],
  ['amasya', 'Amasya'], ['ankara', 'Ankara'], ['antalya', 'Antalya'], ['artvin', 'Artvin'], ['aydin', 'Aydın'],
  ['balikesir', 'Balıkesir'], ['bilecik', 'Bilecik'], ['bingol', 'Bingöl'], ['bitlis', 'Bitlis'], ['bolu', 'Bolu'],
  ['burdur', 'Burdur'], ['bursa', 'Bursa'], ['canakkale', 'Çanakkale'], ['cankiri', 'Çankırı'], ['corum', 'Çorum'],
  ['denizli', 'Denizli'], ['diyarbakir', 'Diyarbakır'], ['edirne', 'Edirne'], ['elazig', 'Elazığ'],
  ['erzincan', 'Erzincan'], ['erzurum', 'Erzurum'], ['eskisehir', 'Eskişehir'], ['gaziantep', 'Gaziantep'],
  ['giresun', 'Giresun'], ['gumushane', 'Gümüşhane'], ['hakkari', 'Hakkari'], ['hatay', 'Hatay'],
  ['isparta', 'Isparta'], ['mersin', 'Mersin'], ['istanbul', 'İstanbul'], ['izmir', 'İzmir'], ['kars', 'Kars'],
  ['kastamonu', 'Kastamonu'], ['kayseri', 'Kayseri'], ['kirklareli', 'Kırklareli'], ['kirsehir', 'Kırşehir'],
  ['kocaeli', 'Kocaeli', ['izmit']], ['konya', 'Konya'], ['kutahya', 'Kütahya'], ['malatya', 'Malatya'],
  ['manisa', 'Manisa'], ['kahramanmaras', 'Kahramanmaraş'], ['mardin', 'Mardin'], ['mugla', 'Muğla'], ['mus', 'Muş'],
  ['nevsehir', 'Nevşehir'], ['nigde', 'Niğde'], ['ordu', 'Ordu'], ['rize', 'Rize'], ['sakarya', 'Sakarya', ['adapazari']],
  ['samsun', 'Samsun'], ['siirt', 'Siirt'], ['sinop', 'Sinop'], ['sivas', 'Sivas'], ['tekirdag', 'Tekirdağ'],
  ['tokat', 'Tokat'], ['trabzon', 'Trabzon'], ['tunceli', 'Tunceli'], ['sanliurfa', 'Şanlıurfa', ['urfa']],
  ['usak', 'Uşak'], ['van', 'Van'], ['yozgat', 'Yozgat'], ['zonguldak', 'Zonguldak'], ['aksaray', 'Aksaray'],
  ['bayburt', 'Bayburt'], ['karaman', 'Karaman'], ['kirikkale', 'Kırıkkale'], ['batman', 'Batman'],
  ['sirnak', 'Şırnak'], ['bartin', 'Bartın'], ['ardahan', 'Ardahan'], ['igdir', 'Iğdır'], ['yalova', 'Yalova'],
  ['karabuk', 'Karabük'], ['kilis', 'Kilis'], ['osmaniye', 'Osmaniye'], ['duzce', 'Düzce'],
];

/** Gündelik kelimeyle karışabilen iller: yalnızca kesin kalıpla. */
const STRICT = new Set(['ordu', 'aydin', 'van', 'batman', 'tokat', 'agri', 'mus', 'kars', 'bolu', 'sinop', 'rize', 'kilis']);

const NAME = Object.fromEntries(CITIES.map(([id, name]) => [id, name]));

function escapeRe(s) { return s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'); }

// Kesin kalıp: büyük harfle başlayan ad + kesme işareti (Van'da) ya da "Van Gölü", "Aydın ili/valiliği/merkezli".
const STRICT_RE = Object.fromEntries(CITIES.filter(([id]) => STRICT.has(id)).map(([id, name]) => [
  id,
  new RegExp(`(^|[^\\p{L}])${escapeRe(name)}(['’]\\p{L}+|\\s+(Gölü|ili|ilinde|Valiliği|valiliği|merkezli|Belediyesi|Büyükşehir|Üniversitesi))`, 'u'),
]));

/**
 * @param {string} text başlık + özet
 * @returns {string[]} il kimlikleri (en fazla 3, metinde geçiş sırasıyla)
 */
function detectCities(text) {
  const raw = String(text || '');
  const folded = ` ${foldForSearch(raw)} `;
  const found = [];
  for (const [id, , extra = []] of CITIES) {
    if (STRICT.has(id)) {
      if (!STRICT_RE[id].test(raw)) continue;
    } else if (![id, ...extra].some((w) => folded.includes(` ${w} `))) {
      continue;
    }
    const pos = Math.min(...[id, ...extra].map((w) => { const i = folded.indexOf(` ${w} `); return i < 0 ? 1e9 : i; }));
    found.push([pos, id]);
  }
  return found.sort((a, b) => a[0] - b[0]).map(([, id]) => id).slice(0, 3);
}

/** Haber için il listesi: kaynak bir ile aitse o il başta. */
function citiesFor({ title = '', summary = '', sourceCity = '' } = {}) {
  const list = detectCities(`${title} ${summary}`);
  const own = NAME[sourceCity] ? [sourceCity] : [];
  return [...new Set([...own, ...list])].slice(0, 3);
}

module.exports = { detectCities, citiesFor, CITIES, NAME };
