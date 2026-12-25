'use strict';

/** Güvenlik kuralları: uygulamanın gerçek yazımları geçer, geri kalanı reddedilir (emülatör REST'i, kimliksiz istemci). */
const test = require('node:test');
const assert = require('node:assert/strict');

const H = process.env.FIRESTORE_EMULATOR_HOST;
const skip = !H && 'FIRESTORE_EMULATOR_HOST tanımlı değil';
const P = process.env.GCLOUD_PROJECT || 'demo-test';
const kok = `projects/${P}/databases/(default)/documents`;
const JETON = `cXyZ_12-ab:APA91b${'A'.repeat(130)}`;
const ID = 'a'.repeat(32);

const v = (x) => (typeof x === 'string' ? { stringValue: x } : typeof x === 'boolean' ? { booleanValue: x } : typeof x === 'number' ? (Number.isInteger(x) ? { integerValue: String(x) } : { doubleValue: x })
  : Array.isArray(x) ? { arrayValue: { values: x.map(v) } } : { mapValue: { fields: alan(x) } });
const alan = (o) => Object.fromEntries(Object.entries(o).map(([k, x]) => [k, v(x)]));
/** İstemci gibi yazar; sunucu saati ve artış SDK'daki gibi dönüşümle gider. */
async function yaz(yol, veri, { saat = false, artis = 0, maske, sahip = false } = {}) {
  const w = { update: { name: `${kok}/${yol}`, fields: alan(veri) } };
  if (maske) w.updateMask = { fieldPaths: maske };
  const t = [];
  if (saat) t.push({ fieldPath: 'updated', setToServerValue: 'REQUEST_TIME' });
  if (artis) t.push({ fieldPath: 'count', increment: { integerValue: String(artis) } });
  if (t.length) w.updateTransforms = t;
  const r = await fetch(`http://${H}/v1/${kok}:commit`, { method: 'POST', headers: { 'content-type': 'application/json', ...(sahip ? { authorization: 'Bearer owner' } : {}) }, body: JSON.stringify({ writes: [w] }) });
  return r.status;
}
const oku = async (yol) => (await fetch(`http://${H}/v1/${kok}/${yol}`)).status;
const sil = async (yol) => (await fetch(`http://${H}/v1/${kok}/${yol}`, { method: 'DELETE' })).status;
const sayac = (id, n) => yaz(`team_follows/${id}`, {}, { maske: [], artis: n });
const alarm = (alarms, ek = {}, o = {}) => yaz(`price_alarms/${o.id || ID}`, { token: JETON, alarms, ...ek }, { saat: true, ...o });
const A = { a: 'gram_gold', up: true, v: 3000 };

test('kurallar: takım takibi yalnız gerçek takım için, birer birer', { skip }, async () => {
  assert.equal(await yaz('football_teams/trabzonspor', { name: 'Trabzonspor' }, { sahip: true }), 200);
  assert.equal(await sayac('trabzonspor', 1), 200, 'ilk takip');
  assert.equal(await sayac('trabzonspor', 1), 200, 'ikinci takip');
  assert.equal(await sayac('trabzonspor', -1), 200, 'bırakma');
  assert.equal(await sayac('trabzonspor', 5), 403, 'toplu artış');
  assert.equal(await sayac('uydurma-takim', 1), 403, 'olmayan takım');
  assert.equal(await yaz('team_follows/trabzonspor', { count: 2, not: 'x' }), 403, 'fazla alan');
  assert.equal(await oku('team_follows/trabzonspor'), 403);
});

test('kurallar: fiyat alarmı — uygulamanın yazdığı biçim geçer', { skip }, async () => {
  assert.equal(await alarm([A]), 200);
  assert.equal(await alarm([A, { a: 'usdtry', up: false, v: 35.5 }, { a: 'eurtry', up: true, v: 40.25 }, { a: 'gold_oz', up: true, v: 2700 }, { ...A, v: 1 }, { ...A, v: 2 }]), 200, 'altı alarm');
  assert.equal(await oku(`price_alarms/${ID}`), 200);
  assert.equal(await sil(`price_alarms/${ID}`), 200);
});

test('kurallar: fiyat alarmı — bozuk ya da şişirilmiş kayıt reddedilir', { skip }, async () => {
  for (const [ad, dene] of Object.entries({
    'boş liste': () => alarm([]), 'yedi alarm': () => alarm(Array(7).fill(A)), 'bilinmeyen varlık': () => alarm([{ ...A, a: 'bitcoin' }]), 'sondaki bozuk': () => alarm([A, A, A, A, A, { ...A, v: 'x' }]),
    'eksi değer': () => alarm([{ ...A, v: -5 }]), 'fazla alan': () => alarm([{ ...A, z: 'x' }]), 'eksik alan': () => alarm([{ a: 'usdtry', v: 3 }]), 'belgede fazla alan': () => alarm([A], { not: 'x' }),
    'kısa jeton': () => alarm([A], { token: 'abc' }), 'jetonda boşluk': () => alarm([A], { token: `${JETON} x` }), 'saat yok': () => alarm([A], {}, { saat: false }), 'kötü kimlik': () => alarm([A], {}, { id: 'kisa' }),
  })) assert.equal(await dene(), 403, ad);
  assert.equal(await oku('price_alarms'), 403, 'liste');
});

test('kurallar: geri kalan her yer yazmaya, iç kayıtlar okumaya kapalı', { skip }, async () => {
  for (const y of ['articles/x', 'app_config/main', 'market/latest', 'football_teams/x', 'users/x', 'user_preferences/x', 'app_meta/ai', 'notify_state/x', 'baska/x']) assert.equal(await yaz(y, { a: 1 }), 403, y);
  for (const y of ['app_meta/social', 'notify_state/saglik', 'users/x', 'hibrit_butce/2026-12']) assert.equal(await oku(y), 403, y);
  for (const y of ['articles/yok', 'app_config/yok', 'market/yok', 'briefings/yok']) assert.equal(await oku(y), 404, `${y} okunabilir`);
});
