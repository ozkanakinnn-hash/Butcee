'use strict';

// Ortak "gönderildi" hafızası: aynı kişiye aynı haber 24 saatte bir gider (son dakika + bülten + özet)
const test = require('node:test');
const assert = require('node:assert/strict');
const gh = require('../src/gonderilen');
const { planNotifications, bildirimTaze, mansetSec, flasDenetle, BREAKING_TITLE } = require('../src/notify');

const NOW = Date.parse('2026-12-25T10:20:00Z'); // 13:20 TSİ: bülten saatine uzak
const DK = 60_000;
const CALM = "'news_son-dakika' in topics && 'calm' in topics";
const st = (o) => ({ t: ['x'], srcs: ['AA', 'NTV', 'TRT'], first_ms: NOW - 30 * DK, last_ms: NOW - 5 * DK, url: 'u', source: 'AA', image: '', cat: 'gundem', br: false, id: 'h1', title: 'Solunum yolu enfeksiyonlarında mevsimsel artış görülüyor', ...o });
const kategoriler = new Map([['gundem', { name: 'Gündem' }], ['saglik', { name: 'Sağlık' }]]);
const msg = (o = {}) => ({ condition: CALM, notification: { title: BREAKING_TITLE, body: 'Van’da otobüs devrildi\nKaynak: AA' }, data: { article_id: 'h1', title: 'Van’da otobüs devrildi' }, ...o });

function sahteDb(ilk = {}) {
  const docs = { ...ilk };
  const ref = (p) => ({ path: p, get: async () => ({ exists: p in docs, data: () => docs[p] }), set: async (v) => { docs[p] = v; }, update: async (v) => { docs[p] = { ...docs[p], ...v }; } });
  let zincir = Promise.resolve();
  return { docs, doc: ref, runTransaction: (f) => { const p = zincir.then(() => f({ get: (r) => r.get(), set: (r, v) => r.set(v) })); zincir = p.catch(() => {}); return p; } };
}

test('kitle: konu ve koşuldan bulunur', () => {
  assert.deepEqual(gh.kimeOf({ topic: 'bulletin' }), ['tumu', 'dengeli', 'onemli']);
  assert.deepEqual(gh.kimeOf({ condition: CALM }), ['onemli', 'dengeli']);
  assert.deepEqual(gh.kimeOf({ condition: "'news_x' in topics && 'lvl_all' in topics" }), ['tumu']);
  assert.deepEqual(gh.kimeOf({ condition: "'news_x' in topics && 'lvl_balanced' in topics" }), ['dengeli']);
});

test('aynı olay: benzer başlık eşleşir, farklı yerdeki benzer olay eşleşmez', () => {
  assert.equal(gh.ayniOlay('Solunum yolu artışı mevsimsel: Salgın durumu yok', 'Bakanlık: Solunum yolu artışı mevsimsel, salgın yok'), true);
  assert.equal(gh.ayniOlay("Van'da otobüs şarampole yuvarlandı: 12 yaralı", "Bolu'da otobüs şarampole yuvarlandı: 3 yaralı"), false);
  assert.equal(gh.ayniMetin('Eski belediye başkanı tahliye edildi', 'Eski belediye başkanı tahliye edildi.'), true);
  assert.equal(gh.ayniMetin('Çöken binada can kaybı 3’e yükseldi', 'Çöken binada can kaybı 5’e yükseldi'), false);
});

test('sahiplenme: aynı metin ve aynı bülten ikinci kez gitmez; gelişme farklı metinle gider; hata olursa bırakılır', async () => {
  const db = sahteDb();
  const k = gh.kayit(msg(), { now: NOW, tur: 'onemli' });
  assert.deepEqual(await gh.sahiplen(db, [k], NOW), ['']);
  assert.match((await gh.sahiplen(db, [gh.kayit(msg(), { now: NOW + 90 * DK, tur: 'gelisme' })], NOW + 90 * DK))[0], /aynı metin/);
  const yeni = msg({ notification: { title: BREAKING_TITLE, body: 'Van’daki kazada can kaybı 5’e çıktı\nKaynak: AA' } });
  assert.deepEqual(await gh.sahiplen(db, [gh.kayit(yeni, { now: NOW + 95 * DK, tur: 'gelisme' })], NOW + 95 * DK), ['']);
  const tumu = msg({ condition: "'news_gundem' in topics && 'lvl_all' in topics" });
  assert.deepEqual(await gh.sahiplen(db, [gh.kayit(tumu, { now: NOW, tur: 'ozet' })], NOW), [''], 'farklı kitle');
  assert.deepEqual(await gh.sahiplen(db, [k], NOW + 26 * 60 * DK), [''], '24 saat sonra unutulur');
  const b = { topic: 'bulletin', notification: { title: 'Sabah Bülteni', body: 'A haberi yayımlandı' }, data: { article_id: 'z' } };
  const bk = gh.kayit(b, { now: NOW, tur: 'bulten', anahtar: 'bulten:2026-12-25#am' });
  const [r1, r2] = await Promise.all([gh.sahiplen(db, [bk], NOW), gh.sahiplen(db, [bk], NOW)]);
  assert.deepEqual([r1[0] === '', r2[0] === ''].sort(), [false, true], 'iki iş aynı anda: biri gönderir');
  await gh.birak(db, [bk]);
  assert.deepEqual(await gh.sahiplen(db, [bk], NOW), ['']);
});

test('24 Aralık örneği: önemli gelişme gittikten sonra Dengeli özete ve yeniden önemli gelişmeye girmez', () => {
  const plan = (stories, gonderilen, now = NOW, state = {}) => planNotifications({ results: [], categories: kategoriler, now, gonderilen,
    state: { stories, balanced: { pending: { gundem: { category_id: 'gundem', name: 'Gündem', count: 1 } } }, all: { pending: { gundem: { category_id: 'gundem', name: 'Gündem', count: 1 } } }, bulletin: { briefing_key: '2026-12-25#noon', last: '2026-12-25#noon' }, ...state } });
  const ilk = plan([st({})], []);
  assert.equal(ilk.messages.filter((m) => m.condition === CALM).length, 1);
  assert.equal(ilk.messages.filter((m) => /lvl_balanced/.test(m.condition)).length, 0, 'aynı kişiye ikinci kez özet yok');
  assert.equal(ilk.messages.filter((m) => /lvl_all/.test(m.condition)).length, 1, '"Tümü" ayrı kitle: özet gider');
  // Aynı olay başka kümede (başka kimlik, benzer başlık), 90 dk sonra
  const kayit = [{ id: 'h1', t: 'Solunum yolu enfeksiyonlarında mevsimsel artış görülüyor', a: '', at: NOW - 90 * DK, kime: ['onemli', 'dengeli'], n: 3, lvl: 2, dev: [] }];
  const ikinci = plan([st({ id: 'h2', title: 'Solunum yolu enfeksiyonlarında mevsimsel artış uyarısı' })], kayit);
  assert.equal(ikinci.messages.filter((m) => m.condition === CALM).length, 0);
  // Yalnız Dengeli'ye özet gittiyse son dakika yalnız "Sadece önemli"ye gider
  const ucuncu = plan([st({})], [{ ...kayit[0], kime: ['dengeli'] }]);
  assert.ok(ucuncu.messages.some((m) => /'lvl_important' in topics/.test(m.condition)));
  assert.ok(!ucuncu.messages.some((m) => m.condition === CALM));
});

test('bülten manşeti: bildirilmemiş ilk haber', () => {
  const p = [{ id: 'a', title: 'KAAN ilk uçuşunu tamamladı' }, { id: 'b', title: 'Yeni vergi paketi Mecliste' }];
  assert.deepEqual(mansetSec(p, [{ id: 'a', at: NOW, kime: ['tumu'] }], NOW).map((x) => x.id), ['b', 'a']);
  assert.deepEqual(mansetSec(p, [], NOW).map((x) => x.id), ['a', 'b']);
});

test('yaş, bildirim eşiğine ulaşılan andan sayılır (en çok 12 saat); eşiği eskiden geçmiş olay yeni sayılmaz', () => {
  const s = { title: 'Meclis bütçeyi kabul etti', first_ms: NOW - 8 * 60 * DK };
  assert.equal(bildirimTaze(s, NOW), false);
  assert.equal(bildirimTaze({ ...s, esik_ms: NOW - 30 * DK }, NOW), true);
  assert.equal(bildirimTaze({ ...s, esik_ms: NOW - 150 * DK }, NOW), false);
  assert.equal(bildirimTaze({ ...s, first_ms: NOW - 13 * 60 * DK, esik_ms: NOW }, NOW), false);
  assert.equal(bildirimTaze({ ...s, title: 'Komisyon bugün toplanıyor', esik_ms: NOW }, NOW), false, 'geçmiş süreç başlığı');
  const guclu = ['Anadolu Ajansı', 'TRT Haber', 'NTV', 'Hürriyet', 'Sözcü'];
  const p = (o) => planNotifications({ results: [], categories: kategoriler, now: NOW, state: { stories: [st({ srcs: guclu, first_ms: NOW - 8 * 60 * DK, ...o })] } }).nextState.stories[0];
  assert.equal(p({ dogruluk: 60 }).esik_ms, NOW, 'eşik bu turda aşıldı');
  assert.equal(p({ dogruluk: 90 }).esik_ms, NOW - 8 * 60 * DK, 'alan yokken eşiği geçmiş olay');
});

test('FLAŞ hakemi: acil değilse "Tümü" bildirimi düşer, önemli gelişme başlığıyla gider; yanıt yoksa değişmez', async () => {
  const story = st({ title: 'İdlib’de savaşta zarar gören mozaik onarıldı' });
  const db = sahteDb({ 'articles/h1': {} });
  const m = (tur) => ({ ...msg({ data: { article_id: 'h1', title: story.title } }), plan: { tur } });
  const ns = { stories: [story] };
  let cagri = 0;
  const hayir = async () => { cagri += 1; return { acil: false, kim: 'openai' }; };
  const r = await flasDenetle(db, [m('son_dakika'), m('onemli')], ns, { now: NOW, hakem: hayir });
  assert.equal(r.length, 1);
  assert.equal(r[0].notification.title, '⚡ ÖNEMLİ GELİŞME');
  assert.equal(cagri, 1, 'aynı olay için bir kez sorulur');
  assert.equal(db.docs['articles/h1'].sd_hakem, false);
  assert.equal(ns.hakem.h1.acil, false);
  const r2 = await flasDenetle(db, [m('son_dakika')], { stories: [story] }, { now: NOW, hakem: async () => { throw new Error('yok'); } });
  assert.equal(r2[0].notification.title, BREAKING_TITLE);
});
