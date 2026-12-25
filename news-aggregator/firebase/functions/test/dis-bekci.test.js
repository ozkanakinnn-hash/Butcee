'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const { degerlendir, denetle } = require('../scripts/dis-bekci');

const now = Date.parse('2026-12-26T09:00:00Z');
const dk = (n) => now - n * 60_000;
const { privateKey } = crypto.generateKeyPairSync('rsa', { modulusLength: 2048, privateKeyEncoding: { type: 'pkcs8', format: 'pem' }, publicKeyEncoding: { type: 'spki', format: 'pem' } });
const sa = { project_id: 'p', client_email: 'a@b', private_key: privateKey };

/** Sahte ağ: { haber, bekci, site, kimlik } */
function ag({ haber = dk(5), bekci = dk(10), site = 200, kimlik = 200, db = 200 } = {}) {
  const giden = [];
  const f = async (u, o = {}) => {
    const j = (x, status = 200) => new Response(JSON.stringify(x), { status });
    if (u.includes('oauth2')) return kimlik === 200 ? j({ access_token: 'jt' }) : j({}, kimlik);
    if (u.includes(':runQuery')) return db === 200 ? j([{ document: { fields: { published_at: { timestampValue: new Date(haber).toISOString() } } } }]) : j({}, db);
    if (u.includes('notify_state/saglik')) return o.headers.authorization ? j({ fields: { checked_at: { integerValue: String(bekci) } } }) : j({}, 403);
    if (u.includes('app_meta/social')) return o.headers.authorization ? j({ fields: { owner_chat_id: { stringValue: '42' } } }) : j({}, 403);
    if (u.includes('api.telegram.org')) { giden.push(JSON.parse(o.body)); return j({ ok: true }); }
    if (site === 0) throw new Error('bağlantı yok');
    return new Response('', { status: site });
  };
  return { f, giden };
}
const kos = async (o) => { const a = ag(o); const r = await denetle({ sa, tg: 'x', now, fetchImpl: a.f, log: () => {} }); return { ...r, giden: a.giden }; };

test('dış bekçi: her şey yolundaysa sessiz', async () => {
  const r = await kos({});
  assert.deepEqual(r.sorunlar, []);
  assert.equal(r.giden.length, 0);
});

test('dış bekçi: haber, iç bekçi ve site ayrı ayrı yakalanır, tek mesajda gider', async () => {
  const r = await kos({ haber: dk(120), bekci: dk(200), site: 0 });
  assert.equal(r.sorunlar.length, 3);
  assert.equal(r.giden.length, 1);
  assert.equal(r.giden[0].chat_id, '42');
  assert.match(r.giden[0].text, /120 dakikadır yeni haber[\s\S]*200 dakikadır çalışmıyor[\s\S]*Web sitesi/);
});

test('dış bekçi: kimlik ya da veritabanı bozulunca "sorun yok" demez', async () => {
  assert.match((await kos({ kimlik: 401 })).sorunlar.join(), /iç bekçi kaydı okunamıyor/);
  assert.match((await kos({ db: 503 })).sorunlar.join(), /veritabanı okunamıyor/);
});

test('dış bekçi: sınırlar', () => {
  const iyi = { sonHaberMs: dk(90), icBekciMs: dk(90), siteKod: 200 };
  assert.deepEqual(degerlendir(iyi, now), []);
  assert.equal(degerlendir({ ...iyi, sonHaberMs: dk(91) }, now).length, 1);
  assert.equal(degerlendir({ ...iyi, sonHaberMs: 0 }, now).length, 1);
});
