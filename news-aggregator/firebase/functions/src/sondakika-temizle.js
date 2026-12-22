'use strict';

/**
 * Son Dakika sekmesi temizliği (22 Aralık 2026): son dakika kaynaklarından gelen haberler "son-dakika" kategorisiyle
 * kaydediliyor; uygulamanın Son Dakika sekmesi bu kategoriyi listelediği için saatler önceki ya da sıradan haberler
 * ("Gündem" etiketiyle) orada kalıyordu. Bu iş doğrulanmış son-dakika haberlerinden
 *  - 3 saatten eski olanları (uygulamadaki "taze son dakika" süresiyle aynı) ve
 *  - gerçek son dakika olmayanları (3'ten az yayıncı ve olağanüstü/geniş kitle haberi değil)
 * "gundem" kategorisine taşır. Gündem sekmesi iki kategoriyi birlikte gösterdiği için haber kaybolmaz.
 * Uygulama güncellemesi gerektirmez. Kapatmak: app_meta/social.son_dakika_temizle=false
 */

const TAZE_MS = 3 * 3_600_000;

const ms = (v) => (v && typeof v.toMillis === 'function' ? v.toMillis() : Number(v) || 0);

/**
 * Gerçek son dakika mı? (22 Aralık: yayıncıların "son dakika" RSS akışları genel haber akışı; günde 349 haber "son
 * dakika" sayılıyordu, gerçek son dakika 5–15). Karar AKIŞA göre değil OLAYA göre:
 *  - olağanüstü/acil olay (deprem, yangın, patlama, çökme, saldırı, can kaybı…) ya da geniş kitle haberi (asgari ücret, zam, faiz…) ve 2+ yayıncı
 *  - ya da konu ne olursa olsun 6+ yayıncının verdiği haber
 */
function gercekSonDakika(a = {}) {
  const mk = require('./make');
  const baslik = `${a.ai_title || ''} ${a.title || ''}`;
  const n = Number(a.source_count) || (Array.isArray(a.sources) ? a.sources.length : 0) || 1;
  if (n >= 6) return true;
  return n >= 2 && (mk.isOlaganustu(baslik) || mk.genisKitle(baslik) || require('./gorsel').hassasOlay(baslik));
}

/** Saf karar: bu haber son-dakika kategorisinden çıkarılmalı mı? */
function tasinmali(a = {}, now = Date.now()) {
  const at = ms(a.breaking_at) || ms(a.verified_at) || ms(a.published_at);
  if (!at || now - at > TAZE_MS) return 'eski';
  if (!gercekSonDakika(a)) return 'sıradan';
  return '';
}

async function runSonDakikaTemizle(db, { now = Date.now(), limit = 150 } = {}) {
  const sd = db.doc('categories/son-dakika');
  const gundem = db.doc('categories/gundem');
  const snap = await db.collection('articles').where('category_id', '==', sd).where('verified', '==', true).limit(limit).get();
  let tasinan = 0;
  const neden = {};
  for (const d of snap.docs) {
    const r = tasinmali(d.data() || {}, now);
    if (!r) continue;
    await d.ref.update({ category_id: gundem, kategori_once: 'son-dakika', kategori_neden: r });
    tasinan += 1;
    neden[r] = (neden[r] || 0) + 1;
  }
  // İkinci geçiş: son 3 saatte "son dakika" işareti (breaking_at) almış ama gerçek son dakika olmayan haberlerin işareti
  // kaldırılır; uygulama bu haberlere kırmızı "SON DAKİKA" etiketi koymaz (Gündem'de normal haber olarak görünür).
  let isaretKalkan = 0;
  try {
    const { FieldValue, Timestamp } = require('firebase-admin/firestore');
    const br = await db.collection('articles').where('breaking_at', '>=', Timestamp.fromMillis(now - TAZE_MS)).limit(400).get();
    for (const d of br.docs) {
      const a = d.data() || {};
      if (gercekSonDakika(a)) continue;
      await d.ref.update({ breaking_at: FieldValue.delete(), breaking_kaynak: a.breaking_at || null });
      isaretKalkan += 1;
    }
  } catch { /* işaret temizliği ana işi bozmaz */ }
  return { incelenen: snap.size, tasinan, neden, isaretKalkan };
}

module.exports = { runSonDakikaTemizle, tasinmali, gercekSonDakika, TAZE_MS };
