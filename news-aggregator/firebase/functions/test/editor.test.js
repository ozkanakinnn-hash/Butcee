'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const e = require('../src/editor');
const sd = require('../src/sondakika');

const NOW = Date.parse('2026-11-29T09:00:00Z');

test('editör kimliği ve resmi üslup talimatı', () => {
  const p = e.preamble({ formal: true });
  assert.match(p, /haber editörü ve yayın yönetmenisin/);
  assert.match(p, /inisiyatif kullanabilirsin/);
  assert.match(p, /Patronun Özkan Akın/);
  assert.match(p, /Emoji, ifade, ünlem/);
  assert.match(p, /emekli\/memur zammı/);
  assert.ok(!/Emoji, ifade/.test(e.preamble()), 'resmi üslup yalnız istenince');
});

test('ücretsiz Gemini koruması: öncelik payı ve devre kesici', () => {
  const usage = { day: '2026-11-29', count: 290 };
  assert.equal(e.gateDecision(usage, 'bildirim', { now: NOW, limit: 400 }).ok, true);
  assert.equal(e.gateDecision(usage, 'sondakika', { now: NOW, limit: 400 }).ok, false, '%70 dolunca Son Dakika sekmesi kurallara geçer');
  assert.equal(e.gateDecision({ day: '2026-11-28', count: 999 }, 'sondakika', { now: NOW, limit: 400 }).ok, true, 'yeni gün sıfırlanır');
  let u = {};
  for (let i = 0; i < 3; i += 1) u = e.nextUsage(u, 'x', { ok: false, error: 'HTTP 429 RESOURCE_EXHAUSTED', now: NOW });
  assert.ok(u.open_until > NOW, '3 kota hatası → devre kesici');
  assert.match(e.gateDecision(u, 'bildirim', { now: NOW + 60_000 }).reason, /devre kesici/);
  assert.equal(e.gateDecision(u, 'bildirim', { now: NOW + 61 * 60_000 }).ok, true, '1 saat sonra yeniden dener');
  const ok = e.nextUsage(u, 'x', { ok: true, now: NOW });
  assert.equal(ok.fail_streak, 0);
  assert.equal(ok.by_role.x, 4);
});

test('Son Dakika sekmesi: Gemini "değil" derse breaking_at kaldırılır; yedekte değişiklik yok', async () => {
  const updates = {};
  const db = {
    doc: (p) => ({
      get: async () => ({ data: () => (p === 'app_meta/ai' ? { enabled: true, sondakika_ai: true } : {}) }),
      update: async (v) => { updates[p] = v; },
    }),
    collection: () => ({ add: async () => {} }),
  };
  const results = [{ breakingArticles: [
    { id: 'a1', data: { title: 'Merkez Bankası faizi sabit tuttu' } },
    { id: 'a2', data: { title: 'Çaresizlere ilham verdi' } },
  ] }];
  const r = await sd.curateBreaking(db, results, { now: NOW, generate: async () => ({ text: '{"kararlar":[{"id":"a1","son_dakika":true},{"id":"a2","son_dakika":false}]}' }) });
  assert.deepEqual({ kept: r.kept, removed: r.removed }, { kept: 1, removed: 1 });
  assert.equal(updates['articles/a1'].breaking_ai, true);
  assert.equal(updates['articles/a2'].breaking_ai, false);
  assert.ok('breaking_at' in updates['articles/a2']);
  const fb = await sd.curateBreaking(db, results, { now: NOW, generate: async () => ({ text: '', error: 'kota koruması' }) });
  assert.match(fb.status, /yedek \(değişiklik yok\)/);
});
