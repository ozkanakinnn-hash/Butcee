'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const S = require('../src/site');
const { renderPage } = require('../src/haber-sayfa');

const now = Date.parse('2026-12-26T12:00:00Z');
const h = (id, ek = {}) => ({ id, verified: true, site_listed: true, ai_title: `Haber ${id}`, category_id: { id: 'ekonomi' }, verified_at: now - 60 * 60_000, source_count: 3,
  brief: { text: `Özet ${id}.`, points: ['Bir', 'İki'], n: 3, srcs: ['NTV'] }, ...ek });

test('site listesi: haberler HTML içinde, bağlantılı, kaçışlı; ilk bilgi ve özetsiz haber yok', () => {
  const x = S.renderListe('', [h('a'), h('b', { ai_title: 'Tehlikeli <img src=x onerror=1>', visual: { url: "https://i/x'),url(evil.jpg" } }), h('c', { ilk_bilgi: true }), h('d', { brief: {} })], { now, dolu: new Set(['ekonomi']) });
  assert.match(x, /<h2>Haber a<\/h2>/);
  assert.match(x, /href="\/h\/b"/);
  assert.ok(!x.includes('<img src=x'));
  assert.ok(!x.includes("x'),url("));
  assert.ok(!/Haber c|Haber d|\{\{/.test(x));
  assert.match(x, /<link rel="canonical" href="https:\/\/haberakisi\.web\.app\/">/);
  assert.match(x, /<a href="\/" aria-current="page">Tümü/);
  assert.match(x, /href="\/k\/ekonomi">Ekonomi/);
  assert.ok(!x.includes('/k/bilim'), 'boş sekme gösterilmez');
  assert.ok(!x.includes('noindex'));
  assert.match(x, /<time datetime="2026-12-26T11:00:00\.000Z">26 Aralık 2026 14:00<\/time>/);
});

test('kategori sayfası: kendi başlığı ve adresi; boşsa aramaya kapalı', () => {
  const x = S.renderListe('ekonomi', [h('a')], { now });
  assert.match(x, /<title>Ekonomi haberleri — Haber Akışı<\/title>/);
  assert.match(x, /canonical" href="https:\/\/haberakisi\.web\.app\/k\/ekonomi"/);
  assert.match(x, /<h1>Ekonomi haberleri<\/h1>/);
  assert.match(S.renderListe('bilim', [], { now }), /noindex/);
});

test('arama motoruna yalnız güçlü haber: 3+ yayıncı ve maddeli özet', () => {
  assert.equal(S.guclu(h('a')), true);
  assert.equal(S.guclu(h('a', { source_count: 2, brief: { ...h('a').brief, n: 2 } })), false);
  assert.equal(S.guclu(h('a', { brief: { ...h('a').brief, points: ['Bir'] } })), false);
  assert.equal(S.guclu(h('a', { ilk_bilgi: true })), false);
  assert.ok(!renderPage('a', h('a')).includes('noindex'));
  const zayif = renderPage('a', h('a', { source_count: 1, brief: { text: 'Özet.', n: 1 } }));
  assert.match(zayif, /<meta name="robots" content="noindex">/);
  assert.ok(!zayif.includes('ld+json'));
});

test('haber sayfası: tarih, kategori, kaynak bağlantısı, ilgili haber, geçerli yapılandırılmış veri', () => {
  const a = h('a', { ai_title: 'Başlık </script><b>', category_id: { id: 'son-dakika' }, kategori_once: 'futbol' });
  const x = renderPage('a', a, { ilgili: [h('z')], kaynaklar: [{ ad: 'NTV', url: 'https://ntv.com.tr/x?a=1&b=2' }, { ad: 'AA', url: '' }] });
  assert.match(x, /href="\/k\/spor">SPOR</);
  assert.match(x, /<time datetime=/);
  assert.match(x, /<a href="https:\/\/ntv\.com\.tr\/x\?a=1&amp;b=2" rel="noopener">NTV<\/a>, AA/);
  assert.match(x, /href="\/h\/z">Haber z</);
  const j = JSON.parse(/<script type="application\/ld\+json">(.*?)<\/script>/s.exec(x)[1]);
  assert.equal(j['@type'], 'NewsArticle');
  assert.equal(j.headline, a.ai_title);
  assert.equal(j.datePublished, '2026-12-26T11:00:00.000Z');
  assert.equal(j.articleSection, 'Spor');
});

test('ilgili haberler: kendisi ve aynı olay yok, ortak konu önce', () => {
  const a = h('a', { ai_title: "Konya'da bina çöktü", story_id: 's1', cities: ['konya'], category_id: { id: 'gundem' } });
  const r = S.ilgili('a', a, [h('a'), h('ayni', { story_id: 's1' }), h('e'), h('k', { ai_title: "Konya'da çöken bina için soruşturma", cities: ['konya'], category_id: { id: 'gundem' } }), h('g', { category_id: { id: 'gundem' } })]);
  assert.deepEqual(r.map((x) => x.id), ['k', 'g']);
});

test('site haritası: gizlenen haber düşer, eski kayıt başlıksız kalır, haber haritası yalnız 48 saat', () => {
  const sa = (n) => now - n * 3_600_000;
  const eski = [{ i: 'gizli', v: sa(5), t: 'x' }, { i: 'eski', v: sa(60), t: 'Eski' }, { i: 'cokeski', v: sa(24 * 31), t: 'y' }];
  const l = S.haritaBirlestir(eski, [{ i: 'yeni', v: sa(1), t: 'A & B <c>' }], sa(48), now);
  assert.deepEqual(l, [{ i: 'yeni', v: sa(1), t: 'A & B <c>' }, { i: 'eski', v: sa(60) }]);
  assert.match(S.haritaXml(l, ['ekonomi']), /<loc>https:\/\/haberakisi\.web\.app\/h\/eski<\/loc>/);
  const x = S.haberXml(l, now);
  assert.match(x, /<news:title>A &amp; B &lt;c&gt;<\/news:title>/);
  assert.ok(!x.includes('/h/eski'));
});

test('hosting: ana sayfayı fonksiyon verir (index.html yok), bütün sitelerde aynı yollar', () => {
  const kok = path.join(__dirname, '../..');
  assert.equal(fs.existsSync(path.join(kok, 'hosting/public/index.html')), false, 'durağan index.html olursa haberli sayfa hiç görünmez');
  assert.ok(fs.existsSync(path.join(kok, 'hosting/public/logo-512.png')));
  assert.match(fs.readFileSync(path.join(kok, 'hosting/public/robots.txt'), 'utf8'), /Sitemap: https:\/\/haberakisi\.web\.app\/sitemap\.xml/);
  for (const s of JSON.parse(fs.readFileSync(path.join(kok, 'firebase.json'), 'utf8')).hosting) assert.deepEqual(s.rewrites.map((r) => r.source), ['/', '/h/**', '/k/**', '/sitemap.xml', '/haber-sitemap.xml'], s.site);
});
