'use strict';

/**
 * Faz 3 — telifsiz görsel kart: X gönderisine yayıncı fotoğrafı yerine KENDİ tasarımımız (logo + başlık + kategori).
 * SVG → PNG (@resvg/resvg-js), yazı tipi DejaVu Sans (serbest lisans, Türkçe karakter tam). 1200×675 (X önizleme oranı).
 * Firebase Storage'a `cards/<gün>/<kimlik>.png` olarak yüklenir, indirme bağlantısı Make'e `gorsel_kart` alanıyla gider.
 * Storage yoksa/hata olursa kart atlanır, gönderi görselsiz gider (eski davranış). 7 günden eski kartlar silinir.
 */

const path = require('node:path');
const crypto = require('node:crypto');

const W = 1200;
const H = 675;
// Kart paleti (sahibin referansı, 25 Aralık 2026): lacivert zemin, gök mavisi çizgi ve şerit, beyaz başlık.
// Kırmızı yalnız son dakikada.
const NAVY = '#0D1B2E';
const NAVY2 = '#0F2540';
const PANEL = '#16243A';
const MAVI = '#38B6F1';
const RED = '#E5353B';
const GRI = '#9FB0C6';
const CIZGI = '#2B3D57';
const X_HESAP = '@Haberakisiapp';
const FONT = 'font-family="DejaVu Sans"';
const KALIN = `${FONT} font-weight="bold"`;

const esc = (s) => String(s || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

/** Başlığı satırlara böler (yaklaşık karakter genişliği), en fazla `maxLines`, taşarsa "…". (saf fonksiyon) */
function wrap(text, maxChars = 30, maxLines = 4) {
  const words = String(text || '').replace(/\s+/g, ' ').trim().split(' ');
  const lines = [];
  let cur = '';
  for (const w of words) {
    const next = cur ? `${cur} ${w}` : w;
    if (next.length > maxChars && cur) {
      lines.push(cur);
      cur = w;
    } else cur = next;
  }
  if (cur) lines.push(cur);
  if (lines.length > maxLines) {
    const kept = lines.slice(0, maxLines);
    kept[maxLines - 1] = `${kept[maxLines - 1].replace(/[.,;:]?$/, '')}…`;
    return kept;
  }
  return lines;
}

const buyuk = (s) => String(s || '').toLocaleUpperCase('tr-TR');

/** DejaVu Sans Bold için yaklaşık metin genişliği (px). Satırlar buna göre bölünür: geniş harfli başlık taşmaz. */
function genislik(text, size) {
  let w = 0;
  for (const ch of String(text || '')) {
    w += /[ıiljİI.,:;'’!|]/.test(ch) ? 0.38 : ch === ' ' ? 0.35 : /[mwMW@%—]/.test(ch) ? 1.05 : /[frt()\-"]/.test(ch) ? 0.48 : /[A-ZÇĞÖŞÜ]/.test(ch) ? 0.79 : 0.7;
  }
  return w * size;
}
function satirla(text, size, maxW) {
  const lines = [];
  let cur = '';
  for (const w of String(text || '').replace(/\s+/g, ' ').trim().split(' ')) {
    const next = cur ? `${cur} ${w}` : w;
    if (cur && genislik(next, size) > maxW) { lines.push(cur); cur = w; } else cur = next;
  }
  if (cur) lines.push(cur);
  return lines;
}
/** Kutuya sığan en büyük yazı boyu; en küçükte de sığmazsa son satır "…" ile biter. */
function sigdir(text, { maxW, maxH, sizes, maxLines = 9 }) {
  for (const size of sizes) {
    const lines = satirla(text, size, maxW);
    if (lines.length <= maxLines && lines.length * size * 1.25 <= maxH) return { size, lines, lineH: Math.round(size * 1.25) };
  }
  const size = sizes[sizes.length - 1];
  const n = Math.max(1, Math.min(maxLines, Math.floor(maxH / (size * 1.25))));
  const lines = satirla(text, size, maxW).slice(0, n);
  let son = lines[n - 1];
  while (son.includes(' ') && genislik(`${son}…`, size) > maxW) son = son.slice(0, son.lastIndexOf(' '));
  lines[n - 1] = `${son.replace(/[.,;:]?$/, '')}…`;
  return { size, lines, lineH: Math.round(size * 1.25) };
}

const UST = 124; // üst çizginin altı
const ALT = 600; // alt çizgi
const KENAR = 56;

/** Marka işareti: koyu karede mavi liste simgesi + "HABER AKIŞI". */
function marka(x, y) {
  const s = (sx, sy, w) => `<rect x="${x + sx}" y="${y + sy}" width="${w}" height="4.6" rx="2.3" fill="${MAVI}"/>`;
  const n = (sy) => `<rect x="${x + 9}" y="${y + sy - 1}" width="6.6" height="6.6" rx="1.6" fill="${MAVI}"/>`;
  return `<rect x="${x}" y="${y}" width="46" height="46" rx="10" fill="#15395A"/>${n(11)}${s(18.5, 11, 19)}${n(21)}${s(18.5, 21, 13)}${n(31)}${s(18.5, 31, 16)}
  <text x="${x + 62}" y="${y + 32}" ${KALIN} font-size="26" fill="#FFFFFF">HABER AKIŞI</text>`;
}

/** Bütün kartların ortak çerçevesi: üstte marka, bölüm rozeti ve tarih; mavi çizgi; altta açıklama ve X hesabı. */
function cerceve({ rozet = '', kirmizi = false, sag = '', alt = '', govde = '', foto = '', credit = '' }) {
  const renk = kirmizi ? RED : MAVI;
  const izgara = [];
  for (let x = KENAR; x < W; x += 54.5) izgara.push(`M${x.toFixed(1)} ${UST}V${ALT}`);
  for (let y = UST + 52; y < ALT; y += 52) izgara.push(`M0 ${y}H${W}`);
  const rw = Math.round(genislik(buyuk(rozet), 16) + 30);
  const hw = Math.round(genislik(X_HESAP, 15) * 0.9 + 62);
  const zemin = foto
    ? `<image href="${foto}" xlink:href="${foto}" x="0" y="${UST}" width="${W}" height="${ALT - UST}" preserveAspectRatio="xMidYMid slice"/>
  <rect x="0" y="${UST}" width="${W}" height="${ALT - UST}" fill="url(#perde)"/>`
    : `<path d="M808 ${UST}H${W}V358L776 226Z" fill="url(#isik)" opacity="0.55"/><path d="M0 370L398 420L364 ${ALT}H0Z" fill="url(#isik)" opacity="0.5"/>
  <path d="${izgara.join('')}" stroke="#4C7FB0" stroke-opacity="0.13" fill="none"/>`;
  return `<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="${W}" height="${H}" viewBox="0 0 ${W} ${H}">
  <defs>
    <linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="${NAVY}"/><stop offset="1" stop-color="${NAVY2}"/></linearGradient>
    <linearGradient id="isik" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#16507A" stop-opacity="0.35"/><stop offset="1" stop-color="#1B5E8C" stop-opacity="0.75"/></linearGradient>
    <linearGradient id="perde" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${NAVY}" stop-opacity="0.12"/><stop offset="0.5" stop-color="${NAVY}" stop-opacity="0.3"/><stop offset="1" stop-color="${NAVY}" stop-opacity="0.92"/></linearGradient>
  </defs>
  <rect width="${W}" height="${H}" fill="url(#g)"/>
  ${zemin}
  <rect width="${W}" height="${UST}" fill="#0F1D31"/>
  <rect y="${UST - 3}" width="${W}" height="5" fill="${renk}"/>
  <rect y="${ALT}" width="${W}" height="${H - ALT}" fill="#0F1D31"/>
  <rect y="${ALT - 1}" width="${W}" height="2" fill="${renk}"/>
  ${marka(KENAR, 38)}
  ${rozet ? `<rect x="330" y="45" width="${rw}" height="33" rx="16.5" fill="${kirmizi ? RED : '#143352'}" stroke="${kirmizi ? RED : '#2C6C96'}"/><text x="${330 + rw / 2}" y="67.5" text-anchor="middle" ${KALIN} font-size="16" fill="${kirmizi ? '#FFFFFF' : MAVI}">${esc(buyuk(rozet))}</text>` : ''}
  ${sag ? `<text x="${W - KENAR}" y="71" text-anchor="end" ${FONT} font-size="24" fill="${GRI}">${esc(sag)}</text>` : ''}
  ${govde}
  ${credit ? `<text x="${W - KENAR}" y="${ALT - 12}" text-anchor="end" ${FONT} font-size="14" fill="#D5DFEC" fill-opacity="0.9">${esc(String(credit).slice(0, 80))}</text>` : ''}
  <text x="${KENAR}" y="${H - 31}" ${FONT} font-size="19" fill="${GRI}">${esc(alt || 'haberakisi.web.app')}</text>
  <rect x="${W - KENAR - hw}" y="${H - 55}" width="${hw}" height="36" rx="18" fill="${PANEL}" stroke="${CIZGI}"/>
  <path transform="translate(${W - KENAR - hw + 15} ${H - 45}) scale(0.68)" d="M18.24 2.25h3.31l-7.23 8.26 8.5 11.24h-6.66l-5.21-6.82-5.97 6.82H1.67l7.73-8.84L1.25 2.25H8.08l4.71 6.23zm-1.16 17.52h1.83L7.08 4.13H5.12z" fill="#C9D6E6"/>
  <text x="${W - KENAR - 15}" y="${H - 32}" text-anchor="end" ${FONT} font-size="15" fill="${GRI}">/ ${X_HESAP}</text>
</svg>`;
}

/** Kutu: yuvarlak köşe, ince kenar, solda renkli şerit. */
const kutu = (x, y, w, h, renk = MAVI, opak = 0.96) => `<rect x="${x + 0.5}" y="${y}" width="${w - 1}" height="${h}" rx="14" fill="${PANEL}" fill-opacity="${opak}" stroke="${CIZGI}"/><path d="M${x + 14} ${y - 0.5}A14 14 0 0 0 ${x} ${y + 14}V${y + h - 14}A14 14 0 0 0 ${x + 14} ${y + h + 0.5}A9 14 0 0 1 ${x + 5} ${y + h - 14}V${y + 14}A9 14 0 0 1 ${x + 14} ${y - 0.5}Z" fill="${renk}"/>`;

/** Haber kutusu: şerit + büyük harfli kategori + kalın başlık; (x, y, w, h) içinde ortalı. */
function haberKutusu({ x, y, w, h, kat = '', metin, renk = MAVI, sizes, opak, dar = false }) {
  const ic = 30;
  const katH = kat ? (dar ? 30 : 36) : 0;
  const f = sigdir(metin, { maxW: w - ic * 2 - 4, maxH: h - ic * (dar ? 0.9 : 1.7) - katH, sizes });
  const icerik = katH + f.lines.length * f.lineH;
  const ust = y + (h - icerik) / 2;
  return [kutu(x, y, w, h, renk, opak),
    kat ? `<text x="${x + ic}" y="${Math.round(ust + 20)}" ${KALIN} font-size="19" fill="${renk}">${esc(buyuk(kat))}</text>` : '',
    ...f.lines.map((l, i) => `<text x="${x + ic}" y="${Math.round(ust + katH + f.size * 0.98 + i * f.lineH)}" ${KALIN} font-size="${f.size}" fill="#FFFFFF">${esc(l)}</text>`)].filter(Boolean).join('\n  ');
}

/** Kutu yüksekliği: içeriği kadar (üst sınırla). */
function kutuBoyu({ metin, kat, w, enCok, sizes }) {
  const f = sigdir(metin, { maxW: w - 64, maxH: enCok - 51 - (kat ? 36 : 0), sizes });
  return Math.min(enCok, Math.round((kat ? 36 : 0) + f.lines.length * f.lineH + 60));
}

/**
 * Tek haber kartı (saf fonksiyon): ortada tek geniş kutu.
 * variant: 'sondakika' → kırmızı şerit ve rozet, 'onemli' → "ÖNEMLİ GELİŞME" rozeti.
 */
function cardSvg({ title, kategori = '', kaynak = '', kaynakSayisi = 0, breaking = false, tarih = '', variant = '' }) {
  const kirmizi = breaking || variant === 'sondakika';
  const kat = kategori && kategori !== 'Son Dakika' ? kategori : 'Gündem';
  const w = W - KENAR * 2;
  const sizes = [60, 54, 48, 44, 40, 36];
  const h = Math.max(230, kutuBoyu({ metin: title, kat, w, enCok: 400, sizes }));
  const alt = [kaynakSayisi >= 2 ? `${kaynakSayisi} kaynak doğruladı` : kaynak ? `Kaynak: ${kaynak}` : '', 'haberakisi.web.app'].filter(Boolean).join(' · ');
  return cerceve({
    rozet: kirmizi ? 'Son Dakika' : variant === 'onemli' ? 'Önemli Gelişme' : '', kirmizi, sag: tarih, alt,
    govde: haberKutusu({ x: KENAR, y: Math.round((UST + ALT) / 2 - h / 2), w, h, kat, metin: title, renk: kirmizi ? RED : MAVI, sizes }),
  });
}
const variantSvg = cardSvg;

/** Fotoğraflı kart: aynı çerçeve, ortada olayın lisanslı fotoğrafı, altta haber kutusu; fotoğraf hakkı sağ altta. */
function photoCardSvg({ title, kategori = '', breaking = false, tarih = '', photo, credit = '', kaynakSayisi = 0 }) {
  const kat = kategori && kategori !== 'Son Dakika' ? kategori : 'Gündem';
  const w = W - KENAR * 2;
  const sizes = [44, 40, 36, 32];
  const h = kutuBoyu({ metin: title, kat, w, enCok: 250, sizes });
  return cerceve({
    rozet: breaking ? 'Son Dakika' : '', kirmizi: breaking, sag: tarih, foto: photo, credit,
    alt: [kaynakSayisi >= 2 ? `${kaynakSayisi} kaynak doğruladı` : '', 'haberakisi.web.app'].filter(Boolean).join(' · '),
    govde: haberKutusu({ x: KENAR, y: ALT - (credit ? 38 : 26) - h, w, h, kat, metin: title, renk: breaking ? RED : MAVI, sizes, opak: 0.93 }),
  });
}

/**
 * Veri kartı (Gündem Analizi, akışlar, Resmî Gazete, piyasa): aynı çerçevede kutular. Saf fonksiyon.
 * maddeler: 2 madde yan yana, 3 madde alt alta, 4 madde 2×2 · satirlar: ad / değer / değişim · yoksa başlık + alanlar.
 * @param {{rozet: string, baslik?: string, sag?: string, alanlar?: Array<{ad, deger}>, satirlar?: Array<{ad, deger, degisim?, yukari?}>, alt?: string}} o
 */
function veriKartiSvg({ rozet, baslik = '', sag = '', alanlar = [], satirlar = [], maddeler = [], alt = '' }) {
  const w = W - KENAR * 2;
  const bas = UST + 30;
  const son = ALT - 28;
  const orta = (UST + ALT) / 2 + 1;
  const parts = [];
  if (maddeler.length) {
    const m = maddeler.slice(0, 4);
    if (m.length === 3) {
      const h = Math.floor((son - bas - 32) / 3);
      m.forEach((x, i) => parts.push(haberKutusu({ x: KENAR, y: bas + i * (h + 16), w, h, kat: x.kat, metin: x.metin, sizes: [30, 28, 26, 24], dar: true })));
    } else {
      const kol = m.length === 1 ? 1 : 2;
      const kw = kol === 1 ? w : (w - 24) / 2;
      const sizes = m.length === 4 ? [30, 28, 26, 24, 22] : [38, 34, 31, 28, 26];
      const enCok = m.length === 4 ? Math.floor((son - bas - 18) / 2) : son - bas;
      const h = m.length === 4 ? enCok : Math.max(250, ...m.map((x) => kutuBoyu({ metin: x.metin, kat: x.kat, w: kw, enCok, sizes })));
      const y0 = m.length === 4 ? bas : Math.round(orta - h / 2);
      m.forEach((x, i) => parts.push(haberKutusu({ x: KENAR + (i % kol) * (kw + 24), y: y0 + Math.floor(i / kol) * (h + 18), w: kw, h, kat: x.kat, metin: x.metin, sizes })));
    }
  } else if (satirlar.length) {
    const s = satirlar.slice(0, 4);
    const ust = baslik ? 46 : 0;
    const h = ust + s.length * 84 + 24;
    const y = Math.round(orta - h / 2);
    parts.push(kutu(KENAR, y, w, h));
    if (baslik) parts.push(`<text x="${KENAR + 30}" y="${y + 42}" ${KALIN} font-size="19" fill="${MAVI}">${esc(buyuk(baslik))}</text>`);
    s.forEach((r, i) => {
      const b = y + ust + 12 + i * 84 + 54;
      if (i) parts.push(`<line x1="${KENAR + 30}" y1="${b - 54}" x2="${W - KENAR - 30}" y2="${b - 54}" stroke="${CIZGI}"/>`);
      parts.push(`<text x="${KENAR + 30}" y="${b}" ${FONT} font-size="32" fill="${GRI}">${esc(r.ad)}</text>`,
        `<text x="800" y="${b}" text-anchor="end" ${KALIN} font-size="40" fill="#FFFFFF">${esc(r.deger)}</text>`,
        r.degisim ? `<text x="${W - KENAR - 30}" y="${b}" text-anchor="end" ${KALIN} font-size="30" fill="${r.yukari ? '#4CC38A' : '#FF7A7E'}">${r.yukari ? '▲' : '▼'} ${esc(r.degisim)}</text>` : '');
    });
  } else {
    const alanH = alanlar.length ? 104 : 0;
    const sizes = [54, 48, 44, 40, 36, 32];
    const bh = Math.max(alanlar.length ? 190 : 230, kutuBoyu({ metin: baslik, w, enCok: son - bas - alanH, sizes }));
    const y = Math.round(orta - (bh + alanH) / 2);
    parts.push(haberKutusu({ x: KENAR, y, w, h: bh, metin: baslik, sizes }));
    alanlar.slice(0, 3).forEach((a, i, l) => {
      const aw = (w - 18 * (l.length - 1)) / l.length;
      const x = KENAR + i * (aw + 18);
      const f = sigdir(a.deger, { maxW: aw - 44, maxH: 40, sizes: [28, 25, 22, 19, 17], maxLines: 1 });
      parts.push(`<rect x="${x}" y="${y + bh + 18}" width="${aw}" height="86" rx="14" fill="${PANEL}" stroke="${CIZGI}"/>`,
        `<text x="${x + 22}" y="${y + bh + 48}" ${FONT} font-size="18" fill="${GRI}">${esc(a.ad)}</text>`,
        `<text x="${x + 22}" y="${y + bh + 84}" ${KALIN} font-size="${f.size}" fill="#FFFFFF">${esc(f.lines[0])}</text>`);
    });
  }
  return cerceve({ rozet, sag, alt, govde: parts.filter(Boolean).join('\n  ') });
}

/** Veri kartını çizip yükler; hata olursa ''. */
async function veriKartUrl(opts, { id, now = Date.now(), bucket } = {}) {
  try {
    const { Resvg } = require('@resvg/resvg-js');
    const png = new Resvg(veriKartiSvg(opts), { font: { fontFiles: fontFiles(), loadSystemFonts: false, defaultFontFamily: 'DejaVu Sans' }, fitTo: { mode: 'width', value: W } }).render().asPng();
    return await uploadPng(png, { id, now, bucket });
  } catch {
    return '';
  }
}

/** Görseli indirir ve data URI yapar (JPEG/PNG, ≤ 6 MB); olmazsa ''. */
async function photoDataUri(url, fetchImpl = fetch) {
  try {
    if (!/^https:\/\//.test(String(url || ''))) return '';
    const r = await fetchImpl(url, { signal: AbortSignal.timeout(8000) });
    if (!r.ok) return '';
    const buf = Buffer.from(await r.arrayBuffer());
    if (buf.length < 2000 || buf.length > 6_000_000) return '';
    // Tür, sunucunun başlığına değil dosyanın imzasına göre (yanlış etiketli dosya çizilmez)
    const type = buf[0] === 0xff && buf[1] === 0xd8 ? 'image/jpeg' : buf.slice(0, 4).toString('hex') === '89504e47' ? 'image/png' : '';
    if (!type) return '';
    return `data:${type};base64,${buf.toString('base64')}`;
  } catch {
    return '';
  }
}

function fontFiles() {
  const dir = path.join(path.dirname(require.resolve('dejavu-fonts-ttf/package.json')), 'ttf');
  return [path.join(dir, 'DejaVuSans.ttf'), path.join(dir, 'DejaVuSans-Bold.ttf')];
}

/** PNG üretir (Buffer). */
function renderCard(opts) {
  const { Resvg } = require('@resvg/resvg-js');
  const svg = opts.photo ? photoCardSvg(opts) : cardSvg(opts);
  const r = new Resvg(svg, { font: { fontFiles: fontFiles(), loadSystemFonts: false, defaultFontFamily: 'DejaVu Sans' }, fitTo: { mode: 'width', value: W } });
  return r.render().asPng();
}

// ── Konu simgeleri (telifsiz, elle çizilmiş vektör) ─────────────────────────
// Her simge 100×100 kutuda, `stroke="currentColor"` yerine renk parametresiyle çizilir.
const ICONS = {
  deprem: (c) => `<polyline points="2,55 22,55 30,30 40,80 50,15 60,85 68,40 76,55 98,55" fill="none" stroke="${c}" stroke-width="7" stroke-linejoin="round" stroke-linecap="round"/>`,
  ekonomi: (c) => `<rect x="10" y="55" width="16" height="35" fill="${c}"/><rect x="34" y="40" width="16" height="50" fill="${c}"/><rect x="58" y="25" width="16" height="65" fill="${c}"/><polyline points="8,40 34,22 56,30 92,8" fill="none" stroke="${c}" stroke-width="6" stroke-linecap="round"/><polygon points="92,8 78,8 92,22" fill="${c}"/>`,
  faiz: (c) => `<circle cx="28" cy="28" r="14" fill="none" stroke="${c}" stroke-width="7"/><circle cx="72" cy="72" r="14" fill="none" stroke="${c}" stroke-width="7"/><line x1="80" y1="14" x2="20" y2="86" stroke="${c}" stroke-width="8" stroke-linecap="round"/>`,
  hava: (c) => `<g stroke="${c}" stroke-width="7" stroke-linecap="round"><line x1="50" y1="8" x2="50" y2="92"/><line x1="14" y1="29" x2="86" y2="71"/><line x1="14" y1="71" x2="86" y2="29"/><polyline points="40,14 50,24 60,14" fill="none"/><polyline points="40,86 50,76 60,86" fill="none"/></g>`,
  siber: (c) => `<rect x="20" y="44" width="60" height="46" rx="8" fill="${c}"/><path d="M32 44 V30 a18 18 0 0 1 36 0 V44" fill="none" stroke="${c}" stroke-width="8"/><circle cx="50" cy="64" r="7" fill="#0B1F3A"/>`,
  deniz: (c) => `<path d="M18 52 H82 L72 72 H28 Z" fill="${c}"/><rect x="46" y="22" width="6" height="30" fill="${c}"/><path d="M52 24 L72 44 H52 Z" fill="${c}"/><path d="M4 84 q12 -10 24 0 t24 0 t24 0 t24 0" fill="none" stroke="${c}" stroke-width="6"/>`,
  konut: (c) => `<polygon points="50,10 92,46 80,46 80,90 20,90 20,46 8,46" fill="${c}"/><rect x="42" y="62" width="16" height="28" fill="#0B1F3A"/>`,
  enerji: (c) => `<path d="M50 6 C50 6 18 46 18 64 a32 32 0 0 0 64 0 C82 46 50 6 50 6 Z" fill="${c}"/>`,
  dunya: (c) => `<g fill="none" stroke="${c}" stroke-width="6"><circle cx="50" cy="50" r="40"/><ellipse cx="50" cy="50" rx="18" ry="40"/><line x1="10" y1="50" x2="90" y2="50"/><path d="M16 30 H84 M16 70 H84"/></g>`,
  guvenlik: (c) => `<path d="M50 6 L88 20 V48 C88 72 70 88 50 96 C30 88 12 72 12 48 V20 Z" fill="${c}"/>`,
  saglik: (c) => `<path d="M38 10 H62 V38 H90 V62 H62 V90 H38 V62 H10 V38 H38 Z" fill="${c}"/>`,
  teknoloji: (c) => `<rect x="24" y="24" width="52" height="52" rx="6" fill="none" stroke="${c}" stroke-width="7"/><rect x="38" y="38" width="24" height="24" fill="${c}"/><g stroke="${c}" stroke-width="6"><path d="M36 6 V20 M50 6 V20 M64 6 V20 M36 80 V94 M50 80 V94 M64 80 V94 M6 36 H20 M6 50 H20 M6 64 H20 M80 36 H94 M80 50 H94 M80 64 H94"/></g>`,
  spor: (c) => `<circle cx="50" cy="50" r="40" fill="none" stroke="${c}" stroke-width="7"/><polygon points="50,30 68,43 61,64 39,64 32,43" fill="${c}"/>`,
  adalet: (c) => `<g stroke="${c}" stroke-width="6" fill="none"><line x1="50" y1="10" x2="50" y2="86"/><line x1="18" y1="24" x2="82" y2="24"/><path d="M18 24 L6 54 H30 Z M82 24 L70 54 H94 Z"/><line x1="30" y1="90" x2="70" y2="90"/></g>`,
  siyaset: (c) => `<path d="M10 40 L50 12 L90 40 Z" fill="${c}"/><g fill="${c}"><rect x="18" y="46" width="10" height="34"/><rect x="38" y="46" width="10" height="34"/><rect x="58" y="46" width="10" height="34"/><rect x="74" y="46" width="10" height="34"/><rect x="10" y="84" width="80" height="8"/></g>`,
  gundem: (c) => `<rect x="12" y="14" width="76" height="72" rx="6" fill="none" stroke="${c}" stroke-width="7"/><g fill="${c}"><rect x="24" y="28" width="52" height="10"/><rect x="24" y="46" width="52" height="6"/><rect x="24" y="58" width="52" height="6"/><rect x="24" y="70" width="34" height="6"/></g>`,
};

// Anahtar kelime → simge (Türkçe katlanmış metinde aranır; ilk eşleşen kazanır). Kategori yedektir.
const ICON_RULES = [
  ['deprem', /\bdeprem|\bsarsinti|\bafad\b|\bartci/],
  // Adli süreç (dava/duruşma) önce: "okul saldırısında duruşma" güvenlik değil adalet haberidir
  ['adalet', /\bmahkeme|\bdava\b|\bdurusma|\btutuklan|\bceza\b|\bsavcilik|\biddianame/],
  ['siber', /\bsiber|\bhack|\bveri(?:leri)? sizdir|\bsizinti|\bfidye yazilim/],
  ['deniz', /\bgemi|\bkaraya otur|\bliman|\bbogaz|\bdeniz kaza|\btanker/],
  ['hava', /\bkar yagis|\bkar nedeniyle|\bfirtina|\bsel\b|\bsagnak|\bdolu\b|\bmeteoroloji|\bturuncu kod|\bkirmizi kod/],
  ['konut', /\bkonut|\bkira\b|\bkiralik|\bev sahib|\bemlak|\btoki\b/],
  ['enerji', /\bpetrol|\bdogalgaz|\bdogal gaz|\belektrik fiyat|\bbrent|\benerji\b|\bakaryakit|\bbenzin|\bmotorin/],
  ['faiz', /\bfaiz|\benflasyon|\bppk\b|\bmerkez bankasi|\btufe\b/],
  ['guvenlik', /\bsaldiri\b|\bteror|\boperasyon|\bnato\b|\bsavunma|\bsavas\b|\bfuze|\basker/],
  ['siyaset', /\bmeclis|\btbmm\b|\bbakan\b|\bcumhurbaskani|\bsecim|\bkabine|\bkanun teklifi|\bkomisyon/],
  ['saglik', /\bsaglik|\bhastane|\bsalgin|\bgrip\b|\bvirus|\başı\b|\basi\b|\bilac/],
  ['teknoloji', /\byapay zeka|\bteknoloji|\btelefon|\buygulama\b|\byazilim|\bcip\b/],
  ['spor', /\bmac\b|\bgol\b|\blig\b|\bfutbol|\bbasketbol|\bmilli takim/],
  ['ekonomi', /\bborsa|\bdolar|\bkur\b|\basgari ucret|\bmaas|\bzam\b|\bihracat|\bbutce|\bikramiye|\bemekli/],
];
const CAT_ICON = { ekonomi: 'ekonomi', dunya: 'dunya', saglik: 'saglik', teknoloji: 'teknoloji', spor: 'spor', futbol: 'spor', basketbol: 'spor', savunma: 'guvenlik', 'cevre-iklim': 'hava', gundem: 'gundem' };

/** Haberin konusuna uygun simge adı (saf fonksiyon). */
function topicIcon({ title = '', sum = '', cat = '' } = {}) {
  const { fold } = require('./quiet-hours');
  const t = fold(`${title} ${sum}`);
  for (const [name, re] of ICON_RULES) if (re.test(t)) return name;
  return CAT_ICON[cat] || 'gundem';
}

/** Simgeyi (x,y) konumuna `size` boyunda yerleştirir. */
const iconAt = (name, x, y, size, color) => `<g transform="translate(${x} ${y}) scale(${size / 100})">${(ICONS[name] || ICONS.gundem)(color)}</g>`;

/** Başlıktaki çarpıcı sayı ("5,5", "14 milyon", "yüzde 40") — kartta büyük gösterilir; yoksa ''. */
function heroNumber(text) {
  const m = /(?:yüzde\s*)?(\d+(?:[.,]\d+)?)\s*(milyon|milyar|bin)?/iu.exec(String(text || ''));
  if (!m || /^(19|20)\d\d$/.test(m[1])) return '';
  const yuzde = /yüzde/i.test(m[0]) ? '%' : '';
  return `${yuzde}${m[1]}${m[2] ? ` ${m[2]}` : ''}`.trim();
}

/** Dizinin KAPAK görseli: günün konuları (en fazla 4), aynı kutu düzeninde. items: [{ baslik, icon, acil }] */
function coverSvg({ tarih = '', items = [] }) {
  return veriKartiSvg({ rozet: 'Öne Çıkanlar', sag: tarih, maddeler: items.slice(0, 4).map((it) => ({ metin: it.baslik, kat: it.acil ? 'Son dakika' : '' })), alt: 'Günün öne çıkanları · haberakisi.web.app' });
}

function renderSvg(svg) {
  const { Resvg } = require('@resvg/resvg-js');
  return new Resvg(svg, { font: { fontFiles: fontFiles(), loadSystemFonts: false, defaultFontFamily: 'DejaVu Sans' }, fitTo: { mode: 'width', value: W } }).render().asPng();
}

/** Kapak PNG. */
const renderCover = (opts) => renderSvg(coverSvg(opts));

// ── Yazısız konu sahnesi (dizinin tek görseli; Gemini görsel üretemezse) ─────
// Tema renkleri simgeye göre; arka planda konuya özgü desen (tohumla dağılan küçük simgeler), ortada büyük simge,
// halkalar ve ışık. İçinde HİÇ yazı yok. Tohum (haber kimliği) → aynı konu aynı görsel, farklı konu farklı görsel.
const SCENE_THEME = {
  deprem: ['#2B1D14', '#7A3B1D', '#F2A65A'], hava: ['#0E2A47', '#3E6E99', '#DDEBFA'], deniz: ['#06243D', '#0E5C80', '#7FD1E8'],
  siber: ['#071A1F', '#0F3D3E', '#4BE3B0'], konut: ['#1E1B2E', '#4A3F6B', '#F4C95D'], enerji: ['#14110A', '#4B3A12', '#F2B134'],
  faiz: ['#0B1F3A', '#16345F', '#E9B949'], ekonomi: ['#0B1F3A', '#1D4D3A', '#7DDC9A'], dunya: ['#0A1E3A', '#1F4E8C', '#9CC9F5'],
  guvenlik: ['#1A1D24', '#3A4254', '#C9D3E3'], saglik: ['#0F2A2E', '#1E5E66', '#F2F7F7'], teknoloji: ['#0D1430', '#2A3A8C', '#8FB3FF'],
  spor: ['#0E2A16', '#1F6B35', '#E8F5E9'], adalet: ['#221A12', '#5A4630', '#E8D7B5'], siyaset: ['#1C1530', '#4A3B7A', '#E3DAF7'],
  gundem: ['#0B1F3A', '#16345F', '#C9D6EA'],
};

function seeded(seed) {
  let h = 2166136261;
  for (const ch of String(seed || 'x')) h = Math.imul(h ^ ch.codePointAt(0), 16777619);
  return () => { h = Math.imul(h ^ (h >>> 15), 2246822507); h = Math.imul(h ^ (h >>> 13), 3266489909); return ((h ^= h >>> 16) >>> 0) / 4294967296; };
}

function sceneSvg({ icon = 'gundem', seed = '', acil = false }) {
  const [bg1, bg2, fg] = SCENE_THEME[icon] || SCENE_THEME.gundem;
  const rnd = seeded(`${icon}:${seed}`);
  const motif = [];
  for (let i = 0; i < 26; i++) {
    const size = 34 + Math.round(rnd() * 46);
    const x = Math.round(rnd() * (W - size));
    const y = Math.round(rnd() * (H - size));
    if (Math.abs(x + size / 2 - W / 2) < 260 && Math.abs(y + size / 2 - H / 2) < 230) continue; // ortayı boş bırak
    motif.push(`<g opacity="${(0.06 + rnd() * 0.1).toFixed(2)}" transform="rotate(${Math.round(rnd() * 40 - 20)} ${x + size / 2} ${y + size / 2})">${iconAt(icon, x, y, size, fg)}</g>`);
  }
  const accent = acil ? RED : fg;
  const wave = icon === 'deprem' || icon === 'saglik'
    ? `<polyline points="${Array.from({ length: 25 }, (_, i) => `${i * 50},${H / 2 + Math.round((rnd() - 0.5) * (i > 8 && i < 16 ? 260 : 60))}`).join(' ')}" fill="none" stroke="${accent}" stroke-width="5" opacity="0.35"/>`
    : '';
  return `<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="${W}" height="${H}" viewBox="0 0 ${W} ${H}">
  <defs>
    <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="${bg1}"/><stop offset="1" stop-color="${bg2}"/></linearGradient>
    <radialGradient id="glow" cx="0.5" cy="0.5" r="0.5"><stop offset="0" stop-color="${fg}" stop-opacity="0.35"/><stop offset="1" stop-color="${fg}" stop-opacity="0"/></radialGradient>
  </defs>
  <rect width="${W}" height="${H}" fill="url(#bg)"/>
  ${motif.join('\n  ')}
  ${wave}
  <circle cx="${W / 2}" cy="${H / 2}" r="300" fill="url(#glow)"/>
  <circle cx="${W / 2}" cy="${H / 2}" r="230" fill="none" stroke="${fg}" stroke-opacity="0.18" stroke-width="2"/>
  <circle cx="${W / 2}" cy="${H / 2}" r="185" fill="none" stroke="${accent}" stroke-opacity="0.45" stroke-width="4"/>
  <circle cx="${W / 2}" cy="${H / 2}" r="160" fill="${bg1}" fill-opacity="0.55"/>
  ${iconAt(icon, W / 2 - 110, H / 2 - 110, 220, fg)}
  <rect x="0" y="${H - 8}" width="${W}" height="8" fill="${accent}" opacity="0.8"/>
</svg>`;
}

/** Yazısız konu sahnesi PNG. */
const renderScene = (opts) => renderSvg(sceneSvg(opts));

const CAT_NAMES = {
  'son-dakika': 'Son Dakika', gundem: 'Gündem', ekonomi: 'Ekonomi', teknoloji: 'Teknoloji', spor: 'Spor', futbol: 'Futbol',
  dunya: 'Dünya', saglik: 'Sağlık', bilim: 'Bilim', 'kultur-sanat': 'Kültür Sanat', magazin: 'Magazin', otomobil: 'Otomobil',
  egitim: 'Eğitim', yasam: 'Yaşam', savunma: 'Savunma', havacilik: 'Havacılık', kripto: 'Kripto', 'cevre-iklim': 'Çevre',
  'resmi-gazete': 'Resmî Gazete', 'kamu-personeli': 'Kamu', basketbol: 'Basketbol',
};
/** Kategori kimliğinden etiket ("kultur-sanat" → "Kültür Sanat"). */
const categoryLabel = (id) => CAT_NAMES[id] || String(id || 'Gündem').replace(/-/g, ' ');

const dayKey = (ms) => new Date(ms + 3 * 3_600_000).toISOString().slice(0, 10);

/**
 * Kartı üretir, Storage'a yükler, herkese açık indirme bağlantısını döndürür. Hata → '' (gönderi kartsız gider).
 */
async function cardUrl({ id, title, kategori, kaynak, kaynakSayisi, breaking, now = Date.now(), bucket, photoUrl = '', credit = '', fetchImpl = fetch }) {
  try {
    // Olayın lisanslı görseli varsa fotoğraflı kart; indirilemezse yazılı kart
    const photo = photoUrl ? await photoDataUri(photoUrl, fetchImpl) : '';
    // Fotoğraf istenip indirilemediyse yazılı karta düşülmez (kartsız gider)
    if (photoUrl && !photo) return '';
    const png = renderCard({
      title, kategori, kaynak, kaynakSayisi, breaking, photo, credit,
      tarih: new Intl.DateTimeFormat('tr-TR', { timeZone: 'Europe/Istanbul', day: 'numeric', month: 'long', hour: '2-digit', minute: '2-digit' }).format(new Date(now)),
    });
    return await uploadPng(png, { id, now, bucket });
  } catch {
    return '';
  }
}

/** PNG'yi Storage'a (cards/<gün>/<id>.png) yükler, herkese açık indirme bağlantısını döndürür. Hata fırlatır. */
async function uploadPng(png, { id, now = Date.now(), bucket, contentType = 'image/png', ext = 'png', dir = 'cards' } = {}) {
  const b = bucket || require('firebase-admin/storage').getStorage().bucket();
  const name = `${dir}/${dayKey(now)}/${String(id).replace(/[^A-Za-z0-9_-]/g, '').slice(0, 60) || 'kart'}.${ext}`;
  const token = crypto.randomUUID();
  await b.file(name).save(png, { contentType, resumable: false, metadata: { cacheControl: 'public, max-age=604800', metadata: { firebaseStorageDownloadTokens: token } } });
  return `https://firebasestorage.googleapis.com/v0/b/${b.name}/o/${encodeURIComponent(name)}?alt=media&token=${token}`;
}

/** 7–10 gün önceki kart klasörlerini siler. */
async function cleanupCards(now = Date.now(), bucket) {
  try {
    const b = bucket || require('firebase-admin/storage').getStorage().bucket();
    for (let d = 7; d <= 10; d += 1) await b.deleteFiles({ prefix: `cards/${dayKey(now - d * 86_400_000)}/` });
    // Olay görselleri (lisanslı kopyalar) kitaplık/arama için 30 gün tutulur
    for (let d = 30; d <= 33; d += 1) await b.deleteFiles({ prefix: `visuals/${dayKey(now - d * 86_400_000)}/` });
  } catch {
    // önemli değil
  }
}

module.exports = { veriKartiSvg, veriKartUrl, fontFiles, photoCardSvg, photoDataUri, ICONS, topicIcon, heroNumber, coverSvg, renderCover, iconAt, sceneSvg, renderScene, SCENE_THEME,
  wrap, cardSvg, variantSvg, renderCard, cardUrl, uploadPng, cleanupCards, categoryLabel };
