'use strict';

/**
 * WEB SİTESİ (26 Aralık 2026): ana sayfa, kategori sayfaları ve site haritası sunucuda çizilir; arama motoru haberleri
 * ilk yanıtta görür. Hosting "/", "/k/**", "/sitemap.xml", "/haber-sitemap.xml" → haberSayfasi fonksiyonu.
 *
 *  - Şablon: src/site/liste.html (hosting/public/index.html YOKTUR; olursa hosting onu verir, bu sayfa çalışmaz).
 *  - Arama motoruna yalnız güçlü haber sunulur (guclu): 3+ yayıncı ve maddeli özet. Diğerleri sitede kalır, "noindex" taşır:
 *    kısa ve çok sayıda otomatik özet Google'ın toplu içerik kuralına takılabilir.
 *  - Site haritası listesi site_meta/harita belgesinde birikir; 30 dakikada bir yalnız son 48 saat yeniden okunur.
 */

const fs = require('node:fs');
const path = require('node:path');

const SITE = 'https://haberakisi.web.app';
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const ms = (t) => (t && typeof t.toMillis === 'function' ? t.toMillis() : Number(t) || 0);
const iso = (t) => new Date(t).toISOString();
const saatli = (t) => new Date(t).toLocaleString('tr-TR', { timeZone: 'Europe/Istanbul', day: 'numeric', month: 'long', year: 'numeric', hour: '2-digit', minute: '2-digit' });

const SPOR = ['spor', 'futbol', 'basketbol', 'galatasaray', 'fenerbahce', 'besiktas', 'trabzonspor'];
// [kimlik, sekme adı, sayfa açıklaması]. Sıra sekme sırasıdır.
const KAT = [
  ['son-dakika', 'Son Dakika', 'Son dakika haberleri: birden çok yayıncının verdiği acil gelişmeler, kısa ve sade özetlerle.'],
  ['gundem', 'Gündem', 'Türkiye gündeminden haberler: birden çok yayıncıda yer alan olayların kısa ve sade özetleri.'],
  ['ekonomi', 'Ekonomi', 'Ekonomi haberleri: piyasalar, şirketler, faiz, enflasyon ve vergi gelişmelerinin kısa özetleri.'],
  ['dunya', 'Dünya', 'Dünyadan haberler: uluslararası gelişmelerin birden çok kaynaktan derlenen kısa özetleri.'],
  ['teknoloji', 'Teknoloji', 'Teknoloji haberleri: yapay zekâ, telefonlar, internet ve şirketlerden kısa özetler.'],
  ['bilim', 'Bilim', 'Bilim haberleri: araştırmalar, uzay ve keşiflerin kısa ve sade özetleri.'],
  ['spor', 'Spor', 'Spor haberleri: futbol, basketbol ve diğer dallardan kısa ve sade özetler.'],
  ['saglik', 'Sağlık', 'Sağlık haberleri: hastalıklar, tedaviler ve resmî açıklamaların kısa özetleri.'],
  ['egitim', 'Eğitim', 'Eğitim haberleri: okullar, sınavlar ve üniversitelerle ilgili gelişmelerin kısa özetleri.'],
  ['kamu-personeli', 'Kamu Personeli', 'Kamu personeli haberleri: memur alımları, atamalar ve özlük hakları.'],
  ['resmi-gazete', 'Resmî Gazete', "Resmî Gazete'de yayımlanan kararların kısa ve sade özetleri."],
];
const KAT_AD = Object.fromEntries(KAT.map(([id, ad]) => [id, ad]));
const DIGER_AD = { 'kultur-sanat': 'Kültür Sanat', magazin: 'Magazin' };
const katId = (a) => { const c = a.category_id; const id = String((c && c.id) || c || '').split('/').pop(); return SPOR.includes(id) ? 'spor' : id; };
/** Haberin asıl kategorisi: son dakika sekmesindeki haber önceki kategorisiyle anılır. */
const asilKat = (a) => { const id = katId(a); if (id !== 'son-dakika') return id; const o = String(a.kategori_once || ''); return o && o !== 'son-dakika' ? (SPOR.includes(o) ? 'spor' : o) : 'gundem'; };
const katAd = (id) => (id === 'son-dakika' ? 'Gündem' : KAT_AD[id] || DIGER_AD[id] || 'Gündem');

const yayinci = (a) => Math.max(Number(a.source_count) || 0, Number(a.brief && a.brief.n) || 0);
/** Sitede gösterilebilir mi? (saf) */
const gosterilir = (a) => Boolean(a && a.ilk_bilgi !== true && (a.verified === true || a.site_listed === true) && a.ai_title && a.brief && a.brief.text);
/** Arama motoruna sunulsun mu? (saf) */
const guclu = (a) => gosterilir(a) && yayinci(a) >= 3 && Array.isArray(a.brief.points) && a.brief.points.length >= 2;

/** <script type="application/ld+json">: "<" kaçışlıdır, haber metni etiketten çıkamaz. */
const ld = (o) => `<script type="application/ld+json">${JSON.stringify(o).replace(/</g, '\\u003c')}</script>`;
const zaman = (t) => `<time datetime="${iso(t)}">${esc(saatli(t))}</time>`;

// ── Liste sayfaları ──
let sablon = '';
const sablonOku = () => (sablon = sablon || fs.readFileSync(path.join(__dirname, 'site', 'liste.html'), 'utf8'));

function kart(a, now, buyuk) {
  const son = ms(a.breaking_at) && now - ms(a.breaking_at) < 2 * 3_600_000;
  // Yazılı marka kartı ('kart') fotoğraf değildir, başlığı ikinci kez yazar: uygulamadaki gibi gösterilmez
  const img = a.visual && a.visual.url && a.visual.kind !== 'kart' ? String(a.visual.url) : '';
  const stil = img ? ` style="background-image:url('${esc(img.replace(/['"()\\\s]/g, encodeURIComponent))}')"` : '';
  const etiket = `<span class="etiket">${son ? 'SON DAKİKA' : esc(katAd(katId(a)).toLocaleUpperCase('tr-TR'))}</span>`;
  const meta = `<div class="meta">${yayinci(a)} kaynak · ${zaman(ms(a.verified_at) || now)}</div>`;
  const href = `/h/${encodeURIComponent(a.id)}`;
  return buyuk
    ? `<a class="hero kart${son ? ' son' : ''}" href="${href}">${img ? `<div class="img"${stil}></div>` : ''}<div class="in">${etiket}<h2>${esc(a.ai_title)}</h2><p>${esc(a.brief.text)}</p>${meta}</div></a>`
    : `<a class="item kart${son ? ' son' : ''}${img ? '' : ' yazi'}" href="${href}">${img ? `<div class="th"${stil}></div>` : ''}<div>${etiket}<h3>${esc(a.ai_title)}</h3><p>${esc(a.brief.text)}</p>${meta}</div></a>`;
}

/** Saf: kategori ('' = ana sayfa) + haberler → HTML. `dolu`: haberi olan kategoriler (boş sekme gösterilmez). */
function renderListe(kat, rows, { dolu = new Set(), now = Date.now(), hata = false } = {}) {
  const bilgi = KAT.find(([id]) => id === kat);
  const l = rows.filter(gosterilir);
  const sekme = (id, ad) => `<a href="${id ? `/k/${id}` : '/'}"${id === kat ? ' aria-current="page"' : ''}>${esc(ad)}</a>`;
  const adres = `${SITE}${kat ? `/k/${kat}` : '/'}`;
  const v = {
    baslik: esc(kat ? `${bilgi[1]} haberleri — Haber Akışı` : 'Haber Akışı — Hızlı. Doğru. Sade.'),
    aciklama: esc(kat ? bilgi[2] : 'Birden çok yayıncıda yer alan gündem: son dakika, ekonomi, Resmî Gazete, deprem ve piyasalar. Kısa ve sade özetler.'),
    adres: esc(adres),
    robots: (l.length ? '' : '\n<meta name="robots" content="noindex">') + (kat ? '' : `\n${ld({ '@context': 'https://schema.org', '@type': 'WebSite', name: 'Haber Akışı', url: `${SITE}/` })}`),
    h1: esc(kat ? `${bilgi[1]} haberleri` : 'Gündem'),
    tarih: esc(new Date(now).toLocaleDateString('tr-TR', { timeZone: 'Europe/Istanbul', weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })),
    sekmeler: [sekme('', 'Tümü'), ...KAT.filter(([id]) => id === kat || id === 'gundem' || id === 'son-dakika' || dolu.has(id)).map(([id, ad]) => sekme(id, ad))].join(''),
    manset: l.length ? kart(l[0], now, true) : '',
    liste: l.length ? l.slice(1).map((a) => kart(a, now)).join('\n') : `<div class="bos">${hata ? 'Haberler şu an yüklenemedi. Biraz sonra yeniden deneyin.' : 'Bu kategoride şu an haber yok.'}</div>`,
  };
  return sablonOku().replace(/\{\{(\w+)\}\}/g, (_, k) => v[k]);
}

// ── Veri (bellek içi, 60 sn; asıl önbellek hosting CDN'indedir) ──
const bellek = new Map();
const TAZE_MS = 60_000;
async function haberler(db, kat = '', now = Date.now()) {
  const b = bellek.get(kat);
  if (b && now - b.at < TAZE_MS) return b.rows;
  try {
    let q = db.collection('articles').where('site_listed', '==', true);
    // Son dakika kaynaklarının gündem haberleri "son-dakika" kategorisiyle kayıtlı → Gündem ikisini birlikte gösterir
    const ids = kat === 'gundem' ? ['gundem', 'son-dakika'] : kat === 'spor' ? SPOR : kat ? [kat] : [];
    if (ids.length) q = q.where('category_id', 'in', ids.map((id) => db.doc(`categories/${id}`)));
    const s = await q.orderBy('verified_at', 'desc').limit(50).get();
    const rows = s.docs.map((d) => ({ id: d.id, ...d.data() }));
    bellek.set(kat, { at: now, rows });
    return rows;
  } catch (err) {
    if (b) return b.rows; // kısa kesintide son bilinen liste
    throw err;
  }
}

/** Saf: aynı kategoriden, ortak il/konu kelimesi çok olan önce; en çok 5. */
function ilgili(id, a, rows) {
  const { storyTokens } = require('./importance');
  const kok = new Set(storyTokens(a.ai_title || ''));
  const il = new Set(a.cities || []);
  const puan = (x) => [...new Set(storyTokens(x.ai_title))].filter((w) => kok.has(w)).length * 3 + (x.cities || []).filter((c) => il.has(c)).length * 2 + (guclu(x) ? 1 : 0);
  return rows.filter((x) => x.id !== id && gosterilir(x) && (!a.story_id || x.story_id !== a.story_id))
    .map((x) => ({ x, p: puan(x) + (asilKat(x) === asilKat(a) ? 2 : 0) })).filter((e) => e.p >= 2)
    .sort((m, n) => n.p - m.p || ms(n.x.verified_at) - ms(m.x.verified_at)).slice(0, 5).map((e) => e.x);
}

/** Yayıncıların kendi sayfaları: [{ ad, url }] (yayıncı başına bir, en çok 6). Bağlantısı bulunamayan yalnız adıyla kalır. */
async function kaynaklar(db, id, a) {
  const adlar = [...new Set([...(a.also_by || []), ...((a.brief && a.brief.srcs) || [])])].slice(0, 6);
  const url = new Map();
  if (a.source_name && a.original_url) url.set(a.source_name, a.original_url);
  const gerek = [];
  for (const i of a.story_items || []) if (i && i.id && i.id !== id && !i.w && adlar.includes(i.s) && !url.has(i.s) && !gerek.some((g) => g.s === i.s)) gerek.push(i);
  if (gerek.length) {
    try {
      const s = await db.getAll(...gerek.slice(0, 6).map((i) => db.doc(`articles/${i.id}`)), { fieldMask: ['original_url'] });
      s.forEach((d, n) => { const u = d.exists && d.get('original_url'); if (u) url.set(gerek[n].s, u); });
    } catch { /* bağlantısız da gösterilir */ }
  }
  return adlar.map((ad) => ({ ad, url: /^https?:\/\//.test(url.get(ad) || '') ? url.get(ad) : '' }));
}

// ── Site haritası ──
const HARITA = 'site_meta/harita';
const HARITA_ARA_MS = 30 * 60_000;
const PENCERE_MS = 48 * 3_600_000;
const SAKLA_MS = 29 * 24 * 3_600_000; // haberler 30 günde silinir
const HARITA_AZAMI = 3000;
const HARITA_KAT = ['son-dakika', 'gundem', 'ekonomi', 'dunya', 'spor']; // her gün haberi olan kategoriler

/** Saf: eski liste + pencereyi kapsayan yeni okuma. Penceredeki eski kayıt yeni okumada yoksa (gizlendi) düşer. */
function haritaBirlestir(eski, yeni, bas, now) {
  const l = [...eski.filter((e) => e.v < bas), ...yeni].filter((e) => e.v > now - SAKLA_MS);
  return l.sort((a, b) => b.v - a.v).slice(0, HARITA_AZAMI).map((e) => (e.v > now - PENCERE_MS ? e : { i: e.i, v: e.v }));
}

let haritaBellek = null;
async function harita(db, now = Date.now()) {
  if (haritaBellek && now - haritaBellek.at < HARITA_ARA_MS) return haritaBellek.liste;
  const ref = db.doc(HARITA);
  const d = (await ref.get()).data() || {};
  let liste = [];
  try { liste = JSON.parse(d.liste || '[]'); } catch { /* bozuksa baştan kurulur */ }
  let at = d.at || 0;
  if (now - at >= HARITA_ARA_MS) {
    const { Timestamp } = require('firebase-admin/firestore');
    // İlk kurulumda ya da uzun aradan sonra eksik günler de okunur
    const bas = Math.max(now - SAKLA_MS, Math.min(now - PENCERE_MS, at ? at - PENCERE_MS : 0));
    const s = await db.collection('articles').where('site_listed', '==', true).where('verified_at', '>=', Timestamp.fromMillis(bas)).orderBy('verified_at', 'desc')
      .select('verified_at', 'verified', 'site_listed', 'ilk_bilgi', 'ai_title', 'brief', 'source_count').limit(HARITA_AZAMI * 2).get();
    const yeni = s.docs.map((x) => ({ id: x.id, ...x.data() })).filter(guclu).map((a) => ({ i: a.id, v: ms(a.verified_at), t: String(a.ai_title).replace(/[\u0000-\u001f\ufffe\uffff]/g, ' ').slice(0, 200) }));
    liste = haritaBirlestir(liste, yeni, bas, now);
    at = now;
    await ref.set({ at, liste: JSON.stringify(liste) }); // tek metin alanı: binlerce dizin kaydı oluşmaz
  }
  haritaBellek = { at, liste };
  return liste;
}

const XML = '<?xml version="1.0" encoding="UTF-8"?>\n';
/** Saf: genel site haritası. */
function haritaXml(liste, dolu = []) {
  const u = (yol, t) => `<url><loc>${esc(SITE + yol)}</loc>${t ? `<lastmod>${iso(t)}</lastmod>` : ''}</url>`;
  const son = liste.length ? liste[0].v : 0;
  return `${XML}<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${[u('/', son), ...dolu.map((k) => u(`/k/${k}`)), u('/hakkinda'), u('/kunye'),
    ...liste.map((e) => u(`/h/${encodeURIComponent(e.i)}`, e.v))].join('\n')}\n</urlset>\n`;
}
/** Saf: haber site haritası (yalnız son 48 saat, en çok 1000). */
function haberXml(liste, now = Date.now()) {
  return `${XML}<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:news="http://www.google.com/schemas/sitemap-news/0.9">\n${liste.filter((e) => e.t && e.v > now - PENCERE_MS).slice(0, 1000)
    .map((e) => `<url><loc>${esc(`${SITE}/h/${encodeURIComponent(e.i)}`)}</loc><news:news><news:publication><news:name>Haber Akışı</news:name><news:language>tr</news:language></news:publication><news:publication_date>${iso(e.v)}</news:publication_date><news:title>${esc(e.t)}</news:title></news:news></url>`).join('\n')}\n</urlset>\n`;
}

const doluKat = (rows) => new Set(rows.filter(gosterilir).map(katId));

/** "/", "/k/<kategori>", site haritaları. @returns {Promise<boolean>} yol buraya ait miydi */
async function handle(db, req, res, { now = Date.now() } = {}) {
  const p = (req.path || '/').replace(/\/+$/, '') || '/';
  if (p === '/sitemap.xml' || p === '/haber-sitemap.xml') {
    try {
      const l = await harita(db, now);
      const xml = p === '/haber-sitemap.xml' ? haberXml(l, now) : haritaXml(l, HARITA_KAT);
      res.set('Cache-Control', 'public, max-age=300, s-maxage=900');
      res.status(200).type('application/xml').send(xml);
    } catch { res.set('Cache-Control', 'no-store'); res.status(503).type('text').send('Geçici hata'); }
    return true;
  }
  const kat = p === '/' ? '' : (/^\/k\/([a-z-]{2,30})$/.exec(p) || [])[1];
  if (kat === undefined) return false;
  if (kat && !KAT_AD[kat]) return false;
  try {
    const [ana, rows] = await Promise.all([haberler(db, '', now), haberler(db, kat, now)]);
    res.set('Cache-Control', 'public, max-age=60, s-maxage=120');
    res.status(200).type('html').send(renderListe(kat, rows, { dolu: doluKat(ana), now }));
  } catch (err) {
    require('firebase-functions').logger.error('Site sayfası çizilemedi', { yol: p, error: err.message });
    res.set('Cache-Control', 'no-store');
    res.status(503).type('html').send(renderListe(kat, [], { now, hata: true }));
  }
  return true;
}

const bellekSil = () => { bellek.clear(); haritaBellek = null; };

module.exports = { handle, renderListe, guclu, gosterilir, yayinci, ilgili, kaynaklar, haberler, harita, haritaBirlestir, haritaXml, haberXml, asilKat, katAd, KAT_AD, ld, zaman, ms, iso, esc, SITE, bellekSil };
