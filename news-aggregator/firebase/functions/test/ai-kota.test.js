'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const gem = require('../src/gemini');
const ed = require('../src/editor');

const NOW = Date.parse('2026-12-04T16:11:00Z');

test('model yönlendirme: hafif işler flash-lite, dizi flash→pro→lite→gemma, ayarla değişir', () => {
  assert.equal(gem.modelOrder({}, 'sondakika')[0], 'gemini-flash-lite-latest');
  assert.equal(gem.modelOrder({}, 'ozet')[0], 'gemini-flash-lite-latest');
  assert.deepEqual(gem.modelOrder({}, 'flood'), ['gemini-flash-latest', 'gemini-pro-latest', 'gemini-flash-lite-latest', 'gemma-3-27b-it']);
  assert.equal(gem.modelOrder({}, 'bildirim')[0], 'gemini-flash-latest');
  assert.ok(gem.modelOrder({}, 'x').includes('gemma-3-27b-it'), 'genel yedekte Gemma');
  assert.deepEqual(gem.modelOrder({ role_models: { flood: ['m1', 'm2'] } }, 'flood'), ['m1', 'm2']);
});

test('atlama süresi: günlük kota → ertesi 08:05 UTC, dakikalık → 2 dk, 404 → 7 gün, 503 → 3 dk', () => {
  const d = gem.blockFor(429, '{"quotaId":"GenerateRequestsPerDayPerProjectPerModel-FreeTier"}', NOW);
  assert.equal(new Date(d.until).toISOString(), '2026-12-05T08:05:00.000Z');
  assert.equal(d.why, 'günlük kota');
  assert.equal(gem.blockFor(429, 'GenerateRequestsPerMinutePerProjectPerModel', NOW).until, NOW + 120_000);
  assert.equal(gem.blockFor(404, 'no longer available', NOW).why, 'model yok');
  assert.deepEqual(gem.blockFor(503, 'overloaded', NOW), { until: NOW + 180_000, why: 'yoğunluk' });
});

test('sayaç: model olayları by_model ve atlama listesine işlenir', () => {
  const u = ed.applyModelEvents({ day: '2026-12-04' }, [
    { model: 'gemini-flash-latest', status: 429, block: { until: NOW + 1000, why: 'günlük kota' } },
    { model: 'gemini-flash-lite-latest', status: 503 },
    { model: 'gemma-3-27b-it', status: 200 },
  ], NOW);
  assert.deepEqual(u.by_model['gemini-flash-latest'], { 429: 1 });
  assert.deepEqual(u.by_model['gemma-3-27b-it'], { ok: 1 });
  assert.equal(u.models['gemini-flash-latest'].why, 'günlük kota');
  assert.ok(!u.models['gemini-flash-lite-latest'], 'blok bilgisi olmayan olay atlatmaz');
});

function memDb(docs = {}) {
  return {
    docs,
    doc: (p) => ({ get: async () => ({ exists: docs[p] !== undefined, data: () => docs[p] }), set: async (v, o) => { docs[p] = o && o.merge ? { ...(docs[p] || {}), ...v } : v; } }),
  };
}

test('uçtan uca: kotası dolan model sonraki çağrıda denenmez; Gemma isteği sistem talimatsız ve JSON kipsiz', async () => {
  const db = memDb({ 'app_meta/ai': {} });
  const calls = [];
  const fetchImpl = async (url, opt) => {
    const model = url.match(/models\/([^:]+)/)[1];
    calls.push({ model, body: JSON.parse(opt.body) });
    if (model === 'gemini-flash-latest') return { ok: false, status: 429, text: async () => 'Quota exceeded: GenerateRequestsPerDayPerProjectPerModel-FreeTier' };
    if (model === 'gemini-pro-latest') return { ok: false, status: 404, text: async () => 'model not found' };
    if (model === 'gemini-flash-lite-latest') return { ok: false, status: 503, text: async () => 'overloaded' };
    return { ok: true, json: async () => ({ candidates: [{ content: { parts: [{ text: '{"ok":true}' }] } }] }) };
  };
  const prompt = `Sen editörsün.\n=== GÖREV ===\nJSON döndür`;
  const r1 = await gem.generate(prompt, { db, role: 'flood', apiKey: 'k', fetchImpl, json: true, schema: { type: 'OBJECT' }, now: NOW, retryDelayMs: 0 });
  assert.equal(r1.model, 'gemma-3-27b-it');
  const g = calls.find((c) => c.model === 'gemma-3-27b-it').body;
  assert.ok(!g.systemInstruction && !g.generationConfig.responseMimeType && !g.generationConfig.responseSchema);
  assert.match(g.contents[0].parts[0].text, /Sen editörsün[\s\S]*JSON döndür/);
  const u = db.docs['notify_state/ai_usage'];
  assert.equal(u.models['gemini-flash-latest'].why, 'günlük kota');
  assert.equal(u.models['gemini-pro-latest'].why, 'model yok');
  assert.equal(u.by_model['gemma-3-27b-it'].ok, 1);

  assert.equal(calls.filter((c) => c.model === 'gemini-flash-lite-latest').length, 2, '503: aynı modelde bir kez yeniden denendi');
  assert.equal(u.models['gemini-flash-lite-latest'].why, 'yoğunluk');
  calls.length = 0;
  await gem.generate(prompt, { db, role: 'flood', apiKey: 'k', fetchImpl, now: NOW + 60_000, retryDelayMs: 0 });
  assert.deepEqual(calls.map((c) => c.model), ['gemma-3-27b-it'], 'kota dolan, kaldırılan ve yoğun (3 dk) atlandı');
  calls.length = 0;
  await gem.generate(prompt, { db, role: 'flood', apiKey: 'k', fetchImpl, now: NOW + 4 * 60_000, retryDelayMs: 0 });
  assert.equal(calls[0].model, 'gemini-flash-lite-latest', '3 dk sonra yoğun model yeniden denenir');
  // ertesi gün 08:05 UTC sonrası flash yeniden denenir
  calls.length = 0;
  await gem.generate(prompt, { db, role: 'flood', apiKey: 'k', fetchImpl, now: Date.parse('2026-12-05T08:10:00Z'), retryDelayMs: 0 });
  assert.equal(calls[0].model, 'gemini-flash-latest');
});

test('503 yoğunluk: kısa bekleyip aynı modelde yeniden dener; başarılıysa diğer modele geçmez', async () => {
  let n = 0;
  const fetchImpl = async (url) => {
    const model = url.match(/models\/([^:]+)/)[1];
    if (model === 'gemini-flash-lite-latest' && (n += 1) === 1) return { ok: false, status: 503, text: async () => 'high demand' };
    return { ok: true, json: async () => ({ candidates: [{ content: { parts: [{ text: `cevap ${model}` }] } }] }) };
  };
  const r = await gem.generate('soru', { apiKey: 'k', fetchImpl, role: 'sondakika', retryDelayMs: 0 });
  assert.equal(r.model, 'gemini-flash-lite-latest');
  assert.equal(n, 2);
});

test('devre kesici: yalnız yoğunlukta 15 dk, kotada 1 saat; görsel hataları saymaz', () => {
  let u = {};
  for (let i = 0; i < 3; i++) u = ed.nextUsage(u, 'x', { ok: false, error: 'gemini-flash-lite-latest: HTTP 503 high demand', now: NOW });
  assert.equal(u.open_until, NOW + 15 * 60_000);
  assert.equal(u.open_why, 'yoğunluk');
  assert.match(ed.gateDecision(u, 'x', { now: NOW + 1000 }).reason, /15 dk/);
  let k = {};
  for (let i = 0; i < 3; i++) k = ed.nextUsage(k, 'x', { ok: false, error: 'HTTP 429 quota | HTTP 503', now: NOW });
  assert.equal(k.open_until, NOW + 60 * 60_000);
  let g = {};
  for (let i = 0; i < 5; i++) g = ed.nextUsage(g, 'gorsel', { ok: false, error: 'HTTP 429', now: NOW, breaker: false });
  assert.ok(!g.open_until, 'görsel kota hatası devre kesiciyi açmaz');
  assert.equal(g.fail_streak, 0);
});

test('model keşfi: erişilebilir modellerden ek yedekler; listede olmayan sabit Gemma çıkar', async () => {
  const avail = ['gemini-flash-latest', 'gemini-2.5-flash-lite', 'gemini-3.0-flash-lite', 'gemini-3.0-flash', 'gemini-3.0-flash-preview-09',
    'gemma-3-12b-it', 'gemma-4-27b-it', 'gemma-4-9b-it', 'gemini-pro-latest'];
  assert.deepEqual(gem.discoveredExtras(avail), ['gemini-3.0-flash-lite', 'gemini-3.0-flash', 'gemma-4-27b-it']);
  const order = gem.modelOrder({ available_models: avail }, 'sondakika');
  assert.deepEqual(order, ['gemini-flash-lite-latest', 'gemini-flash-latest', 'gemini-3.0-flash-lite', 'gemini-3.0-flash', 'gemma-4-27b-it']);
  assert.ok(!order.includes('gemma-3-27b-it'));
  assert.ok(gem.modelOrder({}, 'sondakika').includes('gemma-3-27b-it'), 'liste bilinmiyorsa eski davranış');

  const docs = { 'app_meta/ai': {} };
  const db = { doc: (p) => ({ get: async () => ({ data: () => docs[p] }), set: async (v) => { docs[p] = { ...(docs[p] || {}), ...v }; } }) };
  let calls = 0;
  const fetchImpl = async () => {
    calls += 1;
    return { ok: true, json: async () => ({ models: [
      { name: 'models/gemini-3.0-flash-lite', supportedGenerationMethods: ['generateContent'] },
      { name: 'models/gemma-4-27b-it', supportedGenerationMethods: ['generateContent'] },
      { name: 'models/text-embedding-004', supportedGenerationMethods: ['embedContent'] },
      { name: 'models/gemini-2.5-flash-image', supportedGenerationMethods: ['generateContent'] },
    ] }) };
  };
  const r = await gem.discoverModels(db, { apiKey: 'k', fetchImpl, now: NOW });
  assert.equal(r.status, 'tamam');
  assert.deepEqual(docs['app_meta/ai'].available_models, ['gemini-3.0-flash-lite', 'gemma-4-27b-it']);
  assert.equal((await gem.discoverModels(db, { apiKey: 'k', fetchImpl, now: NOW + 60_000 })).status, 'güncel', 'günde bir kez');
  assert.equal(calls, 1);
});
