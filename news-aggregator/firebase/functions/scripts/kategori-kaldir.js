'use strict';

/**
 * Az kullanılan kategorileri uygulamadan kaldırır / geri getirir (Aralık 2026). Uygulama kategori sekmelerini
 * `categories` koleksiyonundan canlı okur; kaldırılan kategori belgesi `categories_arsiv/{id}` altına aynen taşınır
 * (veri kaybı yok), geri getirmek tek komut. Kaynaklar ve haberler silinmez; yalnız sekme görünmez.
 *
 * Kullanım (iş akışı `kategori_kaldir` girdisi):
 *   node scripts/kategori-kaldir.js "kaldir:basketbol,formula1"     → arşive taşı
 *   node scripts/kategori-kaldir.js "geri:formula1"                 → arşivden geri getir
 *   node scripts/kategori-kaldir.js "liste"                         → arşivdekileri yaz
 */

const { initAdmin } = require('./init-admin');
const { getFirestore } = require('firebase-admin/firestore');

const KORUNAN = new Set(['gundem', 'son-dakika']);

function parse(arg = '') {
  const m = /^\s*(kaldir|geri|liste)\s*(?::\s*(.*))?$/.exec(String(arg));
  if (!m) throw new Error('biçim: kaldir:id1,id2 | geri:id1 | liste');
  const ids = String(m[2] || '').split(',').map((x) => x.trim()).filter(Boolean);
  if (m[1] !== 'liste' && !ids.length) throw new Error('kategori kimliği verilmedi');
  if (ids.some((id) => !/^[a-z0-9-]{2,40}$/.test(id))) throw new Error('geçersiz kategori kimliği');
  if (m[1] === 'kaldir' && ids.some((id) => KORUNAN.has(id))) throw new Error('gundem ve son-dakika kaldırılamaz');
  return { islem: m[1], ids };
}

async function run(db, { islem, ids }) {
  const out = [];
  if (islem === 'liste') {
    const snap = await db.collection('categories_arsiv').get();
    for (const d of snap.docs) out.push(`arşivde: ${d.id} (${d.get('name') || ''})`);
    return out.length ? out : ['arşiv boş'];
  }
  for (const id of ids) {
    const [from, to] = islem === 'kaldir' ? ['categories', 'categories_arsiv'] : ['categories_arsiv', 'categories'];
    const src = db.doc(`${from}/${id}`);
    const snap = await src.get();
    if (!snap.exists) { out.push(`${id}: ${from} içinde yok, atlandı`); continue; }
    const data = { ...snap.data() };
    delete data.arsiv_at;
    await db.doc(`${to}/${id}`).set(islem === 'kaldir' ? { ...data, arsiv_at: new Date() } : data);
    await src.delete();
    out.push(`${id}: ${islem === 'kaldir' ? 'kaldırıldı (arşivde)' : 'geri getirildi'}`);
  }
  return out;
}

if (require.main === module) {
  (async () => {
    const p = parse(process.argv[2]);
    initAdmin();
    for (const line of await run(getFirestore(), p)) console.log(line);
    console.log('✔ Kategori işlemi tamam');
  })().catch((err) => { console.error(`✖ ${err.message}`); process.exit(1); });
}

module.exports = { parse, run, KORUNAN };
