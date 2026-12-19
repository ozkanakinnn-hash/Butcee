'use strict';

/**
 * Döviz ve altın fiyat alarmı (1.1.2, C2): kullanıcı Piyasalar ekranında eşik koyar ("Gram altın 3.000 ₺'yi geçince").
 * Belge: price_alarms/{kurulum kimliği (32 hex)} { token, alarms: [{a, up, v}], updated } — uygulama yazar, sunucu okur.
 * Piyasa her güncellendiğinde (haber turu, 20 dk) eşiği geçen alarm yalnız o cihaza bildirilir ve silinir (tek seferlik).
 * Geçersiz bildirim jetonu → belge silinir. Kişisel bilgi yok; jeton yalnız bildirim için.
 */

const ASSETS = { usdtry: 'Dolar', eurtry: 'Euro', gram_gold: 'Gram altın', gold_oz: 'Ons altın' };
const fmt = (v, id) => {
  const d = id === 'usdtry' || id === 'eurtry' ? 2 : v >= 1000 ? 0 : 2;
  const n = new Intl.NumberFormat('tr-TR', { minimumFractionDigits: d, maximumFractionDigits: d }).format(v);
  return id === 'gold_oz' ? `${n} $` : `${n} ₺`;
};

/** Saf: alarm listesi + güncel değerler → {fired, kept}. */
function evaluate(alarms = [], values = {}) {
  const fired = [];
  const kept = [];
  for (const al of alarms) {
    const cur = values[al && al.a];
    if (!ASSETS[al && al.a] || !Number.isFinite(Number(al.v))) continue; // bozuk kayıt atılır
    if (!Number.isFinite(cur)) { kept.push(al); continue; }
    const hit = al.up ? cur >= Number(al.v) : cur <= Number(al.v);
    (hit ? fired : kept).push({ ...al, cur });
  }
  return { fired, kept: kept.map(({ cur, ...rest }) => rest) };
}

/** Saf: bildirim (iç biçim; notify.toWire ile gönderilir). */
function alarmMessage(token, al) {
  const name = ASSETS[al.a];
  return {
    token,
    notification: {
      title: `🔔 ${name} ${fmt(Number(al.v), al.a)} ${al.up ? 'üstüne çıktı' : 'altına indi'}`,
      body: `Şu an ${fmt(al.cur, al.a)} · Piyasalar`,
    },
    data: { type: 'market', asset: al.a },
    android: { priority: 'high', collapseKey: `alarm_${al.a}`, notification: { channelId: 'news', tag: `alarm_${al.a}` } },
  };
}

async function runAlarms(db, messaging, { now = Date.now() } = {}) {
  const market = (await db.doc('market/latest').get()).data() || {};
  const values = Object.fromEntries((market.items || []).map((i) => [i.id, Number(i.value)]));
  if (!Object.keys(values).length) return { status: 'veri yok' };
  const snap = await db.collection('price_alarms').limit(5000).get();
  const { toWire } = require('./notify');
  let sent = 0;
  let removed = 0;
  for (const d of snap.docs) {
    const { token, alarms } = d.data();
    if (!token || !Array.isArray(alarms) || !alarms.length) { await d.ref.delete().catch(() => {}); removed += 1; continue; }
    const { fired, kept } = evaluate(alarms, values);
    if (!fired.length) continue;
    let dead = false;
    for (const al of fired) {
      try {
        await messaging.send(toWire(alarmMessage(token, al)));
        sent += 1;
      } catch (err) {
        if (/registration-token-not-registered|invalid-registration-token|invalid-argument/.test(String(err.code || err.message))) { dead = true; break; }
      }
    }
    if (dead) { await d.ref.delete().catch(() => {}); removed += 1; continue; }
    await d.ref.update({ alarms: kept, fired_at: now }).catch(() => {});
  }
  return { status: 'tamam', docs: snap.size, sent, removed };
}

module.exports = { evaluate, alarmMessage, runAlarms, ASSETS };
