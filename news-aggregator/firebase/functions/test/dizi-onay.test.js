'use strict';

// Günlük X dizisi onayı: düğme → Buffer dizisi (Make yedeği yok), 3 saat süre, yalnız sahip, tek sefer, /dizi_son.
const test = require('node:test');
const assert = require('node:assert/strict');
const onay = require('../src/onay');
const dizi = require('../src/dizi-onay');

function fakeDb(docs) {
  const doc = (path) => ({
    path,
    get: async () => ({ exists: docs[path] !== undefined, data: () => docs[path] }),
    set: async (v, opt) => { docs[path] = opt && opt.merge ? { ...(docs[path] || {}), ...v } : v; },
  });
  let n = 0;
  return {
    docs,
    doc,
    collection: (name) => ({ doc: (id) => doc(`${name}/${id}`), add: async (v) => { n += 1; docs[`${name}/auto${n}`] = v; } }),
    runTransaction: async (fn) => fn({ get: (ref) => ref.get(), set: (ref, v, opt) => { ref.set(v, opt); } }),
  };
}
function fakeTelegram() {
  const calls = [];
  const fetchImpl = async (url, opt) => {
    calls.push({ method: url.split('/').pop(), body: JSON.parse(opt.body) });
    return { ok: true, status: 200, json: async () => ({ ok: true, result: { message_id: 7 } }) };
  };
  return { calls, fetchImpl };
}

const NOW = Date.parse('2026-12-06T17:00:00Z');
const TWEETS = ['1/4 Kanca #ekonomi', '2/4 Bilgi', '3/4 Bilgi', '4/4 Sizce? Yorumlarda buluşalım.'];

async function hazirla(extra = {}) {
  const db = fakeDb({ 'app_meta/social': { owner_chat_id: '42', ...extra } });
  const tg = fakeTelegram();
  const r = await dizi.requestThreadApproval(db, { tweets: TWEETS, png: Buffer.alloc(10), title: 'Konu', token: 'T', chatId: '42', fetchImpl: tg.fetchImpl, now: NOW, upload: async () => 'https://img.test/a.png' });
  return { db, tg, id: r.id };
}
const cq = (data, from = '42') => ({ id: 'cb', data, from: { id: from }, message: { chat: { id: 42 }, message_id: 7, text: 'Bu diziyi X\'te paylaşayım mı?' } });

test('onay → dizinin tamamı görselle Buffer\'a, tek sefer; kayıt "gönderildi"', async () => {
  const { db, tg, id } = await hazirla();
  const posts = [];
  const post = async (payload) => { posts.push(payload); return { id: 'buf1' }; };
  const msg = await onay.handleCallback(db, cq(`dizi_ok:${id}`), { token: 'T', fetchImpl: tg.fetchImpl, now: NOW + 60_000, post });
  assert.match(msg, /paylaşıldı \(4 gönderi\)/);
  assert.equal(posts.length, 1);
  assert.deepEqual(posts[0].dizi, TWEETS);
  assert.equal(posts[0].gorsel_kart, 'https://img.test/a.png');
  assert.equal(db.docs[`x_onay/${id}`].status, 'gönderildi');
  const log = Object.entries(db.docs).find(([k]) => k.startsWith('social_log/'))[1];
  assert.equal(log.tur, 'dizi');
  assert.equal(log.via, 'buffer');
  // İkinci basış: yeniden gönderilmez
  const again = await onay.handleCallback(db, cq(`dizi_ok:${id}`), { token: 'T', fetchImpl: tg.fetchImpl, now: NOW + 120_000, post });
  assert.match(again, /Zaten işlendi/);
  assert.equal(posts.length, 1);
  assert.ok(tg.calls.some((c) => c.method === 'editMessageText' && /paylaşıldı/.test(c.body.text)));
});

test('reddet → paylaşılmaz; 3 saat sonra süresi dolar; başkası basamaz', async () => {
  const post = async () => { throw new Error('çağrılmamalı'); };
  const a = await hazirla();
  assert.match(await onay.handleCallback(a.db, cq(`dizi_no:${a.id}`), { token: 'T', fetchImpl: a.tg.fetchImpl, now: NOW + 1000, post }), /paylaşılmadı/);
  assert.equal(a.db.docs[`x_onay/${a.id}`].status, 'reddedildi');

  const b = await hazirla();
  assert.match(await onay.handleCallback(b.db, cq(`dizi_ok:${b.id}`), { token: 'T', fetchImpl: b.tg.fetchImpl, now: NOW + 3 * 3_600_000 + 1, post }), /Süresi dolmuş \(3 saat\)/);

  const c = await hazirla();
  assert.equal(await onay.handleCallback(c.db, cq(`dizi_ok:${c.id}`, '999'), { token: 'T', fetchImpl: c.tg.fetchImpl, now: NOW + 1000, post }), '');
  assert.equal(c.db.docs[`x_onay/${c.id}`].status, 'bekliyor');
});

test('Buffer hatası → Make yedeğine GİTMEZ, hata yazılır', async () => {
  const { db, tg, id } = await hazirla({ webhook_url: 'https://hook.make.test/x' });
  const msg = await onay.handleCallback(db, cq(`dizi_ok:${id}`), { token: 'T', fetchImpl: tg.fetchImpl, now: NOW + 1000, post: async () => { throw new Error('Buffer 500: hata'); } });
  assert.match(msg, /paylaşılamadı: Buffer 500/);
  assert.equal(db.docs[`x_onay/${id}`].status, 'hata');
  assert.ok(!tg.calls.some((c) => /make/.test(JSON.stringify(c))), 'Make çağrılmadı');
});

test('/dizi_son: son taslak kayıtlı görselle yeniden onaya sunulur; taslak yoksa açıklama', async () => {
  const db = fakeDb({ 'notify_state/flood': { preview: TWEETS, konu: 'Konu', gorsel_url: 'https://img.test/son.png' } });
  const tg = fakeTelegram();
  assert.equal(await dizi.resendLast(db, { token: 'T', chatId: '42', fetchImpl: tg.fetchImpl, now: NOW }), '');
  const rec = Object.entries(db.docs).find(([k]) => k.startsWith('x_onay/'))[1];
  assert.deepEqual(rec.payload.dizi, TWEETS);
  assert.equal(rec.payload.gorsel_kart, 'https://img.test/son.png');
  assert.match(tg.calls[0].body.text, /4 gönderi/);
  assert.match(await dizi.resendLast(fakeDb({}), { token: 'T', chatId: '42', fetchImpl: tg.fetchImpl, now: NOW }), /Kayıtlı dizi taslağı yok/);
});
