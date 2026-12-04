'use strict';

/**
 * Günlük X dizisi taslağı (src/flood.js) — kullanıcının istediği her kural ayrı testte:
 *  1 konu seçimi · 2 istem · 3 etiket (habere özgü, #gündem/#sondakika) · 4 adres/bağlantı yok · 5 280 sınırı
 *  6 kart yalnız son dakika/çok önemli · 7 Telegram'a teslim (yayın yok) · 8 yapay zekâ yoksa sahte dizi yok
 */
const test = require('node:test');
const assert = require('node:assert/strict');
const f = require('../src/flood');
const { storyTokens } = require('../src/importance');

const NOW = Date.parse('2026-12-04T17:30:00Z'); // 20:30 TSİ
const story = (id, title, { srcs = ['AA', 'NTV', 'CNN Türk', 'Habertürk'], cat = 'gundem', br = false, sum = '', ageMin = 60 } = {}) => ({
  id, title, sum, cat, br, srcs, t: storyTokens(title), url: `https://x/${id}`, source: srcs[0],
  first_ms: NOW - ageMin * 60_000, last_ms: NOW - 10 * 60_000, seen: srcs.map(() => NOW - 30 * 60_000),
});

const STORIES = [
  story('faiz', 'Merkez Bankası politika faizini yüzde 40 seviyesinde sabit tuttu', { cat: 'ekonomi', srcs: ['AA', 'NTV', 'BloombergHT', 'Dünya', 'Ekonomim', 'Habertürk', 'Sözcü'] }),
  story('deprem', "Ege Denizi'nde 5,1 büyüklüğünde deprem meydana geldi", { br: true, srcs: ['AA', 'AFAD', 'NTV', 'CNN Türk', 'TRT Haber', 'Sözcü'] }),
  story('kar', 'Yoğun kar nedeniyle 5 ilde okullar tatil edildi', { srcs: ['AA', 'NTV', 'TRT Haber'] }),
  story('hava', 'Hafta sonu hava nasıl olacak?', { srcs: ['AA', 'NTV', 'TRT Haber', 'Sözcü'] }),
  story('soru', 'Asgari ücrete ara zam gelecek mi?', { cat: 'ekonomi', srcs: ['AA', 'NTV', 'Sözcü'] }),
  story('tek', 'Belediye meclisi toplandı', { srcs: ['Yerel Gazete'] }),
  story('nato', "NATO dışişleri bakanları Brüksel'de toplandı", { cat: 'dunya', srcs: ['AA', 'NTV', 'BBC Türkçe'] }),
];

const AI = {
  giris: 'Günün gündeminde faiz kararı, Ege\'deki deprem ve kar tatili öne çıktı. 🚨',
  giris_etiketler: ['#gündem', '#ekonomi'],
  gonderiler: [
    { id: 'deprem', metin: 'AFAD, Ege Denizi\'nde 5,1 büyüklüğünde bir sarsıntı kaydetti; ilk belirlemelere göre can kaybı bildirilmedi. https://haber-68a3c.web.app', kart_basligi: 'Ege\'de 5,1 büyüklüğünde deprem', etiketler: ['#deprem', '#Ege', '#FenerbahçeGalatasaray'] },
    { id: 'faiz', metin: 'Merkez Bankası Para Politikası Kurulu, politika faizinde değişikliğe gitmedi. Karar yedi yayın organında öne çıktı! 📈', kart_basligi: 'Faiz yüzde 40\'ta sabit', etiketler: ['#faiz', '#MerkezBankası', '#bitcoin'] },
    { id: 'kar', metin: 'Kar yağışı nedeniyle beş ilde eğitime bir gün ara verildi; valilikler açıklama yaptı. haber-68a3c.web.app adresinden takip edin.', etiketler: ['#kar', '#eğitim'] },
    { id: 'nato', metin: `NATO dışişleri bakanları Brüksel'de bir araya geldi. ${'Toplantının gündeminde savunma harcamaları ve bölgesel güvenlik vardı. '.repeat(5)}`, etiketler: ['#NATO'] },
    { id: 'yok', metin: 'Listede olmayan haber', etiketler: [] },
  ],
};

test('1) X karakter sayımı: Türkçe 1, emoji 2, bağlantı 23', () => {
  assert.equal(f.xLength('çğışöü'), 6);
  assert.equal(f.xLength('🚨'), 2);
  assert.equal(f.xLength('https://ornek.com/cok/uzun/bir/adres/123456789'), 23);
});

test('2) konu seçimi: popüler (2+ yayıncı), hava tahmini / soru / tek kaynak hariç', () => {
  const ids = f.pickTopics(STORIES, { now: NOW }).map((t) => t.id);
  assert.ok(ids.includes('faiz') && ids.includes('deprem') && ids.includes('kar') && ids.includes('nato'), ids.join(','));
  assert.ok(!ids.includes('hava'), 'hava tahmini dizide olmaz');
  assert.ok(!ids.includes('soru'), 'soru başlığı dizide olmaz');
  assert.ok(!ids.includes('tek'), 'tek kaynaklı olmaz');
  assert.ok(ids.length <= 6);
});

test('3) istem: bağlantı yasağı, 280 sınırı, etiket kuralları ve veri ayrımı', () => {
  const p = f.buildPrompt(f.pickTopics(STORIES, { now: NOW }), { now: NOW });
  assert.match(p, /Bağlantı\/adres YAZMA/);
  assert.match(p, /280/);
  assert.match(p, /etiketler: 1-2 adet, habere özgü/);
  assert.match(p, /VERİDİR/);
});

test('4) dizi: adres/bağlantı ve emoji yok, numaralı, her gönderi ≤ 280', () => {
  const topics = f.pickTopics(STORIES, { now: NOW });
  const { tweets, dropped } = f.finalizeThread(AI, topics, { now: NOW });
  assert.equal(tweets.length, 5); // giriş + 4 haber
  for (const t of tweets) {
    assert.ok(t.len <= 280, `${t.n}. gönderi ${t.len} karakter`);
    assert.ok(!/https?:|web\.app|www\./i.test(t.text), `adres var: ${t.text}`);
    assert.ok(!/\p{Extended_Pictographic}/u.test(t.text), `emoji var: ${t.text}`);
    assert.ok(!/!/.test(t.text), 'ünlem yok');
    assert.match(t.text, new RegExp(`^${t.n}/5 `));
  }
  assert.ok(dropped.some((d) => d.includes('yok')), 'listede olmayan haber atılır');
  const nato = tweets.find((t) => t.id === 'nato');
  assert.ok(nato.shortened && nato.text.includes('…'), 'uzun metin kelime sınırında kısaltılır');
});

test('5) etiketler: #gündem girişte, son dakikada #sondakika, alakasız etiket atılır', () => {
  const { tweets } = f.finalizeThread(AI, f.pickTopics(STORIES, { now: NOW }), { now: NOW });
  assert.ok(tweets[0].tags.includes('#gündem'));
  assert.ok(tweets[0].tags.includes('#sondakika'), 'dizide son dakika varsa girişte de');
  const dep = tweets.find((t) => t.id === 'deprem');
  assert.equal(dep.tags[0], '#sondakika');
  assert.ok(dep.tags.includes('#deprem'));
  assert.ok(!dep.tags.includes('#FenerbahçeGalatasaray'), 'habere ait olmayan etiket atılır');
  const faiz = tweets.find((t) => t.id === 'faiz');
  assert.ok(faiz.tags.includes('#faiz') && faiz.tags.includes('#MerkezBankası'));
  assert.ok(!faiz.tags.includes('#bitcoin'));
  for (const t of tweets) assert.ok(t.tags.length <= 3 && t.tags.every((x) => /^#[\p{L}\p{N}_]+$/u.test(x)));
});

test('6) kopya ifade: yayıncı başlığından 6+ kelime kopyalayan gönderi atılır', () => {
  const topics = f.pickTopics(STORIES, { now: NOW });
  const ai = { giris: 'x', gonderiler: [{ id: 'faiz', metin: 'Merkez Bankası politika faizini yüzde 40 seviyesinde sabit tuttu.', etiketler: [] }] };
  const { tweets, dropped } = f.finalizeThread(ai, topics, { now: NOW });
  assert.equal(tweets.length, 0);
  assert.ok(dropped[0].startsWith('kopya ifade'));
});

test('7) kart: yalnız son dakika ve çok önemli (önem ≥85 + 5 yayıncı), en fazla 2, türüne göre', () => {
  const { tweets } = f.finalizeThread(AI, f.pickTopics(STORIES, { now: NOW }), { now: NOW });
  const cards = f.pickCards(tweets);
  assert.ok(cards.length >= 1 && cards.length <= 2);
  const dep = tweets.find((t) => t.id === 'deprem');
  assert.deepEqual(cards[0], { n: dep.n, variant: 'sondakika' }, 'önce son dakika');
  for (const c of cards) {
    const t = tweets.find((x) => x.n === c.n);
    assert.ok(t.topic.br || (t.topic.onem >= f.CARD_MIN_ONEM && t.topic.srcs.length >= f.CARD_MIN_SOURCES), `${t.id} kart hak etmiyor`);
  }
  const kar = tweets.find((t) => t.id === 'kar');
  assert.ok(!cards.some((c) => c.n === kar.n), '3 yayıncılı haber kart almaz');
  assert.equal(cards.find((c) => c.n === tweets.find((t) => t.id === 'faiz').n).variant, 'onemli', '7 yayıncılı faiz: çok önemli kartı');
  const png = f.renderThreadCard(dep, 'sondakika', NOW);
  assert.ok(png.length > 10_000 && png.subarray(1, 4).toString() === 'PNG');
});

function fakeDb(docs) {
  return {
    docs,
    doc: (path) => ({
      get: async () => ({ exists: docs[path] !== undefined, data: () => docs[path] }),
      set: async (v, opt) => { docs[path] = opt && opt.merge ? { ...(docs[path] || {}), ...v } : v; },
    }),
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

test('8) teslim: sahibin Telegram\'ına başlık + her gönderi + kartlar fotoğraf + kontroller; yayın yok', async () => {
  const db = fakeDb({ 'app_meta/social': { owner_chat_id: '42', flood_simdi: true }, 'notify_state/news': { stories: STORIES } });
  const tg = fakeTelegram();
  const r = await f.runFlood(db, { now: NOW, token: 'T', fetchImpl: tg.fetchImpl, generate: async () => ({ text: JSON.stringify(AI), model: 'test' }) });
  assert.equal(r.status, 'gönderildi');
  assert.ok(tg.calls.every((c) => String(c.body.chat_id) === '42'), 'yalnız sahibe');
  assert.match(tg.calls[0].body.text, /taslağı/);
  assert.match(tg.calls[0].body.text, /otomatik YAYINLANMADI/);
  const photos = tg.calls.filter((c) => c.method === 'sendPhoto');
  assert.equal(photos.length, r.cards.length + 1, 'kapak + haber kartları');
  assert.equal(tg.calls[1].method, 'sendPhoto', '1. gönderi kapak görseliyle');
  assert.match(tg.calls[1].body.caption, /^1\/\d+ Günün öne çıkanları/);
  assert.ok(photos.slice(1).some((p) => /#sondakika/.test(p.body.caption)));
  assert.match(tg.calls.at(-1).body.text, /Kontroller/);
  assert.match(tg.calls.at(-1).body.text, /Bağlantı\/adres: yok/);
  assert.equal(tg.calls.length, 2 + r.tweets.length);
  assert.equal(db.docs['app_meta/social'].flood_simdi, false, 'istek bayrağı söner');
  assert.equal(db.docs['notify_state/flood'].status, 'gönderildi');
});

test('9) yapay zekâ yanıt vermezse sahte dizi üretilmez, sahibe bilgi gider', async () => {
  const db = fakeDb({ 'app_meta/social': { owner_chat_id: '42', flood_simdi: true }, 'notify_state/news': { stories: STORIES } });
  const tg = fakeTelegram();
  const r = await f.runFlood(db, { now: NOW, token: 'T', fetchImpl: tg.fetchImpl, generate: async () => ({ text: '', error: 'kota koruması' }) });
  assert.equal(r.status, 'üretilemedi');
  assert.equal(tg.calls.length, 1);
  assert.match(tg.calls[0].body.text, /üretilemedi: kota koruması/);
});

test('10) zamanlama: günde bir kez flood_saat sonrası; önizleme Telegram\'a gitmez', async () => {
  const early = Date.parse('2026-12-04T14:00:00Z'); // 17:00 TSİ
  const db = fakeDb({ 'app_meta/social': { owner_chat_id: '42' }, 'notify_state/news': { stories: STORIES } });
  const gen = async () => ({ text: JSON.stringify(AI) });
  assert.equal((await f.runFlood(db, { now: early, token: 'T', fetchImpl: fakeTelegram().fetchImpl, generate: gen })).status, 'bekle');
  const tg = fakeTelegram();
  assert.equal((await f.runFlood(db, { now: NOW, token: 'T', fetchImpl: tg.fetchImpl, generate: gen })).status, 'gönderildi');
  assert.equal((await f.runFlood(db, { now: NOW + 20 * 60_000, token: 'T', fetchImpl: tg.fetchImpl, generate: gen })).status, 'bekle', 'aynı gün ikinci kez yok');
  db.docs['app_meta/social'].flood_onizle = true;
  const tg2 = fakeTelegram();
  const p = await f.runFlood(db, { now: NOW + 40 * 60_000, token: 'T', fetchImpl: tg2.fetchImpl, generate: gen });
  assert.equal(p.status, 'önizleme');
  assert.equal(tg2.calls.length, 0);
  assert.ok(db.docs['notify_state/flood'].preview.length >= 3);
});

test('11) akış ve analiz metinleri: uygulama adresi varsayılan olarak yazılmaz', () => {
  const { composeText } = require('../src/akis');
  const { composeAnaliz } = require('../src/analiz');
  const a = composeText({ label: 'Akşam Akışı', date: '4 Aralık' }, [{ metin: 'Faiz sabit tutuldu.', kategori: 'Ekonomi' }], '');
  assert.ok(!/web\.app/.test(a.metin));
  const b = composeAnaliz('4 Aralık', [{ id: 'a', metin: 'Faiz kararı öne çıktı.' }], [{ id: 'a', yayinci: 7 }], '');
  assert.ok(!/web\.app/.test(b.metin));
});

test('12) kaynağın gürültülü "son dakika" işareti: kırmızı kart yalnız can güvenliği olayına', () => {
  const s = [
    story('konut', 'Kiralık sosyal konutta şartlar açıklandı', { br: true, srcs: ['AA', 'NTV', 'Sözcü'] }),
    story('konut5', 'Emeklilere bayram ikramiyesi ödemesi başladı', { br: true, srcs: ['AA', 'NTV', 'Sözcü', 'CNN Türk', 'Habertürk'], cat: 'ekonomi' }),
    story('dep', "Çorum'da 5,5 büyüklüğünde deprem", { br: true, srcs: ['AA', 'AFAD', 'NTV', 'CNN Türk', 'TRT Haber', 'Sözcü', 'Habertürk'] }),
    story('gazze', "Gazze'de su baskını bölgesi afet bölgesi ilan edildi", { br: true, srcs: ['AA'] }),
  ];
  const topics = f.pickTopics(s, { now: NOW });
  const by = Object.fromEntries(topics.map((t) => [t.id, t]));
  assert.ok(!by.gazze, 'tek yayıncılı haber dizide olmaz (son dakika olsa da)');
  assert.equal(by.konut.br, false, '3 yayıncılı, can güvenliği olmayan "son dakika" → son dakika sayılmaz');
  assert.equal(by.konut5.br, true);
  const ai = { giris: 'Günün gündemi.', gonderiler: [
    { id: 'dep', metin: 'AFAD verilerine göre Çorum merkezli 5,5 büyüklüğünde sarsıntı kaydedildi; ekipler sahada.', etiketler: ['#deprem', '#Çorum'] },
    { id: 'konut5', metin: 'Emeklilerin bayram ikramiyesi hesaplara yatırılmaya başlandı; ödemeler kademeli sürecek.', etiketler: ['#emekli'] },
    { id: 'konut', metin: 'Kiralık sosyal konut başvurusu için gelir ve oturma şartları belli oldu.', etiketler: ['#konut'] },
  ] };
  const { tweets } = f.finalizeThread(ai, topics, { now: NOW });
  assert.ok(!tweets.find((t) => t.id === 'konut').tags.includes('#sondakika'));
  const cards = f.pickCards(tweets);
  assert.equal(cards.find((c) => c.n === tweets.find((t) => t.id === 'dep').n).variant, 'sondakika');
  const k5 = cards.find((c) => c.n === tweets.find((t) => t.id === 'konut5').n);
  assert.ok(!k5 || k5.variant === 'onemli', 'can güvenliği olmayan haber kırmızı kart almaz');
});

test('13) görsel: konuya uygun simge, çarpıcı sayı, her gün benzersiz kapak', () => {
  const k = require('../src/kart');
  assert.equal(k.topicIcon({ title: "Çorum'da 5,5 büyüklüğünde deprem" }), 'deprem');
  assert.equal(k.topicIcon({ title: 'Karaya oturan gemide tahliye sürüyor' }), 'deniz');
  assert.equal(k.topicIcon({ title: 'Siber saldırıda 14 milyon kişinin verisi sızdırıldı' }), 'siber');
  assert.equal(k.topicIcon({ title: 'Kiralık sosyal konutta şartlar açıklandı' }), 'konut');
  assert.equal(k.topicIcon({ title: 'Merkez Bankası faizi sabit tuttu' }), 'faiz');
  assert.equal(k.topicIcon({ title: 'Petrolde arz fazlası beklentisi' }), 'enerji');
  assert.equal(k.topicIcon({ title: 'Bir açıklama yapıldı', cat: 'spor' }), 'spor', 'kategori yedeği');
  assert.equal(k.heroNumber('Siber saldırıda 14 milyon kişinin verisi sızdı'), '14 milyon');
  assert.equal(k.heroNumber('Faiz yüzde 40 seviyesinde'), '%40');
  assert.equal(k.heroNumber('2027 için arz fazlası'), '', 'yıl çarpıcı sayı değildir');

  const { tweets } = f.finalizeThread(AI, f.pickTopics(STORIES, { now: NOW }), { now: NOW });
  const items = f.coverItems(tweets);
  assert.deepEqual(items.map((i) => i.icon).slice(0, 2), ['deprem', 'faiz']);
  const a = k.coverSvg({ tarih: '4 Aralık 2026', items });
  const b = k.coverSvg({ tarih: '5 Aralık 2026', items: items.slice(1) });
  assert.notEqual(a, b, 'farklı gün/konu → farklı kapak');
  const png = f.renderThreadCover(tweets, NOW);
  assert.ok(png.length > 10_000 && png.subarray(1, 4).toString() === 'PNG');
  const card = f.renderThreadCard(tweets.find((t) => t.id === 'deprem'), 'sondakika', NOW);
  assert.ok(card.length > 10_000);
});

test('14) gerçek veriden ders: dava/duruşma haberi acil değil, terazi simgesi', () => {
  const k = require('../src/kart');
  const t = f.pickTopics([story('dava', 'Okul saldırısında ikinci duruşma başladı', { br: true, srcs: ['AA', 'NTV', 'Sözcü', 'CNN Türk', 'Habertürk'] })], { now: NOW })[0];
  assert.equal(t.acil, false, 'duruşma haberi kırmızı SON DAKİKA kartı almaz');
  assert.equal(k.topicIcon(t), 'adalet');
  const d = f.pickTopics([story('dep', "Çorum'da 5,5 büyüklüğünde deprem", { br: true, srcs: ['AA', 'AFAD', 'NTV', 'CNN Türk', 'TRT Haber'] })], { now: NOW })[0];
  assert.equal(d.acil, true);
});

test('15) zamanlı taslakta yapay zekâ yanıt vermezse gün pas geçilmez: 20 dk sonra yeniden dener, 4. denemede bildirir', async () => {
  const db = fakeDb({ 'app_meta/social': { owner_chat_id: '42' }, 'notify_state/news': { stories: STORIES } });
  const fail = async () => ({ text: '', error: 'gemini-flash-latest: HTTP 503 | gemini-2.5-flash: HTTP 429' });
  const tg = fakeTelegram();
  let t = NOW;
  const r1 = await f.runFlood(db, { now: t, token: 'T', fetchImpl: tg.fetchImpl, generate: fail });
  assert.equal(r1.retry, true);
  assert.equal(tg.calls.length, 0, 'ilk başarısızlıkta sahip rahatsız edilmez');
  assert.equal((await f.runFlood(db, { now: t + 5 * 60_000, token: 'T', fetchImpl: tg.fetchImpl, generate: fail })).status, 'bekle', '20 dk dolmadan tekrar yok');
  for (let k = 2; k <= 4; k++) { t += 21 * 60_000; await f.runFlood(db, { now: t, token: 'T', fetchImpl: tg.fetchImpl, generate: fail }); }
  assert.equal(tg.calls.length, 1, '4. denemede bildirim');
  assert.match(tg.calls[0].body.text, /HTTP 503 \| .*HTTP 429/, 'tüm modellerin hatası görünür');
  assert.equal((await f.runFlood(db, { now: t + 30 * 60_000, token: 'T', fetchImpl: tg.fetchImpl, generate: fail })).status, 'bekle', 'gün kapandı');

  // Başarısızlıktan sonra başarılı deneme: dizi gider, gün kapanır
  const db2 = fakeDb({ 'app_meta/social': { owner_chat_id: '42' }, 'notify_state/news': { stories: STORIES } });
  await f.runFlood(db2, { now: NOW, token: 'T', fetchImpl: fakeTelegram().fetchImpl, generate: fail });
  const ok = await f.runFlood(db2, { now: NOW + 21 * 60_000, token: 'T', fetchImpl: fakeTelegram().fetchImpl, generate: async () => ({ text: JSON.stringify(AI) }) });
  assert.equal(ok.status, 'gönderildi');
});

test('16) yedek model listesinde kaldırılan gemini-2.0-flash yok; hata tüm denemeleri içerir', async () => {
  const gem = require('../src/gemini');
  assert.ok(!gem.FALLBACK_MODELS.includes('gemini-2.0-flash'));
  const calls = [];
  const fetchImpl = async (url) => { calls.push(url); return { ok: false, status: calls.length === 1 ? 503 : 429, text: async () => 'meşgul' }; };
  const r = await gem.generate('istem', { fetchImpl, apiKey: 'k', config: { enabled: true, model: 'gemini-flash-latest' } });
  assert.equal(r.text, '');
  assert.ok(r.error.includes('503') && r.error.includes('429'), r.error);
});

test('17) Telegram kanalı kapat/aç: adres saklanır, X ayarları değişmez', async () => {
  const { setChannel } = require('../src/kanal');
  const db = fakeDb({ 'app_meta/social': { channel: '@haberakisi', x_enabled: true, enabled: true } });
  const off = await setChannel(db, false);
  assert.ok(off.changed);
  assert.equal(db.docs['app_meta/social'].channel, '');
  assert.equal(db.docs['app_meta/social'].channel_kapali, '@haberakisi');
  assert.equal(db.docs['app_meta/social'].x_enabled, true);
  assert.equal(db.docs['app_meta/social'].enabled, true);
  assert.equal((await setChannel(db, false)).changed, false, 'ikinci kapatma bir şey değiştirmez');
  const social = require('../src/social');
  const r = await social.runSocial(db, { now: NOW, token: 'T', fetchImpl: async () => { throw new Error('kanala gitmemeli'); } }).catch((e) => ({ status: e.message }));
  assert.notEqual(r.status, 'gönderildi');
  const on = await setChannel(db, true);
  assert.ok(on.changed);
  assert.equal(db.docs['app_meta/social'].channel, '@haberakisi');
});
