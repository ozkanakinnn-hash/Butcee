'use strict';

/**
 * Aşama 2 — iki AYRI puan (0–100). Yeni yapay zekâ çağrısı yok; mevcut kurallardan hesaplanır.
 *
 * ÖNEM (önceliklendirme): scoring.js seviyesi + kaynak sayısı + gündem hızı + kaynak güveni.
 *   90–100 kritik / son dakika · 75–89 çok önemli · 50–74 normal gündem · 25–49 düşük · 0–24 yayınlanmaz
 * DOĞRULUK (güven): kaynak güveni, BAĞIMSIZ güvenilir yayıncı sayısı, çelişki, yayın güvenliği (guard).
 *   "Çok sitede çıktı = doğru" sayılmaz: yalnız güveni ≥2 olan yayıncılar, MEDYA GRUBU başına bir kez sayılır
 *   (Hürriyet + CNN Türk = 1 teyit), katkı 36 ile sınırlı. Ajans/kamu kaynağı +30; iki ayrı ajans/kamu grubu +6.
 *   %80 için ajans/kamu teyidi gerekir (ör. AA + TRT + bir ulusal yayın; ya da AA + 3 bağımsız ulusal yayın).
 * Önem doğruluğu, doğruluk önemi etkilemez.
 */

const { scoreStory, LEVEL } = require('./scoring');
const trust = require('./trust');

const clamp = (x, lo, hi) => Math.max(lo, Math.min(hi, Math.round(x)));

/** Önem puanı ve bandı. `score` verilmezse scoring.scoreStory ile hesaplanır. */
function onemPuani(story, { now = Date.now(), score = null } = {}) {
  const sc = score || scoreStory(story, { now });
  const n = Array.isArray(story.srcs) ? story.srcs.length : 0;
  const v = trust.velocity(story, now);
  const t = trust.storyTrust(story).max;
  const extra = Math.min(6, Math.max(0, n - 1) * 1.5) + Math.min(5, v * 1.5) + (t >= 3 ? 2 : 0) + (story.br ? 1 : 0);
  let p;
  if (sc.level === LEVEL.CRITICAL) p = clamp(90 + extra * 0.7, 90, 100);
  else if (sc.level === LEVEL.IMPORTANT) p = clamp(75 + extra, 75, 89);
  else if (sc.level === LEVEL.NORMAL) p = n >= 2 || story.br ? clamp(50 + extra * 1.8, 50, 74) : clamp(30 + extra * 1.5, 25, 49);
  else p = clamp(10 + extra, 0, 24);
  return { puan: p, bant: onemBandi(p), neden: sc.reason || '' };
}

function onemBandi(p) {
  if (p >= 90) return 'kritik';
  if (p >= 75) return 'çok önemli';
  if (p >= 50) return 'normal';
  if (p >= 25) return 'düşük';
  return 'yayınlanmaz';
}

/** Doğruluk / güven puanı ve gerekçeleri. */
function dogrulukPuani(story, { now = Date.now() } = {}) {
  const srcs = Array.isArray(story.srcs) ? story.srcs : [];
  const notlar = [];
  const cat = story.cat || '';
  const t = trust.storyTrust(story).max;
  let p = 20 + (t >= 3 ? 30 : t === 2 ? 20 : t === 1 ? 5 : 0);
  const uniq = [...new Set(srcs)];
  // Bağımsız teyit: güvenilir (≥2) yayınların MEDYA GRUPLARI (aynı grubun yayınları tek sayılır)
  const gruplar = new Set(uniq.filter((s) => trust.trustOf(s, cat) >= 2).map(trust.groupOf));
  if (gruplar.size >= 2) { p += Math.min(36, (gruplar.size - 1) * 12); notlar.push(`${gruplar.size} bağımsız güvenilir yayıncı`); }
  else notlar.push(srcs.length <= 1 ? 'tek kaynak' : 'bağımsız güvenilir teyit yok');
  const ajanslar = new Set(uniq.filter((s) => trust.trustOf(s, cat) >= 3).map(trust.groupOf));
  if (ajanslar.size >= 2) { p += 6; notlar.push('iki ajans/kamu kaynağı'); }
  else if (t >= 3) notlar.push('ajans/kamu kaynağı');
  if (Object.keys(trust.conflicts(story.nums)).length) { p -= 20; notlar.push('rakam çelişkisi'); }
  const block = require('./guard').blockReason(story, now);
  if (block) { p -= 25; notlar.push(block); }
  if (srcs.length === 1 && t <= 1) p = Math.min(p, 30);
  p = clamp(p, 0, 100);
  return { puan: p, notlar, gruplar: gruplar.size, ajanslar: ajanslar.size };
}

/** Hikâyeye iki puanı yazar (yerinde). */
function puanla(story, opts = {}) {
  const o = onemPuani(story, opts);
  const d = dogrulukPuani(story, opts);
  story.onem = o.puan;
  story.dogruluk = d.puan;
  return { onem: o, dogruluk: d };
}

/** En önemli N hikâye (önem, sonra doğruluk). Eski (12 saatten eski son gelişme) hikâyeler hariç. */
function enOnemliler(stories, { now = Date.now(), n = 10, maxAgeMs = 12 * 3_600_000 } = {}) {
  return stories
    .filter((s) => now - (s.last_ms || s.first_ms || 0) <= maxAgeMs)
    .map((s) => ({ s, o: onemPuani(s, { now }), d: dogrulukPuani(s, { now }) }))
    .filter((x) => x.o.puan >= 25)
    .sort((a, b) => b.o.puan - a.o.puan || b.d.puan - a.d.puan || (b.s.last_ms || 0) - (a.s.last_ms || 0))
    .slice(0, n);
}

module.exports = { onemPuani, onemBandi, dogrulukPuani, puanla, enOnemliler };
