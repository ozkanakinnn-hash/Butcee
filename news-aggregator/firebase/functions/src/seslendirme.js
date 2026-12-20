'use strict';

/**
 * Seslendirme (Türkçe TTS) — son dakika VTR'si için. İki ücretsiz yol:
 *  1) Google Cloud Text-to-Speech (önerilen, ticari kullanım serbest): aylık ücretsiz kota (Standart 4M, WaveNet/Neural
 *     1M karakter). Bir VTR ~250 karakter → ayda binlerce video ücretsiz. Projede "Cloud Text-to-Speech API" açık olmalı;
 *     Cloud Functions hizmet hesabıyla (ek anahtar yok) çağrılır.
 *  2) Piper (açık kaynak, çevrimdışı): sunucuda ikili dosya + Türkçe ses modeli gerekir; ses modelinin LİSANSI ticari
 *     kullanım için ayrıca kontrol edilmeli. Yalnız deneme/yedek.
 * Çıktı: { wav: Buffer (16-bit PCM), saniye: number }.
 */

const { spawn } = require('node:child_process');

/** Seslendirme metni (saf): "Son dakika." + başlık + özet; kısaltmalar okunur hale getirilir. */
function vtrScript({ title, ozet = '' }) {
  const t = (s) => String(s || '').replace(/\s+/g, ' ').trim().replace(/[.!?…]*$/, '.');
  const okunur = (s) => s
    .replace(/\bTBMM\b/g, 'Meclis').replace(/\bAFAD\b/g, 'Afad').replace(/\bTCMB\b/g, 'Merkez Bankası')
    .replace(/%\s?(\d+(?:[.,]\d+)?)/g, 'yüzde $1').replace(/(\d),(\d)/g, '$1 virgül $2');
  return okunur(`Son dakika. ${t(title)}${ozet ? ` ${t(ozet)}` : ''}`).slice(0, 600);
}

/** WAV süresi (saf): RIFF başlığından. */
function wavSeconds(buf) {
  try {
    const byteRate = buf.readUInt32LE(28);
    let off = 12;
    while (off + 8 <= buf.length) {
      const id = buf.toString('ascii', off, off + 4);
      const size = buf.readUInt32LE(off + 4);
      if (id === 'data') return Math.min(size, buf.length - off - 8) / byteRate;
      off += 8 + size;
    }
  } catch { /* bozuk */ }
  return 0;
}

/** Google Cloud TTS (LINEAR16 = WAV). token: OAuth erişim jetonu (Cloud Functions'ta varsayılan hesap). */
// Varsayılan kadın sesi (sahibin tercihi, Aralık 2026). Türkçe WaveNet: A, C, D kadın; B, E erkek.
async function googleTTS(text, { token, voice = 'tr-TR-Wavenet-A', rate = 1.08, fetchImpl = fetch } = {}) {
  if (!token) {
    const { getApp } = require('firebase-admin/app');
    token = (await getApp().options.credential.getAccessToken()).access_token;
  }
  const res = await fetchImpl('https://texttospeech.googleapis.com/v1/text:synthesize', {
    method: 'POST',
    headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
    body: JSON.stringify({ input: { text }, voice: { languageCode: 'tr-TR', name: voice }, audioConfig: { audioEncoding: 'LINEAR16', speakingRate: rate, sampleRateHertz: 24000 } }),
    signal: AbortSignal.timeout(30_000),
  });
  const j = await res.json().catch(() => ({}));
  if (!res.ok || !j.audioContent) throw new Error(`Google TTS ${res.status}: ${String((j.error && j.error.message) || 'yanıt yok').slice(0, 160)}`);
  const wav = Buffer.from(j.audioContent, 'base64');
  return { wav, saniye: wavSeconds(wav) };
}

/** Piper (yerel ikili). model: .onnx yolu. */
function piperTTS(text, { bin = 'piper', model } = {}) {
  return new Promise((resolve, reject) => {
    const out = require('node:path').join(require('node:os').tmpdir(), `tts-${process.pid}-${Date.now()}.wav`);
    const p = spawn(bin, ['-m', model, '-f', out], { stdio: ['pipe', 'ignore', 'pipe'] }); // -m/-f eski ve yeni sürümde aynı
    let err = '';
    p.stderr.on('data', (d) => { err = (err + d).slice(-500); });
    p.on('error', reject);
    p.on('close', (code) => {
      const fs = require('node:fs');
      if (code !== 0) { reject(new Error(`piper ${code}: ${err}`)); return; }
      const wav = fs.readFileSync(out); fs.unlinkSync(out);
      resolve({ wav, saniye: wavSeconds(wav) });
    });
    p.stdin.end(text);
  });
}

module.exports = { vtrScript, wavSeconds, googleTTS, piperTTS };
