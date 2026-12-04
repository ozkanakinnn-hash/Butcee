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

test('atlama süresi: günlük kota → ertesi 08:05 UTC, dakikalık → 2 dk, 404 → 7 gün, 503 → yok', () => {
  const d = gem.blockFor(429, '{"quotaId":"GenerateRequestsPerDayPerProjectPerModel-FreeTier"}', NOW);
  assert.equal(new Date(d.until).toISOString(), '2026-12-05T08:05:00.000Z');
  assert.equal(d.why, 'günlük kota');
  assert.equal(gem.blockFor(429, 'GenerateRequestsPerMinutePerProjectPerModel', NOW).until, NOW + 120_000);
  assert.equal(gem.blockFor(404, 'no longer available', NOW).why, 'model yok');
  assert.equal(gem.blockFor(503, 'overloaded', NOW), null);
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
  assert.ok(!u.models['gemini-flash-lite-latest'], '503 atlanmaz');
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
  const r1 = await gem.generate(prompt, { db, role: 'flood', apiKey: 'k', fetchImpl, json: true, schema: { type: 'OBJECT' }, now: NOW });
  assert.equal(r1.model, 'gemma-3-27b-it');
  const g = calls.find((c) => c.model === 'gemma-3-27b-it').body;
  assert.ok(!g.systemInstruction && !g.generationConfig.responseMimeType && !g.generationConfig.responseSchema);
  assert.match(g.contents[0].parts[0].text, /Sen editörsün[\s\S]*JSON döndür/);
  const u = db.docs['notify_state/ai_usage'];
  assert.equal(u.models['gemini-flash-latest'].why, 'günlük kota');
  assert.equal(u.models['gemini-pro-latest'].why, 'model yok');
  assert.equal(u.by_model['gemma-3-27b-it'].ok, 1);

  calls.length = 0;
  await gem.generate(prompt, { db, role: 'flood', apiKey: 'k', fetchImpl, now: NOW + 60_000 });
  assert.deepEqual(calls.map((c) => c.model), ['gemini-flash-lite-latest', 'gemma-3-27b-it'], 'kota dolan ve kaldırılan atlandı');
  // ertesi gün 08:05 UTC sonrası flash yeniden denenir
  calls.length = 0;
  await gem.generate(prompt, { db, role: 'flood', apiKey: 'k', fetchImpl, now: Date.parse('2026-12-05T08:10:00Z') });
  assert.equal(calls[0].model, 'gemini-flash-latest');
});
