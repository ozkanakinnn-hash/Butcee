'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const onay = require('../src/onay');

function fakeDb(docs) {
  const ref = (path) => ({
    path,
    get: async () => ({ exists: docs[path] !== undefined, data: () => docs[path], get: (k) => (docs[path] || {})[k] }),
    set: async (v, o) => { docs[path] = o && o.merge ? { ...(docs[path] || {}), ...v } : v; },
  });
  return {
    docs,
    doc: ref,
    runTransaction: async (fn) => fn({ get: (r) => r.get(), set: (r, v, o) => r.set(v, o) }),
    collection: (name) => ({
      add: async () => {},
      where: () => ({ limit: () => ({ get: async () => ({ docs: Object.keys(docs).filter((p) => p.startsWith(`${name}/`) && docs[p].status === 'bekliyor')
        .map((p) => { const r = ref(p); return { id: p, ref: r, data: () => docs[p], get: (k) => docs[p][k] }; }) }) }) }),
    }),
  };
}

const NOW = 1_800_000_000_000;
const dizi = (at) => ({ kind: 'dizi', status: 'bekliyor', at, expires_at: at + 15 * 60_000, title: 'Konu', payload: { dizi: ['1/2 a', '2/2 b'], metin: '1/2 a' } });

test('dizi: onay gelmezse varsayılan PAYLAŞILMAZ; flood_otomatik=true ise eski davranış (otomatik, sahibe bildirim)', async () => {
  const db0 = fakeDb({ 'app_meta/social': {}, 'x_onay/d1': dizi(NOW - 61 * 60_000) });
  let posted0 = 0;
  await onay.expireOld(db0, NOW, { post: async () => { posted0 += 1; return {}; } });
  assert.equal(posted0, 0, 'varsayılan: onaysız paylaşım yok');
  assert.equal(db0.docs['x_onay/d1'].status, 'süresi doldu');
  const db = fakeDb({ 'app_meta/social': { owner_chat_id: '1', flood_otomatik: true }, 'x_onay/d1': dizi(NOW - 61 * 60_000), 'x_onay/d2': dizi(NOW - 5 * 60_000) });
  let posted = 0; const msgs = [];
  const fetchImpl = async (u, o) => { msgs.push(JSON.parse(o.body).text); return { ok: true, json: async () => ({ ok: true }) }; };
  await onay.expireOld(db, NOW, { token: 't', fetchImpl, post: async () => { posted += 1; return { id: 'b' }; } });
  assert.equal(posted, 1);
  assert.equal(db.docs['x_onay/d1'].status, 'gönderildi');
  assert.equal(db.docs['x_onay/d1'].auto, true);
  assert.equal(db.docs['x_onay/d2'].status, 'bekliyor', 'süresi dolmayan bekler');
  assert.match(msgs[0], /otomatik/);
});

test('dizi: kapatılmışsa ya da bayatsa otomatik paylaşılmaz', async () => {
  let posted = 0; const post = async () => { posted += 1; return {}; };
  const db = fakeDb({ 'app_meta/social': { flood_otomatik: false }, 'x_onay/d1': dizi(NOW - 61 * 60_000) });
  await onay.expireOld(db, NOW, { post });
  assert.equal(db.docs['x_onay/d1'].status, 'süresi doldu');
  const db2 = fakeDb({ 'app_meta/social': { flood_otomatik: true }, 'x_onay/d1': dizi(NOW - 4 * 3_600_000) });
  await onay.expireOld(db2, NOW, { post });
  assert.equal(db2.docs['x_onay/d1'].status, 'süresi doldu');
  assert.equal(posted, 0);
});
