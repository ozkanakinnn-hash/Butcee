'use strict';

/** Son dakika nöbeti uçtan uca (emülatör + sahte akış + sahte FCM). */
const test = require('node:test');
const assert = require('node:assert/strict');

const skip = !process.env.FIRESTORE_EMULATOR_HOST && 'FIRESTORE_EMULATOR_HOST tanımlı değil';
const akis = (items) => `<?xml version="1.0" encoding="UTF-8"?><rss version="2.0"><channel><title>t</title><link>https://ornek.com</link>${items.map((i) => `<item><title>${i.t}</title><link>${i.u}</link><description>Ayrıntılar bekleniyor.</description><pubDate>${new Date(i.at).toUTCString()}</pubDate></item>`).join('')}</channel></rss>`;

test('nöbet: yeni acil haber hikâyeye işlenir, özet ve X adımı çalışır; değişiklik yoksa yazma/sorgu yok; ana turla birlikte çalışmaz', { skip }, async () => {
  const { initializeApp } = require('firebase-admin/app');
  const { getFirestore } = require('firebase-admin/firestore');
  const { runNobet, anaTur, yeniBellek, KILIT } = require('../src/son-dakika-nobeti');
  const kilit = require('../src/kilit');
  initializeApp({ projectId: 'demo-nobet' });
  const db = getFirestore();
  const now = Date.now();
  await db.doc('categories/gundem').set({ name: 'Gündem', order_index: 1 });
  await db.doc('app_meta/social').set({ nobet_kaynaklar: ['aa', 'ntv', 'bozuk', 'pasif'] });
  for (const [id, ad, on] of [['aa', 'Anadolu Ajansı', true], ['ntv', 'NTV', true], ['bozuk', 'Bozuk', true], ['pasif', 'Pasif', false]]) {
    await db.doc(`sources/${id}`).set({ source_name: ad, rss_url: `https://${id}.com/rss`, category_id: 'gundem', is_active: on });
  }
  const olay = { aa: [{ t: 'Konya Selçuklu ilçesinde altı katlı bina çöktü', u: 'https://aa.com/1', at: now - 4 * 60_000 }], ntv: [] };
  const istek = [];
  const fetchImpl = async (u) => {
    const id = new URL(u).hostname.replace('.com', ''); istek.push(id);
    if (id === 'bozuk') return new Response('x', { status: 500 });
    return new Response(akis(olay[id].length ? olay[id] : [{ t: 'Eski sıradan haber başlığı', u: `https://${id}.com/0`, at: now - 3 * 3_600_000 }]), { status: 200 });
  };
  const m = yeniBellek();
  const giden = []; const ozet = []; let x = 0;
  const opt = (dk) => ({ now: now + dk * 60_000, m, fetchImpl, notifyOptions: { messaging: { sendEach: async (l) => { giden.push(...l); return { responses: l.map(() => ({ success: true })), successCount: l.length, failureCount: 0 }; } } },
    runBriefs: async (_, o) => { ozet.push(o); return { status: 'tamam', out: [{ status: 'yayında' }] }; }, xGonder: async () => { x += 1; return 'bekle'; } });

  const r1 = await runNobet(db, opt(0));
  assert.equal(r1.status, 'tamam');
  assert.equal(ozet.length, 0, 'tek yayıncı: özet/X yok');
  const kaynak1 = (await db.doc('sources/aa').get()).updateTime.toMillis();
  istek.length = 0;
  assert.equal((await runNobet(db, opt(1))).status, 'yeni yok');
  assert.ok(!istek.includes('bozuk'), 'hata veren kaynak 5 dk atlanır');
  assert.equal((await db.doc('sources/aa').get()).updateTime.toMillis(), kaynak1, 'yeni haber yokken kaynak belgesine yazılmaz');
  assert.equal((await db.doc('sources/bozuk').get()).data().error_streak, undefined, 'hata sayacı yalnız ana turda');

  olay.ntv = [{ t: 'Konya Selçuklu ilçesinde altı katlı bina çöktü', u: 'https://ntv.com/9', at: now + 60_000 }];
  // Aynı başlık farklı yayıncı: içerik özeti farklı olsun diye başlık biraz değişir
  olay.ntv[0].t = 'Konya Selçuklu\'da altı katlı bina çöktü';
  const r2 = await runNobet(db, opt(2));
  assert.equal(r2.status, 'tamam');
  const st = (await db.doc('notify_state/news').get()).data().stories.find((s) => /Konya/.test(s.title));
  assert.equal(st.srcs.length, 2);
  assert.equal(r2.acil, 1);
  assert.equal(ozet.length, 1);
  assert.equal(ozet[0].yalnizAcil, true);
  assert.equal(x, 1);

  // Ana tur sürerken nöbet atlanır; ana tur nöbetin bitmesini bekler; kilitler açılır
  let icerde = '';
  const t = await anaTur(db, async () => { icerde = (await runNobet(db, opt(3))).status; });
  assert.deepEqual([t.status, icerde], ['tamam', 'ana tur']);
  assert.equal(await kilit.acquire(db, KILIT, { owner: 'nobet', ttlMs: 60_000 }), true);
  let bekledi = 0; let calisti = false;
  await anaTur(db, async () => { calisti = true; }, { uyu: async () => { bekledi += 1; if (bekledi === 2) await kilit.release(db, KILIT, { owner: 'nobet' }); } });
  assert.deepEqual([bekledi, calisti], [2, true]);
  // Hata olsa da kilit bırakılır; önceki tur bitmezse tur atlanır
  await assert.rejects(anaTur(db, async () => { throw new Error('x'); }));
  assert.equal(await kilit.acquire(db, KILIT, { owner: 'eski', ttlMs: 60_000 }), true);
  let saat = Date.now();
  assert.equal((await anaTur(db, async () => assert.fail('çalışmamalı'), { saat: () => saat, uyu: async (ms) => { saat += ms; }, bekleMs: 9_000 })).status, 'önceki tur sürüyor');
  await kilit.release(db, KILIT, { owner: 'eski' });
  await db.doc('app_meta/social').set({ nobet: false });
  assert.equal((await runNobet(db, { ...opt(4), m: yeniBellek() })).status, 'kapalı');
});
