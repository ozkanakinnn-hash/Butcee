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
// Marka paleti (Aralık 2026): koyu antrasit + beyaz + kırmızı. Ad (NAVY) eski kodla uyum için kaldı.
const NAVY = '#16181D';
const NAVY2 = '#23262E';
const RED = '#E10600';
const GRI = '#A9AEB8';
const CIZGI = '#3A3E48';

// Uygulama logosu (assets/logo.png, 128 px): kartlarda "HABER AKIŞI" yazısının başında
let logoUri = null;
function logoDataUri() {
  if (logoUri === null) {
    try { logoUri = `data:image/png;base64,${require('node:fs').readFileSync(path.join(__dirname, '..', 'assets', 'logo.png')).toString('base64')}`; } catch { logoUri = ''; }
  }
  return logoUri;
}
/** Logo (yuvarlatılmış kare) + "HABER AKIŞI"; logo yoksa eski kırmızı nokta. (x, y): logonun sol üst köşesi. */
function brandMark(x, y, size, fontSize, dotColor = RED) {
  const uri = logoDataUri();
  const tx = x + size + Math.round(size * 0.35);
  const ty = y + Math.round(size / 2 + fontSize * 0.36);
  const mark = uri
    ? `<clipPath id="lg${x}${y}"><rect x="${x}" y="${y}" width="${size}" height="${size}" rx="${Math.round(size * 0.22)}"/></clipPath>
  <image href="${uri}" xlink:href="${uri}" x="${x}" y="${y}" width="${size}" height="${size}" clip-path="url(#lg${x}${y})"/>`
    : `<circle cx="${x + size / 2}" cy="${y + size / 2}" r="${Math.round(size / 4)}" fill="${dotColor}"/>`;
  return `${mark}
  <text x="${tx}" y="${ty}" font-family="DejaVu Sans" font-weight="bold" font-size="${fontSize}" fill="#FFFFFF">HABER AKIŞI</text>`;
}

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

/** Kartın SVG'si (saf fonksiyon). */
const GOLD = '#E9B949';

/**
 * Dizi kartları (flood.js): türüne göre kurgu.
 *  sondakika — üstte tam genişlik kırmızı "SON DAKİKA" şeridi, aciliyet
 *  onemli    — lacivert zemin, altın vurgu çizgisi ve "ÖNEMLİ GELİŞME" rozeti, büyük "N kaynak" göstergesi (teyit)
 */
function variantSvg({ title, kategori = '', kaynakSayisi = 0, tarih = '', variant, icon = '', hero = '' }) {
  const red = variant === 'sondakika';
  // Sol sütun başlık (dar satır), sağ sütun konu simgesi + çarpıcı sayı → üst üste binmez
  const lines = wrap(title, (icon || hero) ? 22 : 28, 4);
  const fontSize = lines.length >= 4 ? 50 : 56;
  const lineH = Math.round(fontSize * 1.22);
  const top = red ? 250 : 230;
  const startY = top + Math.max(0, Math.round(((4 - lines.length) * lineH) / 3));
  const kat = String(kategori || 'Gündem').toLocaleUpperCase('tr-TR');
  const header = red
    ? `<rect x="0" y="0" width="${W}" height="140" fill="${RED}"/>
  <circle cx="92" cy="70" r="12" fill="#FFFFFF"/>
  <text x="120" y="84" font-family="DejaVu Sans" font-weight="bold" font-size="44" fill="#FFFFFF">SON DAKİKA</text>
  <text x="${W - 80}" y="84" text-anchor="end" font-family="DejaVu Sans" font-weight="bold" font-size="28" fill="#FFE5E5">${esc(kat)}</text>`
    : `<rect x="0" y="0" width="${W}" height="10" fill="${GOLD}"/>
  ${brandMark(78, 62, 48, 34)}
  <rect x="${W - 380}" y="60" rx="22" width="300" height="48" fill="none" stroke="${GOLD}" stroke-width="3"/>
  <text x="${W - 230}" y="93" text-anchor="middle" font-family="DejaVu Sans" font-weight="bold" font-size="24" fill="${GOLD}">ÖNEMLİ GELİŞME</text>
  <text x="80" y="170" font-family="DejaVu Sans" font-weight="bold" font-size="26" fill="#9FB8DD">${esc(kat)}</text>`;
  const stat = kaynakSayisi >= 2
    ? `<text x="80" y="${H - 62}" font-family="DejaVu Sans" font-weight="bold" font-size="40" fill="${red ? '#FFFFFF' : GOLD}">${kaynakSayisi}</text>
  <text x="${80 + String(kaynakSayisi).length * 26 + 12}" y="${H - 64}" font-family="DejaVu Sans" font-size="26" fill="#C9D6EA">yayıncı bu haberi verdi</text>`
    : '';
  // Konuya özgü görsel: sağda büyük, soluk konu simgesi + varsa haberdeki çarpıcı sayı (her kart habere özgü)
  const art = icon ? `<g opacity="0.22">${iconAt(icon, W - 340, red ? 175 : 165, 240, '#FFFFFF')}</g>` : '';
  const heroSize = hero.length > 8 ? 52 : 68;
  const heroSvg = hero
    ? `<text x="${W - 220}" y="${H - 160}" text-anchor="middle" font-family="DejaVu Sans" font-weight="bold" font-size="${heroSize}" fill="${red ? '#FFFFFF' : GOLD}">${esc(hero)}</text>`
    : '';
  return `<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="${W}" height="${H}" viewBox="0 0 ${W} ${H}">
  <defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="${NAVY}"/><stop offset="1" stop-color="${NAVY2}"/></linearGradient></defs>
  <rect width="${W}" height="${H}" fill="url(#g)"/>
  ${art}
  ${heroSvg}
  ${header}
  ${lines.map((l, i) => `<text x="80" y="${startY + i * lineH}" font-family="DejaVu Sans" font-weight="bold" font-size="${fontSize}" fill="#FFFFFF">${esc(l)}</text>`).join('\n  ')}
  <rect x="80" y="${H - 125}" width="${W - 160}" height="2" fill="rgba(255,255,255,0.25)"/>
  ${stat}
  <text x="${W - 80}" y="${H - 64}" text-anchor="end" font-family="DejaVu Sans" font-size="26" fill="#C9D6EA">${esc(red ? `Haber Akışı · ${tarih}` : tarih)}</text>
</svg>`;
}

function cardSvg({ title, kategori = '', kaynak = '', kaynakSayisi = 0, breaking = false, tarih = '', variant = '', icon = '', hero = '' }) {
  if (variant === 'sondakika' || variant === 'onemli') return variantSvg({ title, kategori, kaynakSayisi, tarih, variant, icon, hero });
  const lines = wrap(title, 30, 4);
  const fontSize = lines.length >= 4 ? 52 : 58;
  const lineH = Math.round(fontSize * 1.22);
  const startY = 330 - Math.round(((lines.length - 1) * lineH) / 2);
  const footer = [kaynak ? `Kaynak: ${kaynak}` : '', kaynakSayisi >= 2 ? `${kaynakSayisi} kaynakta` : ''].filter(Boolean).join('  ·  ');
  const badge = breaking ? 'SON DAKİKA' : String(kategori || 'GÜNDEM').toLocaleUpperCase('tr-TR');
  const badgeW = 40 + badge.length * 17;
  return `<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="${W}" height="${H}" viewBox="0 0 ${W} ${H}">
  <defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="${NAVY}"/><stop offset="1" stop-color="${NAVY2}"/></linearGradient></defs>
  <rect width="${W}" height="${H}" fill="url(#g)"/>
  <rect x="0" y="0" width="${W}" height="10" fill="${breaking ? RED : '#7FA6E3'}"/>
  ${brandMark(78, 62, 48, 34)}
  <rect x="${W - 80 - badgeW}" y="62" rx="20" width="${badgeW}" height="44" fill="${breaking ? RED : 'rgba(255,255,255,0.14)'}"/>
  <text x="${W - 80 - badgeW / 2}" y="92" text-anchor="middle" font-family="DejaVu Sans" font-weight="bold" font-size="24" fill="#FFFFFF">${esc(badge)}</text>
  ${lines.map((l, i) => `<text x="80" y="${startY + i * lineH}" font-family="DejaVu Sans" font-weight="bold" font-size="${fontSize}" fill="#FFFFFF">${esc(l)}</text>`).join('\n  ')}
  <rect x="80" y="${H - 120}" width="${W - 160}" height="2" fill="rgba(255,255,255,0.25)"/>
  <text x="80" y="${H - 70}" font-family="DejaVu Sans" font-size="26" fill="#C9D6EA">${esc(footer)}</text>
  <text x="${W - 80}" y="${H - 70}" text-anchor="end" font-family="DejaVu Sans" font-size="26" fill="#C9D6EA">${esc(tarih)}</text>
</svg>`;
}

/**
 * 1.1.2 — Fotoğraflı kart: olayın lisanslı görseli tam zemin, altta koyu geçiş üstünde başlık; üstte marka ve
 * (son dakikaysa) kırmızı rozet; sağ altta fotoğraf hakkı (CC BY gereği atıf). Görsel data URI olarak gömülür.
 */
/** Kart rozeti: kırmızı (son dakika / gelişme) ya da beyaz zemin üstünde antrasit yazı. */
function rozetSvg(x, y, metin, kirmizi) {
  const w = Math.round(String(metin).length * 15 + 36);
  return `<rect x="${x}" y="${y}" width="${w}" height="42" rx="4" fill="${kirmizi ? RED : '#FFFFFF'}"/><text x="${x + w / 2}" y="${y + 29}" text-anchor="middle" font-family="DejaVu Sans" font-weight="bold" font-size="22" letter-spacing="1.5" fill="${kirmizi ? '#FFFFFF' : NAVY}">${esc(metin)}</text>`;
}
const buyuk = (t) => String(t || '').toLocaleUpperCase('tr-TR');

/** Fotoğraflı kart (yeni marka): üstte kırmızı çizgi + logo, altta rozet, başlık, kırmızı çizgi + tarih. */
function photoCardSvg({ title, kategori = '', breaking = false, tarih = '', photo, credit = '' }) {
  const lines = wrap(title, 34, 3);
  const fontSize = lines.length >= 3 ? 48 : 54;
  const lineH = Math.round(fontSize * 1.22);
  const lastY = H - 110;
  const firstY = lastY - (lines.length - 1) * lineH;
  const rozet = breaking ? 'SON DAKİKA' : buyuk(kategori && kategori !== 'Son Dakika' ? kategori : 'Gündem');
  return `<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="${W}" height="${H}" viewBox="0 0 ${W} ${H}">
  <defs>
    <linearGradient id="sh" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#000" stop-opacity="0.4"/><stop offset="0.3" stop-color="#000" stop-opacity="0"/>
      <stop offset="0.55" stop-color="${NAVY}" stop-opacity="0.45"/><stop offset="0.78" stop-color="${NAVY}" stop-opacity="0.9"/>
      <stop offset="1" stop-color="${NAVY}" stop-opacity="0.98"/>
    </linearGradient>
  </defs>
  <rect width="${W}" height="${H}" fill="${NAVY}"/>
  <image href="${photo}" xlink:href="${photo}" x="0" y="0" width="${W}" height="${H}" preserveAspectRatio="xMidYMid slice"/>
  <rect width="${W}" height="${H}" fill="url(#sh)"/>
  <rect x="0" y="0" width="${W}" height="6" fill="${RED}"/>
  ${brandMark(56, 40, 46, 26)}
  ${rozetSvg(56, firstY - fontSize - 58, rozet, breaking)}
  ${lines.map((l, i) => `<text x="56" y="${firstY + i * lineH}" font-family="DejaVu Sans" font-weight="bold" font-size="${fontSize}" fill="#FFFFFF">${esc(l)}</text>`).join('\n  ')}
  <rect x="56" y="${H - 78}" width="64" height="4" fill="${RED}"/>
  <text x="136" y="${H - 70}" font-family="DejaVu Sans" font-size="23" fill="${GRI}">${esc(tarih)}</text>
  ${credit ? `<text x="${W - 40}" y="${H - 22}" text-anchor="end" font-family="DejaVu Sans" font-size="17" fill="${GRI}" fill-opacity="0.85">${esc(String(credit).slice(0, 70))}</text>` : ''}
</svg>`;
}

/**
 * Fotoğrafsız veri kartı (Resmî Gazete, piyasa): antrasit zemin, rozet, başlık ve altta alan/değer sütunları ya da
 * satırlar. Fotoğraf kuralının tek istisnası (sahibin onayı, Aralık 2026). Saf fonksiyon.
 * @param {{rozet: string, baslik?: string, sag?: string, alanlar?: Array<{ad, deger}>, satirlar?: Array<{ad, deger, degisim?, yukari?}>, alt?: string}} o
 */
function veriKartiSvg({ rozet, baslik = '', sag = '', alanlar = [], satirlar = [], maddeler = [], alt = '' }) {
  const parts = [`<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="${W}" height="${H}" viewBox="0 0 ${W} ${H}">`,
    `<rect width="${W}" height="${H}" fill="${NAVY}"/><rect width="${W}" height="6" fill="${RED}"/>`, brandMark(56, 40, 46, 26),
    sag ? `<text x="${W - 56}" y="76" text-anchor="end" font-family="DejaVu Sans" font-size="24" fill="${GRI}">${esc(sag)}</text>` : ''];
  if (maddeler.length) {
    // Liste kartı (akış / gündem analizi): kırmızı çubuk + küçük kategori + kalın madde (en çok 4)
    parts.push(rozetSvg(56, 130, rozet, true));
    // Yükseklik içeriğe göre: sığmayan madde karta girmez (alt yazıyla çakışmasın)
    let y = 232;
    for (const m of maddeler.slice(0, 4)) {
      const satir = wrap(m.metin, 52, 2);
      const h = (m.kat ? 28 : 0) + satir.length * 38;
      if (y + h > H - 80) break;
      parts.push(`<rect x="56" y="${y - 2}" width="6" height="${h}" fill="${RED}"/>`);
      if (m.kat) parts.push(`<text x="80" y="${y + 18}" font-family="DejaVu Sans" font-size="20" letter-spacing="1" fill="${GRI}">${esc(buyuk(m.kat))}</text>`);
      satir.forEach((l, j) => parts.push(`<text x="80" y="${y + (m.kat ? 28 : 0) + 28 + j * 38}" font-family="DejaVu Sans" font-weight="bold" font-size="30" fill="#FFFFFF">${esc(l)}</text>`));
      y += h + 26;
    }
  } else if (satirlar.length) {
    parts.push(rozetSvg(56, 150, rozet, true));
    if (baslik) parts.push(`<text x="${56 + String(rozet).length * 15 + 60}" y="180" font-family="DejaVu Sans" font-size="26" fill="${GRI}">${esc(baslik)}</text>`);
    satirlar.slice(0, 4).forEach((r, i) => {
      const y = 290 + i * 100;
      parts.push(`<text x="56" y="${y}" font-family="DejaVu Sans" font-size="34" fill="${GRI}">${esc(r.ad)}</text>`,
        `<text x="760" y="${y}" text-anchor="end" font-family="DejaVu Sans" font-weight="bold" font-size="40" fill="#FFFFFF">${esc(r.deger)}</text>`,
        r.degisim ? `<text x="${W - 56}" y="${y}" text-anchor="end" font-family="DejaVu Sans" font-weight="bold" font-size="32" fill="${r.yukari ? '#2EBD6B' : RED}">${r.yukari ? '▲' : '▼'} ${esc(r.degisim)}</text>` : '',
        i < Math.min(satirlar.length, 4) - 1 ? `<line x1="56" y1="${y + 30}" x2="${W - 56}" y2="${y + 30}" stroke="${CIZGI}"/>` : '');
    });
  } else {
    parts.push(rozetSvg(56, 170, rozet, true));
    const lines = wrap(baslik, 34, 3);
    lines.forEach((l, i) => parts.push(`<text x="56" y="${290 + i * 66}" font-family="DejaVu Sans" font-weight="bold" font-size="54" fill="#FFFFFF">${esc(l)}</text>`));
    if (alanlar.length) {
      parts.push(`<line x1="56" y1="460" x2="${W - 56}" y2="460" stroke="${CIZGI}" stroke-width="2"/>`);
      alanlar.slice(0, 3).forEach((a, i) => {
        const x = 56 + i * 380;
        parts.push(`<text x="${x}" y="510" font-family="DejaVu Sans" font-size="24" fill="${GRI}">${esc(a.ad)}</text>`,
          `<text x="${x}" y="548" font-family="DejaVu Sans" font-weight="bold" font-size="28" fill="#FFFFFF">${esc(String(a.deger).slice(0, 24))}</text>`);
      });
    }
  }
  if (alt) parts.push(`<text x="56" y="${H - 30}" font-family="DejaVu Sans" font-size="20" fill="${GRI}">${esc(alt)}</text>`);
  parts.push('</svg>');
  return parts.filter(Boolean).join('\n');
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

/**
 * Dizinin KAPAK görseli: tarih + günün konuları, her biri kendi simgesiyle (en fazla 5). İçerik her gün farklı → benzersiz.
 * items: [{ baslik, icon, acil }]
 */
function coverSvg({ tarih = '', items = [] }) {
  const list = items.slice(0, 5);
  const rowH = list.length >= 5 ? 92 : 104;
  const top = 200;
  const rows = list.map((it, i) => {
    const y = top + i * rowH;
    const line = wrap(it.baslik, 44, 1)[0] || '';
    const c = it.acil ? RED : '#7FA6E3';
    return `<rect x="80" y="${y}" width="${W - 160}" height="${rowH - 14}" rx="16" fill="rgba(255,255,255,${i === 0 ? '0.12' : '0.07'})"/>
  <circle cx="132" cy="${y + (rowH - 14) / 2}" r="30" fill="rgba(255,255,255,0.10)"/>
  ${iconAt(it.icon, 110, y + (rowH - 14) / 2 - 22, 44, c)}
  <text x="184" y="${y + (rowH - 14) / 2 + 12}" font-family="DejaVu Sans" font-weight="bold" font-size="32" fill="#FFFFFF">${esc(line)}</text>`;
  }).join('\n  ');
  return `<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="${W}" height="${H}" viewBox="0 0 ${W} ${H}">
  <defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="${NAVY}"/><stop offset="1" stop-color="${NAVY2}"/></linearGradient></defs>
  <rect width="${W}" height="${H}" fill="url(#g)"/>
  <rect x="0" y="0" width="${W}" height="10" fill="${GOLD}"/>
  ${brandMark(78, 62, 48, 34)}
  <text x="${W - 80}" y="98" text-anchor="end" font-family="DejaVu Sans" font-size="28" fill="#C9D6EA">${esc(tarih)}</text>
  <text x="80" y="164" font-family="DejaVu Sans" font-weight="bold" font-size="40" fill="${GOLD}">GÜNÜN ÖNE ÇIKANLARI</text>
  ${rows}
</svg>`;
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

module.exports = { veriKartiSvg, veriKartUrl, fontFiles, logoDataUri, photoCardSvg, photoDataUri, ICONS, topicIcon, heroNumber, coverSvg, renderCover, iconAt, sceneSvg, renderScene, SCENE_THEME,
  wrap, cardSvg, variantSvg, renderCard, cardUrl, uploadPng, cleanupCards, categoryLabel };
