'use strict';

/**
 * Kategori denetimi (YALNIZCA OKUR): son 48 saatte her kategoriye hangi kaynaktan kaç haber girdiğini ve örnek başlıkları
 * yazar. Yanlış kategoriye bağlı RSS beslemelerini bulmak için.
 *   GOOGLE_APPLICATION_CREDENTIALS=... node scripts/kategori-denetim.js
 */

const { getFirestore, Timestamp } = require('firebase-admin/firestore');
const { initAdmin } = require('./init-admin');

(async () => {
  initAdmin();
  const db = getFirestore();
  const since = Timestamp.fromMillis(Date.now() - 48 * 3_600_000);
  const [arts, cats, srcs] = await Promise.all([
    db.collection('articles').where('created_at', '>=', since).select('title', 'category_id', 'source_name', 'source_id').limit(4000).get(),
    db.collection('categories').get(),
    db.collection('sources').get(),
  ]);
  const catName = Object.fromEntries(cats.docs.map((d) => [d.id, d.get('name') || d.id]));
  const by = {};
  for (const d of arts.docs) {
    const c = d.get('category_id');
    const cid = c && c.id ? c.id : String(c || '?');
    const key = `${cid}|${d.get('source_name') || '?'}|${d.get('source_id') || '?'}`;
    by[key] = by[key] || { cid, src: d.get('source_name'), sid: d.get('source_id'), n: 0, ex: [] };
    by[key].n += 1;
    if (by[key].ex.length < 3) by[key].ex.push(String(d.get('title') || '').slice(0, 90));
  }
  const srcInfo = Object.fromEntries(srcs.docs.map((d) => [d.id, d.data()]));
  const rows = Object.values(by).sort((a, b) => a.cid.localeCompare(b.cid) || b.n - a.n);
  let last = '';
  for (const r of rows) {
    if (r.cid !== last) { console.log(`\n══ ${catName[r.cid] || r.cid} (${r.cid}) ══`); last = r.cid; }
    const s = srcInfo[r.sid] || {};
    const feed = String(s.rss_url || '').replace(/^https?:\/\//, '').slice(0, 70);
    console.log(`  ${r.n.toString().padStart(4)}  ${r.src}  [${r.sid}] ${feed}${s.is_active === false ? ' (kapalı)' : ''}`);
    for (const t of r.ex) console.log(`        · ${t}`);
  }
  console.log(`\nToplam ${arts.size} haber, ${Object.keys(srcInfo).length} kaynak.`);
})().catch((err) => { console.error(err.message); process.exit(1); });
