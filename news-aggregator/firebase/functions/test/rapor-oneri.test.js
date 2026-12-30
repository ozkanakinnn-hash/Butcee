'use strict';
const test = require('node:test');
const assert = require('node:assert');

test('konu süzgeci: başlık eşleşmiyorsa özette tek terim yetmez, iki farklı terim gerekir', () => {
  const { matchesTopic } = require('../src/topic-filter');
  assert.equal(matchesTopic('elektrikli-araclar', 'Android 18\'e kuantum sonrası şifreleme gelebilir', 'Telefonların şarj sürecinde de değişiklik yok'), false);
  assert.equal(matchesTopic('elektrikli-araclar', 'Togg yeni modelini tanıttı', ''), true);
  assert.equal(matchesTopic('elektrikli-araclar', 'Yeni model yollarda', 'Elektrikli otomobil 600 km menzil sunuyor'), true);
  assert.equal(matchesTopic('gundem', 'Her şey', ''), true, 'süzgeci olmayan kategori');
});

test('patron raporu: X Buffer ile gidiyorsa Make kredisi uyarısı/önerisi yok', () => {
  const r = require('../src/rapor');
  const now = Date.parse('2026-12-30T09:00:00Z');
  const checks = r.technicalChecks({ makeKullanimda: false, budget: { dailyPosts: 0, used: 990, limit: 1000, remaining: 10, resetDate: '18.01', daysLeft: 19 }, articles24h: 100, notif: { total: 1 }, sources: [], catSamples: [] }, now);
  const make = checks.find((c) => c.alan === 'Make kredisi');
  assert.ok(make && /kullanılmıyor/.test(JSON.stringify(make)), JSON.stringify(make));
  assert.ok(!/bad/.test(JSON.stringify(make)));
  const p = r.assessmentPrompt({ istatistik: {} });
  assert.ok(!/savunma haberi/.test(p), 'istemde uydurmaya yol açan örnek yok');
  assert.match(p, /KANIT/);
});

test('patron raporu istemi: akıştaki "atlanan" tekrar önlemedir, sorun sayılmaz', () => {
  const p = require('../src/rapor').assessmentPrompt({ istatistik: {} });
  assert.match(p, /atlanan N/);
  assert.match(p, /tasarım gereği/);
});
