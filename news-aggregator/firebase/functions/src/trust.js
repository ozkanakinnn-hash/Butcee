'use strict';

/**
 * Kaynak güven puanı (Faz 2): 3 = ajans / kamu yayıncısı / uluslararası kamu yayıncısı / resmi,
 * 2 = ulusal ana akım ve ekonomi yayınları (varsayılan), 1 = niş, tık odaklı ya da tek konu siteleri.
 * Firestore'a yazılmaz; `app_meta/ai.guven` ({ "Kaynak Adı": 1|2|3 }) ile uzaktan değiştirilebilir.
 * Kullanım: tek kaynaklı + güveni 1 olan haber otomatik yayımlanmaz; sıralamada eşitlik bozucu; Gemini'ye bilgi.
 */

const { fold } = require('./quiet-hours');

const BASE = {
  'anadolu ajansi': 3, 'trt haber': 3, 'bbc turkce': 3, 'resmi gazete': 3, 'dw turkce': 3, 'euronews': 3,
  // Ajanslar ve uluslararası kamu yayıncıları (Aralık 2026: ileride eklenecek kaynaklar için)
  'trt spor': 3, dha: 3, 'demiroren haber ajansi': 3, iha: 3, 'ihlas haber ajansi': 3, 'anka haber ajansi': 3,
  reuters: 3, afp: 3, 'voa turkce': 3, 'sputnik turkiye': 2,
  ntv: 2, 'ntv spor': 2, hurriyet: 2, haberturk: 2, 'cnn turk': 2, 'bloomberg ht': 2, dunya: 2, ekonomim: 2, sabah: 2,
  milliyet: 2, 'evrim agaci': 2, 'savunma sanayii': 2, 'defence turkey': 2, 'motorsport.com': 2, webrazzi: 2,
  fanatik: 1, 'a spor': 1, 'para analiz': 1, 'memurlar.net': 1, 'btc haber': 1, kriptokoin: 1, 'shiftdelete.net': 1,
  webtekno: 1, donanimhaber: 1, oyungezer: 1,
  // 29 Kasım 2026 yeni (niş) kaynaklar
  'koin bulteni': 1, "merlin'in kazani": 1, 'yesil gazete': 1, 'havayolu 101': 1,
};

/**
 * Kategoriye göre güven: uzman yayınlar kendi alanında ana akım sayılır (ör. teknoloji haberinde Webtekno 2).
 * Böylece teknoloji / kripto / spor olayları da bağımsız teyitle doğrulanmış sayılabilir; başka kategoride niş kalırlar.
 */
const CATEGORY_TRUST = {
  teknoloji: { 'shiftdelete.net': 2, webtekno: 2, donanimhaber: 2, oyungezer: 2 },
  kripto: { 'koin bulteni': 2, 'btc haber': 2, kriptokoin: 2 },
  spor: { 'a spor': 2, fanatik: 2 },
  futbol: { 'a spor': 2, fanatik: 2 },
  basketbol: { 'a spor': 2, fanatik: 2 },
};

/**
 * Medya grupları: aynı grubun yayınları BAĞIMSIZ teyit sayılmaz (ör. Hürriyet + CNN Türk = 1 teyit).
 * Listede olmayan her yayın kendi grubudur.
 */
const GROUPS = {
  hurriyet: 'demiroren', 'cnn turk': 'demiroren', milliyet: 'demiroren', fanatik: 'demiroren', posta: 'demiroren',
  dha: 'demiroren', 'demiroren haber ajansi': 'demiroren',
  sabah: 'turkuvaz', 'sabah spor': 'turkuvaz', 'a spor': 'turkuvaz', 'a haber': 'turkuvaz', takvim: 'turkuvaz', 'yeni asir': 'turkuvaz',
  ntv: 'ntv', 'ntv spor': 'ntv',
  'trt haber': 'trt', 'trt spor': 'trt',
  haberturk: 'ciner', 'bloomberg ht': 'ciner',
  iha: 'ihlas', 'ihlas haber ajansi': 'ihlas', 'turkiye gazetesi': 'ihlas',
};

/** Yayının medya grubu (yoksa kendi adı). */
function groupOf(name) {
  const k = fold(name || '');
  return GROUPS[k] || k;
}

let overrides = {};
/** app_meta/ai.guven ile gelen uzaktan ayarları uygular (çağıran okur ve verir). */
function setOverrides(map) {
  overrides = Object.fromEntries(Object.entries(map || {}).map(([k, v]) => [fold(k), Number(v)]));
}

function trustOf(name, cat = '') {
  const k = fold(name || '');
  if (k in overrides) return overrides[k];
  const byCat = CATEGORY_TRUST[cat] && CATEGORY_TRUST[cat][k];
  if (byCat !== undefined) return byCat;
  return BASE[k] ?? 2;
}

/** Hikâyenin güveni: en yüksek kaynak ve toplam (saf fonksiyon; kategoriye göre güven uygulanır). */
function storyTrust(story) {
  const vals = (story.srcs || []).map((n) => trustOf(n, story.cat || ''));
  return { max: vals.length ? Math.max(...vals) : 0, sum: vals.reduce((a, b) => a + b, 0) };
}

/** Gündem hızı: son `windowMs` içinde habere katılan yayıncı sayısı (seen = yayın zamanları). */
function velocity(story, now = Date.now(), windowMs = 60 * 60_000) {
  return (story.seen || []).filter((t) => now - t <= windowMs).length;
}

const NUM_NOUNS = 'kisi|olu|yarali|supheli|gozalti|tutuklama|arac|bina|ev|asker|polis|milyon|milyar|bin|yuzde|puan|buyuklugunde|derece|gol|yil|ay|gun';
const NUM_RE = new RegExp(`(\\d+(?:[.,]\\d+)?)\\s*(${NUM_NOUNS})`, 'g');

/** Başlık/özetteki "sayı + birim" çiftleri (çelişki tespiti için). */
function extractNums(text) {
  const out = [];
  for (const m of fold(text || '').matchAll(NUM_RE)) out.push([m[2], m[1].replace(',', '.')]);
  return out;
}

/** Aynı birim için farklı sayılar → çelişki (ya da güncelleme). { birim: [değerler] } (saf fonksiyon) */
function conflicts(nums = {}) {
  return Object.fromEntries(Object.entries(nums).filter(([, v]) => Array.isArray(v) && v.length > 1));
}

module.exports = { trustOf, groupOf, storyTrust, velocity, extractNums, conflicts, setOverrides, BASE, GROUPS, CATEGORY_TRUST };
