'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const p = require('../src/x-piyasa');
const h = require('../src/x-haftalik');

const NOW = Date.parse('2026-12-21T06:30:00Z'); // Pazartesi 09:30 TSİ
const market = { items: [{ id: 'usdtry', value: 35.42, change_pct: 0.21 }, { id: 'eurtry', value: 37.1, change_pct: -0.1 }, { id: 'gram_gold', value: 2951, change_pct: 0.8 }] };

function fakeDb(docs) {
  const logs = [];
  return { docs, logs, doc: (k) => ({ get: async () => ({ data: () => docs[k] }), set: async (v) => { docs[k] = { ...(docs[k] || {}), ...v }; } }), collection: () => ({ add: async (v) => logs.push(v) }) };
}

test('piyasa X: metin, etiketler, emoji/bağlantı yok', () => {
  const t = p.marketXText(market, 'acilis', NOW);
  assert.match(t, /^Güne başlarken piyasalar \| 21 Aralık Pazartesi/);
  assert.match(t, /Dolar: 35,42 TL \(▲ %0,21\)/);
  assert.match(t, /#dolar #altın #piyasalar$/);
  assert.ok(t.length <= 280 && !/https?:/.test(t) && !/\p{Extended_Pictographic}/u.test(t));
  assert.match(p.marketXText(market, 'kapanis', NOW), /^Günün kapanışında/);
  assert.equal(p.marketXText({ items: [] }), '');
});

test('piyasa X: aynı oturum günde bir kez, kapatılabilir', async () => {
  const db = fakeDb({ 'app_meta/social': { enabled: true, x_enabled: true }, 'market/latest': market });
  let n = 0; const send = async () => { n += 1; return { via: 'buffer' }; };
  assert.equal((await p.postMarket(db, 'acilis', { now: NOW, send })).status, 'gönderildi');
  assert.equal((await p.postMarket(db, 'acilis', { now: NOW, send })).status, 'zaten gönderildi');
  assert.equal((await p.postMarket(db, 'kapanis', { now: NOW, send })).status, 'gönderildi');
  assert.equal(n, 2);
  db.docs['app_meta/social'].x_piyasa = false;
  assert.equal((await p.postMarket(db, 'acilis', { now: NOW + 86_400_000, send })).status, 'kapalı');
});

test('haftalık dizi: kategori başına en çok 2, sıra kaynak sayısına göre, soru ve etiket sonda', () => {
  const mk = (i, c, k) => ({ id: `${i}`, verified: true, verified_at: NOW - i * 3_600_000, ai_title: `Olay başlığı ${i}`, brief: { n: k, text: `Bu olayın ilk cümlesi yeterince uzun bir açıklamadır ${i}. İkinci.` }, category_id: c });
  const eski = { ...mk(9, 'spor', 99), verified_at: NOW - 9 * 86_400_000 };
  const items = h.pickWeek([mk(1, 'ekonomi', 9), mk(2, 'ekonomi', 8), mk(3, 'ekonomi', 7), mk(4, 'spor', 6), mk(5, 'dunya', 5), eski], NOW);
  assert.deepEqual(items.map((a) => a.id), ['1', '2', '4', '5']);
  const t = h.weekTweets(items, NOW);
  assert.equal(t.length, 6);
  assert.match(t[0], /^1\/6 Haftanın 4 olayı/);
  assert.match(t[5], /\?[\s\S]*#haftanınözeti #gündem$/);
  assert.ok(t.every((x) => x.length <= 280 && !/https?:/.test(x)));
  assert.deepEqual(h.weekTweets(items.slice(0, 2), NOW), []);
});

test('paylaşım sayfası: yalnız doğrulanmış olay, kaçışlı HTML, OG etiketleri', () => {
  const { renderPage } = require('../src/haber-sayfa');
  assert.equal(renderPage('a', { verified: false, ai_title: 'X', brief: { text: 'y' } }), null);
  const h = renderPage('a1', { verified: true, ai_title: 'Başlık <b>', brief: { text: 'Özet metni.', points: ['Nokta'], why: 'Neden', n: 4, srcs: ['AA', 'TRT'] }, visual: { url: 'https://img/x.jpg', credit: 'Foto', license: 'CC BY', rep: true } });
  assert.match(h, /<h1>Başlık &lt;b&gt;<\/h1>/);
  assert.match(h, /og:image" content="https:\/\/img\/x\.jpg"/);
  assert.match(h, /4 yayıncıda yer aldı/);
  assert.match(h, /Temsili görsel/);
  assert.match(h, /href="\/indir"/);
  assert.match(h, /href="\/tema\.css"/); // uygulama renkleri ortak dosyadan
  assert.ok(!/<script(?! type="application\/ld\+json")/i.test(h)); // yalnız yapılandırılmış veri; çalışan betik yok
  assert.ok(!/Başlık <b>/.test(h));
  const k = renderPage('a2', { verified: true, ai_title: 'Başlık', brief: { text: 'Özet.' }, visual: { url: 'https://img/k.png', kind: 'kart' } });
  assert.match(k, /og:image" content="https:\/\/img\/k\.png"/); // paylaşım önizlemesinde kalır
  assert.ok(!/<img class="v"/.test(k)); // sayfada başlığı tekrar etmez
});

test('ölçüm: metinden tür; varsayılan 4 hafta üst üste zayıf tür öneri listesine girer; yorum listesi', () => {
  const perf = require('../src/performans');
  assert.equal(perf.textTur('GELİŞME | Patlamada 3 ölü'), 'gelisme');
  assert.equal(perf.textTur('1/6 Google araştırmacısı istifa etti'), 'dizi');
  assert.equal(perf.textTur('1/7 Haftanın 5 olayı | 14 – 20 Aralık'), 'haftalik');
  assert.equal(perf.textTur('Akşam Akışı | 18 Aralık'), 'akis');
  assert.equal(perf.textTur('Güne başlarken piyasalar | 19 Aralık'), 'piyasa');
  const sum = { n: 10, total: { gosterim: 1000 }, byTur: { dizi: { n: 4, ort: 8 }, son_dakika: { n: 6, ort: 10 }, akis: { n: 3, ort: 90 } } };
  const w1 = perf.zayifTurler(sum, {});
  assert.deepEqual(w1.zayif, { dizi: 1 });
  assert.equal(w1.kapat.length, 0, 'ilk hafta yalnız işaret');
  assert.equal(perf.zayifTurler(sum, w1.zayif).kapat.length, 0, '2. hafta: henüz öneri yok (4 hafta)');
  assert.equal(perf.zayifTurler(sum, { dizi: 3 }).kapat.length, 1, '4. hafta: öneri');
  const w2 = perf.zayifTurler(sum, w1.zayif, { hafta: 2 });
  assert.deepEqual(w2.kapat, [{ tur: 'dizi', ayar: 'flood_enabled' }]);
  assert.ok(!w2.kapat.some((k) => k.tur === 'son_dakika'), 'son dakika asla kapatılmaz');
  const { yorumText } = require('../src/x-yorum');
  const posts = [{ text: 'A\nx', externalLink: 'https://x.com/a/status/1', metrics: [{ type: 'comments', value: 2 }, { type: 'impressions', value: 50 }] },
    { text: 'B', metrics: [{ type: 'comments', value: 0 }] }];
  const t = yorumText(posts, perf);
  assert.match(t, /2 yorum · 50 gösterim — A/);
  assert.ok(!/— B/.test(t));
  assert.equal(yorumText([posts[1]], perf), '');
});

test('piyasa alarmı: sert hareket ya da 14 günlük rekor; 3 saat bekleme', () => {
  const { marketAlerts } = require('../src/x-piyasa');
  const NOW = Date.parse('2026-12-20T20:00:00Z');
  const items = [{ id: 'gram_gold', value: 6029.72, change_pct: -1.6 }, { id: 'usdtry', value: 51.32, change_pct: 0.04 }];
  const a = marketAlerts(items, {}, {}, NOW);
  assert.equal(a.length, 1);
  assert.match(a[0].text, /^PİYASA \| Gram altın sert düştü: 6\.029,72 TL · Günlük: %1,60 düşüş/);
  assert.equal(marketAlerts(items, {}, { son: { [a[0].key]: NOW - 60 * 60_000 } }, NOW).length, 0, '3 saat bekleme');
  const series = { usdtry: Array.from({ length: 30 }, (_, i) => ({ t: NOW - i * 3_600_000, v: 51 })) };
  const r = marketAlerts([{ id: 'usdtry', value: 51.5, change_pct: 0.3 }], series, {}, NOW);
  assert.equal(r[0].tur, 'rekor');
  assert.match(r[0].text, /Dolar son 14 günün zirvesinde/);
});
