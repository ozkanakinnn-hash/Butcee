'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const b = require('../src/make-budget');
const x = require('../src/ai-x');

const T = (iso) => Date.parse(iso);

test('make-budget: dönem, kalan gün, akış payı ve günlük hak', () => {
  const now = T('2026-11-29T07:00:00Z'); // Pazar 10:00 TSİ
  const p = b.period(now, 18);
  assert.equal(p.key, '2026-11-18');
  assert.equal(p.resetDate, '2026-12-18');
  assert.equal(p.daysLeft, 19);
  assert.equal(b.period(T('2026-12-18T07:00:00Z'), 18).key, '2026-12-18', 'sıfırlama günü yeni dönem');
  // 29 Kas Paz .. 17 Ara Per: 19 gün; hafta sonu 29 Kas, 5-6 Ara, 12-13 Ara = 5 gün (×1), hafta içi 14 gün (×4)
  assert.equal(b.akisPostsLeft(now, 18, true), 5 + 14 * 4);
  assert.equal(b.akisPostsLeft(now, 18, true, true), 5 + 14 * 5, 'Gündem Analizi hafta içi +1');
  assert.equal(b.akisPostsLeft(now, 18, false), 0);
  const s = b.budgetSummary({ used: 320, now, config: { send_akis: true } });
  assert.equal(s.remaining, 680);
  assert.equal(s.akisReserve, 75 * 3, 'akış + Gündem Analizi payı');
  assert.equal(s.dailyPosts, Math.floor((680 - 225) / 3 / 19)); // 7
  const tight = b.budgetSummary({ used: 900, now, config: { send_akis: true } });
  assert.equal(tight.dailyPosts, 0, 'kredi akışlara bile yetmiyorsa son dakika/gündem durur');
});

test('ai-x: istem kredi bilgisini içerir, kararlar ayrıştırılır, hata boş karar döner', async () => {
  const budget = { limit: 1000, used: 320, remaining: 680, perPost: 3, resetDate: '2026-12-18', daysLeft: 19, akisReserve: 183, todayLeft: 2 };
  const p = x.buildXPrompt([{ tur: 'son_dakika', story: { id: 'a', title: 'Çaresizlere ilham verdi', srcs: ['X'] } }], ['Önceki'], budget);
  assert.match(p, /Aylık limit: 1000/);
  assert.match(p, /Yenilenme: 2026-12-18 \(19 gün sonra\)/);
  assert.match(p, /hak: 2 gönderi/);
  assert.match(p, /Önceki/);
  assert.deepEqual(x.parseXDecisions('{"kararlar":[{"id":"a","ok":false,"neden":"belirsiz"}]}'), { a: { ok: false, neden: 'belirsiz' } });
  const r = await x.judgeXPicks([{ tur: 'gundem', story: { id: 'a', title: 't' } }], [], budget, { generate: async () => ({ text: '', error: 'HTTP 503' }) });
  assert.deepEqual(r, { decisions: {}, error: 'HTTP 503' });
});
