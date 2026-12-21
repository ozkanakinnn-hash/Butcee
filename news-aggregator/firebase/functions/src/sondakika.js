'use strict';

/**
 * Uygulamadaki "Son Dakika" sekmesinin editörü. Son dakika kaynaklarından gelen her haber `breaking_at` alır ve sekmede
 * görünür; Gemini her turdaki yeni adayları inceler, gerçekten son dakika niteliğinde OLMAYANLARIN `breaking_at`
 * alanını kaldırır (haber kendi kategorisinde kalır). Bildirimleri etkilemez.
 *
 * Yedek plan: Gemini yoksa / kota koruması devredeyse hiçbir şey değişmez (eski kural: son dakika kaynağı = sekme).
 * Kapatmak: app_meta/ai.sondakika_ai = false.
 */

const { FieldValue } = require('firebase-admin/firestore');

const MAX_PER_CALL = 25;

function buildPrompt(items) {
  return [
    require('./editor').preamble(),
    'GÖREV: UYGULAMANIN "SON DAKİKA" SEKMESİ. Aşağıdaki haberlerden hangileri gerçekten SON DAKİKA niteliğinde?',
    'Son dakika: yeni gerçekleşmiş, hemen bilinmesi gereken gelişme (karar, kaza, deprem, saldırı, açıklanan sonuç,',
    'kabul edilen kanun, gözaltı/tutuklama gibi yeni olay). Son dakika DEĞİL: araştırma, röportaj, analiz, köşe yazısı,',
    'magazin, belirsiz/duygusal başlık ("Çaresizlere ilham verdi"), maç önü yazısı, tarihçe, servis haberi, yorum.',
    '',
    JSON.stringify(items.map((a) => ({ id: a.id, baslik: require('./guard').sanitize(a.data.title, 200), ozet: require('./guard').sanitize(a.data.summary || '', 160) }))),
    '',
    'Yalnızca JSON: {"kararlar":[{"id":"...","son_dakika":true}]}',
  ].join('\n');
}

function parse(text) {
  const s = String(text || '').replace(/```(?:json)?/gi, '');
  const o = JSON.parse(s.slice(s.indexOf('{'), s.lastIndexOf('}') + 1));
  return Object.fromEntries((Array.isArray(o.kararlar) ? o.kararlar : []).filter((k) => k && k.id).map((k) => [String(k.id), k.son_dakika === true]));
}

/**
 * @param {object[]} results ingestAllSources sonuçları (breakingArticles içerir)
 * @returns {Promise<{status: string, kept?: number, removed?: number}>}
 */
async function curateBreaking(db, results, { now = Date.now(), generate } = {}) {
  const items = (results || []).flatMap((r) => r.breakingArticles || []).filter((a) => a && a.id && a.data && a.data.title);
  const all = [...new Map(items.map((a) => [a.id, a])).values()];
  if (!all.length) return { status: 'aday yok' };
  // Faz 1: eski tarihli, talimat benzeri ya da tek kaynaklı iddia içeren haber Son Dakika sekmesinde kalmaz (yapay zekâsız).
  const g = require('./guard');
  let blocked = 0;
  for (const a of all) {
    if (!g.blockReason({ title: a.data.title, summary: a.data.summary, sources: 1 }, now)) continue;
    try { await db.doc(`articles/${a.id}`).update({ breaking_at: FieldValue.delete(), breaking_ai: false }); blocked += 1; } catch { /* silinmiş olabilir */ }
  }
  const unique = all.filter((a) => !g.blockReason({ title: a.data.title, summary: a.data.summary, sources: 1 }, now)).slice(0, MAX_PER_CALL);
  if (!unique.length) return { status: 'tamam', kept: 0, removed: blocked };
  const ai = (await db.doc('app_meta/ai').get()).data() || {};
  // Aralık 2026: Son Dakika sekmesi yalnız doğrulanmış olayları gösteriyor (full_feed kapalı) → yapay zekâ ayıklaması
  // varsayılan KAPALI (5 dk'lık turda kotayı en çok tüketen işti). Açmak: app_meta/ai.sondakika_ai = true
  if (ai.enabled === false || ai.sondakika_ai !== true) return { status: 'kapalı' };
  const gem = require('./gemini');
  const gen = generate || (async (p) => gem.generate(p, { config: { ...gem.AI_DEFAULTS, ...ai }, maxOutputTokens: 4096, timeoutMs: 45_000, json: true, db, role: 'sondakika', now }));
  const r = await gen(buildPrompt(unique));
  if (!r.text) return { status: `yedek (değişiklik yok): ${r.error}` };
  let decisions;
  try {
    decisions = parse(r.text);
  } catch (err) {
    return { status: `yedek (yanıt okunamadı): ${err.message}` };
  }
  let kept = 0;
  let removed = 0;
  for (const a of unique) {
    if (!(a.id in decisions)) continue;
    try {
      if (decisions[a.id]) {
        await db.doc(`articles/${a.id}`).update({ breaking_ai: true });
        kept += 1;
      } else {
        await db.doc(`articles/${a.id}`).update({ breaking_at: FieldValue.delete(), breaking_ai: false });
        removed += 1;
      }
    } catch {
      // haber silinmiş olabilir
    }
  }
  if (removed) await require('./editor').logDecision(db, { kanal: 'Son Dakika sekmesi', karar: `${removed} haber sekmeden çıkarıldı`, neden: 'son dakika niteliği yok', now });
  return { status: 'tamam', kept, removed: removed + blocked };
}

module.exports = { curateBreaking, buildPrompt, parse };
