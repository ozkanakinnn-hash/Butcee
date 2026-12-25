'use strict';

/**
 * SON DAKİKA NÖBETİ (25 Aralık 2026): hızlı kaynaklar dakikada bir okunur; acil haber 5 dakikalık ana turu beklemez.
 *
 * Akış: değişen akış varsa haberler yazılır → hikâye/bildirim (aynı kurallar) → yalnız ACİL haberin özeti → son dakika
 * masası → X (aynı kapılar, aynı kilit). Yeni haber yoksa veritabanına haber sorgusu gitmez.
 *
 * Ana tur ile aynı belgeleri (notify_state/*) yazdığı için ikisi asla birlikte çalışmaz: `locks/haber_tur`.
 *   ana tur: nöbet bitene kadar bekler (en çok 3 dk) · nöbet: ana tur sürüyorsa bu dakikayı atlar
 * Kapatmak: app_meta/social.nobet = false (en geç 10 dakikada geçerli olur). Kaynak listesi: app_meta/social.nobet_kaynaklar
 */

const { logger } = require('firebase-functions');
const kilit = require('./kilit');

const KILIT = 'haber_tur';
const NOBET_TTL = 175_000;
const HIZLI_KAYNAKLAR = ['aa-guncel', 'aa-dunya', 'trt-son-dakika', 'trt-dunya', 'ntv-son-dakika', 'ntv-gundem',
  'sozcu-sondakika', 'haberturk-manset', 'hurriyet-gundem', 'yenisafak-gundem'];
const YENILE_MS = 10 * 60_000; // kaynak ayarları ve kategoriler bellekte bu kadar tutulur
const HATA_BEKLE_MS = 5 * 60_000; // hata veren kaynak nöbette bu kadar atlanır (ana tur kendi kuralıyla dener)
const OZET_SINIR_MS = 60_000; // turun bu kadarı geçtiyse özet/X ana tura bırakılır
const X_SINIR_MS = 90_000;

/** Ana tur: nöbetin bitmesini bekler, sonra `fn`i kilitle çalıştırır. Önceki ana tur hâlâ sürüyorsa bu tur atlanır. */
async function anaTur(db, fn, { bekleMs = 180_000, uyu = (ms) => new Promise((r) => setTimeout(r, ms)), saat = Date.now } = {}) {
  const owner = kilit.newOwner();
  const bas = saat();
  let kilitli = true;
  try {
    while (!(await kilit.acquire(db, KILIT, { owner, now: saat() }))) {
      if (saat() - bas >= bekleMs) return { status: 'önceki tur sürüyor' };
      await uyu(3_000);
    }
  } catch (err) {
    kilitli = false; // kilit okunamıyorsa haber akışı durmasın
    logger.warn('Haber turu kilidi alınamadı', { error: err.message });
  }
  try { await fn(); } finally { if (kilitli) await kilit.release(db, KILIT, { owner }).catch(() => {}); }
  return { status: 'tamam' };
}

const yeniBellek = () => ({ at: 0, ayar: {}, kaynaklar: [], kategoriler: null, gorulen: new Set(), hata: new Map() });
const bellek = yeniBellek();

async function ayarlariYukle(db, m, now) {
  if (m.at && now - m.at < YENILE_MS) return;
  const ayar = (await db.doc('app_meta/social').get()).data() || {};
  const ids = Array.isArray(ayar.nobet_kaynaklar) && ayar.nobet_kaynaklar.length ? ayar.nobet_kaynaklar.slice(0, 15) : HIZLI_KAYNAKLAR;
  const snaps = await db.getAll(...ids.map((id) => db.doc(`sources/${id}`)));
  const eski = new Map(m.kaynaklar.map((k) => [k.id, k]));
  m.kaynaklar = snaps.filter((s) => s.exists && (s.data() || {}).is_active === true)
    .map((s) => ({ id: s.id, ref: s.ref, veri: { ...s.data(), ...((eski.get(s.id) || {}).durum || {}) }, durum: (eski.get(s.id) || {}).durum }));
  m.kategoriler = await require('./ingest').loadCategories(db);
  m.ayar = ayar;
  m.at = now;
  if (m.gorulen.size > 5000) m.gorulen = new Set([...m.gorulen].slice(-2500));
}

/** Acil haberin yayın adımları: özet → son dakika masası. Haber zaten yayındaysa yayıncı sayısı tazelenir. */
async function acilYayin(db, { now, gecen, runBriefs, tekHaber }) {
  const { acilHaber } = require('./editor-ozet');
  const [news, brief] = await Promise.all([db.doc('notify_state/news').get(), db.doc('notify_state/brief').get()]);
  const done = (brief.data() || {}).done || {};
  const acil = ((news.data() || {}).stories || []).filter((s) => s && s.id && now - (s.last_ms || 0) <= 30 * 60_000 && (s.srcs || []).length >= 2 && acilHaber(s));
  const out = { acil: acil.length };
  for (const s of acil.filter((x) => (done[x.id] || {}).pub).slice(0, 5)) await tekHaber(db, s.id, { now, n: s.srcs.length }).catch(() => {});
  if (acil.some((s) => !(done[s.id] || {}).pub) && gecen() < OZET_SINIR_MS) {
    const b = await runBriefs(db, { now, yalnizAcil: true });
    out.ozet = b.status === 'tamam' ? b.out.map((o) => o.status) : b.status;
  }
  return out;
}

/** Bir nöbet dakikası. `xGonder(db)`: X adımı (index.js verir; anahtarlar orada). */
async function runNobet(db, { now = Date.now(), m = bellek, fetchImpl, notifyOptions, xGonder, saat = Date.now,
  runBriefs = require('./editor-ozet').runBriefs, tekHaber = require('./sondakika-temizle').tekHaber, ilkBilgi = require('./ilk-bilgi').runIlkBilgi } = {}) {
  const bas = saat();
  const gecen = () => saat() - bas;
  await ayarlariYukle(db, m, now);
  if (m.ayar.nobet === false) return { status: 'kapalı' };
  const owner = kilit.newOwner();
  if (!(await kilit.acquire(db, KILIT, { owner, ttlMs: NOBET_TTL }))) return { status: 'ana tur' };
  try {
    const ing = require('./ingest');
    const sirada = m.kaynaklar.filter((k) => now - (m.hata.get(k.id) || 0) >= HATA_BEKLE_MS);
    const results = await ing.mapWithConcurrency(sirada, 5, async (k) => {
      const r = await ing.ingestSource(db, { id: k.id, ref: k.ref, data: () => k.veri }, m.kategoriler, { fetchImpl, now: new Date(now), nobet: true, gorulen: m.gorulen });
      if (r.error) m.hata.set(k.id, now);
      else if (r.durum) { k.durum = { ...(k.durum || {}), ...r.durum }; k.veri = { ...k.veri, ...r.durum }; }
      return r;
    });
    const added = results.reduce((n, r) => n + (r.added || 0), 0);
    const isaret = results.some((r) => (r.breakingArticles || []).length);
    if (!added && !isaret) return { status: 'yeni yok', hata: results.filter((r) => r.error).length };
    const { sendNewsNotifications } = require('./notify');
    // Yasaklı olay nöbette de atlanır (liste ana turdaki gibi yüklenir)
    try { await require('./yasak').loadActive(db); } catch { /* ana turda yeniden denenir */ }
    const bildirim = await sendNewsNotifications(db, results, m.kategoriler, { now, ...(notifyOptions || {}) });
    const out = { status: 'tamam', added, bildirim: (bildirim && bildirim.sent) || 0 };
    try { Object.assign(out, await acilYayin(db, { now, gecen, runBriefs, tekHaber })); } catch (err) { out.ozetHata = err.message.slice(0, 160); }
    // Tek büyük yayıncıdan acil haber: yalnız uygulamada "İlk bilgi" (hakem onayıyla)
    if (gecen() < X_SINIR_MS) try { const i = await ilkBilgi(db, { now }); if (i.yayinlanan) out.ilkBilgi = i.yayinlanan; } catch (err) { out.ilkHata = err.message.slice(0, 160); }
    if (xGonder && out.acil && gecen() < X_SINIR_MS && await kilit.acquire(db, 'x_yayin', { owner, ttlMs: NOBET_TTL })) {
      try { out.x = await xGonder(db); } catch (err) { out.xHata = err.message.slice(0, 160); } finally { await kilit.release(db, 'x_yayin', { owner }).catch(() => {}); }
    }
    return out;
  } finally {
    await kilit.release(db, KILIT, { owner }).catch(() => {});
  }
}

module.exports = { runNobet, anaTur, yeniBellek, HIZLI_KAYNAKLAR, KILIT };
