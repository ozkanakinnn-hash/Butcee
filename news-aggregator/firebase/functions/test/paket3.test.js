'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const onay = require('../src/onay');
const ornek = require('../src/ornek');

const NOW = Date.parse('2026-12-02T09:00:00Z');
const story = (id, title, srcs = ['Anadolu Ajansı', 'NTV', 'TRT Haber'], extra = {}) => ({ id, title, srcs, first_ms: NOW - 600_000, last_ms: NOW, seen: [], nums: {}, ...extra });

test('Seviye 2: siyaset, büyük ekonomi kararı, kamu güvenliği, çelişki, düşük doğruluk; rutin haber değil', () => {
  assert.match(onay.seviye2(story('a', 'TBMM\'de yeni yasa teklifi kabul edildi'), { now: NOW }), /siyaset/);
  assert.match(onay.seviye2(story('b', 'Merkez Bankası faiz kararını açıkladı'), { now: NOW }), /büyük ekonomi kararı/);
  assert.match(onay.seviye2(story('c', 'Ankara\'da patlama'), { now: NOW }), /kamu güvenliği/);
  assert.match(onay.seviye2(story('d', 'Kazada ölü sayısı', ['NTV', 'Sabah'], { nums: { olu: [3, 5] } }), { now: NOW }), /rakam çelişkisi/);
  assert.match(onay.seviye2(story('e', 'Ünlü kişi hakkında iddia', ['Fanatik']), { now: NOW }), /doğruluk/);
  assert.equal(onay.seviye2(story('f', 'Yeni otoyol projesi tanıtıldı'), { now: NOW }), '');
  assert.equal(onay.needsApproval(story('b', 'Merkez Bankası faiz kararını açıkladı'), { onay_seviyesi: 'kapali' }, { now: NOW }), '');
  assert.match(onay.needsApproval(story('f', 'Yeni otoyol projesi tanıtıldı'), { onay_seviyesi: 'tumu' }, { now: NOW }), /tüm/);
});

function fakeDb(docs = {}, colls = {}) {
  const ref = (path) => ({
    path,
    get: async () => ({ exists: docs[path] !== undefined, data: () => docs[path], get: (k) => (docs[path] || {})[k] }),
    set: async (v, o) => { docs[path] = o && o.merge ? { ...(docs[path] || {}), ...v } : v; },
  });
  return {
    docs, colls,
    doc: ref,
    collection: (name) => ({
      doc: (id) => ref(`${name}/${id}`),
      add: async (v) => { (colls[name] = colls[name] || []).push(v); },
      where: () => ({ limit: () => ({ get: async () => ({ docs: Object.entries(docs).filter(([k]) => k.startsWith(`${name}/`)).map(([k, v]) => ({ id: k, data: () => v, get: (f) => v[f], ref: ref(k) })) }) }) }),
    }),
    runTransaction: async (fn) => fn({ get: (r) => r.get(), set: (r, v, o) => r.set(v, o) }),
  };
}

test('onay akışı: taslak düğmeli gider; onayda Make\'e bir kez gönderilir, ikinci basış işlenmez; örnek bankasına yazılır', async () => {
  const db = fakeDb({ 'app_meta/social': { owner_chat_id: '42', enabled: true, x_enabled: true, x_webhook: 'https://hook.eu1.make.com/x' } });
  const calls = [];
  const fetchImpl = async (url, opts) => {
    calls.push({ url, body: opts && opts.body ? JSON.parse(opts.body) : null });
    if (url.includes('make.com')) return new Response('Accepted');
    return { ok: true, json: async () => ({ ok: true, result: { message_id: 9 } }) };
  };
  const st = story('s1', 'Merkez Bankası faiz kararını açıkladı');
  const r = await onay.requestApproval(db, { story: st, payload: { metin: 'METİN', tur: 'gundem' }, logEntry: { tur: 'gundem', title: st.title }, reason: 'büyük ekonomi kararı', token: 'T', ownerChatId: '42', fetchImpl, now: NOW });
  assert.equal(r.status, 'onaya gönderildi');
  const tg = calls.find((c) => c.url.endsWith('/sendMessage'));
  assert.equal(tg.body.chat_id, '42');
  assert.deepEqual(tg.body.reply_markup.inline_keyboard[0].map((b) => b.callback_data), ['onay:s1', 'ret:s1']);
  assert.match(tg.body.text, /ONAY BEKLİYOR/);
  assert.equal((await onay.requestApproval(db, { story: st, payload: {}, logEntry: {}, reason: 'x', token: 'T', ownerChatId: '42', fetchImpl, now: NOW })).status, 'zaten var');

  // Yabancı kişi düğmeye basarsa hiçbir şey olmaz
  assert.equal(await onay.handleCallback(db, { id: 'q0', from: { id: 7 }, data: 'onay:s1' }, { token: 'T', fetchImpl, now: NOW }), '');
  const msg = await onay.handleCallback(db, { id: 'q1', from: { id: 42 }, data: 'onay:s1', message: { chat: { id: 42 }, message_id: 9, text: 'taslak' } }, { token: 'T', fetchImpl, now: NOW + 60_000 });
  assert.match(msg, /Onaylandı ve X'e gönderildi/);
  assert.equal(calls.filter((c) => c.url.includes('make.com')).length, 1);
  assert.equal(db.docs['x_onay/s1'].status, 'gönderildi');
  assert.match(await onay.handleCallback(db, { id: 'q2', from: { id: 42 }, data: 'onay:s1' }, { token: 'T', fetchImpl, now: NOW + 70_000 }), /Zaten işlendi/);
  assert.equal(calls.filter((c) => c.url.includes('make.com')).length, 1, 'ikinci basış ikinci gönderi üretmez');
  assert.ok(db.colls.editor_ornek.some((e) => e.karar === 'gönder' && e.kaynak === 'patron'));
  assert.ok(db.colls.social_log.some((e) => e.onay === true));
});

test('onay akışı: ret ve süre dolumu', async () => {
  const db = fakeDb({ 'app_meta/social': { owner_chat_id: '42', enabled: true, x_enabled: true, x_webhook: 'https://hook.eu1.make.com/x' } });
  const fetchImpl = async () => ({ ok: true, json: async () => ({ ok: true, result: { message_id: 1 } }) });
  await onay.requestApproval(db, { story: story('a', 'TBMM kararı'), payload: { metin: 'M' }, logEntry: {}, reason: 'siyaset', token: 'T', ownerChatId: '42', fetchImpl, now: NOW });
  assert.match(await onay.handleCallback(db, { id: 'q', from: { id: 42 }, data: 'ret:a' }, { token: 'T', fetchImpl, now: NOW }), /Reddedildi/);
  assert.equal(db.docs['x_onay/a'].status, 'reddedildi');
  assert.ok(db.colls.editor_ornek.some((e) => e.karar === 'reddet'));
  await onay.requestApproval(db, { story: story('b', 'TBMM kararı 2'), payload: { metin: 'M' }, logEntry: {}, reason: 'siyaset', token: 'T', ownerChatId: '42', fetchImpl, now: NOW });
  assert.match(await onay.handleCallback(db, { id: 'q', from: { id: 42 }, data: 'onay:b' }, { token: 'T', fetchImpl, now: NOW + onay.TTL_MS + 1 }), /Süresi dolmuş/);
  assert.equal(db.docs['x_onay/b'].status, 'süresi doldu');
});

test('örnek bankası: sahibin kararları önce, varsayılanlarla 8\'e tamamlanır; hatalar ayrı bölümde', () => {
  const t = ornek.fewShotText('x', [
    { kanal: 'x', karar: 'reddet', baslik: 'TBMM kararı', neden: 'patron reddetti (siyaset)' },
    { kanal: 'genel', karar: 'hata', baslik: 'Greenwood yıldızlaştı', neden: 'sıradan spor haberi son dakika gitti' },
  ]);
  assert.match(t, /\[reddet \| patron\] "TBMM kararı"/);
  assert.equal((t.match(/^- \[/gm) || []).length, 8);
  assert.match(t, /GEÇMİŞ HATALAR[\s\S]*Greenwood/);
  assert.match(ornek.fewShotText('bildirim', []), /Marmara/);
});

test('panel: /hata deftere yazar, biçim hatasında yardım verir', async () => {
  const db = fakeDb();
  assert.match(await ornek.hataKomut(db, 'Greenwood yıldızlaştı | sıradan spor haberi', NOW), /Hata defterine eklendi/);
  assert.equal(db.colls.editor_ornek[0].karar, 'hata');
  assert.equal(db.colls.editor_ornek[0].baslik, 'Greenwood yıldızlaştı');
  assert.match(await ornek.hataKomut(db, 'kı', NOW), /Biçim/);
});

test('X istemi örnek ve hata bloğunu içerir', () => {
  const { buildXPrompt } = require('../src/ai-x');
  const budget = { limit: 1000, perPost: 3, used: 1, remaining: 999, resetDate: '-', daysLeft: 1, akisReserve: 0, todayLeft: 3, minutesSinceLast: null };
  const p = buildXPrompt([], [], budget, { now: NOW, baglam: ornek.fewShotText('x', []) });
  assert.match(p, /ÖRNEK KARARLAR/);
});
