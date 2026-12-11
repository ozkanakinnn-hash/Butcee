'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const tr = require('../src/trust');
const { mergeStories } = require('../src/importance');
const { validXTitle, pickStories, DEFAULTS } = require('../src/make');
const { blockReason } = require('../src/guard');

const NOW = Date.parse('2026-11-29T10:00:00Z');
const art = (id, title, src, minAgo, summary = '') => ({ id, data: { title, summary, source_name: src, original_url: `https://o.com/${id}`, published_at: { toMillis: () => NOW - minAgo * 60_000 } } });

test('güven puanı: ajans 3, ulusal 2, niş 1; uzaktan değiştirilebilir', () => {
  assert.equal(tr.trustOf('Anadolu Ajansı'), 3);
  assert.equal(tr.trustOf('NTV'), 2);
  assert.equal(tr.trustOf('Fanatik'), 1);
  assert.equal(tr.trustOf('Bilinmeyen Gazete'), 2);
  tr.setOverrides({ Fanatik: 2 });
  assert.equal(tr.trustOf('Fanatik'), 2);
  tr.setOverrides({});
  assert.deepEqual(tr.storyTrust({ srcs: ['Anadolu Ajansı', 'Fanatik'] }), { max: 3, sum: 4 });
  assert.match(blockReason({ title: 'Transfer bombası patladı', srcs: ['Fanatik'] }, NOW), /düşük güvenli/);
  assert.equal(blockReason({ title: 'Transfer resmen açıklandı', srcs: ['Fanatik', 'NTV'] }, NOW), '');
});

test('gündem hızı ve çelişki: hikâyeye katılım zamanları ve farklı rakamlar izlenir', () => {
  const { stories } = mergeStories([], [
    art('a', 'Çatalca\'da sel: 3 kişi hayatını kaybetti', 'AA', 50),
    art('b', 'Çatalca\'daki selde 5 kişi hayatını kaybetti', 'NTV', 20),
    art('c', 'Çatalca sel felaketinde 5 kişi hayatını kaybetti', 'TRT Haber', 10),
    art('d', 'Çatalca\'da sel: kişi hayatını kaybetti, AFAD açıklama yaptı', 'Sabah', 200),
  ], { now: NOW });
  const s = stories[0];
  assert.equal(s.srcs.length, 4);
  assert.equal(tr.velocity(s, NOW), 3, 'son 60 dakikada 3 yayıncı');
  assert.deepEqual(tr.conflicts(s.nums), { kisi: ['3', '5'] });
  assert.deepEqual(tr.extractNums('6,1 büyüklüğünde deprem, 12 yaralı'), [['buyuklugunde', '6.1'], ['yarali', '12']]);
});

test('özgün X başlığı: kopya, emoji ve uzunluk denetimi', () => {
  const orig = 'Merkez Bankası politika faizini yüzde 35 seviyesinde sabit tuttu';
  assert.equal(validXTitle('TCMB, politika faizinde değişikliğe gitmedi; oran yüzde 35 oldu.', orig), true);
  assert.equal(validXTitle('Merkez Bankası politika faizini yüzde 35 seviyesinde sabit tuttu', orig), false, 'kopya');
  assert.equal(validXTitle('Faiz kararı açıklandı! 🔥', orig), false);
  assert.equal(validXTitle('Kısa', orig), false);
});

test('X sıralaması: aynı kaynak sayısında hızlı yayılan önce', () => {
  const st = (id, title, seen) => ({ id, title, url: `https://o.com/${id}`, source: 'AA', srcs: ['AA', 'NTV', 'TRT Haber'], seen, last_ms: NOW - 5 * 60_000, br: true, cat: 'gundem' });
  const cfg = { ...DEFAULTS, enabled: true, x_enabled: true, x_webhook: 'https://hook.ornek.com/x', dry_run: false };
  const r = pickStories({ stories: [st('yavas', 'Belediye meclisi toplandı ve bütçe görüşüldü', [NOW - 170 * 60_000, NOW - 160 * 60_000, NOW - 5 * 60_000]), st('hizli', 'Bakanlık asgari ücret görüşmesinin tarihini açıkladı', [NOW - 30 * 60_000, NOW - 20 * 60_000, NOW - 5 * 60_000])], config: cfg, now: NOW });
  assert.equal(r.picks[0].story.id, 'hizli');
});

test('medya grubu, kategoriye göre güven ve yeni doğruluk puanı', () => {
  const tr = require('../src/trust');
  const puan = require('../src/puan');
  tr.setOverrides({});
  assert.equal(tr.groupOf('Hürriyet'), tr.groupOf('CNN Türk'));
  assert.notEqual(tr.groupOf('NTV'), tr.groupOf('Habertürk'));
  assert.equal(tr.trustOf('Webtekno'), 1);
  assert.equal(tr.trustOf('Webtekno', 'teknoloji'), 2);
  const st = (srcs, cat = 'gundem', extra = {}) => ({ id: 'x', title: 'Olay', srcs, cat, first_ms: Date.now(), last_ms: Date.now(), ...extra });
  const D = (srcs, cat, extra) => puan.dogrulukPuani(st(srcs, cat, extra)).puan;
  // AA + TRT + bir ulusal yayın → %80
  assert.equal(D(['Anadolu Ajansı', 'TRT Haber', 'NTV']), 80);
  // AA + 3 bağımsız ulusal → 86
  assert.equal(D(['Anadolu Ajansı', 'NTV', 'Habertürk', 'Hürriyet']), 86);
  // Aynı grup tek teyit: Hürriyet + CNN Türk + NTV = 2 grup
  assert.equal(D(['Hürriyet', 'CNN Türk', 'NTV']), 52);
  // Ajanssız en fazla 76 (4+ bağımsız grup)
  assert.equal(D(['NTV', 'Habertürk', 'Hürriyet', 'Dünya', 'Ekonomim']), 76);
  // Teknoloji: uzman yayınlar teyit sayılır; başka kategoride sayılmaz
  assert.ok(D(['Webtekno', 'ShiftDelete.Net', 'DonanımHaber', 'Webrazzi'], 'teknoloji') >= 70);
  assert.ok(D(['Webtekno', 'ShiftDelete.Net', 'DonanımHaber'], 'gundem') < 40);
  // Çelişki düşürür
  assert.equal(D(['Anadolu Ajansı', 'TRT Haber', 'NTV'], 'gundem', { nums: { olu: [3, 5] } }), 60);
});
