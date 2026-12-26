'use strict';

/** İlk bildirim (emülatör): deneme modunda hiçbir şey gönderilmez; açıkken bir kez gider, hata sahiplenmeyi geri alır. */
const test = require('node:test');
const assert = require('node:assert/strict');

const skip = !process.env.FIRESTORE_EMULATOR_HOST && 'FIRESTORE_EMULATOR_HOST tanımlı değil';

test('ilk bildirim: deneme yalnız kayıt tutar; açıkken tek kez gönderir; kapalı → ilk-bilgi akışından da göndermez', { skip }, async () => {
  const { initializeApp } = require('firebase-admin/app');
  const { getFirestore, Timestamp } = require('firebase-admin/firestore');
  const { ilkBildirim, BELGE } = require('../src/ilk-bildirim');
  const { runIlkBilgi } = require('../src/ilk-bilgi');
  initializeApp({ projectId: 'demo-ilkbildirim' });
  const db = getFirestore();
  const T = Date.parse('2026-12-26T12:00:00Z'); const dk = (n) => T + n * 60_000;
  const v = (t) => ({ title: t, brief: { text: `${t}. Ekipler bölgede çalışıyor.` } });
  const s = (id, title) => ({ id, title, srcs: ['NTV'], first_ms: dk(-4), last_ms: dk(-4), sum: '', url: `https://x.com/${id}` });
  const giden = [];
  const messaging = { sendEach: async (l) => { giden.push(...l); return { successCount: l.length, failureCount: 0, responses: l.map(() => ({ success: true })) }; } };
  const oku = async (y) => (await db.doc(y).get()).data();

  const A = s('a', "Ağrı'da yolcu otobüsü devrildi: 26 yaralı");
  assert.equal((await ilkBildirim(db, A, v("Ağrı'da yolcu otobüsü devrildi, 26 yaralı"), { cift: true, now: T, messaging })).durum, 'dene');
  assert.equal(giden.length, 0);
  assert.equal(await oku('notify_state/gonderilen'), undefined, 'deneme gerçek gönderim hafızasını etkilemez');
  assert.equal((await db.collection('notifications').get()).size, 0, 'uygulamadaki bildirim listesine yazılmaz');
  assert.equal(await ilkBildirim(db, A, v('x'), { cift: true, now: dk(1), messaging }), null, 'aynı haber bir kez işlenir');

  const B = s('b', "Tokat'ta fabrikada patlama meydana geldi");
  const vb = v("Tokat'ta bir fabrikada patlama oldu");
  const [x, y] = await Promise.all([1, 2].map(() => ilkBildirim(db, B, vb, { cift: true, acik: true, now: dk(20), messaging })));
  assert.deepEqual([x, y].filter(Boolean).map((r) => r.durum), ['gitti']);
  assert.equal(giden.length, 1);
  assert.equal(giden[0].data.n_title, 'SON DAKİKA');
  assert.equal((await oku('notify_state/gonderilen')).liste.length, 1);
  assert.equal((await db.collection('notifications').get()).size, 1);

  const bozuk = { sendEach: async () => { throw new Error('ağ'); } };
  const C = s('c', "Rize'de bina çöktü: 4 ölü");
  assert.equal((await ilkBildirim(db, C, v("Rize'de bir bina çöktü, 4 kişi öldü"), { cift: true, acik: true, now: dk(40), messaging: bozuk })).durum, 'hata');
  assert.equal((await oku('notify_state/gonderilen')).liste.length, 1, 'gönderilemeyen haber normal yoldan yine gidebilir');
  assert.deepEqual((await oku(BELGE)).liste.map((e) => e.durum), ['dene', 'gitti', 'hata']);

  // Uçtan uca: ayar yokken İlk bilgi akışı yayımlar, bildirim yalnız kaydedilir
  const D = s('d', "Edirne'de işçi servisi devrildi: 14 yaralı");
  D.first_ms = D.last_ms = dk(57);
  await db.doc('articles/d').set({ title: D.title, source_name: 'NTV', category_id: db.doc('categories/gundem'), published_at: Timestamp.fromMillis(dk(57)) });
  await db.doc('notify_state/news').set({ stories: [D] });
  const generate = async () => ({ text: JSON.stringify({ baslik: "Edirne'de işçileri taşıyan minibüs yol dışına çıktı", ozet: "Edirne'de çalışanları taşıyan minibüs kaza yaptı. Yaralanan 14 kişi hastanelere götürüldü.", noktalar: [], neden: '', gorsel_varlik: '', gorsel_anahtar: '', acil: true }), model: 'sahte' });
  const r = await runIlkBilgi(db, { now: dk(60), hakem: async () => ({ acil: true, cift: true }), generate, messaging });
  assert.equal(r.status, 'tamam');
  assert.equal(giden.length, 1);
  const son = (await oku(BELGE)).liste.at(-1);
  assert.deepEqual([son.id, son.durum, son.dk], ['d', 'dene', 3]);
  assert.equal((await oku('notify_state/ilk_bilgi')).k.d.bildirim, 'dene');
});
