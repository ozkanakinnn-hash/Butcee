'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { adaylar } = require('../src/ilk-bilgi');
const { seviye, karar } = require('../src/sondakika-temizle');

const now = Date.parse('2026-12-25T12:00:00Z');
const s = (ek = {}) => ({ id: 'a', title: 'Artvin\'de otel inşaatında iskele çöktü, iki işçi hayatını kaybetti', srcs: ['NTV'], first_ms: now - 5 * 60_000, last_ms: now - 5 * 60_000, sum: '', ...ek });

test('ilk bilgi adayı: tek büyük yayıncı, taze, son dakika niteliğinde; iddia/soru/deprem/küçük yayıncı/ikinci kaynak aday değil', () => {
  const ok = (x, k) => adaylar([x], k, now).length;
  assert.equal(ok(s()), 1);
  assert.equal(ok(s({ srcs: ['ShiftDelete.Net'] })), 0);
  assert.equal(ok(s({ srcs: ['NTV', 'Sözcü'] })), 0);
  assert.equal(ok(s({ first_ms: now - 45 * 60_000 })), 0);
  assert.equal(ok(s({ title: 'Yeni sergi ziyarete açıldı' })), 0);
  assert.equal(ok(s({ title: 'Otel inşaatında iskele mi çöktü?' })), 0);
  assert.equal(ok(s({ title: 'Otelde patlama iddiası: Ölü ve yaralılar var' })), 0, 'tek kaynaklı iddia');
  assert.equal(ok(s({ title: 'Van\'da 5,1 büyüklüğünde deprem' })), 0, 'deprem AFAD yolundan gelir');
  assert.equal(ok(s(), { a: { sonuc: 'red' } }), 0, 'reddedilen yeniden sorulmaz');
  assert.equal(ok(s(), { a: { sonuc: 'bekle', deneme: 1 } }), 1);
  assert.equal(ok(s(), { a: { sonuc: 'bekle', deneme: 2 } }), 0);
});

test('ilk bilgi: X, web sayfası ve kademe kuralları', () => {
  const a = { verified: true, ilk_bilgi: true, ilk_onay: true, ai_title: 'İlk bilgi: Artvin\'de iskele çöktü', brief: { text: 'Artvin\'de bir otel inşaatındaki iskele çöktü ve işçiler yaralandı.', n: 1 }, verified_at: now };
  assert.equal(require('../src/make').aiFields(a).title, '', 'X bu başlığı kullanmaz');
  assert.equal(require('../src/haber-sayfa').renderPage('a', a), null, 'web sayfası yok');
  assert.equal(karar(a, now + 20 * 60_000).sd, true);
  const t = { ...a, ilk_bilgi: undefined, ai_title: 'Artvin\'de otel inşaatında iskele çöktü', brief: { n: 2 } };
  assert.equal(seviye(t), 'son_dakika', 'hakem onaylı haber 2 yayıncıda son dakikada kalır');
  assert.equal(seviye({ ...t, brief: { n: 3 } }), 'flas');
  assert.equal(seviye({ ...t, ilk_onay: undefined }), '', 'hakem onayı yoksa 2 yayıncı yetmez');
});
