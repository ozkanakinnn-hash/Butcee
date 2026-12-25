'use strict';

// 25 Aralık: OpenAI ajanları (yedek yazar, denetçi, FLAŞ hakemi) + ücretsiz nöbetçi + haftalık karne. Aylık tavan 2 USD.
const test = require('node:test');
const assert = require('node:assert/strict');
const oe = require('../src/openai-editor');
const h = require('../src/hibrit-editor');
const nb = require('../src/nobetci');
const { flasMi } = require('../src/flas-hakemi');
const kr = require('../src/karne');
const sg = require('../src/saglik');

const NOW = Date.parse('2026-12-25T12:00:00Z');
const AY = 'hibrit_butce/2026-12';
function fakeDb(init = {}) {
  const docs = new Map(Object.entries(init));
  const ref = (p) => ({ path: p, get: async () => ({ exists: docs.has(p), data: () => docs.get(p) }), set: async (v, o) => { docs.set(p, o && o.merge ? { ...(docs.get(p) || {}), ...v } : v); } });
  let chain = Promise.resolve();
  return { docs, doc: ref, collection: () => ({ add: async () => {} }),
    runTransaction: (fn) => { const p = chain.then(() => fn({ get: (r) => r.get(), set: (r, v, o) => { r.set(v, o); } })); chain = p.catch(() => {}); return p; } };
}
const CFG = { hibrit_editor: { mode: 'off', openai: true, yedek: true, denetci: true, hakem: true } };
const yanit = (decision, value = '') => async () => ({ ok: true, status: 200, json: async () => ({ status: 'completed', usage: { input_tokens: 1000, output_tokens: 200 },
  output: [{ type: 'message', role: 'assistant', content: [{ type: 'output_text', text: JSON.stringify({ decision, value_json: value, gerekce: 'neden' }) }] }] }) });
const SRC = [{ id: 'a', title: 'Konya’da bina çöktü' }];
const denet = (n = 1) => ({ role: 'ozet', jobKey: `ozet:${n}`, purpose: 'review', ajan: 'denetci', sources: SRC, draft: { ozet: 'x' } });
const hakem = (n = 1) => ({ role: 'flas', jobKey: `flas:${n}`, purpose: 'judge', ajan: 'hakem', sources: SRC, draft: null });
const yazar = (n = 1) => ({ role: 'ozet', jobKey: `ozet:${n}`, purpose: 'fallback', yedek: true, sources: SRC, draft: null });
const o = (db, fetchImpl) => ({ aiCfg: CFG, now: NOW, apiKey: 'k', fetchImpl });
const yok = () => assert.fail('ücretli çağrı yapılmamalı');

test('ajan payları: toplam 1; ayrı defter; yalnız kendi görevi ve bayrağıyla', async () => {
  assert.equal(Object.values(oe.AJANLAR).reduce((t, a) => t + a.oran, 0), 1);
  const db = fakeDb();
  assert.equal((await oe.paidOnce(db, denet(), o(db, yanit('accept')))).status, 'ok');
  assert.equal((await oe.paidOnce(db, hakem(), o(db, yanit('reject')))).decision, 'reject');
  const b = db.docs.get(AY);
  assert.equal(b.spent_micros, 3300);
  assert.deepEqual(b.pay_spent, { denetci: 1650, hakem: 1650 });
  assert.deepEqual(b.pay_reserved, { denetci: 0, hakem: 0 });
  assert.equal(b.reserved_micros, 0);
  const kapali = { hibrit_editor: { ...CFG.hibrit_editor, denetci: false } };
  assert.equal((await oe.paidOnce(fakeDb(), denet(), { ...o(null, yok), aiCfg: kapali })).status, 'agent_disabled');
  assert.equal((await oe.paidOnce(fakeDb(), { ...denet(), purpose: 'fallback' }, o(null, yok))).status, 'agent_disabled');
  assert.equal((await oe.paidOnce(fakeDb(), { ...denet(), ajan: 'yazar' }, o(null, yok))).status, 'agent_disabled', 'yazar yalnız yedek yolundan');
});

test('bütçe: %80 dolunca denetçi ve hakem durur, yedek yazar sürer; 2 USD dolunca hepsi durur', async () => {
  const d80 = { [AY]: { spent_micros: 1_600_000 } };
  assert.equal((await oe.paidOnce(fakeDb(d80), denet(), o(null, yok))).status, 'saved_for_writer');
  assert.equal((await oe.paidOnce(fakeDb(d80), hakem(), o(null, yok))).status, 'saved_for_writer');
  assert.equal((await oe.paidOnce(fakeDb(d80), yazar(), o(null, yanit('revise', '{"ozet":"x"}')))).status, 'ok');
  const dolu = { [AY]: { spent_micros: 1_999_000 } };
  for (const q of [denet(), hakem(), yazar()]) assert.notEqual((await oe.paidOnce(fakeDb(dolu), q, o(null, yok))).status, 'ok');
  assert.equal((await oe.paidOnce(fakeDb({ [AY]: { spent_micros: 700_000, pay_spent: { denetci: 699_000 } } }), denet(), o(null, yok))).status, 'agent_budget');
  assert.equal((await oe.paidOnce(fakeDb({ [AY]: { spent_micros: 300_000, pay_spent: { hakem: 299_500 } } }), hakem(), o(null, yok))).status, 'agent_budget');
});

test('bütçe: ay boyunca bütün ajanlar en yoğun çalışsa da harcama + rezerv 2 USD\'yi geçmez', async () => {
  const db = fakeDb();
  const pahali = async () => { const r = await yanit('revise', '{"ozet":"x"}')(); const j = await r.json(); return { ...r, json: async () => ({ ...j, usage: { input_tokens: 700, output_tokens: 1200 } }) }; };
  let n = 0;
  for (let gun = 0; gun < 31; gun += 1) {
    const now = Date.parse('2026-12-01T06:00:00Z') + gun * 86_400_000;
    for (let i = 0; i < 40; i += 1) for (const q of [denet(n), hakem(n), yazar(n)]) { n += 1; await oe.paidOnce(db, { ...q, jobKey: `${q.jobKey}:${n}` }, { aiCfg: { hibrit_editor: { ...CFG.hibrit_editor, yedek_gunluk: 50 } }, now, apiKey: 'k', fetchImpl: q.ajan === 'hakem' ? yanit('accept') : pahali }); }
  }
  const b = db.docs.get(AY);
  assert.ok(b.spent_micros > 1_800_000, 'bütçe kullanılabildi');
  assert.ok(b.spent_micros + b.reserved_micros <= 2_000_000, `harcama ${b.spent_micros}`);
  assert.ok(b.pay_spent.denetci <= 700_000 && b.pay_spent.hakem <= 300_000);
  assert.ok(b.pay_spent.yazar >= 1_000_000, 'yazarın 1 doları korunur');
});

test('denetçi: yalnız öne çıkan haberde; düzeltir, reddeder; kural dışı düzeltmede ücretsiz taslak kalır; bütçe yoksa haber beklemez', async () => {
  const cag = (onemli, cevap) => h.hibritUygula({ db: null, aiCfg: CFG, role: 'ozet', jobKey: 'ozet:a', sources: SRC, freeValue: 'iyi metin', validate: (v) => v !== 'kopya', onemli, paidOnce: cevap });
  assert.equal(await cag(false, yok), null);
  let istek;
  const r = await cag(true, async (q) => { istek = q; return { status: 'ok', decision: 'revise', value: 'düzeltilmiş' }; });
  assert.equal(istek.purpose, 'review');
  assert.deepEqual([r.status, r.source, r.value, r.uygula], ['ready', 'openai', 'düzeltilmiş', true]);
  assert.deepEqual((({ status, value, reason }) => ({ status, value, reason }))(await cag(true, async () => ({ status: 'ok', decision: 'revise', value: 'kopya' }))), { status: 'ready', value: 'iyi metin', reason: 'review_invalid' });
  assert.equal((await cag(true, async () => ({ status: 'ok', decision: 'reject' }))).status, 'hold');
  const b = await cag(true, async () => ({ status: 'saved_for_writer' }));
  assert.deepEqual([b.status, b.value], ['ready', 'iyi metin']);
});

test('FLAŞ hakemi: önce OpenAI, olmazsa ücretsiz model, o da yoksa kural', async () => {
  const story = { id: 's', title: 'KAAN test uçuşunu tamamladı', source: 'AA', srcs: ['AA', 'NTV', 'TRT'], first_ms: NOW };
  assert.deepEqual(await flasMi(null, story, { aiCfg: CFG, now: NOW, paidOnce: async () => ({ status: 'ok', decision: 'reject', gerekce: 'test uçuşu' }), generate: yok }), { acil: false, kim: 'openai', neden: 'test uçuşu' });
  assert.equal((await flasMi(null, story, { aiCfg: CFG, now: NOW, paidOnce: async () => ({ status: 'agent_budget' }), generate: async () => ({ text: '{"acil":false,"neden":"x"}' }) })).kim, 'ucretsiz');
  assert.equal(await flasMi(null, story, { aiCfg: {}, now: NOW, paidOnce: yok, generate: async () => ({ text: '', error: 'kota' }) }), null);
});

test('nöbetçi: bozulan sağlayıcı 20 dk sona alınır, silinmez; kota korumamız arıza sayılmaz', () => {
  let st = {};
  const hata = [{ saglayici: 'groq', ok: false, ms: 100, hata: 'groq:llama-3.3-70b: HTTP 429 x', hataliModeller: nb.hataliModeller('groq:llama-3.3-70b: HTTP 429 x', 'groq') }, { saglayici: 'gemini', model: 'gemini:gemini-flash-latest', ok: true, ms: 900 }];
  for (let i = 0; i < 5; i += 1) st = nb.isle(st, hata, NOW + i * 1000);
  assert.deepEqual(nb.sirala(['groq', 'gemini'], st, NOW + 60_000), ['gemini', 'groq']);
  assert.deepEqual(nb.sirala(['groq', 'gemini'], st, NOW + 25 * 60_000), ['groq', 'gemini'], '20 dk sonra yeniden denenir');
  const g = Object.values(st.gunler['2026-12-25']);
  assert.deepEqual(g.find((x) => x.ad === 'groq:llama-3.3-70b'), { ad: 'groq:llama-3.3-70b', n: 5, hata: 5, ms: 0 });
  assert.equal(st.bos.length, 0);
  assert.match(nb.teshis(Array.from({ length: 5 }, (_, i) => ({ t: NOW + i, ok: true, ms: 30_000 })), NOW + 10), /yavaş/);
  let b = {};
  for (let i = 0; i < 6; i += 1) b = nb.isle(b, [{ saglayici: 'gemini', ok: false, hata: 'kota koruması: günlük pay' }], NOW + i);
  assert.deepEqual(nb.durum(b, NOW + 10), { kapali: [], bosArt: 6 });
});

test('nöbetçi üretimde: bozuk Groq atlanır, "sona" ile diğer model istenir; durum yazılır', async () => {
  const gem = require('../src/gemini');
  const db = fakeDb({ 'notify_state/nobetci': { saglayici: { groq: { kapali: NOW + 60_000, neden: 'x' } } } });
  const adresler = [];
  const fetchImpl = async (u) => { adresler.push(/groq/.test(u) ? 'groq' : 'gemini');
    return /groq/.test(u) ? { ok: true, status: 200, json: async () => ({ choices: [{ message: { content: '{"a":1}' } }] }) } : { ok: true, status: 200, json: async () => ({ candidates: [{ content: { parts: [{ text: '{"a":2}' }] } }] }) }; };
  const opt = { fetchImpl, apiKey: 'g', groqKey: 'q', json: true, now: NOW, config: { enabled: true, model: 'gemini-flash-latest' } };
  assert.match((await gem.generate('x', { ...opt, db })).model, /gemini/);
  assert.deepEqual(adresler, ['gemini']);
  assert.ok(db.docs.get('notify_state/nobetci').gunler['2026-12-25']);
  assert.match((await gem.generate('x', { ...opt })).model, /^groq:/);
  assert.match((await gem.generate('x', { ...opt, sona: 'groq' })).model, /gemini/);
});

test('sağlık: bütçe %80 ve %100 uyarısı seviye başına bir kez; ücretsiz modeller yazamayınca uyarı', () => {
  const s = (harcanan, ek = {}) => sg.checkHealth({ butce: { harcanan, limit: 2_000_000 }, yedekAcik: true, ...ek }, NOW).filter((p) => ['butce', 'yazar'].includes(p.key));
  assert.deepEqual(s(1_500_000), []);
  const a = sg.planAlerts({}, s(1_620_000), NOW);
  assert.match(a.text, /%81.*denetim durdu/);
  const b = sg.planAlerts(a.next, s(1_700_000), NOW + 7 * 3_600_000);
  assert.equal(b.text, '', 'aynı seviyede tekrar yok');
  const c = sg.planAlerts(b.next, s(1_995_000), NOW + 8 * 3_600_000);
  assert.match(c.text, /sınırı doldu/);
  assert.match(s(100, { bosArt: 3, nobetKapali: ['groq: x'] })[0].text, /Yedek yazar \(OpenAI\) devrede/);
  assert.match(s(1_995_000, { bosArt: 3 })[1].text, /sırada bekliyor/);
});

test('karne: pazartesi 10.00 TSİ sonrası bir kez; model hataları ve ajan harcaması', () => {
  const pzt = Date.parse('2026-12-28T07:05:00Z');
  assert.equal(kr.karneZamani({ now: pzt }), true);
  assert.equal(kr.karneZamani({ now: pzt, state: { gun: '2026-12-28' } }), false);
  assert.equal(kr.karneZamani({ now: NOW }), false);
  const k = kr.karne({ gunler: { '2026-12-25': { a: { ad: 'groq:x', n: 10, hata: 2, ms: 16_000 } }, '2026-12-01': { a: { ad: 'eski', n: 99 } } },
    isler: [{ ajan: 'hakem', status: 'ok', decision: 'reject', charged_micros: 1500 }, { mode: 'yedek', status: 'ok', decision: 'revise', charged_micros: 2500 }], butce: { spent_micros: 230_000 }, limit: 2_000_000 }, pzt);
  const t = kr.karneMetni(k);
  assert.match(t, /groq:x: 10 deneme, 2 hata, ort\. 2,0 sn/);
  assert.match(t, /FLAŞ hakemi: 1 iş, 1 FLAŞ geri çevrildi, 0,002 \$|0,001 \$/);
  assert.match(t, /Yedek yazar: 1 iş, 1 metin/);
  assert.match(t, /Bu ay harcanan: 0,23 \$ \/ 2,00 \$/);
  assert.doesNotMatch(t, /eski/);
});

test('ayar: denetçi ve hakem anahtarları', () => {
  const { parse } = require('../scripts/sosyal-ayar');
  assert.deepEqual(parse('hibrit_denetci=true, hibrit_hakem=true, hibrit_butce_usd=2'), { hibrit_denetci: true, hibrit_hakem: true, hibrit_butce_usd: 2 });
  assert.throws(() => parse('hibrit_butce_usd=3'));
  assert.throws(() => parse('hibrit_hakem=evet'));
});

test('madde onarımı: birebir eşleşen madde düzelir, bulunamayan sayı için madde çıkar, değişmiş metne dokunulmaz', async () => {
  const { noktaDuzelt } = require('../scripts/haber-duzelt');
  const d = { brief: { points: ['bin 7 firma', 'kişi tutuklandı', 'Sağlam'] } };
  const db = { doc: () => ({ get: async () => ({ data: () => d }), update: async (u) => { d.brief.points = u['brief.points']; } }) };
  assert.deepEqual(await noktaDuzelt(db, [{ id: 'a', eski: 'bin 7 firma', yeni: '2 bin 7 firma' }, { id: 'a', eski: 'kişi tutuklandı', yeni: null }, { id: 'a', eski: 'yok', yeni: 'x' }]), { duzeltilen: 1, cikarilan: 1, atlanan: 1 });
  assert.deepEqual(d.brief.points, ['2 bin 7 firma', 'Sağlam']);
});
