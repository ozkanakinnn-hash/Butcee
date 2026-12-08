'use strict';

// Editör özeti: kendi cümleleriyle kısa özet; kopya / uydurma rakam atılır; seçim ve kota kuralları; belgeye yazma.
const test = require('node:test');
const assert = require('node:assert/strict');
const eo = require('../src/editor-ozet');

const NOW = Date.parse('2026-12-08T12:00:00Z');
const STORY = {
  id: 'a1', title: 'Çorum\'da 4,8 büyüklüğünde deprem meydana geldi', sum: 'AFAD, depremin 7 kilometre derinlikte olduğunu açıkladı.',
  source: 'TRT Haber', srcs: ['TRT Haber', 'NTV', 'Hürriyet'], first_ms: NOW - 3_600_000, last_ms: NOW - 600_000, onem: 70, cat: 'gundem',
  more: [{ id: 'b2', s: 'NTV', t: 'Çorum sallandı: AFAD büyüklüğü 4,8 olarak duyurdu', ms: NOW - 3_000_000 }, { id: 'c3', s: 'Hürriyet', t: 'Çorum\'daki depremde can kaybı bildirilmedi', ms: NOW - 2_000_000 }],
};
const GOOD = {
  ozet: 'Çorum\'da öğle saatlerinde 4,8 büyüklüğünde bir sarsıntı yaşandı. AFAD verilerine göre deprem yerin 7 kilometre altında oluştu ve yayıncılar can kaybı olmadığını aktardı.',
  noktalar: ['AFAD büyüklüğü 4,8 olarak açıkladı', 'Derinlik 7 kilometre', 'Can kaybı bildirilmedi'],
  neden: 'Bölgede yaşayanların artçı sarsıntılara karşı dikkatli olması gerekiyor.',
};

test('doğrulama: iyi özet geçer; özetin kopyası olan madde ve uydurma rakam atılır', () => {
  const { brief, dropped } = eo.validate(GOOD, STORY);
  assert.ok(brief);
  assert.equal(brief.points.length, 3);
  assert.deepEqual(dropped, []);
  const uydurma = eo.validate({ ...GOOD, noktalar: ['Artçı sayısı 12 oldu', 'Derinlik 7 kilometre'], neden: '150 bin kişi etkilendi.' }, STORY);
  assert.deepEqual(uydurma.brief.points, ['Derinlik 7 kilometre']);
  assert.equal(uydurma.brief.why, '');
  assert.ok(uydurma.dropped.some((d) => /girdide olmayan rakam \(12\)/.test(d)));
});

test('doğrulama: yayıncı başlığını kopyalayan, bağlantılı, emojili ya da kısa özet tümden atılır', () => {
  assert.match(eo.validate({ ...GOOD, ozet: `${STORY.more[0].t} ve vatandaşlar sokağa çıktı, bölgede inceleme sürüyor.` }, STORY).dropped[0], /kopya/);
  assert.match(eo.validate({ ...GOOD, ozet: `${GOOD.ozet} Ayrıntılar: www.ornek.com` }, STORY).dropped[0], /bağlantı/);
  assert.match(eo.validate({ ...GOOD, ozet: `${GOOD.ozet} 🔴` }, STORY).dropped[0], /emoji/);
  assert.match(eo.validate({ ...GOOD, ozet: 'Deprem oldu.' }, STORY).dropped[0], /kısa/);
  assert.equal(eo.validate(null, STORY).brief, null);
});

test('seçim: 2+ yayıncı ve son 12 saat; önem sırası; özetlenen yalnız 2+ yeni kaynak ve 3 saat sonra', () => {
  const old = { ...STORY, id: 'eski', last_ms: NOW - 13 * 3_600_000 };
  const tek = { ...STORY, id: 'tek', srcs: ['TRT Haber'] };
  const dusuk = { ...STORY, id: 'dusuk', onem: 20 };
  assert.deepEqual(eo.pickStories([dusuk, old, tek, STORY], {}, { now: NOW }).map((s) => s.id), ['a1', 'dusuk']);
  const done = { a1: { n: 3, at: NOW - 3_600_000 } };
  assert.deepEqual(eo.pickStories([STORY], done, { now: NOW }).map((s) => s.id), []);
  const grown = { ...STORY, srcs: [...STORY.srcs, 'Sözcü', 'Habertürk'] };
  assert.deepEqual(eo.pickStories([grown], done, { now: NOW }).map((s) => s.id), [], '3 saat dolmadı');
  assert.deepEqual(eo.pickStories([grown], done, { now: NOW + 2 * 3_600_000 + 1 }).map((s) => s.id), ['a1']);
});

test('istem: yalnız başlıklar ve kısa açıklama; kopyalama ve uydurma yasağı yazılı', () => {
  const p = eo.buildPrompt(STORY);
  assert.match(p, /KENDİ CÜMLELERİNLE/);
  assert.match(p, /- NTV: Çorum sallandı/);
  assert.match(p, /Verilmeyen rakam/);
});

function fakeDb(docs) {
  const updates = [];
  return {
    docs, updates,
    doc: (path) => ({
      get: async () => ({ exists: docs[path] !== undefined, data: () => docs[path] }),
      set: async (v, opt) => { docs[path] = opt && opt.merge ? { ...(docs[path] || {}), ...v } : v; },
      update: async (v) => { updates.push({ path, v }); },
    }),
  };
}

test('tur: özet olaydaki tüm haber belgelerine yazılır, durum kaydedilir; günlük sınır ve kota hatası', async () => {
  const db = fakeDb({ 'app_meta/ai': {}, 'notify_state/news': { stories: [STORY] } });
  const r = await eo.runBriefs(db, { now: NOW, generate: async () => ({ text: JSON.stringify(GOOD), model: 'm' }) });
  assert.equal(r.out[0].status, 'yazıldı');
  assert.deepEqual(db.updates.map((u) => u.path).sort(), ['articles/a1', 'articles/b2', 'articles/c3']);
  const b = db.updates[0].v.brief;
  assert.equal(b.ai, true);
  assert.equal(b.n, 3);
  assert.deepEqual(b.srcs, STORY.srcs);
  assert.equal(db.docs['notify_state/brief'].count, 1);
  // Aynı tur tekrar: özetlendiği için yok
  assert.equal((await eo.runBriefs(db, { now: NOW + 60_000, generate: async () => { throw new Error('çağrılmamalı'); } })).status, 'yok');

  const db2 = fakeDb({ 'app_meta/ai': { brief_daily: 1 }, 'notify_state/news': { stories: [STORY] }, 'notify_state/brief': { day: '2026-12-08', count: 1 } });
  assert.equal((await eo.runBriefs(db2, { now: NOW })).status, 'günlük sınır');

  const db3 = fakeDb({ 'app_meta/ai': {}, 'notify_state/news': { stories: [STORY, { ...STORY, id: 'z9' }] } });
  let calls = 0;
  const r3 = await eo.runBriefs(db3, { now: NOW, generate: async () => { calls += 1; return { text: '', error: 'kota koruması: devre kesici açık' }; } });
  assert.equal(calls, 1, 'kota hatasında tur durur');
  assert.match(r3.out[0].status, /yapay zekâ yok/);
  assert.equal(db3.updates.length, 0);

  const db4 = fakeDb({ 'app_meta/ai': { briefs: false }, 'notify_state/news': { stories: [STORY] } });
  assert.equal((await eo.runBriefs(db4, { now: NOW })).status, 'kapalı');
});

test('kopyaya takılan özet bir kez yeniden yazdırılır; kopya ifade istemde gösterilir', async () => {
  const COPY = { ...GOOD, ozet: `${STORY.more[0].t} ve vatandaşlar sokağa çıktı, bölgede inceleme sürüyor.` };
  assert.equal(eo.copiedPhrase(COPY.ozet, [STORY.more[0].t]), 'Çorum sallandı: AFAD büyüklüğü olarak duyurdu');
  const db = fakeDb({ 'app_meta/ai': {}, 'notify_state/news': { stories: [STORY] } });
  const prompts = [];
  const answers = [COPY, GOOD];
  const r = await eo.runBriefs(db, { now: NOW, generate: async (p) => { prompts.push(p); return { text: JSON.stringify(answers.shift()), model: 'm' }; } });
  assert.equal(prompts.length, 2);
  assert.match(prompts[1], /REDDEDİLDİ/);
  assert.match(prompts[1], /Çorum sallandı: AFAD büyüklüğü olarak duyurdu/);
  assert.equal(r.out[0].status, 'yazıldı');
  assert.ok(r.out[0].dropped.includes('yeniden yazıldı'));
  assert.equal(db.docs['notify_state/brief'].count, 2, 'yeniden yazım sayaca eklenir');

  // İkinci deneme de kopyaysa yazılmaz, üçüncü deneme yok
  const db2 = fakeDb({ 'app_meta/ai': {}, 'notify_state/news': { stories: [STORY] } });
  let n = 0;
  const r2 = await eo.runBriefs(db2, { now: NOW, generate: async () => { n += 1; return { text: JSON.stringify(COPY) }; } });
  assert.equal(n, 2);
  assert.equal(r2.out[0].status, 'atıldı');
  assert.equal(db2.updates.length, 0);
});

test('istem: kelime sırası kuralı ve iyi/kötü örnek', () => {
  const p = eo.buildPrompt(STORY);
  assert.match(p, /kelime\s+sırasını izleme/);
  assert.match(p, /KÖTÜ \(kopya\)/);
});
