'use strict';

/**
 * İLK BİLGİ (25 Aralık 2026, kullanıcı onaylı): acil haberi büyük yayıncılardan BİRİ verince, ikinci yayıncı beklenmeden
 * YALNIZ UYGULAMADA "İlk bilgi: …" başlığıyla gösterilir.
 *
 * Güvenlik:
 *  - Aday: tek yayıncı (BUYUK), son 30 dk, son dakika niteliğinde başlık, iddia/yasak/eski tarih yok (guard.blockReason)
 *  - FLAŞ hakemi "acil" demeli; hakem yanıt vermezse GÖSTERİLMEZ
 *  - Metin kendi cümlemiz (editör özetinin doğrulayıcısından geçer) ve kaynağı adıyla söyler
 *  - Bildirim ve X hikâye kurallarıyla çalışır, buradan etkilenmez; web sitesinde ve /h/ sayfasında görünmez
 *  - İkinci yayıncı gelince editör özeti normal habere çevirir (ilk_bilgi silinir); 30 dk içinde gelmezse kaldırılır
 * Kapatmak: app_meta/social.ilk_bilgi = false. Durum: notify_state/ilk_bilgi
 */

const { logger } = require('firebase-functions');

const BUYUK = new Set(['Anadolu Ajansı', 'TRT Haber', 'NTV', 'Habertürk', 'Hürriyet', 'Sözcü', 'CNN Türk']);
const YAS_MS = 30 * 60_000;
const SURE_MS = 30 * 60_000;
const OZET_BEKLE_MS = 60 * 60_000; // ikinci yayıncı geldi ama özet henüz yazılmadı: en çok bu kadar
const GUNLUK_SORU = 40;
const GUNLUK_YAYIN = 10;
const TUR_AZAMI = 2;
const DENEME = 2;
const ONEK = 'İlk bilgi: ';
const gunOf = (now) => new Date(now + 3 * 3_600_000).toISOString().slice(0, 10);

/** Aday hikâyeler (saf). Deprem alınmaz: AFAD verisi 2 dakikada bir kendi yolundan gelir. */
function adaylar(stories = [], k = {}, now = Date.now()) {
  const { seviye } = require('./sondakika-temizle');
  const guard = require('./guard');
  return stories.filter((s) => s && s.id && s.title && (s.srcs || []).length === 1 && BUYUK.has(s.srcs[0]))
    .filter((s) => { const yas = now - (s.first_ms || 0); return yas <= YAS_MS && yas > -10 * 60_000; })
    .filter((s) => !/[?!]/.test(s.title) && !/deprem|sars[ıi]nt[ıi]/i.test(s.title))
    .filter((s) => Boolean(seviye({ title: s.title, brief: { n: 3 } })))
    .filter((s) => !guard.blockReason(s, now))
    .filter((s) => !k[s.id] || (k[s.id].sonuc === 'bekle' && (k[s.id].deneme || 0) < DENEME))
    .sort((a, b) => (b.first_ms || 0) - (a.first_ms || 0));
}

/** Tek yayıncının haberinden kendi cümlemizle başlık + özet; doğrulayıcıdan geçmezse null. */
async function yaz(db, story, { now, generate }) {
  const eo = require('./editor-ozet');
  const gem = require('./gemini');
  const gen = generate || (async (p, ek = {}) => gem.generate(p, { ...ek, config: await gem.loadAiConfig(db), maxOutputTokens: 2048, timeoutMs: 20_000, json: true, schema: eo.SCHEMA, temperature: 0.3, db, role: 'dosya', now }));
  let ai = null; let neden = [];
  for (let i = 0; i < 2; i += 1) {
    const r = (await gen(i ? eo.rewritePrompt(story, ai, [], neden) : eo.buildPrompt(story))) || {};
    if (!r.text) return null;
    try { const t = String(r.text); ai = JSON.parse(t.slice(t.indexOf('{'), t.lastIndexOf('}') + 1)); } catch { ai = null; }
    const v = eo.validate(ai, story);
    if (v.brief && v.title) return v.acil === false ? null : { ...v, model: r.model || '' };
    neden = v.dropped;
  }
  return null;
}

async function yayinla(db, story, v, now) {
  const { Timestamp } = require('firebase-admin/firestore');
  const ref = db.doc(`articles/${story.id}`);
  const snap = await ref.get();
  if (!snap.exists) return false;
  const a = snap.data() || {};
  if (a.verified === true) return false; // bu arada normal yoldan yayına girmiş
  const t = Timestamp.fromMillis(now);
  const kat = a.category_id && (a.category_id.id || String(a.category_id).split('/').pop());
  await ref.update({
    ilk_bilgi: true, ilk_onay: true, ilk_at: t, ai_title: `${ONEK}${v.title}`,
    brief: { ...v.brief, text: `${v.brief.text} Bu bilgiyi şimdilik yalnız ${story.srcs[0]} verdi; başka kaynaklardan doğrulanması bekleniyor.`, n: 1, srcs: story.srcs.slice(0, 1), at: t, model: v.model, ai: true, acil: true },
    verified: true, verified_at: t, site_listed: false, source_count: 1,
    category_id: db.doc('categories/son-dakika'), kategori_once: kat && kat !== 'son-dakika' ? kat : a.kategori_once || 'gundem',
    breaking_at: t, sd_at: t, sd_seviye: 'ilk',
  });
  return true;
}

/** Doğrulanmayan ilk bilgiyi kaldırır: haber eski (listelenmeyen) hâline döner. */
async function kaldir(db, id, a) {
  const { FieldValue } = require('firebase-admin/firestore');
  const sil = FieldValue.delete();
  const kat = a.kategori_once && a.kategori_once !== 'son-dakika' ? a.kategori_once : 'gundem';
  await db.doc(`articles/${id}`).update({ verified: false, site_listed: false, category_id: db.doc(`categories/${kat}`),
    ilk_bilgi: sil, ilk_onay: sil, breaking_at: sil, sd_at: sil, sd_seviye: sil, sd_kademe: sil,
    ...(a.ilk_bilgi === true ? { ai_title: sil, brief: sil } : {}) });
}

/** Yayındaki ilk bilgileri izler: normal habere dönüştü → bitti; süresi doldu → kaldır. */
async function izle(db, k, stories, now) {
  let kaldirilan = 0; let teyit = 0;
  for (const [id, d] of Object.entries(k)) {
    if (d.sonuc !== 'yayin') continue;
    const snap = await db.doc(`articles/${id}`).get();
    if (!snap.exists) { d.sonuc = 'silindi'; continue; }
    const a = snap.data() || {};
    if (a.ilk_bilgi !== true && a.verified === true) { d.sonuc = 'teyit'; d.teyit_dk = Math.round((now - d.at) / 60_000); teyit += 1; continue; }
    const s = stories.find((x) => x.id === id);
    const yas = now - d.at;
    const bekle = a.ilk_bilgi === true && (yas < SURE_MS || (yas < OZET_BEKLE_MS && s && (s.srcs || []).length >= 2));
    if (bekle) continue;
    await kaldir(db, id, a);
    d.sonuc = 'kaldirildi'; kaldirilan += 1;
  }
  return { kaldirilan, teyit };
}

async function runIlkBilgi(db, { now = Date.now(), generate, hakem } = {}) {
  const ref = db.doc('notify_state/ilk_bilgi');
  const [soc, newsSnap, stSnap] = await Promise.all([db.doc('app_meta/social').get(), db.doc('notify_state/news').get(), ref.get()]);
  const st = stSnap.data() || {};
  const gun = gunOf(now);
  const k = Object.fromEntries(Object.entries(st.k || {}).filter(([, d]) => d && (d.sonuc === 'yayin' || now - (d.at || 0) < 24 * 3_600_000)).map(([id, d]) => [id, { ...d }]));
  let soru = st.gun === gun ? st.soru || 0 : 0;
  let yayin = st.gun === gun ? st.yayin || 0 : 0;
  const stories = (newsSnap.data() || {}).stories || [];
  const iz = await izle(db, k, stories, now); // kapalıyken de yayındakiler temizlenir
  const out = { status: 'yok', ...iz };
  let degisti = iz.kaldirilan + iz.teyit > 0;
  if ((soc.data() || {}).ilk_bilgi !== false && yayin < GUNLUK_YAYIN) {
    const sec = adaylar(stories, k, now).slice(0, TUR_AZAMI);
    const aiCfg = sec.length ? (await db.doc('app_meta/ai').get()).data() || {} : {};
    const flasMi = hakem || ((d, s, o) => require('./flas-hakemi').flasMi(d, s, { ...o, paidOnce: (x, is, y) => require('./openai-editor').paidOnce(x, { ...is, jobKey: `ilk:${s.id}` }, y) }));
    for (const s of sec) {
      if (soru >= GUNLUK_SORU) break;
      soru += 1; degisti = true;
      const onceki = k[s.id] || {};
      const kayit = (sonuc, ek = {}) => { k[s.id] = { at: now, deneme: (onceki.deneme || 0) + 1, sonuc, b: String(s.title).slice(0, 100), ...ek }; };
      const d = await flasMi(db, s, { aiCfg, now }).catch(() => null);
      if (!d || typeof d.acil !== 'boolean') { kayit('bekle'); continue; } // hakem yanıtsız: gösterilmez
      if (!d.acil) { kayit('red', { neden: String(d.neden || '').slice(0, 120) }); continue; }
      if (await benzeriVar(db, s.title, now)) { kayit('tekrar'); continue; }
      const v = await yaz(db, s, { now, generate }).catch(() => null);
      if (!v) { kayit('bekle'); continue; }
      if (!(await yayinla(db, s, v, now))) { kayit('gerek yok'); continue; }
      kayit('yayin'); yayin += 1; out.status = 'tamam';
      out.yayinlanan = [...(out.yayinlanan || []), `${v.title} (${s.srcs[0]}, ${Math.round((now - s.first_ms) / 60_000)} dk)`];
    }
  }
  if (degisti) await ref.set({ gun, soru, yayin, k });
  if (out.status === 'tamam' || iz.kaldirilan || iz.teyit) logger.info('İlk bilgi', out);
  return out;
}

/** Aynı olay son 24 saatte son dakikaya girdiyse ilk bilgi olarak tekrar gösterilmez. */
async function benzeriVar(db, baslik, now) {
  const { Timestamp } = require('firebase-admin/firestore');
  const { benzer } = require('./sondakika-temizle');
  try {
    const q = await db.collection('articles').where('sd_at', '>=', Timestamp.fromMillis(now - 24 * 3_600_000)).orderBy('sd_at', 'desc').limit(50).get();
    return q.docs.some((d) => { const a = d.data() || {}; return benzer(baslik, a.title || '') || benzer(baslik, a.ai_title || ''); });
  } catch { return false; }
}

module.exports = { runIlkBilgi, adaylar, BUYUK, ONEK };
