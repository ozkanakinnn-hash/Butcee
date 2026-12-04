'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { scoreStory, LEVEL, isQuestionTitle } = require('../src/scoring');

const NOW = Date.parse('2026-12-04T11:00:00Z');
const story = (title, srcs = ['AA', 'NTV', 'CNN Türk', 'Habertürk'], sum = '') => ({
  id: 'x', title, sum, srcs, first_ms: NOW - 30 * 60_000, last_ms: NOW - 5 * 60_000,
});

test('hava tahmini başlığı çok kaynakta da "önemli gelişme" olmaz', () => {
  for (const t of ['Hafta sonu hava nasıl olacak?', 'Hafta sonu hava nasıl olacak', 'Yarın hava nasıl olacak? İstanbul için kar uyarısı',
    'Meteorolojiden yeni tahmin: sıcaklıklar düşecek', 'İstanbul\'a kar yağacak mı?']) {
    const r = scoreStory(story(t, ['AA', 'NTV', 'CNN Türk', 'Habertürk', 'Sözcü']), { now: NOW });
    assert.ok(r.level > LEVEL.IMPORTANT, `${t} → ${r.level} (${r.reason})`);
  }
});

test('gerçek hava uyarıları aday olmaya devam eder', () => {
  const r1 = scoreStory(story("Meteoroloji'den 12 il için turuncu kod uyarısı: hafta sonu hava nasıl olacak"), { now: NOW });
  assert.ok(r1.level <= LEVEL.IMPORTANT, `turuncu kod → ${r1.level} (${r1.reason})`);
  const r2 = scoreStory(story('Yoğun kar nedeniyle 5 ilde okullar tatil edildi'), { now: NOW });
  assert.ok(r2.level <= LEVEL.IMPORTANT, `okullar tatil → ${r2.level}`);
});

test('soru başlıkları önemli gelişme olmaz; can güvenliği etkilenmez', () => {
  assert.equal(isQuestionTitle('Faiz kararı ne olacak?'), true);
  assert.equal(isQuestionTitle('Merkez Bankası faizi sabit tuttu'), false);
  const q = scoreStory(story('Asgari ücrete ara zam gelecek mi?'), { now: NOW });
  assert.equal(q.level, LEVEL.NORMAL);
  assert.equal(q.reason, 'soru başlığı');
  const normal = scoreStory(story('Merkez Bankası faizi sabit tuttu'), { now: NOW });
  assert.ok(normal.level <= LEVEL.IMPORTANT);
});
