'use strict';

/** 27 Aralık düzeltmeleri uçtan uca (emülatör, sahte modeller): olgu denetimi, geri dönen sekme, iki yayıncılı deneme. */
const test = require('node:test');
const assert = require('node:assert/strict');

const skip = !process.env.FIRESTORE_EMULATOR_HOST && 'FIRESTORE_EMULATOR_HOST tanımlı değil';
let db;
if (!skip) {
  require('firebase-admin/app').initializeApp({ projectId: 'demo-olgu' });
  db = require('firebase-admin/firestore').getFirestore();
}
const now = Date.parse('2026-12-27T11:00:00Z');
const { storyTokens } = require('../src/importance');
const hikaye = (id, title, srcs, more = []) => ({ id, title, url: `https://x.com/${id}`, source: srcs[0], srcs, seen: srcs.map(() => now - 5 * 60_000), first_ms: now - 6 * 60_000, last_ms: now - 5 * 60_000, sum: '', cat: 'dunya', t: storyTokens(title), br: false, more });
const koy = async (l) => { await db.doc('notify_state/news').set({ stories: l }); for (const s of l) await db.doc(`articles/${s.id}`).set({ title: s.title, category_id: db.doc(`categories/${s.cat}`) }); };
const al = async (id) => (await db.doc(`articles/${id}`).get()).data();

test('olgu denetimi: ayar yokken yalnız not eder; açıkken yeniden yazdırır, düzelmezse yayına almaz', { skip }, async () => {
  const { runBriefs } = require('../src/editor-ozet');
  const baslik = "Finlandiya'da Rusya'ya ait olduğu şüphelenilen askeri uçak hava sahasını ihlal etti";
  const j = (b, o) => ({ text: JSON.stringify({ baslik: b, ozet: o, noktalar: [], neden: '', acil: false }), model: 'sahte' });
  const YANLIS = j('Finlandiya, Rus uçağının hava sahasına izinsiz girdi', 'Finlandiya, Rusya kaynaklı olduğu düşünülen bir uçağın hava sahasına izinsiz girdi. Olayın ayrıntıları araştırılıyor.');
  const DOGRU = j('Finlandiya: Rus olduğundan şüphelenilen uçak hava sahamıza girdi', "Finlandiya'nın hava sahasına, Rusya'ya ait olduğundan şüphelenilen bir askeri uçak izinsiz girdi. Olay araştırılıyor.");
  const denetGen = async (p) => ({ text: JSON.stringify({ hatalar: /Başlık: Finlandiya, Rus uçağının/.test(p) ? [{ yazilan: 'Finlandiya, Rus uçağının hava sahasına izinsiz girdi', kaynakta: 'askeri uçak hava sahasını ihlal etti', neden: 'özne ters' }] : [] }) });
  const calis = async (id, ayar, generate) => {
    await db.doc('app_meta/ai').set({ verify_min: 30, brief_pacing: false, ...ayar });
    await db.doc('notify_state/brief').delete();
    await koy([hikaye(id, baslik, ['NTV', 'BBC Türkçe'], [{ id: `${id}2`, s: 'BBC Türkçe', t: "Finlandiya Rusya'yı yeni bir hava sahası ihlaliyle suçladı", ms: now }])]);
    const r = await runBriefs(db, { now, generate, denetGen, findVisual: async () => null });
    return { r: r.out[0], a: await al(id) };
  };
  let x = await calis('n1', {}, async () => YANLIS);
  assert.equal(x.r.status, 'yayında', JSON.stringify(x.r));
  assert.equal(x.a.yz_olgu[0].a, 'baslik', 'not edildi');
  let n = 0;
  x = await calis('n2', { olgu_denetim: true }, async () => { n += 1; return n === 1 ? YANLIS : DOGRU; });
  assert.match(x.a.ai_title, /şüphelenilen uçak/, JSON.stringify(x.r));
  x = await calis('n3', { olgu_denetim: true }, async () => YANLIS);
  assert.equal(x.r.status, 'atıldı');
  assert.equal(x.a.ai_title, undefined);
  x = await calis('n4', { olgu_denetim: false }, async () => YANLIS);
  assert.equal(x.a.yz_olgu, undefined, 'kapalıyken sorulmaz');
});

test('içeriğe göre taşınan haber, yayıncının ekonomi akışı yüzünden geri dönmez', { skip }, async () => {
  const { findExisting, reassignToTopicCategory } = require('../src/ingest');
  const eko = db.doc('categories/ekonomi');
  const aday = [{ id: 't1', data: { title: 'x', content_hash: 'h1', original_url: 'https://x.com/t1' } }];
  const oku = async (ek) => { await db.doc('articles/t1').set({ title: 'x', content_hash: 'h1', category_id: db.doc('categories/gundem'), ...ek }); return (await findExisting(db, aday)).existing; };
  assert.equal(await reassignToTopicCategory(db, await oku({ kategori_ilk: 'ekonomi' }), eko), 0);
  assert.equal((await al('t1')).category_id.id, 'gundem');
  assert.equal(await reassignToTopicCategory(db, await oku({}), eko), 1, 'taşınmamış haber eskisi gibi');
});

test('iki yayıncı aynı anda: haber yayındaysa yalnız deneme kaydı düşer, haber değişmez', { skip }, async () => {
  const { runIlkBilgi } = require('../src/ilk-bilgi');
  const s = { ...hikaye('p1', "Pendik'te bir binada patlama: Yaralılar var", ['TRT Haber', 'Yeni Şafak'], [{ id: 'p2', s: 'Yeni Şafak', t: "Pendik'te patlama", ms: now }]), cat: 'gundem' };
  await db.doc('notify_state/ilk_bilgi').delete(); await db.doc('notify_state/ilk_bildirim').delete();
  await db.doc('app_meta/social').set({});
  await koy([s]);
  let soru = 0; let giden = 0;
  const hakem = async () => { soru += 1; return { acil: true, cift: true }; };
  const messaging = { sendEach: async (l) => { giden += l.length; return { successCount: l.length, responses: l.map(() => ({ success: true })) }; } };
  await runIlkBilgi(db, { now, hakem, messaging });
  assert.equal(soru, 0, 'özeti yokken hakeme sorulmaz');
  await db.doc('articles/p1').update({ verified: true, ai_title: "Pendik'te bir binada patlama yaşandı", brief: { text: "İstanbul'un Pendik ilçesindeki bir binada patlama yaşandı. Yaralananlar hastaneye götürüldü." } });
  const once = await al('p1');
  await runIlkBilgi(db, { now: now + 60_000, hakem, messaging });
  await runIlkBilgi(db, { now: now + 120_000, hakem, messaging });
  const l = (await db.doc('notify_state/ilk_bildirim').get()).data().liste;
  assert.equal(soru, 1);
  assert.equal(giden, 0, 'bildirim gitmez');
  assert.deepEqual([l.length, l[0].durum], [1, 'dene'], JSON.stringify(l));
  assert.match(l[0].m, /yalnız TRT Haber ve Yeni Şafak verdi/);
  assert.deepEqual(await al('p1'), once);
});
