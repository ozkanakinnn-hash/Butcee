'use strict';

/**
 * X yazı dizisi taslağı (src/flood.js) — tek konu, okutan kurgu, yorum/beğeni çağrısıyla kapanış, tek yazısız görsel.
 */
const test = require('node:test');
const assert = require('node:assert/strict');
const f = require('../src/flood');
const { storyTokens } = require('../src/importance');

const NOW = Date.parse('2026-12-04T17:30:00Z'); // 20:30 TSİ
const story = (id, title, { srcs = ['AA', 'NTV', 'CNN Türk', 'Habertürk'], cat = 'gundem', br = false, sum = '', more = [] } = {}) => ({
  id, title, sum, cat, br, srcs, more, t: storyTokens(title), url: `https://x/${id}`, source: srcs[0],
  first_ms: NOW - 60 * 60_000, last_ms: NOW - 10 * 60_000, seen: srcs.map(() => NOW - 30 * 60_000),
});

const STORIES = [
  story('siber', "Avustralya'da büyük perakende şirketine siber saldırı: 14 milyondan fazla kişinin verileri sızdırıldı", {
    cat: 'dunya', srcs: ['AA', 'NTV', 'BBC Türkçe', 'DW'],
    more: [{ id: 's2', s: 'NTV', t: 'Dev zincirin müşteri verileri ele geçirildi' }, { id: 's3', s: 'DW', t: 'Saldırganlar fidye talep etti' }],
  }),
  story('deprem', "Çorum'da 5,5 büyüklüğünde deprem", { br: true, srcs: ['AA', 'AFAD', 'NTV', 'CNN Türk', 'TRT Haber', 'Sözcü'] }),
  story('hava', 'Hafta sonu hava nasıl olacak?', { srcs: ['AA', 'NTV', 'TRT Haber', 'Sözcü'] }),
  story('tek', 'Belediye meclisi toplandı', { srcs: ['Yerel Gazete'] }),
];

const AI = {
  secilen_id: 'siber',
  neden: 'Milyonlarca kişiyi ilgilendiren, anlatacak yanı çok',
  gonderiler: [
    "Bir alışveriş zincirinden 14 milyondan fazla kişinin bilgisi çalındı. Avustralya'da yaşanan bu olay, verilerimizin ne kadar güvende olduğu sorusunu yeniden gündeme taşıdı. Peki ne oldu?",
    'Saldırı ülkenin en büyük perakende şirketlerinden birini hedef aldı. Yayıncılara göre ele geçirilen kayıtlar arasında müşteri iletişim bilgileri bulunuyor. https://haber-68a3c.web.app 🚨',
    'DW\'nin aktardığına göre saldırganlar şirketten fidye talep etti. Bu, son yıllarda sık görülen bir yöntem: veriyi kilitle ya da sızdır, sonra para iste!',
    'Peki bu neden önemli? Sızan bilgiler dolandırıcılık mesajlarında kullanılabiliyor. Uzmanlar böyle dönemlerde bilinmeyen bağlantılara karşı dikkatli olunmasını öneriyor.',
    `Şirket soruşturmanın sürdüğünü açıkladı. ${'Yetkililer etkilenen müşterilerle tek tek iletişime geçileceğini bildirdi. '.repeat(4)}`,
  ],
  kapanis: 'Sizce şirketler kişisel verilerimizi korumak için yeterli önlemi alıyor mu? Düşüncelerinizi yorumlarda paylaşın.',
  etiketler: ['#siber', '#veri', '#Avustralya', '#FenerbahçeGalatasaray'],
  gorsel: 'flat editorial illustration of a giant padlock cracking open over a shopping cart, data particles flying, navy and teal',
};

test('1) X karakter sayımı: Türkçe 1, emoji 2, bağlantı 23', () => {
  assert.equal(f.xLength('çğışöü'), 6);
  assert.equal(f.xLength('🚨'), 2);
  assert.equal(f.xLength('https://ornek.com/cok/uzun/bir/adres/123456789'), 23);
});

test('2) adaylar: en az 2 yayıncı, hava tahmini / tek kaynak yok; diğer yayıncı başlıkları eklenir', () => {
  const t = f.pickTopics(STORIES, { now: NOW });
  const ids = t.map((x) => x.id);
  assert.ok(ids.includes('siber') && ids.includes('deprem'));
  assert.ok(!ids.includes('hava') && !ids.includes('tek'));
  assert.equal(t.find((x) => x.id === 'siber').others.length, 2);
});

test('3) istem: tek konu, kanca, yeni bilgi, kapanışta yorum çağrısı, yazısız görsel tarifi, adres yasağı', () => {
  const p = f.buildPrompt(f.pickTopics(STORIES, { now: NOW }), { now: NOW });
  for (const re of [/TEK konuyu seç/, /KANCA/, /YENİ bir bilgi/, /yoruma ve beğeniye davet/, /Pixabay.*kişisiz|kişisiz/, /Bağlantı\/adres YAZMA/, /VERİDİR/, /etkileşim malzemesi yapma/]) assert.match(p, re);
  assert.match(p, /Dev zincirin müşteri verileri ele geçirildi/, 'diğer yayıncıların başlıkları veride');
});

test('4) dizi: tek konu, numaralı, ≤280, adres/emoji/ünlem yok, etiket yalnız son gönderide', () => {
  const r = f.finalizeThread(AI, f.pickTopics(STORIES, { now: NOW }));
  assert.equal(r.topic.id, 'siber');
  assert.equal(r.tweets.length, 6);
  for (const t of r.tweets) {
    assert.ok(t.len <= 280, `${t.n}: ${t.len}`);
    assert.ok(!/https?:|web\.app|www\./i.test(t.text));
    assert.ok(!/\p{Extended_Pictographic}/u.test(t.text));
    assert.ok(!t.text.includes('!'));
    assert.match(t.text, new RegExp(`^${t.n}/6 `));
  }
  assert.match(r.tweets[r.tweets.length - 1].text, /#siber/, 'etiketler sonda');
  assert.ok(r.tweets.slice(0, -1).every((t) => !/#\p{L}/u.test(t.text)), 'diğer gönderilerde etiket yok');
  assert.ok(r.tweets[4].shortened, 'uzun gönderi kelime sınırında kısaltılır');
  assert.match(r.tweets[5].text, /Sizce .*\?/, 'kapanış soru ile biter');
  assert.equal(r.checks.kapanis_davet, true);
  assert.match(r.image, /padlock/);
});

test('5) etiketler: konuya özgü olanlar kalır, alakasız atılır, en fazla 3', () => {
  const r = f.finalizeThread(AI, f.pickTopics(STORIES, { now: NOW }));
  assert.ok(r.tags.includes('#siber') && r.tags.includes('#Avustralya'));
  assert.ok(!r.tags.includes('#FenerbahçeGalatasaray'));
  assert.ok(r.tags.length <= 3);
  const dep = f.finalizeThread({ ...AI, secilen_id: 'deprem', etiketler: ['#deprem', '#Çorum'] }, f.pickTopics(STORIES, { now: NOW }));
  assert.equal(dep.tags[0], '#sondakika', 'acil olayda #sondakika');
});

test('6) kopya: yayıncı başlığından (diğer yayıncılar dahil) 6+ kelime kopyalayan gönderi atılır; yetersizse dizi yok', () => {
  const topics = f.pickTopics(STORIES, { now: NOW });
  const ai = { ...AI, gonderiler: ['Dev zincirin müşteri verileri ele geçirildi ve saldırganlar fidye talep etti, olay büyüyor.', AI.gonderiler[0]] };
  const r = f.finalizeThread(ai, topics);
  assert.ok(r.dropped.some((d) => d.startsWith('kopya')));
  assert.equal(r.tweets.length, 0, '4 gönderiden az → dizi yok');
});

test('7) seçilen konu adaylarda değilse dizi yok', () => {
  const r = f.finalizeThread({ ...AI, secilen_id: 'uydurma' }, f.pickTopics(STORIES, { now: NOW }));
  assert.equal(r.tweets.length, 0);
});

test('8) kapak: gerçek fotoğraf (olay/Pixabay) + başlık; bulunamazsa logolu yazılı kart (yapay zekâ çizimi yok)', async () => {
  const topic = f.pickTopics(STORIES, { now: NOW }).find((t) => t.id === 'siber');
  const k = require('../src/kart');
  const photoPng = k.renderCard({ title: 'foto', kategori: 'Gündem' });
  const fetchImpl = async () => ({ ok: true, headers: { get: () => 'image/png' }, arrayBuffer: async () => photoPng.buffer.slice(photoPng.byteOffset, photoPng.byteOffset + photoPng.length) });
  const a = await f.makeImage(topic, 'server room', { photoFn: async () => ({ url: 'https://img.test/a.png', credit: 'Foto: x / Pixabay', kaynak: 'pixabay' }), fetchImpl });
  assert.equal(a.kaynak, 'pixabay');
  assert.equal(a.png.subarray(1, 4).toString(), 'PNG');
  const b = await f.makeImage(topic, 'server room', { photoFn: async () => null });
  assert.equal(b.kaynak, 'kart');
  assert.equal(b.png.subarray(1, 4).toString(), 'PNG');
});

function fakeDb(docs) {
  const doc = (path) => ({
    path,
    get: async () => ({ exists: docs[path] !== undefined, data: () => docs[path] }),
    set: async (v, opt) => { docs[path] = opt && opt.merge ? { ...(docs[path] || {}), ...v } : v; },
  });
  let n = 0;
  return {
    docs,
    doc,
    collection: (name) => ({ doc: (id) => doc(`${name}/${id}`), add: async (v) => { n += 1; docs[`${name}/auto${n}`] = v; } }),
  };
}
function fakeTelegram() {
  const calls = [];
  const fetchImpl = async (url, opt) => {
    const method = url.split('/').pop();
    calls.push({ method, body: opt.body instanceof FormData ? Object.fromEntries([...opt.body.entries()].map(([k, v]) => [k, typeof v === 'string' ? v : '[dosya]'])) : JSON.parse(opt.body) });
    return { ok: true, status: 200, json: async () => ({ ok: true, result: { message_id: calls.length } }), text: async () => '{"ok":true}' };
  };
  return { calls, fetchImpl };
}
const img = async () => null; // fotoğraf bulunamadı → yazılı kapak kartı

test('9) teslim: Telegram\'a YALNIZ dizi — 1. gönderi görselle, sonra sırayla; özet/kontrol mesajı yok', async () => {
  const db = fakeDb({ 'app_meta/social': { owner_chat_id: '42', flood_simdi: true }, 'notify_state/news': { stories: STORIES } });
  const tg = fakeTelegram();
  const r = await f.runFlood(db, { now: NOW, token: 'T', fetchImpl: tg.fetchImpl, generate: async () => ({ text: JSON.stringify(AI), model: 'test' }), photoFn: img, upload: async () => 'https://img.test/dizi.png' });
  assert.equal(r.status, 'gönderildi');
  // Dizi mesajları + sonda tek onay mesajı (✅ X'te paylaş / ❌ Paylaşma); özet/kontrol mesajı yok
  assert.equal(tg.calls.length, r.tweets.length + 1, 'mesaj sayısı = gönderi sayısı + onay düğmesi');
  const onayMsg = tg.calls.at(-1);
  assert.equal(onayMsg.method, 'sendMessage');
  assert.match(onayMsg.body.reply_markup.inline_keyboard[0][0].callback_data, /^dizi_ok:dizi-/);
  assert.equal(r.onay.onay_durum, 'onaya gönderildi');
  const kayit = db.docs[`x_onay/${r.onay.onay_id}`];
  assert.equal(kayit.kind, 'dizi');
  assert.equal(kayit.expires_at - kayit.at, 60 * 60_000, '60 dk onay penceresi (onaysız paylaşılmaz)');
  assert.deepEqual(kayit.payload.dizi, r.tweets.map((t) => t.text));
  assert.equal(kayit.payload.gorsel_kart, 'https://img.test/dizi.png', 'görsel ilk gönderiye');
  assert.equal(db.docs['notify_state/flood'].gorsel_url, 'https://img.test/dizi.png');
  tg.calls.pop();
  assert.equal(tg.calls[0].method, 'sendPhoto');
  assert.equal(tg.calls.filter((c) => c.method === 'sendPhoto').length, 1, 'tek görsel');
  assert.match(tg.calls[0].body.caption, /^1\/6 /);
  assert.match(tg.calls.at(-1).body.text, /^6\/6 Sizce/);
  assert.ok(tg.calls.every((c) => String(c.body.chat_id) === '42'));
  const st = db.docs['notify_state/flood'];
  assert.equal(st.status, 'gönderildi');
  assert.equal(st.gorsel, 'kart');
  assert.equal(st.checks.kapanis_davet, true);
  assert.equal(db.docs['app_meta/social'].flood_simdi, false);
});

test('10) /flood isteğinde yapay zekâ yanıt vermezse sahte dizi yok; 20 dk arayla 3 kez daha dener, 4. denemede bildirir', async () => {
  // otomatik günlük dizi kapalı: yalnız elle isteğin denemeleri ölçülür
  const db = fakeDb({ 'app_meta/social': { owner_chat_id: '42', flood_simdi: true, flood_enabled: false }, 'notify_state/news': { stories: STORIES } });
  const tg = fakeTelegram();
  const fail = async () => ({ text: '', error: 'gemini-flash-latest: HTTP 429 | gemini-flash-lite-latest: HTTP 503' });
  const r = await f.runFlood(db, { now: NOW, token: 'T', fetchImpl: tg.fetchImpl, generate: fail, photoFn: img });
  assert.equal(r.status, 'üretilemedi');
  assert.equal(r.retry, true);
  assert.equal(tg.calls.length, 0, 'ilk başarısızlıkta mesaj yok');
  assert.equal(db.docs['notify_state/flood'].manual_pending, true);
  assert.equal((await f.runFlood(db, { now: NOW + 5 * 60_000, token: 'T', fetchImpl: tg.fetchImpl, generate: fail, photoFn: img })).status, 'bekle', '20 dk dolmadan tekrar yok');
  // 2. deneme başarılı → dizi gider, bekleyen istek kapanır
  const ok = await f.runFlood(db, { now: NOW + 21 * 60_000, token: 'T', fetchImpl: tg.fetchImpl, generate: async () => ({ text: JSON.stringify(AI) }), photoFn: img });
  assert.equal(ok.status, 'gönderildi');
  assert.equal(db.docs['notify_state/flood'].manual_pending, false);
  // Hep başarısız: 4. denemede nedeni bildirilir
  // (otomatik günlük dizi kapalı: yalnız elle isteğin denemeleri ölçülür)
  const db2 = fakeDb({ 'app_meta/social': { owner_chat_id: '42', flood_simdi: true, flood_enabled: false }, 'notify_state/news': { stories: STORIES } });
  const tg2 = fakeTelegram();
  let t = NOW;
  for (let k = 1; k <= 4; k++) { await f.runFlood(db2, { now: t, token: 'T', fetchImpl: tg2.fetchImpl, generate: fail, photoFn: img }); t += 21 * 60_000; }
  assert.equal(tg2.calls.length, 1);
  assert.match(tg2.calls[0].body.text, /üretilemedi: .*429.*503/);
  assert.equal((await f.runFlood(db2, { now: t, token: 'T', fetchImpl: tg2.fetchImpl, generate: fail, photoFn: img })).status, 'bekle', '4 denemeden sonra durur');
});

test('10b) gönderi okura yazılır: patrona/editöre hitap ya da "taslak" geçen gönderi atılır', () => {
  const ai = { ...AI, gonderiler: ['Özkan Bey, günlük X dizisi taslağı yayına hazırlandı. Haberler süzgeçten geçirildi.', ...AI.gonderiler] };
  const r = f.finalizeThread(ai, f.pickTopics(STORIES, { now: NOW }));
  assert.ok(r.dropped.some((d) => d.startsWith('iç yazışma')));
  assert.ok(r.tweets.every((t) => !/Özkan|taslağı/.test(t.text)));
});

test('11) zamanlama: günde bir kez; önizleme Telegram\'a gitmez; başarısızlıkta aynı gün yeniden dener', async () => {
  const gen = async () => ({ text: JSON.stringify(AI) });
  // Günlük dizi Aralık 2026'dan beri varsayılan kapalı; flood_enabled=true ile açılır
  const db = fakeDb({ 'app_meta/social': { owner_chat_id: '42', flood_enabled: true }, 'notify_state/news': { stories: STORIES } });
  assert.equal((await f.runFlood(fakeDb({ 'app_meta/social': { owner_chat_id: '42' }, 'notify_state/news': { stories: STORIES } }), { now: NOW, token: 'T', fetchImpl: fakeTelegram().fetchImpl, generate: gen, photoFn: img })).status, 'bekle', 'varsayılan kapalı');
  assert.equal((await f.runFlood(db, { now: Date.parse('2026-12-04T14:00:00Z'), token: 'T', fetchImpl: fakeTelegram().fetchImpl, generate: gen, photoFn: img })).status, 'bekle');
  assert.equal((await f.runFlood(db, { now: NOW, token: 'T', fetchImpl: fakeTelegram().fetchImpl, generate: gen, photoFn: img })).status, 'gönderildi');
  assert.equal((await f.runFlood(db, { now: NOW + 20 * 60_000, token: 'T', fetchImpl: fakeTelegram().fetchImpl, generate: gen, photoFn: img })).status, 'bekle');
  db.docs['app_meta/social'].flood_onizle = true;
  const tg = fakeTelegram();
  assert.equal((await f.runFlood(db, { now: NOW + 40 * 60_000, token: 'T', fetchImpl: tg.fetchImpl, generate: gen, photoFn: img })).status, 'önizleme');
  assert.equal(tg.calls.length, 0);
  assert.ok(db.docs['notify_state/flood'].preview.length >= 4);

  const db2 = fakeDb({ 'app_meta/social': { owner_chat_id: '42', flood_enabled: true }, 'notify_state/news': { stories: STORIES } });
  const fail = async () => ({ text: '', error: 'gemini-flash-latest: HTTP 503 | gemini-2.5-flash: HTTP 429' });
  const tg2 = fakeTelegram();
  let t = NOW;
  assert.equal((await f.runFlood(db2, { now: t, token: 'T', fetchImpl: tg2.fetchImpl, generate: fail, photoFn: img })).retry, true);
  for (let k = 2; k <= 4; k++) { t += 21 * 60_000; await f.runFlood(db2, { now: t, token: 'T', fetchImpl: tg2.fetchImpl, generate: fail, photoFn: img }); }
  assert.equal(tg2.calls.length, 1, 'yalnız 4. denemede bildirim');
  assert.match(tg2.calls[0].body.text, /HTTP 503 \| .*HTTP 429/);
});

test('12) yedek model listesinde kaldırılan modeller yok; liste ayardan değişir; hata tüm denemeleri içerir', async () => {
  const gem = require('../src/gemini');
  assert.ok(!gem.FALLBACK_MODELS.includes('gemini-2.0-flash') && !gem.FALLBACK_MODELS.includes('gemini-2.5-flash'));
  const urls = [];
  await gem.generate('x', { apiKey: 'k', retryDelayMs: 0, config: { enabled: true, model: 'a-model', fallback_models: ['b-model'] }, fetchImpl: async (u) => { urls.push(u); return { ok: false, status: 503, text: async () => '' }; } });
  // 503 (yoğunluk): her model bir kez kısa beklemeyle yeniden denenir
  assert.deepEqual(urls.map((u) => u.match(/models\/([^:]+)/)[1]), ['a-model', 'a-model', 'b-model', 'b-model']);
  let n = 0;
  const fetchImpl = async () => { n += 1; return { ok: false, status: n === 1 ? 503 : 429, text: async () => 'meşgul' }; };
  const r = await gem.generate('istem', { fetchImpl, apiKey: 'k', retryDelayMs: 0, config: { enabled: true, model: 'gemini-flash-latest' } });
  assert.ok(r.error.includes('503') && r.error.includes('429'), r.error);
});

test('13) Gemini görsel: yanıttaki görsel çözülür, hata dürüstçe döner', async () => {
  const gem = require('../src/gemini');
  const png = Buffer.from('89504e470d0a1a0a', 'hex');
  const ok = await gem.generateImage('x', { apiKey: 'k', fetchImpl: async () => ({ ok: true, json: async () => ({ candidates: [{ content: { parts: [{ text: 'tamam' }, { inlineData: { mimeType: 'image/png', data: png.toString('base64') } }] } }] }) }) });
  assert.ok(ok.data.equals(png));
  const bad = await gem.generateImage('x', { apiKey: 'k', fetchImpl: async () => ({ ok: false, status: 429, text: async () => 'quota' }) });
  assert.equal(bad.data, null);
  assert.match(bad.error, /429/);
});

test('14) Telegram kanalı kapat/aç: adres saklanır, X ayarları değişmez', async () => {
  const { setChannel } = require('../src/kanal');
  const db = fakeDb({ 'app_meta/social': { channel: '@haberakisi', x_enabled: true, enabled: true } });
  assert.ok((await setChannel(db, false)).changed);
  assert.equal(db.docs['app_meta/social'].channel, '');
  assert.equal(db.docs['app_meta/social'].channel_kapali, '@haberakisi');
  assert.equal(db.docs['app_meta/social'].x_enabled, true);
  assert.ok((await setChannel(db, true)).changed);
  assert.equal(db.docs['app_meta/social'].channel, '@haberakisi');
});

test('15) akış ve analiz metinleri: uygulama adresi varsayılan olarak yazılmaz', () => {
  const { composeText } = require('../src/akis');
  const { composeAnaliz } = require('../src/analiz');
  assert.ok(!/web\.app/.test(composeText({ label: 'Akşam Akışı', date: '4 Aralık' }, [{ metin: 'Faiz sabit tutuldu.', kategori: 'Ekonomi' }], '').metin));
  assert.ok(!/web\.app/.test(composeAnaliz('4 Aralık', [{ id: 'a', metin: 'Faiz kararı öne çıktı.' }], [{ id: 'a', yayinci: 7 }], '').metin));
});
