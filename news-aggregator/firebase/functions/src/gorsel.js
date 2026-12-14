'use strict';

/**
 * Doğrulanmış olaylar için TELİFSİZ görsel (yayıncı fotoğrafı asla kullanılmaz). Sıra:
 *  1) Wikipedia (tr) varlık sayfasının görseli — olaydaki yer / kurum / kişi (ör. "Türkiye Cumhuriyet Merkez Bankası").
 *     Dosya Wikimedia Commons'ta değilse (yerel "adil kullanım" görseli) KULLANILMAZ.
 *  2) Wikimedia Commons anahtar kelime araması (genel konu: "gold bars", "snow street").
 *  3) Kendi çizimimiz (kart.renderScene, yazısız) → Firebase Storage.
 * Lisans süzgeci: CC0, kamu malı, CC BY, CC BY-SA (ticari kullanım serbest; NC/ND yok). Atıf (yazar + lisans) belgeye yazılır,
 * uygulama görselin altında gösterir. Anahtar gerekmez; Wikimedia kuralı gereği tanımlayıcı User-Agent gönderilir.
 */

const UA = 'HaberAkisi/1.1 (https://haber-68a3c.web.app; haber ozeti uygulamasi)';
const COMMONS = 'https://commons.wikimedia.org/w/api.php';
const WIKI_TR = 'https://tr.wikipedia.org/w/api.php';
const TIMEOUT = 8000;

const ALLOWED = /^(cc0|cc-zero|public domain|pd\b|pd-|cc by(-sa)? ?\d|cc-by(-sa)?-\d|cc by(-sa)?$)/i;
const BAD_LICENSE = /\b(nc|nd)\b|non-?commercial|no ?deriv|fair use|adil kullan/i;
const BAD_TITLE = /logo|map|harita|flag|bayrak|coat[ _]of[ _]arms|arma|diagram|chart|grafik|signature|imza|icon|seal|mühür|banner|screenshot|ekran[ _]görüntüsü/i;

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

const IMAGEINFO = { prop: 'imageinfo', iiprop: 'url|size|mime|extmetadata', iiurlwidth: '1280', iiextmetadatafilter: 'LicenseShortName|Artist|UsageTerms' };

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
  for (const p of pages) {
    const img = pickImage(p, opts);
    if (img) return img;
  }
  return null;
}

/** 3) Kendi çizimimiz (yazısız sahne) → Storage. */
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
async function findVisual(story, { entity = '', keywords = '', avoid = [], fetchImpl = fetch, now = Date.now(), upload } = {}) {
  const opts = { avoid: new Set(avoid) };
  const errors = [];
  for (const [step, fn] of [['varlik', () => entityImage(fetchImpl, entity, opts)], ['arama', () => searchImage(fetchImpl, keywords, opts)]]) {
    try {
      const img = await fn();
      if (img) return { ...img, step };
    } catch (err) {
      errors.push(`${step}: ${err.message}`);
    }
  }
  try {
    return { ...(await ownDrawing(story, { now, upload })), step: 'cizim', ...(errors.length ? { note: errors.join('; ').slice(0, 160) } : {}) };
  } catch (err) {
    return null;
  }
}

module.exports = { findVisual, pickImage, entityImage, searchImage, ownDrawing, ALLOWED, UA };
