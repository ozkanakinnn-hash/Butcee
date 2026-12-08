'use strict';

// Groq yedeği: Gemini yanıt veremeyince devreye girer; anahtar yoksa hiç çağrılmaz; günlük sınır; denetim.
const test = require('node:test');
const assert = require('node:assert/strict');
const gem = require('../src/gemini');
const groq = require('../src/groq');

const NOW = Date.parse('2026-12-08T12:00:00Z');
function memDb(docs = {}) {
  return {
    docs,
    doc: (p) => ({ get: async () => ({ exists: docs[p] !== undefined, data: () => docs[p] }), set: async (v, o) => { docs[p] = o && o.merge ? { ...(docs[p] || {}), ...v } : v; } }),
  };
}

test('Groq ana: sistem talimatı ayrı mesaj, JSON kipi; düşünce bloğu atılır', async () => {
  const calls = [];
  const fetchImpl = async (url, opt) => {
    calls.push({ url, body: opt && opt.body ? JSON.parse(opt.body) : null, auth: opt && opt.headers && (opt.headers.Authorization || opt.headers['x-goog-api-key']) });
    if (url.includes('generativelanguage')) return { ok: false, status: 503, text: async () => 'high demand' };
    return { ok: true, json: async () => ({ choices: [{ message: { content: '<think>plan</think>{"ok":true}' } }] }) };
  };
  const r = await gem.generate('Sen editörsün.\n=== GÖREV ===\nJSON döndür', { apiKey: 'g', groqKey: 'q', fetchImpl, json: true, retryDelayMs: 0, role: 'sondakika' });
  assert.equal(r.text, '{"ok":true}');
  assert.equal(r.model, 'groq:openai/gpt-oss-120b');
  assert.equal(calls.find((c) => c.url.includes('api.groq.com')).body.reasoning_effort, 'low');
  const g = calls.find((c) => c.url.includes('api.groq.com'));
  assert.equal(g.auth, 'Bearer q');
  assert.deepEqual(g.body.messages.map((m) => m.role), ['system', 'user']);
  assert.deepEqual(g.body.response_format, { type: 'json_object' });
});

test('sıra: Groq ana, Gemini yedek; ayarla tersine döner; Groq anahtarı yoksa yalnız Gemini', async () => {
  assert.deepEqual(gem.providerOrder({}, true), ['groq', 'gemini']);
  assert.deepEqual(gem.providerOrder({ primary: 'gemini' }, true), ['gemini', 'groq']);
  assert.deepEqual(gem.providerOrder({ groq: false }, true), ['gemini']);
  assert.deepEqual(gem.providerOrder({}, false), ['gemini']);

  const seen = [];
  const both = async (url) => {
    seen.push(url.includes('api.groq.com') ? 'groq' : 'gemini');
    if (url.includes('api.groq.com')) return { ok: true, json: async () => ({ choices: [{ message: { content: 'groq cevap' } }] }) };
    return { ok: true, json: async () => ({ candidates: [{ content: { parts: [{ text: 'gemini cevap' }] } }] }) };
  };
  assert.equal((await gem.generate('x', { apiKey: 'g', groqKey: 'q', fetchImpl: both })).text, 'groq cevap');
  assert.deepEqual(seen, ['groq'], 'Groq başarılıysa Gemini çağrılmaz');
  seen.length = 0;
  assert.equal((await gem.generate('x', { apiKey: 'g', groqKey: 'q', fetchImpl: both, config: { enabled: true, primary: 'gemini' } })).text, 'gemini cevap');
  assert.deepEqual(seen, ['gemini']);

  // Groq tümden başarısız → Gemini yedeği
  seen.length = 0;
  const groqDown = async (url) => {
    seen.push(url.includes('api.groq.com') ? 'groq' : 'gemini');
    if (url.includes('api.groq.com')) return { ok: false, status: 500, text: async () => 'down' };
    return { ok: true, json: async () => ({ candidates: [{ content: { parts: [{ text: 'gemini yedek' }] } }] }) };
  };
  const r = await gem.generate('x', { apiKey: 'g', groqKey: 'q', fetchImpl: groqDown });
  assert.equal(r.text, 'gemini yedek');
  assert.equal(seen.filter((x) => x === 'groq').length, 3, 'üç Groq modeli denendi');

  // Anahtar yok → Groq hiç çağrılmaz
  seen.length = 0;
  await gem.generate('x', { apiKey: 'g', groqKey: '', fetchImpl: both });
  assert.deepEqual(seen, ['gemini']);
});

test('Groq kota: 429 alan model Retry-After süresince atlanır, sıradakine geçilir', async () => {
  const NOWX = Date.parse('2026-12-08T12:00:00Z');
  assert.equal(groq.groqBlock(429, '', '120', NOWX).until, NOWX + 120_000);
  assert.equal(groq.groqBlock(429, 'Limit tokens per day (TPD)', null, NOWX).why, 'günlük kota');
  assert.equal(groq.groqBlock(429, 'rate limit', null, NOWX).until, NOWX + 60_000);
  assert.equal(groq.groqBlock(400, 'The model has been decommissioned', null, NOWX).why, 'model yok');
  assert.equal(groq.groqBlock(500, '', null, NOWX), null);

  const db = memDb({});
  const models = [];
  const fetchImpl = async (url, opt) => {
    const m = JSON.parse(opt.body).model;
    models.push(m);
    if (m === groq.DEFAULT_MODELS[0]) return { ok: false, status: 429, headers: { get: () => '3600' }, text: async () => 'tokens per day' };
    return { ok: true, json: async () => ({ choices: [{ message: { content: `cevap ${m}` } }] }) };
  };
  const r1 = await groq.generateGroq('x', { apiKey: 'q', db, now: NOWX, fetchImpl });
  assert.equal(r1.model, `groq:${groq.DEFAULT_MODELS[1]}`);
  models.length = 0;
  const r2 = await groq.generateGroq('x', { apiKey: 'q', db, now: NOWX + 60_000, fetchImpl });
  assert.deepEqual(models, [groq.DEFAULT_MODELS[1]], 'kotası dolan model atlandı');
  assert.equal(r2.text, `cevap ${groq.DEFAULT_MODELS[1]}`);
  models.length = 0;
  await groq.generateGroq('x', { apiKey: 'q', db, now: NOWX + 3601_000, fetchImpl });
  assert.equal(models[0], groq.DEFAULT_MODELS[0], 'süre dolunca yeniden denenir');
});

test('Groq: model sırası, 401 anahtar hatasında durur, günlük sınır ve sayaç', async () => {
  assert.deepEqual(groq.groqOrder({}), groq.DEFAULT_MODELS.slice(0, 3));
  assert.deepEqual(groq.groqOrder({ groq_available: ['qwen/qwen3-32b', 'llama-3.1-8b-instant'] }), ['qwen/qwen3-32b', 'llama-3.1-8b-instant']);
  // Gerçek hesap listesi (Aralık 2026): tercih sırası, allam elenir
  assert.deepEqual(groq.groqOrder({ groq_available: ['openai/gpt-oss-20b', 'allam-2-7b', 'qwen/qwen3.8-27b', 'openai/gpt-oss-120b'] }),
    ['openai/gpt-oss-120b', 'qwen/qwen3.8-27b', 'openai/gpt-oss-20b']);
  assert.deepEqual(groq.groqOrder({ groq_models: ['m1'] }), ['m1']);

  let n = 0;
  const r401 = await groq.generateGroq('x', { apiKey: 'q', fetchImpl: async () => { n += 1; return { ok: false, status: 401, text: async () => 'invalid key' }; } });
  assert.equal(n, 1);
  assert.match(r401.error, /401/);

  const db = memDb({ 'notify_state/ai_usage': { groq: { day: '2026-12-08', count: 5 } } });
  const lim = await groq.generateGroq('x', { apiKey: 'q', config: { groq_daily: 5 }, db, now: NOW, fetchImpl: async () => { throw new Error('çağrılmamalı'); } });
  assert.match(lim.error, /günlük sınır/);
  const db2 = memDb({});
  await groq.generateGroq('x', { apiKey: 'q', db: db2, now: NOW, fetchImpl: async () => ({ ok: true, json: async () => ({ choices: [{ message: { content: 'tamam' } }] }) }) });
  assert.equal(db2.docs['notify_state/ai_usage'].groq.count, 1);
  assert.equal(db2.docs['notify_state/ai_usage'].groq.ok, 1);
});

test('Groq denetimi: model listesi kaydedilir, geçersiz anahtar ve anahtarsız durum raporlanır, günde bir kez', async () => {
  const db = memDb({ 'app_meta/ai': {} });
  let calls = 0;
  const fetchImpl = async () => { calls += 1; return { ok: true, json: async () => ({ data: [{ id: 'llama-3.3-70b-versatile' }, { id: 'whisper-large-v3' }, { id: 'qwen/qwen3-32b' }] }) }; };
  const r = await groq.checkGroq(db, { apiKey: 'q', fetchImpl, now: NOW });
  assert.equal(r.status, 'bağlandı');
  assert.deepEqual(db.docs['app_meta/ai'].groq_available, ['llama-3.3-70b-versatile', 'qwen/qwen3-32b']);
  assert.match(db.docs['app_meta/ai'].groq_status, /bağlandı \(2 model\)/);
  assert.equal((await groq.checkGroq(db, { apiKey: 'q', fetchImpl, now: NOW + 1000 })).status, 'güncel');
  assert.equal(calls, 1);
  const db2 = memDb({ 'app_meta/ai': {} });
  await groq.checkGroq(db2, { apiKey: 'q', now: NOW, fetchImpl: async () => ({ ok: false, status: 401 }) });
  assert.match(db2.docs['app_meta/ai'].groq_status, /anahtar geçersiz/);
  const db3 = memDb({ 'app_meta/ai': {} });
  await groq.checkGroq(db3, { apiKey: '', now: NOW });
  assert.match(db3.docs['app_meta/ai'].groq_status, /anahtar yok/);
});

test('Groq JSON denetimi hatası (400): aynı model JSON kipi kapalı yeniden denenir', async () => {
  const bodies = [];
  const fetchImpl = async (url, opt) => {
    const b = JSON.parse(opt.body);
    bodies.push(b);
    if (b.response_format) return { ok: false, status: 400, text: async () => '{"error":{"message":"Failed to validate JSON. Please adjust your prompt.","code":"json_validate_failed"}}' };
    return { ok: true, json: async () => ({ choices: [{ message: { content: 'Açıklama {"ozet":"tamam"}' } }] }) };
  };
  const r = await groq.generateGroq('JSON döndür', { apiKey: 'q', json: true, fetchImpl });
  assert.equal(r.model, `groq:${groq.DEFAULT_MODELS[0]}`);
  assert.equal(bodies.length, 2);
  assert.equal(bodies[0].model, bodies[1].model, 'aynı model');
  assert.ok(bodies[0].response_format && !bodies[1].response_format);
  assert.match(r.text, /"ozet":"tamam"/);
});
