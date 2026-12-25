'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const f = require('../src/fiyat-alarm');

test('fiyat alarmı: üstüne/altına geçen alarm tetiklenir, diğerleri kalır, bozuk kayıt atılır', () => {
  const values = { usdtry: 35.5, gram_gold: 3012 };
  const r = f.evaluate([
    { a: 'gram_gold', up: true, v: 3000 },
    { a: 'usdtry', up: true, v: 36 },
    { a: 'usdtry', up: false, v: 35.6 },
    { a: 'bitcoin', up: true, v: 1 },
    { a: 'eurtry', up: true, v: 40 },
  ], values);
  assert.deepEqual(r.fired.map((x) => `${x.a}:${x.up}`), ['gram_gold:true', 'usdtry:false']);
  assert.deepEqual(r.kept, [{ a: 'usdtry', up: true, v: 36 }, { a: 'eurtry', up: true, v: 40 }]);
});

test('fiyat alarmı: bildirim metni ve tek cihaza gönderim', () => {
  const m = f.alarmMessage('tok', { a: 'gram_gold', up: true, v: 3000, cur: 3012 });
  assert.equal(m.notification.title, 'Gram altın 3.000 ₺ üstüne çıktı');
  assert.match(m.notification.body, /Şu an 3.012 ₺/);
  const wire = require('../src/notify').toWire(m);
  assert.equal(wire.token, 'tok');
  assert.equal(wire.condition, undefined);
});

test('fiyat alarmı: tur — gönderilen silinir, geçersiz jeton belgesi silinir', async () => {
  const docs = {
    'price_alarms/a': { token: 't1', alarms: [{ a: 'gram_gold', up: true, v: 3000 }, { a: 'usdtry', up: true, v: 99 }] },
    'price_alarms/b': { token: 'dead', alarms: [{ a: 'gram_gold', up: true, v: 1 }] },
  };
  const ref = (k) => ({ update: async (v) => { docs[k] = { ...docs[k], ...v }; }, delete: async () => { delete docs[k]; } });
  const db = {
    doc: () => ({ get: async () => ({ data: () => ({ items: [{ id: 'gram_gold', value: 3012 }, { id: 'usdtry', value: 35 }] }) }) }),
    collection: () => ({ limit: () => ({ get: async () => {
      const list = Object.keys(docs).map((k) => ({ data: () => docs[k], ref: ref(k) }));
      return { size: list.length, docs: list };
    } }) }),
  };
  const sent = [];
  const messaging = { send: async (m) => { if (m.token === 'dead') { const e = new Error('x'); e.code = 'messaging/registration-token-not-registered'; throw e; } sent.push(m); } };
  const r = await f.runAlarms(db, messaging);
  assert.equal(r.sent, 1);
  assert.deepEqual(docs['price_alarms/a'].alarms, [{ a: 'usdtry', up: true, v: 99 }]);
  assert.equal(docs['price_alarms/b'], undefined);
});

test('fiyat alarmı: yeni belgenin jetonu bir kez gönderimsiz denenir; geçersizse silinir, geçici hatada kalır', async () => {
  const kayit = { iyi: {}, sahte: {}, gecici: {}, eski: { jeton_ok: true } };
  const silinen = []; const denenen = [];
  const docs = Object.entries(kayit).map(([k, ek]) => ({ data: () => ({ token: k, alarms: [{ a: 'usdtry', up: true, v: 99 }], ...ek }), ref: { update: async (v) => Object.assign(ek, v), delete: async () => silinen.push(k) } }));
  const db = {
    doc: () => ({ get: async () => ({ data: () => ({ items: [{ id: 'usdtry', value: 35 }] }) }) }),
    collection: () => ({ limit: () => ({ get: async () => ({ size: docs.length, docs }) }) }),
  };
  const messaging = { send: async (m, dry) => { assert.equal(dry, true); denenen.push(m.token); if (m.token === 'sahte') throw Object.assign(new Error('x'), { code: 'messaging/invalid-argument' }); if (m.token === 'gecici') throw new Error('unavailable'); } };
  const r = await f.runAlarms(db, messaging);
  assert.deepEqual([r.sent, r.removed], [0, 1]);
  assert.deepEqual(denenen, ['iyi', 'sahte', 'gecici']);
  assert.deepEqual(silinen, ['sahte']);
  assert.equal(kayit.iyi.jeton_ok, true);
  assert.equal(kayit.gecici.jeton_ok, undefined);
});
