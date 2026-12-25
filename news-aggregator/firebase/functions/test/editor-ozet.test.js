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
  baslik: 'Çorum sarsıldı: can kaybı bildirilmedi',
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

const VIS = async () => ({ url: 'https://upload.wikimedia.org/x.jpg', kind: 'wikimedia', credit: 'Ali Veli', license: 'CC BY-SA 4.0', source_url: 'https://commons.wikimedia.org/wiki/File:X.jpg', file: 'File:X.jpg', step: 'arama' });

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
  const db = fakeDb({ 'app_meta/ai': { verify_min: 50 }, 'notify_state/news': { stories: [STORY] } });
  const r = await eo.runBriefs(db, { now: NOW, findVisual: VIS, generate: async () => ({ text: JSON.stringify(GOOD), model: 'm' }) });
  assert.equal(r.out[0].status, 'yayında');
  assert.deepEqual(db.updates.map((u) => u.path).sort(), ['articles/a1', 'articles/b2', 'articles/c3']);
  const b = db.updates[0].v.brief;
  assert.equal(b.ai, true);
  assert.equal(b.n, 3);
  assert.deepEqual(b.srcs, STORY.srcs);
  assert.equal(db.docs['notify_state/brief'].count, 1);
  // Aynı tur tekrar: özetlendiği için yok
  assert.equal((await eo.runBriefs(db, { now: NOW + 60_000, findVisual: VIS, generate: async () => { throw new Error('çağrılmamalı'); } })).status, 'yok');

  // Acil haber (deprem) kendi payından (60) yazılır; o da normal pay da bitince durur
  const db2 = fakeDb({ 'app_meta/ai': { brief_daily: 1 }, 'notify_state/news': { stories: [STORY] }, 'notify_state/brief': { day: '2026-12-08', count: 61, acil: 60 } });
  assert.equal((await eo.runBriefs(db2, { now: NOW })).status, 'günlük sınır');

  const db3 = fakeDb({ 'app_meta/ai': { verify_min: 50 }, 'notify_state/news': { stories: [STORY, { ...STORY, id: 'z9' }] } });
  let calls = 0;
  const r3 = await eo.runBriefs(db3, { now: NOW, findVisual: VIS, generate: async () => { calls += 1; return { text: '', error: 'kota koruması: devre kesici açık' }; } });
  assert.equal(calls, 1, 'kota hatasında tur durur');
  assert.match(r3.out[0].status, /yapay zekâ yok/);
  assert.equal(db3.updates.length, 0);

  const db4 = fakeDb({ 'app_meta/ai': { briefs: false }, 'notify_state/news': { stories: [STORY] } });
  assert.equal((await eo.runBriefs(db4, { now: NOW })).status, 'kapalı');
});

test('kopyaya takılan özet bir kez yeniden yazdırılır; kopya ifade istemde gösterilir', async () => {
  const COPY = { ...GOOD, ozet: `${STORY.more[0].t} ve vatandaşlar sokağa çıktı, bölgede inceleme sürüyor.` };
  assert.equal(eo.copiedPhrase(COPY.ozet, [STORY.more[0].t]), 'Çorum sallandı: AFAD büyüklüğü olarak duyurdu');
  const db = fakeDb({ 'app_meta/ai': { verify_min: 50 }, 'notify_state/news': { stories: [STORY] } });
  const prompts = [];
  const answers = [COPY, GOOD];
  const r = await eo.runBriefs(db, { now: NOW, findVisual: VIS, generate: async (p) => { prompts.push(p); return { text: JSON.stringify(answers.shift()), model: 'm' }; } });
  assert.equal(prompts.length, 2);
  assert.match(prompts[1], /REDDEDİLDİ/);
  assert.match(prompts[1], /Çorum sallandı: AFAD büyüklüğü olarak duyurdu/);
  assert.equal(r.out[0].status, 'yayında');
  assert.ok(r.out[0].dropped.includes('yeniden yazıldı'));
  assert.equal(db.docs['notify_state/brief'].count, 2, 'yeniden yazım sayaca eklenir');

  // İkinci deneme de kopyaysa yazılmaz, üçüncü deneme yok
  const db2 = fakeDb({ 'app_meta/ai': { verify_min: 50 }, 'notify_state/news': { stories: [STORY] } });
  let n = 0;
  const r2 = await eo.runBriefs(db2, { now: NOW, findVisual: VIS, generate: async () => { n += 1; return { text: JSON.stringify(COPY) }; } });
  assert.equal(n, 2);
  assert.equal(r2.out[0].status, 'atıldı');
  assert.equal(db2.updates.length, 0);
});

test('istem: kelime sırası kuralı ve iyi/kötü örnek', () => {
  const p = eo.buildPrompt(STORY);
  assert.match(p, /kelime\s+sırasını izleme/);
  assert.match(p, /KÖTÜ \(kopya\)/);
});

test('doğrulanmış yayın: eşik altı özetlenmez; lider belgeye verified + başlık + görsel; puan düşünce akıştan çıkar', async () => {
  const LOW = { ...STORY, id: 'low', srcs: ['NTV', 'Hürriyet'] };
  const HIGH = { ...STORY, id: 'a1', srcs: ['TRT Haber', 'Anadolu Ajansı', 'NTV', 'Hürriyet'] };
  assert.ok(eo.verifyOf(HIGH, NOW).score >= 80);
  assert.ok(eo.verifyOf(LOW, NOW).score < 80);
  const db = fakeDb({ 'app_meta/ai': { site_min: 80 }, 'notify_state/news': { stories: [LOW, HIGH] } }); // site eşiği = uygulama eşiği
  const vis = [];
  const r = await eo.runBriefs(db, { now: NOW, generate: async () => ({ text: JSON.stringify({ ...GOOD, baslik: 'Çorum sarsıldı: can kaybı bildirilmedi', gorsel_varlik: 'Çorum', gorsel_anahtar: 'earthquake city' }), model: 'm' }),
    findVisual: async (story, o) => { vis.push(o); return VIS(); } });
  assert.deepEqual(r.out.map((o) => o.id), ['a1'], 'eşik altı olay özetlenmedi');
  assert.equal(r.out[0].status, 'yayında');
  assert.deepEqual(vis[0], { entity: 'Çorum', keywords: 'earthquake city', avoid: [], hassas: true, baslik: 'Çorum sarsıldı: can kaybı bildirilmedi' }, 'deprem haberi hassas: stok fotoğraf aranmaz; başlık kartı için AI başlığı');
  const lead = db.updates.find((u) => u.path === 'articles/a1').v;
  assert.equal(lead.verified, true);
  assert.equal(lead.site_listed, true, 'uygulamada yayında olan sitede de listelenir');
  assert.equal(lead.ai_title, 'Çorum sarsıldı: can kaybı bildirilmedi');
  assert.equal(lead.visual.kind, 'wikimedia');
  assert.equal(lead.visual.license, 'CC BY-SA 4.0');
  assert.ok(lead.verify.score >= 80 && lead.verify.agencies === 2);
  const other = db.updates.find((u) => u.path === 'articles/b2').v;
  assert.equal(other.verified, undefined, 'yalnız lider belge akışta (çift kayıt yok)');
  assert.deepEqual(db.docs['notify_state/brief'].recent_files, ['File:X.jpg']);

  // Rakam çelişkisi çıktı → puan düştü → akıştan çıkar (özet yeniden yazılmaz)
  db.docs['notify_state/news'] = { stories: [LOW, { ...HIGH, nums: { olu: [3, 5] } }] };
  db.updates.length = 0;
  const r2 = await eo.runBriefs(db, { now: NOW + 60_000, findVisual: VIS, generate: async () => { throw new Error('çağrılmamalı'); } });
  assert.equal(r2.refreshed, 1);
  assert.equal(db.updates[0].path, 'articles/a1');
  assert.equal(db.updates[0].v.verified, false);
});

test('başlık doğrulaması ve görsel ipuçları: kopya başlık atılır, sert görsel kelimesi temizlenir', () => {
  const v = eo.validate({ ...GOOD, baslik: STORY.more[0].t + ' ve sonrası açıklandı', gorsel_varlik: '"Çorum"', gorsel_anahtar: 'injured victim street' }, STORY);
  assert.equal(v.title, '');
  assert.ok(v.dropped.some((d) => /başlık: kopya/.test(d)));
  assert.equal(v.hints.entity, 'Çorum');
  assert.equal(v.hints.keywords, '');
});

test('bildirim: doğrulama eşiği açıkken teyitsiz önemli olay bildirilmez', () => {
  const notify = require('../src/notify');
  const now = Date.parse('2026-12-14T12:00:00Z');
  const mk = (id, srcs) => ({ id, title: `Büyük patlama ${id}`, cat: 'gundem', url: `https://x/${id}`, srcs, first_ms: now - 600_000, last_ms: now - 60_000, seen: srcs.map(() => now - 300_000), more: [] });
  const state = { stories: [mk('t1', ['NTV', 'Habertürk', 'Sözcü']), mk('t2', ['Anadolu Ajansı', 'TRT Haber', 'NTV', 'Hürriyet'])] };
  const plan = (verifyMin) => notify.planNotifications({ results: [], categories: [], state, now, verifyMin });
  const ids = (p) => p.messages.map((m) => JSON.stringify(m)).join(' ');
  const off = plan(0);
  const on = plan(80);
  assert.ok(ids(on).length <= ids(off).length);
  assert.ok(!/t1/.test(ids(on)), 'teyitsiz olay bildirilmedi');
});

test('görsel bulunamayan yayındaki olay sonraki turda yeniden denenir', async () => {
  const HIGH = { ...STORY, id: 'a1', srcs: ['TRT Haber', 'Anadolu Ajansı', 'NTV', 'Hürriyet'] };
  const db = fakeDb({ 'app_meta/ai': {}, 'notify_state/news': { stories: [HIGH] } });
  await eo.runBriefs(db, { now: NOW, findVisual: async () => null, generate: async () => ({ text: JSON.stringify({ ...GOOD, gorsel_varlik: 'Çorum' }), model: 'm' }) });
  assert.equal(db.docs['notify_state/brief'].done.a1.visual, null);
  db.updates.length = 0;
  const seen = [];
  const r = await eo.runBriefs(db, { now: NOW + 60_000, generate: async () => { throw new Error('çağrılmamalı'); }, findVisual: async (s, o) => { seen.push(o.entity); return VIS(); } });
  assert.equal(r.status, 'tamam');
  assert.deepEqual(seen, ['Çorum'], 'saklanan ipucuyla');
  assert.ok(db.updates.some((u) => u.path === 'articles/a1' && u.v.visual && u.v.visual.kind === 'wikimedia'));
});

test('akış penceresinden çıkmış yayındaki olayın görseli de belgesinden yeniden denenir; eski Pixabay seçimi kaldırılır', async () => {
  const db = fakeDb({
    'app_meta/ai': {},
    'notify_state/news': { stories: [] },
    'articles/eski': { verified: true, title: 'Eski olay', category_id: { id: 'gundem' } },
    'notify_state/brief': { day: '2026-01-01', count: 0, done: {
      eski: { n: 3, at: NOW - 3_600_000, ok: true, vat: NOW - 3_600_000, visual: null, vtries: 1, hints: { entity: '', keywords: 'school' } },
      px: { n: 3, at: NOW - 3_600_000, ok: true, vat: NOW - 3_600_000, visual: { kind: 'pixabay', url: 'u', pf: 3 } },
    } },
  });
  const seen = [];
  await eo.runBriefs(db, { now: NOW, generate: async () => { throw new Error('çağrılmamalı'); }, findVisual: async (s) => { seen.push(`${s.id}:${s.cat}`); return VIS(); } });
  assert.ok(seen.includes('eski:gundem'), 'belgeden kurulan olay');
  assert.ok(db.updates.some((u) => u.path === 'articles/eski' && u.v.visual && u.v.visual.kind === 'wikimedia'));
  assert.ok(db.updates.some((u) => u.path === 'articles/px' && u.v.visual === null), 'eski Pixabay görseli hemen kalkar');
});

test('yurt dışı olaya konmuş İstanbul fotoğrafı kaldırılıp dünya fotoğrafıyla yeniden seçilir', async () => {
  const db = fakeDb({
    'app_meta/ai': {},
    'notify_state/news': { stories: [] },
    'articles/lb': { verified: true, title: "Lübnan'da 14. gün", category_id: { id: 'son-dakika' } },
    'articles/tr': { verified: true, title: 'Samsun ve Ordu\'da kar', category_id: { id: 'son-dakika' } },
    'notify_state/brief': { day: '2026-01-01', count: 0, done: {
      lb: { n: 3, at: NOW, ok: true, vat: NOW, vr2: true, visual: { kind: 'wikimedia', file: 'File:Istanbul siluet.jpg', rep: true } },
      tr: { n: 3, at: NOW, ok: true, vat: NOW, vr2: true, visual: { kind: 'wikimedia', file: 'File:Istanbul siluet.jpg', rep: true } },
    } },
  });
  const cats = [];
  await eo.runBriefs(db, { now: NOW, generate: async () => { throw new Error('çağrılmamalı'); }, findVisual: async (s) => { cats.push(require('../src/gorsel').curatedCat(s)); return VIS(); } });
  assert.ok(db.updates.some((u) => u.path === 'articles/lb' && u.v.visual === null));
  assert.ok(!db.updates.some((u) => u.path === 'articles/tr' && u.v.visual === null), 'yurt içi olay dokunulmaz');
  assert.deepEqual(cats, ['dunya']);
});

test('hibrit editör: enforce reddi özeti yayımlamaz; düzeltme yine yerel doğrulayıcıdan geçmeli; off modda geçide gidilmez', async () => {
  const oe = require('../src/openai-editor');
  const eski = oe.paidOnce;
  const HIGH = { ...STORY, id: 'a1', srcs: ['TRT Haber', 'Anadolu Ajansı', 'NTV', 'Hürriyet'] };
  const gen = async () => ({ text: JSON.stringify({ ...GOOD, gorsel_varlik: '', gorsel_anahtar: '' }), model: 'm' });
  const mk = (mode) => fakeDb({ 'app_meta/ai': { hibrit_editor: { mode } }, 'notify_state/news': { stories: [HIGH] } });
  try {
    oe.paidOnce = async () => ({ status: 'ok', decision: 'reject' });
    const red = await eo.runBriefs(mk('enforce'), { now: NOW, generate: gen, findVisual: async () => null });
    assert.equal(red.out[0].status, 'atıldı');
    assert.ok(red.out[0].dropped.some((d) => /editör bekletti/.test(d)));
    // Uydurma rakamlı "düzeltme" yerel kuraldan geçemez → bekletilir (ücretli editör kuralları aşamaz)
    oe.paidOnce = async () => ({ status: 'ok', decision: 'revise', value: { ...GOOD, ozet: `${GOOD.ozet} Toplam 250 bina hasar gördü.` } });
    const uyd = await eo.runBriefs(mk('enforce'), { now: NOW, generate: gen, findVisual: async () => null });
    assert.equal(uyd.out[0].status, 'atıldı');
    oe.paidOnce = async () => assert.fail('off modda çağrılmamalı');
    const off = await eo.runBriefs(mk('off'), { now: NOW, generate: gen, findVisual: async () => null });
    assert.equal(off.out[0].status, 'yayında');
  } finally {
    oe.paidOnce = eski;
  }
});

test('günlük özet sınırı güne yayılır: sabah tükenmez (saatlik pay)', async () => {
  const HIGH = { ...STORY, id: 'a1', srcs: ['TRT Haber', 'Anadolu Ajansı', 'NTV', 'Hürriyet'] };
  const sabah = Date.parse('2026-12-08T08:00:00Z'); // 11:00 TSİ → pay = ceil(300 * (660+180)/1440) = 175
  const gen = async () => ({ text: JSON.stringify({ ...GOOD, gorsel_varlik: '', gorsel_anahtar: '' }), model: 'm' });
  const SIRADAN = { ...HIGH, title: 'Belediye yeni otopark düzenlemesini açıkladı', more: [] }; // acil değil → saatlik paya tabi
  const dolu = await eo.runBriefs(fakeDb({ 'app_meta/ai': {}, 'notify_state/news': { stories: [{ ...SIRADAN, first_ms: sabah - 3_600_000, last_ms: sabah - 600_000 }] }, 'notify_state/brief': { day: '2026-12-08', count: 175 } }), { now: sabah, generate: gen, findVisual: async () => null });
  assert.equal(dolu.status, 'saatlik pay');
  const aksam = Date.parse('2026-12-08T16:00:00Z'); // 19:00 TSİ → pay 275
  const acik = await eo.runBriefs(fakeDb({ 'app_meta/ai': {}, 'notify_state/news': { stories: [{ ...HIGH, first_ms: aksam - 3_600_000, last_ms: aksam - 600_000 }] }, 'notify_state/brief': { day: '2026-12-08', count: 150 } }), { now: aksam, generate: gen, findVisual: async () => null });
  assert.equal(acik.out[0].status, 'yayında', 'eski 150 sınırının üstünde akşam yine özet yazılır');
});

test('yedek ajan: ücretsiz ajan kotada → OpenAI yedek özet yazar ve yayına girer; ücretsiz sağlıklıysa çağrılmaz', async () => {
  const oe = require('../src/openai-editor');
  const eski = oe.paidOnce;
  const HIGH = { ...STORY, id: 'a1', srcs: ['TRT Haber', 'Anadolu Ajansı', 'NTV', 'Hürriyet'] };
  const mk = () => fakeDb({ 'app_meta/ai': { hibrit_editor: { mode: 'off', openai: true, yedek: true } }, 'notify_state/news': { stories: [HIGH] } });
  try {
    oe.paidOnce = async (db, q) => { assert.equal(q.yedek, true); assert.equal(q.purpose, 'fallback'); return { status: 'ok', decision: 'revise', value: { ...GOOD, gorsel_varlik: '', gorsel_anahtar: '' } }; };
    const r = await eo.runBriefs(mk(), { now: NOW, generate: async () => ({ text: '', error: 'tüm modeller kota dolu' }), findVisual: async () => null });
    assert.equal(r.out[0].status, 'yayında');
    oe.paidOnce = async () => assert.fail('sağlıklı taslakta yedek çağrılmamalı');
    const r2 = await eo.runBriefs(mk(), { now: NOW, generate: async () => ({ text: JSON.stringify({ ...GOOD, gorsel_varlik: '', gorsel_anahtar: '' }), model: 'm' }), findVisual: async () => null });
    assert.equal(r2.out[0].status, 'yayında');
  } finally {
    oe.paidOnce = eski;
  }
});

test('web sitesi: uygulama eşiğinin altındaki (ama site eşiğinin üstündeki) olay sitede listelenir, uygulamada yayınlanmaz', async () => {
  const LOW = { ...STORY, id: 'low', srcs: ['NTV', 'Hürriyet'] };
  assert.ok(eo.verifyOf(LOW, NOW).score < 80 && eo.verifyOf(LOW, NOW).score >= 30);
  const db = fakeDb({ 'app_meta/ai': {}, 'notify_state/news': { stories: [LOW] } });
  const r = await eo.runBriefs(db, { now: NOW, generate: async () => ({ text: JSON.stringify({ ...GOOD, baslik: 'Çorum sarsıldı: can kaybı bildirilmedi' }), model: 'm' }), findVisual: async () => null });
  assert.equal(r.out[0].status, 'yazıldı');
  const lead = db.updates.find((u) => u.path === 'articles/low').v;
  assert.equal(lead.verified, false, 'uygulamada yok');
  assert.equal(lead.site_listed, true, 'sitede var');
});

test('hızlı şerit: acil/geniş kitle haberi saatlik payı beklemez ve sırada en öne geçer', () => {
  assert.equal(eo.acilHaber({ title: '2027 asgari ücret belli oldu', srcs: ['A', 'B', 'C'] }), true);
  assert.equal(eo.acilHaber({ title: '2027 asgari ücret belli oldu', srcs: ['A', 'B'] }), false, '3+ yayıncı');
  assert.equal(eo.acilHaber({ title: 'Belediye yeni otopark düzenlemesini açıkladı', srcs: ['A', 'B', 'C'] }), false);
});

test('hızlı şerit: son dakika adayı (6+ yayıncı ya da 2 yayıncılı FLAŞ) saatlik payı beklemez', () => {
  const mk = (title, n) => ({ id: title, title, srcs: Array.from({ length: n }, (_, i) => `y${i}`) });
  assert.equal(eo.acilHaber(mk('Bakan yeni düzenlemeyi açıkladı', 6)), true, '6+ yayıncı');
  assert.equal(eo.acilHaber(mk('Edirne’de işçi minibüsü devrildi: 2 ölü', 2)), true, '2 yayıncılı FLAŞ');
  assert.equal(eo.acilHaber(mk('Fuar kapılarını açtı', 3)), false);
});

test('açıklama haberi: açıklamayı yapan kurum başlıkta ve özette olur', () => {
  assert.equal(eo.beyanSahibi(['Sağlık Bakanlığı: Şu an için bir salgından bahsetmek mümkün değil', 'Sağlık Bakanlığı: Salgın yok', 'SON DAKİKA: Salgın yok']), 'Sağlık Bakanlığı');
  assert.equal(eo.beyanSahibi(['SON DAKİKA: Deprem', 'VİDEO: Kaza anı']), '');
  const story = { id: 's1', title: 'Sağlık Bakanlığı: Şu an için bir salgından bahsetmek mümkün değil', srcs: ['AA', 'CNN Türk', 'Sözcü'],
    items: [{ s: 'AA', t: 'Sağlık Bakanlığı: Şu an için bir salgından bahsetmek mümkün değil' }, { s: 'Sözcü', t: 'Sağlık Bakanlığı: Solunum yolu enfeksiyonları mevsimsel' }] };
  const v = eo.validate({ ozet: 'Kış döneminde solunum yolu rahatsızlıklarındaki çoğalma mevsimsel hareketlilikten kaynaklanıyor. Konuya ilişkin değerlendirmede bulunan yetkili makamlar, halihazırda bir salgın tablosunun bulunmadığını bildirdi.', noktalar: [], neden: 'Kışın hastalık artışı kamuoyunda endişe yaratıyor.', baslik: 'Solunum yolu artışı mevsimsel: Salgın durumu yok', gorsel_varlik: '', gorsel_anahtar: '' }, story);
  assert.match(v.title, /^Sağlık Bakanlığı: Solunum yolu artışı mevsimsel, /);
  assert.match(v.brief.text, /Sağlık Bakanlığı, halihazırda/);
});

test('25 Aralık: madde başındaki sayılar silinmez, yalnız liste işareti silinir', () => {
  const f = eo.listeIsaretiSil;
  assert.deepEqual(f(['5G ihalesi yapıldı', '860 bin aile yararlanacak', '3. Lig ekibi kazandı']), ['5G ihalesi yapıldı', '860 bin aile yararlanacak', '3. Lig ekibi kazandı']);
  assert.deepEqual(f(['85-56 skorla kazandı', '2 bin 7 kişi başvurdu', '-5 derece ölçüldü']), ['85-56 skorla kazandı', '2 bin 7 kişi başvurdu', '-5 derece ölçüldü']);
  assert.deepEqual(f(['• 5G geldi', '- Karar yayımlandı', '* Ankara’da']), ['5G geldi', 'Karar yayımlandı', 'Ankara’da']);
  assert.deepEqual(f(['1. Karar alındı', '2. 5G geldi', '3. Lig başladı']), ['Karar alındı', '5G geldi', 'Lig başladı'], 'bütün maddeler sıralı numaralı');
  assert.deepEqual(f(['1) Karar alındı']), ['Karar alındı']);
  assert.deepEqual(f(['1. Lig’de haftanın maçı']), ['1. Lig’de haftanın maçı']);
});

test('25 Aralık: "1,5%" → "%1,5"; Türkçe harfsiz uzun özet yayına girmez; kaynak belgedeki rakam uydurma sayılmaz', () => {
  const s = { id: 'p', title: 'Faiz oranı 1,5 puan indi', sum: '', source: 'AA', srcs: ['AA', 'NTV'], first_ms: NOW };
  const ok = { ...GOOD, ozet: 'Merkez Bankası politika faizini 1,5% indirdi; karar piyasalarda olumlu karşılandı ve borsa yükseldi.', noktalar: [], neden: '', baslik: 'Politika faizi yeniden geriledi' };
  assert.match(eo.validate(ok, s).brief.text, /faizini %1,5 indirdi/);
  const ascii = { ...ok, ozet: 'Merkez Bankasi politika faizini indirdi; karar piyasalarda olumlu bulundu ve borsada alimlar artti. Uzmanlar kararin devam edecegini belirtti.' };
  assert.deepEqual(eo.validate(ascii, s).dropped, ['özet: Türkçe karakter yok']);
  const ek = { ...ok, ozet: 'Kararın ardından 42 banka kredi faizlerini aşağı çekti; tüketiciler için maliyetler geriledi.' };
  assert.equal(eo.validate(ek, s).brief, null);
  assert.ok(eo.validate(ek, s, { ekKaynak: [{ title: 'x', summary: 'Toplam 42 banka faiz indirdi' }] }).brief);
});

test('25 Aralık: kota güne yayılır (akşama pay kalır), acil haberin ayrı payı var', () => {
  assert.equal(eo.payOrani(0), 0.02);
  assert.equal(eo.payOrani(21 * 60), 0.88, '21.00–24.00 arasına %12 ayrılır');
  assert.equal(eo.payOrani(24 * 60), 1);
  let onceki = 0;
  for (let m = 0; m <= 1440; m += 30) { const x = eo.payOrani(m); assert.ok(x >= onceki); onceki = x; }
  const k = eo.kotaDurumu({ count: 264, acil: 0, limit: 300, trDk: 21 * 60 });
  assert.equal(k.normalKalan, 0);
  assert.equal(k.acilKalan, eo.ACIL_PAY);
  assert.equal(eo.kotaDurumu({ count: 264, acil: 40, limit: 300, trDk: 21 * 60 }).normalKalan, 40, 'acil haber normal paydan düşmez');
  assert.equal(eo.kotaDurumu({ count: 360, acil: 60, limit: 300, trDk: 1440 }).acilKalan, 0);
});

test('25 Aralık: sırada tazelik sayılır; yazılamayan acil haber 10 dk sonra yeniden denenir (en çok 3)', () => {
  const s = (id, onem, dk) => ({ ...STORY, id, title: `Kültür fuarı ${id} açıldı`, onem, first_ms: NOW - dk * 60_000, last_ms: NOW, seen: [NOW - dk * 60_000, NOW - dk * 60_000] });
  assert.deepEqual(eo.pickStories([s('eski', 62, 500), s('yeni', 55, 20)], {}, { now: NOW }).map((x) => x.id), ['yeni', 'eski']);
  const d = (tries, dk) => ({ a1: { n: STORY.srcs.length, ok: false, tries, at: NOW - dk * 60_000 } });
  assert.equal(eo.pickStories([STORY], d(1, 5), { now: NOW }).length, 0);
  assert.equal(eo.pickStories([STORY], d(1, 11), { now: NOW }).length, 1);
  assert.equal(eo.pickStories([STORY], d(3, 60), { now: NOW }).length, 0);
  const sira = s('sira', 60, 20);
  assert.equal(eo.pickStories([sira], { sira: { n: 3, ok: false, tries: 1, at: NOW - 30 * 60_000 } }, { now: NOW }).length, 0);
  assert.equal(eo.pickStories([sira], { sira: { n: 3, ok: false, tries: 1, at: NOW - 61 * 60_000 } }, { now: NOW }).length, 1);
});

test('kota: pay erken tükense de yayın durmaz; kalan hak günün kalanına yayılır ve sınır aşılmaz', () => {
  const { kotaDurumu, ACIL_PAY } = require('../src/editor-ozet');
  const dk = 15 * 60 + 45; // 25 Aralık 15.45: 231/300 kullanılmış, eğri 185'e izin veriyor
  assert.equal(kotaDurumu({ count: 231, limit: 300, trDk: dk, sonDk: 3 }).normalKalan, 0);
  assert.equal(kotaDurumu({ count: 231, limit: 300, trDk: dk, sonDk: 10 }).normalKalan, 1);
  assert.equal(kotaDurumu({ count: 300, limit: 300, trDk: dk, sonDk: 999 }).normalKalan, 0, 'günlük sınır kesin');
  assert.equal(kotaDurumu({ count: 231, limit: 300, trDk: dk, sonDk: 3 }).acilKalan, ACIL_PAY);
  // Günün kalanını 5 dakikalık turlarla oyna: her saat en az bir hak açılır, toplam 300'ü geçmez
  let count = 231; let son = dk; const saat = {};
  for (let t = dk; t < 1440; t += 5) {
    const n = Math.min(3, kotaDurumu({ count, limit: 300, trDk: t, sonDk: t - son }).normalKalan);
    if (n) { count += n; son = t; saat[Math.floor(t / 60)] = (saat[Math.floor(t / 60)] || 0) + n; }
  }
  for (let h = 16; h < 24; h += 1) assert.ok(saat[h] >= 1, `${h}.00 boş kaldı`);
  assert.ok(count <= 300);
});
