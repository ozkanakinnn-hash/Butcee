'use strict';

/**
 * Büyüme (Aralık 2026): Türkiye'deki M ≥ x_deprem_min (varsayılan 4,5) depremler haber turunu (20 dk) beklemeden
 * deprem turunda (2 dk) X'e gider: "SON DAKİKA | Malatya'da 4,8 büyüklüğünde deprem" + yer, derinlik, saat, kaynak
 * + #deprem #<il> etiketleri + kart görseli. Buffer → (hata) → Make yedeği (x-gonder.sendX).
 * Ayar (app_meta/social): x_deprem=false → kapalı; x_deprem_min sayı. enabled + x_enabled gerekir; dry_run'da
 * yalnız social_log'a yazılır. Her olay bir kez (deprem durumundaki sent listesiyle aynı tur).
 */

const { Timestamp } = require('firebase-admin/firestore');

const timeTr = (ms) =>
  new Intl.DateTimeFormat('tr-TR', { timeZone: 'Europe/Istanbul', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' }).format(new Date(ms));

/** "Battalgazi (Malatya)" → { il: 'Malatya', yer: 'Battalgazi (Malatya)' }; "Ege Denizi" → il ''. */
function placeParts(place = '') {
  const p = String(place || '').trim();
  const m = /\(([^()]+)\)\s*$/.exec(p);
  let il = m ? m[1].trim() : '';
  if (!il && /^[A-ZÇĞİÖŞÜ][a-zçğıöşü]+$/.test(p)) il = p;
  if (/denizi|körfez|akdeniz|karadeniz|ege|marmara/i.test(il)) il = '';
  return { il, yer: p || 'Türkiye' };
}

const ekDe = (w) => {
  // Türkçe bulunma eki: Malatya'da, Van'da, Kahramanmaraş'ta, Elazığ'da
  const last = [...w.toLocaleLowerCase('tr-TR')].reverse().find((c) => 'aeıioöuü'.includes(c)) || 'a';
  const kalin = 'aıou'.includes(last);
  const sert = /[çfhkpsşt]$/i.test(w);
  return `${w}'${sert ? 't' : 'd'}${kalin ? 'a' : 'e'}`;
};

/** X metni (≤ 280, emoji ve bağlantı yok). */
function quakeXText(q) {
  const mag = q.mag.toFixed(1).replace('.', ',');
  const { il, yer } = placeParts(q.place);
  const head = il ? `SON DAKİKA | ${ekDe(il)} ${mag} büyüklüğünde deprem`
    : /denizi$/i.test(yer) ? `SON DAKİKA | ${yer}'nde ${mag} büyüklüğünde deprem` : `SON DAKİKA | ${yer} bölgesinde ${mag} büyüklüğünde deprem`;
  const depth = Number.isFinite(q.depth) ? ` · Derinlik ${Math.round(q.depth)} km` : '';
  const tagIl = il ? ` #${il.replace(/[^\p{L}\p{N}]/gu, '')}` : '';
  const text = `${head}\n\nYer: ${yer}${depth} · Saat ${timeTr(q.time_ms)}\nKaynak: ${q.source || 'AFAD'}\n\n#deprem${tagIl} #sondakika`;
  return text.slice(0, 280);
}

/** Saf: deprem daha önce (başka kurumun kaydıyla) gönderilmiş mi? ±3 dk ve ~100 km. */
function ayniDeprem(q, gecmis = []) {
  return gecmis.some((g) => g.id === q.id || (Math.abs(g.t - q.time_ms) <= 3 * 60_000
    && Math.hypot((g.lat - q.lat) * 111, (g.lon - q.lon) * 111 * Math.cos((q.lat * Math.PI) / 180)) <= 100));
}

/** Yeni büyük depremleri X'e gönderir. @returns {Promise<{status: string, sent: number}>} */
async function postQuakes(db, quakes = [], { fetchImpl = fetch, now = Date.now(), cardFn, send } = {}) {
  if (!quakes.length) return { status: 'yok', sent: 0 };
  const config = (await db.doc('app_meta/social').get()).data() || {};
  if (config.x_deprem === false) return { status: 'kapalı', sent: 0 };
  if (config.enabled !== true || config.x_enabled !== true) return { status: 'X kapalı', sent: 0 };
  const min = Number(config.x_deprem_min) || 4.5;
  let sent = 0;
  // Aynı deprem farklı kurumlarca (AFAD / EMSC) farklı kimlik ve büyüklükle duyurulabilir: son 6 saatte X'e giden
  // depremlerden ±3 dk ve 100 km içindeki tekrar gönderilmez.
  const stRef = db.doc('notify_state/x_deprem');
  let gecmis = [];
  try { gecmis = (((await stRef.get()).data() || {}).son || []).filter((g) => now - g.t <= 6 * 3_600_000); } catch { /* yok */ }
  for (const q of quakes.filter((x) => x.mag >= min)) {
    if (ayniDeprem(q, gecmis)) continue;
    const metin = quakeXText(q);
    const baslik = metin.split('\n')[0].replace(/^SON DAKİKA \| /, '');
    const logEntry = { at: Timestamp.fromMillis(now), tur: 'deprem', story_id: `deprem-${q.id}`, baslik, kategori: 'deprem' };
    if (config.dry_run) { await db.collection('social_log').add({ ...logEntry, dry_run: true, x: metin }); continue; }
    let gorsel = '';
    try {
      const k = require('./kart');
      // Kart yalnız fotoğraflı: sismograf/deprem temalı telifsiz fotoğraf (Pixabay → Wikimedia); bulunamazsa kartsız
      let photoUrl = '';
      let credit = '';
      if (!cardFn) {
        // Yalnız Pixabay (etiket uyumlu); kategori seçkisi kullanılmaz (alakasız fotoğraf riski)
        const v = await require('./gorsel').pixabayImage(fetchImpl, 'seismograph earthquake', { storyId: `deprem-${q.id}`, now });
        if (v && v.url) {
          photoUrl = v.url;
          credit = require('./make').aiFields({ verified: true, ai_title: baslik, visual: v }).credit;
        }
      }
      if (photoUrl || cardFn || config.x_yazili_kart === true) {
        gorsel = await (cardFn || k.cardUrl)({ id: `deprem-${q.id}`, title: baslik, kategori: 'Deprem', kaynak: '', kaynakSayisi: 0, breaking: true, photoUrl, credit, now });
      }
    } catch { /* kartsız gider */ }
    const payload = { tur: 'son_dakika', baslik, metin, gorsel_kart: gorsel, kategori: 'deprem', haber_id: `deprem-${q.id}`, link: '', kaynak: q.source || 'AFAD' };
    try {
      const r = await (send || require('./x-gonder').sendX)(db, config, payload, { fetchImpl, now });
      await db.collection('social_log').add({ ...logEntry, dry_run: false, x: metin, via: r.via || '' });
      sent += 1;
      gecmis = [...gecmis, { t: q.time_ms, lat: q.lat, lon: q.lon, mag: q.mag, id: q.id }].slice(-20);
      await stRef.set({ last_at: now, last: baslik, son: gecmis }, { merge: true });
    } catch (err) {
      await db.collection('social_log').add({ ...logEntry, dry_run: false, hata: String(err.message).slice(0, 200) });
    }
  }
  return { status: 'tamam', sent };
}

module.exports = { placeParts, quakeXText, postQuakes, ayniDeprem };
