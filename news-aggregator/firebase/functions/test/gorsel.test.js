'use strict';

// Telifsiz görsel: Wikipedia varlık görseli (Commons'ta olmalı) → Commons araması → kendi çizimimiz; lisans süzgeci, atıf.
const test = require('node:test');
const assert = require('node:assert/strict');
const g = require('../src/gorsel');

const info = (title, { mime = 'image/jpeg', w = 2000, h = 1200, license = 'CC BY-SA 4.0', artist = '<a href="x">Ayşe Yılmaz</a>', usage = '' } = {}) => ({
  title,
  imageinfo: [{
    mime, width: w, height: h, url: `https://upload.wikimedia.org/${title}`, thumburl: `https://upload.wikimedia.org/thumb/${title}/1280px`,
    descriptionurl: `https://commons.wikimedia.org/wiki/${title}`,
    extmetadata: { LicenseShortName: { value: license }, Artist: { value: artist }, UsageTerms: { value: usage } },
  }],
});

test('lisans ve biçim süzgeci: NC/ND, adil kullanım, dikey, küçük, SVG ve logo reddedilir', () => {
  assert.equal(g.pickImage(info('File:A.jpg')).credit, 'Ayşe Yılmaz');
  assert.equal(g.pickImage(info('File:A.jpg', { license: 'Public domain' })).license, 'Kamu malı');
  assert.ok(g.pickImage(info('File:A.jpg', { license: 'CC0' })));
  assert.equal(g.pickImage(info('File:A.jpg', { license: 'CC BY-NC-SA 4.0' })), null);
  assert.equal(g.pickImage(info('File:A.jpg', { license: 'CC BY-ND 4.0' })), null);
  assert.equal(g.pickImage(info('File:A.jpg', { license: 'Fair use' })), null);
  assert.equal(g.pickImage(info('File:A.jpg', { w: 1000, h: 1500 })), null, 'dikey');
  assert.equal(g.pickImage(info('File:A.jpg', { w: 600, h: 400 })), null, 'küçük');
  assert.equal(g.pickImage(info('File:A.svg', { mime: 'image/svg+xml' })), null);
  assert.equal(g.pickImage(info('File:Company logo.png', { mime: 'image/png' })), null);
  assert.equal(g.pickImage(info('File:A.jpg'), { avoid: new Set(['File:A.jpg']) }), null, 'yakında kullanılan');
});

function fakeFetch(routes) {
  const calls = [];
  const fn = async (url, opt) => {
    calls.push({ url, ua: opt && opt.headers && opt.headers['User-Agent'] });
    for (const [re, body] of routes) if (re.test(decodeURIComponent(url))) return { ok: true, json: async () => body };
    return { ok: true, json: async () => ({ query: { pages: [] } }) };
  };
  return { fn, calls };
}

test('varlık görseli: Wikipedia sayfa görseli Commons\'ta ise kullanılır; yerel (adil kullanım) görsel atlanır', async () => {
  const ok = fakeFetch([
    [/tr\.wikipedia.*titles=Sındırgı/, { query: { pages: [{ title: 'Sındırgı', pageimage: 'Sindirgi_merkez.jpg' }] } }],
    [/commons.*titles=File:Sindirgi_merkez\.jpg/, { query: { pages: [info('File:Sindirgi merkez.jpg')] } }],
  ]);
  const v = await g.findVisual({ id: 's1', title: 'Deprem' }, { entity: 'Sındırgı', keywords: 'earthquake', fetchImpl: ok.fn });
  assert.equal(v.step, 'varlik');
  assert.equal(v.kind, 'wikimedia');
  assert.match(v.source_url, /commons\.wikimedia\.org/);
  assert.ok(ok.calls.every((c) => /HaberAkisi/.test(c.ua)), 'tanımlayıcı User-Agent');

  // Sayfa görseli Commons'ta yok (yerel adil kullanım) → anahtar kelime aramasına geçilir
  const local = fakeFetch([
    [/tr\.wikipedia/, { query: { pages: [{ title: 'X Şirketi', pageimage: 'X_logo.png' }] } }],
    [/commons.*titles=File:X_logo/, { query: { pages: [{ title: 'File:X logo.png', missing: true }] } }],
    [/generator=search/, { query: { pages: [info('File:Logo.jpg', { index: 1 }), { ...info('File:Gold bars.jpg'), index: 2 }] } }],
  ]);
  const v2 = await g.findVisual({ id: 's2', title: 'Altın' }, { entity: 'X Şirketi', keywords: 'gold bars', fetchImpl: local.fn });
  assert.equal(v2.step, 'arama');
  assert.equal(v2.file, 'File:Gold bars.jpg');
});

test('arama sonucu ilgisizse alınmaz; alakalı fotoğraf yoksa kategori manzarası DEĞİL haberin başlık kartı konur', async () => {
  const f = fakeFetch([
    [/generator=search/, { query: { pages: [info('File:Heimat bist du großer Dramen.jpg')] } }],
    [/titles=File:/, { query: { pages: [info('File:Levent Financial District.jpg', { license: 'CC BY-SA 4.0' })] } }],
  ]);
  const yuklenen = [];
  const upload = async (png, o) => { yuklenen.push(o.id); return `https://depo/${o.id}.png`; };
  const v = await g.findVisual({ id: 's3', title: 'Borsa günü yükselişle tamamladı', cat: 'ekonomi' }, { entity: '', keywords: 'stock exchange', fetchImpl: f.fn, upload, baslik: 'Borsa günü yükselişle kapattı' });
  assert.equal(v.step, 'kart');
  assert.equal(v.kind, 'kart');
  assert.deepEqual(yuklenen, ['bk-s3']);
  // Eski kategori seçkisi görselleri yeniden seçilir (başlık kartına döner)
  assert.equal(g.staleVisual({ kind: 'wikimedia', step: 'secili', file: 'File:Istanbul siluet.jpg' }), true);
  // Hassas haberde de stok yok; varlık görseli yoksa başlık kartı
  const h = await g.findVisual({ id: 's5', title: 'Fabrikada yangın: 2 ölü', cat: 'gundem' }, { hassas: true, fetchImpl: f.fn, upload });
  assert.equal(h.step, 'kart');
});

test('Pixabay: anahtar varsa gerçek stok fotoğraf indirilip depoya kopyalanır; kişi ağırlıklı fotoğraf atlanır', async () => {
  const uploads = [];
  const fetchImpl = async (url) => {
    if (/pixabay\.com\/api/.test(url)) return { ok: true, json: async () => ({ hits: [
      { id: 1, tags: 'woman, portrait', largeImageURL: 'https://cdn.pixabay.com/1.jpg', user: 'A', pageURL: 'https://pixabay.com/p1' },
      { id: 3, tags: 'politics, bundestag, cdu', largeImageURL: 'https://cdn.pixabay.com/3.jpg', user: 'C', pageURL: 'https://pixabay.com/p3' },
      { id: 5, tags: 'chancellery, berlin, building', largeImageURL: 'https://cdn.pixabay.com/5.jpg', user: 'E', pageURL: 'https://pixabay.com/p5' },
      { id: 6, tags: 'city, night, neon', largeImageURL: 'https://cdn.pixabay.com/6.jpg', user: 'F', pageURL: 'https://pixabay.com/p6' },
      { id: 4, tags: 'football, player, stadium', largeImageURL: 'https://cdn.pixabay.com/4.jpg', user: 'D', pageURL: 'https://pixabay.com/p4' },
      { id: 2, tags: 'gold, bars, bullion', largeImageURL: 'https://cdn.pixabay.com/2.jpg', user: 'Bora', pageURL: 'https://pixabay.com/p2' },
    ] }) };
    if (/cdn\.pixabay\.com\/2\.jpg/.test(url)) return { ok: true, arrayBuffer: async () => new Uint8Array(50_000).buffer };
    return { ok: true, json: async () => ({ query: { pages: [] } }) };
  };
  const upload = async (buf, o) => { uploads.push(o); return 'https://storage.test/px.jpg'; };
  const v = await g.pixabayImage(fetchImpl, 'gold bars', { storyId: 's9', upload, apiKey: 'k' });
  assert.equal(v.kind, 'pixabay');
  assert.equal(v.url, 'https://storage.test/px.jpg', 'Pixabay\'a doğrudan bağlantı yok, kendi depomuz');
  assert.equal(v.credit, 'Bora / Pixabay', 'kişi, siyasetçi/parti ve sporcu içeren fotoğraflar atlanır');
  assert.equal(v.pf, 5);
  assert.ok(g.staleVisual({ kind: 'wikimedia', rep: true, file: 'File:United_States_Code_2012_Official_Edition.jpg' }));
  assert.ok(!g.staleVisual({ kind: 'wikimedia', rep: false, file: 'File:Meta_Platforms_Headquarters_Menlo_Park_California.jpg' }), 'olayın kendi kurumu kalır');
  assert.ok(!g.staleVisual({ kind: 'wikimedia', rep: true, file: 'File:Modern_Istanbul_skyline.jpg' }));
  assert.ok(!g.staleVisual({ kind: 'pixabay', pf: 5 }));
  assert.ok(g.pixabayRelevant('teacher, teaching, plant', 'teacher classroom'));
  assert.ok(!g.pixabayRelevant('city, night, neon', 'business leader obituary'));
  assert.ok(!g.pixabayRelevant('anything', 'news city'), 'yalnız genel kelimeler: eşleşme sayılmaz');
  assert.equal(uploads[0].contentType, 'image/jpeg');
  assert.equal(await g.pixabayImage(fetchImpl, 'gold bars', { storyId: 's9', upload, apiKey: '' }), null, 'anahtar yoksa atlanır');
  const v2 = await g.findVisual({ id: 's9', cat: 'ekonomi' }, { entity: '', keywords: 'gold bars', fetchImpl, upload, avoid: [], pixabayKey: 'k' });
  assert.equal(v2.step, 'pixabay');
});

test('yurt dışı olay Türkiye fotoğrafı değil dünya fotoğrafı alır; "için" içindeki "çin" yurt dışı sayılmaz', () => {
  const g = require('../src/gorsel');
  assert.equal(g.curatedCat({ cat: 'son-dakika', title: "Lübnan'da 14. gün: Merkez Bankası önü kapandı" }), 'dunya');
  assert.equal(g.curatedCat({ cat: 'son-dakika', title: "İsrail'in yeni başbakanı ABD'de temaslarda" }), 'dunya');
  assert.equal(g.curatedCat({ cat: 'gundem', title: 'CHP Genel Başkanlığı için yeni aday' }), 'gundem');
  assert.equal(g.curatedCat({ cat: 'spor', title: 'Real Madrid Osasuna maçı' }), 'spor');
});

test('Wikimedia görseli kalıcı depoya kopyalanır (lisans/atıf korunur); eski 7 günlük kopya taşınır; hata → özgün kalır', async () => {
  const g = require('../src/gorsel');
  const uploads = [];
  const upload = async (buf, o) => { uploads.push(o); return `https://depo/${o.dir}/${o.id}.${o.ext}`; };
  const big = new Uint8Array(30_000).buffer;
  const fetchImpl = async (url, opt) => {
    if (/upload\.wikimedia\.org/.test(url)) {
      assert.match(opt.headers['User-Agent'], /HaberAkisi/);
      return { ok: true, headers: { get: () => 'image/jpeg' }, arrayBuffer: async () => big };
    }
    if (/cards%2F/.test(url)) return { ok: true, arrayBuffer: async () => big };
    return { ok: false };
  };
  const img = { url: 'https://upload.wikimedia.org/a.jpg', kind: 'wikimedia', credit: 'X', license: 'CC BY-SA 4.0' };
  const s = await g.storeWikimedia(fetchImpl, img, { storyId: 's1', upload });
  assert.equal(s.stored, true);
  assert.match(s.url, /^https:\/\/depo\/visuals\//);
  assert.equal(s.license, 'CC BY-SA 4.0');
  assert.equal(s.original_url, img.url);
  const bad = await g.storeWikimedia(async () => ({ ok: false }), img, { storyId: 's1', upload });
  assert.equal(bad.url, img.url, 'kopyalanamazsa özgün adres');
  const moved = await g.persistVisual(fetchImpl, { url: 'https://firebasestorage.googleapis.com/v0/b/x/o/cards%2F2026-12-14%2Fpx.jpg', kind: 'pixabay' }, { storyId: 's2', upload });
  assert.match(moved.url, /visuals/);
  assert.equal(await g.persistVisual(fetchImpl, { url: 'https://depo/visuals/a.jpg', stored: true }, { upload }), null);
});

test('Pixabay 1.1.2: harf/yazı ve eski görünümlü görseller elenir; eski filtre seçimleri yenilenir', () => {
  const g = require('../src/gorsel');
  assert.equal(g.staleVisual({ kind: 'pixabay', pf: 4 }), true);
  assert.equal(g.staleVisual({ kind: 'pixabay', pf: 5 }), false);
});

// ── Hassas olay: stok fotoğraf yok (Aralık 2026: bina çökmesi haberine yanan ahır fotoğrafı gelmişti) ──
test('hassasOlay: ölüm/çökme/yangın/kaza haberlerini tanır, olağan haberleri tanımaz', () => {
  const { hassasOlay } = require('../src/gorsel');
  for (const t of ['Konya Karatay’da bina çöktü, ekipler arama çalışıyor', 'Olayda bir kişi hayatını kaybetti', 'İstanbul’da fabrika yangını',
    'Trafik kazasında 2 yaralı', 'Silahlı saldırı', 'Selde 3 kişi kayboldu', 'Maden ocağında göçük']) assert.strictEqual(hassasOlay(t), true, t);
  for (const t of ['Galatasaray deplasmanda kazandı', 'Merkez Bankası faizi sabit tuttu', 'Alevi dernekleri toplandı', 'Kurban Bayramı tatili 9 gün',
    'Seçim takvimi açıklandı', 'Ölçme sonuçları yayımlandı', 'Selçuk Bayraktar yeni İHA’yı tanıttı']) assert.strictEqual(hassasOlay(t), false, t);
});

test('findVisual: hassas olayda Pixabay/arama/kategori fotoğrafı denenmez; varlık yoksa görsel yok', async () => {
  const { findVisual } = require('../src/gorsel');
  const calls = [];
  const fetchImpl = async (url) => { calls.push(String(url)); throw new Error('ağ yok'); };
  const r = await findVisual({ id: 'h1', cat: 'gundem', title: 'Bina çöktü' }, { keywords: 'building collapse', hassas: true, fetchImpl, pixabayKey: 'k' });
  assert.strictEqual(r, null);
  assert.strictEqual(calls.length, 0, 'varlık adı yokken hiçbir kaynak sorgulanmamalı');
  await findVisual({ id: 'h2', cat: 'gundem' }, { entity: 'Karatay', keywords: 'fire', hassas: true, fetchImpl, pixabayKey: 'k' });
  assert.ok(calls.length >= 1 && calls.every((u) => u.includes('wikipedia.org')), 'yalnız Vikipedi varlık görseli denenir');
  calls.length = 0;
  assert.strictEqual(await findVisual({ id: 'h3' }, { entity: 'Çorlu tren kazası', hassas: true, fetchImpl }), null);
  assert.strictEqual(calls.length, 0, 'hassas madde adı (geçmiş kaza) kullanılmaz');
});

test('Pixabay: şehir/simge yapı fotoğrafı (Kız Kulesi, Boğaz) haberi temsil etmez', () => {
  const { PIXABAY_SIMGE } = require('../src/gorsel');
  assert.equal(PIXABAY_SIMGE.test('river, sunset, maidens tower, views'), true);
  assert.equal(PIXABAY_SIMGE.test('stethoscope, doctor, medical'), false);
  const { staleVisual } = require('../src/gorsel');
  assert.equal(staleVisual({ kind: 'pixabay', pf: 5, source_url: 'https://pixabay.com/photos/river-sunset-maidens-tower-views-4873198/' }), true);
  assert.equal(staleVisual({ kind: 'pixabay', pf: 5, source_url: 'https://pixabay.com/photos/doctor-stethoscope-123/' }), false);
});
