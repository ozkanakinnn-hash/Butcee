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

/** Geçmiş: son 24 saatte yaşı dolduğu için Gündem'e dönen (gerçek) son dakikalara sd_at yazılır. */
async function gecmisDoldur(db, now = Date.now()) {
  const { Timestamp, FieldValue } = require('firebase-admin/firestore');
  const sd = require('../src/sondakika-temizle');
  const snap = await db.collection('articles').where('verified', '==', true)
    .where('verified_at', '>=', Timestamp.fromMillis(now - 86_400_000)).orderBy('verified_at', 'desc').limit(400).get();
  let n = 0;
  for (const d of snap.docs) {
    const a = d.data() || {};
    // Kural sıkılaştıysa geçmiş de düzeltilir: artık son dakika sayılmayan kayıt geçmişten çıkar, kademe yeniden hesaplanır
    if (a.sd_at && !a.sd_elle) {
      const yeni = sd.seviye(a);
      if (!yeni) { await d.ref.update({ sd_at: FieldValue.delete(), sd_kademe: FieldValue.delete() }); n += 1; continue; }
      if (yeni !== a.sd_kademe) { await d.ref.update({ sd_kademe: yeni }); n += 1; }
      continue;
    }
    if (a.sd_at || a.kategori_neden !== 'eski') continue;
    const kademe = sd.seviye(a);
    if (!kademe) continue;
    await d.ref.update({ sd_at: a.breaking_kaynak || a.verified_at, sd_kademe: kademe });
    n += 1;
  }
  return n;
}

if (require.main === module) {
  initAdmin();
  const db = getFirestore();
  kaynaklariDuzelt(db)
    .then(async (k) => {
      console.log('Son dakika kaynağı olmaktan çıkarılan genel akışlar:', JSON.stringify(k));
      const r = await require('../src/sondakika-temizle').runSonDakikaTemizle(db, { limit: 400 });
      console.log('Son dakika masası:', JSON.stringify(r));
      console.log('Geçmişe eklenen son dakika:', await gecmisDoldur(db));
    })
    .catch((err) => { console.error(err.message); process.exit(1); });
}

module.exports = { kaynaklariDuzelt, gecmisDoldur };
