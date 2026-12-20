'use strict';
/**
 * Son dakika VTR denemesi (GitHub Actions'ta çalışır): bir haberin fotoğrafı + başlığı + özeti ile seslendirmeli video.
 *   HABER_ID=<articles id> node scripts/vtr-deneme.js   → vtr-cikti/vtr-google.mp4, vtr-piper.mp4 (hangisi çalışırsa)
 * Google: GOOGLE_APPLICATION_CREDENTIALS (Cloud Text-to-Speech API açık olmalı). Piper: PIPER_MODEL=.onnx yolu.
 */
const fs = require('node:fs');
const path = require('node:path');
const k = require('../src/kart');
const v = require('../src/video-kart');
const ses = require('../src/seslendirme');

const val = (x) => (x == null ? x : 'stringValue' in x ? x.stringValue : 'booleanValue' in x ? x.booleanValue : 'integerValue' in x ? Number(x.integerValue)
  : 'mapValue' in x ? Object.fromEntries(Object.entries(x.mapValue.fields || {}).map(([a, b]) => [a, val(b)])) : 'arrayValue' in x ? (x.arrayValue.values || []).map(val) : null);

async function main() {
  const id = process.env.HABER_ID;
  const r = await fetch(`https://firestore.googleapis.com/v1/projects/haber-68a3c/databases/(default)/documents/articles/${id}`);
  const d = Object.fromEntries(Object.entries((await r.json()).fields).map(([a, b]) => [a, val(b)]));
  const title = String(d.ai_title || d.title).trim();
  const sentences = String((d.brief || {}).text || '').match(/[^.!?]+[.!?]/g) || [];
  // Özet: başlığı tekrar etmeyen ilk cümle
  const ozet = (sentences.find((x) => { const a = new Set(title.toLowerCase().split(/\s+/)); const w = x.toLowerCase().split(/\s+/); return w.filter((y) => a.has(y)).length / w.length < 0.45; }) || sentences[1] || '').trim();
  const vis = d.visual || {};
  const photo = vis.url ? await k.photoDataUri(vis.url) : '';
  const credit = vis.credit ? `Foto: ${vis.credit}` : '';
  const saat = new Intl.DateTimeFormat('tr-TR', { timeZone: 'Europe/Istanbul', hour: '2-digit', minute: '2-digit' }).format(new Date());
  const metin = ses.vtrScript({ title, ozet });
  console.log('BAŞLIK:', title, '\nÖZET:', ozet, '\nSESLENDİRME:', metin);
  const outDir = path.join(__dirname, '..', 'vtr-cikti');
  fs.mkdirSync(outDir, { recursive: true });
  const opts = { title, ozet, photo, credit, logo: k.logoDataUri(), saat, ticker: ozet || title };
  const yollar = [
    ['google-kadin-A', () => ses.googleTTS(metin, { token: process.env.TTS_TOKEN, voice: 'tr-TR-Wavenet-A' })],
    ['google-kadin-D', () => ses.googleTTS(metin, { token: process.env.TTS_TOKEN, voice: 'tr-TR-Wavenet-D' })],
  ];
  for (const [ad, fn] of yollar) {
    try {
      const a = await fn();
      const dur = Math.max(10, Math.ceil(a.saniye + 3));
      const mp4 = await v.renderVideo(opts, { ffmpegPath: 'ffmpeg', frameFn: v.vtrFrameSvg, dur, wav: a.wav });
      fs.writeFileSync(path.join(outDir, `vtr-${ad}.mp4`), mp4);
      console.log(`✔ ${ad}: ses ${a.saniye.toFixed(1)} sn, video ${dur} sn, ${mp4.length} bayt`);
    } catch (err) {
      console.log(`✘ ${ad}: ${err.message}`);
    }
  }
}
main().catch((e) => { console.error(e); process.exit(1); });
