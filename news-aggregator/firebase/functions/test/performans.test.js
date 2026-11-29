'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const pf = require('../src/performans');

const MON = Date.parse('2026-11-30T09:30:00Z'); // Pazartesi 12:30 TSİ

const post = (id, iso, text, imp, clicks = 0, extra = {}) => ({
  id, status: 'sent', sentAt: iso, text, channelService: 'twitter', assets: [],
  metrics: [{ type: 'impressions', value: imp }, { type: 'clicks', value: clicks }, { type: 'reactions', value: 0 }, { type: 'reposts', value: 0 }, { type: 'comments', value: 0 }],
  ...extra,
});

test('geçen hafta aralığı (TSİ Pazartesi–Pazar)', () => {
  const w = pf.lastWeek(MON);
  assert.equal(w.key, '2026-11-23');
  assert.equal(new Date(w.start).toISOString(), '2026-11-22T21:00:00.000Z');
  assert.equal(new Date(w.end).toISOString(), '2026-11-29T21:00:00.000Z');
  // Pazar gecesi 23:30 TSİ'de de aynı "bu pazartesi" hesaplanmaz: bir önceki hafta
  assert.equal(pf.lastWeek(Date.parse('2026-11-29T20:30:00Z')).key, '2026-11-16');
});

test('rapor zamanı: pazartesi 12:00 sonrası, haftada bir; deneme bayrağı her zaman', () => {
  assert.equal(pf.performansDue({ now: MON }), true);
  assert.equal(pf.performansDue({ now: MON, state: { last_week: '2026-11-23' } }), false);
  assert.equal(pf.performansDue({ now: Date.parse('2026-11-30T07:00:00Z') }), false); // 10:00 TSİ
  assert.equal(pf.performansDue({ now: Date.parse('2026-12-01T09:30:00Z') }), false); // salı
  assert.equal(pf.performansDue({ now: MON, config: { performans_enabled: false } }), false);
  assert.equal(pf.performansDue({ now: Date.parse('2026-12-01T09:30:00Z'), config: { performans_test: true } }), true);
});

test('saat dilimi TSİ', () => {
  assert.equal(pf.dilim(Date.parse('2026-11-24T05:00:00Z')), 'sabah'); // 08
  assert.equal(pf.dilim(Date.parse('2026-11-24T10:00:00Z')), 'ogle'); // 13
  assert.equal(pf.dilim(Date.parse('2026-11-24T14:00:00Z')), 'aksam'); // 17
  assert.equal(pf.dilim(Date.parse('2026-11-24T20:00:00Z')), 'gece'); // 23
});

test('tür eşleştirme: bağlantı, yakın zaman, metin', () => {
  const at = Date.parse('2026-11-24T10:00:00Z');
  const logs = [
    { at, tur: 'gundem', url: 'https://aa.com.tr/x', cat: 'ekonomi', title: 'Faiz kararı' },
    { at: at + 60_000, tur: 'akis', url: 'https://app', cat: '', title: 'Akış' },
  ];
  assert.deepEqual(pf.classify({ sentAt: '2026-11-24T10:00:20Z', text: 'Faiz\nhttps://aa.com.tr/x' }, logs), { tur: 'gundem', kategori: 'ekonomi', baslik: 'Faiz kararı' });
  assert.equal(pf.classify({ sentAt: '2026-11-24T10:01:05Z', text: 'kısaltılmış https://buff.ly/1' }, logs).tur, 'akis');
  assert.equal(pf.classify({ sentAt: '2026-11-25T10:00:00Z', text: 'SON DAKİKA | Deprem' }, logs).tur, 'son_dakika');
});

test('özet, öğrenme ve metin', () => {
  const base = Date.parse('2026-11-24T05:00:00Z');
  const posts = [];
  const logs = [];
  for (let i = 0; i < 8; i++) {
    const at = base + i * 3_600_000;
    const url = `https://h/${i}`;
    posts.push(post(`p${i}`, new Date(at).toISOString(), `Başlık ${i}\n${url}`, i < 4 ? 300 : 50, i, i === 0 ? { assets: [{ __typename: 'ImageAsset' }] } : {}));
    logs.push({ at, tur: i < 4 ? 'gundem' : 'son_dakika', url, cat: i < 4 ? 'ekonomi' : 'spor', title: `Başlık ${i}` });
  }
  const sum = pf.summarize(posts, logs);
  assert.equal(sum.n, 8);
  assert.equal(sum.total.gosterim, 1400);
  assert.equal(sum.byKart['kartlı'].n, 1);
  assert.equal(sum.top[0].gosterim, 300);
  assert.equal(sum.bottom.length, 3);
  const o = pf.learning(sum, '2026-11-23');
  assert.equal(o.en_iyi_kategori.ad, 'ekonomi');
  assert.equal(o.en_iyi_tur.ad, 'gundem');
  const hint = pf.learningHint(o);
  assert.match(hint, /ekonomi/);
  assert.match(hint, /İPUCU/);
  const text = pf.performansText(sum, pf.lastWeek(MON));
  assert.match(text, /Haftalık X performansı/);
  assert.match(text, /Gösterim: 1\.400/);
  assert.match(text, /Kategoriye göre/);
  assert.doesNotMatch(text, /undefined|NaN/);
  // az veri → öğrenme yok
  assert.equal(pf.learning(pf.summarize(posts.slice(0, 3), logs), 'x'), null);
  assert.match(pf.performansText(pf.summarize([], []), pf.lastWeek(MON)), /bulunamadı/);
});

test('Buffer API: filtreli sorgu reddedilirse filtresiz okur, aralık dışını ve diğer kanalları eler', async () => {
  const w = pf.lastWeek(MON);
  const calls = [];
  const fetchImpl = async (url, opts) => {
    const body = JSON.parse(opts.body);
    calls.push(body);
    assert.equal(opts.headers.Authorization, 'Bearer K');
    if (body.variables.input.filter) return { ok: true, json: async () => ({ errors: [{ message: 'Unknown field' }] }) };
    return { ok: true, json: async () => ({ data: { posts: {
      edges: [
        { node: post('a', '2026-11-25T10:00:00Z', 'x', 10) },
        { node: post('b', '2026-11-20T10:00:00Z', 'eski', 10) },
        { node: post('c', '2026-11-25T11:00:00Z', 'li', 10, 0, { channelService: 'linkedin' }) },
        { node: { ...post('d', '2026-11-25T12:00:00Z', 'taslak', 0), status: 'draft' } },
      ],
      pageInfo: { hasNextPage: false, endCursor: null },
    } } }) };
  };
  const r = await pf.fetchPosts({ key: 'K', orgId: 'org1', start: w.start, end: w.end, fetchImpl });
  assert.deepEqual(r.posts.map((p) => p.id), ['a']);
  assert.equal(calls.length, 2);
  assert.equal(calls[0].variables.input.organizationId, 'org1');
});

test('Buffer API hatası anlaşılır mesajla döner', async () => {
  const fetchImpl = async () => ({ ok: false, status: 401, json: async () => ({}) });
  await assert.rejects(pf.fetchPosts({ key: 'K', orgId: 'o', start: 0, end: 1, fetchImpl }), /Buffer API: HTTP 401/);
});

test('X istemine öğrenme ipucu yalnızca verilirse eklenir', () => {
  const { buildXPrompt } = require('../src/ai-x');
  const budget = { limit: 1000, perPost: 3, used: 1, remaining: 999, resetDate: '2026-12-18', daysLeft: 10, akisReserve: 0, todayLeft: 5, minutesSinceLast: null };
  assert.doesNotMatch(buildXPrompt([], [], budget, { now: MON }), /GEÇEN HAFTA ÖLÇÜM/);
  assert.match(buildXPrompt([], [], budget, { now: MON, hint: 'GEÇEN HAFTA ÖLÇÜM (x)' }), /GEÇEN HAFTA ÖLÇÜM/);
});
