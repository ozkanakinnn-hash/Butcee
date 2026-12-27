'use strict';

/**
 * Aşama 5 — X gönderimi: önce Buffer API (kişisel anahtar BUFFER_API_KEY, Make kredisi harcamaz), hata olursa
 * OTOMATİK olarak mevcut Make senaryosu (Webhook → Google Tablolar → Buffer) yedek olarak kullanılır.
 *  - Ayar: app_meta/social.gonderici = "buffer" (varsayılan, anahtar varsa) | "make" (yalnız Make).
 *  - Kanal: app_meta/social.buffer_channel_id (varsayılan: bağlı X kanalı).
 *  - Durum: app_meta/social.buffer_status (son sonuç), social_log kayıtlarında `via: buffer|make`.
 *  - Keşif: sosyal_ayar buffer_kesif=true → bir sonraki turda createPost şeması okunur, buffer_kesif_sonuc'a yazılır.
 * Make kredisi yalnızca Make yolu kullanıldığında sayılır.
 */

const API = 'https://api.buffer.com/graphql';
const DEFAULT_CHANNEL = '6afdb499ece6dfde5f0bbec6'; // Buffer'daki X kanalı (Make senaryosundaki profileIds ile aynı)

let bufferKey = '';
function setKey(k) { bufferKey = String(k || '').trim(); }
const bufferReady = () => Boolean(bufferKey);

const CREATE = `mutation CreatePost($input: CreatePostInput!) {
  createPost(input: $input) {
    __typename
    ... on PostActionSuccess { post { id } }
    ... on MutationError { message }
  }
}`;

/**
 * Belirsiz hata: zaman aşımı, bağlantı kopması ya da Buffer 5xx. İstek Buffer'a ulaşmış ve gönderi yayımlanmış
 * olabilir → Make yedeğine GEÇİLMEZ, aynı metin yeniden denenmez (çift gönderi olmasın).
 */
const belirsiz = (msg) => Object.assign(new Error(msg), { belirsiz: true });

async function gql(fetchImpl, key, query, variables = {}) {
  let res;
  try {
    res = await fetchImpl(API, {
      method: 'POST',
      headers: { Authorization: `Bearer ${key}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ query, variables }),
      signal: AbortSignal.timeout(20_000),
    });
  } catch (err) {
    throw belirsiz(`Buffer bağlantı/zaman aşımı: ${String(err && err.message || err).slice(0, 120)}`);
  }
  const body = await res.json().catch(() => ({}));
  if (res.status >= 500) throw belirsiz(`Buffer ${res.status}: sunucu hatası (durum belirsiz)`);
  if (!res.ok || (body.errors && body.errors.length)) {
    throw new Error(`Buffer ${res.status}: ${String((body.errors && body.errors[0] && body.errors[0].message) || 'hata').slice(0, 160)}`);
  }
  return body.data || {};
}

const URL_RE = /\s*https?:\/\/\S+/g;

/**
 * Büyüme: X, dış bağlantılı gönderilerin erişimini düşürür. Tek gönderide bağlantı ana metinden çıkarılır ve
 * dizinin 2. öğesine ("yanıt") taşınır; istenirse uygulama bağlantısı da eklenir. Saf fonksiyon (test edilir).
 * Varsayılan kapalı (Aralık 2026): yanıt, yayıncının fotoğraf/başlık kartını gösteriyordu. Açmak: x_link_yanit = true. Uygulama bağlantısı: x_uygulama_link (+ x_uygulama_metin).
 * @returns {string[]|null} dizi (≥2 öğe) ya da değişiklik yoksa null
 */
function linkToReply(text, config = {}) {
  if (config.x_link_yanit !== true) return null; // varsayılan KAPALI: yayıncı bağlantısı yanıtı atılmaz
  const links = String(text).match(URL_RE);
  if (!links) return null;
  const main = String(text).replace(URL_RE, '').trim();
  if (!main) return null;
  const app = String(config.x_uygulama_link || '').trim();
  const reply = [`🔗 Haberin devamı: ${links[0].trim()}`];
  if (app) reply.push(`${String(config.x_uygulama_metin || '📲 Tüm gelişmeler anında: Haber Akışı').trim()} ${app}`);
  return [main, xSigdir(reply.join('\n\n'))];
}

/** Buffer'da hemen paylaşım oluşturur. Başarısızsa hata fırlatır. */
async function bufferPost(payload, { key = bufferKey, channelId = DEFAULT_CHANNEL, fetchImpl = fetch, config = {} } = {}) {
  if (!key) throw new Error('Buffer anahtarı yok');
  let text = xSigdir(String(payload.metin || '').trim());
  if (!text) throw new Error('boş metin');
  if (!(Array.isArray(payload.dizi) && payload.dizi.length > 1)) {
    const dizi = linkToReply(text, config);
    if (dizi) { payload = { ...payload, dizi }; text = dizi[0]; }
  }
  // Şema (buffer_kesif, 29 Kasım): assets ZORUNLU liste, needsApproval ZORUNLU; görsel öğesi { image: { url, metadata: { altText } } }
  const assets = payload.gorsel_kart ? [{ image: { url: payload.gorsel_kart, metadata: { altText: String(payload.baslik || text).slice(0, 400) } } }] : [];
  const input = { channelId, text, schedulingType: 'automatic', mode: 'shareNow', needsApproval: false, assets };
  // Aşama 7: haber dizisi (thread) — ilk öğe ana metindir; Make yedeğinde yalnız ana metin gider
  if (Array.isArray(payload.dizi) && payload.dizi.length > 1) {
    input.metadata = { twitter: { thread: payload.dizi.map((t, i) => ({ text: xSigdir(String(t)), assets: i === 0 ? assets : [] })) } };
  } else if (payload.alinti_id) {
    // GELİŞME / TEYİT: ilk gönderiyi alıntılar (Buffer: metadata.twitter.retweet + metin = alıntı)
    input.metadata = { twitter: { retweet: { id: String(payload.alinti_id) } } };
  }
  let d;
  try {
    d = await gql(fetchImpl, key, CREATE, { input });
  } catch (err) {
    if (!payload.alinti_id || err.belirsiz) throw err;
    // Alıntı kabul edilmezse aynı metin alıntısız gider (gelişme kaybolmasın)
    delete input.metadata;
    d = await gql(fetchImpl, key, CREATE, { input });
  }
  const r = d.createPost || {};
  if (!r.post || /error/i.test(r.__typename || '')) throw new Error(`Buffer: ${r.message || r.__typename || 'yanıt yok'}`);
  return { id: r.post.id };
}

/**
 * X'e gönderir: Buffer → (hata) → Make. Make de başarısızsa hata fırlatır.
 * Buffer'da durum belirsizse (zaman aşımı/5xx) Make'e geçilmez: { via: 'buffer', belirsiz: true }.
 * @returns {Promise<{via: 'buffer'|'make', id?: string, bufferError?: string, belirsiz?: boolean}>}
 */
/**
 * Toplam günlük X sınırı (tüm türler: haber, gelişme, akış, analiz, piyasa, Resmî Gazete, deprem…). Haber sınırı
 * (make_daily_cap) ayrıca geçerlidir; bu, zamanlanmış/takip gönderileriyle toplamın kontrolsüz artmasını engeller.
 * Deprem ve olağanüstü olay (payload.acil) muaftır. Ayar: x_toplam_gunluk (varsayılan 60). Sayaç: notify_state/x_sayac.
 */
const TOPLAM_VARSAYILAN = 60;
const gunOf = (ms) => new Date(ms + 3 * 3_600_000).toISOString().slice(0, 10);
async function toplamSayac(db) {
  try { return (await db.doc('notify_state/x_sayac').get()).data() || {}; } catch { return {}; }
}

/**
 * Merkezi yayın kaydı (x_yayin/{anahtar}): her gönderi tek bir kayıtla izlenir, aynı içerik iki kez gönderilmez.
 * Durumlar: yayinlaniyor → yayinlandi | belirsiz | basarisiz. Yalnız "basarisiz" yeniden denenebilir.
 * Anahtar: gün + tür + haber kimliği (+ metin özeti, takip/özel türlerde). Kayıt Firestore transaction'ıyla alınır.
 */
const crypto = require('node:crypto');
const TEK_HABER = new Set(['son_dakika', 'gundem']);
function yayinAnahtari(payload = {}, now = Date.now()) {
  const ozet = crypto.createHash('sha1').update(String(payload.metin || '')).digest('hex').slice(0, 10);
  const id = String(payload.haber_id || '').replace(/[^\w-]/g, '_').slice(0, 80);
  const tur = String(payload.tur || 'x').replace(/[^\w-]/g, '_');
  return TEK_HABER.has(tur) && id ? `${gunOf(now)}-${tur}-${id}` : `${gunOf(now)}-${tur}-${id || 'x'}-${ozet}`;
}

async function kayitAl(db, anahtar, payload, now) {
  if (!db || typeof db.runTransaction !== 'function') return { ref: null };
  const ref = db.doc(`x_yayin/${anahtar}`);
  const ok = await db.runTransaction(async (tx) => {
    const d = (await tx.get(ref)).data();
    if (d && d.durum !== 'basarisiz') return d.durum;
    tx.set(ref, { durum: 'yayinlaniyor', tur: payload.tur || '', haber_id: payload.haber_id || '', baslik: String(payload.baslik || payload.metin || '').slice(0, 160),
      deneme: ((d && d.deneme) || 0) + 1, at: now });
    return '';
  });
  if (ok) throw Object.assign(new Error(`aynı gönderi zaten kayıtlı (${ok})`), { tekrar: true });
  return { ref };
}

/**
 * X (twitter-text) ağırlıklı uzunluk: bağlantı 23; U+0000–U+10FF ve bazı noktalama aralıkları 1, diğerleri
 * (… • ▲ ₺ emoji vb.) 2 sayılır. Düz .length bu karakterlerde 280'i aşan gönderiye yol açıyordu (Buffer reddi).
 */
const URL_X = /https?:\/\/\S+|\b[\w-]+(?:\.[\w-]+)*\.(?:com|net|org|app|io|gov|edu|tr)(?:\.tr)?(?:\/\S*)?/gi;
function xAgirlik(text) {
  let n = 0;
  const t = String(text || '').replace(URL_X, () => { n += 23; return ''; });
  for (const ch of t) {
    const c = ch.codePointAt(0);
    n += (c <= 4351 || (c >= 8192 && c <= 8205) || (c >= 8208 && c <= 8223) || (c >= 8242 && c <= 8247)) ? 1 : 2;
  }
  return n;
}
/** Ağırlığı sınırı aşan metni kısaltır: sondaki bağlantılı paragraf korunur, gövde kelime sınırında "…" ile kesilir. */
function xSigdir(text, max = 280) {
  const s = String(text || '');
  if (xAgirlik(s) <= max) return s;
  const i = s.lastIndexOf('\n\n');
  const tail = i > 0 && URL_X.test(s.slice(i)) ? s.slice(i) : '';
  URL_X.lastIndex = 0;
  let head = tail ? s.slice(0, i) : s;
  while (head && xAgirlik(`${head}…${tail}`) > max) head = head.replace(/\s*\S+\s*$/, '');
  return head ? `${head.trimEnd()}…${tail}` : [...s].slice(0, 270).join('');
}

async function sendX(db, config, payload, { fetchImpl = fetch, now = Date.now(), key = bufferKey } = {}) {
  // Gönderim öncesi son güvence: ana metin ve dizi öğeleri X'in ağırlıklı 280 sınırına sığdırılır
  payload = { ...payload, ...(payload.metin ? { metin: xSigdir(payload.metin) } : {}), ...(Array.isArray(payload.dizi) ? { dizi: payload.dizi.map((t) => xSigdir(t)) } : {}) };
  // Son kapı: Latin dışı alfabe içeren metin (yapay zekâ hatası) X'e asla gitmez
  if (require('./guard').yabanciAlfabe([payload.metin, ...(payload.dizi || []), payload.baslik].join(' '))) {
    throw new Error('yabancı alfabe içeren metin engellendi');
  }
  const muaf = payload.acil === true || payload.kategori === 'deprem';
  const sayac = await toplamSayac(db);
  const bugun = sayac.gun === gunOf(now) ? Number(sayac.n) || 0 : 0;
  const sinir = Number(config.x_toplam_gunluk) || TOPLAM_VARSAYILAN;
  if (!muaf && bugun >= sinir) throw new Error(`toplam günlük X sınırı doldu (${bugun}/${sinir})`);
  const { ref } = await kayitAl(db, yayinAnahtari(payload, now), payload, now);
  const yaz = async (v) => { if (ref) try { await ref.set({ ...v, bitis: Date.now() }, { merge: true }); } catch { /* kayıt */ } };
  let r;
  try {
    r = await sendXInner(db, config, payload, { fetchImpl, now, key });
  } catch (err) {
    await yaz({ durum: 'basarisiz', hata: String(err.message).slice(0, 200) });
    throw err;
  }
  await yaz({ durum: r.belirsiz ? 'belirsiz' : 'yayinlandi', via: r.via, ...(r.id ? { buffer_id: r.id } : {}), ...(r.bufferError ? { buffer_hata: String(r.bufferError).slice(0, 200) } : {}) });
  try { await db.doc('notify_state/x_sayac').set({ gun: gunOf(now), n: bugun + 1 }, { merge: true }); } catch { /* sayaç */ }
  return r;
}

/** 14 günden eski yayın kayıtlarını siler (bakım turunda). */
async function eskiKayitlariSil(db, now = Date.now()) {
  const snap = await db.collection('x_yayin').where('at', '<', now - 14 * 86_400_000).limit(200).get();
  for (const d of snap.docs) await d.ref.delete();
  return snap.size;
}

async function sendXInner(db, config, payload, { fetchImpl, now, key }) {
  let bufferError = '';
  if (key && config.gonderici !== 'make') {
    try {
      const r = await bufferPost(payload, { key, channelId: config.buffer_channel_id || DEFAULT_CHANNEL, fetchImpl, config });
      await status(db, `ok (${new Date(now).toISOString().slice(0, 16)} UTC)`);
      return { via: 'buffer', id: r.id };
    } catch (err) {
      bufferError = err.message;
      if (err.belirsiz) {
        // Gönderi yayımlanmış olabilir: Make'e geçilmez, çağıran "gönderildi" sayar (yeniden denemez)
        await status(db, `BELİRSİZ (Make'e geçilmedi): ${bufferError} (${new Date(now).toISOString().slice(0, 16)} UTC)`);
        return { via: 'buffer', belirsiz: true, bufferError };
      }
      await status(db, `hata → Make yedeği: ${bufferError} (${new Date(now).toISOString().slice(0, 16)} UTC)`);
    }
  }
  // Make yedeği yalnız açıkça açıksa (make_yedek=true). 22 Aralık: Make senaryosu hata nedeniyle kapalıydı; Make'e
  // giden gönderiler X'e ulaşmadan kayboluyor ama "gönderildi" sayılıyordu. Buffer yoksa/kesin hata verdiyse hata
  // fırlatılır: gönderi kaydı "başarısız" olur ve sonraki turda yeniden aday olur.
  if (key && config.gonderici !== 'make' && config.make_yedek !== true) {
    await status(db, `HATA (Make yedeği kapalı): ${bufferError} (${new Date(now).toISOString().slice(0, 16)} UTC)`);
    throw new Error(`Buffer: ${bufferError || 'gönderilemedi'} (Make yedeği kapalı)`);
  }
  const mk = require('./make');
  await mk.webhookSend(mk.webhookUrl(config), payload, fetchImpl);
  await require('./make-budget').addOps(db, config, now).catch(() => {});
  return { via: 'make', ...(bufferError ? { bufferError } : {}) };
}

/**
 * Buffer gönderisinin X gönderi numarası (externalLink: https://x.com/<hesap>/status/<id>). Paylaşımdan hemen
 * sonra boş olabilir; bulunamazsa ''.
 */
async function tweetIdOf(bufferId, { key = bufferKey, fetchImpl = fetch } = {}) {
  if (!key || !/^[a-f\d]{24}$/.test(String(bufferId || ''))) return '';
  try {
    const d = await gql(fetchImpl, key, `{ post(input: { id: "${bufferId}" }) { externalLink } }`);
    const m = /\/status\/(\d+)/.exec(String((d.post || {}).externalLink || ''));
    return m ? m[1] : '';
  } catch {
    return '';
  }
}

async function status(db, text) {
  try { await db.doc('app_meta/social').set({ buffer_status: String(text).slice(0, 240) }, { merge: true }); } catch { /* izleme */ }
}

/** Keşif: createPost girdi şemasını okur (yalnız okuma; paylaşım yapmaz). */
async function kesif(db, { key = bufferKey, fetchImpl = fetch } = {}) {
  const ref = db.doc('app_meta/social');
  const cfg = (await ref.get()).data() || {};
  if (cfg.buffer_kesif !== true) return { status: 'bekle' };
  let out;
  try {
    const q = (name) => `{ __type(name:"${name}"){ name kind inputFields { name type { name kind ofType { name kind ofType { name kind ofType { name } } } } } possibleTypes { name } fields { name } } }`;
    const parts = [];
    for (const n of ['AssetInput', 'ImageAssetInput', 'PostInputMetaData', 'TwitterPostMetadataInput', 'CreatePostPayload']) {
      const d = await gql(fetchImpl, key, q(n));
      if (d.__type) parts.push(JSON.stringify(d.__type));
    }
    const m = await gql(fetchImpl, key, '{ __type(name:"Mutation"){ fields { name args { name type { name kind ofType { name } } } type { name kind } } } }');
    const cp = ((m.__type || {}).fields || []).find((f) => f.name === 'createPost');
    parts.unshift(JSON.stringify(cp || 'createPost yok'));
    out = parts.join(' || ').slice(0, 3500);
  } catch (err) {
    out = `hata: ${err.message}`;
  }
  await ref.set({ buffer_kesif: false, buffer_kesif_sonuc: out }, { merge: true });
  return { status: 'tamam' };
}

module.exports = { xAgirlik, xSigdir, yayinAnahtari, eskiKayitlariSil, setKey, bufferReady, tweetIdOf, linkToReply, bufferPost, sendX, kesif, DEFAULT_CHANNEL, CREATE };
