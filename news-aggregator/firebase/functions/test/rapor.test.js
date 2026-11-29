'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const r = require('../src/rapor');

const T = (iso) => Date.parse(iso);
const NOW = T('2026-11-29T09:10:00Z'); // 12:10 TSİ

test('mask: webhook adresi, jeton ve anahtar gizlenir', () => {
  const s = r.mask('https://hook.ornek.com/abcdefghij0123456789klmnopqrstuv bot123456789:AAEabcdefghijklmnopqrstuvwxyz12');
  assert.ok(!s.includes('abcdefghij0123'));
  assert.match(s, /https:\/\/hook\.ornek\.com\/…/);
  assert.ok(!/AAEabc/.test(s));
});

test('reportDue: 12:00 sonrası günde bir; rapor_simdi hemen; sohbet yoksa hiç', () => {
  const cfg = { owner_chat_id: '1' };
  assert.equal(r.reportDue({ now: T('2026-11-28T08:50:00Z'), config: cfg }), false);
  assert.equal(r.reportDue({ now: NOW, config: cfg }), true);
  assert.equal(r.reportDue({ now: NOW, state: { last_day: '2026-11-29' }, config: cfg }), false);
  assert.equal(r.reportDue({ now: NOW, config: { ...cfg, rapor_simdi: true }, state: { last_day: '2026-11-29' } }), true);
  assert.equal(r.reportDue({ now: NOW, config: {} }), false);
});

const healthy = {
  newestArticleMs: NOW - 10 * 60_000, articles24h: 900, sources: [{ name: 'AA', active: true, error_streak: 0, stale: false }],
  makeStatus: 'bekle', xPosts24h: 8, makeErrors24h: 0, tgPosts24h: 5, tgErrors24h: 0, sendAkis: true, akisStatus: '2026-11-29-haftasonu: gönderildi',
  budget: { used: 330, limit: 1000, remaining: 670, resetDate: '2026-12-18', daysLeft: 19, dailyPosts: 8 },
  aiUsage: { day: '2026-11-29', count: 50, errors: 0 }, aiLimit: 400, notifyFailed24h: 0, notif: { total: 7 },
};

test('technicalChecks: sağlıklı sistem yeşil, arızalar kırmızı ve çözüm adımıyla', () => {
  assert.ok(r.technicalChecks(healthy, NOW).every((c) => c.durum === 'ok'));
  const bad = r.technicalChecks({
    ...healthy, newestArticleMs: NOW - 3 * 3_600_000, makeStatus: 'hata — son_dakika: webhook HTTP 410',
    sources: [{ name: 'X Gazete', active: true, error_streak: 5, last_error: 'HTTP 404', stale: true }],
    aiUsage: { day: '2026-11-29', count: 10, open_until: NOW + 30 * 60_000, last_error: 'HTTP 429' },
    budget: { ...healthy.budget, dailyPosts: 0 },
  }, NOW);
  const by = Object.fromEntries(bad.map((c) => [c.alan, c]));
  assert.equal(by['Haber çekimi'].durum, 'bad');
  assert.equal(by['RSS kaynakları'].durum, 'bad');
  assert.match(by['RSS kaynakları'].detay, /X Gazete/);
  assert.equal(by['Make / webhook (X)'].durum, 'bad');
  assert.equal(by['Gemini (ücretsiz)'].durum, 'bad');
  assert.equal(by['Make kredisi'].durum, 'bad');
  assert.ok(by['Make / webhook (X)'].cozum);
});

test('reportText: Gemini değerlendirmesi varsa onu, yoksa kural tabanlı listeyi yazar', () => {
  const stats = { ...healthy, topCats: [{ name: 'Gündem', count: 300 }], notif: { total: 7, news: 6, breaking: 3, bulletin: 2, other: 1 }, xAkis24h: 1, aiCount: 50 };
  const checks = r.technicalChecks({ ...healthy, makeStatus: 'hata — x' }, NOW);
  const note = r.editorNote([{ kanal: 'X', karar: 'reddet', baslik: 'Çaresizlere ilham verdi', neden: 'belirsiz' }, { kanal: 'X', karar: 'gönder' }]);
  const withAi = r.reportText({ now: NOW, stats, checks, note, assessment: { degerlendirme: 'Sistem çalışıyor.', sorunlar: [{ oncelik: 'yüksek', sorun: 'Make hata', cozum: 'Senaryoyu açın' }], oneriler: ['Kaynak ekleyin'] } });
  assert.match(withAi, /patron raporu/);
  assert.match(withAi, /🔴 Make \/ webhook/);
  assert.match(withAi, /\[yüksek\] Make hata → Senaryoyu açın/);
  assert.match(withAi, /💡 Geliştirme önerileri/);
  assert.match(withAi, /X: 1 gönder, 1 reddet/);
  assert.match(withAi, /Make kredisi: 330\/1000/);
  const noAi = r.reportText({ now: NOW, stats, checks, note, assessment: null, aiError: 'HTTP 429' });
  assert.match(noAi, /Gemini yanıt vermedi: HTTP 429 — kural tabanlı liste/);
  assert.match(noAi, /Make \/ webhook \(X\) → Make →/);
});

test('pickAlerts: kırmızı durumlar hemen, aynı uyarı 6 saatte bir', () => {
  const s = { newestArticleMs: NOW - 4 * 3_600_000, makeStatus: 'hata — 410', aiUsage: {}, budget: { dailyPosts: 5 } };
  const a = r.pickAlerts(s, NOW);
  assert.deepEqual(a.map((x) => x.key).sort(), ['cekim', 'make']);
  assert.equal(r.pickAlerts(s, NOW, { cekim: NOW - 3_600_000, make: NOW - 7 * 3_600_000 }).map((x) => x.key).join(), 'make');
  assert.equal(r.pickAlerts({ ...s, newestArticleMs: NOW, makeStatus: 'bekle' }, NOW).length, 0);
});
