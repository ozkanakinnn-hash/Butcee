'use strict';

/**
 * Dolu kategoriler (Aralık 2026): uygulamada boş kategori sekmesi gösterilmesin diye, son `GUN` günde en az bir
 * doğrulanmış olayı olan kategoriler `app_config/kategoriler.dolu` alanına yazılır (bakım turunda, 20 dk'da bir).
 * Kategori başına tek okuma (verified + category_id + verified_at dizini, limit 1) → turda ≈ kategori sayısı kadar okuma.
 * Gündem her zaman doludur (son dakika kaynaklı gündem haberleri "son-dakika" kategorisinde tutulur).
 */

const GUN = 3;

/** Saf: kategori → son doğrulanma zamanı (ms) eşlemesinden dolu listesi. */
function doluListesi(sonZaman = {}, now = Date.now(), gun = GUN) {
  const dolu = Object.entries(sonZaman).filter(([, ms]) => ms && now - ms <= gun * 86_400_000).map(([id]) => id);
  return [...new Set(['gundem', ...dolu])].sort();
}

async function runKategoriDurum(db, { now = Date.now() } = {}) {
  const cats = await db.collection('categories').get();
  const sonZaman = {};
  for (const c of cats.docs) {
    try {
      const snap = await db.collection('articles').where('verified', '==', true).where('category_id', '==', c.ref)
        .orderBy('verified_at', 'desc').limit(1).get();
      const d = snap.docs[0];
      const t = d && d.get('verified_at');
      sonZaman[c.id] = t && t.toMillis ? t.toMillis() : 0;
    } catch {
      sonZaman[c.id] = 0;
    }
  }
  const dolu = doluListesi(sonZaman, now);
  await db.doc('app_config/kategoriler').set({ dolu, gun: GUN, at: now }, { merge: true });
  return { status: 'yazıldı', dolu: dolu.length, toplam: cats.size };
}

module.exports = { doluListesi, runKategoriDurum, GUN };
