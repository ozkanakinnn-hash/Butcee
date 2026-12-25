'use strict';

/**
 * NÖBETÇİ AJAN (25 Aralık 2026) — kural tabanlı, ücretsiz; yapay zekâ çağrısı yapmaz.
 *
 * Her Groq/Gemini çağrısının sonucunu (başarı, hata türü, süre) izler. Bir sağlayıcı bozulursa (son çağrıların çoğu
 * hata ya da çok yavaş) 20 dakika sıranın SONUNA alınır: iş önce sağlam olana gider, bozuk olan yine de son çare kalır.
 * İkisi de yazamazsa yedek yazar (OpenAI, hibrit-editor.js) devreye girer. Sayaçlar haftalık karnede kullanılır.
 * Belge: notify_state/nobetci { saglayici: {groq|gemini: {son:[{t,ok,ms}], kapali, neden}}, gunler: {gün: {model: {n,hata,ms}}}, bos: [t] }.
 */

const BELGE = 'notify_state/nobetci';
const PENCERE_MS = 45 * 60_000;
const DINLENME_MS = 20 * 60_000;
const EN_AZ = 5;
const HATA_ORANI = 0.6;
const YAVAS_MS = 20_000;
const GUN_SAKLA = 15;

const gunOf = (ms) => new Date(ms + 3 * 3_600_000).toISOString().slice(0, 10);
const ortanca = (a) => { const s = [...a].sort((x, y) => x - y); return s.length ? s[Math.floor(s.length / 2)] : 0; };
/** Çağrı yapılmadan dönen yanıt (kendi kotamız, anahtar yok, model atlama) sağlayıcı arızası sayılmaz. */
const cagriYok = (hata) => /^(kota koruması|[A-Z_]*KEY yok|[A-Z_]+ yok|Groq kapalı|kapalı|Groq günlük sınır|Groq modelleri geçici|tüm modeller geçici)/i.test(String(hata || ''));

/** Saf: son çağrılara göre bozuk mu? ('' = sağlam) */
function teshis(son = [], now = Date.now()) {
  const l = son.filter((x) => now - x.t <= PENCERE_MS).slice(-10);
  if (l.length < EN_AZ) return '';
  const hata = l.filter((x) => !x.ok).length;
  if (hata / l.length >= HATA_ORANI) return `son ${l.length} çağrının ${hata} tanesi hata`;
  const med = ortanca(l.filter((x) => x.ok).map((x) => x.ms || 0));
  if (med > YAVAS_MS) return `yavaş (ortanca ${Math.round(med / 1000)} sn)`;
  return '';
}

/** Saf: sağlam sağlayıcılar önde, dinlenmedekiler sonda (hiçbiri silinmez). */
function sirala(sira = [], st = {}, now = Date.now()) {
  const kapali = (p) => ((st.saglayici || {})[p] || {}).kapali > now;
  return [...sira.filter((p) => !kapali(p)), ...sira.filter(kapali)];
}

/** Saf: bir üretim isteğinin denemelerini duruma işler. denemeler: [{saglayici, model, ok, ms, hata}] */
function isle(st = {}, denemeler = [], now = Date.now()) {
  const saglayici = { ...(st.saglayici || {}) };
  const gun = gunOf(now);
  const gunler = Object.fromEntries(Object.entries(st.gunler || {}).filter(([g]) => now - Date.parse(`${g}T00:00:00Z`) < GUN_SAKLA * 86_400_000));
  gunler[gun] = { ...(gunler[gun] || {}) };
  const say = (model, ok, ms) => {
    const k = String(model || '?').replace(/[.~*/[\]]/g, '_').slice(0, 60);
    const e = gunler[gun][k] || { ad: String(model || '?').slice(0, 60), n: 0, hata: 0, ms: 0 };
    gunler[gun][k] = { ...e, n: e.n + 1, hata: e.hata + (ok ? 0 : 1), ms: e.ms + (ok ? ms || 0 : 0) };
  };
  for (const d of denemeler) {
    if (!d.ok && cagriYok(d.hata)) continue;
    const e = saglayici[d.saglayici] || {};
    const son = [...(e.son || []), { t: now, ok: Boolean(d.ok), ms: Math.round(d.ms || 0) }].slice(-20);
    const neden = teshis(son, now);
    saglayici[d.saglayici] = neden ? { son: [], kapali: now + DINLENME_MS, neden, at: now } : { ...e, son };
    for (const m of d.hataliModeller || []) say(m, false, 0);
    if (d.ok) say(d.model, true, d.ms);
  }
  const yazildi = denemeler.some((d) => d.ok);
  // Hiçbir ücretsiz model yazamadı: art arda sayılır (sağlık alarmı 3'te uyarır); ilk başarıda sıfırlanır
  const bos = yazildi ? [] : denemeler.length ? [...(st.bos || []), now].filter((t) => now - t < 3 * 3_600_000).slice(-20) : st.bos || [];
  return { saglayici, gunler, bos, updated_at: now };
}

/** Hata metninden hatalı modeller: "groq:openai/gpt-oss-120b: HTTP 429 … | gemini-flash-latest: HTTP 503" */
function hataliModeller(hata = '', saglayici = '') {
  const out = [];
  for (const p of String(hata).split(' | ')) {
    const m = /^((?:groq:)?[\w./-]+): (?!atlandı)/.exec(p.trim());
    if (m && /gpt|llama|qwen|gemini|gemma|kimi|:/.test(m[1])) out.push(saglayici === 'gemini' ? `gemini:${m[1]}` : m[1]);
  }
  return out.slice(0, 6);
}

async function oku(db) {
  if (!db) return {};
  try { return (await db.doc(BELGE).get()).data() || {}; } catch { return {}; }
}

async function kaydet(db, denemeler, now = Date.now()) {
  if (!db || !denemeler.length) return;
  try { await db.doc(BELGE).set(isle(await oku(db), denemeler, now)); } catch { /* izleme ana işi bozmaz */ }
}

/** Saf: sağlık alarmı için özet. */
function durum(st = {}, now = Date.now()) {
  const kapali = Object.entries(st.saglayici || {}).filter(([, e]) => e && e.kapali > now).map(([p, e]) => `${p}: ${e.neden}`);
  return { kapali, bosArt: (st.bos || []).filter((t) => now - t < 60 * 60_000).length };
}

module.exports = { BELGE, teshis, sirala, isle, hataliModeller, oku, kaydet, durum, gunOf, cagriYok };
