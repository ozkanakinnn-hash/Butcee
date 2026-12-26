'use strict';

/** Site (emülatör): sayfa, kategori, haber, site haritası ve hata yanıtları. */
const test = require('node:test');
const assert = require('node:assert/strict');

const skip = !process.env.FIRESTORE_EMULATOR_HOST && 'FIRESTORE_EMULATOR_HOST tanımlı değil';

test('site: sayfalar ve site haritası gerçek sorgularla', { skip }, async () => {
  const { initializeApp } = require('firebase-admin/app');
  const { getFirestore, Timestamp } = require('firebase-admin/firestore');
  const S = require('../src/site');
  const { handle } = require('../src/haber-sayfa');
  initializeApp({ projectId: 'demo-site' });
  const db = getFirestore();
  const now = Date.now();
  const al = async (yol, d = db) => {
    const r = { bas: {} };
    const res = { set: (k, v) => { r.bas[k] = v; return res; }, status: (n) => { r.kod = n; return res; }, type: (t) => { r.tur = t; return res; }, send: (b) => { r.govde = b; return res; } };
    await handle(d, { path: yol }, res);
    return r;
  };
  const koy = (id, kat, dk, ek = {}) => db.doc(`articles/${id}`).set({ verified: true, site_listed: true, ai_title: `Haber ${id}`, category_id: db.doc(`categories/${kat}`), verified_at: Timestamp.fromMillis(now - dk * 60_000),
    source_count: 3, also_by: ['NTV', 'AA'], source_name: 'NTV', original_url: `https://ntv.com.tr/${id}`, brief: { text: `Özet ${id}.`, points: ['Bir', 'İki'], n: 3, srcs: ['NTV', 'AA'] }, ...ek });
  await koy('eko', 'ekonomi', 5, { story_items: [{ id: 'eko', s: 'NTV' }, { id: 'aa1', s: 'AA' }] });
  await db.doc('articles/aa1').set({ original_url: 'https://aa.com.tr/1' });
  await koy('mac', 'futbol', 10);
  await koy('sd', 'son-dakika', 15);
  await koy('zayif', 'ekonomi', 20, { source_count: 1, brief: { text: 'Özet.', n: 1, points: [] } });
  await koy('gizli', 'ekonomi', 25, { site_listed: false, verified: false });

  const ana = await al('/');
  assert.equal(ana.kod, 200);
  assert.match(ana.bas['Cache-Control'], /s-maxage/);
  for (const id of ['eko', 'mac', 'sd', 'zayif']) assert.ok(ana.govde.includes(`/h/${id}`), id);
  assert.ok(!ana.govde.includes('/h/gizli'));
  assert.match((await al('/k/spor')).govde, /\/h\/mac/);
  assert.match((await al('/k/gundem')).govde, /\/h\/sd/);
  assert.ok(!(await al('/k/ekonomi/')).govde.includes('/h/mac'));
  assert.equal((await al('/k/olmayan')).kod, 404);

  const s = await al('/h/eko');
  assert.equal(s.kod, 200);
  assert.match(s.govde, /href="https:\/\/ntv\.com\.tr\/eko"[^>]*>NTV</);
  assert.match(s.govde, /href="https:\/\/aa\.com\.tr\/1"[^>]*>AA</);
  assert.equal((await al('/h/gizli')).kod, 404);

  const x = await al('/sitemap.xml');
  assert.equal(x.tur, 'application/xml');
  assert.ok(x.govde.includes('/h/eko') && !x.govde.includes('/h/zayif') && !x.govde.includes('/h/gizli'));
  assert.match((await al('/haber-sitemap.xml')).govde, /<news:title>Haber eko<\/news:title>/);
  // Gizlenen haber bir sonraki tazelemede haritadan düşer
  await db.doc('articles/eko').update({ site_listed: false, verified: false });
  S.bellekSil();
  const l = await S.harita(db, now + 31 * 60_000);
  assert.deepEqual(l.map((e) => e.i).sort(), ['mac', 'sd']);

  // Veritabanı hatası: 503 (arama motoru sayfayı silmesin), önbelleğe alınmaz
  S.bellekSil();
  const bozuk = { collection: () => { throw new Error('kapalı'); }, doc: () => { throw new Error('kapalı'); } };
  for (const y of ['/', '/k/ekonomi', '/h/eko', '/sitemap.xml']) { const r = await al(y, bozuk); assert.equal(r.kod, 503, y); assert.equal(r.bas['Cache-Control'], 'no-store'); }
});
