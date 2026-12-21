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
  // Bayat veri koruması: 2 saatten eski piyasa verisi sabit saatli gönderide kullanılmaz
  const guncel = market.updated_at && market.updated_at.toMillis ? market.updated_at.toMillis() : 0;
  if (!send && (!guncel || now - guncel > 2 * 3_600_000)) return { status: 'bayat veri' };
  const metin = marketXText({ ...market, items: (market.items || []).filter((i) => !i.eski) }, oturum, now);
  if (!metin) return { status: 'veri yok' };
  const logEntry = { at: Timestamp.fromMillis(now), tur: 'piyasa', story_id: `piyasa-${key}`, baslik: metin.split('\n')[0], kategori: 'ekonomi' };
  if (config.dry_run) {
    await db.collection('social_log').add({ ...logEntry, dry_run: true, x: metin });
    return { status: 'dry_run', metin };
  }
  // Fotoğrafsız piyasa veri kartı (yeni marka): 4 satır, değişim okları, veri kaynağı
  let kart = '';
  if (!send) {
    const AD2 = { gram_gold: 'Gram altın', gold_oz: 'Ons altın', usdtry: 'Dolar', eurtry: 'Euro' };
    const satirlar = (market.items || []).filter((i) => AD2[i.id] && Number.isFinite(i.value) && !i.eski).map((i) => ({
      ad: AD2[i.id], deger: i.id === 'gold_oz' ? `${fmt(i.value, 0)} $` : `${fmt(i.value, i.id === 'gram_gold' ? 2 : 2)} TL`,
      degisim: Number.isFinite(i.change_pct) ? `%${fmt(Math.abs(i.change_pct), 2)}` : '', yukari: Number(i.change_pct) >= 0,
    }));
    const saat = new Intl.DateTimeFormat('tr-TR', { timeZone: 'Europe/Istanbul', day: 'numeric', month: 'long', hour: '2-digit', minute: '2-digit' }).format(new Date(now));
    kart = await require('./kart').veriKartUrl({ rozet: 'PİYASA', baslik: `${oturum === 'kapanis' ? 'Günün kapanışı' : 'Güne başlarken'} · ${saat}`, satirlar,
      alt: 'Döviz: TCMB gösterge kuru · Altın: Truncgil · Yatırım tavsiyesi değildir' }, { id: `piyasa-${key}`, now });
  }
  const payload = { tur: 'piyasa', baslik: logEntry.baslik, metin, gorsel_kart: kart, kategori: 'ekonomi', haber_id: logEntry.story_id, link: '' };
  const r = await (send || require('./x-gonder').sendX)(db, config, payload, { fetchImpl, now });
  await stRef.set({ last: key, at: now }, { merge: true });
  await db.collection('social_log').add({ ...logEntry, dry_run: false, x: metin, via: r.via || '' });
  return { status: 'gönderildi', via: r.via };
}

// ── Anlık piyasa alarmı (Aralık 2026): sert hareket ya da 14 günlük rekor → hemen X'e (habere gerek yok, kendi verimiz)
const ESIK = { gram_gold: 1.5, gold_oz: 1.5, usdtry: 1.0, eurtry: 1.0 }; // günlük % değişim
const AD = { gram_gold: 'Gram altın', gold_oz: 'Ons altın', usdtry: 'Dolar', eurtry: 'Euro' };
const BIRIM = { gram_gold: (v) => `${fmt(v, 2)} TL`, gold_oz: (v) => `${fmt(v, 0)} $`, usdtry: (v) => `${fmt(v, 4)} TL`, eurtry: (v) => `${fmt(v, 4)} TL` };
const ETIKET = { gram_gold: '#altın #gramaltın', gold_oz: '#altın #onsaltın', usdtry: '#dolar #döviz', eurtry: '#euro #döviz' };
const FOTO = { gram_gold: 'gold bars', gold_oz: 'gold bars', usdtry: 'dollar banknotes', eurtry: 'euro banknotes' };
const BEKLEME_MS = 3 * 3_600_000;

/**
 * Saf fonksiyon: market/latest öğeleri + 14 günlük geçmiş + durum → gönderilecek alarmlar.
 * Tür: 'sert' (günlük değişim eşiği aştı) | 'rekor' (14 günün en yükseği/düşüğü, en az 1 gün geçmiş varsa).
 * Aynı ürün + yön için 3 saat bekleme. @returns {Array<{id, tur, yon, text}>}
 */
function marketAlerts(items = [], series = {}, state = {}, now = Date.now(), config = {}) {
  const out = [];
  for (const it of items) {
    if (!ESIK[it.id] || !Number.isFinite(it.value) || it.eski) continue; // bu turda güncellenmeyen değer alarm üretmez
    const chg = Number(it.change_pct);
    const yon = chg >= 0 ? 'yukari' : 'asagi';
    const key = `${it.id}-${yon}`;
    if (now - ((state.son || {})[key] || 0) < BEKLEME_MS) continue;
    const esik = Number((config.piyasa_esik || {})[it.id]) || ESIK[it.id];
    const gecmis = (series[it.id] || []).filter((p) => p && Number.isFinite(p.v) && now - p.t <= 14 * 86_400_000);
    const yeterli = gecmis.length >= 24;
    const enYuksek = yeterli && it.value > Math.max(...gecmis.map((p) => p.v));
    const enDusuk = yeterli && it.value < Math.min(...gecmis.map((p) => p.v));
    let tur = '';
    if (Number.isFinite(chg) && Math.abs(chg) >= esik) tur = 'sert';
    else if (enYuksek || enDusuk) tur = 'rekor';
    if (!tur) continue;
    const yonRekor = enYuksek ? 'yukari' : enDusuk ? 'asagi' : yon;
    const fiil = tur === 'rekor'
      ? (yonRekor === 'yukari' ? 'son 14 günün zirvesinde' : 'son 14 günün en düşüğünde')
      : (yon === 'yukari' ? 'sert yükseldi' : 'sert düştü');
    const degisim = Number.isFinite(chg) ? ` · Günlük: %${fmt(Math.abs(chg), 2)} ${chg >= 0 ? 'artış' : 'düşüş'}` : '';
    const head = `PİYASA | ${AD[it.id]} ${fiil}: ${BIRIM[it.id](it.value)}`;
    const kaynak = it.id.startsWith('gold') || it.id === 'gram_gold' ? 'Truncgil' : 'TCMB gösterge kuru';
    out.push({ degisimMetin: Number.isFinite(chg) ? `%${fmt(Math.abs(chg), 2)} ${chg >= 0 ? 'artış' : 'düşüş'}` : '-', kaynakAd: kaynak,
      id: it.id, tur, yon: tur === 'rekor' ? yonRekor : yon, key: `${it.id}-${tur === 'rekor' ? yonRekor : yon}`,
      text: `${head}${degisim}\n\nVeri: ${kaynak}\n\n${ETIKET[it.id]}`.slice(0, 280), foto: FOTO[it.id], baslik: head.replace('PİYASA | ', '') });
  }
  return out.slice(0, 2);
}

/** Her turda (5 dk): alarm varsa X'e gönderir. Gece 00–07 sessiz. Kapatmak: x_piyasa_alarm=false. Günlük sınırdan muaf. */
async function runMarketAlarm(db, { fetchImpl = fetch, now = Date.now(), send } = {}) {
  const config = (await db.doc('app_meta/social').get()).data() || {};
  if (config.x_piyasa_alarm === false) return { status: 'kapalı' };
  if (config.enabled !== true || config.x_enabled !== true) return { status: 'X kapalı' };
  const hour = Number(new Intl.DateTimeFormat('en-GB', { timeZone: 'Europe/Istanbul', hour: '2-digit', hourCycle: 'h23' }).format(new Date(now)));
  if (hour < 7) return { status: 'gece' };
  const stRef = db.doc('notify_state/x_piyasa_alarm');
  const st = (await stRef.get()).data() || {};
  const [market, hist] = await Promise.all([db.doc('market/latest').get(), db.doc('market/history').get()]);
  // Bayat veri koruması: piyasa belgesi 30 dakikadan eskiyse alarm üretilmez (eski fiyat güncelmiş gibi sunulmasın)
  const guncel = ((market.data() || {}).updated_at || {}).toMillis ? market.data().updated_at.toMillis() : 0;
  if (!guncel || now - guncel > 30 * 60_000) return { status: 'bayat veri' };
  const alerts = marketAlerts((market.data() || {}).items || [], (hist.data() || {}).series || {}, st, now, config);
  if (!alerts.length) return { status: 'yok' };
  const son = { ...(st.son || {}) };
  let sent = 0;
  for (const a of alerts) {
    son[a.key] = now; // hata olsa da 3 saat tekrar denenmez (aynı alarm üst üste gitmesin)
    if (config.dry_run) { await db.collection('social_log').add({ at: Timestamp.fromMillis(now), tur: 'piyasa_alarm', dry_run: true, x: a.text }); continue; }
    // Fotoğrafsız piyasa veri kartı (yeni marka)
    const saat = new Intl.DateTimeFormat('tr-TR', { timeZone: 'Europe/Istanbul', hour: '2-digit', minute: '2-digit' }).format(new Date(now));
    const kart = send ? '' : await require('./kart').veriKartUrl({ rozet: 'PİYASA', baslik: a.baslik, sag: dayTr(now),
      alanlar: [{ ad: 'Günlük değişim', deger: a.degisimMetin }, { ad: 'Saat', deger: saat }, { ad: 'Veri', deger: a.kaynakAd }],
      alt: 'Yatırım tavsiyesi değildir' }, { id: `piyasa-${a.id}-${now}`, now });
    try {
      const r = await (send || require('./x-gonder').sendX)(db, config, { tur: 'piyasa_alarm', baslik: a.baslik, metin: a.text, gorsel_kart: kart, kategori: 'ekonomi', haber_id: `piyasa-${a.key}`, link: '' }, { fetchImpl, now });
      await db.collection('social_log').add({ at: Timestamp.fromMillis(now), tur: 'piyasa_alarm', title: a.baslik, x: a.text, via: r.via || '' });
      sent += 1;
    } catch (err) {
      await db.collection('social_log').add({ at: Timestamp.fromMillis(now), tur: 'piyasa_alarm', title: a.baslik, errors: [err.message] });
    }
  }
  await stRef.set({ son, at: now }, { merge: true });
  return { status: sent ? 'gönderildi' : 'hata', sent };
}

module.exports = { marketXText, postMarket, marketAlerts, runMarketAlarm };
