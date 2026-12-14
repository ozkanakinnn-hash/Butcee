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

test('arama sonucu ilgisizse alınmaz; elle seçilmiş gerçek fotoğrafa düşülür; Wikimedia kapalıysa görsel yok (sahte yok)', async () => {
  const f = fakeFetch([
    [/generator=search/, { query: { pages: [info('File:Heimat bist du großer Dramen.jpg')] } }],
    [/titles=File:/, { query: { pages: [info('File:Levent Financial District.jpg', { license: 'CC BY-SA 4.0' })] } }],
  ]);
  const v = await g.findVisual({ id: 's3', title: 'Borsa', cat: 'ekonomi' }, { entity: '', keywords: 'stock exchange', fetchImpl: f.fn });
  assert.equal(v.step, 'secili');
  assert.equal(v.kind, 'wikimedia');
  assert.ok(g.CURATED.ekonomi.length >= 3);
  const down = async () => ({ ok: false, status: 503, json: async () => ({}) });
  assert.equal(await g.findVisual({ id: 's4', title: 'X', cat: 'gundem' }, { entity: 'Ankara', keywords: 'city', fetchImpl: down }), null);
});
