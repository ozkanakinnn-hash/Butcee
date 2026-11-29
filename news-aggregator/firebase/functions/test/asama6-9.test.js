'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const gr = require('../src/gundem-rapor');
const onay = require('../src/onay');

const NOW = Date.parse('2026-12-02T17:00:00Z'); // 20:00 TSİ
const st = (id, title, srcs, extra = {}) => ({ id, title, url: `https://o/${id}`, srcs, first_ms: NOW - 3_600_000, last_ms: NOW - 600_000, seen: [], nums: {}, ...extra });

test('gündem raporu: Top 10, yükselenler, takip, çelişki, X önerisi; veri yoksa "veri yok"', () => {
  const stories = [
    st('a', 'Meclis yeni yasayı kabul etti', ['Anadolu Ajansı', 'NTV', 'TRT Haber', 'Sabah'], { seen: [NOW - 5 * 60_000, NOW - 10 * 60_000, NOW - 20 * 60_000] }),
    st('b', 'Kazada ölü sayısı açıklandı', ['NTV', 'Sabah'], { nums: { olu: [3, 5] }, pending_dev: ['olum'] }),
    st('c', 'Eski haber', ['NTV', 'Sabah'], { last_ms: NOW - 30 * 3_600_000 }),
  ];
  const r = gr.build(stories, { now: NOW, postedTitles: [] });
  assert.equal(r.toplam, 2);
  assert.equal(r.top[0].s.id, 'a');
  assert.equal(r.rising[0].s.id, 'a');
  assert.equal(r.follow[0].id, 'b');
  assert.equal(r.conflicts[0].id, 'b');
  assert.ok(r.xOneri.some((x) => x.s.id === 'a'));
  const t = gr.text(r, NOW);
  for (const k of ['Günlük gündem raporu', '1) Günün en önemli', '2) En hızlı', '3) Takip', '4) Kaynaklar arasında çelişki', '5) X için']) assert.match(t, new RegExp(k.replace(/[()]/g, '\\$&')));
  assert.match(gr.text(gr.build([], { now: NOW }), NOW), /veri yok/);
  assert.equal(gr.build(stories, { now: NOW, postedTitles: ['Meclis yeni yasayı kabul etti'] }).xOneri.length, 0, 'bugün paylaşılan önerilmez');
});

test('gündem raporu turu: 19:00 sonrası günde bir kez; uygulama seçimi app_config/gundem\'e yazılır', async () => {
  const docs = { 'app_meta/social': { owner_chat_id: '42' }, 'notify_state/news': { stories: [st('a', 'Meclis yeni yasayı kabul etti', ['Anadolu Ajansı', 'NTV', 'TRT Haber'])] } };
  const db = {
    doc: (p) => ({ get: async () => ({ data: () => docs[p] }), set: async (v, o) => { docs[p] = o && o.merge ? { ...(docs[p] || {}), ...v } : v; } }),
    collection: () => ({ where: () => ({ limit: () => ({ get: async () => ({ docs: [] }) }) }) }),
  };
  const sent = [];
  const fetchImpl = async (u, o) => { sent.push(JSON.parse(o.body)); return { ok: true, json: async () => ({ ok: true }) }; };
  assert.equal((await gr.runGundemRapor(db, { now: NOW, token: 'T', fetchImpl })).status, 'gönderildi');
  assert.equal(sent[0].chat_id, '42');
  assert.equal(docs['app_config/gundem'].items[0].id, 'a');
  assert.equal((await gr.runGundemRapor(db, { now: NOW + 60_000, token: 'T', fetchImpl })).status, 'bekle');
  assert.equal((await gr.runGundemRapor(db, { now: Date.parse('2026-12-03T09:00:00Z'), token: 'T', fetchImpl })).status, 'bekle', '12:00 TSİ henüz değil');
});

test('kontrollü otonomi: 2 haftada ≥5 onay ve 0 ret → öneri; muaf gerekçe onaya gitmez, doğruluk muaf tutulamaz', async () => {
  const recs = [...Array(5)].map(() => ({ reason: 'büyük ekonomi kararı', status: 'gönderildi' })).concat([{ reason: 'siyaset', status: 'reddedildi' }, { reason: 'siyaset', status: 'gönderildi' }]);
  assert.deepEqual(onay.otomatikOnerileri(recs, []), [{ neden: 'büyük ekonomi kararı', onay: 5 }]);
  assert.deepEqual(onay.otomatikOnerileri(recs, ['büyük ekonomi kararı']), []);
  const s = st('x', 'Merkez Bankası faiz kararını açıkladı', ['Anadolu Ajansı', 'NTV', 'TRT Haber']);
  assert.match(onay.needsApproval(s, {}, { now: NOW }), /büyük ekonomi/);
  assert.equal(onay.needsApproval(s, { onay_muaf: ['büyük ekonomi kararı'] }, { now: NOW }), '');
  const docs = {};
  const db = { doc: (p) => ({ get: async () => ({ data: () => docs[p] }), set: async (v) => { docs[p] = { ...(docs[p] || {}), ...v }; } }) };
  assert.match(await onay.otomatikKomut(db, 'büyük ekonomi kararı'), /onaysız/);
  assert.deepEqual(docs['app_meta/social'].onay_muaf, ['büyük ekonomi kararı']);
  assert.match(await onay.otomatikKomut(db, 'doğruluk'), /Geçerli seçenekler/);
  assert.match(await onay.otomatikKomut(db, 'büyük ekonomi kararı', { iptal: true }), /yeniden onaya/);
  assert.deepEqual(docs['app_meta/social'].onay_muaf, []);
});

test('haftalık strateji: Gemini önerisi, yoksa kural tabanlı', async () => {
  const pf = require('../src/performans');
  const sum = { n: 8, total: { gosterim: 800 }, byTur: { gundem: { ort: 100, n: 8 } }, byDilim: { ogle: { ort: 150, n: 4 }, aksam: { ort: 50, n: 4 } }, byKategori: { ekonomi: { ort: 120, n: 4 }, spor: { ort: 30, n: 4 } }, byKart: {} };
  const t = await pf.stratejiText(null, sum, { now: NOW, generate: async () => ({ text: '{"oneriler":["Öğle diliminde önemli haberleri öne alın."]}' }) });
  assert.match(t, /Gelecek hafta stratejisi[\s\S]*Öğle diliminde/);
  const f = await pf.stratejiText(null, sum, { now: NOW, generate: async () => ({ text: '' }) });
  assert.match(f, /En iyi saat dilimi Öğle/);
});

test('X dizisi ve akış kategori etiketi', () => {
  const { composeText } = require('../src/akis');
  if (composeText) {
    const { metin } = composeText({ label: 'Akşam Akışı', date: '2 Aralık' }, [{ metin: 'Faiz sabit tutuldu.', kategori: 'Ekonomi' }, { metin: 'Maç ertelendi.', kategori: 'Yok' }]);
    assert.match(metin, /- Ekonomi: Faiz sabit tutuldu\./);
    assert.match(metin, /- Maç ertelendi\./);
  }
});
