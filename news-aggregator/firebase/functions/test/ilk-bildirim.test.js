'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { yurtIci, engel, mesaj } = require('../src/ilk-bildirim');
const gh = require('../src/gonderilen');

const now = Date.parse('2026-12-26T12:00:00Z'); // 15.00 İstanbul
const s = (ek = {}) => ({ id: 'a', title: "Ağrı'da yolcu otobüsü devrildi: 26 yaralı", srcs: ['NTV'], first_ms: now - 5 * 60_000, sum: '', url: 'https://x.com/a', ...ek });
const v = { title: "Ağrı'da yolcu otobüsü devrildi, 26 kişi yaralandı", brief: { text: "Ağrı'nın Doğubayazıt ilçesinde bir yolcu otobüsü devrildi. Kazada 26 kişi yaralandı. Yol ulaşıma kapandı." } };

test('ilk bildirim: olay yurt içinde olmalı; yer belirsizse ya da yurt dışındaysa aday değil', () => {
  for (const [t, sum] of [["Sultangazi'de kamyon yayalara çarptı: 3 kişi hayatını kaybetti"], ["Van'da yolcu otobüsü şarampole yuvarlandı: 13 yaralı"], ["İstanbul Boğazı'nda gemi trafiği askıya alındı"],
    ['EGO otobüsü ile kamyon çarpıştı: 14 yaralı', 'Başkentte EGO otobüsü ile kamyon çarpıştı.'], ['Park halindeki tıra çarpan otomobilde 4 kişi öldü', "Tekirdağ'da otomobil tıra çarptı."]]) assert.equal(yurtIci({ title: t, sum }), true, t);
  for (const [t, sum] of [["İspanya'da helikopter düştü: 3 kişi öldü"], ["Ekvador'da sel felaketi: 11 ölü, 12 kayıp"], ['Otobüs vadiye uçtu: 50 öğrenci yaralandı', "Hindistan'da öğrenci servisi vadiye düştü."],
    ['Uçak düştü: 40 ölü', "Pakistan'da İstanbul'dan gelen uçak düştü."], ["Fatih'in annesi dahil 3 kişi öldü"], ['Kazada 4 kişi öldü']]) assert.equal(yurtIci({ title: t, sum }), false, t);
});

test('ilk bildirim metni: SON DAKİKA, haber, özet, kaynağın tek olduğu; yalnız "Tümü" kitlesi ve son dakika kategorisi', () => {
  const m = mesaj(s(), v, now);
  assert.equal(m.notification.title, 'SON DAKİKA');
  assert.deepEqual(m.notification.body.split('\n'), [v.title, "Ağrı'nın Doğubayazıt ilçesinde bir yolcu otobüsü devrildi. Kazada 26 kişi yaralandı.", 'Bu bilgiyi şimdilik yalnız NTV verdi.']);
  assert.equal(m.condition, `'${require('../src/notify').topicFor('son-dakika')}' in topics && 'lvl_all' in topics`);
  assert.equal(m.topic, undefined);
  assert.deepEqual(gh.kimeOf(m), ['tumu']);
  assert.doesNotMatch(JSON.stringify(m), /⚡|\p{Extended_Pictographic}/u);
});

test('ilk bildirim engelleri: tek denetim, gece, günlük 3, 10 dakika, aynı olay', () => {
  const k = gh.kayit(mesaj(s(), v, now), { now, tur: 'son_dakika', ham: s().title, story: s() });
  const e = (ek = {}) => engel(ek.story || s(), { cift: true, st: { liste: [] }, gonderilen: [], now, k, ...ek });
  assert.equal(e(), '');
  assert.match(e({ cift: false }), /ikinci denetim/);
  assert.equal(e({ now: Date.parse('2026-12-26T23:30:00Z') }), 'gece');
  const g = (dk, ek = {}) => ({ id: `x${dk}`, at: now - dk * 60_000, b: `Başka olay ${dk}`, durum: 'dene', ...ek });
  assert.equal(e({ st: { liste: [g(30), g(60), g(90)] } }), 'günlük sınır');
  assert.equal(e({ st: { liste: [g(30), g(60), g(90, { engel: 'gece' })] } }), '', 'engellenen sayılmaz');
  assert.match(e({ st: { liste: [g(5)] } }), /10 dakika/);
  assert.match(e({ gonderilen: [{ id: 'z', at: now - 5 * 60_000, tur: 'son_dakika', kime: ['tumu'], a: 'Borsa günü yükselişle kapattı' }] }), /10 dakika/);
  assert.match(e({ st: { liste: [g(60, { b: v.title })] } }), /aynı olay/);
  assert.match(e({ gonderilen: [{ id: 'a', at: now - 60 * 60_000, tur: 'son_dakika', kime: ['tumu'], a: v.title, t: s().title }] }), /24 saat/);
});

test('ilk hakem: "cift" yalnız ücretli hakem açıkça onaylarsa', async () => {
  const { ilkHakem } = require('../src/ilk-bilgi');
  const generate = async () => ({ text: '{"acil":true,"neden":"x"}' });
  const aiCfg = { hibrit_editor: { hakem: true, openai: true } };
  const al = (p) => ilkHakem(null, s(), { aiCfg, now, generate, paidOnce: async () => p });
  assert.equal((await al({ status: 'ok', decision: 'accept' })).cift, true);
  assert.equal((await al({ status: 'ok', decision: 'reject' })).acil, false);
  for (const p of [{ status: 'budget_denied' }, { status: 'ok', decision: 'revise' }]) { const d = await al(p); assert.equal(d.acil, true); assert.equal(d.cift, undefined); }
});
