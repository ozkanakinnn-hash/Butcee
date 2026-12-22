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

/** Saf karar: bu haber son-dakika kategorisinden çıkarılmalı mı? */
function tasinmali(a = {}, now = Date.now()) {
  const at = ms(a.breaking_at) || ms(a.verified_at) || ms(a.published_at);
  if (!at || now - at > TAZE_MS) return 'eski';
  const mk = require('./make');
  const baslik = `${a.ai_title || ''} ${a.title || ''}`;
  const n = Number(a.source_count) || (Array.isArray(a.sources) ? a.sources.length : 0);
  if (n < 3 && !mk.isOlaganustu(baslik) && !mk.genisKitle(baslik)) return 'sıradan';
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
  return { incelenen: snap.size, tasinan, neden };
}

module.exports = { runSonDakikaTemizle, tasinmali, TAZE_MS };
