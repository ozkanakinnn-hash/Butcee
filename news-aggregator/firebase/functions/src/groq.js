'use strict';

/**
 * Groq (ücretsiz katman, OpenAI uyumlu API) — Gemini yanıt veremeyince (yoğunluk 503, kota 429, devre kesici) yedek.
 * Anahtar: Firebase gizli anahtarı GROQ_API_KEY (yalnız sunucuda; kodda/depoda yok). Ayar: app_meta/ai.groq (false → kapalı),
 * app_meta/ai.groq_models (sıra), app_meta/ai.groq_daily (günlük üst sınır, vars. 500).
 * Çıktılar Gemini çıktısıyla AYNI denetimlerden geçer (kopya, uydurma rakam, emoji, uzunluk) — çağıran kod değişmez.
 * Gönderilen veri: yalnız kamuya açık haber başlıkları/özetleri ve editör talimatı; kullanıcı verisi yok.
 */

const API = 'https://api.groq.com/openai/v1';
const DEFAULT_MODELS = ['llama-3.3-70b-versatile', 'meta-llama/llama-4-maverick-17b-128e-instruct', 'qwen/qwen3-32b', 'llama-3.1-8b-instant'];
const DAILY_DEFAULT = 500;
const dayOf = (ms) => new Date(ms + 3 * 3_600_000).toISOString().slice(0, 10);

/** Denenecek modeller: ayar > keşfedilen listede bulunan varsayılanlar > varsayılanlar (saf fonksiyon). */
function groqOrder(config = {}) {
  if (Array.isArray(config.groq_models) && config.groq_models.length) return config.groq_models.map(String);
  const avail = Array.isArray(config.groq_available) && config.groq_available.length ? new Set(config.groq_available) : null;
  const list = avail ? DEFAULT_MODELS.filter((m) => avail.has(m)) : DEFAULT_MODELS;
  return list.length ? list.slice(0, 3) : DEFAULT_MODELS.slice(0, 3);
}

/** "<think>…</think>" bloklarını (düşünen modeller) atar. */
const stripThink = (t) => String(t || '').replace(/<think>[\s\S]*?<\/think>/gi, '').trim();

/**
 * Groq ile üretim. @returns {Promise<{text: string, model: string, error: string}>}
 */
async function generateGroq(prompt, {
  config = {}, apiKey = process.env.GROQ_API_KEY, fetchImpl = fetch, json = false, maxOutputTokens = 2048, temperature = 0.2,
  timeoutMs = 30_000, db = null, now = Date.now(),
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
  for (const model of groqOrder(config)) {
    try {
      const res = await fetchImpl(`${API}/chat/completions`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${key}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          model,
          messages: [...(system ? [{ role: 'system', content: system }] : []), { role: 'user', content: task }],
          temperature,
          max_tokens: Math.min(maxOutputTokens, 8192),
          ...(json ? { response_format: { type: 'json_object' } } : {}),
        }),
        signal: AbortSignal.timeout(timeoutMs),
      });
      if (!res.ok) {
        const body = (await res.text().catch(() => '')).replace(/\s+/g, ' ').slice(0, 140);
        errors.push(`groq:${model}: HTTP ${res.status} ${body}`.trim());
        if (res.status === 401 || res.status === 403) break; // anahtar hatası: diğer modeller de aynı
        continue;
      }
      const j = await res.json();
      const text = stripThink(j.choices && j.choices[0] && j.choices[0].message && j.choices[0].message.content);
      if (text) { out = { text, model: `groq:${model}`, error: '' }; break; }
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

module.exports = { generateGroq, checkGroq, groqOrder, stripThink, DEFAULT_MODELS, DAILY_DEFAULT };
