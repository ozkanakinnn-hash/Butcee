'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const D = require('../src/devam');
const gh = require('../src/gonderilen');
const ORNEK = require('../src/devam-ornek.json');

const NOW = Date.parse('2026-12-24T12:00:00Z');
const sa = 3_600_000;
const SD = "'news_son-dakika' in topics";
const kayit = (ek = {}) => ({ id: 'k1', t: "Konya'da çöken binada 2 kişi hayatını kaybetti", a: "Konya'da çöken binada 2 kişi hayatını kaybetti",
  o: "Konya'da 5 katlı binada kısmi çökme meydana geldi. Enkazdan 11 kişi kurtarıldı.", at: NOW - 3 * sa, kime: ['onemli', 'dengeli'], tur: 'onemli', dev: ['olum'], hedef: `${SD} && 'calm' in topics`, ...ek });
const h = (id, s, t, o = '', ms = NOW - 60_000) => ({ id, s, t, o, ms });
const YENI = [h('n1', 'Anadolu Ajansı', "Konya'da kısmen çöken binada can kaybı 3'e yükseldi", "Sağlık Bakanı Kemal Memişoğlu, hayatını kaybeden kişi sayısının 3'e yükseldiğini açıkladı."),
  h('n2', 'Hürriyet', "Konya'da çöken binada can kaybı 3'e yükseldi", 'Bilirkişi heyeti inceleme başlattı.')];
const GELISME = { tur: 'gelisme', kanit: [1, 2], baslik: "Konya'da çöken binada can kaybı 3 oldu", ozet: "Sağlık Bakanı Memişoğlu, Konya'daki çökmede ölenlerin sayısının 3 olduğunu duyurdu." };
const yanit = (o) => async () => ({ text: JSON.stringify(o), model: 'groq:x' });

function sahteDb(docs = {}) {
  return { docs, doc: (p) => ({ get: async () => ({ exists: p in docs, data: () => docs[p] }), set: async (v) => { docs[p] = v; }, update: async (v) => { docs[p] = { ...docs[p], ...v }; } }),
    collection: (c) => ({ doc: (id) => ({ id, c }) }), batch: () => ({ set: (r, v) => { docs[`${r.c}/${r.id}`] = v; }, commit: async () => {} }) };
}

test('yeni gelişme: aynı kitleye "YENİ GELİŞME" başlığıyla gider ve uygulamadaki haberi günceller', async () => {
  const db = sahteDb({ 'articles/k1': { original_url: 'https://ornek.com/1', ai_title: 'Eski', brief: { text: 'Bina gece çöktü.', points: ['Ekipler geldi'] } } });
  const [m, ...kalan] = await D.runDevam(db, { haberler: YENI, gonderilen: [kayit()], now: NOW, gen: yanit(GELISME) });
  assert.equal(kalan.length, 0);
  assert.equal(m.notification.title, 'YENİ GELİŞME');
  assert.equal(m.condition, `${SD} && 'calm' in topics`);
  assert.deepEqual(m.kime, ['onemli', 'dengeli']);
  assert.match(m.notification.body, /can kaybı 3 oldu\n.*\nAnadolu Ajansı, Hürriyet$/);
  assert.ok(!/\p{Extended_Pictographic}/u.test(m.notification.title + m.notification.body));
  assert.equal(m.android.notification.tag, 'major_k1', 'telefondaki eski bildirimin yerine geçer');
  await m.once();
  const a = db.docs['articles/k1'];
  assert.equal(a.ai_title, GELISME.baslik);
  assert.ok(a.brief.text.startsWith('Sağlık Bakanı') && a.brief.text.endsWith('Bina gece çöktü.'));
  assert.equal(a.devam.tur, 'gelisme');
  assert.equal(db.docs[D.BELGE].gelisme, 1);
});

test('sınırlar: 90 dk dolmadan, gece ve olay başına 2 gelişmeden sonra gitmez; aynı haberlerle yeniden sorulmaz', async () => {
  let soru = 0;
  const gen = async (p) => { soru += 1; return yanit(GELISME)(p); };
  const dene = (gonderilen, ek = {}, db = sahteDb({ 'articles/k1': {} })) => D.runDevam(db, { haberler: YENI, gonderilen, now: NOW, gen, ...ek });
  assert.equal((await dene([kayit({ at: NOW - 60 * 60_000 })])).length, 0);
  assert.equal((await dene([kayit()], { gece: true })).length, 0);
  assert.equal((await dene([kayit({ at: NOW - 10 * sa }), kayit({ at: NOW - 7 * sa, tur: 'gelisme' }), kayit({ at: NOW - 4 * sa, tur: 'gelisme' })])).length, 0);
  assert.equal((await dene([kayit({ tur: 'ozet' })])).length, 0, 'kategori özeti izlenmez');
  assert.equal(soru, 0, 'sınırdaki olay yapay zekâya sorulmaz');
  // gece biriken haber sabah sorulur
  const db = sahteDb({ 'articles/k1': {} });
  await dene([kayit()], { gece: true }, db);
  assert.equal((await dene([kayit()], { haberler: [], now: NOW + 60_000 }, db)).length, 1);
  assert.equal((await dene([kayit()], { haberler: [], now: NOW + 2 * sa }, db)).length, 0, 'yeni haber yoksa tekrar sorulmaz');
  assert.equal(soru, 1);
});

test('denetim: uydurma rakam, tek zayıf kaynak, yeni bilgi taşımayan metin ve "yok" kararı gitmez', () => {
  const [o] = D.olaylar([kayit()], NOW);
  const d = (ek, items = YENI) => D.denetle({ ...GELISME, ...ek }, o, items);
  assert.ok(d({}).ok);
  assert.match(d({ baslik: "Konya'da çöken binada can kaybı 7 oldu" }).neden, /rakam: 7/);
  assert.equal(d({ kanit: [1] }, [h('n', 'Webtekno', YENI[0].t, YENI[0].o)]).neden, 'tek kaynak');
  assert.match(d({ kanit: [] }).neden, /kanıt yok/);
  assert.match(d({ tur: 'yok', neden: 'veda töreni' }).neden, /veda töreni/);
  assert.equal(d({ baslik: "Konya'daki 5 katlı bina çöktü", ozet: "Konya'da 5 katlı binada çökme meydana geldi, enkazdan 11 kişi kurtarıldı." }).neden, 'yeni bilgi yok');
  assert.match(d({ ozet: 'Bilirkişi geldi! Ölenlerin sayısı 3 oldu.' }).neden, /yasak/);
});

const YANLIS = kayit({ t: "Artvin'de iskele çöktü, 4 işçi hayatını kaybetti", a: "Artvin'de iskele çöktü, 4 işçi hayatını kaybetti", o: "Artvin'in Hopa ilçesinde iskelenin çökmesi sonucu 4 işçi hayatını kaybetti." });
const VALI = h('v', 'TRT Haber', "Artvin Valiliği: Hopa'daki kazada ölen işçi sayısı 2", "Valilik, 4 işçinin öldüğü bilgisinin doğru olmadığını, 2 işçinin hayatını kaybettiğini açıkladı.");
const DUZ = { tur: 'duzeltme', kanit: [1], baslik: "Artvin'deki iskele kazasında ölenlerin sayısı 2", ozet: "Artvin Valiliği, Hopa'daki kazada 2 işçinin öldüğünü duyurdu.", yanlis: '4 işçi hayatını kaybetti', dogru: '2 işçi hayatını kaybetti' };

test('düzeltme: resmî açıklamayla, yanlış ve doğru birlikte yazılarak, bir kez gider; haber de düzelir', async () => {
  const db = sahteDb({ 'articles/k1': { ai_title: YANLIS.t, brief: { text: YANLIS.o, points: ['4 işçi öldü'], why: 'x' } } });
  let n = 0;
  const gen = async () => { n += 1; return { text: JSON.stringify(n === 1 ? DUZ : { onay: true }) }; };
  const [m] = await D.runDevam(db, { haberler: [VALI], gonderilen: [{ ...YANLIS, at: NOW - 20 * 60_000 }], now: NOW, gen });
  assert.equal(n, 2, 'ikinci model de onayladı');
  assert.equal(m.notification.title, 'DÜZELTME');
  assert.match(m.notification.body, /Daha önce "4 işçi hayatını kaybetti" yazmıştık\. Doğrusu: 2 işçi hayatını kaybetti\./);
  await m.once();
  const a = db.docs['articles/k1'];
  assert.match(a.brief.text, /^Düzeltme: /);
  assert.deepEqual(a.brief.points, [], 'eski maddeler yanlış bilgiyi taşımaz');
  // ikinci düzeltme ortak hafızada engellenir; gelişme değil düzeltme sayıldığı için 90 dk beklemez
  const k = gh.kayit(m, { now: NOW, ...m.plan });
  assert.equal(gh.engel([YANLIS], k, NOW), '');
  assert.equal(gh.engel([YANLIS, k], { ...k, a: 'Başka metinle ikinci düzeltme' }, NOW + 1), 'düzeltme gönderildi');
});

test('düzeltme: ikinci model reddederse, tek resmî olmayan kaynaksa, biz yazmadıysak ya da sayı arttıysa gitmez', async () => {
  const [o] = D.olaylar([YANLIS], NOW);
  const d = (ek, items = [VALI]) => D.denetle({ ...DUZ, ...ek }, o, items).neden;
  assert.equal(d({}), '');
  assert.match(d({}, [h('z', 'NTV', "Artvin'deki kazada 2 işçi öldü")]), /resmî açıklama ya da ikinci/);
  assert.equal(d({ kanit: [1, 2] }, [h('z', 'NTV', "Artvin'deki kazada 2 işçi öldü"), h('y', 'Sözcü', "Artvin'de ölen işçi sayısı 2")]), '', '2 bağımsız yayıncı yeter');
  assert.match(d({ kanit: [1, 2] }, [h('z', 'Hürriyet', "Artvin'deki kazada 2 işçi öldü"), h('y', 'CNN Türk', "Artvin'de ölen işçi sayısı 2")]), /ikinci bağımsız/, 'aynı medya grubu tek sayılır');
  assert.match(d({ yanlis: 'Okullar tatil edildi' }), /biz yazmadık/);
  assert.match(d({ yanlis: '4 ölü', dogru: '6 ölü' }, [h('v', 'TRT Haber', 'Valilik düzeltti: Artvin kazasında 6 ölü', '4 işçi bilgisi doğru değil')]), /sayı arttı|rakam/);
  let n = 0;
  const r = await D.sor(o, [VALI], async () => { n += 1; return { text: JSON.stringify(n === 1 ? DUZ : { onay: false, neden: 'kaynak desteklemiyor' }) }; });
  assert.equal(r.ok, null);
  assert.match(r.neden, /ikinci denetim/);
});

test('kitle: birden çok kitleye giden haberde koşullar birleşir, 5 konuyu aşmaz; eski kayıtta kitle adından kurulur', () => {
  const [o] = D.olaylar([kayit(), kayit({ kime: ['tumu'], hedef: `${SD} && 'lvl_all' in topics` })], NOW);
  assert.equal(D.hedefKosul(o), `(${SD} && 'calm' in topics) || (${SD} && 'lvl_all' in topics)`);
  assert.equal(D.hedefKosul({ hedef: [], kime: ['tumu'] }), `${SD} && 'lvl_all' in topics`);
  assert.equal(D.hedefKosul({ hedef: [], kime: ['tumu', 'dengeli', 'onemli'] }), SD);
  assert.ok((D.hedefKosul({ hedef: ['a in topics && b in topics', 'c in topics && d in topics', 'e in topics && f in topics'], kime: [] }).match(/in topics/g)).length <= 5);
});

test('olay eşleştirme: başka olay ve ilk haberin kendisi sayılmaz', () => {
  const [o] = D.olaylar([kayit()], NOW);
  assert.ok(D.ait(o, YENI[0], null));
  assert.ok(!D.ait(o, h('x', 'NTV', "Malatya'da 4,2 büyüklüğünde deprem"), null));
  assert.ok(!D.ait(o, h('k1', 'NTV', YENI[0].t), null));
});

test('örnekler: gelişme ve düzeltme beklenenler yapay zekâya sorulur', () => {
  assert.ok(ORNEK.length >= 10);
  for (const [i, e] of ORNEK.entries()) {
    const [o, items] = D.ornekOlay(e, i, NOW);
    assert.equal(items.length, e.h.length);
    if (e.b === 'duzeltme') assert.equal(D.onEleme(o, items), 'duzeltme', e.a);
    if (e.b === 'gelisme') assert.ok(D.onEleme(o, items), e.a);
  }
});

test('gönderim: bildirilmiş olay eski yoldan "ÖNEMLİ GELİŞME" diye ikinci kez seçilmez, devamı kendi başlığıyla gider', async () => {
  const { sendNewsNotifications } = require('../src/notify');
  const ts = (ms) => ({ toMillis: () => ms });
  const art = (x) => ({ id: x.id, data: { title: x.t, summary: x.o, source_name: x.s, original_url: `https://ornek.com/${x.id}`, category_id: { id: 'gundem' }, published_at: ts(x.ms) } });
  const story = { id: 'k1', t: require('../src/importance').storyTokens(kayit().t), srcs: ['NTV', 'TRT Haber', 'Sözcü'], first_ms: NOW - 4 * sa, last_ms: NOW - 3 * sa, title: kayit().t, url: 'u', source: 'NTV', image: '', cat: 'gundem', br: true, sum: '', dev: ['olum'], pending_dev: [], notified_ms: NOW - 3 * sa, notified_level: 2, notified_srcs: 3, notify_count: 1 };
  const docs = { 'app_meta/ai': { notify_verified: false }, 'app_meta/social': {}, 'notify_state/news': { stories: [story], ai_decisions: { k1: { ok: true, at: NOW, neden: 'x' } } },
    'notify_state/gonderilen': { liste: [kayit()] }, 'articles/k1': { ai_title: kayit().t, brief: { text: kayit().o } } };
  const db = sahteDb(docs);
  const giden = [];
  const messaging = { sendEach: async (ms) => { giden.push(...ms); return { successCount: ms.length, failureCount: 0, responses: ms.map(() => ({ success: true })) }; } };
  await sendNewsNotifications(db, [{ addedArticles: YENI.map(art) }], new Map([['gundem', { name: 'Gündem' }]]), { messaging, now: NOW, judge: async () => ({ text: '{}' }), hakem: async () => null, devamGen: yanit(GELISME) });
  assert.deepEqual(giden.filter((m) => m.data.article_id === 'k1' && m.data.n_title !== 'Gündem').map((m) => m.data.n_title), ['YENİ GELİŞME']);
  const son = docs['notify_state/gonderilen'].liste.at(-1);
  assert.equal(son.tur, 'gelisme');
  assert.equal(son.d, 1);
  assert.deepEqual(son.kime, ['onemli', 'dengeli']);
  assert.equal(docs['articles/k1'].devam.tur, 'gelisme');
});

test('Türkçe harfleri düşen ya da kopya metin öteki sağlayıcıya bir kez yeniden yazdırılır; yine bozuksa gitmez', async () => {
  assert.equal(D.harfsiz("Edremit'teki silahli saldirinin suphelisi yakalandi"), true);
  assert.equal(D.harfsiz("Edremit'teki silahlı saldırının şüphelisi yakalandı"), false);
  assert.equal(D.harfsiz('NATO'), false);
  // Doğru yazılmış ama Türkçe harfi az olan başlık elenmez
  assert.equal(D.harfsiz('Merkez Bankası politika faizini sabit tuttu', ['Merkez Bankası faizi sabit tuttu']), false);
  assert.equal(D.harfsiz('Bakan Fidan Moskova\'da temaslara devam', ['Dışişleri Bakanı Fidan Moskova\'da']), false);
  // Kısmen düşen harf kaynakla karşılaştırılarak yakalanır
  assert.equal(D.harfsiz("Boğaz'da gemi trafigi yeniden açıldı", ["İstanbul Boğazı'nda gemi trafiği açıldı"]), true);
  assert.equal(D.harfsiz("Istanbul Bogazi yeniden açıldı", ["İstanbul Boğazı açıldı"]), true);
  assert.equal(D.harfsiz("Boğaz'da gemi trafiği yeniden açıldı", ["İstanbul Boğazı'nda gemi trafiği açıldı"]), false);
  const bozuk = { ...GELISME, baslik: "Konya'da coken binada can kaybi 3 oldu", ozet: "Saglik Bakani Memisoglu, Konya'daki cokmede olenlerin sayisinin 3 oldugunu duyurdu." };
  const [o] = D.olaylar([kayit()], NOW);
  const istekler = [];
  const sirayla = (...y) => async (p, ek) => { istekler.push([p, ek]); return { text: JSON.stringify(y[Math.min(istekler.length, y.length) - 1]), model: 'groq:x' }; };
  const iyi = await D.sor(o, YENI, sirayla(bozuk, GELISME));
  assert.equal(iyi.ok.baslik, GELISME.baslik);
  assert.equal(istekler.length, 2);
  assert.deepEqual(istekler[1][1], { sona: 'groq' });
  assert.match(istekler[1][0], /Türkçe harfler eksik/);
  istekler.length = 0;
  const kotu = await D.sor(o, YENI, sirayla(bozuk, bozuk));
  assert.equal(kotu.ok, null);
  assert.equal(istekler.length, 2, 'en çok bir kez yeniden denenir');
});

test('yazım: düşen kesme işareti geri konur, her kelimesi büyük başlık cümle düzenine çevrilir', () => {
  assert.equal(D.kesmeOnar('Konyada çöken binada can kaybı arttı', ["Konya'da kısmen çöken bina"]), "Konya'da çöken binada can kaybı arttı");
  assert.equal(D.kesmeOnar("Konya'da Bakanlar toplandı", ["Konya'da Bakan'lar"]).startsWith("Konya'da"), true);
  const [o] = D.olaylar([kayit()], NOW);
  const s = D.denetle({ ...GELISME, baslik: 'Konyada Çöken Binada Can Kaybı 3 Oldu' }, o, YENI);
  assert.equal(s.ok && s.ok.baslik, "Konya'da çöken binada can kaybı 3 oldu", s.neden);
});
