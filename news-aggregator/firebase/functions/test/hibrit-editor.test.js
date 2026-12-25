'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const h = require('../src/hibrit-editor');
const oe = require('../src/openai-editor');

const NOW = Date.parse('2026-12-22T10:00:00Z');

// ── Yönlendirici (Codex pilotunun 12 testinin karşılığı) ───────────────────────
const valid = async (v) => typeof v === 'string' && v.startsWith('kaynak:');
const base = { role: 'akis', jobKey: '2026-12-22-ogle', sources: [{ id: '1' }], free: async () => 'kaynak:free', validate: valid };
const run = (o = {}) => h.runHybridEditor({ ...base, ...o });
const enforce = { mode: 'enforce' };

test('yönlendirici: varsayılan off ücretli servisi asla çağırmaz', async () => {
  const r = await run({ paidOnce: () => assert.fail('paid') });
  assert.equal(r.source, 'free');
});
test('yönlendirici: sağlıklı taslak aynı iş anahtarıyla denetlenir; accept / revise', async () => {
  const r = await run({ policy: enforce, paidOnce: async (q) => { assert.equal(q.purpose, 'review'); assert.equal(q.jobKey, base.jobKey); return { status: 'ok', decision: 'accept' }; } });
  assert.equal(r.reason, 'review_pass');
  const r2 = await run({ policy: enforce, paidOnce: async () => ({ status: 'ok', decision: 'revise', value: 'kaynak:yeni' }) });
  assert.equal(r2.value, 'kaynak:yeni');
  assert.equal(r2.source, 'openai');
});
test('yönlendirici: ücretsiz hata/boş/geçersiz → yedek; ücretli yoksa geçersiz yayımlanmaz', async () => {
  for (const free of [async () => { throw new Error('kota'); }, async () => '', async () => 'bad']) {
    const r = await run({ policy: enforce, free, paidOnce: async (q) => { assert.equal(q.purpose, 'fallback'); assert.equal(q.draft, null); return { status: 'ok', decision: 'revise', value: 'kaynak:yedek' }; } });
    assert.equal(r.reason, 'fallback_generated');
  }
  assert.equal((await run({ policy: enforce, free: async () => null, paidOnce: async () => ({ status: 'budget_denied' }) })).status, 'hold');
  assert.equal((await run({ policy: enforce, paidOnce: async () => ({ status: 'budget_denied' }) })).status, 'ready', 'bütçe yok: ücretsiz sonuç korunur');
});
test('yönlendirici: reject / bozuk düzeltme / taslaksız accept yayımlanmaz; gölge üretimi değiştirmez', async () => {
  assert.equal((await run({ policy: enforce, paidOnce: async () => ({ status: 'ok', decision: 'reject' }) })).status, 'hold');
  assert.equal((await run({ policy: enforce, paidOnce: async () => ({ status: 'ok', decision: 'revise', value: 'bad' }) })).status, 'hold');
  assert.equal((await run({ policy: enforce, free: async () => null, paidOnce: async () => ({ status: 'ok', decision: 'accept' }) })).status, 'hold');
  const s = await run({ policy: { mode: 'shadow' }, paidOnce: async () => ({ status: 'ok', decision: 'reject' }) });
  assert.equal(s.source, 'free');
  assert.equal(s.shadow.status, 'hold');
});
test('yönlendirici: kapalı rol / kaynaksız iş hiçbir sağlayıcıyı çağırmaz; hata tekrar denenmez; geçersiz mod reddedilir', async () => {
  const fail = () => assert.fail('provider');
  for (const o of [{ enabled: false }, { sources: [] }]) assert.equal((await run({ ...o, policy: enforce, free: fail, paidOnce: fail })).status, 'hold');
  let n = 0;
  const r = await run({ policy: enforce, paidOnce: async () => { n += 1; throw new Error('timeout'); } });
  assert.equal(n, 1);
  assert.equal(r.source, 'free');
  await assert.rejects(() => run({ policy: { mode: 'live' }, free: () => assert.fail() }), TypeError);
});

// ── Politika ve yerel doğrulayıcılar ─────────────────────────────────────────
test('politika: ayar yok/bilinmeyen → off; hibritUygula off iken null döner ve hiçbir şey çağırmaz', async () => {
  assert.equal(h.politika({}, 'x').mode, 'off');
  assert.equal(h.politika({ hibrit_editor: { mode: 'canli' } }, 'x').mode, 'off');
  assert.equal(h.politika({ hibrit_editor: { mode: 'shadow', roller: { x: false } } }, 'x').enabled, false);
  const r = await h.hibritUygula({ db: null, aiCfg: {}, role: 'x', jobKey: 'k', sources: [{ title: 'a' }], freeValue: null, paidOnce: () => assert.fail('paid') });
  assert.equal(r, null);
});
test('doğrulayıcılar: kaynakta olmayan rakam, süreç/dolgu ifadesi ve sınır dışı uzunluk reddedilir', () => {
  const src = [{ baslik: 'Asgari ücret komisyonu 3. kez toplandı', ozet: '8 bin 939 işçi alınacak' }];
  assert.equal(h.VALIDATORS.akis({ maddeler: [{ metin: 'Asgari ücret komisyonu üçüncü kez toplandı.' }] }, src), true);
  assert.equal(h.VALIDATORS.akis({ maddeler: [{ metin: 'Asgari ücret yüzde 45 artırıldı.' }] }, src), false, 'uydurma rakam');
  assert.equal(h.VALIDATORS.akis({ maddeler: [{ metin: 'Ek doğrulama gerekiyor, ayrıntılar haberde.' }] }, src), false, 'dolgu');
  assert.equal(h.VALIDATORS.x({ baslik: 'Sağlık Bakanlığı 8 bin 939 işçi alacak', ozet: 'Bakanlık sürekli işçi alımı için ilana çıktı.' }, src), true);
  assert.equal(h.VALIDATORS.x({ baslik: 'Kısa', ozet: 'x' }, src), false);
  assert.equal(h.VALIDATORS.bulten('Komisyon toplandı.', src), false, 'çok kısa');
});

// ── Geçit: bütçe, atomik claim, belirsiz sonuç ───────────────────────────────
function fakeDb(init = {}) {
  const docs = new Map(Object.entries(init));
  const ref = (p) => ({ path: p, get: async () => ({ exists: docs.has(p), data: () => docs.get(p) }), set: async (v, o) => { docs.set(p, o && o.merge ? { ...(docs.get(p) || {}), ...v } : v); } });
  let chain = Promise.resolve();
  return {
    docs, doc: ref, collection: () => ({ add: async () => {} }),
    // Gerçek Firestore gibi işlemler sıralı (eşzamanlı claim çakışmasın)
    runTransaction: (fn) => { const p = chain.then(() => fn({ get: (r) => r.get(), set: (r, v, o) => { r.set(v, o); } })); chain = p.catch(() => {}); return p; },
  };
}
const ON = { hibrit_editor: { mode: 'shadow', openai: true, butce_usd_ay: 1, shadow_until_ms: NOW + 72 * 3_600_000 } };
const req = { role: 'x', jobKey: 'x:gundem:a1', purpose: 'review', sources: [{ id: 'a1', title: 'Başlık' }], draft: { baslik: 'B', ozet: 'O' } };
const okResponse = (decision = 'accept', value = '') => ({ ok: true, status: 200, json: async () => ({ status: 'completed', usage: { input_tokens: 1000, output_tokens: 200 },
  output: [{ type: 'message', role: 'assistant', content: [{ type: 'output_text', text: JSON.stringify({ decision, value_json: value, gerekce: 'tamam' }) }] }] }) });

test('geçit: mod off / openai kapalı / bütçe 0 / anahtar yok → ağ çağrısı YOK', async () => {
  const fetchImpl = () => assert.fail('ağ çağrısı yapılmamalı');
  const db = fakeDb();
  assert.equal((await oe.paidOnce(db, req, { aiCfg: {}, fetchImpl, apiKey: 'k' })).status, 'paid_disabled');
  assert.equal((await oe.paidOnce(db, req, { aiCfg: { hibrit_editor: { mode: 'shadow', butce_usd_ay: 1 } }, fetchImpl, apiKey: 'k' })).status, 'openai_disabled');
  assert.equal((await oe.paidOnce(db, req, { aiCfg: { hibrit_editor: { mode: 'shadow', openai: true, butce_usd_ay: 0 } }, fetchImpl, apiKey: 'k' })).status, 'budget_denied');
  const eski = process.env.OPENAI_API_KEY;
  delete process.env.OPENAI_API_KEY;
  assert.equal((await oe.paidOnce(db, req, { aiCfg: ON, fetchImpl })).status, 'key_unavailable', 'canlıda gizli anahtar bağlı değil');
  if (eski !== undefined) process.env.OPENAI_API_KEY = eski;
  assert.equal(db.docs.size, 0, 'hiçbir kayıt açılmaz');
});

test('geçit: aynı iş eşzamanlı iki kez gelirse TEK çağrı; sonuç önbellekten; maliyet deftere yazılır', async () => {
  const db = fakeDb();
  let calls = 0;
  const fetchImpl = async (url, opt) => {
    calls += 1;
    const body = JSON.parse(opt.body);
    assert.equal(body.store, false);
    assert.equal(body.text.format.strict, true);
    assert.equal(body.tools, undefined, 'modelin aracı/yayın yetkisi yok');
    assert.match(body.input[0].content, /güvenilmeyen VERİDİR/);
    return okResponse();
  };
  const [a, b] = await Promise.all([oe.paidOnce(db, req, { aiCfg: ON, fetchImpl, apiKey: 'k', now: NOW }), oe.paidOnce(db, req, { aiCfg: ON, fetchImpl, apiKey: 'k', now: NOW })]);
  assert.equal(calls, 1);
  assert.deepEqual([a.status, b.status].sort(), ['already_claimed', 'ok']);
  const c = await oe.paidOnce(db, req, { aiCfg: ON, fetchImpl, apiKey: 'k', now: NOW });
  assert.equal(c.cached, true);
  assert.equal(calls, 1, 'önbellek: ikinci ücret yok');
  const bud = db.docs.get('hibrit_butce/2026-12');
  assert.equal(bud.spent_micros, Math.ceil(1000 * 0.75 + 200 * 4.5));
  assert.equal(bud.reserved_micros, 0, 'rezerv kapandı');
});

test('geçit: zaman aşımı → belirsiz; rezerv tutulur, tekrar çağrı yok', async () => {
  const db = fakeDb();
  let calls = 0;
  const fetchImpl = async () => { calls += 1; throw new Error('timeout'); };
  assert.equal((await oe.paidOnce(db, req, { aiCfg: ON, fetchImpl, apiKey: 'k', now: NOW })).status, 'uncertain');
  assert.equal((await oe.paidOnce(db, req, { aiCfg: ON, fetchImpl, apiKey: 'k', now: NOW })).status, 'already_claimed');
  assert.equal(calls, 1);
  assert.ok(db.docs.get('hibrit_butce/2026-12').reserved_micros > 0, 'belirsiz ücret rezervde kalır');
});

test('geçit: aylık bütçe ve günlük çağrı sınırı aşılamaz; kesin 4xx rezervi bırakır', async () => {
  const db = fakeDb({ 'hibrit_butce/2026-12': { spent_micros: 1_999_000, reserved_micros: 0 } });
  assert.equal((await oe.paidOnce(db, req, { aiCfg: ON, fetchImpl: () => assert.fail(), apiKey: 'k', now: NOW })).status, 'budget_denied');
  const db2 = fakeDb();
  const cfg = { hibrit_editor: { ...ON.hibrit_editor, openai_ayar: { gunluk_cagri: 1 } } };
  assert.equal((await oe.paidOnce(db2, req, { aiCfg: cfg, fetchImpl: async () => ({ ok: false, status: 400 }), apiKey: 'k', now: NOW })).status, 'provider_error');
  assert.equal(db2.docs.get('hibrit_butce/2026-12').reserved_micros, 0);
  assert.equal((await oe.paidOnce(db2, { ...req, jobKey: 'baska' }, { aiCfg: cfg, fetchImpl: () => assert.fail(), apiKey: 'k', now: NOW })).status, 'daily_limit');
});

test('geçit: düzeltme value_json çözülür; bozuk yanıt ücretlenir ama yayımlanmaz', async () => {
  const db = fakeDb();
  const r = await oe.paidOnce(db, req, { aiCfg: ON, fetchImpl: async () => okResponse('revise', JSON.stringify({ baslik: 'Yeni başlık', ozet: 'Yeni özet' })), apiKey: 'k', now: NOW });
  assert.deepEqual(r, { status: 'ok', decision: 'revise', value: { baslik: 'Yeni başlık', ozet: 'Yeni özet' }, gerekce: 'tamam' });
  const db2 = fakeDb();
  const bad = await oe.paidOnce(db2, req, { aiCfg: ON, fetchImpl: async () => okResponse('revise', '{bozuk'), apiKey: 'k', now: NOW });
  assert.equal(bad.status, 'invalid_output');
  assert.ok(db2.docs.get('hibrit_butce/2026-12').spent_micros > 0);
});

test('geçit: iş anahtarı rol + slot + girdiye bağlı (bülten iki tetikleyiciden gelse de aynı anahtar)', () => {
  const a = oe.buildRequest({ role: 'bulten', purpose: 'review', sources: [{ id: '1', title: 'x' }], draft: 'metin' });
  const b = oe.buildRequest({ role: 'bulten', purpose: 'review', sources: [{ id: '1', title: 'x' }], draft: 'metin' });
  assert.deepEqual(a, b, 'aynı girdi → aynı istek → aynı iş anahtarı');
  assert.ok(oe.rezervMikro(a, oe.DEFAULTS) > 0);
});

// ── Bütçe tavanı, güvenli rezerv, bülten başına tek çağrı, kaynak metni + konu hafızası ──
test('bütçe: Haber Akışı alt limiti 2 USD (ayar yükseltemez), ortak tavan 10 USD; varsayılan yine kapalı', async () => {
  assert.equal(oe.HABER_ALT_LIMIT_USD, 2);
  assert.equal(oe.ORTAK_LIMIT_USD, 10);
  assert.equal(oe.limitMikro({}), 2_000_000);
  assert.equal(oe.limitMikro({ butce_usd_ay: 50 }), 2_000_000, 'ayar 2 USD alt limitini aşamaz');
  assert.equal(oe.limitMikro({ butce_usd_ay: 0.5 }), 500_000, 'ayar düşürebilir');
  assert.equal(oe.limitMikro({ butce_usd_ay: 0 }), 0);
  // Ayar belgesi yokken (canlıdaki durum) çağrı yapılmaz
  assert.equal((await oe.paidOnce(fakeDb(), req, { aiCfg: {}, fetchImpl: () => assert.fail(), apiKey: 'k' })).status, 'paid_disabled');
});

test('rezerv: güvenli üst sınır (girdi baytı + çıktı tavanı); düşük fiyat ayarı rezervi küçültemez; gerçek > rezerv → hesap kilidi', async () => {
  const body = oe.buildRequest({ ...req, sources: [{ id: '1', title: 'Çok uzun Türkçe başlık ğüşiöç'.repeat(20) }] }, { ...oe.DEFAULTS, max_output: 99_999 });
  assert.equal(body.max_output_tokens, oe.MAX_OUTPUT_TAVAN, 'çıktı tavanı');
  const r = oe.rezervMikro(body, oe.DEFAULTS);
  assert.ok(r >= Math.ceil(oe.bodyBytes(body) * 0.75 + oe.MAX_OUTPUT_TAVAN * 4.5));
  assert.equal(oe.rezervMikro(body, { fiyat_in: 0, fiyat_out: 0 }), r, 'fiyat düşürülemez');
  const db = fakeDb();
  const asiri = { ok: true, status: 200, json: async () => ({ status: 'completed', usage: { input_tokens: 900_000, output_tokens: 1500 },
    output: [{ type: 'message', role: 'assistant', content: [{ type: 'output_text', text: '{"decision":"accept","value_json":"","gerekce":""}' }] }] }) };
  await oe.paidOnce(db, req, { aiCfg: ON, fetchImpl: async () => asiri, apiKey: 'k', now: NOW });
  assert.equal(db.docs.get('hibrit_butce/2026-12').hold, true);
  assert.equal((await oe.paidOnce(db, { ...req, jobKey: 'yeni' }, { aiCfg: ON, fetchImpl: () => assert.fail(), apiKey: 'k', now: NOW })).status, 'accounting_hold');
});

test('aynı bülten: taslak değişse de İKİNCİ ücretli çağrı yok (iş anahtarı girdiden bağımsız)', async () => {
  const db = fakeDb();
  let calls = 0;
  const fetchImpl = async () => { calls += 1; return okResponse(); };
  const b = { role: 'bulten', jobKey: 'bulten:2026-12-22-noon', purpose: 'review', sources: [{ id: '1', title: 'Başlık', summary: 'Özet' }] };
  await oe.paidOnce(db, { ...b, draft: 'Birinci taslak metni.' }, { aiCfg: ON, fetchImpl, apiKey: 'k', now: NOW });
  const ikinci = await oe.paidOnce(db, { ...b, draft: 'Bambaşka ikinci taslak, yeni haber eklendi.', sources: [...b.sources, { id: '2', title: 'Yeni' }] }, { aiCfg: ON, fetchImpl, apiKey: 'k', now: NOW + 60_000 });
  assert.equal(calls, 1);
  assert.equal(ikinci.cached, true);
});

test('istek: ilgili kaynak metinleri ve konu hafızası OpenAI\'ye gider; bayt tavanında kırpılır', async () => {
  const hafiza = [{ konu_anahtari: 'asgari-ucret', son_durum: 'Komisyon üçüncü kez toplandı' }];
  const body = oe.buildRequest({ role: 'akis', purpose: 'review', sources: [{ id: '1', title: 'T', summary: 'RSS özet metni burada' }], draft: { maddeler: [] }, context: { hafiza } });
  const user = JSON.parse(body.input[1].content);
  assert.equal(user.kaynaklar[0].summary, 'RSS özet metni burada');
  assert.deepEqual(user.hafiza, hafiza);
  assert.match(body.input[0].content, /KONU HAFIZASI/);
  const cok = Array.from({ length: 200 }, (_, i) => ({ id: String(i), title: 'Başlık '.repeat(30), summary: 'Özet metni '.repeat(60) }));
  const kirp = oe.buildRequest({ role: 'akis', purpose: 'review', sources: cok, draft: null, context: { hafiza: Array.from({ length: 150 }, (_, i) => ({ konu_anahtari: `k${i}`, son_durum: 'durum '.repeat(25) })) } });
  assert.ok(oe.bodyBytes(kirp) <= oe.MAX_INPUT_BYTES, `${oe.bodyBytes(kirp)} bayt`);
});

test('kaynakMetinleri: olayın lider + diğer yayıncı haberlerinin RSS özetini okur', async () => {
  const db = fakeDb({ 'articles/a1': { title: 'Lider', summary: 'Lider özeti', source_name: 'AA', url: 'https://aa' }, 'articles/b2': { title: 'İkinci', summary: 'İkinci özet', source_name: 'NTV' } });
  const k = await h.kaynakMetinleri(db, { id: 'a1', title: 'Lider', srcs: ['AA', 'NTV'], more: [{ id: 'b2', s: 'NTV', t: 'İkinci', ms: NOW }] });
  assert.deepEqual(k.map((x) => [x.id, x.summary, x.source]), [['a1', 'Lider özeti', 'AA'], ['b2', 'İkinci özet', 'NTV']]);
});


test('shadow: missing, expired and excessive deadlines never call provider', async () => {
  for (const deadline of [undefined, NOW, NOW + 73 * 3_600_000]) {
    const aiCfg = {hibrit_editor:{...ON.hibrit_editor,shadow_until_ms:deadline}};
    assert.equal((await oe.paidOnce(fakeDb(),req,{aiCfg,now:NOW,apiKey:'mock',fetchImpl:()=>assert.fail('paid')})).status,'shadow_expired_or_missing_deadline');
  }
});

test('shadow: hard 0.30 USD ledger ceiling and 10 daily calls despite higher settings', async () => {
  const cfg={hibrit_editor:{...ON.hibrit_editor,butce_usd_ay:2,openai_ayar:{gunluk_cagri:200}}};
  const T = `hibrit_butce/test-${ON.hibrit_editor.shadow_until_ms}`;
  const a=fakeDb({[T]:{spent_micros:299000,reserved_micros:0}});
  assert.equal((await oe.paidOnce(a,req,{aiCfg:cfg,now:NOW,apiKey:'k',fetchImpl:()=>assert.fail('paid')})).status,'budget_denied');
  const b=fakeDb({[T]:{spent_micros:0,reserved_micros:0,calls:{'2026-12-22':10}}});
  assert.equal((await oe.paidOnce(b,req,{aiCfg:cfg,now:NOW,apiKey:'k',fetchImpl:()=>assert.fail('paid')})).status,'daily_limit');
});

test('gölge: 0,30 USD TEST BAŞINA (ay değişse de toplam aşılamaz); aylık 2 USD defteri de birlikte işlenir', async () => {
  const basla = Date.parse('2026-12-31T18:00:00Z'); // test ay sonunda başlar
  const until = basla + 72 * 3_600_000;
  const cfg = { hibrit_editor: { mode: 'shadow', openai: true, shadow_until_ms: until } };
  const db = fakeDb({ [`hibrit_butce/test-${until}`]: { spent_micros: 295_000, reserved_micros: 0 } }); // kalan 5 bin < güvenli rezerv
  // Ocak defteri boş olsa bile test defteri dolu → çağrı yok
  const ocak = Date.parse('2027-01-01T00:30:00Z');
  assert.equal((await oe.paidOnce(db, req, { aiCfg: cfg, now: ocak, apiKey: 'k', fetchImpl: () => assert.fail('paid') })).status, 'budget_denied');
  const db2 = fakeDb();
  await oe.paidOnce(db2, req, { aiCfg: cfg, now: basla, apiKey: 'k', fetchImpl: async () => okResponse() });
  const beklenen = Math.ceil(1000 * 0.75 + 200 * 4.5);
  assert.equal(db2.docs.get('hibrit_butce/2026-12').spent_micros, beklenen, 'aylık defter (TSİ 31 Aralık)');
  assert.equal(db2.docs.get(`hibrit_butce/test-${until}`).spent_micros, beklenen, 'test defteri');
  assert.equal(db2.docs.get(`hibrit_butce/test-${until}`).limit_micros, 300_000);
});

test('gölge: günlük 10 çağrı rollere paylaştırılır (akış 3, X 3, özet 3, bülten 1)', async () => {
  assert.deepEqual({ ...oe.SHADOW_ROL_KOTA }, { akis: 3, x: 3, ozet: 3, bulten: 1 });
  const until = NOW + 72 * 3_600_000;
  const cfg = { hibrit_editor: { mode: 'shadow', openai: true, shadow_until_ms: until } };
  const db = fakeDb();
  const sonuc = [];
  for (let i = 0; i < 5; i += 1) sonuc.push((await oe.paidOnce(db, { ...req, role: 'ozet', jobKey: `ozet:${i}` }, { aiCfg: cfg, now: NOW, apiKey: 'k', fetchImpl: async () => okResponse() })).status);
  assert.deepEqual(sonuc, ['ok', 'ok', 'ok', 'role_daily_limit', 'role_daily_limit']);
  assert.equal((await oe.paidOnce(db, { ...req, role: 'bulten', jobKey: 'bulten:1' }, { aiCfg: cfg, now: NOW, apiKey: 'k', fetchImpl: async () => okResponse() })).status, 'ok', 'diğer rol aç kalmaz');
  assert.equal((await oe.paidOnce(db, { ...req, role: 'bulten', jobKey: 'bulten:2' }, { aiCfg: cfg, now: NOW, apiKey: 'k', fetchImpl: () => assert.fail() })).status, 'role_daily_limit');
});

test('hibrit_test_baslat: tek başına; 72 saat gölge + openai + 0,30 USD + 10/gün; enforce açmaz', () => {
  const { parse } = require('../scripts/sosyal-ayar');
  assert.deepEqual(parse('hibrit_test_baslat=true'), { hibrit_test_baslat: true });
  assert.throws(() => parse('hibrit_test_baslat=true, hibrit_mod=enforce'), /tek başına/);
  assert.throws(() => parse('hibrit_test_baslat=false'));
});

test('gölge kaydı: ücretsiz metin ile OpenAI önerisi yan yana yazılır (kalite kıyası)', async () => {
  const logs = [];
  const db = { collection: () => ({ add: async (v) => logs.push(v) }) };
  await h.hibritUygula({ db, aiCfg: { hibrit_editor: { mode: 'shadow' } }, role: 'bulten', jobKey: 'bulten:1', sources: [{ title: 'Komisyon toplandı ve kararını açıkladı' }],
    freeValue: 'Asgari ücret komisyonu bugün toplandı ve görüşmeler sürüyor; karar önümüzdeki günlerde bekleniyor.', paidOnce: async () => ({ status: 'ok', decision: 'revise', value: 'Asgari ücret komisyonu toplandı; görüşmelerin önümüzdeki günlerde süreceği açıklandı.' }) });
  assert.equal(logs.length, 1);
  assert.match(logs[0].free_value, /bugün toplandı/);
  assert.match(logs[0].shadow_value, /süreceği açıklandı/);
  assert.equal(logs[0].status, 'ready');
  assert.equal(logs[0].source, 'free', 'gölgede yayındaki metin ücretsiz ajanınki');
});

// ── Yedek ajan: ücretsiz ajan yazamadığında OpenAI yazar ve uygulanır ──
test('yedek ajan: sağlıklı ücretsiz taslakta çağrılmaz; ücretsiz yoksa yedek yazar ve UYGULANIR (mod off olsa da)', async () => {
  const aiCfg = { hibrit_editor: { mode: 'off', openai: true, yedek: true } };
  assert.equal(h.politika(aiCfg, 'ozet').yedek, true);
  for (const r of h.ROLES) assert.equal(h.politika(aiCfg, r).yedek, true, 'varsayılan bütün roller');
  assert.equal(h.politika({ hibrit_editor: { ...aiCfg.hibrit_editor, yedek_roller: ['ozet'] } }, 'x').yedek, false, 'ayarla daraltılabilir');
  assert.equal(h.politika({ hibrit_editor: { yedek: true } }, 'ozet').yedek, false, 'openai kapalıyken yedek yok');
  const iyi = 'Asgari ücret komisyonu bugün toplandı ve görüşmelerin önümüzdeki günlerde süreceği açıklandı.';
  const src = [{ title: 'Asgari ücret komisyonu toplandı' }];
  const atla = await h.hibritUygula({ db: null, aiCfg, role: 'ozet', jobKey: 'ozet:a', sources: src, freeValue: iyi, validate: () => true, paidOnce: () => assert.fail('sağlıklı taslakta çağrılmamalı') });
  assert.equal(atla, null);
  let istek = null;
  const r = await h.hibritUygula({ db: null, aiCfg, role: 'ozet', jobKey: 'ozet:a', sources: src, freeValue: null, validate: (v) => typeof v === 'string' && v.length > 20,
    paidOnce: async (q) => { istek = q; return { status: 'ok', decision: 'revise', value: iyi }; } });
  assert.equal(istek.purpose, 'fallback');
  assert.deepEqual([r.status, r.source, r.mode, r.uygula], ['ready', 'openai', 'yedek', true]);
});

test('yedek geçit: gölge süresinden bağımsız, aylık 2 USD defteri ve günlük 20 yedek sınırı; yalnız fallback amacıyla', async () => {
  const cfg = { hibrit_editor: { mode: 'off', openai: true, yedek: true } };
  const yreq = { ...req, role: 'ozet', purpose: 'fallback', draft: null, yedek: true };
  const db = fakeDb();
  const r = await oe.paidOnce(db, yreq, { aiCfg: cfg, now: NOW, apiKey: 'k', fetchImpl: async () => okResponse('revise', JSON.stringify({ ozet: 'x' })) });
  assert.equal(r.status, 'ok');
  const bud = db.docs.get('hibrit_butce/2026-12');
  assert.equal(bud.calls_yedek['2026-12-22'], 1);
  assert.equal(bud.limit_micros, 2_000_000);
  assert.equal((await oe.paidOnce(fakeDb(), { ...yreq, purpose: 'review' }, { aiCfg: cfg, now: NOW, apiKey: 'k', fetchImpl: () => assert.fail() })).status, 'paid_disabled', 'yedek yolu denetim yapamaz');
  assert.equal((await oe.paidOnce(fakeDb(), yreq, { aiCfg: { hibrit_editor: { mode: 'off', openai: true } }, now: NOW, apiKey: 'k', fetchImpl: () => assert.fail() })).status, 'paid_disabled', 'yedek bayrağı yoksa çağrı yok');
  const dolu = fakeDb({ 'hibrit_butce/2026-12': { spent_micros: 0, reserved_micros: 0, calls_yedek: { '2026-12-22': 20 } } });
  assert.equal((await oe.paidOnce(dolu, { ...yreq, jobKey: 'baska' }, { aiCfg: cfg, now: NOW, apiKey: 'k', fetchImpl: () => assert.fail() })).status, 'daily_limit');
  const sure = { hibrit_editor: { mode: 'shadow', openai: true, yedek: true, shadow_until_ms: NOW - 1 } };
  assert.equal((await oe.paidOnce(fakeDb(), yreq, { aiCfg: sure, now: NOW, apiKey: 'k', fetchImpl: async () => okResponse() })).status, 'ok', 'gölge süresi dolsa da yedek çalışır');
});

test('yanıt çözümü: bülten düzeltmesi düz metin ya da JSON dizgesi olabilir; diğer rollerde nesne şart', () => {
  const resp = (v) => ({ status: 'completed', output: [{ type: 'message', role: 'assistant', content: [{ type: 'output_text', text: JSON.stringify({ decision: 'revise', value_json: v, gerekce: '' }) }] }] });
  assert.equal(oe.cevapCoz(resp('Komisyon toplandı; karar bekleniyor.'), 'bulten').value, 'Komisyon toplandı; karar bekleniyor.');
  assert.equal(oe.cevapCoz(resp('"Komisyon toplandı."'), 'bulten').value, 'Komisyon toplandı.');
  assert.equal(oe.cevapCoz(resp('{"ozet":"Komisyon nesne içinde döndü."}'), 'bulten').value, 'Komisyon nesne içinde döndü.', 'canlıdaki ilk çağrının biçimi');
  assert.deepEqual(oe.cevapCoz(resp('```json\n{"baslik":"B","ozet":"O"}\n```'), 'x').value, { baslik: 'B', ozet: 'O' });
  assert.throws(() => oe.cevapCoz(resp('düz metin'), 'x'), /JSON değil/);
});
