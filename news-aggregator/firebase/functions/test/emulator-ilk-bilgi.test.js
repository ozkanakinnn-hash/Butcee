'use strict';

/** İlk bilgi yaşam döngüsü (emülatör + sahte hakem/yazar): yayın → doğrulama ya da 30 dk'da kaldırma. */
const test = require('node:test');
const assert = require('node:assert/strict');

const skip = !process.env.FIRESTORE_EMULATOR_HOST && 'FIRESTORE_EMULATOR_HOST tanımlı değil';

test('ilk bilgi: hakem onayıyla yalnız uygulamada; ret/yanıtsızlıkta gösterilmez; ikinci yayıncıyla normal haber; yoksa 30 dk sonra kalkar', { skip }, async () => {
  const { initializeApp } = require('firebase-admin/app');
  const { getFirestore, Timestamp } = require('firebase-admin/firestore');
  const { runIlkBilgi } = require('../src/ilk-bilgi');
  const { runBriefs } = require('../src/editor-ozet');
  const { runSonDakikaTemizle } = require('../src/sondakika-temizle');
  initializeApp({ projectId: 'demo-ilkbilgi' });
  const db = getFirestore();
  const T0 = Date.now(); const dk = (n) => T0 + n * 60_000;
  const { storyTokens } = require('../src/importance');
  const h = (id, title, src) => ({ id, title, url: `https://x.com/${id}`, source: src, srcs: [src], seen: [dk(-5)], first_ms: dk(-5), last_ms: dk(-5), sum: '', cat: 'gundem', t: storyTokens(title), br: false });
  const A = h('a', 'Artvin\'de otel inşaatında iskele çöktü, 3 işçi hayatını kaybetti', 'NTV');
  const B = h('b', 'Mersin limanında büyük patlama meydana geldi', 'Hürriyet');
  const C = h('c', 'Edirne\'de özel hastanede yangın çıktı', 'Sözcü');
  const D = h('d', 'Sinop açıklarında balıkçı teknesi battı, ölü ve yaralılar var', 'NTV');
  const koy = async (l) => db.doc('notify_state/news').set({ stories: l });
  for (const s of [A, B, C, D]) await db.doc(`articles/${s.id}`).set({ title: s.title, source_name: s.srcs[0], category_id: db.doc('categories/gundem'), published_at: Timestamp.fromMillis(dk(-5)) });
  const metin = {
    a: { baslik: 'Artvin\'deki otel şantiyesinde iskele kazası can aldı', ozet: 'Artvin\'deki bir otel şantiyesinde kurulu iskele yıkıldı. Kazada çalışanlardan 3\'ü yaşamını yitirdi.' },
    b: { baslik: 'Mersin\'de liman sahasını sarsan patlama', ozet: 'Mersin\'deki liman sahasında güçlü bir patlama yaşandı. Olayla ilgili ayrıntılar henüz paylaşılmadı.' },
  };
  const generate = async (p) => { const m = /Artvin/.test(p) ? metin.a : metin.b; return { text: JSON.stringify({ ...m, noktalar: [], neden: '', gorsel_varlik: '', gorsel_anahtar: '', acil: true }), model: 'sahte' }; };
  const kararlar = { a: { acil: true }, b: { acil: true }, c: { acil: false, neden: 'küçük' }, d: null };
  await db.doc('app_meta/ai').set({ verify_min: 50 }); // canlıdaki yayın eşiği
  let soru = 0;
  const hakem = async (_, s) => { soru += 1; return kararlar[s.id]; };

  await koy([A, C]);
  assert.equal((await runIlkBilgi(db, { now: dk(0), hakem, generate })).status, 'tamam');
  await koy([A, B, C, D]);
  await runIlkBilgi(db, { now: dk(1), hakem, generate });
  await runIlkBilgi(db, { now: dk(2), hakem, generate });
  await runIlkBilgi(db, { now: dk(3), hakem, generate });
  assert.equal(soru, 5, 'a, b, c birer kez; yanıtsız kalan d iki kez sorulur');
  const al = async (id) => (await db.doc(`articles/${id}`).get()).data();
  let a = await al('a');
  assert.match(a.ai_title, /^İlk bilgi: Artvin/);
  assert.match(a.brief.text, /yalnız NTV verdi/);
  assert.deepEqual([a.verified, a.site_listed, a.category_id.id, a.sd_seviye], [true, false, 'son-dakika', 'ilk']);
  assert.equal((await al('b')).ilk_bilgi, true);
  for (const id of ['c', 'd']) assert.equal((await al(id)).verified, undefined, `${id} gösterilmez`);
  // Son dakika masası ilk bilgiyi süresinden önce indirmez
  await runSonDakikaTemizle(db, { now: dk(10) });
  assert.equal((await al('a')).category_id.id, 'son-dakika');

  // İkinci yayıncı: editör özeti normal habere çevirir, son dakikada kalır
  const A2 = { ...A, srcs: ['NTV', 'Anadolu Ajansı'], seen: [dk(-5), dk(12)], last_ms: dk(12), more: [{ id: 'a2', s: 'Anadolu Ajansı', t: 'Artvin\'de iskele çöktü: 3 işçi öldü', ms: dk(12) }] };
  await db.doc('articles/a2').set({ title: 'x' });
  await koy([A2, B, C, D]);
  const r = await runBriefs(db, { now: dk(13), yalnizAcil: true, generate, findVisual: async () => null });
  assert.equal(r.out[0].status, 'yayında', JSON.stringify(r));
  await runIlkBilgi(db, { now: dk(14), hakem, generate });
  a = await al('a');
  assert.equal(a.ilk_bilgi, undefined);
  assert.doesNotMatch(a.ai_title, /İlk bilgi/);
  assert.deepEqual([a.verified, a.category_id.id, a.sd_seviye], [true, 'son-dakika', 'son_dakika']);

  // Doğrulanmayan b: 30 dakika sonra kalkar, kendi kategorisine döner
  await runIlkBilgi(db, { now: dk(29), hakem, generate });
  assert.equal((await al('b')).verified, true);
  await runIlkBilgi(db, { now: dk(33), hakem, generate });
  const b = await al('b');
  assert.deepEqual([b.verified, b.category_id.id, b.ai_title, b.sd_at, b.breaking_at, b.ilk_bilgi], [false, 'gundem', undefined, undefined, undefined, undefined]);
  const st = (await db.doc('notify_state/ilk_bilgi').get()).data();
  assert.deepEqual(['a', 'b', 'c', 'd'].map((i) => st.k[i].sonuc), ['teyit', 'kaldirildi', 'red', 'bekle']);
  assert.equal(st.yayin, 2);

  // Hakem denemesi: ayar açıkken geçmiş başlıklar sorulur, hiçbir haber yayımlanmaz; ilk_bilgi kapalıyken de çalışır
  await db.doc('app_meta/social').set({ ilk_bilgi: false, hakem_dene: true });
  const once = (await db.collection('articles').get()).size;
  const ev = async () => ({ text: '{"acil":true,"neden":"x"}' });
  for (let i = 0; i < 8; i += 1) await runIlkBilgi(db, { now: dk(40 + i), hakem, generate: ev });
  const hd = (await db.doc('notify_state/hakem_deneme').get()).data().k;
  assert.equal(Object.keys(hd).length, require('../src/hakem-ornek.json').length);
  assert.equal(hd['0'].acil, true);
  assert.equal((await db.collection('articles').get()).size, once);
});
