'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const puan = require('../src/puan');
const panel = require('../src/panel');

const NOW = Date.parse('2026-11-30T10:00:00Z');
const story = (id, title, srcs, extra = {}) => ({ id, title, srcs, first_ms: NOW - 30 * 60_000, last_ms: NOW - 5 * 60_000, seen: [], nums: {}, ...extra });

test('önem puanı bantları: kritik ≥90, çok önemli 75–89, normal 50–74, düşük 25–49, yayınlanmaz <25', () => {
  const crit = puan.onemPuani(story('a', 'İzmir\'de 6,1 büyüklüğünde deprem: 3 kişi hayatını kaybetti', ['Anadolu Ajansı', 'NTV']), { now: NOW });
  assert.ok(crit.puan >= 90 && crit.puan <= 100, String(crit.puan));
  assert.equal(crit.bant, 'kritik');
  const imp = puan.onemPuani(story('b', 'Yeni otoyol projesi tanıtıldı', ['NTV', 'Habertürk', 'Sabah']), { now: NOW });
  assert.ok(imp.puan >= 75 && imp.puan <= 89, String(imp.puan));
  const norm = puan.onemPuani(story('c', 'Şehirde yeni park açıldı', ['NTV', 'Sabah']), { now: NOW });
  assert.ok(norm.puan >= 50 && norm.puan <= 74, String(norm.puan));
  const low = puan.onemPuani(story('d', 'Şehirde yeni park açıldı', ['NTV']), { now: NOW });
  assert.ok(low.puan >= 25 && low.puan <= 49, String(low.puan));
  const bait = puan.onemPuani(story('e', 'Bunu gören şok oldu! İşte o anlar', ['NTV']), { now: NOW });
  assert.ok(bait.puan < 25, String(bait.puan));
  assert.equal(puan.onemBandi(80), 'çok önemli');
});

test('doğruluk puanı önemden ayrı: çok site ≠ doğru, çelişki ve tek düşük güvenli kaynak düşürür', () => {
  const ajans = puan.dogrulukPuani(story('a', 'Merkez Bankası faizi sabit tuttu', ['Anadolu Ajansı', 'NTV', 'Habertürk']), { now: NOW });
  assert.ok(ajans.puan >= 70, String(ajans.puan));
  // Çok sayıda düşük güvenli site: bağımsız güvenilir teyit sayılmaz
  const kopya = puan.dogrulukPuani(story('b', 'Ünlü oyuncu hakkında iddia', ['Fanatik', 'Webtekno', 'Donanımhaber', 'Oyungezer']), { now: NOW });
  assert.ok(kopya.puan < ajans.puan - 30, `${kopya.puan}`);
  const celiski = puan.dogrulukPuani(story('c', 'Kazada ölü sayısı', ['NTV', 'Sabah'], { nums: { olu: [3, 5] } }), { now: NOW });
  const temiz = puan.dogrulukPuani(story('c2', 'Kazada ölü sayısı', ['NTV', 'Sabah']), { now: NOW });
  assert.ok(celiski.puan <= temiz.puan - 20);
  assert.ok(celiski.notlar.includes('rakam çelişkisi'));
  const tek = puan.dogrulukPuani(story('d', 'Bir iddia', ['Fanatik']), { now: NOW });
  assert.ok(tek.puan <= 30);
});

test('puanla hikâyeye yazar; enOnemliler sıralar ve eskiyi atar', () => {
  const s = story('a', 'Meclis yeni yasayı kabul etti', ['NTV', 'Habertürk', 'Sabah']);
  puan.puanla(s, { now: NOW });
  assert.equal(typeof s.onem, 'number');
  assert.equal(typeof s.dogruluk, 'number');
  const list = [
    story('x', 'Şehirde yeni park açıldı', ['NTV', 'Sabah']),
    story('y', 'Meclis yeni yasayı kabul etti', ['NTV', 'Habertürk', 'Sabah']),
    story('z', 'Eski olay', ['NTV', 'Sabah', 'AA'], { last_ms: NOW - 20 * 3_600_000, first_ms: NOW - 21 * 3_600_000 }),
  ];
  assert.deepEqual(puan.enOnemliler(list, { now: NOW }).map((e) => e.s.id), ['y', 'x']);
});

test('gol: aynı turda iki gol kendi ara skoruyla yazılır', () => {
  const fb = require('../src/football');
  const m = (h, a) => ({ status: { short: '2H' }, goals: { home: h, away: a }, home: { id: 'e', name: 'Eyüpspor' }, away: { id: 'b', name: 'Başakşehir' }, goal_events: [], red_cards: [], yellow_cards: [] });
  const ev = fb.diffMatch(m(1, 3), m(1, 5)).filter((e) => e.type === 'goal');
  assert.deepEqual(ev.map((e) => e.score), [{ home: 1, away: 4 }, { home: 1, away: 5 }]);
  const titles = ev.map((e) => fb.buildMatchMessage(e, m(1, 5), new Date(NOW)).notification.title);
  assert.deepEqual(titles, ['⚽ GOL! Eyüpspor 1-4 Başakşehir', '⚽ GOL! Eyüpspor 1-5 Başakşehir']);
});

// ── Telegram paneli ──
function fakeDb(docs, colls = {}) {
  const added = [];
  const ref = (path) => ({
    get: async () => ({ exists: docs[path] !== undefined, data: () => docs[path], get: (k) => (docs[path] || {})[k] }),
    set: async (v, opt) => { docs[path] = opt && opt.merge ? { ...(docs[path] || {}), ...v } : v; },
    path,
  });
  return {
    docs, added,
    doc: ref,
    runTransaction: async (fn) => fn({ get: (r) => r.get(), set: (r, v, o) => r.set(v, o) }),
    collection: (name) => ({
      add: async (v) => added.push({ name, ...v }),
      get: async () => ({ docs: (colls[name] || []).map((d) => ({ id: d.id, data: () => d, get: (k) => d[k] })) }),
      where: () => ({ limit: () => ({ get: async () => { const l = (colls[name] || []).map((d) => ({ id: d.id, data: () => d, get: (k) => d[k] })); return { empty: !l.length, size: l.length, docs: l }; } }) }),
    }),
  };
}
const upd = (id, text, chat = { id: 42, type: 'private' }) => ({ update_id: id, message: { text, chat } });

test('panel: komut ayrıştırma ve gizli başlık', () => {
  assert.deepEqual(panel.parseCommand('/gundem@HaberBot'), { cmd: 'gundem', arg: '' });
  assert.deepEqual(panel.parseCommand('/x_kapat şimdi'), { cmd: 'x_kapat', arg: 'şimdi' });
  assert.equal(panel.parseCommand('merhaba'), null);
  assert.match(panel.secretFor('123:abc'), /^[0-9a-f]{48}$/);
  assert.notEqual(panel.secretFor('123:abc'), panel.secretFor('123:abd'));
});

test('panel: yalnızca sahip; tekrar eden güncelleme bir kez; ayar komutları ve kayıt', async () => {
  const db = fakeDb({ 'app_meta/social': { owner_chat_id: '42', x_enabled: true } });
  assert.equal((await panel.handleUpdate(db, upd(1, '/x_kapat', { id: 7, type: 'private' }), { now: NOW })).ignored, 'yetkisiz sohbet');
  assert.equal((await panel.handleUpdate(db, upd(2, '/x_kapat', { id: 42, type: 'group' }), { now: NOW })).ignored, 'yetkisiz sohbet');
  assert.equal(db.docs['app_meta/social'].x_enabled, true);

  const r = await panel.handleUpdate(db, upd(3, '/x_kapat'), { now: NOW });
  assert.match(r.reply, /KAPATILDI/);
  assert.equal(r.chatId, '42');
  assert.equal(db.docs['app_meta/social'].x_enabled, false);
  assert.equal((await panel.handleUpdate(db, upd(3, '/x_ac'), { now: NOW })).ignored, 'tekrar');
  assert.equal(db.docs['app_meta/social'].x_enabled, false);

  await panel.handleUpdate(db, upd(4, '/rapor'), { now: NOW });
  assert.equal(db.docs['app_meta/social'].rapor_simdi, true);
  await panel.handleUpdate(db, upd(5, '/performans'), { now: NOW });
  assert.equal(db.docs['app_meta/social'].performans_test, true);
  assert.match((await panel.handleUpdate(db, upd(6, 'selam'), { now: NOW })).reply, /\/gundem/);
  assert.ok(db.added.filter((a) => a.name === 'admin_log').length >= 4);
});

test('panel: /gundem puanlı liste, /kaynaklar ve /kuyruk', async () => {
  const db = fakeDb({
    'app_meta/social': { owner_chat_id: '42' },
    'notify_state/news': { stories: [story('y', 'Meclis yeni yasayı kabul etti', ['NTV', 'Habertürk', 'Sabah'])] },
  }, {
    sources: [{ id: 's1', source_name: 'Bozuk Site', last_error: 'HTTP 404', error_streak: 3, last_fetched_at: { toMillis: () => Date.now() } }, { id: 's2', source_name: 'İyi Site', last_fetched_at: { toMillis: () => Date.now() } }],
    verify_queue: [{ id: 'v', title: 'Tek kaynaklı iddia', source: 'X', reason: 'doğrulama bekliyor' }],
  });
  const g = await panel.handleUpdate(db, upd(10, '/gundem'), { now: NOW });
  assert.match(g.reply, /1\. \[\d+ \/ \d+\] Meclis yeni yasayı kabul etti — 3 kaynak/);
  const k = await panel.handleUpdate(db, upd(11, '/kaynaklar'), { now: NOW });
  assert.match(k.reply, /2 aktif, 1 hatalı/);
  assert.match(k.reply, /Bozuk Site: HTTP 404 \(3 kez\)/);
  const q = await panel.handleUpdate(db, upd(12, '/kuyruk'), { now: NOW });
  assert.match(q.reply, /Tek kaynaklı iddia/);
});

test('panel: HTTP isteği gizli başlık olmadan reddedilir, doğruysa cevap gönderilir', async () => {
  const db = fakeDb({ 'app_meta/social': { owner_chat_id: '42' } });
  const res = () => { const r = { code: 0, status(c) { r.code = c; return r; }, send() { return r; } }; return r; };
  const sent = [];
  const fetchImpl = async (url, opts) => { sent.push(JSON.parse(opts.body)); return { ok: true, json: async () => ({ ok: true }) }; };
  const bad = res();
  await panel.handleRequest(db, { method: 'POST', get: () => 'yanlis', body: upd(1, '/yardim') }, bad, { token: 'T', fetchImpl });
  assert.equal(bad.code, 403);
  const ok = res();
  await panel.handleRequest(db, { method: 'POST', get: () => panel.secretFor('T'), body: upd(2, '/yardim') }, ok, { token: 'T', fetchImpl });
  assert.equal(ok.code, 200);
  assert.equal(sent.length, 1);
  assert.equal(sent[0].chat_id, '42');
  assert.match(sent[0].text, /yönetim paneli/);
});

test('panel kurulumu: setWebhook gizli başlıkla, komut listesi, bayrak sıfırlanır', async () => {
  const db = fakeDb({ 'app_meta/social': { panel_kur: true } });
  const calls = [];
  const fetchImpl = async (url, opts) => { calls.push({ url, body: JSON.parse(opts.body) }); return { ok: true, json: async () => ({ ok: true }) }; };
  const r = await panel.setupPanel(db, { token: 'T', projectId: 'haber-68a3c', fetchImpl });
  assert.equal(r.status, 'kuruldu');
  assert.match(calls[0].url, /setWebhook$/);
  assert.equal(calls[0].body.url, 'https://europe-west1-haber-68a3c.cloudfunctions.net/telegramWebhook');
  assert.equal(calls[0].body.secret_token, panel.secretFor('T'));
  assert.deepEqual(calls[0].body.allowed_updates, ['message', 'callback_query']);
  assert.match(calls[1].url, /setMyCommands$/);
  assert.equal(db.docs['app_meta/social'].panel_kur, false);
  assert.equal((await panel.setupPanel(db, { token: 'T', fetchImpl })).status, 'bekle');
});
