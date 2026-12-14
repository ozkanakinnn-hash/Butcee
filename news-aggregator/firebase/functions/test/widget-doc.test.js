'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { buildWidget } = require('../src/widget-doc');

test('widget belgesi: 4 başlık, son ve en büyük deprem (24 saat), piyasa, canlı maç', () => {
  const NOW = Date.parse('2026-12-08T15:00:00Z');
  const d = buildWidget({
    briefing: { slot: 'pm', items: [1, 2, 3, 4, 5].map((i) => ({ id: `a${i}`, title: `Yayıncı başlığı ${i}`, source: 'AA', source_count: 3 })) },
    // 1.1.1: başlıklar doğrulanmış olaylardan, yapay zekâ başlığıyla
    verified: [1, 2, 3, 4, 5].map((i) => ({ id: `v${i}`, ai_title: `AI başlığı ${i}`, source_name: 'AA', brief: { n: 3 } })),
    quakes: { items: [
      { mag: 3.1, place: 'Simav', time_ms: NOW - 10 * 60_000, depth: 6.2 },
      { mag: 4.6, place: 'Sındırgı', time_ms: NOW - 3 * 3_600_000, depth: 10 },
      { mag: 5.5, place: 'Eski', time_ms: NOW - 30 * 3_600_000 },
    ] },
    market: { items: [{ id: 'usdtry', value: 42.18, change_pct: 0.2 }, { id: 'gold_oz', value: 4100 }, { id: 'gram_gold', value: 5600, change_pct: -0.4 }] },
    live: [{ home: { short: 'BJK' }, away: { short: 'SAM' }, goals: { home: 2, away: 0 }, status: { elapsed: 67 } }],
  }, NOW);
  assert.equal(d.headlines.length, 4);
  assert.equal(d.headlines[0].t, 'AI başlığı 1', 'yayıncı başlığı kullanılmaz');
  assert.equal(d.headlines[0].n, 3);
  assert.deepEqual(d.quake, { m: 3.1, p: 'Simav', at: NOW - 10 * 60_000, d: 6 });
  assert.equal(d.strongest.p, 'Sındırgı', '24 saatten eskisi sayılmaz');
  assert.equal(d.quakes24, 2);
  assert.deepEqual(Object.keys(d.market).sort(), ['gram_gold', 'usdtry']);
  assert.deepEqual(d.live[0], { h: 'BJK', a: 'SAM', gh: 2, ga: 0, min: 67 });
  assert.ok(JSON.stringify(d).length < 3000);
});
