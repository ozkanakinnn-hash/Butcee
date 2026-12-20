'use strict';

/**
 * Video kart (Aralık 2026): fotoğraflı haber kartının 12 sn'lik kısa videosu (X'te video, fotoğraftan çok gösterim alır).
 * Tamamen kendi içeriğimiz: telifsiz fotoğraf (Pixabay/olayın kendi görseli) + kendi başlığımız/özetimiz + logo.
 *   0–9 sn  fotoğraf yavaşça yakınlaşır (Ken Burns); marka, başlık (0,6 sn) ve özet (2,6 sn) belirir
 *   9–12 sn kapanış: logo + "Haber Akışı · Doğrulanmış haberler"
 * Kareler resvg ile çizilir, ffmpeg (sunucuda ffmpeg-static) H.264 MP4'e dönüştürür. 1200×676, 24 fps.
 */

const { spawn } = require('node:child_process');

const W = 1200;
const H = 676; // H.264 için çift sayı
const NAVY = '#0B1F3A';
const RED = '#D62828';
const FPS = 24;
const DUR = 12;
const SON = 9; // kapanış ekranı başlangıcı (sn)

const esc = (s) => String(s || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
const clamp = (x) => Math.max(0, Math.min(1, x));
const ease = (x) => 1 - (1 - clamp(x)) ** 3; // yumuşak çıkış

function wrap(text, maxChars, maxLines) {
  const words = String(text || '').replace(/\s+/g, ' ').trim().split(' ');
  const lines = [];
  let cur = '';
  for (const w of words) {
    const next = cur ? `${cur} ${w}` : w;
    if (next.length > maxChars && cur) { lines.push(cur); cur = w; } else cur = next;
  }
  if (cur) lines.push(cur);
  if (lines.length > maxLines) {
    const kept = lines.slice(0, maxLines);
    kept[maxLines - 1] = `${kept[maxLines - 1].replace(/[.,;:]?$/, '')}…`;
    return kept;
  }
  return lines;
}

/** Saf fonksiyon: t (sn) anındaki karenin SVG'si. */
function frameSvg({ title, ozet = '', photo = '', credit = '', logo = '', breaking = false, tarih = '' }, t) {
  const titleLines = wrap(title, 30, 3);
  const ozetLines = wrap(ozet, 58, 3);
  const fs = titleLines.length >= 3 ? 50 : 56;
  const lh = Math.round(fs * 1.2);
  const ozetTop = H - 70 - ozetLines.length * 34;
  const titleTop = (ozetLines.length ? ozetTop - 26 : H - 110) - (titleLines.length - 1) * lh;
  const zoom = 1 + 0.12 * clamp(t / SON);
  const pw = W * zoom;
  const ph = H * zoom;
  const brand = ease((t - 0.2) / 0.6);
  const ta = ease((t - 0.6) / 0.8);
  const oa = ease((t - 2.6) / 0.8);
  const end = ease((t - SON) / 0.6);
  const logoImg = (x, y, s) => (logo ? `<clipPath id="lc${s}"><rect x="${x}" y="${y}" width="${s}" height="${s}" rx="${Math.round(s * 0.22)}"/></clipPath><image href="${logo}" xlink:href="${logo}" x="${x}" y="${y}" width="${s}" height="${s}" clip-path="url(#lc${s})"/>` : `<circle cx="${x + s / 2}" cy="${y + s / 2}" r="${s / 4}" fill="${RED}"/>`);
  return `<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="${W}" height="${H}" viewBox="0 0 ${W} ${H}">
  <defs><linearGradient id="sh" x1="0" y1="0" x2="0" y2="1">
    <stop offset="0" stop-color="#000" stop-opacity="0.45"/><stop offset="0.3" stop-color="#000" stop-opacity="0"/>
    <stop offset="0.45" stop-color="${NAVY}" stop-opacity="0.2"/><stop offset="0.75" stop-color="${NAVY}" stop-opacity="0.88"/>
    <stop offset="1" stop-color="${NAVY}" stop-opacity="0.98"/></linearGradient></defs>
  <rect width="${W}" height="${H}" fill="${NAVY}"/>
  ${photo ? `<image href="${photo}" xlink:href="${photo}" x="${(W - pw) / 2}" y="${(H - ph) / 2}" width="${pw}" height="${ph}" preserveAspectRatio="xMidYMid slice"/>` : ''}
  <rect width="${W}" height="${H}" fill="url(#sh)"/>
  <g opacity="${brand}">${logoImg(56, 42, 46)}<text x="118" y="76" font-family="DejaVu Sans" font-weight="bold" font-size="30" fill="#FFFFFF">HABER AKIŞI</text>
    ${breaking ? `<rect x="${W - 280}" y="40" rx="20" width="220" height="44" fill="${RED}"/><text x="${W - 170}" y="70" text-anchor="middle" font-family="DejaVu Sans" font-weight="bold" font-size="24" fill="#FFFFFF">SON DAKİKA</text>` : ''}</g>
  <g opacity="${ta}" transform="translate(0 ${Math.round((1 - ta) * 30)})">
    ${titleLines.map((l, i) => `<text x="60" y="${titleTop + i * lh}" font-family="DejaVu Sans" font-weight="bold" font-size="${fs}" fill="#FFFFFF">${esc(l)}</text>`).join('')}</g>
  <g opacity="${oa}">${ozetLines.map((l, i) => `<text x="60" y="${ozetTop + 20 + i * 34}" font-family="DejaVu Sans" font-size="26" fill="#DCE6F5">${esc(l)}</text>`).join('')}</g>
  ${credit ? `<text x="${W - 40}" y="${H - 20}" text-anchor="end" font-family="DejaVu Sans" font-size="17" fill="#C9D6EA" fill-opacity="0.85">${esc(String(credit).slice(0, 70))}</text>` : ''}
  ${tarih ? `<text x="60" y="${H - 20}" font-family="DejaVu Sans" font-size="18" fill="#C9D6EA" opacity="${oa}">${esc(tarih)}</text>` : ''}
  <g opacity="${end}"><rect width="${W}" height="${H}" fill="${NAVY}"/>
    ${logoImg(W / 2 - 60, 190, 120)}
    <text x="${W / 2}" y="390" text-anchor="middle" font-family="DejaVu Sans" font-weight="bold" font-size="54" fill="#FFFFFF">Haber Akışı</text>
    <text x="${W / 2}" y="445" text-anchor="middle" font-family="DejaVu Sans" font-size="28" fill="#9FB8DD">Doğrulanmış haberler · anında</text></g>
</svg>`;
}

/**
 * MP4 üretir (Buffer). ffmpegPath: sunucuda ffmpeg-static, yerelde "ffmpeg".
 * opts.photo/logo data URI olmalı (kart.photoDataUri / logoDataUri).
 */
async function renderVideo(opts, { ffmpegPath, fps = FPS, dur = DUR } = {}) {
  const { Resvg } = require('@resvg/resvg-js');
  const k = require('./kart');
  const bin = ffmpegPath || (() => { try { return require('ffmpeg-static'); } catch { return 'ffmpeg'; } })();
  // MP4 (faststart) boruya yazılamaz → geçici dosya (Cloud Functions'ta /tmp belleğe yazılır)
  const tmp = require('node:path').join(require('node:os').tmpdir(), `vk-${process.pid}-${Date.now()}.mp4`);
  const args = ['-y', '-f', 'image2pipe', '-c:v', 'png', '-framerate', String(fps), '-i', '-', '-c:v', 'libx264', '-pix_fmt', 'yuv420p',
    '-preset', 'veryfast', '-crf', '23', '-movflags', '+faststart', tmp];
  const ff = spawn(bin, args, { stdio: ['pipe', 'pipe', 'pipe'] });
  const out = [];
  let err = '';
  ff.stdout.on('data', (d) => out.push(d));
  ff.stdin.on('error', () => { /* ffmpeg erken kapanırsa hata 'close' ile döner */ });
  ff.stderr.on('data', (d) => { err = (err + d).slice(-2000); });
  const done = new Promise((resolve, reject) => {
    ff.on('error', reject);
    ff.on('close', (code) => {
      const fsm = require('node:fs');
      if (code !== 0) { try { fsm.unlinkSync(tmp); } catch { /* yok */ } reject(new Error(`ffmpeg ${code}: ${err.slice(-300)}`)); return; }
      try { const buf = fsm.readFileSync(tmp); fsm.unlinkSync(tmp); resolve(buf); } catch (e) { reject(e); }
    });
  });
  const fonts = k.fontFiles ? k.fontFiles() : undefined;
  let closed = false;
  ff.on('close', () => { closed = true; });
  const write = (buf) => new Promise((res) => (closed || ff.stdin.write(buf) ? res() : ff.stdin.once('drain', res)));
  for (let i = 0; i < fps * dur && !closed; i += 1) {
    const svg = frameSvg(opts, i / fps);
    const png = new Resvg(svg, { font: { fontFiles: fonts, loadSystemFonts: false, defaultFontFamily: 'DejaVu Sans' }, fitTo: { mode: 'width', value: W } }).render().asPng();
    await write(png);
  }
  ff.stdin.end();
  return done;
}

module.exports = { frameSvg, renderVideo, W, H, DUR };
