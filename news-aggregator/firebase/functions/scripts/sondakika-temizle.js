'use strict';

/**
 * Son dakika masasını bir kez çalıştırır (yeni tek karar kuralı canlı veriye uygulanır) ve genel haber akışlarının
 * "son dakika kaynağı" işaretini kaldırır (eski sürüm canlıdayken bile bu akışların haberleri Son Dakika'ya yazılmasın).
 */
const { getFirestore } = require('firebase-admin/firestore');
const { initAdmin } = require('./init-admin');

async function kaynaklariDuzelt(db) {
  const { GENEL_AKIS } = require('../src/ingest');
  const out = [];
  for (const id of GENEL_AKIS) {
    const ref = db.doc(`sources/${id}`);
    const s = await ref.get();
    if (!s.exists) continue;
    const d = s.data() || {};
    const cat = d.category_id ? (typeof d.category_id === 'string' ? d.category_id.split('/').pop() : d.category_id.id) : '';
    const u = {};
    if (d.is_breaking === true) Object.assign(u, { is_breaking: false, is_breaking_once: true });
    if (!cat || cat === 'son-dakika') u.category_id = db.doc('categories/gundem');
    if (Object.keys(u).length) { await ref.update(u); out.push(id); }
  }
  return out;
}

if (require.main === module) {
  initAdmin();
  const db = getFirestore();
  kaynaklariDuzelt(db)
    .then(async (k) => {
      console.log('Son dakika kaynağı olmaktan çıkarılan genel akışlar:', JSON.stringify(k));
      const r = await require('../src/sondakika-temizle').runSonDakikaTemizle(db, { limit: 400 });
      console.log('Son dakika masası:', JSON.stringify(r));
    })
    .catch((err) => { console.error(err.message); process.exit(1); });
}

module.exports = { kaynaklariDuzelt };
