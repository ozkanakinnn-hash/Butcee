'use strict';

/**
 * Telegram (herkese açık) kanalının editörü: kurallar (social.js pickStory) adayı seçer, Gemini "kanala gitsin mi" der.
 * Yedek plan: Gemini yoksa/kota korumasındaysa null döner → kurallarla paylaşılır (eski davranış).
 * Kapatmak: app_meta/ai.kanal_ai = false.
 */

function buildPrompt(story, brief) {
  return [
    require('./editor').preamble(),
    'GÖREV: TELEGRAM KANALI. Kanal okuru gün içindeki önemli haberleri kaynağıyla takip eder (günde en fazla 8 paylaşım).',
    'Bu haber kanala gitsin mi? Önemsiz, belirsiz/duygusal başlık, magazin, sıradan spor, demeç ve bugün paylaşılanın',
    'tekrarı gitmez. Ülke gündemi, geniş kesimi ilgilendiren ekonomi, can güvenliği ve çok konuşulan konular gider.',
    '',
    'BUGÜN KANALLARDA PAYLAŞILANLAR:',
    brief.length ? brief.map((t) => `- ${t}`).join('\n') : '(yok)',
    '',
    `ADAY: ${JSON.stringify({ baslik: require('./guard').sanitize(story.title, 200), kaynak_sayisi: (story.srcs || []).length,
      kaynak_guveni: require('./trust').storyTrust(story).max, hiz_60dk: require('./trust').velocity(story), kategori: story.cat || '' })}`,
    '',
    'Yalnızca JSON: {"ok":true,"neden":"kısa gerekçe"}',
  ].join('\n');
}

/** @returns {Promise<{ok: boolean, neden: string}|null>} null = karar yok (kurallarla devam). */
async function judgeChannel(db, story, { now = Date.now(), generate } = {}) {
  try {
    const ai = (await db.doc('app_meta/ai').get()).data() || {};
    if (ai.enabled === false || ai.kanal_ai === false || ai.notify_ai === false) return null;
    if (!generate && !process.env.GEMINI_API_KEY) return null;
    const ed = require('./editor');
    const gem = require('./gemini');
    const gen = generate || (async (p) => gem.generate(p, { config: { ...gem.AI_DEFAULTS, ...ai }, maxOutputTokens: 2048, timeoutMs: 30_000, json: true, db, role: 'kanal', now }));
    const brief = generate ? [] : await ed.channelBrief(db, now);
    const r = await gen(buildPrompt(story, brief));
    if (!r.text) return null;
    const s = String(r.text).replace(/```(?:json)?/gi, '');
    const o = JSON.parse(s.slice(s.indexOf('{'), s.lastIndexOf('}') + 1));
    const verdict = { ok: o.ok === true, neden: String(o.neden || '').slice(0, 120) };
    await ed.logDecision(db, { kanal: 'Telegram kanalı', karar: verdict.ok ? 'gönder' : 'reddet', baslik: story.title, neden: verdict.neden, now });
    return verdict;
  } catch {
    return null;
  }
}

module.exports = { judgeChannel, buildPrompt };
