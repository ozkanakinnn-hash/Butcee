'use strict';

/**
 * Groq (ücretsiz katman, OpenAI uyumlu API) — ANA sağlayıcı (app_meta/ai.primary, vars. "groq"); yanıt veremezse Gemini.
 * Ücretsiz katmanda model başına günlük istek/token sınırı var: 429 alan model `Retry-After` süresince (yoksa 1 saat;
 * günlük sınırda 6 saat) atlanır, sıradaki Groq modeline, en sonda Gemini'ye geçilir.
 * Anahtar: Firebase gizli anahtarı GROQ_API_KEY (yalnız sunucuda; kodda/depoda yok). Ayar: app_meta/ai.groq (false → kapalı),
 * app_meta/ai.groq_models (sıra), app_meta/ai.groq_daily (günlük üst sınır, vars. 500).
 * Çıktılar Gemini çıktısıyla AYNI denetimlerden geçer (kopya, uydurma rakam, emoji, uzunluk) — çağıran kod değişmez.
 * Gönderilen veri: yalnız kamuya açık haber başlıkları/özetleri ve editör talimatı; kullanıcı verisi yok.
 */

const API = 'https://api.groq.com/openai/v1';
const DEFAULT_MODELS = ['openai/gpt-oss-120b', 'llama-3.3-70b-versatile', 'qwen/qwen3-32b', 'openai/gpt-oss-20b'];
const DAILY_DEFAULT = 1500;
const dayOf = (ms) => new Date(ms + 3 * 3_600_000).toISOString().slice(0, 10);

// Groq model adları sık değişir: hesabın erişebildiği listeden (checkGroq → groq_available) bu tercih sırasıyla seçilir.
const PREFER = [/gpt-oss-120b/, /llama-4-maverick|llama-3\.3-70b/, /qwen[\w.-]*-(2[0-9]|3[0-9])b|qwen3/, /kimi/, /llama-4-scout/, /gpt-oss-20b/, /llama-3\.1-8b/];

/** Denenecek modeller: ayar > hesabın listesinden tercih sırasıyla en iyi 3 > varsayılanlar (saf fonksiyon). */
function groqOrder(config = {}) {
  if (Array.isArray(config.groq_models) && config.groq_models.length) return config.groq_models.map(String);
  const avail = Array.isArray(config.groq_available) && config.groq_available.length ? config.groq_available.map(String) : null;
  if (!avail) return DEFAULT_MODELS.slice(0, 3);
  const rank = (m) => { const i = PREFER.findIndex((re) => re.test(m)); return i < 0 ? 99 : i; };
  const ranked = avail.filter((m) => rank(m) < 99).sort((a, b) => rank(a) - rank(b));
  return (ranked.length ? ranked : avail).slice(0, 3);
}

/**
 * Groq hatasından atlama süresi (saf fonksiyon): 429 → Retry-After (sn) kadar (en az 1 dk, en çok 24 sa); başlık yoksa
 * günlük sınır (per day / TPD / RPD) → 6 sa, dakikalık → 1 dk; 404 / model kaldırıldı → 7 gün. Diğerleri atlanmaz.
 */
function groqBlock(status, body = '', retryAfter = null, now = Date.now()) {
  if (status === 429) {
    const sec = Number(retryAfter);
    if (Number.isFinite(sec) && sec > 0) return { until: now + Math.min(24 * 3600, Math.max(60, sec)) * 1000, why: 'kota' };
    if (/per day|tokens per day|requests per day|\bTPD\b|\bRPD\b/i.test(body)) return { until: now + 6 * 3_600_000, why: 'günlük kota' };
    return { until: now + 60_000, why: 'dakikalık kota' };
  }
  if (status === 404 || (status === 400 && /decommissioned|does not exist|not found/i.test(body))) return { until: now + 7 * 86_400_000, why: 'model yok' };
  return null;
}

/** "<think>…</think>" bloklarını (düşünen modeller) atar. */
const stripThink = (t) => String(t || '').replace(/<think>[\s\S]*?<\/think>/gi, '').trim();

/**
 * Groq ile üretim. @returns {Promise<{text: string, model: string, error: string}>}
 */
async function generateGroq(prompt, {
  config = {}, apiKey = process.env.GROQ_API_KEY, fetchImpl = fetch, json = false, maxOutputTokens = 2048, temperature = 0.2,
  timeoutMs = 30_000, db = null, now = Date.now(), suz = null,
} = {}) {
  const key = String(apiKey || '').trim();
  if (!key) return { text: '', model: '', error: 'GROQ_API_KEY yok' };
  if (config.groq === false) return { text: '', model: '', error: 'Groq kapalı' };
  // Günlük üst sınır (kendi korumamız; Groq'un ücretsiz sınırının altında kalır)
  let usage = {};
  if (db) {
    try { usage = ((await db.doc('notify_state/ai_usage').get()).data() || {}).groq || {}; } catch { /* sayaç yok */ }
    const count = usage.day === dayOf(now) ? usage.count || 0 : 0;
    if (count >= (Number(config.groq_daily) || DAILY_DEFAULT)) return { text: '', model: '', error: `Groq günlük sınır (${count})` };
  }
  const { splitPrompt } = require('./gemini');
  const { system, task } = splitPrompt(prompt);
  const errors = [];
  let out = { text: '', model: '', error: '' };
  const blocks = Object.fromEntries(Object.entries(usage.blocks || {}).filter(([, v]) => v && v.until > now));
  const order = groqOrder(config).filter((m) => !suz || suz(m));
  if (!order.length) return { text: '', model: '', error: 'Groq: uygun model yok' };
  const usable = order.filter((m) => !blocks[m]);
  if (!usable.length) return { text: '', model: '', error: `Groq modelleri geçici olarak atlandı (${order.map((m) => `${m}: ${blocks[m].why}`).join(', ')})` };
  const queue = usable.map((model) => ({ model, plain: false }));
  for (let qi = 0; qi < queue.length; qi += 1) {
    const { model, plain } = queue[qi];
    try {
      const res = await fetchImpl(`${API}/chat/completions`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${key}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          model,
          messages: [...(system ? [{ role: 'system', content: system }] : []), { role: 'user', content: task }],
          temperature,
          max_tokens: Math.min(maxOutputTokens, 8192),
          ...(json && !plain ? { response_format: { type: 'json_object' } } : {}),
          ...(/gpt-oss/.test(model) ? { reasoning_effort: 'low' } : {}),
        }),
        signal: AbortSignal.timeout(timeoutMs),
      });
      if (!res.ok) {
        const body = (await res.text().catch(() => '')).replace(/\s+/g, ' ').slice(0, 140);
        errors.push(`groq:${model}: HTTP ${res.status} ${body}`.trim());
        if (res.status === 401 || res.status === 403) break; // anahtar hatası: diğer modeller de aynı
        // Groq'un JSON kipi denetimi (json_validate_failed): aynı model bir kez JSON kipi KAPALI denenir;
        // istem zaten JSON istiyor, çağıran kod yanıttaki ilk { ile son } arasını ayıklıyor
        if (res.status === 400 && json && !plain && /validate json|json_validate/i.test(body)) {
          queue.splice(qi + 1, 0, { model, plain: true });
          continue;
        }
        const block = groqBlock(res.status, body, res.headers && typeof res.headers.get === 'function' ? res.headers.get('retry-after') : null, now);
        if (block) blocks[model] = block;
        continue;
      }
      const j = await res.json();
      const text = stripThink(j.choices && j.choices[0] && j.choices[0].message && j.choices[0].message.content);
      if (text) { out = { text, model: `groq:${model}`, error: '', ...(errors.length ? { denenen: errors } : {}) }; break; }
      errors.push(`groq:${model}: boş yanıt`);
    } catch (err) {
      errors.push(`groq:${model}: ${err.name === 'TimeoutError' ? 'zaman aşımı' : err.message}`.slice(0, 140));
    }
  }
  if (!out.text) out.error = errors.join(' | ') || 'Groq yanıt yok';
  if (db) {
    try {
      const same = usage.day === dayOf(now);
      await db.doc('notify_state/ai_usage').set({
        groq: {
          day: dayOf(now), count: (same ? usage.count || 0 : 0) + 1, ok: (same ? usage.ok || 0 : 0) + (out.text ? 1 : 0),
          errors: (same ? usage.errors || 0 : 0) + (out.text ? 0 : 1), ...(out.text ? { last_model: out.model } : { last_error: out.error.slice(0, 200) }),
          blocks,
        },
      }, { merge: true });
    } catch { /* sayaç yazılamazsa önemli değil */ }
  }
  return out;
}

/** Bağlantı denetimi + model listesi (günde bir kez; üretim kotası harcamaz) → app_meta/ai.groq_status / groq_available. */
async function checkGroq(db, { apiKey = process.env.GROQ_API_KEY, fetchImpl = fetch, now = Date.now(), force = false } = {}) {
  const key = String(apiKey || '').trim();
  const ref = db.doc('app_meta/ai');
  const day = dayOf(now);
  try {
    const cur = (await ref.get()).data() || {};
    if (!force && cur.groq_day === day) return { status: 'güncel' };
    if (!key) {
      await ref.set({ groq_day: day, groq_status: 'anahtar yok (GROQ_API_KEY)' }, { merge: true });
      return { status: 'anahtar yok' };
    }
    const res = await fetchImpl(`${API}/models`, { headers: { Authorization: `Bearer ${key}` }, signal: AbortSignal.timeout(15_000) });
    if (!res.ok) {
      const status = `hata: HTTP ${res.status}${res.status === 401 ? ' (anahtar geçersiz)' : ''}`;
      await ref.set({ groq_day: day, groq_status: status }, { merge: true });
      return { status };
    }
    const ids = ((await res.json()).data || []).map((m) => String(m.id || '')).filter(Boolean);
    const avail = ids.filter((m) => !/whisper|tts|guard|playai|distil|orpheus|compound/i.test(m)).slice(0, 60);
    await ref.set({ groq_day: day, groq_status: `bağlandı (${avail.length} model)`, groq_available: avail }, { merge: true });
    return { status: 'bağlandı', count: avail.length, order: groqOrder({ groq_available: avail }) };
  } catch (err) {
    try { await ref.set({ groq_day: day, groq_status: `hata: ${String(err.message).slice(0, 120)}` }, { merge: true }); } catch { /* izleme */ }
    return { status: 'hata', error: err.message };
  }
}

module.exports = { generateGroq, checkGroq, groqOrder, groqBlock, stripThink, DEFAULT_MODELS, DAILY_DEFAULT };
