'use strict';

/**
 * Dış bekçi: Firebase'den BAĞIMSIZ sağlık denetimi (GitHub Actions, news-health.yml). Sunucu tümüyle dursa da çalışır.
 * Yalnız okur; paket kurmaz (Node'un kendisi yeter). Denetimler:
 *  - haber: son 90 dakikada yeni haber yok (sunucu, faturalandırma ya da kota durdu)
 *  - ic_bekci: sunucunun kendi bekçisi (saglikTick) 90 dakikadır çalışmadı → iç alarmlar gelmiyor
 *  - site: web sitesi açılmıyor
 * Sorun varsa Telegram'a yazar ve çalışma başarısız biter (GitHub e-postası). Denetimin kendisi çalışamazsa da başarısız biter.
 * Ortam: SA_FILE (hizmet hesabı dosyası), TG (Telegram anahtarı), MAX_MIN, SITE.
 */
const crypto = require('node:crypto');

const MIN = 60_000;
const API = (proje) => `https://firestore.googleapis.com/v1/projects/${proje}/databases/(default)/documents`;

/** Saf: okunan durum → sorun listesi. null = okunamadı. */
function degerlendir({ sonHaberMs, icBekciMs, siteKod }, now = Date.now(), maxDk = 90) {
  const dk = (t) => Math.round((now - t) / MIN);
  const out = [];
  if (sonHaberMs === null) out.push('Haber veritabanı okunamıyor.');
  else if (!sonHaberMs || now - sonHaberMs > maxDk * MIN) out.push(`${sonHaberMs ? `${dk(sonHaberMs)} dakikadır` : 'Hiç'} yeni haber çekilmiyor. Olası neden: Google Cloud faturalandırması, kota ya da çökme.`);
  if (icBekciMs === null) out.push('Sunucunun iç bekçi kaydı okunamıyor.');
  else if (!icBekciMs || now - icBekciMs > 90 * MIN) out.push(`Sunucunun kendi bekçisi ${icBekciMs ? `${dk(icBekciMs)} dakikadır` : 'hiç'} çalışmıyor; iç uyarılar gelmez.`);
  if (siteKod !== 200) out.push(`Web sitesi açılmıyor (${siteKod || 'yanıt yok'}).`);
  return out;
}

async function erisim(sa, fetchImpl, now = Date.now()) {
  const b = (o) => Buffer.from(JSON.stringify(o)).toString('base64url');
  const iat = Math.floor(now / 1000);
  const govde = `${b({ alg: 'RS256', typ: 'JWT' })}.${b({ iss: sa.client_email, scope: 'https://www.googleapis.com/auth/datastore', aud: 'https://oauth2.googleapis.com/token', iat, exp: iat + 600 })}`;
  const imza = crypto.createSign('RSA-SHA256').update(govde).sign(sa.private_key, 'base64url');
  const r = await fetchImpl('https://oauth2.googleapis.com/token', { method: 'POST', body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: `${govde}.${imza}` }), signal: AbortSignal.timeout(20_000) });
  if (!r.ok) throw new Error(`Google kimliği alınamadı (HTTP ${r.status})`);
  return (await r.json()).access_token;
}

const deger = (v) => (v ? v.stringValue ?? v.timestampValue ?? Number(v.integerValue ?? v.doubleValue) : undefined);

async function denetle({ sa, tg = '', site = 'https://haber-68a3c.web.app', maxDk = 90, now = Date.now(), fetchImpl = fetch, log = console.log }) {
  const kos = async (ad, f, yedek) => { try { return await f(); } catch (e) { log(`::warning::${ad}: ${e.message}`); return yedek; } };
  const istek = (u, o = {}) => fetchImpl(u, { ...o, signal: AbortSignal.timeout(20_000) });
  const json = async (r) => { if (!r.ok) throw new Error(`HTTP ${r.status}`); return r.json(); };
  const kok = API(sa.project_id);
  const jeton = await kos('Kimlik', () => erisim(sa, fetchImpl, now), '');
  const headers = jeton ? { authorization: `Bearer ${jeton}` } : {};
  const belge = async (yol) => { const r = await istek(`${kok}/${yol}`, { headers }); return r.status === 404 ? {} : (await json(r)).fields || {}; };

  // Haber listesi herkese açık okunur: hizmet hesabı bozulsa da bu denetim sürer
  const sonHaberMs = await kos('Haber', async () => {
    const q = { from: [{ collectionId: 'articles' }], orderBy: [{ field: { fieldPath: 'published_at' }, direction: 'DESCENDING' }], limit: 1 };
    const r = await json(await istek(`${kok}:runQuery`, { method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ structuredQuery: q }) }));
    return Date.parse(deger((((r[0] || {}).document || {}).fields || {}).published_at)) || 0;
  }, null);
  const icBekciMs = await kos('İç bekçi', async () => Number(deger((await belge('notify_state/saglik')).checked_at)) || 0, null);
  const siteKod = await kos('Site', async () => (await istek(`${site}/`)).status, 0);

  const sorunlar = degerlendir({ sonHaberMs, icBekciMs, siteKod }, now, maxDk);
  log(`Son haber: ${sonHaberMs ? new Date(sonHaberMs).toISOString() : '-'} | iç bekçi: ${icBekciMs ? new Date(icBekciMs).toISOString() : '-'} | site: ${siteKod}`);
  if (!sorunlar.length) return { sorunlar, telegram: null };
  for (const s of sorunlar) log(`::error::${s}`);
  let telegram = null;
  if (tg) {
    telegram = await kos('Telegram', async () => {
      const sahip = deger((await belge('app_meta/social')).owner_chat_id);
      if (!sahip) return 'sohbet kimliği yok';
      const r = await istek(`https://api.telegram.org/bot${tg}/sendMessage`, { method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ chat_id: sahip, text: ['Haber Akışı dış bekçi', ...sorunlar.map((s) => `• ${s}`)].join('\n') }) });
      return r.status;
    }, 'hata');
    log(`Telegram uyarısı: ${telegram}`);
  }
  return { sorunlar, telegram };
}

if (require.main === module) {
  (async () => {
    const sa = require('./init-admin').readServiceAccount(process.env.SA_FILE);
    const r = await denetle({ sa, tg: String(process.env.TG || '').replace(/\s/g, ''), maxDk: Number(process.env.MAX_MIN) || 90, ...(process.env.SITE ? { site: process.env.SITE } : {}) });
    process.exitCode = r.sorunlar.length ? 1 : 0;
  })().catch((e) => { console.log(`::error::Dış bekçi çalışmadı: ${e.message.split('\n')[0]}`); process.exitCode = 1; });
}

module.exports = { degerlendir, denetle };
