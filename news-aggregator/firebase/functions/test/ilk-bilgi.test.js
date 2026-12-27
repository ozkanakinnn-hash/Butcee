'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { adaylar, buyukOlay, ilkHakem } = require('../src/ilk-bilgi');
const { seviye, karar, buyukKesinti, sdAdayi } = require('../src/sondakika-temizle');

const now = Date.parse('2026-12-25T12:00:00Z');
const s = (ek = {}) => ({ id: 'a', title: 'Bolu\'da otelde yangın: 5 kişi hayatını kaybetti', srcs: ['NTV'], first_ms: now - 5 * 60_000, last_ms: now - 5 * 60_000, sum: '', ...ek });

test('ilk bilgi adayı: tek büyük yayıncı, taze, son dakika niteliğinde; iddia/soru/deprem/küçük yayıncı aday değil; aynı anda iki yayıncı yalnız bildirim adayı', () => {
  const ok = (x, k) => adaylar([x], k, now).length;
  assert.equal(ok(s()), 1);
  assert.equal(ok(s({ srcs: ['ShiftDelete.Net'] })), 0);
  assert.equal(ok(s({ srcs: ['NTV', 'Yeni Şafak'] })), 1, 'iki yayıncı: src/ilk-bildirim.js denemesi');
  assert.equal(ok(s({ srcs: ['Yeni Şafak', 'Dünya'] })), 0, 'ikisi de küçük');
  assert.equal(ok(s({ srcs: ['NTV', 'Sözcü', 'AA'] })), 0, '3 yayıncı normal kuralda');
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

test('ilk bilgi: yalnız toplumu etkileyen büyük olay; kişiler arası suç, güncelleme, savaş rutini, planlı kesinti değil', () => {
  for (const t of ['Konya\'da 5 katlı bina çöktü. Arama yapılıyor', 'Edirne\'de işçi servisi devrildi: 14 yaralı', 'İspanya\'da helikopter düştü: 3 kişi öldü',
    'Pakistan\'da cenaze namazına bombalı saldırı: 15 ölü, 23 yaralı', 'İstanbul\'da park halindeki hafif ticari araçta patlama', 'Ümraniye\'de alışveriş merkezinde yangın',
    'Gaziantep\'te yangın: Biri bebek 3 kişi can verdi', 'İstanbul Boğazı\'nda gemi trafiği askıya alındı', 'Yemen\'in başkenti Sana\'daki saldırıda en az 17 kişi hayatını kaybetti']) assert.equal(buyukOlay(t), true, t);
  for (const t of ['Yolda yürüyen 2 kadına çarptı, sonra birini bıçaklayıp öldürdü', 'Kars\'ta evinin önünde silahlı saldırıda hayatını kaybetti', 'Konya\'da çöken binada can kaybı 3\'e yükseldi',
    'Tüketici güven endeksi aralıkta 85,6 oldu', 'Usta oyuncu Clint Eastwood 96 yaşında hayatını kaybetti', 'İsrail ordusunun Gazze\'ye saldırılarında 3 Filistinli yaşamını yitirdi',
    'Avrupa\'da elektrikli araç satışları patladı', 'Türkiye\'den Pakistan\'daki terör saldırısına tepki', 'Bu sabah başladı, 8 saat sürecek. İstanbul\'un 22 ilçesinde büyük elektrik kesintisi']) assert.equal(buyukOlay(t), false, t);
});

test('büyük kesinti: boğaz/havalimanı/metro kapanınca 2 yayıncıyla son dakika; planlı, yurt dışı ve benzer kelimeler değil', () => {
  for (const t of ['İstanbul Boğazı\'nda gemi trafiği çift yönlü askıya alındı', 'Sabiha Gökçen Havalimanı\'nda uçuşlar durduruldu', 'İstanbul\'da metro seferleri durdu', 'TEM Otoyolu trafiğe kapandı']) {
    assert.equal(buyukKesinti(t), true, t);
    assert.equal(seviye({ title: t, brief: { n: 2 } }), 'son_dakika');
    assert.equal(seviye({ title: t, brief: { n: 1 } }), '');
    assert.equal(sdAdayi({ title: t, srcs: ['a', 'b'] }), true, 'özet sırasında öne alınır');
    assert.equal(seviye({ title: t, brief: { n: 2, acil: false } }), '', 'yapay zekâ acil değil dediyse hayır');
  }
  for (const t of ['Sabiha Gökçen Havalimanı\'nın ikinci pisti 3. yılını doldurdu', '72 metre bakır kablo çalındı, 6 binden fazla kişi elektriksiz kaldı', 'İstanbul\'da büyük elektrik kesintisi: 19 ilçe birden etkilenecek saatlerce sürecek',
    'ABD\'de kar fırtınası uçuşları durdurdu', 'Boğaz köprüsü maraton nedeniyle kapatılacak', 'İstanbul Boğazı yeniden gemi trafiğine açıldı']) assert.equal(buyukKesinti(t), false, t);
});

test('ilk bilgi hakemi: ücretsiz model önce; evet derse OpenAI hakemi de sorulur; biri hayır derse gösterilmez', async () => {
  const cfg = { hibrit_editor: { hakem: true, openai: true } };
  const yanit = (acil) => async () => ({ text: JSON.stringify({ acil, neden: 'x' }) });
  let ucretli = 0;
  const paid = (decision, status = 'ok') => async (_, is) => { ucretli += 1; assert.equal(is.jobKey, 'ilk:a'); return { status, decision, gerekce: 'y' }; };
  assert.equal((await ilkHakem(null, s(), { aiCfg: cfg, generate: yanit(false), paidOnce: paid('accept') })).acil, false);
  assert.equal(ucretli, 0, 'ücretsiz model hayır dediyse ücretli çağrı yok');
  assert.equal((await ilkHakem(null, s(), { aiCfg: cfg, generate: yanit(true), paidOnce: paid('reject') })).acil, false);
  assert.equal((await ilkHakem(null, s(), { aiCfg: cfg, generate: yanit(true), paidOnce: paid('accept') })).acil, true);
  assert.equal((await ilkHakem(null, s(), { aiCfg: cfg, generate: yanit(true), paidOnce: paid(null, 'butce') })).acil, true, 'bütçe bittiyse ücretsiz karar geçerli');
  assert.equal(await ilkHakem(null, s(), { aiCfg: cfg, generate: async () => ({ text: '', error: 'kota' }), paidOnce: paid('accept') }), null, 'yanıt yoksa gösterilmez');
});

test('hakem deneme örnekleri: beklenen "hayır"ların ön elemeden geçeni yalnız hakemin reddettiği', () => {
  const gecen = require('../src/hakem-ornek.json').filter((h) => !h.b && buyukOlay(h.t)).map((h) => h.t);
  assert.equal(gecen.length, 1);
  assert.match(gecen[0], /protestolarda 45 gösterici/);
});
