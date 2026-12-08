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

test('Gemini 503 verince Groq devreye girer; sistem talimatı ayrı mesaj, JSON kipi; düşünce bloğu atılır', async () => {
  const calls = [];
  const fetchImpl = async (url, opt) => {
    calls.push({ url, body: opt && opt.body ? JSON.parse(opt.body) : null, auth: opt && opt.headers && (opt.headers.Authorization || opt.headers['x-goog-api-key']) });
    if (url.includes('generativelanguage')) return { ok: false, status: 503, text: async () => 'high demand' };
    return { ok: true, json: async () => ({ choices: [{ message: { content: '<think>plan</think>{"ok":true}' } }] }) };
  };
  const r = await gem.generate('Sen editörsün.\n=== GÖREV ===\nJSON döndür', { apiKey: 'g', groqKey: 'q', fetchImpl, json: true, retryDelayMs: 0, role: 'sondakika' });
  assert.equal(r.text, '{"ok":true}');
  assert.equal(r.model, 'groq:llama-3.3-70b-versatile');
  const g = calls.find((c) => c.url.includes('api.groq.com'));
  assert.equal(g.auth, 'Bearer q');
  assert.deepEqual(g.body.messages.map((m) => m.role), ['system', 'user']);
  assert.deepEqual(g.body.response_format, { type: 'json_object' });
});

test('Gemini başarılıysa Groq çağrılmaz; anahtar yoksa Gemini hatası aynen döner', async () => {
  let groqCalls = 0;
  const ok = async (url) => {
    if (url.includes('api.groq.com')) groqCalls += 1;
    return { ok: true, json: async () => ({ candidates: [{ content: { parts: [{ text: 'gemini' }] } }] }) };
  };
  assert.equal((await gem.generate('x', { apiKey: 'g', groqKey: 'q', fetchImpl: ok })).text, 'gemini');
  assert.equal(groqCalls, 0);
  const fail = async (url) => {
    if (url.includes('api.groq.com')) groqCalls += 1;
    return { ok: false, status: 503, text: async () => '' };
  };
  const r = await gem.generate('x', { apiKey: 'g', groqKey: '', fetchImpl: fail, retryDelayMs: 0 });
  assert.equal(r.text, '');
  assert.equal(groqCalls, 0);
});

test('Groq: model sırası, 401 anahtar hatasında durur, günlük sınır ve sayaç', async () => {
  assert.deepEqual(groq.groqOrder({}), groq.DEFAULT_MODELS.slice(0, 3));
  assert.deepEqual(groq.groqOrder({ groq_available: ['qwen/qwen3-32b', 'llama-3.1-8b-instant'] }), ['qwen/qwen3-32b', 'llama-3.1-8b-instant']);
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
