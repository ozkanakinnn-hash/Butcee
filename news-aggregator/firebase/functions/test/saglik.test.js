'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const h = require('../src/saglik');

const NOW = Date.parse('2026-12-19T12:00:00Z'); // 15:00 TSİ
const ok = { lastArticleMs: NOW - 10 * 60_000, lastVerifiedMs: NOW - 3_600_000, bulletinDue: false, bulletinExists: true,
  quakeCheckedMs: NOW - 60_000, marketMs: NOW - 30 * 60_000, bufferStatus: 'ok (2026-12-19 11:58 UTC)', aiCalls: 40, aiErrors: 2 };

test('sağlık: her şey yolundaysa sorun yok', () => {
  assert.deepEqual(h.checkHealth(ok, NOW), []);
});

test('sağlık: durmuş çekim, eksik bülten, durmuş editör, deprem, piyasa, X ve yapay zekâ yakalanır', () => {
  const bad = { ...ok, lastArticleMs: NOW - 3 * 3_600_000, bulletinDue: true, bulletinExists: false, bulletinId: '2026-12-19-noon',
    lastVerifiedMs: NOW - 8 * 3_600_000, quakeCheckedMs: NOW - 30 * 60_000, marketMs: NOW - 5 * 3_600_000,
    bufferStatus: 'hata → Make yedeği: Buffer 500', aiCalls: 20, aiErrors: 15 };
  assert.deepEqual(h.checkHealth(bad, NOW).map((p) => p.key), ['haber', 'bulten', 'dogrulama', 'deprem', 'piyasa', 'x', 'yz']);
  const night = Date.parse('2026-12-19T23:30:00Z'); // 02:30 TSİ: editör gece sessiz olabilir
  assert.ok(!h.checkHealth({ ...ok, lastArticleMs: night, quakeCheckedMs: night, marketMs: night, lastVerifiedMs: night - 8 * 3_600_000 }, night).some((p) => p.key === 'dogrulama'));
});

test('sağlık: aynı sorun 6 saatte bir hatırlatılır, düzelince bildirilir', () => {
  const p = [{ key: 'haber', text: 'Haber çekimi durmuş' }];
  const a = h.planAlerts({}, p, NOW);
  assert.match(a.text, /⚠️ Haber çekimi durmuş/);
  const b = h.planAlerts(a.next, p, NOW + 30 * 60_000);
  assert.equal(b.text, '', 'yarım saat sonra tekrar yok');
  const c = h.planAlerts(b.next, p, NOW + 6 * 3_600_000 + 1);
  assert.match(c.text, /Haber çekimi/);
  const d = h.planAlerts(c.next, [], NOW + 7 * 3_600_000);
  assert.match(d.text, /✅ Düzeldi: Haber çekimi durmuş/);
  assert.deepEqual(d.next, {});
});
