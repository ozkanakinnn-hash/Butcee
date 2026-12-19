'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const b = require('../src/baglam');

const NOW = Date.parse('2026-12-02T09:00:00Z'); // 2 Aralık 12:00 TSİ

test('hikâye geçmişi: süre, önceki bildirim, gelişmeler', () => {
  const g = b.gecmis({ first_ms: NOW - 90 * 60_000, notified_ms: NOW - 30 * 60_000, notify_count: 1, dev: ['olum', 'gozalti'], pending_dev: ['gozalti'] }, NOW);
  assert.deepEqual(g, { ilk_haber_dk_once: 90, daha_once_bildirildi_dk_once: 30, bildirim_sayisi: 1, gelismeler: ['olum', 'gozalti'], yeni_gelisme: ['gozalti'] });
  assert.deepEqual(b.gecmis({ first_ms: NOW - 60_000 }, NOW), { ilk_haber_dk_once: 1 });
});

test('takvim: bugün/yarın olayları ve aylık tekrar (TÜİK ayın 3\'ü)', () => {
  const e = b.takvimGunleri({ olaylar: [{ tarih: '2026-12-02', saat: '14:00', ad: 'PPK' }, { tarih: '2026-12-20', ad: 'Uzak' }] }, NOW);
  assert.deepEqual(e.map((x) => `${x.tarih} ${x.ad}`), ['2026-12-02 PPK', '2026-12-03 TÜİK enflasyon (TÜFE) açıklaması']);
  assert.deepEqual(b.takvimGunleri({ tekrar: [] }, NOW), []);
});

function fakeDb(docs = {}) {
  return {
    docs,
    doc: (p) => ({
      get: async () => ({ exists: docs[p] !== undefined, data: () => docs[p] }),
      set: async (v, o) => { docs[p] = o && (o.merge || o.mergeFields) ? { ...(docs[p] || {}), ...v } : v; },
    }),
  };
}

test('bağlam bloğu: takvim ve doğrulanmış unvanlar istemde', async () => {
  const db = fakeDb({ 'app_meta/takvim': { olaylar: [{ tarih: '2026-12-02', saat: '14:00', ad: 'PPK faiz kararı' }] }, 'app_meta/ai': { unvanlar: { 'Ad Soyad': 'Örnek Bakanı' } } });
  const t = await b.contextBlock(db, NOW);
  assert.match(t, /Bugün 14:00 PPK faiz kararı/);
  assert.match(t, /Yarın 10:00 TÜİK/);
  assert.match(t, /Ad Soyad: Örnek Bakanı/);
  assert.equal(await b.contextBlock(null, NOW), '');
});

test('panel: takvim ekle/sil, unvan ekle/sil', async () => {
  const db = fakeDb({});
  const gun = new Date(Date.now() + 2 * 86_400_000).toISOString().slice(0, 10); // takvim gerçek saate göre süzer
  assert.match(await b.takvimEkle(db, `${gun} 14:00 PPK faiz kararı`), /Eklendi/);
  assert.match(await b.takvimEkle(db, 'yanlış'), /Biçim/);
  assert.equal(db.docs['app_meta/takvim'].olaylar.length, 1);
  assert.match(await b.takvimText(db, Date.now()), new RegExp(`${gun} 14:00 PPK faiz kararı`));
  assert.match(await b.takvimSil(db, '1'), /Silindi/);
  assert.equal(db.docs['app_meta/takvim'].olaylar.length, 0);
  assert.match(await b.unvanKomut(db, 'Ad Soyad = Örnek Bakanı'), /Kaydedildi/);
  assert.equal(db.docs['app_meta/ai'].unvanlar['Ad Soyad'], 'Örnek Bakanı');
  assert.match(await b.unvanKomut(db, ''), /Ad Soyad: Örnek Bakanı/);
  assert.match(await b.unvanKomut(db, 'Ad Soyad = sil'), /Silindi/);
  assert.equal(db.docs['app_meta/ai'].unvanlar['Ad Soyad'], undefined);
});

test('editör istemleri: geçmiş ve bağlam eklenir, unvan kuralı ilkelerde', () => {
  const { buildXPrompt } = require('../src/ai-x');
  const budget = { limit: 1000, perPost: 3, used: 1, remaining: 999, resetDate: '-', daysLeft: 1, akisReserve: 0, todayLeft: 3, minutesSinceLast: null };
  const story = { id: 's', title: 'Başlık', srcs: ['NTV', 'AA'], first_ms: NOW - 600_000, last_ms: NOW, seen: [], nums: {} };
  const p = buildXPrompt([{ tur: 'gundem', story }], [], budget, { now: NOW, baglam: 'GÜNDEM TAKVİMİ (planlı)' });
  assert.match(p, /"gecmis":\{"ilk_haber_dk_once":10\}/);
  assert.match(p, /GÜNDEM TAKVİMİ/);
  const n = require('../src/ai-notify').buildJudgePrompt([story], [], { now: NOW, baglam: 'DOĞRULANMIŞ UNVANLAR' });
  assert.match(n, /"gecmis"/);
  assert.match(n, /DOĞRULANMIŞ UNVANLAR/);
  assert.match(require('../src/editor').preamble(), /kendi bilginden\n?\s*unvan ekleme|unvan ekleme veya değiştirme/);
});

test('"Tümü" son dakika: aynı başlık 6 saat içinde tekrar gitmez, yeni ayrıntılı gelişme gider', () => {
  const { similarToRecent } = require('../src/notify');
  const r = [{ t: 'Hürmüz Boğazı\'nda petrol tankeri patladı', at: NOW - 20 * 60_000 }];
  assert.equal(similarToRecent('Hürmüz Boğazı\'nda petrol tankeri patladı', r, NOW), true);
  assert.equal(similarToRecent('Son dakika: Hürmüz Boğazı\'nda petrol tankeri patladı', r, NOW), true);
  assert.equal(similarToRecent('Hürmüz Boğazı\'nda bugün 3 petrol tankeri mayına çarptı', r, NOW), false);
  assert.equal(similarToRecent('Hürmüz Boğazı\'nda petrol tankeri patladı', r, NOW + 7 * 3_600_000), false);
});

test('özet bildirimi: dünkü hikâye yeni haber eklense de tekrar gitmez; aynı hikâye ikinci kez gitmez', () => {
  const { planDigest } = require('../src/notify');
  const T = Date.parse('2026-11-30T07:09:00Z'); // 10:09 TSİ
  const profile = { level: 'lvl_all', gapMs: 0, cooldownMs: 0, dailyCap: 10 };
  const cat = new Map([['fenerbahce', { name: 'Fenerbahçe', articles: [{ id: 'x', data: { title: 'Yeni', original_url: 'u', source_name: 'A', published_at: { toMillis: () => T } } }] }]]);
  const eski = { id: 'eski', cat: 'fenerbahce', title: 'Fenerbahçe\'de Erzurumspor FK maçının hazırlıkları başladı', srcs: ['A', 'B', 'C', 'D'], first_ms: T - 25 * 3_600_000, last_ms: T - 60_000 };
  const r1 = planDigest(profile, {}, cat, T, [eski]);
  assert.equal(r1.messages.length, 0, 'ilk haberi 25 saat önce olan hikâye özete girmez');
  const yeni = { ...eski, id: 'yeni', title: 'Fenerbahçe yeni transferini açıkladı', first_ms: T - 3_600_000 };
  const r2 = planDigest(profile, {}, cat, T, [yeni]);
  assert.equal(r2.messages.length, 1);
  const r3 = planDigest(profile, { ...r2.state, last_sent: {} }, cat, T + 3_600_000, [{ ...yeni, last_ms: T + 3_000_000 }]);
  assert.equal(r3.messages.length, 0, 'aynı hikâye ikinci kez gitmez');
});

test('eski hikâye: ilk haberi eskiyse sonradan haber eklense de bülten/X/Telegram\'a girmez', () => {
  const T = Date.parse('2026-11-30T16:30:00Z'); // 19:30 TSİ
  const eski = { id: 'e', title: 'Beşiktaş-Galatasaray derbisinde gözler kalecilerde olacak', srcs: ['AA', 'NTV', 'TRT Haber', 'Sabah'], first_ms: T - 36 * 3_600_000, last_ms: T - 600_000, nums: {} };
  assert.match(require('../src/guard').blockReason(eski, T), /eski hikâye/);
  const { pickBriefingStories } = require('../src/notify');
  if (pickBriefingStories) {
    const yeni = { ...eski, id: 'y', title: 'Meclis yeni bütçeyi kabul etti', first_ms: T - 3_600_000 };
    const ara = { ...eski, id: 'a', title: 'Sabah açıklanan karar', first_ms: T - 18 * 3_600_000 };
    assert.deepEqual(pickBriefingStories([eski, ara, yeni], T).picks.map((s) => s.id), ['y']);
  }
});
