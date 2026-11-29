'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const y = require('../src/yasak');
const guard = require('../src/guard');

const NOW = Date.parse('2026-11-30T10:00:00Z');

test('editör: ilkeler, haber değeri, teyit, hassas konu ve sistem işareti', () => {
  const e = require('../src/editor');
  const p = e.preamble({ formal: true });
  for (const k of ['HABER DEĞERİ ÖLÇÜTLERİ', 'KAYNAK VE TEYİT', 'HASSAS KONULAR', 'İntihar', 'Yayın yasağı', 'BAŞLIK:']) assert.match(p, new RegExp(k));
  assert.ok(p.endsWith(e.SYSTEM_MARK));
});

test('gemini: ön metin systemInstruction olur, şema gönderilir; şema reddedilirse şemasız yeniden denenir', async () => {
  const g = require('../src/gemini');
  const bodies = [];
  let first = true;
  const fetchImpl = async (url, opts) => {
    const b = JSON.parse(opts.body);
    bodies.push(b);
    if (first && b.generationConfig.responseSchema) { first = false; return { ok: false, status: 400, text: async () => 'Invalid JSON payload: responseSchema not supported' }; }
    return { ok: true, json: async () => ({ candidates: [{ content: { parts: [{ text: '{"kararlar":[]}' }] } }] }) };
  };
  const prompt = `${require('../src/editor').preamble()}\nGÖREV: deneme`;
  const r = await g.generate(prompt, { apiKey: 'k', fetchImpl, json: true, schema: { type: 'OBJECT' }, config: { enabled: true, model: 'm1' } });
  assert.equal(r.text, '{"kararlar":[]}');
  assert.match(bodies[0].systemInstruction.parts[0].text, /haber editörü/);
  assert.equal(bodies[0].contents[0].parts[0].text, 'GÖREV: deneme');
  assert.deepEqual(bodies[0].generationConfig.responseSchema, { type: 'OBJECT' });
  assert.equal(bodies[1].generationConfig.responseSchema, undefined);
});

test('X/bildirim kararında ölçüt gerekçeye eklenir', () => {
  const x = require('../src/ai-x').parseXDecisions('{"kararlar":[{"id":"a","ok":true,"olcut":"etki","neden":"zam kararı","x_baslik":"B"}]}');
  assert.equal(x.a.neden, 'etki: zam kararı');
  const n = require('../src/ai-notify').parseDecisions('{"kararlar":[{"id":"a","ok":false,"olcut":"teyit bekle","neden":"tek kaynak"}]}', NOW);
  assert.equal(n.a.neden, 'teyit bekle: tek kaynak');
});

test('yayın yasağı: duyuru tespiti ve olay terimleri', () => {
  assert.equal(y.isBanNotice('Afyonkarahisar\'da 8 kişinin öldüğü saldırıya yayın yasağı'), true);
  assert.equal(y.isBanNotice('RTÜK\'ten yayın yasağına uymayan kanallara ceza yağdı'), false);
  assert.equal(y.isBanNotice('Yayın yasağı kaldırıldı'), false);
  const t = y.extractTerms('TUSAŞ\'ın Kahramankazan tesislerine yönelik terör saldırısına yayın yasağı getirildi');
  assert.ok(t.specific.includes('tusas'));
  assert.ok(t.generic.includes('saldiri'));
  assert.equal(y.matchesBan('Kahramankazan\'daki saldırıda 5 şehit', t), true);
  assert.equal(y.matchesBan('TUSAŞ yeni uçağını tanıttı', t), false, 'özgü kelime tek başına yetmez');
  assert.equal(y.matchesBan('Ankara\'da trafik kazası', t), false);
});

test('yayın yasağı: guard otomatik paylaşımı engeller, duyurunun kendisi engellenmez', () => {
  y.setActive([{ id: 'b', specific: ['afyonkarahi'], generic: ['saldiri'], until: NOW + 86_400_000 }]);
  try {
    const s = { title: 'Afyonkarahisar\'daki silahlı saldırının faili yakalandı', srcs: ['NTV', 'AA'] };
    assert.equal(guard.blockReason(s, NOW), 'yayın yasağı');
    assert.equal(guard.blockReason({ title: 'Afyonkarahisar\'da saldırıya yayın yasağı getirildi', srcs: ['NTV', 'AA'] }, NOW), '');
    assert.equal(y.bannedReason(s, NOW + 2 * 86_400_000), '', 'süresi dolan yasak uygulanmaz');
  } finally { y.setActive([]); }
});

// ── Firestore benzeri sahte veritabanı ──
function fakeDb(docs = {}, colls = {}) {
  const deleted = [];
  const updated = [];
  const mk = (name, d) => ({
    id: d.id, data: () => d, get: (k) => d[k],
    ref: { delete: async () => { deleted.push(`${name}/${d.id}`); colls[name] = colls[name].filter((x) => x !== d); }, update: async (u) => { updated.push({ name, id: d.id, u }); Object.assign(d, u); } },
  });
  const q = (name) => {
    const api = {
      where: () => api, select: () => api, limit: () => api,
      get: async () => { const list = (colls[name] || []).map((d) => mk(name, d)); return { empty: !list.length, size: list.length, docs: list }; },
      add: async (v) => { (colls[name] = colls[name] || []).push({ id: `n${Math.random()}`, ...v }); },
      doc: (id) => ref(`${name}/${id}`),
    };
    return api;
  };
  const ref = (path) => ({
    get: async () => ({ exists: docs[path] !== undefined, data: () => docs[path] }),
    set: async (v, o) => { docs[path] = o && o.merge ? { ...(docs[path] || {}), ...v } : v; },
  });
  return {
    docs, colls, deleted, updated,
    doc: ref,
    collection: q,
    batch: () => { const ops = []; return { delete: (r) => ops.push(r), commit: async () => { for (const r of ops) await r.delete(); } }; },
  };
}

test('yayın yasağı turu: ilgili haber, bildirim, bülten, Telegram silinir; X bağlantısı ve sahibe bildirim', async () => {
  y.setActive([]);
  const db = fakeDb({
    'app_meta/social': { owner_chat_id: '42' },
    'briefings/latest': { items: [{ title: 'Afyonkarahisar\'da silahlı saldırı: 8 ölü' }, { title: 'Merkez Bankası faiz kararı' }] },
  }, {
    articles: [
      { id: 'a1', title: 'Afyonkarahisar\'da 8 kişinin öldüğü saldırıya yayın yasağı' },
      { id: 'a2', title: 'Afyonkarahisar\'da silahlı saldırı: 8 ölü', summary: '' },
      { id: 'a3', title: 'Merkez Bankası faiz kararını açıkladı' },
    ],
    notifications: [{ id: 'n1', title: '🔴 SON DAKİKA', body: 'Afyonkarahisar\'da silahlı saldırı' }, { id: 'n2', title: 'Maç', body: 'Gol' }],
    social_log: [
      { id: 's1', title: 'Afyonkarahisar\'da silahlı saldırı: 8 ölü', tg_chat: '@k', tg_message_id: 77 },
      { id: 's2', title: 'Afyonkarahisar\'da silahlı saldırı: 8 ölü', make: true, tur: 'son_dakika' },
    ],
  });
  const calls = [];
  const fetchImpl = async (url, opts) => {
    const body = JSON.parse(opts.body);
    calls.push({ url, body });
    if (url.includes('buffer') && body.query.includes('account')) return { ok: true, json: async () => ({ data: { account: { organizations: [{ id: 'org' }] } } }) };
    if (url.includes('buffer')) {
      return { ok: true, json: async () => ({ data: { posts: { edges: [{ node: { id: 'p1', status: 'sent', sentAt: new Date(NOW - 3_600_000).toISOString(), text: 'SON DAKİKA | Afyonkarahisar\'da silahlı saldırı', externalLink: 'https://x.com/h/status/1', channelService: 'twitter' } }], pageInfo: { hasNextPage: false } } } }) };
    }
    return { ok: true, json: async () => ({ ok: true }) };
  };
  const r = await y.runYasak(db, { now: NOW, token: 'T', bufferKey: 'B', fetchImpl });
  assert.equal(r.status, 'yeni yasak');
  assert.deepEqual(db.deleted.sort(), ['articles/a2', 'notifications/n1']);
  assert.deepEqual(db.docs['briefings/latest'].items.map((x) => x.title), ['Merkez Bankası faiz kararı']);
  assert.ok(calls.some((c) => c.url.endsWith('/deleteMessage') && c.body.message_id === 77));
  const alert = calls.find((c) => c.url.endsWith('/sendMessage'));
  assert.equal(alert.body.chat_id, '42');
  assert.match(alert.body.text, /YAYIN YASAĞI/);
  assert.match(alert.body.text, /https:\/\/x\.com\/h\/status\/1/);
  assert.match(alert.body.text, /Silinen: 1 haber, 1 bildirim kaydı, 1 bülten maddesi, 1 Telegram/);
  assert.equal(y.getActive().length, 1);
  // Aynı duyuru ikinci turda yeniden uygulanmaz
  const again = await y.runYasak(db, { now: NOW + 60_000, token: 'T', fetchImpl });
  assert.equal(again.status, 'yok');
  y.setActive([]);
});

test('özgü kelime çıkmayan yasakta otomatik silme yapılmaz', async () => {
  y.setActive([]);
  const db = fakeDb({ 'app_meta/social': { owner_chat_id: '42' } }, {
    articles: [{ id: 'a1', title: 'Saldırıya yayın yasağı getirildi' }, { id: 'a2', title: 'Saldırı sonrası açıklama' }],
  });
  const sent = [];
  const r = await y.runYasak(db, { now: NOW, token: 'T', fetchImpl: async (u, o) => { sent.push(JSON.parse(o.body)); return { ok: true, json: async () => ({ ok: true }) }; } });
  assert.equal(r.yeni, 1);
  assert.equal(db.deleted.length, 0);
  assert.match(sent[0].text, /SİLME YAPILMADI/);
  y.setActive([]);
});
