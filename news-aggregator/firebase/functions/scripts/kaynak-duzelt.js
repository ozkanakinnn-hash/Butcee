'use strict';

/**
 * Bozuk RSS kaynaklarını pasife alır, test edilmiş yerine geçenleri ekler (29 Kasım 2026, kullanıcı onaylı).
 *   node scripts/kaynak-duzelt.js            → yalnızca ne yapılacağını yazar (deneme)
 *   node scripts/kaynak-duzelt.js --uygula   → Firestore'a yazar
 * Silme yok: kapatılanlar `is_active: false` (geri almak için true yapılır). Var olan kaynağın üstüne yazılmaz.
 * Adaylar GitHub Actions'tan check-feeds.js ile denendi (feed-candidates.json).
 */

const { initAdmin } = require('./init-admin');

const KAPAT = {
  'aa-cevre': 'AA kategoriyi kaldırdı (404) → Yeşil Gazete',
  'aa-havacilik': 'AA kategoriyi kaldırdı (404) → Havayolu 101',
  'trt-havacilik': 'TRT beslemesi yok (404) → Havayolu 101',
  'aspor-formula1': '404; motorsport.com F1 kaynağı zaten var',
  'defenceturkey-savunma': '404 → DefenceTurk',
  'savunma-sanayii': '404 → SavunmaSanayiST',
  'fanatik-besiktas': '404 → Sabah Spor',
  'fanatik-fenerbahce': '404 → Sabah Spor',
  'fanatik-galatasaray': '404 → Sabah Spor',
  'fanatik-trabzonspor': '404 → Sabah Spor',
  'kriptokoin-kripto': 'zaman aşımı → Koin Bülteni',
  'memurlar-kamu': '404, yeni adres bulunamadı',
  'ntv-seyahat': '301 döngüsü, yeni adres bulunamadı',
  'oyungezer-gaming': '404 → Merlin\'in Kazanı',
  resmigazete: 'okunamıyor (biçim/zaman aşımı)',
};

// 29 Kasım düzeltmesi + 20 Aralık hızlı ekonomi/son dakika akışları (check-feeds ile denendi; aynı adres varsa eklenmez)
const EKLE = require('./seed-data.json').sources.filter((s) => ['kaynak-duzelt-2026-11-29', 'kaynak-ekle-2026-12-20'].includes(s.added_by));

async function main() {
  const uygula = process.argv.includes('--uygula');
  initAdmin();
  const { getFirestore, FieldValue } = require('firebase-admin/firestore');
  const db = getFirestore();
  console.log(uygula ? '══ UYGULA ══' : '══ DENEME (yazılmaz) ══');

  for (const [id, neden] of Object.entries(KAPAT)) {
    const ref = db.collection('sources').doc(id);
    const snap = await ref.get();
    if (!snap.exists) { console.log(`  - ${id}: belge yok, atlandı`); continue; }
    if (snap.get('is_active') === false) { console.log(`  - ${id}: zaten kapalı`); continue; }
    console.log(`  KAPAT ${id} (${snap.get('source_name')}): ${neden}`);
    if (uygula) await ref.update({ is_active: false, kapatma_nedeni: neden, kapatma_at: FieldValue.serverTimestamp() });
  }

  const mevcut = new Set((await db.collection('sources').get()).docs.map((d) => String(d.get('rss_url') || '').replace(/\/$/, '')));
  for (const s of EKLE) {
    if (mevcut.has(s.rss_url.replace(/\/$/, ''))) { console.log(`  - ${s.id}: aynı adres zaten var, atlandı`); continue; }
    const ref = db.collection('sources').doc(s.id);
    if ((await ref.get()).exists) { console.log(`  - ${s.id}: zaten var, dokunulmadı`); continue; }
    const cat = await db.collection('categories').doc(s.category).get();
    if (!cat.exists) { console.log(`  ! ${s.id}: kategori ${s.category} yok, eklenmedi`); continue; }
    console.log(`  EKLE ${s.id} (${s.source_name}) → ${s.category}: ${s.rss_url}`);
    if (uygula) {
      await ref.set({
        source_name: s.source_name,
        rss_url: s.rss_url,
        category_id: db.collection('categories').doc(s.category),
        logo_url: `https://www.google.com/s2/favicons?domain=${s.domain}&sz=128`,
        is_active: true,
        is_breaking: false,
        allow_images: s.allow_images !== false,
        topic_only: s.topic_only === true,
        probation: true, // art arda 6 hata/boş → ingest kendiliğinden kapatır
        error_streak: 0,
        created_at: FieldValue.serverTimestamp(),
      });
    }
  }
  console.log(uygula ? '✔ Yazıldı. Yeni kaynaklar bir sonraki çekimde (≤20 dk) okunur.' : 'Deneme bitti; uygulamak için kaynak_duzelt: uygula');
}

main().then(() => process.exit(0)).catch((err) => { console.error(err.message); process.exit(1); });
