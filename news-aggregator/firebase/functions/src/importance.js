'use strict';

/**
 * Haber önemi: aynı olayı kaç FARKLI yayıncının verdiği ("hikâye" kümeleri) + tıklama tuzağı filtresi.
 *
 * Başlıklar sadeleştirilip (Türkçe karakter, ek) anahtar kelime köklerine ayrılır; iki başlık ortak kök oranı
 * yeterliyse aynı hikâye sayılır. Hikâyeler `notify_state/stories` belgesinde tutulur (bülten ve önemli son dakika
 * için). Saf fonksiyonlar; Firestore'a dokunmaz.
 */

const { fold } = require('./quiet-hours');

const STEM_LEN = 5; // "depremde", "depremin" → "depre"; "faizi", "faizin" → "faizi"
const STOPWORDS = new Set(`
  ve ile icin gibi daha cok son dakika bir iki uc bu su o da de mi mu mi ne neden nasil kim hangi en
  olan oldu olarak olmak olur ama fakat ancak veya yada hem her tum bazi buyuk yeni ilk sonra once
  karar aciklama acikladi acikladi dedi soyledi iste gore kadar uzere yonelik ilgili hakkinda yaptigi
  turkiye turk bugun yarin dun haber haberi video foto galeri canli izle
  dan den tan ten nin nun nın in un ya ye yi yu
`.trim().split(/\s+/));

/** Başlık → anahtar kök kümesi (dizi; sırasız). */
// Kısaltmalar açık hâliyle eşleşsin.
const ALIASES = { tcmb: ['merke', 'banka'], mb: ['merke', 'banka'], tbmm: ['meclis'], abd: ['amerika'], ab: ['avrup', 'birli'] };

function storyTokens(title) {
  // Kesme işaretinden sonraki ek ("Kupası'nda" → "nda") anahtar kelime değildir: 25 Aralık'ta kadın basketbol kupası
  // haberi yalnız "nda" ortak diye futbol kura haberiyle birleşti
  const eksiz = String(title || '').replace(/([\p{L}\d])['’‘`´]\p{Ll}{1,7}(?!\p{L})/gu, '$1');
  const words = fold(eksiz).replace(/[^a-z0-9]+/g, ' ').split(' ').flatMap((w) => ALIASES[w] || [w]);
  const out = new Set();
  for (const w of words) {
    if (w.length < 3 && !Object.values(ALIASES).flat().includes(w) || STOPWORDS.has(w) || /^\d{1,2}$/.test(w)) continue;
    out.add(w.slice(0, STEM_LEN));
  }
  return [...out];
}

// Her olayda geçen kökler: tek başlarına iki haberi aynı olay yapmaz ("3 kişi hayatını kaybetti": Konya'daki çökme ile
// Saraybosna'daki yangın 25 Aralık'ta böyle birleşti)
const GENEL_KOK = new Set(['kisi', 'hayat', 'kaybe', 'yaral', 'olu', 'olen', 'vatan', 'belli', 'milyo', 'milya', 'yuzde',
  // 26 Aralık: "Faciada … hayatını kaybedenlerin sayısı 5'e yükseldi" Gazze haberiyle, "şüpheliler adliyeye sevk edildi" iki ayrı soruşturmayla birleşti
  'sayis', 'yukse', 'bilan', 'facia', 'suphe', 'adliy', 'sevk', 'gozal', 'tutuk', 'sorus', 'opera', 'yakal', 'duyur', 'acikl',
  'edild', 'alind', 'alina', 'yapil', 'veril']);

/** İki başlık aynı hikâye mi? Ortak kök ≥ 2 (en az biri olaya özgü) ve küçük kümenin yarısı. */
function sameStory(a, b) {
  if (!a.length || !b.length) return false;
  const B = new Set(b);
  let common = 0;
  let ozgu = 0;
  for (const t of a) if (B.has(t)) { common += 1; if (!GENEL_KOK.has(t)) ozgu += 1; }
  const oran = common / Math.min(a.length, b.length);
  // %40'a gevşetme denendi (25 Aralık, 1200 haber): 166 yeni çiftin çoğu yanlıştı ("şüpheli adliyeye sevk", "Resmî Gazete'de")
  return ozgu >= 1 && common >= 2 && oran >= 0.5;
}

/**
 * Aynı yerde aynı büyük olay (27 Aralık): Pendik'teki doğal gaz patlaması 6 ayrı habere bölündü, çünkü başlıklardaki
 * öteki kelimeler ("bilançosu gün ağarınca", "camlar kırıldı") ortak kök oranını %50'nin altına indiriyordu.
 * Anahtar: ilçe (ya da büyükşehir dışı il) + olay türü; ikisi de aynıysa ve arada en çok 12 saat varsa aynı olaydır.
 * Yer ve tür belli değilse '' (yalnız başlık benzerliği geçerli).
 */
const OLAY_TURU = [['patlama', /patlama|patladi|infilak/], ['cokme', /\bcoktu|\bcokme|\bcoken|gocuk|(bina|duvar|kopru|insaat)\w* .{0,20}yikil/], ['yangin', /yangin|alevlere|alev aldi|kundak/], ['heyelan', /heyelan|toprak kaymasi/]];
// Olayın kendisi değil, üzerine söylenen: ayrı haber kalır
const OLAY_YORUM = /taziye|bassagligi|\buzman|mesaji?\b|depremlerde|satisa|tesaduf|anlatti|ruhsat|teselli|dikkat ceken/;
const OLAY_ARA_MS = 12 * 3_600_000;
const COK_OLAYLI = new Set(['istanbul', 'ankara', 'izmir']); // günde birkaç yangın olabilir: ilçe adı şart
function olayYeri(baslik, ozet = '') {
  const tur = OLAY_TURU.find(([, re]) => re.test(fold(baslik)));
  if (!tur || OLAY_YORUM.test(fold(baslik))) return '';
  const { ilceOf } = require('./ilk-bildirim');
  const { detectCities } = require('./cities');
  const ilk = String(ozet || '').split(/(?<=[.!?])\s/)[0];
  const ilce = ilceOf(baslik) || ilceOf(ilk);
  if (ilce) return `${tur[0]}:${ilce}`;
  const il = [baslik, ilk].map((t) => detectCities(t)).find((x) => x.length) || [];
  return il.length === 1 && !COK_OLAYLI.has(il[0]) ? `${tur[0]}:${il[0]}` : '';
}

// Tıklama tuzağı / magazin: bildirim ve bültene girmez (akışta görünmeye devam eder).
const CLICKBAIT = [
  /\bsok\b|\bsoke\b|sok eden|sok olacaksiniz/,
  /bakin ne (oldu|dedi|cikti)|gorenler sasirdi|herkes (bunu )?konusuyor|inanamayacaksiniz|merak edilen/,
  /\biste o\b|iste o an|iste detaylar|iste nedeni|iste cevabi/,
  /\bburc|\bfal\b|ruya tabiri|gunluk burc/,
  /\bmagazin|\bunlu (oyuncu|sarkici|isim)|sevgilisi|ask yasiyor|tatil pozu|bikinili|dekolte/,
  // yemek tarifi (tarif, tarifi, tarifleri) — "ücret tarifesi" (Resmî Gazete) tık tuzağı değildir
  /\btarif(i|leri)?\b|\bhangi gun\b.*\btatil/,
  // 23 Aralık: SEO/arama tuzağı başlıklar ("Son dakika deprem mi oldu? Az önce deprem nerede oldu? İl il AFAD son
  // depremler 23 Aralık 2026") haber değildir; hiçbir yerde (X, bildirim, bülten) kullanılmaz.
  /\b(mi|mu) (oldu|var|yok|acik|kapali|tatil)\b.*\?|nerede oldu|nerede mi|\bil il\b|son depremler|deprem listesi|kandilli son|ne zaman (yatacak|aciklanacak|odenecek)\b.*\?/,
  /\b(ocak|subat|mart|nisan|mayis|haziran|temmuz|agustos|eylul|ekim|kasim|aralik) 20\d\d$/,
];
// Haber olmayan içerik (burç, test, kendi programının tanıtımı): özet yazılmaz, sitede ve akışta yer almaz
const HABER_DEGIL = [
  /\bburc(lar\w*|una|unuz\w*)\b|\bburc yorum/, // "Burcu" kişi adıdır, elenmez
  /\bhangi\b.*\b(karakterisin|karakteri sizsiniz|unlusun|sehirsin)|\b(kisilik|zeka|bilgi) testi\b/,
  /\bekonomi masasi\b|\b(programi|bulteni)\b.*\b(canli yayinda|ekranlarda|youtube)\b/,
  /\bruya tabiri|\bgunluk fal\b|\btarot\b/,
];
const haberDegil = (title) => HABER_DEGIL.some((re) => re.test(fold(title)));
const isClickbait = (title) => CLICKBAIT.some((re) => re.test(fold(title)));

/** Ekonomi yayıncısının verdiği patlama/yangın/çökme haberi bildirimde "Ekonomi" başlığıyla gitmez (27 Aralık, Pendik). */
function olayKategorisi(cat, baslik) {
  if (cat !== 'ekonomi' || !OLAY_TURU.some(([, re]) => re.test(fold(baslik)))) return cat;
  return require('./sondakika-temizle').YURTDISI.test(fold(baslik)) ? 'dunya' : 'gundem';
}

/**
 * Yeni haberleri hikâye listesine işler (saf fonksiyon). Hikâye:
 *  { t: kökler, srcs: [yayıncı adları], first_ms, last_ms, title, url, source, image, cat, br: son dakika kaynağı mı,
 *    id: temsilci haber kimliği, sum: kısa özet (puanlama için), dev/pending_dev: gelişme anahtarları,
 *    notified_ms?/notified_level?/notified_srcs?/notify_count?: bildirim geçmişi }
 * Temsilci haber: son dakika kaynağından gelen varsa o, yoksa ilk gelen.
 */
function mergeStories(stories, articles, { now = Date.now(), devKeys = null } = {}) {
  const list = stories.map((s) => ({ ...s, srcs: [...s.srcs] }));
  const touched = new Set();
  for (const a of articles) {
    const d = a.data;
    const t = storyTokens(d.title || '');
    if (t.length < 2) continue;
    const src = d.source_name || d.source_id || '?';
    const ms = d.published_at && d.published_at.toMillis ? d.published_at.toMillis() : now;
    const rep = {
      id: a.id,
      title: d.title,
      url: d.original_url,
      source: d.source_name || '',
      image: d.image_url && d.has_original_image !== false ? d.image_url : '',
      cat: olayKategorisi((d.category_id && d.category_id.id) || '', d.title),
      // Puanlama başlığın yanında özeti de okur; belge boyutu için kısaltılır.
      sum: String(d.summary || '').slice(0, 140),
    };
    let s = list.find((x) => sameStory(x.t, t));
    if (!s) {
      const yer = olayYeri(d.title, d.summary);
      if (yer) s = list.find((x) => Math.abs(ms - (x.first_ms || x.last_ms || 0)) <= OLAY_ARA_MS && olayYeri(x.title, x.sum) === yer);
    }
    if (!s) {
      s = { t, srcs: [], first_ms: ms, last_ms: ms, br: false, ...rep };
      list.push(s);
    }
    if (!s.srcs.includes(src)) {
      // Kaynak karşılaştırması (uygulama: olay dosyası): ilk haber dışındaki yayıncıların başlığı.
      // Yanlış eşleşmeye karşı: 36 saat penceresi; başlık örtüşmesi zayıfsa `w` (olası ilgili) işaretlenir.
      if (s.srcs.length && a.id !== s.id && Math.abs(ms - s.first_ms) <= 36 * 3_600_000) {
        const T = new Set(s.t);
        const common = t.filter((x) => T.has(x)).length;
        const strong = common >= 3 || common / Math.min(t.length, s.t.length) >= 0.67;
        const item = { id: a.id, s: src, t: String(d.title || '').slice(0, 140), ms: Math.min(ms, now), ...(strong ? {} : { w: 1 }) };
        s.more = [...(s.more || []).filter((x) => x.id !== a.id), item].slice(0, 7);
      }
      s.srcs.push(src);
      // Faz 2 — gündem hızı: yayıncının habere katıldığı an (en fazla 12; belge boyutu için)
      s.seen = [...(s.seen || []), Math.min(ms, now)].slice(-12);
      // Faz 2 — çelişki: "sayı + birim" değerleri (birim başına en fazla 3 farklı değer)
      const { extractNums } = require('./trust');
      const nums = { ...(s.nums || {}) };
      for (const [unit, val] of extractNums(`${d.title || ''} ${d.summary || ''}`)) {
        const vals = nums[unit] || [];
        if (!vals.includes(val) && vals.length < 3) nums[unit] = [...vals, val];
      }
      if (Object.keys(nums).length) s.nums = Object.fromEntries(Object.entries(nums).slice(0, 6));
    }
    s.last_ms = Math.max(s.last_ms, ms);
    s.first_ms = Math.min(s.first_ms, ms);
    if (a.breaking && !s.br) {
      // Temsilci değişirse eski temsilci karşılaştırma listesinde kalsın
      if (s.id && s.id !== rep.id && s.source) {
        const prev = { id: s.id, s: s.source, t: String(s.title || '').slice(0, 140), ms: s.first_ms };
        s.more = [prev, ...(s.more || []).filter((x) => x.id !== prev.id && x.id !== rep.id)].slice(0, 7);
      }
      Object.assign(s, rep, { br: true });
    }
    // Olayın İLERLEMESİ (ölüm, gözaltı, istifa…): ilk kez görülen anahtarlar tekrar bildirimi için biriktirilir.
    if (devKeys) {
      const seen = new Set(s.dev || []);
      const fresh = devKeys(d.title, d.summary).filter((k) => !seen.has(k));
      if (fresh.length) {
        s.dev = [...seen, ...fresh];
        s.pending_dev = [...new Set([...(s.pending_dev || []), ...fresh])];
      }
    }
    touched.add(s);
  }
  return { stories: list, touched: [...touched] };
}

/**
 * Olay dosyası (uygulama): temsilci + diğer yayıncılar, en fazla 8; aynı yayıncı bir kez.
 * Öğe: { id, s: yayıncı, t: başlık, ms, w?: 1 (zayıf eşleşme) }.
 */
function storyItems(story) {
  const out = [{ id: story.id, s: story.source || (story.srcs || [])[0] || '', t: String(story.title || '').slice(0, 140), ms: story.first_ms }];
  for (const m of story.more || []) {
    if (out.some((x) => x.id === m.id || x.s === m.s)) continue;
    out.push(m);
  }
  return out.slice(0, 8);
}

/** Eski/tek kaynaklı hikâyeleri budar; belge boyutu sınırlı kalsın. */
function pruneStories(stories, { now = Date.now(), keepSinceMs = 0, max = 600 } = {}) {
  const cutoff = Math.min(now - 3 * 3_600_000, keepSinceMs || now);
  let kept = stories.filter((s) => s.last_ms >= now - 14 * 3_600_000 && (s.srcs.length >= 2 || s.last_ms >= cutoff));
  if (kept.length > max) {
    kept = kept.sort((a, b) => b.srcs.length - a.srcs.length || b.last_ms - a.last_ms).slice(0, max);
  }
  return kept;
}

module.exports = { olayYeri, haberDegil, storyTokens, sameStory, isClickbait, mergeStories, pruneStories, storyItems, STOPWORDS };
