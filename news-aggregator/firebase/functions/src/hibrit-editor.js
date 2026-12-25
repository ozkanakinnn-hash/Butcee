'use strict';

/**
 * Hibrit editör (Codex pilotu PR #18 `hybrid-editor.mjs`'in üretim koduna uyarlanmış CommonJS hâli).
 *
 * İlke: mevcut ÜCRETSİZ ajan (Gemini/Groq) her zaman önce yazar. Ücretli editör (OpenAI) yalnız
 *  - sağlıklı taslakta DENETLER (accept / revise / reject),
 *  - ücretsiz ajan hata/boş/geçersiz çıktı verirse YEDEK yazar.
 * Mod (app_meta/ai.hibrit_editor.mode):
 *  - 'off'     (VARSAYILAN): hiçbir şey çağrılmaz, mevcut akış birebir aynı (çağıran taraf bu modülü atlar).
 *  - 'shadow'  : yalnız karşılaştırır ve `hibrit_log`a yazar; yayındaki çıktı değişmez.
 *  - 'enforce' : kararı uygular (yalnız ayrıca onaylandıktan sonra).
 * Ücretli çağrının kendisi `openai-editor.js` geçidindedir (anahtar + aylık bütçe + iş başına tek çağrı kilidi).
 * Bilinen kurallar (yayın yasağı, hassas haber onayı, telif/kopya, kota) OpenAI tarafından geçersiz kılınamaz:
 * her aday, ücretsiz taslağın geçtiği aynı yerel doğrulayıcıdan geçer; LLM onayı kaynak doğrulaması sayılmaz.
 */

const ROLES = Object.freeze(['akis', 'bulten', 'x', 'ozet']);
const MODES = ['off', 'shadow', 'enforce'];
const hold = (reason) => ({ status: 'hold', source: null, value: null, reason });
const safe = (source, value, reason, shadow = null) => ({ status: 'ready', source, value, reason, shadow });

/** Pilotla aynı anlam: saf yönlendirici (ağ/veritabanı yok; hepsi enjekte). */
async function runHybridEditor({ role, jobKey, policy = { mode: 'off' }, enabled = true, sources, free, validate, paidOnce }) {
  if (!ROLES.includes(role) || typeof jobKey !== 'string' || !jobKey.trim()
    || !policy || !MODES.includes(policy.mode) || typeof free !== 'function' || typeof validate !== 'function') {
    throw new TypeError('invalid job configuration');
  }
  if (!enabled) return hold('role_disabled');
  if (!Array.isArray(sources) || !sources.length) return hold('no_sources');
  const valid = async (value) => {
    if (value == null || (typeof value === 'string' && !value.trim())) return false;
    try { return (await validate(value, sources, role)) === true; } catch { return false; }
  };
  let original = null;
  try { original = await free(); } catch { /* yedeğe uygun */ }
  const originalValid = await valid(original);
  const unchanged = (reason) => (originalValid ? safe('free', original, reason) : hold(reason));
  if (policy.mode === 'off') return unchanged('paid_disabled');
  if (typeof paidOnce !== 'function') return unchanged('gateway_unavailable');
  let response;
  try {
    response = await paidOnce({ role, jobKey, purpose: originalValid ? 'review' : 'fallback', sources, draft: originalValid ? original : null });
  } catch { return unchanged('gateway_error'); }
  if (!response || response.status !== 'ok') return unchanged(response && response.status ? `paid_${response.status}` : 'paid_unavailable');
  const { decision, value } = response;
  let candidate;
  if (decision === 'accept' && originalValid) candidate = safe('free', original, 'review_pass');
  else if (decision === 'revise' && await valid(value)) candidate = safe('openai', value, originalValid ? 'review_revised' : 'fallback_generated');
  else if (decision === 'reject') candidate = hold('editor_rejected');
  else candidate = hold('invalid_editor_result');
  if (policy.mode === 'shadow') return { ...unchanged('shadow_only'), shadow: candidate };
  return candidate;
}

/** app_meta/ai.hibrit_editor → {mode, enabled}. Bilinmeyen/eksik değer = off. */
function politika(aiCfg = {}, role) {
  const h = (aiCfg && aiCfg.hibrit_editor) || {};
  const mode = MODES.includes(h.mode) ? h.mode : 'off';
  const roller = h.roller || {};
  // Yedek ajan: ücretsiz ajan yazamadığında (hata/kota/bozuk çıktı) OpenAI yazar ve SONUÇ UYGULANIR.
  // Sağlıklı taslakta çağrılmaz. 25 Aralık: varsayılan bütün roller (haber özeti, X metni, akış, bülten özeti).
  const yedekRoller = Array.isArray(h.yedek_roller) ? h.yedek_roller : ROLES;
  return { mode, enabled: roller[role] !== false, yedek: h.yedek === true && h.openai === true && yedekRoller.includes(role), denetci: h.denetci === true && h.openai === true };
}

// ── Yerel doğrulayıcılar (role özgü; ücretsiz ve ücretli aday AYNI kurala tabi) ──────────────
const digits = (t) => (String(t || '').match(/\d+(?:[.,]\d+)?/g) || []).map((d) => d.replace(/[.,]/g, ''));
const META = /(?:taslak|ön\s*izleme|rss başlık|ek (?:doğrulama|teyit) (?:gerekiyor|gerekli)|teyidi gerekiyor|ayrıntılar (?:haberde|kaynakta) yer alıyor|yapay zek[aâ]|json)/iu;

/** Metindeki her sayı kaynak metinlerin birinde geçmeli (uydurma rakam yok). */
function rakamlarKaynakta(text, sourceText) {
  const src = new Set(digits(sourceText));
  return digits(text).every((d) => src.has(d) || d.length <= 1);
}
const kaynakMetni = (sources) => sources.map((s) => [s.title, s.summary, s.sum, s.baslik, s.ozet, ...(Array.isArray(s.items) ? s.items : [])].filter(Boolean).join(' ')).join(' \n ');

const VALIDATORS = {
  // Akış: {maddeler:[{metin, kategori?, konu?}]} — her madde kısa, kaynak rakamlı, süreç/dolgu ifadesi yok
  akis(value, sources) {
    const m = value && Array.isArray(value.maddeler) ? value.maddeler : null;
    if (!m || !m.length || m.length > 12) return false;
    const src = kaynakMetni(sources);
    return m.every((x) => x && typeof x.metin === 'string' && x.metin.trim().length >= 10 && x.metin.length <= 220
      && !META.test(x.metin) && rakamlarKaynakta(x.metin, src));
  },
  // X: {baslik, ozet} — başlık 15–120, özet 20–240, rakamlar kaynakta, en çok 2 etiket
  x(value, sources) {
    if (!value || typeof value.baslik !== 'string' || typeof value.ozet !== 'string') return false;
    const b = value.baslik.trim();
    const o = value.ozet.trim();
    if (b.length < 15 || b.length > 120 || o.length < 20 || o.length > 240) return false;
    if (META.test(b) || META.test(o) || (`${b} ${o}`.match(/#/g) || []).length > 2) return false;
    return rakamlarKaynakta(`${b} ${o}`, kaynakMetni(sources));
  },
  // Bülten (eski mobil bülten özeti): düz metin 60–600, rakamlar kaynakta
  bulten(value, sources) {
    if (typeof value !== 'string') return false;
    const t = value.trim();
    return t.length >= 60 && t.length <= 600 && !META.test(t) && rakamlarKaynakta(t, kaynakMetni(sources));
  },
  // Haber özeti: editor-ozet.js kendi `validate`'ini enjekte eder (kopya/rakam/iç yazışma denetimi orada)
  ozet() { return false; },
};

/** Gölge/uygulama sonucunun kısa kaydı (yalnız mode != off iken). */
async function kaydet(db, { role, jobKey, mode, result, freeValue, now = Date.now() }) {
  if (!db) return;
  try {
    const sh = result.shadow || null;
    const kisalt = (v) => (v == null ? null : JSON.stringify(v).slice(0, 1500));
    await db.collection('hibrit_log').add({
      role, job: jobKey, mode, at: now, status: result.status, source: result.source, reason: result.reason,
      ...(sh ? { shadow_status: sh.status, shadow_source: sh.source, shadow_reason: sh.reason, shadow_value: kisalt(sh.value) } : {}),
      ...(result.source === 'openai' ? { value: kisalt(result.value) } : {}),
      ...(freeValue !== undefined ? { free_value: kisalt(freeValue) } : {}),
    });
  } catch { /* kayıt hatası yayını etkilemez */ }
}

/**
 * Üretim yardımcısı. mode 'off' (varsayılan) ya da rol kapalıysa `null` döner → çağıran mevcut yolunu aynen sürdürür.
 * Aksi hâlde yönlendirici çalışır, sonuç kaydedilir ve döner ({status, source, value, reason, shadow}).
 */
async function hibritUygula({ db, aiCfg, role, jobKey, sources, freeValue, validate, paidOnce, context = null, onemli = false, now = Date.now() }) {
  const p = politika(aiCfg, role);
  // Denetçi ajan yalnız çağıranın "öne çıkan haber" dediği işte çalışır (son dakika, bildirim, X)
  const denet = p.denetci && onemli;
  const anaAcik = (p.mode !== 'off' && p.enabled) || denet;
  if (!anaAcik && !p.yedek) return null;
  const dogrula = validate || ((v, s) => VALIDATORS[role](v, s));
  const yukle = async () => {
    // Kaynak/bağlam tembel olabilir (fonksiyon): yalnız gerektiğinde okunur (off modda ek Firestore okuması yok)
    if (typeof sources === 'function') sources = await sources();
    if (typeof context === 'function') context = await context();
  };
  // Yedek yolu: ücretsiz taslak yok/geçersizse OpenAI yedek yazar ve sonuç uygulanır (mod off/gölge olsa da)
  if (p.yedek) {
    let freeOk = false;
    try { freeOk = freeValue != null && (await dogrula(freeValue, typeof sources === 'function' ? [] : sources || [], role)) === true; } catch { freeOk = false; }
    if (!freeOk) {
      try { await yukle(); } catch { return null; }
      const gateY = paidOnce || ((req) => require('./openai-editor').paidOnce(db, { ...req, context, yedek: true }, { aiCfg, now }));
      let r;
      try {
        r = await runHybridEditor({ role, jobKey, policy: { mode: 'enforce' }, sources, free: async () => null, validate: dogrula, paidOnce: gateY });
      } catch { return null; }
      await kaydet(db, { role, jobKey, mode: 'yedek', result: r, freeValue, now });
      return { ...r, mode: 'yedek', uygula: true };
    }
    if (!anaAcik) return null; // sağlıklı ücretsiz taslak: yedek ajan çağrılmaz
  }
  try { await yukle(); } catch { return null; }
  if (denet) {
    const gateD = paidOnce || ((req) => require('./openai-editor').paidOnce(db, { ...req, context, ajan: 'denetci' }, { aiCfg, now }));
    let r;
    try {
      r = await runHybridEditor({ role, jobKey, policy: { mode: 'enforce' }, sources, free: async () => freeValue, validate: dogrula, paidOnce: gateD });
      // Denetçinin düzeltmesi kurallara uymuyorsa (kopya, uydurma rakam) sağlıklı ücretsiz taslak korunur, haber bekletilmez
      if (r.reason === 'invalid_editor_result' && (await dogrula(freeValue, sources, role)) === true) r = safe('free', freeValue, 'review_invalid');
    } catch { return null; }
    if (!/^paid_/.test(r.reason)) await kaydet(db, { role, jobKey, mode: 'denetci', result: r, freeValue, now });
    return { ...r, mode: 'denetci', uygula: true };
  }
  const gate = paidOnce || ((req) => require('./openai-editor').paidOnce(db, { ...req, context }, { aiCfg, now }));
  let result;
  try {
    result = await runHybridEditor({ role, jobKey, policy: { mode: p.mode }, sources, free: async () => freeValue,
      validate: dogrula, paidOnce: gate });
  } catch {
    return null; // yapılandırma hatası: mevcut yol sürer
  }
  await kaydet(db, { role, jobKey, mode: p.mode, result, freeValue, now }); // ücretsiz ve ücretli metin yan yana (kalite kıyası)
  return { ...result, mode: p.mode, uygula: p.mode === 'enforce' };
}

/**
 * İlgili haber kaynak metinleri: olayın lider haberi + aynı olaydaki diğer yayıncı haberleri (articles belgeleri;
 * başlık, RSS özeti, yayıncı, adres). En çok 8 belge. Yalnız mod açıkken çağrılır.
 */
async function kaynakMetinleri(db, story) {
  const items = require('./importance').storyItems(story);
  const ids = [...new Set([story.id, ...items.map((i) => i.id)])].filter(Boolean).slice(0, 8);
  const out = [];
  for (const id of ids) {
    try {
      const d = await db.doc(`articles/${id}`).get();
      if (!d.exists) continue;
      const a = d.data() || {};
      out.push({ id, title: String(a.title || '').slice(0, 250), summary: String(a.summary || '').slice(0, 700), source: String(a.source_name || '').slice(0, 80), url: String(a.url || '').slice(0, 300) });
    } catch { /* tek belge hatası atlanır */ }
  }
  if (!out.length) out.push({ id: story.id, title: story.title, sum: story.sum || '', items: items.map((i) => i.t).filter(Boolean).slice(0, 8) });
  return out;
}

module.exports = { kaynakMetinleri, ROLES, runHybridEditor, politika, hibritUygula, VALIDATORS, rakamlarKaynakta };
