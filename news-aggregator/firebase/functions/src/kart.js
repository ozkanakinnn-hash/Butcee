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
const NAVY = '#0B1F3A';
const NAVY2 = '#16345F';
const RED = '#D62828';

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
function variantSvg({ title, kategori = '', kaynakSayisi = 0, tarih = '', variant }) {
  const red = variant === 'sondakika';
  const lines = wrap(title, 28, 4);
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
  <circle cx="92" cy="86" r="11" fill="${RED}"/>
  <text x="114" y="98" font-family="DejaVu Sans" font-weight="bold" font-size="34" fill="#FFFFFF">HABER AKIŞI</text>
  <rect x="${W - 380}" y="60" rx="22" width="300" height="48" fill="none" stroke="${GOLD}" stroke-width="3"/>
  <text x="${W - 230}" y="93" text-anchor="middle" font-family="DejaVu Sans" font-weight="bold" font-size="24" fill="${GOLD}">ÖNEMLİ GELİŞME</text>
  <text x="80" y="170" font-family="DejaVu Sans" font-weight="bold" font-size="26" fill="#9FB8DD">${esc(kat)}</text>`;
  const stat = kaynakSayisi >= 2
    ? `<text x="80" y="${H - 62}" font-family="DejaVu Sans" font-weight="bold" font-size="40" fill="${red ? '#FFFFFF' : GOLD}">${kaynakSayisi}</text>
  <text x="${80 + String(kaynakSayisi).length * 26 + 12}" y="${H - 64}" font-family="DejaVu Sans" font-size="26" fill="#C9D6EA">yayıncı bu haberi verdi</text>`
    : '';
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${W}" height="${H}" viewBox="0 0 ${W} ${H}">
  <defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="${NAVY}"/><stop offset="1" stop-color="${NAVY2}"/></linearGradient></defs>
  <rect width="${W}" height="${H}" fill="url(#g)"/>
  ${header}
  ${lines.map((l, i) => `<text x="80" y="${startY + i * lineH}" font-family="DejaVu Sans" font-weight="bold" font-size="${fontSize}" fill="#FFFFFF">${esc(l)}</text>`).join('\n  ')}
  <rect x="80" y="${H - 125}" width="${W - 160}" height="2" fill="rgba(255,255,255,0.25)"/>
  ${stat}
  <text x="${W - 80}" y="${H - 64}" text-anchor="end" font-family="DejaVu Sans" font-size="26" fill="#C9D6EA">${esc(red ? `Haber Akışı · ${tarih}` : tarih)}</text>
</svg>`;
}

function cardSvg({ title, kategori = '', kaynak = '', kaynakSayisi = 0, breaking = false, tarih = '', variant = '' }) {
  if (variant === 'sondakika' || variant === 'onemli') return variantSvg({ title, kategori, kaynakSayisi, tarih, variant });
  const lines = wrap(title, 30, 4);
  const fontSize = lines.length >= 4 ? 52 : 58;
  const lineH = Math.round(fontSize * 1.22);
  const startY = 330 - Math.round(((lines.length - 1) * lineH) / 2);
  const footer = [kaynak ? `Kaynak: ${kaynak}` : '', kaynakSayisi >= 2 ? `${kaynakSayisi} kaynakta` : ''].filter(Boolean).join('  ·  ');
  const badge = breaking ? 'SON DAKİKA' : String(kategori || 'GÜNDEM').toLocaleUpperCase('tr-TR');
  const badgeW = 40 + badge.length * 17;
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${W}" height="${H}" viewBox="0 0 ${W} ${H}">
  <defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="${NAVY}"/><stop offset="1" stop-color="${NAVY2}"/></linearGradient></defs>
  <rect width="${W}" height="${H}" fill="url(#g)"/>
  <rect x="0" y="0" width="${W}" height="10" fill="${breaking ? RED : '#7FA6E3'}"/>
  <circle cx="92" cy="86" r="11" fill="${RED}"/>
  <text x="114" y="98" font-family="DejaVu Sans" font-weight="bold" font-size="34" fill="#FFFFFF">HABER AKIŞI</text>
  <rect x="${W - 80 - badgeW}" y="62" rx="20" width="${badgeW}" height="44" fill="${breaking ? RED : 'rgba(255,255,255,0.14)'}"/>
  <text x="${W - 80 - badgeW / 2}" y="92" text-anchor="middle" font-family="DejaVu Sans" font-weight="bold" font-size="24" fill="#FFFFFF">${esc(badge)}</text>
  ${lines.map((l, i) => `<text x="80" y="${startY + i * lineH}" font-family="DejaVu Sans" font-weight="bold" font-size="${fontSize}" fill="#FFFFFF">${esc(l)}</text>`).join('\n  ')}
  <rect x="80" y="${H - 120}" width="${W - 160}" height="2" fill="rgba(255,255,255,0.25)"/>
  <text x="80" y="${H - 70}" font-family="DejaVu Sans" font-size="26" fill="#C9D6EA">${esc(footer)}</text>
  <text x="${W - 80}" y="${H - 70}" text-anchor="end" font-family="DejaVu Sans" font-size="26" fill="#C9D6EA">${esc(tarih)}</text>
</svg>`;
}

function fontFiles() {
  const dir = path.join(path.dirname(require.resolve('dejavu-fonts-ttf/package.json')), 'ttf');
  return [path.join(dir, 'DejaVuSans.ttf'), path.join(dir, 'DejaVuSans-Bold.ttf')];
}

/** PNG üretir (Buffer). */
function renderCard(opts) {
  const { Resvg } = require('@resvg/resvg-js');
  const r = new Resvg(cardSvg(opts), { font: { fontFiles: fontFiles(), loadSystemFonts: false, defaultFontFamily: 'DejaVu Sans' }, fitTo: { mode: 'width', value: W } });
  return r.render().asPng();
}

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
async function cardUrl({ id, title, kategori, kaynak, kaynakSayisi, breaking, now = Date.now(), bucket }) {
  try {
    const png = renderCard({
      title, kategori, kaynak, kaynakSayisi, breaking,
      tarih: new Intl.DateTimeFormat('tr-TR', { timeZone: 'Europe/Istanbul', day: 'numeric', month: 'long', hour: '2-digit', minute: '2-digit' }).format(new Date(now)),
    });
    const b = bucket || require('firebase-admin/storage').getStorage().bucket();
    const name = `cards/${dayKey(now)}/${String(id).replace(/[^A-Za-z0-9_-]/g, '').slice(0, 60) || 'kart'}.png`;
    const token = crypto.randomUUID();
    await b.file(name).save(png, { contentType: 'image/png', resumable: false, metadata: { cacheControl: 'public, max-age=604800', metadata: { firebaseStorageDownloadTokens: token } } });
    return `https://firebasestorage.googleapis.com/v0/b/${b.name}/o/${encodeURIComponent(name)}?alt=media&token=${token}`;
  } catch {
    return '';
  }
}

/** 7–10 gün önceki kart klasörlerini siler. */
async function cleanupCards(now = Date.now(), bucket) {
  try {
    const b = bucket || require('firebase-admin/storage').getStorage().bucket();
    for (let d = 7; d <= 10; d += 1) await b.deleteFiles({ prefix: `cards/${dayKey(now - d * 86_400_000)}/` });
  } catch {
    // önemli değil
  }
}

module.exports = { wrap, cardSvg, variantSvg, renderCard, cardUrl, cleanupCards, categoryLabel };
