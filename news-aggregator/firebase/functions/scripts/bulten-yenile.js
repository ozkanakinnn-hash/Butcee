'use strict';

/**
 * Mevcut gündem bültenini (briefings/latest) düzeltilmiş seçim kuralıyla YENİDEN oluşturur; bildirim GÖNDERMEZ.
 * Eski hikâyeler (ilk haberi 16 saatten eski) çıkar. Yapay zekâ özeti eski maddeleri anlattığı için silinir
 * (bir sonraki bültende yeniden yazılır).
 *   node scripts/bulten-yenile.js            → yalnızca ne değişeceğini yazar
 *   node scripts/bulten-yenile.js --uygula   → yazar
 */
const { initAdmin } = require('./init-admin');

async function main() {
  const uygula = process.argv.includes('--uygula');
  initAdmin();
  const { getFirestore } = require('firebase-admin/firestore');
  const db = getFirestore();
  const n = require('../src/notify');
  const now = Date.now();
  const latest = (await db.doc('briefings/latest').get()).data();
  if (!latest) { console.log('Bülten yok.'); return; }
  const stories = ((await db.doc('notify_state/news').get()).data() || {}).stories || [];
  const { picks, fresh } = n.pickBriefingStories(stories, now);
  const slot = { key: latest.slot, name: latest.title };
  // Canlı akışla aynı: yapay zekâ başlığı ve lisanslı görsel (yayıncı başlığı/fotoğrafı yazılmaz)
  const b = await n.aiBriefing(db, n.buildBriefing(slot, latest.day, picks, latest.created_ms || now, fresh));
  const eski = (latest.items || []).map((x) => x.title);
  const yeni = b.items.map((x) => x.title);
  console.log(`Bülten ${latest.id}: ${eski.length} madde → ${yeni.length} madde`);
  for (const t of eski) if (!yeni.includes(t)) console.log(`  ÇIKAR: ${t}`);
  for (const t of yeni) if (!eski.includes(t)) console.log(`  EKLE : ${t}`);
  if (!uygula) { console.log('Deneme; uygulamak için --uygula'); return; }
  const doc = { ...latest, items: b.items, by_category: b.by_category, ai_summary: '', yenilendi_ms: now };
  await db.doc(`briefings/${latest.id}`).set(doc);
  await db.doc('briefings/latest').set(doc);
  console.log('✔ Bülten yenilendi (bildirim gönderilmedi).');
}

main().then(() => process.exit(0)).catch((e) => { console.error(e.message); process.exit(1); });
