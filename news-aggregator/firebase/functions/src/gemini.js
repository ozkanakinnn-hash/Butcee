'use strict';

/**
 * Gemini API ile Türkçe haber özetleri (bülten özeti + tek haber özeti).
 *
 * API anahtarı Firebase Secret olarak saklanır:
 *   firebase functions:secrets:set GEMINI_API_KEY
 * index.js'teki fonksiyon secrets: ['GEMINI_API_KEY'] ile deklare edilir.
 *
 * Ayarlar `app_meta/ai` belgesinde (deploy gerekmez):
 *   { enabled: true, model: "gemini-flash-latest", story_summary: true }
 * - `model` kapatılırsa/yanıt vermezse FALLBACK_MODELS sırayla denenir; çalışan model `active_model`
 *   alanına, son hata `last_error` alanına yazılır (Firestore Console'dan izlenir).
 *
 * Anahtar yoksa veya tüm modeller hata verirse özet boş döner — bülten yine oluşturulur.
 */

const { logger } = require('firebase-functions');

const DEFAULT_MODEL = 'gemini-flash-latest';
// gemini-2.0-flash ve gemini-2.5-flash Aralık 2026'da kaldırıldı (404). Takma adlar (-latest) güncel modele gider.
// Liste kod değişmeden `app_meta/ai.fallback_models` ile değiştirilebilir.
const FALLBACK_MODELS = ['gemini-flash-latest', 'gemini-flash-lite-latest'];
const ENDPOINT = (model) => `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`;
const TIMEOUT_MS = 20_000;
const CONFIG_DOC = 'app_meta/ai';

const AI_DEFAULTS = { enabled: true, model: DEFAULT_MODEL, story_summary: true };

/** Ayar belgesini okur; okunamazsa varsayılanlar. */
async function loadAiConfig(db) {
  if (!db) return { ...AI_DEFAULTS };
  try {
    return { ...AI_DEFAULTS, ...((await db.doc(CONFIG_DOC).get()).data() || {}) };
  } catch {
    return { ...AI_DEFAULTS };
  }
}

// ── Model yönlendirme (ücretsiz kotalar model başına ayrıdır) ──────────────────
// Yüksek hacimli hafif işler (Son Dakika sekmesi, özet, kanal) yüksek kotalı flash-lite'a; önemli işler flash'a; dizi için
// pro (küçük kota, günde 1 çağrı yeter) ve Gemma (aynı anahtar, ayrı ve geniş kota) yedek. `app_meta/ai.role_models` ile
// görev başına, `fallback_models` ile genel yedek sırası kod değişmeden ayarlanır.
const LITE = 'gemini-flash-lite-latest';
const FLASH = 'gemini-flash-latest';
const PRO = 'gemini-pro-latest';
const GEMMA = 'gemma-3-27b-it';
const ROLE_MODELS = {
  sondakika: [LITE, FLASH, GEMMA],
  ozet: [LITE, FLASH, GEMMA],
  kanal: [LITE, FLASH, GEMMA],
  flood: [FLASH, PRO, LITE, GEMMA],
};

/** Denenecek modeller: görev sırası (ayar > varsayılan) ya da ayardaki model + yedekler; tekrarsız. */
function modelOrder(config, role = null) {
  const custom = role && config.role_models && Array.isArray(config.role_models[role]) && config.role_models[role].length
    ? config.role_models[role].map(String) : null;
  if (custom) return [...new Set(custom)];
  if (role && ROLE_MODELS[role]) return [...ROLE_MODELS[role]];
  const fb = Array.isArray(config.fallback_models) && config.fallback_models.length ? config.fallback_models.map(String) : [...FALLBACK_MODELS, GEMMA];
  return [...new Set([String(config.model || DEFAULT_MODEL).trim(), ...fb].filter(Boolean))];
}

/**
 * Model hatasından ne kadar süre atlanacağı (saf fonksiyon):
 *  429 günlük kota → Google kotası Pasifik gece yarısı yenilenir (≈ 08:00 UTC = 11:00 TSİ); dakikalık kota → 2 dk
 *  404 (model kaldırıldı / yok) → 7 gün. Diğerleri (503 yoğunluk, zaman aşımı) → atlanmaz.
 */
function blockFor(status, body, now = Date.now()) {
  if (status === 429) {
    if (/per ?day|perday|daily|RequestsPerDay/i.test(body)) {
      const d = new Date(now);
      let until = Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate(), 8, 5);
      if (until <= now) until += 86_400_000;
      return { until, why: 'günlük kota' };
    }
    return { until: now + 2 * 60_000, why: 'dakikalık kota' };
  }
  if (status === 404) return { until: now + 7 * 86_400_000, why: 'model yok' };
  return null;
}

/** Gemini yanıtından metni çıkarır (saf fonksiyon). */
function extractText(json) {
  const parts = (json && json.candidates && json.candidates[0] && json.candidates[0].content && json.candidates[0].content.parts) || [];
  return parts.filter((p) => p && typeof p.text === 'string' && !p.thought).map((p) => p.text).join('').trim();
}

/**
 * Bir istem için özet üretir; model hatasında sıradaki modeli dener.
 * @returns {Promise<{text: string, model: string, error: string}>}
 */
async function generate(prompt, opts = {}) {
  const { db = null, role = null, now = Date.now() } = opts;
  // Ücretsiz Gemini koruması (src/editor.js): görev (role) ve db verilirse kota/devre kesici kontrolü + sayaç.
  if (db && role && opts.apiKey !== '' && (opts.apiKey || process.env.GEMINI_API_KEY) && (opts.config || AI_DEFAULTS).enabled !== false) {
    const ed = require('./editor');
    const gate = await ed.aiGate(db, role, now);
    if (!gate.ok) return { text: '', model: '', error: `kota koruması: ${gate.reason}` };
    const blocked = await ed.blockedModels(db, now); // kotası dolan / kaldırılan modeller atlanır
    const events = [];
    const r = await generateRaw(prompt, { ...opts, role, blocked, events, now });
    await ed.aiRecord(db, role, { ok: Boolean(r.text), error: r.error, now, events });
    return r;
  }
  return generateRaw(prompt, { ...opts, role });
}

async function generateRaw(prompt, {
  config = AI_DEFAULTS, fetchImpl = fetch, apiKey = process.env.GEMINI_API_KEY,
  maxOutputTokens = 2048, timeoutMs = TIMEOUT_MS, json = false, temperature = 0.2, schema = null,
  role = null, blocked = {}, events = [], now = Date.now(), deadlineMs = 0, startedAt = Date.now(),
} = {}) {
  if (!apiKey) return { text: '', model: '', error: 'GEMINI_API_KEY yok' };
  // Editör kimliği/ilkeleri (editor.preamble, SYSTEM_MARK'a kadar) → systemInstruction; görev metni → kullanıcı mesajı
  const { system, task } = splitPrompt(prompt);
  let useSchema = Boolean(json && schema);
  if (config.enabled === false) return { text: '', model: '', error: 'kapalı' };
  let lastError = '';
  const errors = []; // denenen her modelin hatası (yalnız sonuncusu değil → asıl neden görünür)
  const order = modelOrder(config, role);
  const usable = order.filter((m) => !(blocked[m] && blocked[m].until > now));
  if (!usable.length) return { text: '', model: '', error: `tüm modeller geçici olarak atlandı (${order.map((m) => `${m}: ${(blocked[m] || {}).why || '-'}`).join(', ')})` };
  for (const model of usable) {
    // Toplam süre sınırı (ör. dizi: 120 sn): dolduysa kalan modeller denenmez, çağıran sonra yeniden dener
    if (deadlineMs && Date.now() - startedAt > deadlineMs) { errors.push('süre sınırı doldu, kalan modeller denenmedi'); break; }
    // Gemma: sistem talimatı ve JSON kipi desteklenmez → talimat mesaja eklenir, JSON istemle istenir
    const gemma = /^gemma/i.test(model);
    try {
      const res = await fetchImpl(ENDPOINT(model), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'x-goog-api-key': apiKey },
        body: JSON.stringify({
          ...(system && !gemma ? { systemInstruction: { parts: [{ text: system }] } } : {}),
          contents: [{ role: 'user', parts: [{ text: gemma && system ? `${system}\n\n${task}` : task }] }],
          // Düşünen modeller düşünme jetonlarını da bu sınırdan harcar; kısa sınır boş yanıt döndürür.
          generationConfig: {
            maxOutputTokens, temperature,
            ...(json && !gemma ? { responseMimeType: 'application/json' } : {}),
            ...(useSchema && !gemma ? { responseSchema: schema } : {}),
          },
        }),
        signal: AbortSignal.timeout(timeoutMs),
      });
      if (!res.ok) {
        const full = (await res.text().catch(() => '')).replace(/\s+/g, ' ');
        const body = full.slice(0, 160);
        lastError = `${model}: HTTP ${res.status} ${body}`.trim();
        errors.push(lastError.slice(0, 110));
        const block = blockFor(res.status, full, now);
        events.push({ model, status: res.status, ...(block ? { block } : {}) });
        // Model şemayı desteklemiyorsa aynı modelde şemasız bir kez daha dene
        if (res.status === 400 && useSchema && /schema/i.test(body)) { useSchema = false; return generateRaw(prompt, { config, fetchImpl, apiKey, maxOutputTokens, timeoutMs, json, temperature, role, blocked, events, now, deadlineMs, startedAt }); }
        // Anahtar hatası (400/401/403) diğer modellerde de aynıdır; boşuna deneme.
        if ([400, 401, 403].includes(res.status) && !/model/i.test(body)) break;
        continue;
      }
      const text = extractText(await res.json());
      events.push({ model, status: text ? 200 : 'boş' });
      if (text) return { text, model, error: '' };
      lastError = `${model}: boş yanıt`;
      errors.push(lastError);
    } catch (err) {
      lastError = `${model}: ${err.name === 'TimeoutError' || err.name === 'AbortError' ? 'zaman aşımı' : err.message}`;
      errors.push(lastError.slice(0, 110));
      events.push({ model, status: 'hata' });
    }
  }
  return { text: '', model: '', error: errors.length > 1 ? errors.join(' | ') : lastError };
}

/**
 * Görsel üretimi (dizinin tek görseli). Model `app_meta/ai.image_model` (vars. gemini-2.5-flash-image). Ücretsiz katmanda
 * görsel modeli kapalı olabilir → hata döner, çağıran kendi çizimimize geçer. Kota koruması: görev "gorsel".
 * @returns {Promise<{data: Buffer|null, mime: string, model: string, error: string}>}
 */
async function generateImage(prompt, { db = null, now = Date.now(), fetchImpl = fetch, apiKey = process.env.GEMINI_API_KEY, model, timeoutMs = 40_000 } = {}) {
  if (!apiKey) return { data: null, mime: '', model: '', error: 'GEMINI_API_KEY yok' };
  let m = model;
  if (!m && db) {
    try { m = ((await db.doc('app_meta/ai').get()).data() || {}).image_model; } catch { /* varsayılan */ }
  }
  m = String(m || 'gemini-2.5-flash-image').trim();
  if (db) {
    const ed = require('./editor');
    const gate = await ed.aiGate(db, 'gorsel', now);
    if (!gate.ok) return { data: null, mime: '', model: m, error: `kota koruması: ${gate.reason}` };
  }
  try {
    const res = await fetchImpl(ENDPOINT(m), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'x-goog-api-key': apiKey },
      body: JSON.stringify({ contents: [{ role: 'user', parts: [{ text: prompt }] }], generationConfig: { responseModalities: ['IMAGE', 'TEXT'] } }),
      signal: AbortSignal.timeout(timeoutMs),
    });
    if (!res.ok) {
      const body = (await res.text().catch(() => '')).slice(0, 160).replace(/\s+/g, ' ');
      if (db) await require('./editor').aiRecord(db, 'gorsel', { ok: false, error: `HTTP ${res.status}`, now });
      return { data: null, mime: '', model: m, error: `${m}: HTTP ${res.status} ${body}`.trim() };
    }
    const j = await res.json();
    const parts = (((j.candidates || [])[0] || {}).content || {}).parts || [];
    const img = parts.find((p) => p.inlineData && /^image\//.test(p.inlineData.mimeType || ''));
    if (db) await require('./editor').aiRecord(db, 'gorsel', { ok: Boolean(img), now });
    if (!img) return { data: null, mime: '', model: m, error: `${m}: görsel dönmedi` };
    return { data: Buffer.from(img.inlineData.data, 'base64'), mime: img.inlineData.mimeType, model: m, error: '' };
  } catch (err) {
    return { data: null, mime: '', model: m, error: `${m}: ${err.name === 'TimeoutError' ? 'zaman aşımı' : err.message}` };
  }
}

/** editor.preamble ile başlayan istemi sistem talimatı + görev olarak ikiye ayırır (saf fonksiyon). */
function splitPrompt(prompt) {
  const mark = '=== GÖREV ===';
  const text = String(prompt || '');
  const i = text.indexOf(mark);
  if (i < 0) return { system: '', task: text };
  return { system: text.slice(0, i).trim(), task: text.slice(i + mark.length).trim() };
}

/** Sonucu ayar belgesine işler (izleme için); hata çekimi bozmaz. */
async function recordStatus(db, result) {
  if (!db || result.error === 'kapalı') return;
  const { Timestamp } = require('firebase-admin/firestore');
  try {
    await db.doc(CONFIG_DOC).set(
      result.text
        ? { active_model: result.model, last_ok_at: Timestamp.now(), last_error: '' }
        : { last_error: result.error, last_error_at: Timestamp.now() },
      { merge: true },
    );
  } catch {
    // izleme kaydı yazılamazsa önemli değil
  }
  if (!result.text) logger.warn('Gemini özet alınamadı', { error: result.error });
}

const clean = (text, max) => {
  const t = String(text || '').replace(/\*\*|__|^#+\s*/gm, '').replace(/\s+/g, ' ').trim();
  return t.length <= max ? t : `${t.slice(0, max - 1).trimEnd()}…`;
};

/** Bülten istemi (saf fonksiyon). */
function briefingPrompt(stories) {
  const lines = stories.slice(0, 7).map((s, i) => {
    const src = s.source || (s.srcs && s.srcs[0]) || (s.sources && s.sources[0]) || '';
    return `${i + 1}. ${s.title}${src ? ` (${src})` : ''}`;
  });
  return [
    'Aşağıdaki haber başlıklarından bugünün gündemini 2-3 kısa Türkçe cümleyle özetle.',
    'Yalnızca verilen bilgileri kullan, yorum ve tahmin ekleme. Başlık, madde işareti veya emoji yazma.',
    '',
    ...lines,
  ].join('\n');
}

/** Tek haber istemi (saf fonksiyon). */
function storyPrompt(story) {
  return [
    'Aşağıdaki haberi tek, tarafsız ve kısa bir Türkçe cümleyle özetle (en fazla 200 karakter).',
    'Yalnızca verilen bilgileri kullan; yorum, tahmin, emoji veya başlık ekleme.',
    '',
    `Başlık: ${story.title}`,
    story.sum ? `Özet: ${story.sum}` : '',
    story.srcs && story.srcs.length ? `Haberi veren yayıncılar: ${story.srcs.slice(0, 8).join(', ')}` : '',
  ].filter(Boolean).join('\n');
}

/**
 * Bülten hikâyelerini 2–3 cümleyle özetler.
 * @returns {Promise<string>} Türkçe özet; hata durumunda boş string.
 */
async function summarizeBriefing(stories, { db = null, fetchImpl, apiKey } = {}) {
  if (!stories || !stories.length) return '';
  const config = await loadAiConfig(db);
  const r = await generate(briefingPrompt(stories), { config, fetchImpl, apiKey, db, role: 'bulten' });
  await recordStatus(db, r);
  return clean(r.text, 600);
}

/** Tek haberi bir cümleyle özetler (Make paylaşımları için). Kapalıysa boş string. */
async function summarizeStory(story, { db = null, fetchImpl, apiKey } = {}) {
  const config = await loadAiConfig(db);
  if (config.story_summary === false) return '';
  const r = await generate(storyPrompt(story), { config, fetchImpl, apiKey, db, role: 'ozet' });
  await recordStatus(db, r);
  return clean(r.text, 240);
}

module.exports = {
  splitPrompt,
  loadAiConfig, recordStatus,
  summarizeBriefing, summarizeStory, generate, extractText, modelOrder, briefingPrompt, storyPrompt,
  AI_DEFAULTS, FALLBACK_MODELS, ROLE_MODELS, modelOrder, blockFor, generateImage,
};
