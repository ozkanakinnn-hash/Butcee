'use strict';

/**
 * Doğrulanmış olaylar için TELİFSİZ ve GERÇEK fotoğraf (yayıncı fotoğrafı asla; yapay zekâ / çizim "sahte" görsel de yok). Sıra:
 *  1) Wikipedia (tr) varlık sayfasının görseli — olaydaki yer / kurum / kişi (ör. "Türkiye Cumhuriyet Merkez Bankası").
 *     Dosya Wikimedia Commons'ta değilse (yerel "adil kullanım" görseli) KULLANILMAZ.
 *  2) Pixabay gerçek stok fotoğrafı (anahtar varsa; Storage'a kopyalanır), sonra Wikimedia Commons anahtar kelime araması (genel konu: "gold bars", "snow street"); dosya adı aranan kelimelerden
 *     en az birini içermeli (ilgisiz sonuç gelmesin).
 *  3) Konuya göre ELLE SEÇİLMİŞ gerçek Commons fotoğrafları (CURATED; lisansı her seferinde yeniden denetlenir).
 *  Hiçbiri olmazsa (Wikimedia'ya ulaşılamadı) görsel konmaz — sahte görsel üretilmez.
 * Lisans süzgeci: CC0, kamu malı, CC BY, CC BY-SA (ticari kullanım serbest; NC/ND yok). Atıf (yazar + lisans) belgeye yazılır,
 * uygulama görselin altında gösterir. Anahtar gerekmez; Wikimedia kuralı gereği tanımlayıcı User-Agent gönderilir.
 */

const UA = 'HaberAkisi/1.1 (https://haberakisi.web.app; haber ozeti uygulamasi)';
const COMMONS = 'https://commons.wikimedia.org/w/api.php';
const WIKI_TR = 'https://tr.wikipedia.org/w/api.php';
const TIMEOUT = 8000;

const ALLOWED = /^(cc0|cc-zero|public domain|pd\b|pd-|cc by(-sa)? ?\d|cc-by(-sa)?-\d|cc by(-sa)?$)/i;
const BAD_LICENSE = /\b(nc|nd)\b|non-?commercial|no ?deriv|fair use|adil kullan/i;
const BAD_TITLE = /logo|map|harita|flag|bayrak|coat[ _]of[ _]arms|arma|diagram|chart|grafik|signature|imza|icon|seal|mühür|banner|screenshot|ekran[ _]görüntüsü/i;

const KURUM_BINASI = /belediye|municipal|city hall|town hall|post office|postane|\bptt\b|valili|hükümet kona|kaymakam|\bokul|\blise|school|adliye|courthouse|cami|mosque|kilise|church/i;

const stripHtml = (t) => String(t || '').replace(/<[^>]*>/g, ' ').replace(/&amp;/g, '&').replace(/&quot;/g, '"').replace(/&#039;/g, "'").replace(/\s+/g, ' ').trim();

async function api(fetchImpl, base, params) {
  const url = `${base}?${new URLSearchParams({ format: 'json', formatversion: '2', origin: '*', ...params })}`;
  const res = await fetchImpl(url, { headers: { 'User-Agent': UA, 'Api-User-Agent': UA }, signal: AbortSignal.timeout(TIMEOUT) });
  if (!res.ok) throw new Error(`Wikimedia HTTP ${res.status}`);
  return res.json();
}

/**
 * Commons dosya kaydını uygun görsele çevirir; uygun değilse null (saf fonksiyon).
 * @param {{title: string, imageinfo: object[]}} page
 */
function pickImage(page, { avoid = new Set(), allowAnyTitle = false } = {}) {
  const ii = page && page.imageinfo && page.imageinfo[0];
  if (!ii) return null;
  const title = String(page.title || '');
  if (avoid.has(title)) return null;
  if (!/^image\/(jpeg|png)$/.test(ii.mime || '')) return null;
  if (!allowAnyTitle && BAD_TITLE.test(title)) return null;
  const w = Number(ii.width) || 0;
  const h = Number(ii.height) || 0;
  if (w < 800 || !h) return null;
  const ratio = w / h;
  if (ratio < 1.1 || ratio > 2.4) return null; // yatay fotoğraf (16:9 kırpmaya uygun)
  const m = ii.extmetadata || {};
  const license = stripHtml(m.LicenseShortName && m.LicenseShortName.value);
  if (!ALLOWED.test(license) || BAD_LICENSE.test(license) || BAD_LICENSE.test(stripHtml(m.UsageTerms && m.UsageTerms.value))) return null;
  // Eski (1995 öncesi) fotoğraflar güncel habere eski bir sahne taşır (ör. siyah-beyaz kongre kalabalığı)
  const year = Number((/(1[89]\d\d|20\d\d)/.exec(stripHtml(m.DateTimeOriginal && m.DateTimeOriginal.value)) || [])[1]) || 0;
  if (year && year < 1995) return null;
  const artist = stripHtml(m.Artist && m.Artist.value).slice(0, 60) || 'Wikimedia Commons';
  return {
    url: ii.thumburl || ii.url,
    kind: 'wikimedia',
    credit: artist,
    license: /public domain|^pd/i.test(license) ? 'Kamu malı' : license,
    source_url: ii.descriptionurl || '',
    file: title,
  };
}

const IMAGEINFO = { prop: 'imageinfo', iiprop: 'url|size|mime|extmetadata', iiurlwidth: '1280', iiextmetadatafilter: 'LicenseShortName|Artist|UsageTerms|DateTimeOriginal' };

/** 1) tr.wikipedia varlık sayfasının görseli (Commons'ta, özgür lisanslı olmalı). */
async function entityImage(fetchImpl, entity, opts = {}) {
  const name = String(entity || '').trim();
  if (name.length < 3) return null;
  const j = await api(fetchImpl, WIKI_TR, { action: 'query', prop: 'pageimages', piprop: 'name', redirects: '1', titles: name });
  const page = ((j.query && j.query.pages) || [])[0];
  const file = page && !page.missing && page.pageimage;
  if (!file) return null;
  const c = await api(fetchImpl, COMMONS, { action: 'query', titles: `File:${file}`, ...IMAGEINFO });
  const cp = ((c.query && c.query.pages) || [])[0];
  if (!cp || cp.missing) return null; // yerel (adil kullanım) görsel: kullanılmaz
  // İlçe/il maddesinin görseli belediye, postane, okul binası olabiliyor: kazayı o kurumla ilgili gösterir. Kurumun kendisi aranmadıysa alınmaz
  if (KURUM_BINASI.test(String(file).replace(/_/g, ' ')) && !KURUM_BINASI.test(name)) return null;
  return pickImage(cp, { ...opts, allowAnyTitle: true });
}

/** 2) Commons anahtar kelime araması: ilk uygun yatay, özgür lisanslı fotoğraf. */
async function searchImage(fetchImpl, keywords, opts = {}) {
  const q = String(keywords || '').replace(/[^\p{L}\p{N} -]/gu, ' ').trim();
  if (q.length < 3) return null;
  const j = await api(fetchImpl, COMMONS, {
    action: 'query', generator: 'search', gsrsearch: `${q} filetype:bitmap`, gsrnamespace: '6', gsrlimit: '15', ...IMAGEINFO,
  });
  const pages = ((j.query && j.query.pages) || []).slice().sort((a, b) => (a.index || 0) - (b.index || 0));
  // Alaka: dosya adında aranan kelimelerden en az biri (≥4 harf) geçmeli (ör. "gold bars" → "Gold ingot…")
  const words = q.toLowerCase().split(/\s+/).filter((w) => w.length >= 4 && !QUERY_STOP.has(w)).map((w) => w.replace(/s$/, ''));
  if (!words.length) return null;
  for (const p of pages) {
    const t = String(p.title || '').toLowerCase();
    if (words.filter((w) => t.includes(w)).length < Math.ceil(words.length / 2)) continue;
    if (PIXABAY_SIMGE.test(t) && !PIXABAY_SIMGE.test(q)) continue; // şehir manzarası haberi temsil etmez
    if (PIXABAY_FOREIGN.test(t.replace(/[_-]/g, ' '))) continue; // temsili görsel başka ülkeye ait olmasın (ör. ABD kanun kitabı)
    const img = pickImage(p, opts);
    if (img) return img;
  }
  return null;
}

/**
 * Kategoriye göre elle seçilmiş gerçek fotoğraflar (Wikimedia Commons, özgür lisans; Aralık 2026'da denetlendi).
 * Lisans/boyut her kullanımda pickImage ile yeniden denetlenir; dosya silinmiş/lisansı değişmişse sıradakine geçilir.
 */
const CURATED = {
  gundem: ['Building of the Grand National Assembly of Turkey.jpg', 'Grand National Assembly of Turkey.jpg', 'Türkiye Büyük Millet Meclisi 23 June 2015.jpg', 'Ankara Skyline (6225862196).jpg', 'Söğütözü, Ankara.jpg'],
  'son-dakika': ['Istanbul siluet.jpg', 'Modern Istanbul skyline at sunset.jpg', 'Modern Istanbul skyline.jpg', 'Istanbul skyline at night.jpg', 'Bosphorus Bridge (235499411).jpeg'],
  dunya: ['United Nations General Assembly.JPG', 'General Assembly of the United Nations.jpg', 'United Nations General Assembly Hall (2).jpg'],
  ekonomi: ['View of Levent financial district from Istanbul Sapphire.jpg', 'Levent Financial District.jpg', 'New Turkish Lira-set.jpg', "View of Etiler from the Metrocity Towers in Istanbul's Levent financial district.jpg"],
  spor: ['Istanbul Ataturk Olympic Stadium.JPG', 'Atatürk Olimpiyat.jpg', "Atatürk Olimpiyat Stadyumu'14 1.JPG"],
  futbol: ['Tevfik Sırrı Gür Stadium.jpg', 'Mersin Tevfik Sırrı Gür stadium.jpg', "Atatürk Olimpiyat Stadyumu'14 3.JPG"],
  basketbol: ['London Olympics 2012 Basketball Arena.jpg', 'The Basketball Arena (7890334604).jpg'],
  teknoloji: ['Backlit keyboard.jpg', 'QWERTY keyboard.jpg', 'Keyboard and pen.JPG'],
  bilim: ['Scientist Working in a Laboratory(GN09047).jpg', 'Scientist Working in a Laboratory(GN09046).jpg', 'Scientist Working in a Laboratory(GN09039).jpg'],
  saglik: ['EtlikCityHospital March2023.jpg', 'Doctors stethoscope 1.jpg', 'Stethoscope in use.jpg', 'Hospital Corridor - geograph.org.uk - 7847563.jpg'],
  egitim: ['Istanbul University - Main gate.jpg', 'MiddleEastTechnicalUniversityCampus800x470.jpg', 'Empty classroom 2020.jpg'],
  otomobil: ['Traffic on the Bosphorus Bridge.jpg', 'Togg showroom.jpg', 'Electric Car recharging.jpg'],
  'kultur-sanat': ['Istanbul Modern 1.jpg', 'Istanbul Modern Museum.jpg', 'Istanbul Modern Karakoy.jpg'],
  savunma: ['Turkish air force F-16 in Jordan.jpg', 'Turkish Air Force - 52548863730.jpg'],
  'cevre-iklim': ['Forest in Turkey.jpg', 'Acarlar Floodplain Forest (Acarlar Gölü Longozu), Karasu, Sakarya, Turkey 02.jpg'],
  kripto: ['Bitcoin BTC golden coin with the symbol.jpg', 'Holding Bitcoin cryptocurrency coin.jpg', 'Bitcoin on Laptop Keyboard.jpg'],
};
CURATED['genel'] = [...CURATED['son-dakika'], ...CURATED.gundem];

const hashOf = (s) => [...String(s)].reduce((h, c) => (h * 31 + c.charCodeAt(0)) >>> 0, 7);

/**
 * 2b) Pixabay (gerçek stok fotoğraf, Pixabay Lisansı: ticari kullanım serbest, atıf zorunlu değil — yine de yazılır).
 * Kural gereği kalıcı doğrudan bağlantı yapılmaz: fotoğraf indirilir, Firebase Storage'a kopyalanır.
 * Anahtar: Firebase gizli anahtarı PIXABAY_API_KEY (yoksa adım atlanır).
 */
const PIXABAY_BAD_TAGS = new RegExp('\\b(' + [
  'woman', 'women', 'man', 'men', 'girl', 'boy', 'child', 'children', 'kid', 'kids', 'people', 'person', 'persons', 'human',
  'portrait', 'model', 'face', 'baby', 'businessman', 'businesswoman', 'businessmen', 'businesswomen', 'businesspeople', 'crowd', 'audience', 'fans',
  // Belirli bir yere ait tanınabilir yapı: hangi ülkenin binası olduğu bilinmez (ör. Ukrayna bayraklı idare binası)
  'administration', 'government', 'parliament', 'city hall', 'town hall', 'embassy', 'palace', 'monument', 'landmark',
  'church', 'cathedral', 'mosque', 'temple', 'castle', 'courthouse', 'ministry', 'headquarters',
  'politics', 'political', 'politician', 'party', 'election', 'campaign', 'speech', 'speaker', 'congress', 'parliamentarian',
  'president', 'minister', 'chancellor', 'leader', 'rally', 'protest', 'demonstration', 'demonstrators',
  'soldier', 'soldiers', 'army', 'police', 'celebrity', 'actor', 'actress', 'singer', 'player', 'players', 'athlete', 'team',
  'logo', 'brand', 'advertising', 'bundestag', 'cdu', 'spd', 'trump', 'biden', 'putin',
  // Yazı/harf içeren ya da eski görünümlü görseller: habere alakasız kelime taşır (ör. "PORTAN" harf taşları)
  'letter', 'letters', 'scrabble', 'alphabet', 'word', 'words', 'text', 'typography', 'font', 'tiles', 'sign', 'signs',
  // Boş oda / mobilya: açıklama ve görüşme haberine boş sınıf, sandalye fotoğrafı geliyordu (25 Aralık)
  'furniture', 'chair', 'chairs', 'bricks', 'interior',
  'vintage', 'retro', 'old', 'antique', 'black and white', 'monochrome', 'sepia',
].join('|') + ')\\b', 'i');
// Başka ülkeye/şehre ait ya da harita/bayrak: Türkiye'deki olayı yanlış yere taşır (ör. Berlin başbakanlığı, Osaka gecesi).
const PIXABAY_FOREIGN = new RegExp('\\b(' + [
  'map', 'maps', 'atlas', 'globe', 'flag', 'flags', 'europe', 'european', 'germany', 'german', 'berlin', 'chancellery', 'reichstag',
  'munich', 'hamburg', 'japan', 'japanese', 'osaka', 'tokyo', 'kyoto', 'china', 'chinese', 'beijing', 'shanghai', 'hong kong',
  'korea', 'seoul', 'usa', 'america', 'american', 'new york', 'manhattan', 'washington', 'capitol', 'white house', 'chicago',
  'los angeles', 'san francisco', 'las vegas', 'london', 'england', 'british', 'paris', 'france', 'french', 'eiffel', 'italy',
  'rome', 'venice', 'milan', 'spain', 'madrid', 'barcelona', 'russia', 'moscow', 'kremlin', 'india', 'dubai', 'singapore',
  'thailand', 'bangkok', 'vietnam', 'ukraine', 'ukrainian', 'kyiv', 'kiev', 'poland', 'warsaw', 'israel', 'jerusalem', 'iran',
  'tehran', 'united states', 'united kingdom', 'u\\.s\\.', 'egypt', 'cairo', 'greece', 'athens', 'brazil', 'mexico', 'africa', 'scotland', 'ireland', 'sweden', 'norway', 'amsterdam', 'netherlands', 'prague', 'vienna', 'austria', 'switzerland', 'canada', 'australia',
].join('|') + ')\\b', 'i');
const QUERY_STOP = new Set(['turkey', 'turkish', 'istanbul', 'ankara', 'and', 'the', 'with', 'for', 'from', 'news', 'city', 'photo', 'image', 'background']);

/** Yayındaki temsili görsel yeni kurallara göre yanıltıcı mı? (eski Pixabay seçimi ya da yabancı yere ait arama sonucu) */
function staleVisual(v) {
  if (!v) return false;
  if (v.step === 'secili') return true; // kategori seçkisi (alakasız manzara) → başlık kartıyla değişir
  if (v.kind === 'pixabay' && PIXABAY_SIMGE.test(String(v.source_url || '').replace(/[-_/]/g, ' '))) return true; // simge yapı fotoğrafı → yeniden seçilir
  if (v.kind === 'pixabay') return (v.pf || 0) < 5; // 5: yazı/harf/eski görünümlü görseller elenir (Aralık 2026)
  if (v.kind === 'wikimedia' && v.rep !== false) return PIXABAY_FOREIGN.test(String(v.file || v.source_url || '').replace(/[_-]/g, ' '));
  return false;
}

/** Etiketler aranan konuyla gerçekten örtüşüyor mu? (anlamlı arama kelimelerinin en az yarısı; yalnız genel kelime yetmez) */
const GENEL_KELIME = new Set(['travel', 'journey', 'tourism', 'tourist', 'room', 'meeting', 'business', 'conference', 'press', 'building', 'office', 'technology',
  'finance', 'financial', 'sport', 'sports', 'economy', 'industry', 'work', 'data', 'report', 'public', 'international', 'national', 'official', 'table', 'empty']);
const PIXABAY_SIMGE = /maiden|istanbul|bosphorus|bosporus|galata|mosque|hagia|sophia|turkey|türkiye|ankara|izmir|cappadocia|skyline|cityscape|panorama|sunset|sunrise|landmark|tower|minaret/i;

function pixabayRelevant(tags, q) {
  const words = q.toLowerCase().split(/\s+/).filter((w) => w.length >= 3 && !QUERY_STOP.has(w));
  if (!words.length) return false;
  const tagWords = String(tags || '').toLowerCase().split(/[\s,]+/).filter(Boolean);
  const stem = (w) => w.slice(0, Math.max(4, Math.min(w.length, 6)));
  const hit = words.filter((w) => tagWords.some((t) => stem(t) === stem(w) || t.startsWith(stem(w)) || w.startsWith(stem(t))));
  // Yalnız genel kelime tutmuşsa ("travel tourist" → "travel" etiketli tren rayı, "press meeting" → boş oda) hepsi tutmalı
  if (!hit.some((w) => !GENEL_KELIME.has(w))) return hit.length === words.length && words.length >= 2;
  return hit.length >= Math.ceil(words.length / 2);
}

async function pixabayImage(fetchImpl, keywords, { storyId, avoid = new Set(), now = Date.now(), upload, apiKey = process.env.PIXABAY_API_KEY } = {}) {
  const raw = String(apiKey || '').trim();
  const key = raw === '-' ? '' : raw; // "-": kurulumda konan boş yer tutucu
  const q = String(keywords || '').replace(/[^\p{L}\p{N} ]/gu, ' ').trim().split(/\s+/).slice(0, 4).join(' ');
  if (!key || q.length < 3) return null;
  const url = `https://pixabay.com/api/?${new URLSearchParams({ key, q, image_type: 'photo', orientation: 'horizontal', safesearch: 'true', min_width: '1200', per_page: '20', lang: 'en' })}`;
  const res = await fetchImpl(url, { signal: AbortSignal.timeout(TIMEOUT) });
  if (!res.ok) throw new Error(`Pixabay HTTP ${res.status}`);
  const hits = ((await res.json()).hits || []).filter((h) => h && h.largeImageURL && !avoid.has(`pixabay:${h.id}`));
  // Tanınabilir kişi, siyasetçi, parti, sporcu, asker ya da marka içeren stok fotoğraf başka bir olayı/kişiyi
  // gösterir ve yanıltıcıdır (ör. CHP haberine Alman parti kongresi). Yalnız kişisiz nesne/mekân fotoğrafı alınır.
  // Şehir/simge yapı fotoğrafı (Kız Kulesi, Boğaz, cami silüeti…) haberi temsil etmez: alınmaz (24 Aralık: sağlık
  // haberine Kız Kulesi gün batımı geldi). Böyle bir fotoğraf yoksa başlık kartı kullanılır.
  const pick = hits.find((h) => !PIXABAY_BAD_TAGS.test(h.tags || '') && !PIXABAY_FOREIGN.test(h.tags || '') && !PIXABAY_SIMGE.test(h.tags || '') && pixabayRelevant(h.tags, q)) || null;
  if (!pick) return null;
  const img = await fetchImpl(pick.largeImageURL, { signal: AbortSignal.timeout(TIMEOUT * 2) });
  if (!img.ok) throw new Error(`Pixabay görsel HTTP ${img.status}`);
  const buf = Buffer.from(await img.arrayBuffer());
  if (buf.length < 20_000) return null;
  const stored = await (upload || require('./kart').uploadPng)(buf, { id: `px-${storyId}-${pick.id}`, now, contentType: 'image/jpeg', ext: 'jpg', dir: 'visuals' });
  return {
    url: stored, kind: 'pixabay', credit: `${String(pick.user || 'Pixabay').slice(0, 40)} / Pixabay`, license: 'Pixabay Lisansı',
    source_url: pick.pageURL || '', file: `pixabay:${pick.id}`, pf: 5, stored: true,
  };
}

// Yurt dışı olay: Türkiye kategorisinin (İstanbul/Ankara) fotoğrafı yanıltır → dünya fotoğrafı
const FOREIGN_TR = /(?<!\p{L})(abd|amerika|israil|filistin|gazze|lübnan|suriye|irak|iran|rusya|ukrayna|almanya|fransa|ingiltere|italya|ispanya|yunanistan|çin|japonya|hindistan|pakistan|mısır|suudi|katar|azerbaycan|ermenistan|gürcistan|avrupa|nato|bm|birleşmiş milletler|beyaz saray|kremlin|brüksel|washington|moskova|kiev|tahran|tel aviv|kudüs|beyrut|şam|bağdat|londra|paris|berlin|pekin)(?!\p{L})/iu; // "için" içindeki "çin" eşleşmesin
const TURKEY_CATS = new Set(['son-dakika', 'gundem', 'genel', 'ekonomi', 'egitim', 'saglik']);
function curatedCat(story) {
  const cat = story.cat || 'genel';
  const text = `${story.title || ''} ${story.ai_title || ''}`.toLocaleLowerCase('tr');
  return TURKEY_CATS.has(cat) && FOREIGN_TR.test(text) ? 'dunya' : cat;
}

/** 3) Elle seçilmiş gerçek fotoğraf (olay kimliğine göre sabit seçim; yakında kullanılan atlanır). */
async function curatedImage(fetchImpl, cat, storyId, opts = {}) {
  const list = CURATED[cat] || CURATED.genel;
  const start = hashOf(storyId) % list.length;
  const order = [...list.slice(start), ...list.slice(0, start)].map((f) => `File:${f}`);
  const fresh = order.filter((t) => !(opts.avoid && opts.avoid.has(t)));
  const titles = (fresh.length ? fresh : order).slice(0, 5);
  const j = await api(fetchImpl, COMMONS, { action: 'query', titles: titles.join('|'), ...IMAGEINFO });
  const norm = (t) => String(t || '').replace(/_/g, ' ').toLowerCase();
  const byTitle = new Map(((j.query && j.query.pages) || []).map((p) => [norm(p.title), p]));
  for (const t of titles) {
    const img = pickImage(byTitle.get(norm(t)), { allowAnyTitle: true, avoid: new Set() });
    if (img) return img;
  }
  return null;
}

/** Kendi çizimimiz (yazısız sahne) → Storage. Artık zincirde kullanılmaz (sahte görsel yok); geriye uyum için durur. */
async function ownDrawing(story, { now = Date.now(), upload } = {}) {
  const { topicIcon, renderScene, uploadPng } = require('./kart');
  const png = renderScene({ icon: topicIcon(story), seed: story.id, acil: false });
  const url = await (upload || uploadPng)(png, { id: `olay-${story.id}`, now });
  return { url, kind: 'cizim', credit: 'Haber Akışı', license: '', source_url: '', file: '' };
}

/**
 * Olay görseli: varlık → anahtar kelime → çizim. Hata bir sonrakine düşer.
 * @returns {Promise<{url, kind, credit, license, source_url, file, step: string}>}
 */
/**
 * Wikimedia görselini kendi depomuza kopyalar (Wikimedia otomatik/yoğun doğrudan bağlantıyı sınırlar; inceleyen ve
 * kullanıcı cihazında görsel her zaman yüklensin). Lisans ve atıf aynen korunur. Kopyalanamazsa özgün adres kalır.
 */
async function storeWikimedia(fetchImpl, img, { storyId, now = Date.now(), upload } = {}) {
  if (!img || img.kind !== 'wikimedia' || img.stored) return img;
  try {
    const res = await fetchImpl(img.url, { headers: { 'User-Agent': UA }, signal: AbortSignal.timeout(TIMEOUT * 2) });
    if (!res.ok) return img;
    const type = String((res.headers && res.headers.get && res.headers.get('content-type')) || 'image/jpeg');
    const buf = Buffer.from(await res.arrayBuffer());
    if (buf.length < 10_000) return img;
    const png = /png/i.test(type);
    const id = `wm-${storyId}-${require('node:crypto').createHash('sha1').update(img.url).digest('hex').slice(0, 10)}`;
    const url = await (upload || require('./kart').uploadPng)(buf, { id, now, contentType: png ? 'image/png' : 'image/jpeg', ext: png ? 'png' : 'jpg', dir: 'visuals' });
    return { ...img, url, stored: true, original_url: img.url };
  } catch {
    return img;
  }
}

/**
 * Yayındaki eski görseli kalıcı depoya taşır: Wikimedia bağlantısı → kopya; 7 günde silinen cards/ klasöründeki
 * kopya → visuals/ (30 gün). Taşınamazsa null.
 */
async function persistVisual(fetchImpl, v, { storyId, now = Date.now(), upload } = {}) {
  if (!v || !v.url || v.stored) return null;
  if (/wikimedia\.org/.test(v.url)) {
    const r = await storeWikimedia(fetchImpl, { ...v, kind: 'wikimedia' }, { storyId, now, upload });
    return r.stored ? r : null;
  }
  if (/\/o\/cards%2F/.test(v.url)) {
    try {
      const res = await fetchImpl(v.url, { signal: AbortSignal.timeout(TIMEOUT * 2) });
      if (!res.ok) return null;
      const buf = Buffer.from(await res.arrayBuffer());
      const url = await (upload || require('./kart').uploadPng)(buf, { id: `mv-${storyId}`, now, contentType: 'image/jpeg', ext: 'jpg', dir: 'visuals' });
      return { ...v, url, stored: true };
    } catch {
      return null;
    }
  }
  return null;
}

/**
 * Hassas olay (ölüm, yaralanma, çökme, yangın, patlama, kaza, saldırı, afet…): temsili STOK fotoğraf yanıltıcı ve
 * saygısızdır (ör. bina çökmesi haberine yanan ahır fotoğrafı). Bu olaylarda yalnız olay yerinin/kurumun gerçek
 * Vikipedi görseli kullanılır; o da yoksa görsel konmaz.
 */
const HASSAS = new RegExp('(?<!\\p{L})(' + [
  'öl(dü|dü\\p{L}*|üm\\p{L}*|ü|üler\\p{L}*|en|enler\\p{L}*|meye|mesi)', 'öldür\\p{L}*', 'hayatını kaybet\\p{L}*', 'can kayb\\p{L}*', 'can verdi',
  'cenaze\\p{L}*', 'cese[dt]\\p{L}*', 'yaral(ı|ıl|an)\\p{L}*', 'şehit\\p{L}*',
  'çök(tü|me|en|mesi)\\p{L}*', 'enkaz\\p{L}*', 'göçük\\p{L}*', 'yangın\\p{L}*', 'yand(ı|ı\\p{L}+)', 'alev (aldı|almış|alan)', 'alevler\\p{L}*', 'kundak\\p{L}*',
  'patla(ma|dı|yan|yıcı)\\p{L}*', 'infilak\\p{L}*', 'bomba\\p{L}*', 'kaza(da|ya|dan|nın|sı|sında|yı|lar\\p{L}*)?', 'trafik kaza\\p{L}*', 'çarpış\\p{L}*', 'devril\\p{L}*', 'boğul\\p{L}*', 'zehirlen\\p{L}*',
  'saldırı\\p{L}*', 'silahlı', 'bıçak\\p{L}*', 'kurşun\\p{L}*', 'vurul\\p{L}*', 'cinayet\\p{L}*', 'katliam\\p{L}*', 'intihar\\p{L}*', 'terör\\p{L}*',
  'rehine\\p{L}*', 'kaçırıl\\p{L}*', 'istismar\\p{L}*', 'taciz\\p{L}*', 'tecavüz\\p{L}*', 'kadın cinayeti',
  'deprem\\p{L}*', 'sel(de|e|den|in|i)?', 'su baskın\\p{L}*', 'heyelan\\p{L}*', 'çığ(da|a|dan|ın)?', 'afet\\p{L}*', 'savaşta', 'bombardıman\\p{L}*', 
  'kayıp (kişi|çocuk|vatandaş)\\p{L}*', 'arama kurtarma',
].join('|') + ')(?!\\p{L})', 'iu');
function hassasOlay(text) {
  return HASSAS.test(String(text || '').toLocaleLowerCase('tr'));
}

/** Haberin başlığıyla marka kartı (Haber Akışı logosu + kategori + başlık) → Storage. */
async function baslikKarti(story, { baslik = '', now = Date.now(), upload } = {}) {
  const k = require('./kart');
  const title = String(baslik || story.ai_title || story.title || '').trim();
  if (title.length < 10) return null;
  const kat = story.cat && story.cat !== 'son-dakika' ? k.categoryLabel(story.cat) : 'Gündem';
  const png = k.renderCard({ title, kategori: kat, kaynak: '', kaynakSayisi: 0, breaking: false });
  const url = await (upload || k.uploadPng)(png, { id: `bk-${story.id}`, now, dir: 'visuals' });
  return { url, kind: 'kart', credit: 'Haber Akışı', license: '', source_url: '', file: `kart:${story.id}`, stored: true };
}

async function findVisual(story, { entity = '', keywords = '', avoid = [], fetchImpl = fetch, now = Date.now(), upload, pixabayKey, hassas = false, baslik = '' } = {}) {
  const opts = { avoid: new Set(avoid) };
  const errors = [];
  if (hassas || story.hassas) {
    // Hassas olay: stok / arama / kategori fotoğrafı YOK. Yalnız yer ya da kurumun gerçek Vikipedi görseli
    // (varlık adı da hassas bir madde olmamalı: geçmiş bir kazanın/afetin fotoğrafı bu olaya aitmiş gibi görünür).
    try {
      const img = entity && !hassasOlay(entity) ? await entityImage(fetchImpl, entity, opts) : null;
      if (img) return { ...(await storeWikimedia(fetchImpl, img, { storyId: story.id, now, upload })), step: 'varlik' };
    } catch { /* kart */ }
    try { const kc = await baslikKarti(story, { baslik, now, upload }); return kc ? { ...kc, step: 'kart' } : null; } catch { return null; }
  }
  const steps = [
    ['varlik', () => entityImage(fetchImpl, entity, opts)],
    ['pixabay', () => pixabayImage(fetchImpl, keywords, { storyId: story.id, avoid: opts.avoid, now, upload, ...(pixabayKey !== undefined ? { apiKey: pixabayKey } : {}) })],
    ['arama', () => searchImage(fetchImpl, keywords, opts)],
    // 22 Aralık: kategori seçkisi (İstanbul/Ankara silüeti, Meclis…) habere ait olmadığı için alakasız görünüyordu.
    // Alakalı fotoğraf yoksa haberin KENDİ başlığıyla marka kartı (fotoğraf değil, yapay zekâ görseli değil).
    ['kart', () => baslikKarti(story, { baslik, now, upload })],
  ];
  for (const [step, fn] of steps) {
    try {
      const img = await fn();
      if (img) return { ...(await storeWikimedia(fetchImpl, img, { storyId: story.id, now, upload })), step };
    } catch (err) {
      errors.push(`${step}: ${err.message}`);
    }
  }
  return null; // sahte görsel üretilmez; bir sonraki turda yeniden denenir
}

module.exports = { PIXABAY_SIMGE, findVisual, baslikKarti, hassasOlay, pickImage, entityImage, searchImage, pixabayImage, pixabayRelevant, staleVisual, curatedCat, storeWikimedia, persistVisual, curatedImage, ownDrawing, CURATED, ALLOWED, UA };
