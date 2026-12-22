'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const xg = require('../src/x-gonder');

const db = () => { const docs = {}; return { docs, doc: (p) => ({ get: async () => ({ data: () => docs[p] }), set: async (v) => { docs[p] = { ...(docs[p] || {}), ...v }; } }) }; };
const cfg = { enabled: true, x_enabled: true, x_webhook: 'https://hook.eu1.make.com/x', make_ops_per_post: 3 };

test('Buffer başarılı: Make çağrılmaz, kart görseli eklenir', async () => {
  const d = db();
  const calls = [];
  const fetchImpl = async (url, o) => {
    calls.push({ url, body: JSON.parse(o.body) });
    return { ok: true, json: async () => ({ data: { createPost: { __typename: 'PostActionSuccess', post: { id: 'p1' } } } }) };
  };
  const r = await xg.sendX(d, cfg, { metin: 'METİN', gorsel_kart: 'https://k/1.png' }, { fetchImpl, key: 'K' });
  assert.deepEqual(r, { via: 'buffer', id: 'p1' });
  assert.equal(calls.length, 1);
  assert.equal(calls[0].body.variables.input.text, 'METİN');
  assert.equal(calls[0].body.variables.input.mode, 'shareNow');
  assert.deepEqual(calls[0].body.variables.input.assets, [{ image: { url: 'https://k/1.png', metadata: { altText: 'METİN' } } }]);
  assert.equal(calls[0].body.variables.input.needsApproval, false);
  assert.match(d.docs['app_meta/social'].buffer_status, /^ok/);
});

test('make_yedek=true iken Buffer hata verirse Make yedeği; ikisi de hata verirse hata fırlar', async () => {
  const d = db();
  const urls = [];
  const fetchImpl = async (url) => {
    urls.push(url);
    if (url.includes('buffer')) return { ok: true, json: async () => ({ errors: [{ message: 'Unknown field' }] }) };
    return new Response('Accepted');
  };
  const r = await xg.sendX(d, { ...cfg, make_yedek: true }, { metin: 'M' }, { fetchImpl, key: 'K' });
  assert.equal(r.via, 'make');
  assert.match(r.bufferError, /Unknown field/);
  assert.ok(urls.some((u) => u.includes('make.com')));
  assert.match(d.docs['app_meta/social'].buffer_status, /Make yedeği/);
  const r2 = await xg.sendX(d, { ...cfg, make_yedek: true }, { metin: 'M' }, { fetchImpl: async (u) => (u.includes('buffer') ? { ok: true, json: async () => ({ data: { createPost: { __typename: 'MutationError', message: 'limit' } } }) } : new Response('Accepted')), key: 'K' });
  assert.match(r2.bufferError, /limit/);
  // Buffer kesin hata (400) + Make 500 → hata fırlar (Buffer 5xx ise durum belirsiz sayılır, Make'e geçilmez)
  await assert.rejects(xg.sendX(d, { ...cfg, make_yedek: true }, { metin: 'M' }, { fetchImpl: async (u) => new Response('x', { status: u.includes('buffer') ? 400 : 500 }), key: 'K' }), /webhook HTTP 500/);
  // Varsayılan (make_yedek kapalı): Buffer kesin hatasında Make'e gidilmez, hata fırlar (gönderi kaybolmaz, yeniden denenir)
  const urls2 = [];
  await assert.rejects(xg.sendX(db(), cfg, { metin: 'M' }, { fetchImpl: async (u) => { urls2.push(u); return u.includes('buffer') ? { ok: true, json: async () => ({ errors: [{ message: 'Unknown field' }] }) } : new Response('Accepted'); }, key: 'K' }), /Make yedeği kapalı/);
  assert.ok(!urls2.some((u) => u.includes('make.com')), 'kapalı Make senaryosuna gönderilmez');
});

test('kart yoksa assets boş liste; dizi metadata.twitter.thread olarak gider', async () => {
  const bodies = [];
  const fetchImpl = async (u, o) => { bodies.push(JSON.parse(o.body)); return { ok: true, json: async () => ({ data: { createPost: { __typename: 'PostActionSuccess', post: { id: 'p' } } } }) }; };
  await xg.sendX(db(), cfg, { metin: 'A', dizi: ['A', 'B', 'C'] }, { fetchImpl, key: 'K' });
  const inp = bodies[0].variables.input;
  assert.deepEqual(inp.assets, []);
  assert.deepEqual(inp.metadata.twitter.thread.map((t) => t.text), ['A', 'B', 'C']);
});

test('anahtar yoksa ya da gonderici=make ise doğrudan Make', async () => {
  const urls = [];
  const fetchImpl = async (url) => { urls.push(url); return new Response('Accepted'); };
  assert.equal((await xg.sendX(db(), cfg, { metin: 'M' }, { fetchImpl, key: '' })).via, 'make');
  assert.equal((await xg.sendX(db(), { ...cfg, gonderici: 'make' }, { metin: 'M' }, { fetchImpl, key: 'K' })).via, 'make');
  assert.ok(urls.every((u) => u.includes('make.com')));
});
