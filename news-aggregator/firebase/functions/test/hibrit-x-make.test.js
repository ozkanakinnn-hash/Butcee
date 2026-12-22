'use strict';

// Hibrit editörün X haberlerine entegrasyonu: Make webhook yolu ve Buffer (X) yolu ayrı ayrı.
// Ücretli geçit (openai-editor.paidOnce) sahtedir; gerçek ağ çağrısı yapılmaz.
const test = require('node:test');
const assert = require('node:assert/strict');
const { runMake, DEFAULTS } = require('../src/make');
const oe = require('../src/openai-editor');
const xg = require('../src/x-gonder');

const NOW = Date.parse('2026-11-06T11:00:00Z'); // 14:00 TSİ
const story = (id, title, n) => ({ id, title, url: `https://ornek.com/${id}`, source: 'AA', srcs: Array.from({ length: n }, (_, i) => `Y${i}`), last_ms: NOW - 10 * 60_000, cat: 'gundem', br: false });
const config = { ...DEFAULTS, enabled: true, x_enabled: true, x_webhook: 'https://hook.eu1.make.com/abc', dry_run: false, onay_seviyesi: 'kapali' };
const OZET = 'Kararın ayrıntıları resmi açıklamayla duyuruldu.';
const DUZELT = { baslik: 'Merkez Bankası politika faizini sabit bıraktı', ozet: 'Para Politikası Kurulu kararını resmi açıklamayla duyurdu.' };

function fakeDb(mode, extra = {}) {
  const docs = {
    'app_meta/social': { ...config, ...extra }, 'app_meta/ai': mode ? { hibrit_editor: { mode } } : {},
    'notify_state/news': { stories: [story('g', 'Merkez Bankası faiz kararını açıkladı', 5)] },
    'articles/g': { title: 'Merkez Bankası faiz kararını açıkladı', summary: 'PPK politika faizini yüzde 40 seviyesinde sabit tuttu.', source_name: 'AA' },
  };
  return {
    docs,
    doc: (p) => ({ get: async () => ({ exists: docs[p] !== undefined, data: () => docs[p], get: (k) => (docs[p] || {})[k] }), set: async (v, o) => { docs[p] = o && o.merge ? { ...(docs[p] || {}), ...v } : v; } }),
    collection: () => ({ add: async () => {} }),
  };
}
const withGate = async (fn, gate) => {
  const eski = oe.paidOnce;
  oe.paidOnce = gate;
  try { return await fn(); } finally { oe.paidOnce = eski; }
};

test('Make yolu: enforce düzeltmesi webhook gövdesine girer; istek tek pakette (başlık+özet) ve kaynak RSS metniyle', async () => {
  const posted = [];
  const fetchImpl = async (url, o) => { posted.push({ url, body: JSON.parse(o.body) }); return new Response('Accepted'); };
  let istek = null;
  const r = await withGate(() => runMake(fakeDb('enforce'), { now: NOW, fetchImpl, summarize: async () => OZET }),
    async (db, q) => { istek = q; return { status: 'ok', decision: 'revise', value: DUZELT }; });
  assert.equal(r.status, 'gönderildi');
  const g = posted.find((p) => p.body.tur === 'gundem');
  assert.ok(g && g.url.includes('hook.eu1.make.com'), 'Make webhook');
  assert.match(g.body.metin, /politika faizini sabit bıraktı/);
  assert.match(g.body.metin, /Para Politikası Kurulu/);
  assert.equal(istek.jobKey, 'x:gundem:g');
  assert.equal(istek.purpose, 'review');
  assert.deepEqual(Object.keys(istek.draft).sort(), ['baslik', 'ozet'], 'tek paket: başlık + özet');
  assert.equal(istek.sources[0].summary, 'PPK politika faizini yüzde 40 seviyesinde sabit tuttu.', 'ilgili haberin RSS metni');
});

test('Make yolu: enforce reddi gönderilmez; uydurma rakamlı düzeltme yerel kuraldan geçemez', async () => {
  for (const gate of [async () => ({ status: 'ok', decision: 'reject' }), async () => ({ status: 'ok', decision: 'revise', value: { ...DUZELT, ozet: 'Kurul faizi 250 baz puan indirdi ve kararı duyurdu.' } })]) {
    const posted = [];
    const db = fakeDb('enforce');
    await withGate(() => runMake(db, { now: NOW, fetchImpl: async (u, o) => { posted.push(JSON.parse(o.body)); return new Response('Accepted'); }, summarize: async () => OZET }), gate);
    assert.equal(posted.filter((p) => p.tur === 'gundem').length, 0);
    assert.match(db.docs['app_meta/social'].make_status || '', /editör bekletti/);
  }
});

test('Make yolu: gölge mod metni değiştirmez; off modda geçide hiç gidilmez', async () => {
  const posted = [];
  const fetchImpl = async (u, o) => { posted.push(JSON.parse(o.body)); return new Response('Accepted'); };
  await withGate(() => runMake(fakeDb('shadow'), { now: NOW, fetchImpl, summarize: async () => OZET }), async () => ({ status: 'ok', decision: 'revise', value: DUZELT }));
  assert.match(posted.find((p) => p.tur === 'gundem').metin, /faiz kararını açıkladı/);
  posted.length = 0;
  await withGate(() => runMake(fakeDb(null), { now: NOW, fetchImpl, summarize: async () => OZET }), async () => assert.fail('off modda çağrılmamalı'));
  assert.equal(posted.filter((p) => p.tur === 'gundem').length, 1);
});

test('X (Buffer) yolu: enforce düzeltmesi Buffer gönderisine girer, Make\'e ayrıca gitmez; ret gönderilmez', async () => {
  xg.setKey('test-anahtar');
  try {
    const buffer = [];
    const make = [];
    const fetchImpl = async (url, o) => {
      if (String(url).includes('buffer.com')) {
        buffer.push(JSON.parse(o.body).variables.input);
        return { ok: true, status: 200, json: async () => ({ data: { createPost: { __typename: 'PostActionSuccess', post: { id: `p${buffer.length}` } } } }) };
      }
      make.push(JSON.parse(o.body));
      return new Response('Accepted');
    };
    await withGate(() => runMake(fakeDb('enforce'), { now: NOW, fetchImpl, summarize: async () => OZET }), async () => ({ status: 'ok', decision: 'revise', value: DUZELT }));
    assert.equal(buffer.length, 1);
    assert.match(buffer[0].text, /politika faizini sabit bıraktı/);
    assert.equal(make.filter((p) => p.tur === 'gundem').length, 0, 'Buffer başarılı: Make yedeğine gidilmez');

    buffer.length = 0;
    await withGate(() => runMake(fakeDb('enforce'), { now: NOW, fetchImpl, summarize: async () => OZET }), async () => ({ status: 'ok', decision: 'reject' }));
    assert.equal(buffer.length, 0, 'reddedilen haber X\'e gitmez');
  } finally {
    xg.setKey('');
  }
});
