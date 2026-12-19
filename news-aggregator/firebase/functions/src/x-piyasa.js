'use strict';

/**
 * Büyüme (Aralık 2026): hafta içi sabit saatli piyasa gönderisi — 09:30 "Güne başlarken", 18:30 "Günün kapanışı".
 * Veri: market/latest (döviz TCMB gösterge kuru, altın Truncgil). Emoji/bağlantı yok; sonda #dolar #altın #piyasalar.
 * Ayar (app_meta/social): x_piyasa=false → kapalı. enabled + x_enabled gerekir; dry_run'da yalnız kayıt.
 * Aynı gün + aynı oturum bir kez (notify_state/x_piyasa).
 */

const { Timestamp } = require('firebase-admin/firestore');

const fmt = (v, d) => new Intl.NumberFormat('tr-TR', { minimumFractionDigits: d, maximumFractionDigits: d }).format(v);
const arrow = (p) => (typeof p !== 'number' || !Number.isFinite(p) ? '' : ` (${p > 0 ? '▲' : p < 0 ? '▼' : '='} %${fmt(Math.abs(p), 2)})`);
const dayTr = (ms) => new Intl.DateTimeFormat('tr-TR', { timeZone: 'Europe/Istanbul', day: 'numeric', month: 'long', weekday: 'long' }).format(new Date(ms));
const dayKey = (ms) => new Intl.DateTimeFormat('en-CA', { timeZone: 'Europe/Istanbul' }).format(new Date(ms));

const LINE = {
  usdtry: (i) => `Dolar: ${fmt(i.value, 2)} TL${arrow(i.change_pct)}`,
  eurtry: (i) => `Euro: ${fmt(i.value, 2)} TL${arrow(i.change_pct)}`,
  gram_gold: (i) => `Gram altın: ${fmt(i.value, 0)} TL${arrow(i.change_pct)}`,
  gold_oz: (i) => `Ons altın: ${fmt(i.value, 0)} $${arrow(i.change_pct)}`,
};

/** X metni (saf). oturum: 'acilis' | 'kapanis'. */
function marketXText(market = {}, oturum = 'acilis', now = Date.now()) {
  const items = (market.items || []).filter((i) => LINE[i.id] && Number.isFinite(i.value));
  if (items.length < 2) return '';
  const head = oturum === 'kapanis' ? `Günün kapanışında piyasalar | ${dayTr(now)}` : `Güne başlarken piyasalar | ${dayTr(now)}`;
  const lines = items.map((i) => LINE[i.id](i));
  return `${head}\n\n${lines.join('\n')}\n\nDöviz: TCMB gösterge kuru · Altın: Truncgil\n\n#dolar #altın #piyasalar`.slice(0, 280);
}

async function postMarket(db, oturum, { fetchImpl = fetch, now = Date.now(), send } = {}) {
  const config = (await db.doc('app_meta/social').get()).data() || {};
  if (config.x_piyasa === false) return { status: 'kapalı' };
  if (config.enabled !== true || config.x_enabled !== true) return { status: 'X kapalı' };
  const stRef = db.doc('notify_state/x_piyasa');
  const st = (await stRef.get()).data() || {};
  const key = `${dayKey(now)}-${oturum}`;
  if (st.last === key) return { status: 'zaten gönderildi' };
  const market = (await db.doc('market/latest').get()).data() || {};
  const metin = marketXText(market, oturum, now);
  if (!metin) return { status: 'veri yok' };
  const logEntry = { at: Timestamp.fromMillis(now), tur: 'piyasa', story_id: `piyasa-${key}`, baslik: metin.split('\n')[0], kategori: 'ekonomi' };
  if (config.dry_run) {
    await db.collection('social_log').add({ ...logEntry, dry_run: true, x: metin });
    return { status: 'dry_run', metin };
  }
  const payload = { tur: 'piyasa', baslik: logEntry.baslik, metin, gorsel_kart: '', kategori: 'ekonomi', haber_id: logEntry.story_id, link: '' };
  const r = await (send || require('./x-gonder').sendX)(db, config, payload, { fetchImpl, now });
  await stRef.set({ last: key, at: now }, { merge: true });
  await db.collection('social_log').add({ ...logEntry, dry_run: false, x: metin, via: r.via || '' });
  return { status: 'gönderildi', via: r.via };
}

module.exports = { marketXText, postMarket };
