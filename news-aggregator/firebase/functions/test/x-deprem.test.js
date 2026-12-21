'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const x = require('../src/x-deprem');
const { aiFields, xText } = require('../src/make');

test('deprem X metni: il eki, etiketler, ≤280, emoji/bağlantı yok', () => {
  const t = x.quakeXText({ mag: 4.83, place: 'Battalgazi (Malatya)', depth: 7.2, time_ms: Date.parse('2026-12-19T12:00:00Z'), source: 'AFAD' });
  assert.match(t, /^SON DAKİKA \| Malatya'da 4,8 büyüklüğünde deprem/);
  assert.match(t, /#deprem #Malatya #sondakika$/);
  assert.ok(t.length <= 280 && !/https?:/.test(t) && !/\p{Extended_Pictographic}/u.test(t));
  assert.match(x.quakeXText({ mag: 5, place: 'Kahramanmaraş', time_ms: 0, source: 'AFAD' }), /Kahramanmaraş'ta/);
  assert.match(x.quakeXText({ mag: 5, place: 'Ege Denizi', time_ms: 0, source: 'EMSC' }), /Ege Denizi'nde/);
});

test('deprem X: eşik, kapatma ve tek gönderim', async () => {
  const docs = { 'app_meta/social': { enabled: true, x_enabled: true } };
  const db = { doc: (p) => ({ get: async () => ({ data: () => docs[p] }), set: async (v) => { docs[p] = { ...(docs[p] || {}), ...v }; } }), collection: () => ({ add: async () => {} }) };
  const sent = [];
  const send = async (_db, _c, payload) => { sent.push(payload); return { via: 'buffer' }; };
  const r = await x.postQuakes(db, [{ id: 'a', mag: 4.9, place: 'Merkez (Van)', time_ms: 0 }, { id: 'b', mag: 3.9, place: 'Van', time_ms: 0 }], { send, cardFn: async () => 'kart' });
  assert.equal(r.sent, 1);
  assert.equal(sent[0].gorsel_kart, 'kart');
  assert.ok(docs['notify_state/x_deprem'].last_at);
  docs['app_meta/social'].x_deprem = false;
  assert.equal((await x.postQuakes(db, [{ id: 'c', mag: 6, place: 'Van', time_ms: 0 }], { send })).status, 'kapalı');
});

test('X tek haber: doğrulanmış olayda AI başlık ve tek cümle özet', () => {
  assert.deepEqual(aiFields({ verified: false, ai_title: 'A' }), { title: '', ozet1: '', photoUrl: '', credit: '' });
  const f = aiFields({ verified: true, ai_title: 'Yeni başlık', brief: { text: 'Bu birinci cümledir ve yeterince uzundur. İkinci cümle.' } });
  assert.equal(f.ozet1, 'Bu birinci cümledir ve yeterince uzundur.');
  const t = xText({ title: f.title, ozet1: f.ozet1, source: 'AA', srcs: [1, 2], cat: 'gundem' });
  assert.match(t, /^Yeni başlık\n\nBu birinci cümledir/);
});

test('AI başlık cümle düzeni: özel adlar ve kısaltmalar korunur', () => {
  const { sentenceCaseTr } = require('../src/text');
  assert.equal(sentenceCaseTr('Çevre Koruma Bütçesi 5 Yılda 9 Katına Çıktı', ["Türkiye'de çevre koruma harcamaları 5 yılda 9 katına çıktı"]), 'Çevre koruma bütçesi 5 yılda 9 katına çıktı');
  assert.equal(sentenceCaseTr("MHP'nin Kongresi 7 Şubat'ta Yapılacak Dedi", []), "MHP'nin kongresi 7 Şubat'ta yapılacak dedi");
  assert.equal(sentenceCaseTr('Merkez Bankası faizi sabit tuttu', []), 'Merkez Bankası faizi sabit tuttu', 'zaten cümle düzeni');
});

test('fotoğraflı X kartı: görsel gömülür, başlık ve atıf yazılır, gerçek PNG üretilir', () => {
  const k = require('../src/kart');
  const px = 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==';
  const svg = k.photoCardSvg({ title: 'Çevre koruma bütçesi 5 yılda 9 katına çıktı', kaynakSayisi: 3, photo: px, credit: 'Foto: X · Pixabay', breaking: true });
  assert.match(svg, /<image href="data:image\/png/);
  assert.match(svg, /SON DAKİKA/);
  assert.match(svg, /Foto: X · Pixabay/);
  const png = k.renderCard({ title: 'Deneme başlığı', photo: px, credit: 'Foto' });
  assert.equal(png.slice(1, 4).toString(), 'PNG');
});

test('X: ana gönderide yayıncı adı yok; kaynak altındaki yanıtta', () => {
  const { xText, sourceReply } = require('../src/make');
  const s = { id: 'abc', title: 'Başlık burada', source: 'Anadolu Ajansı', srcs: ['Anadolu Ajansı', 'NTV', 'TRT Haber'], cat: 'gundem' };
  const t = xText(s);
  assert.ok(!/Anadolu Ajansı|Kaynak:/.test(t));
  assert.ok(!/kaynakta doğrulandı/.test(t), 'kaynak sayısı satırı yok');
  const r = sourceReply(s, { verified: true });
  assert.match(r, /^Daha fazlası için kaynağa bakın: Anadolu Ajansı/);
  assert.match(r, /NTV, TRT Haber/);
  assert.match(r, /haberakisiapp\.web\.app\/h\/abc$/);
  assert.ok(!/web\.app/.test(sourceReply(s, { verified: false })), 'doğrulanmamışta sayfa bağlantısı yok');
});

test('bölgeye göre deprem: 100 km içindeki illere, ulusal uyarıyı alanlara tekrar yok', () => {
  const e = require('../src/earthquake');
  const q = { id: 'afad-1', mag: 3.9, lat: 39.1, lon: 28.17, depth: 7, time_ms: Date.parse('2026-12-19T12:00:00Z'), place: 'Sındırgı (Balıkesir)', source: 'AFAD' };
  const m = e.buildLocalQuakeMessages(q);
  assert.deepEqual(m.map((x) => x.data.local), ['balikesir', 'manisa']);
  assert.equal(m[0].condition, "'deprem_il_balikesir' in topics");
  assert.match(m[0].notification.body, /Balıkesir merkezine 66 km/);
  const big = e.buildLocalQuakeMessages({ ...q, mag: 4.8 });
  assert.match(big[0].condition, /!\('deprem' in topics\)/);
  const now = q.time_ms + 60_000;
  assert.equal(e.pickLocalAlerts([q, { ...q, id: 'afad-2', mag: 3.1 }], [], now).length, 1, '3,5 altı yok');
  assert.equal(e.pickLocalAlerts([q], ['afad-1'], now).length, 0, 'bir kez');
});
