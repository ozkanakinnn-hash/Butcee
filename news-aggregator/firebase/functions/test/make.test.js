'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { pickStories, bulletinDue, xText, bulletinPayload, runMake, makeSamples, DEFAULTS } = require('../src/make');

// 14:00 İstanbul (sessiz saat değil)
const NOW = Date.parse('2026-11-06T11:00:00Z');
const story = (id, title, n, extra = {}) => ({
  id, title, url: `https://ornek.com/${id}`, source: 'AA', srcs: Array.from({ length: n }, (_, i) => `Y${i}`),
  last_ms: NOW - 10 * 60_000, cat: 'gundem', br: false, ...extra,
});
const config = { ...DEFAULTS, enabled: true, x_enabled: true, x_webhook: 'https://hook.eu1.make.com/abc', dry_run: false, onay_seviyesi: 'kapali' }; // onay akışı test/paket1+onay testlerinde

test('gündem: en az 5 kaynaklı haber seçilir, 4 kaynaklı seçilmez', () => {
  const r = pickStories({
    stories: [story('a', 'Meclis bütçe görüşmelerine başladı', 4), story('b', 'Meclis yeni yasa teklifini kabul etti', 6)],
    config, now: NOW,
  });
  assert.deepEqual(r.picks.map((p) => [p.tur, p.story.id]), [['gundem', 'b']]);
  const none = pickStories({ stories: [story('a', 'Meclis bütçe görüşmelerine başladı', 4)], config, now: NOW });
  assert.equal(none.picks.length, 0);
  assert.equal(none.reasons.gundem, 'aday yok');
});

test('son dakika tek kaynakla gider; aynı turda ayrı bir gündem haberi de gidebilir', () => {
  const r = pickStories({
    stories: [
      story('s', 'Ankara’da patlama sesi duyuldu', 1, { br: true }),
      story('g', 'Merkez Bankası faiz kararını açıkladı', 5),
    ],
    config, now: NOW,
  });
  assert.deepEqual(r.picks.map((p) => p.tur), ['son_dakika', 'gundem']);
  assert.equal(r.nextState.count, 2);
});

test('paylaşılan hikâye başka kimlikle tekrar gelse de gitmez; aralık ve günlük sınır uygulanır', () => {
  const first = pickStories({ stories: [story('g1', 'Merkez Bankası faiz kararını açıkladı', 5)], config, now: NOW });
  assert.equal(first.picks.length, 1);
  const again = pickStories({
    stories: [story('g2', 'Merkez Bankası faiz kararını açıkladı: yüzde 40', 7)],
    state: { ...first.nextState, last_at: 0 }, config, now: NOW + 60 * 60_000,
  });
  assert.equal(again.picks.length, 0, 'aynı olay ikinci kez paylaşılmaz');

  const gap = pickStories({ stories: [story('x', 'Meclis bütçe görüşmelerine başladı', 6)], state: first.nextState, config, now: NOW + 5 * 60_000 });
  assert.equal(gap.reasons.gundem, 'aralık');

  const cap = pickStories({
    stories: [story('y', 'Meclis bütçe görüşmelerine başladı', 6)],
    state: { day: '2026-11-06', count: 99 }, config, now: NOW,
  });
  assert.equal(cap.reasons.gundem, 'günlük sınır');
});

test('ayar: gündem eşiği ve türler uzaktan değiştirilebilir; tıklama tuzağı elenir', () => {
  const s = [story('a', 'Meclis bütçe görüşmelerine başladı', 3)];
  assert.equal(pickStories({ stories: s, config: { ...config, gundem_min_sources: 3 }, now: NOW }).picks.length, 1);
  assert.equal(pickStories({ stories: s, config: { ...config, gundem_min_sources: 3, send_gundem: false }, now: NOW }).picks.length, 0);
  const bait = [story('b', 'Şok eden olay! Bakın ne oldu', 8)];
  assert.equal(pickStories({ stories: bait, config, now: NOW }).picks.length, 0);
});

test('X metni 280 karakteri aşmaz, son dakika öneki taşır', () => {
  // Tazelik: SON DAKİKA öneki ilk haberden sonraki 60 dk içinde
  const t = xText(story('a', `İstanbul'da 5,2 büyüklüğünde deprem ${'A'.repeat(400)}`, 6, { first_ms: Date.now() - 10 * 60_000 }), 'son_dakika');
  const eski = xText(story('a2', "İstanbul'da 5,2 büyüklüğünde deprem", 6, { first_ms: Date.now() - 3 * 3_600_000 }), 'son_dakika');
  assert.ok(!eski.startsWith('SON DAKİKA'), '3 saatlik olayda önek yok');
  assert.ok(t.startsWith('SON DAKİKA | '));
  assert.ok(t.length <= 280);
  assert.ok(!/https?:/.test(t), 'yayıncı bağlantısı yok');
  assert.match(t.split('\n').pop(), /^#sondakika( #\S+)*$/, 'sonda habere özel etiketler');
});

test('SON DAKİKA yalnız gerçekten acil haberde; etiketler habere özel', () => {
  const sakin = xText(story('p', 'Türkiye plastik poşet ücretlendirmesiyle 50 milyar lira tasarruf sağladı', 4), 'son_dakika');
  assert.ok(!sakin.startsWith('SON DAKİKA'), 'öneksiz');
  assert.ok(!/#sondakika/.test(sakin));
  const hizli = { ...story('h', 'Merkez Bankası politika faizini yüzde 40 olarak açıkladı', 7), first_ms: Date.now() - 20 * 60_000 };
  assert.ok(xText(hizli, 'son_dakika').startsWith('SON DAKİKA | '), '60 dk içinde 6+ kaynak');
  const epdk = xText(story('e', 'EPDK, konutlarda doğal gaz serbest tüketici limitini değiştirmedi', 3), 'gundem');
  assert.match(epdk.split('\n').pop(), /#doğalgaz #EPDK/);
});

test('X kartı varsayılan her haberde; x_kart_hepsi=false → yalnız önemli haberde', () => {
  const { kartGerekli } = require('../src/make');
  assert.equal(kartGerekli(story('g', 'Belediye yeni park açtı', 2), '', { now: NOW }), true, 'varsayılan: her habere kart');
});

test('x_kart_hepsi=false: kart yalnız önemli haberde (kritik olay ya da geniş kitle)', () => {
  const m = require('../src/make');
  const kartGerekli = (s, o, opts) => m.kartGerekli(s, o, { ...opts, config: { x_kart_hepsi: false, ...(opts.config || {}) } });
  assert.equal(kartGerekli(story('k', '6,1 büyüklüğünde deprem', 2), '', { now: NOW }), true);
  assert.equal(kartGerekli(story('s', 'İsrail ile İran arasında savaş ilan edildi', 2), '', { now: NOW }), true);
  assert.equal(kartGerekli(story('g', 'Belediye yeni park açtı', 2), '', { now: NOW }), false);
  assert.equal(kartGerekli(story('f', 'Fenerbahçe yeni transferini açıkladı', 9), '', { now: NOW }), false);
  assert.equal(kartGerekli(story('z', 'Benzine zam geldi', 3), '', { now: NOW }), true);
  assert.equal(kartGerekli(story('g', 'Belediye yeni park açtı', 2), '', { now: NOW, config: { x_kart_hepsi: true } }), true);
});

test('bülten: yalnızca bildirimi gönderilmiş, taze ve daha önce iletilmemiş bülten gider', () => {
  const b = { id: '2026-11-06-am', notified: true, created_ms: NOW - 30 * 60_000, title: 'Sabah gündemi', ai_summary: 'Özet.', items: [] };
  assert.equal(bulletinDue({ briefing: b, state: {}, config, now: NOW }), true);
  assert.equal(bulletinDue({ briefing: b, state: { bulletin_last: b.id }, config, now: NOW }), false);
  assert.equal(bulletinDue({ briefing: { ...b, notified: false }, state: {}, config, now: NOW }), false);
  assert.equal(bulletinDue({ briefing: { ...b, created_ms: NOW - 5 * 3_600_000 }, state: {}, config, now: NOW }), false);
  const p = bulletinPayload({ ...b, items: [{ title: 'M1', url: 'https://ornek.com/1', source: 'AA', source_count: 5 }] }, NOW);
  assert.equal(p.tur, 'bulten');
  assert.equal(p.ozet, 'Özet.');
  assert.deepEqual(p.maddeler, [{ baslik: 'M1', link: 'https://ornek.com/1', kaynak: 'AA', kaynak_sayisi: 5 }]);
  assert.match(p.metin, /^Sabah gündemi\n\nÖzet\./);
});

/** Bellek içi Firestore taklidi. */
function fakeDb(docs) {
  const log = [];
  return {
    log,
    docs,
    doc: (path) => ({
      get: async () => ({ exists: docs[path] !== undefined, data: () => docs[path], get: (k) => (docs[path] || {})[k] }),
      set: async (v, opt) => { docs[path] = opt && opt.merge ? { ...(docs[path] || {}), ...v } : v; },
    }),
    collection: () => ({ add: async (v) => log.push(v) }),
  };
}

test('tur: bülten + son dakika + gündem Make webhook’una gider; durum ve kayıt yazılır', async () => {
  const docs = {
    'app_meta/social': config,
    'notify_state/news': { stories: [story('s', 'Ankara’da patlama sesi duyuldu', 1, { br: true }), story('g', 'Merkez Bankası faiz kararını açıkladı', 5)] },
    'briefings/latest': { id: '2026-11-06-am', notified: true, created_ms: NOW - 60_000, title: 'Sabah gündemi', ai_summary: 'Özet.', items: [] },
    'articles/s': {}, 'articles/g': {},
  };
  const db = fakeDb(docs);
  const posted = [];
  const fetchImpl = async (url, opts) => { posted.push(JSON.parse(opts.body)); return new Response('Accepted'); };
  const r = await runMake(db, { now: NOW, fetchImpl, summarize: async (s) => `AI: ${s.id}` });
  assert.equal(r.status, 'gönderildi');
  assert.deepEqual(posted.map((p) => p.tur), ['bulten', 'son_dakika', 'gundem']);
  assert.equal(posted[1].ozet, 'AI: s');
  assert.equal(docs['notify_state/make'].bulletin_last, '2026-11-06-am');
  assert.match(docs['app_meta/social'].make_status, /gönderilen: bulten, son_dakika, gundem/);
  assert.equal(db.log.length, 3);

  // İkinci tur: aynı şeyler tekrar gitmez
  posted.length = 0;
  await runMake(db, { now: NOW + 60 * 60_000, fetchImpl, summarize: async () => 'Kararın ayrıntıları resmi açıklamayla duyuruldu.' });
  assert.equal(posted.length, 0);
});

test('tur: deneme modunda gönderilmez, webhook hatası kaydedilir; deneme örnekleri her türden', async () => {
  const base = {
    'notify_state/news': { stories: [story('g', 'Merkez Bankası faiz kararını açıkladı', 5)] }, 'articles/g': {},
  };
  const dry = fakeDb({ ...base, 'app_meta/social': { ...config, dry_run: true } });
  let calls = 0;
  const r = await runMake(dry, { now: NOW, fetchImpl: async () => { calls += 1; return new Response(''); }, summarize: async () => 'Kararın ayrıntıları resmi açıklamayla duyuruldu.' });
  assert.equal(r.status, 'deneme');
  assert.equal(calls, 0);
  assert.equal(dry.log[0].dry_run, true);

  const failing = fakeDb({ ...base, 'app_meta/social': config });
  const r2 = await runMake(failing, { now: NOW, fetchImpl: async () => new Response('x', { status: 410 }), summarize: async () => 'Kararın ayrıntıları resmi açıklamayla duyuruldu.' });
  assert.equal(r2.status, 'hata');
  assert.match(failing.docs['app_meta/social'].make_status, /webhook HTTP 410/);

  assert.deepEqual(makeSamples(NOW).map((p) => p.tur), ['son_dakika', 'gundem', 'bulten']);
  assert.ok(makeSamples(NOW).every((p) => p.deneme === true));
});

test('akışlar açıkken bülten Make\'e ayrıca gitmez (akis_bulten_birlikte ile açılabilir)', async () => {
  const docs = {
    'app_meta/social': { ...config, send_akis: true },
    'notify_state/news': { stories: [] },
    'notify_state/make': {},
    'briefings/latest': { id: '2026-11-06-am', notified: true, created_ms: NOW - 10 * 60_000, title: 'Sabah', ai_summary: 'Ö', items: [] },
  };
  const mk = () => {
    const d = JSON.parse(JSON.stringify(docs));
    return {
      doc: (p) => ({ get: async () => ({ exists: p in d, data: () => d[p] }), set: async (v) => { d[p] = { ...(d[p] || {}), ...v }; } }),
      collection: () => ({ add: async () => {} }),
    };
  };
  let sent = 0;
  const fetchImpl = async () => { sent += 1; return { ok: true }; };
  await runMake(mk(), { now: NOW, fetchImpl, summarize: async () => 'Kararın ayrıntıları resmi açıklamayla duyuruldu.' });
  assert.equal(sent, 0);
  docs['app_meta/social'].akis_bulten_birlikte = true;
  await runMake(mk(), { now: NOW, fetchImpl, summarize: async () => 'Kararın ayrıntıları resmi açıklamayla duyuruldu.' });
  assert.equal(sent, 1);
});

test('runMake: yapay zekâ reddederse X\'e gitmez, sayaç geri alınır; onaylarsa gider ve kredi sayılır', async () => {
  const mk = (aiOk) => {
    const d = {
      'app_meta/social': { ...config, make_daily_cap: 7, send_bulletin: false },
      'app_meta/ai': { enabled: true },
      'notify_state/news': { stories: [story('g', 'Çaresizlere ilham verdi', 6)] },
      'notify_state/make': {},
      'articles/g': { title: 'x' },
    };
    return {
      d,
      doc: (p) => ({ get: async () => ({ exists: p in d, data: () => d[p] }), set: async (v) => { d[p] = { ...(d[p] || {}), ...v }; } }),
      collection: () => ({ add: async () => {} }),
      judgeX: async () => ({ text: JSON.stringify({ kararlar: [{ id: 'g', ok: aiOk, neden: aiOk ? 'önemli' : 'belirsiz başlık' }] }), error: '' }),
    };
  };
  let sent = 0;
  const fetchImpl = async () => { sent += 1; return { ok: true }; };
  const no = mk(false);
  const r1 = await runMake(no, { now: NOW, fetchImpl, summarize: async () => 'Kararın ayrıntıları resmi açıklamayla duyuruldu.', judgeX: no.judgeX });
  assert.equal(sent, 0);
  assert.match(r1.reasons.gundem, /AI reddetti: belirsiz başlık/);
  assert.equal(no.d['notify_state/make'].count, 0, 'sayaç geri alındı');
  assert.ok(no.d['notify_state/make'].posted.includes('g'), 'tekrar sorulmaz');
  const yes = mk(true);
  await runMake(yes, { now: NOW, fetchImpl, summarize: async () => 'Kararın ayrıntıları resmi açıklamayla duyuruldu.', judgeX: yes.judgeX, visualFn: async () => null }); // fotoğraf araması ayrı (sayaç yalnız X gönderisini sayar)
  assert.equal(sent, 1);
  assert.equal(yes.d['notify_state/make_budget'].used, 3, 'kredi sayacı');
  assert.match(yes.d['app_meta/social'].make_status, /kredi: 0\/1000/);
});

test('gapMinutes: saat tablosu (07–10:20, 10–12:30, 12–14:20, 14–17:30, 17–23:20, 23–24:40, gece 60); ayarla değişir', () => {
  const { gapMinutes, xGece } = require('../src/make');
  const at = (hm) => Date.parse(`2026-12-21T${hm}:00+03:00`);
  assert.equal(gapMinutes({ ai_on: true }, at('08:00')), 20);
  assert.equal(gapMinutes({}, at('10:00')), 30);
  assert.equal(gapMinutes({}, at('13:59')), 20);
  assert.equal(gapMinutes({}, at('16:00')), 30);
  assert.equal(gapMinutes({}, at('18:00')), 20);
  assert.equal(gapMinutes({}, at('23:30')), 40);
  assert.equal(gapMinutes({}, at('03:00')), 60);
  assert.equal(gapMinutes({ x_aralik_tablosu: '0-24:45' }, at('13:00')), 45);
  assert.equal(xGece({}, at('06:59')), true);
  assert.equal(xGece({}, at('07:00')), false);
  assert.equal(xGece({ x_gece_bas: 1, x_gece_bit: 6 }, at('00:30')), false);
});

test('son dakika birden çok yayıncıdan gelirse aralık beklenmeden anında seçilir', () => {
  const last = NOW - 5 * 60_000; // 5 dk önce paylaşım yapıldı
  const st = { day: '2026-11-06', count: 1, last_breaking_at: last, last_at: last };
  const one = pickStories({ stories: [story('s1', 'Ankara’da patlama sesi duyuldu', 1, { br: true })], state: st, config, now: NOW });
  assert.equal(one.reasons.son_dakika, 'aralık', 'tek kaynak aralığı bekler');
  const multi = pickStories({ stories: [story('s3', 'Ankara’da patlama sesi duyuldu', 3, { br: true })], state: st, config, now: NOW });
  assert.equal(multi.picks[0].tur, 'son_dakika');
  assert.equal(multi.picks[0].instant, true);
  const capped = pickStories({ stories: [story('s4', 'Meclis Başkanı yeni kararı açıkladı', 4, { br: true })], state: { ...st, count: 99 }, config, now: NOW });
  assert.equal(capped.picks.length, 0, 'olağan haberde günlük hak sınırı yine geçerli');
});

test('olağanüstü olay (patlama, saldırı, savaş, büyük deprem) aralık, günlük sınır ve geceyi beklemeden anında gider', () => {
  const { isOlaganustu } = require('../src/make');
  assert.equal(isOlaganustu('Hürmüz\'de iki tankerde patlama'), true);
  assert.equal(isOlaganustu('Kabil\'de İHA saldırısı: 5 ölü'), true);
  assert.equal(isOlaganustu('Yolcu uçağı düştü'), true);
  assert.equal(isOlaganustu('Borsada fiyat patlaması yok'), false);
  assert.equal(isOlaganustu('Belediye yeni park açtı'), false);
  const st = { day: '2026-11-06', count: 99, last_breaking_at: NOW - 60_000, last_at: NOW - 60_000 };
  const r = pickStories({ stories: [story('c1', 'Hürmüz\'de iki tankerde patlama', 2, { br: true })], state: st, config, now: NOW });
  assert.equal(r.picks.length, 1);
  assert.equal(r.picks[0].critical, true);
  const tek = pickStories({ stories: [story('c2', 'Hürmüz\'de iki tankerde patlama', 1, { br: true })], state: st, config, now: NOW });
  assert.equal(tek.picks.length, 0, 'tek kaynak olağanüstü sayılmaz, doğrulama bekler');
  const kapali = pickStories({ stories: [story('c3', 'Hürmüz\'de iki tankerde patlama', 3, { br: true })], state: st, config: { ...config, x_olaganustu: false }, now: NOW });
  assert.equal(kapali.picks.length, 0, 'x_olaganustu=false ile kapatılabilir');
});

test('X yedek planı: geniş kesimi ilgilendiren ekonomi haberi 2 kaynakla gündem adayı olur; metin emojisiz', () => {
  const r = pickStories({ stories: [story('e', 'Emekli maaşı zammı belli oldu', 2)], config, now: NOW });
  assert.deepEqual(r.picks.map((p) => p.tur), ['gundem']);
  assert.ok(!/\p{Extended_Pictographic}/u.test(xText(story('e', 'Emekli maaşı zammı belli oldu', 2), 'gundem')));
  const other = pickStories({ stories: [story('o', 'Belediye parkında yeni düzenleme', 2)], config, now: NOW });
  assert.equal(other.picks.length, 0);
});

test('runMake: editörün özgün başlığı X metninde kullanılır; çelişkili haber AI onayı yoksa gitmez', async () => {
  const mk = (st, judge) => {
    const d = { 'app_meta/social': { ...config, make_daily_cap: 7, send_bulletin: false }, 'app_meta/ai': { enabled: true }, 'notify_state/news': { stories: [st] }, 'notify_state/make': {}, [`articles/${st.id}`]: { title: 'x' } };
    return { d, doc: (p) => ({ get: async () => ({ exists: p in d, data: () => d[p] }), set: async (v) => { d[p] = { ...(d[p] || {}), ...v }; } }), collection: () => ({ add: async () => {}, where: () => ({ orderBy: () => ({ limit: () => ({ get: async () => ({ docs: [] }) }) }) }) }), judge };
  };
  const bodies = [];
  const fetchImpl = async (u, o) => { bodies.push(JSON.parse(o.body)); return { ok: true }; };
  const st = story('g', 'Merkez Bankası politika faizini yüzde 35 seviyesinde sabit tuttu', 6);
  const a = mk(st, async () => ({ text: JSON.stringify({ kararlar: [{ id: 'g', ok: true, neden: 'ekonomi', x_baslik: 'TCMB faiz oranını değiştirmedi, politika faizi yüzde 35 oldu.' }] }) }));
  await runMake(a, { now: NOW, fetchImpl, summarize: async () => 'Kararın ayrıntıları resmi açıklamayla duyuruldu.', judgeX: a.judge });
  assert.match(bodies[0].metin, /^TCMB faiz oranını değiştirmedi/);
  assert.equal(bodies[0].baslik, st.title, 'tabloda yayıncı başlığı kalır');
  const prevKey = process.env.GEMINI_API_KEY;
  delete process.env.GEMINI_API_KEY;
  const c = mk({ ...story('h', 'Selde 3 kişi hayatını kaybetti', 6), nums: { kisi: ['3', '5'] } });
  const r = await runMake(c, { now: NOW, fetchImpl, summarize: async () => 'Kararın ayrıntıları resmi açıklamayla duyuruldu.' });
  if (prevKey !== undefined) process.env.GEMINI_API_KEY = prevKey;
  assert.equal(bodies.length, 1, 'çelişkili haber AI onayı olmadan gitmedi');
  assert.match(r.reasons.gundem, /çelişkili/);
});

test('hızlı şerit: AA/TRT + bir yayıncı 60 dk içinde anında; hizmet haberi 2 kaynakla öne alınır; 2 saatten eski gitmez', () => {
  const st = { day: '2026-11-06', count: 1, last_breaking_at: NOW - 5 * 60_000, last_at: NOW - 5 * 60_000 };
  const hizli = { ...story('h1', 'Bakanlık yeni kararı duyurdu', 2, { br: true, first_ms: NOW - 15 * 60_000 }), srcs: ['Anadolu Ajansı', 'NTV'] };
  const r = pickStories({ stories: [hizli], state: st, config, now: NOW });
  assert.equal(r.picks[0].tur, 'son_dakika');
  assert.equal(r.picks[0].fast, true);
  const yavas = { ...hizli, id: 'h2', srcs: ['Dünya', 'NTV'] };
  assert.equal(pickStories({ stories: [yavas], state: st, config, now: NOW }).picks.length, 0, 'hızlı kaynak yoksa aralık bekler');
  const { isHizmet } = require('../src/make');
  assert.equal(isHizmet('ALES sonuçları açıklandı'), true);
  assert.equal(isHizmet('Emekli maaş zammı belli oldu'), true);
  assert.equal(isHizmet('Meclis bütçe görüşmelerine başladı'), false);
  const g = pickStories({ stories: [story('s1', 'KPSS sonuçları açıklandı', 2, { first_ms: NOW - 30 * 60_000 }), story('s2', 'Meclis bütçe görüşmelerine başladı', 6, { first_ms: NOW - 30 * 60_000 })], config, now: NOW });
  assert.equal(g.picks[0].story.id, 's1', 'hizmet haberi önce');
  const eski = pickStories({ stories: [story('o', 'Meclis bütçe görüşmelerine başladı', 8, { first_ms: NOW - 3 * 3_600_000 })], config, now: NOW });
  assert.equal(eski.picks.length, 0, '2 saatten eski olay gitmez');
});

test('takip: yeni gelişme GELİŞME alıntısı, hızlı şeritle giden olay 5 yayıncıda TEYİT; sınırlar', () => {
  const { planFollowUps } = require('../src/make');
  const s0 = { id: 'k', title: 'Fabrikada patlama', srcs: ['Anadolu Ajansı', 'NTV'], dev: [], last_ms: NOW, cat: 'gundem',
    more: [{ id: 'm1', s: 'NTV', t: 'Fabrikadaki patlamada 3 kişi hayatını kaybetti', ms: NOW - 60_000 }] };
  const xq = { k: { b: 'b1', tk: 'fabrika patlama', title: 'Fabrikada patlama', dev: [], at: NOW - 3_600_000, fast: true } };
  const g = planFollowUps({ stories: [{ ...s0, dev: ['olum'] }], xq, now: NOW });
  assert.equal(g[0].kind, 'gelisme');
  assert.match(g[0].text, /^GELİŞME \| Fabrikadaki patlamada 3 kişi hayatını kaybetti/);
  assert.ok(g[0].text.length <= 280);
  assert.ok(!/kaynakta/.test(g[0].text), 'GELİŞME\'de kaynak sayısı yazmaz');
  assert.equal(planFollowUps({ stories: [{ ...s0, srcs: ['A', 'B', 'C', 'D', 'E', 'F'] }], xq, now: NOW }).length, 0, 'TEYİT varsayılan kapalı');
  const t = planFollowUps({ stories: [{ ...s0, srcs: ['A', 'B', 'C', 'D', 'E', 'F'] }], xq, now: NOW, config: { x_teyit: true } });
  assert.equal(t[0].kind, 'teyit');
  assert.match(t[0].text, /^TEYİT \| Bu haber artık 6 yayıncıda doğrulandı/);
  assert.equal(planFollowUps({ stories: [{ ...s0, dev: ['olum'] }], xq: { k: { ...xq.k, last: NOW - 10 * 60_000 } }, now: NOW }).length, 0, '30 dk aralık');
  assert.equal(planFollowUps({ stories: [{ ...s0, dev: ['olum'] }], xq: { k: { ...xq.k, at: NOW - 13 * 3_600_000 } }, now: NOW }).length, 0, '12 saat sonra izlenmez');
  assert.equal(planFollowUps({ stories: [{ ...s0, dev: ['olum'] }], xq, now: NOW, config: { x_gelisme: false } }).length, 0, 'kapatılabilir');
  const ayni = { ...s0, title: 'Fabrikada patlama: 3 kişi hayatını kaybetti', dev: ['olum'], more: [] };
  assert.equal(planFollowUps({ stories: [ayni], xq: { k: { ...xq.k, title: 'Fabrikada patlama: 3 kişi hayatını kaybetti' } }, now: NOW }).length, 0, 'aynı başlık GELİŞME olmaz');
});

test('gündem sözcüğü: altın/nakit gibi konu 2 yayıncıyla aralık beklemeden gider; tahmin başlığı gitmez', () => {
  const { isGundemSoz } = require('../src/make');
  assert.equal(isGundemSoz('5 gramın üzerindeki altın alımında nakit dönemi sona eriyor'), true);
  assert.equal(isGundemSoz('Altın fiyatları 2027\'de ne olur?'), false);
  assert.equal(isGundemSoz('Belediye yeni park açtı'), false);
  const st = { day: '2026-11-06', count: 3, last_breaking_at: NOW - 60_000, last_at: NOW - 60_000 };
  const r = pickStories({ stories: [story('a1', '5 gramın üzerindeki altın alımında nakit dönemi sona eriyor', 2, { first_ms: NOW - 20 * 60_000 })], state: st, config, now: NOW });
  assert.equal(r.picks.length, 1);
  assert.equal(r.picks[0].gundemSoz, true);
});

test('öncelikli konular: kamu personel alımı, zamlı maaşlar, teknoloji/bilim', () => {
  const { isHizmet, isIlgi, isGundemSoz } = require('../src/make');
  assert.equal(isHizmet('Adalet Bakanlığı 2 bin sözleşmeli personel alımı yapacak'), true);
  assert.equal(isHizmet('Enflasyon farkıyla memur maaşları belli oldu: İşte zamlı maaş tablosu'), true);
  assert.equal(isGundemSoz('Emniyet 5 bin polis alımı yapacak'), true);
  assert.equal(isIlgi('Apple yeni iPhone modelini tanıttı'), true);
  assert.equal(isIlgi('NASA teleskobu yeni gezegen keşfetti'), true);
  assert.equal(isIlgi('Belediye yeni park açtı'), false);
});

test('X tık tuzağı: ünlem, "İşte…", "sır perdesi", "son durum" başlıkları gitmez (olağanüstü olay hariç)', () => {
  const r = (t) => pickStories({ stories: [story('t', t, 6, { first_ms: NOW - 20 * 60_000 })], config, now: NOW }).picks.length;
  assert.equal(r('F.Bahçe kupada sahne alıyor!'), 0);
  assert.equal(r("İşte Reis'in Kocaelispor 11'i"), 0);
  assert.equal(r('Anne ve 2 kızı yan yana defnedildi, sır perdesi aralandı'), 0);
  assert.equal(r('Meclis bütçe görüşmelerine başladı'), 1);
});

test('X metni: başlık + kısa özet (cümle sınırında), 280 karakteri aşmaz', () => {
  const s = { ...story('k', 'Uluslararası kredi derecelendirme kuruluşları Türkiye ekonomisi için 2027 öngörülerini açıkladı', 3),
    ozet1: "Fitch 2027 büyüme beklentisini yüzde 3,8'e yükseltti, Moody's ise enflasyonun yüzde 22'ye gerileyeceğini öngördü. Kuruluşlar kredi notunu değiştirmedi." };
  const t = xText(s, 'gundem');
  assert.match(t, /Fitch 2027 büyüme beklentisini/);
  assert.ok(t.length <= 280, `uzunluk ${t.length}`);
  assert.ok(!/…\n/.test(t) || /\.\n/.test(t), 'yarım cümle bırakılmaz');
});

test('GELİŞME: ham/ünlemli başlık gönderilmez; yapay zekâ somut gelişmeyi yazar, yazamazsa takip atlanır', async () => {
  const { bosBaslik, gelismeMetni } = require('../src/make');
  assert.equal(bosBaslik("Asgari ücret toplantısı sona erdi! Bakan Işıkhan'dan açıklama"), true);
  assert.equal(bosBaslik("Bakan Işıkhan'dan açıklama"), true);
  assert.equal(bosBaslik('İşte yeni asgari ücret rakamı'), true);
  assert.equal(bosBaslik('Asgari ücret komisyonu dördüncü toplantıyı 29 Aralık’ta yapacak'), false);
  const veri = { ilk: 'Asgari ücrette 3. toplantı tarihi belli oldu', baslik: 'Asgari ücret toplantısı sona erdi', ozet: 'Bakan Işıkhan, dördüncü toplantının 29 Aralık’ta yapılacağını söyledi.' };
  assert.equal(await gelismeMetni(veri, { generate: async () => ({ text: 'Bakan Işıkhan, Asgari Ücret Tespit Komisyonu’nun dördüncü toplantısının 29 Aralık’ta yapılacağını açıkladı.' }) }),
    'Bakan Işıkhan, Asgari Ücret Tespit Komisyonu’nun dördüncü toplantısının 29 Aralık’ta yapılacağını açıkladı.');
  for (const kotu of ['YOK', 'Toplantı sona erdi!', 'Bakan Işıkhan açıklama yaptı.', 'Asgari ücret yüzde 35 artırıldı ve yeni rakam açıklandı, Bakan duyurdu.', 'Asgari ücret toplantısı sona erdi']) {
    assert.equal(await gelismeMetni(veri, { generate: async () => ({ text: kotu }) }), '', kotu);
  }
});

test('GELİŞME turu: gönderilen metin yapay zekânın somut metni; yazamazsa hiç gönderilmez', async () => {
  const st = { ...story('k', 'Fabrikada patlama meydana geldi', 5), dev: ['olum'], more: [{ id: 'm1', t: 'Fabrikadaki patlamada 3 kişi hayatını kaybetti', ms: NOW - 5 * 60_000 }] };
  const mk = () => ({
    'app_meta/social': config, 'notify_state/news': { stories: [st] }, 'articles/m1': { summary: 'Valilik, patlamada 3 işçinin hayatını kaybettiğini açıkladı.' },
    'notify_state/make': { xq: { k: { at: NOW - 3_600_000, title: 'Fabrikada patlama meydana geldi', tk: 'fabrika patlama', dev: [], f: 0, last: 0, b: '' } }, posted: ['k'], posted_t: [] },
  });
  const posted = [];
  const fetchImpl = async (u, o) => { posted.push(JSON.parse(o.body)); return new Response('Accepted'); };
  await runMake(fakeDb(mk()), { now: NOW, fetchImpl, summarize: async () => '', gelismeYaz: async () => ({ text: 'Valilik, fabrikadaki patlamada 3 işçinin hayatını kaybettiğini duyurdu.' }) });
  const g = posted.find((p) => p.tur === 'gelisme');
  assert.ok(g, 'gelişme gönderildi');
  assert.match(g.metin, /^GELİŞME \| Valilik, fabrikadaki patlamada 3 işçinin/);
  posted.length = 0;
  const db2 = fakeDb(mk());
  await runMake(db2, { now: NOW, fetchImpl, summarize: async () => '', gelismeYaz: async () => ({ text: 'YOK' }) });
  assert.equal(posted.filter((p) => p.tur === 'gelisme').length, 0, 'somut bilgi yoksa ham başlık gönderilmez');
});

test('GELİŞME: ayrıntı hangi yayıncıdaysa bulunur (tüm yeni haberlerin özetleri yapay zekâya gider)', async () => {
  const st = { ...story('k', 'Fabrikada patlama meydana geldi', 5), dev: ['olum'],
    more: [{ id: 'm1', t: 'Patlamada ölü sayısı belli oldu! Valilikten açıklama', ms: NOW - 5 * 60_000 }, { id: 'm2', t: 'Fabrikadaki patlamada 3 kişi hayatını kaybetti', ms: NOW - 4 * 60_000 }] };
  const docs = {
    'app_meta/social': config, 'notify_state/news': { stories: [st] },
    'articles/m1': { source_name: 'A Haber', title: st.more[0].t, summary: 'Valilik, patlamada 3 kişinin öldüğünü, 12 kişinin yaralandığını açıkladı.' },
    'articles/m2': { source_name: 'AA', title: st.more[1].t, summary: 'Fabrikadaki patlamada can kaybı yaşandı.' },
    'notify_state/make': { xq: { k: { at: NOW - 3_600_000, title: 'Fabrikada patlama meydana geldi', tk: 'fabrika patlama', dev: [], f: 0, last: 0, b: '' } }, posted: ['k'], posted_t: [] },
  };
  let prompt = '';
  const posted = [];
  await runMake(fakeDb(docs), { now: NOW, fetchImpl: async (u, o) => { posted.push(JSON.parse(o.body)); return new Response('Accepted'); }, summarize: async () => '',
    gelismeYaz: async (p) => { prompt = p; return { text: 'Valilik, fabrikadaki patlamada 3 kişinin öldüğünü ve 12 kişinin yaralandığını açıkladı.' }; } });
  assert.match(prompt, /12 kişinin yaralandığını/, 'ünlemli başlıklı haberin özetindeki ayrıntı da yapay zekâya ulaşır');
  assert.match(prompt, /içeriğini yaz/);
  const g = posted.find((p) => p.tur === 'gelisme');
  assert.ok(g && !/!/.test(g.metin), 'gönderide ünlemli ham başlık yok');
  assert.match(g.metin, /12 kişinin yaralandığını/);
});

test('hızlı şerit: geniş kitle haberi 6+ yayıncıda aralık beklemeden son dakika olarak seçilir', () => {
  const r = pickStories({ stories: [story('f', 'Merkez Bankası faiz kararını açıkladı', 6)], config, now: NOW });
  assert.deepEqual(r.picks.map((p) => [p.tur, p.story.id, Boolean(p.critical)]), [['son_dakika', 'f', true]]);
});

test('X: SEO/arama tuzağı deprem başlığı ve soru başlığı paylaşılmaz', () => {
  const { isClickbait } = require('../src/importance');
  const t = 'Son dakika deprem mi oldu? Az önce deprem nerede oldu? İstanbul, Ankara, İzmir ve il il AFAD son depremler 23 Aralık 2026';
  assert.equal(isClickbait(t), true);
  assert.equal(isClickbait('Malatya’da 5,1 büyüklüğünde deprem'), false);
  assert.equal(isClickbait('2027 asgari ücreti net 36.521 TL oldu'), false);
  assert.equal(isClickbait('Asgari ücret açıklandı mı? Ne zaman açıklanacak?'), true);
});

test('FLAŞ hakemi X için: "acil değil" → son dakika olarak gitmez, gündem adayı kalır; onay/yanıtsızlık → gider; ikinci kez sorulmaz', async () => {
  const baslik = 'Kudüs\'te bombalı saldırı düzenlendi';
  const kur = (ek = {}) => {
    const d = { 'app_meta/social': { ...config, send_bulletin: false }, 'notify_state/news': { stories: [story('k', baslik, 3, { br: true, first_ms: NOW - 20 * 60_000 })], ...ek }, 'notify_state/make': {}, 'articles/k': { title: baslik } };
    return { d, doc: (p) => ({ get: async () => ({ exists: p in d, data: () => d[p] }), set: async (v) => { d[p] = { ...(d[p] || {}), ...v }; }, update: async (v) => { d[p] = { ...(d[p] || {}), ...v }; } }), collection: () => ({ add: async () => {} }) };
  };
  const calis = async (db, hakem, now = NOW) => {
    const giden = [];
    const r = await runMake(db, { now, hakem, fetchImpl: async (u, o) => { giden.push(JSON.parse(o.body).tur); return new Response('Accepted'); }, summarize: async () => 'Yetkililer olayla ilgili ayrıntıları resmi açıklamayla duyurdu.', visualFn: async () => null });
    return { r, giden };
  };
  let sorulan = 0;
  const ret = async () => { sorulan += 1; return { acil: false, kim: 'test' }; };
  const db1 = kur();
  const a = await calis(db1, ret);
  assert.ok(!a.giden.includes('son_dakika'), 'acil olmayan haber X\'e son dakika diye gitmez');
  assert.match(a.r.reasons.son_dakika, /hakemi/);
  assert.ok(!db1.d['notify_state/make'].posted.includes('k'), 'gündem adayı olarak kalır');
  assert.equal(db1.d['notify_state/make'].last_breaking_at, 0, 'aralık saati işlemez');
  await calis(db1, ret, NOW + 5 * 60_000);
  assert.equal(sorulan, 1, 'aynı olay ikinci kez sorulmaz');
  assert.ok((await calis(kur(), async () => ({ acil: true }))).giden.includes('son_dakika'));
  assert.ok((await calis(kur(), async () => { throw new Error('zaman aşımı'); })).giden.includes('son_dakika'), 'hakem yanıt vermezse haber bekletilmez');
  const n = sorulan;
  assert.ok(!(await calis(kur({ hakem: { k: { acil: false } } }), ret)).giden.includes('son_dakika'));
  assert.equal(sorulan, n, 'bildirim hakeminin kararı yeniden kullanılır');
});
