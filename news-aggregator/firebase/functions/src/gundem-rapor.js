'use strict';

/**
 * Aşama 6 — Günlük gündem raporu (sahibin Telegram'ına, her gün 19:00 TSİ sonrası ilk turda). Kural tabanlı; Gemini
 * kotası harcamaz. Gerçek veri yoksa "veri yok" yazar, tahmin üretmez.
 *  1) Günün en önemli 10 gelişmesi (önem / doğruluk puanı)
 *  2) En hızlı yükselenler (son 60 dk'da katılan yayıncı)
 *  3) Takip edilecekler (yeni gelişmesi olan / sürmekte olan hikâyeler)
 *  4) Kaynaklar arasında rakam çelişkisi olanlar
 *  5) X için öneri: yüksek önem + doğruluk ≥ 60, bugün X'te paylaşılmamış 3 haber (elle ya da /x ile)
 * Ayar: app_meta/social.gundem_rapor_enabled=false kapatır; gundem_rapor_saat (vars. 19); panel /gundem_rapor (hemen).
 * Ayrıca uygulama için `app_config/gundem` belgesine editör seçimi (ilk 10) yazılır (Aşama 8).
 */

const { Timestamp } = require('firebase-admin/firestore');

const TZ = 3 * 3_600_000;
const dayStr = (ms) => new Date(ms + TZ).toISOString().slice(0, 10);
const hourOf = (ms) => new Date(ms + TZ).getUTCHours();
const san = (t, n = 90) => require('./guard').sanitize(t, n);

/** Rapor verisi (saf fonksiyon). */
function build(stories, { now = Date.now(), postedTitles = [] } = {}) {
  const p = require('./puan');
  const tr = require('./trust');
  const fresh = stories.filter((s) => now - (s.last_ms || 0) <= 24 * 3_600_000 && !require('./guard').blockReason(s, now));
  const top = p.enOnemliler(fresh, { now, n: 10, maxAgeMs: 24 * 3_600_000 });
  const rising = fresh.map((s) => ({ s, v: tr.velocity(s, now) })).filter((x) => x.v >= 2).sort((a, b) => b.v - a.v).slice(0, 3);
  const follow = fresh.filter((s) => (s.pending_dev || []).length || ((s.dev || []).length && now - (s.last_ms || 0) < 3 * 3_600_000))
    .sort((a, b) => (b.last_ms || 0) - (a.last_ms || 0)).slice(0, 3);
  const conflicts = fresh.filter((s) => Object.keys(tr.conflicts(s.nums)).length).slice(0, 3);
  const posted = new Set(postedTitles.map((t) => require('./quiet-hours').fold(t)));
  const xOneri = top.filter(({ s, d }) => d.puan >= 60 && !posted.has(require('./quiet-hours').fold(s.title))).slice(0, 3);
  return { top, rising, follow, conflicts, xOneri, toplam: fresh.length };
}

function text(r, now) {
  const when = new Intl.DateTimeFormat('tr-TR', { timeZone: 'Europe/Istanbul', dateStyle: 'long' }).format(new Date(now));
  const L = [`🗞 Günlük gündem raporu — ${when}`, `(son 24 saat, ${r.toplam} hikâye)`, ''];
  L.push('1) Günün en önemli gelişmeleri [önem / doğruluk]');
  if (!r.top.length) L.push('veri yok');
  r.top.forEach(({ s, o, d }, i) => L.push(`${i + 1}. [${o.puan}/${d.puan}] ${san(s.title)} — ${(s.srcs || []).length} kaynak`));
  L.push('', '2) En hızlı yükselenler (son 60 dk)');
  if (!r.rising.length) L.push('veri yok');
  r.rising.forEach(({ s, v }) => L.push(`• ${san(s.title)} — +${v} yayıncı`));
  L.push('', '3) Takip edilmesi gerekenler');
  if (!r.follow.length) L.push('veri yok');
  r.follow.forEach((s) => L.push(`• ${san(s.title)}${(s.pending_dev || []).length ? ` (yeni: ${s.pending_dev.join(', ')})` : ''}`));
  L.push('', '4) Kaynaklar arasında çelişki');
  if (!r.conflicts.length) L.push('yok');
  r.conflicts.forEach((s) => L.push(`• ${san(s.title)} — ${JSON.stringify(require('./trust').conflicts(s.nums))}`));
  L.push('', '5) X için önerilen (bugün paylaşılmamış, doğruluk ≥ 60)');
  if (!r.xOneri.length) L.push('öneri yok');
  r.xOneri.forEach(({ s }) => L.push(`• ${san(s.title)}\n  ${s.url || ''}`));
  return L.join('\n').slice(0, 3900);
}

/** Uygulama için editör seçimi (Aşama 8): ilk 10, puanlarıyla. */
async function writeAppPicks(db, r, now) {
  // app_config uygulamaya açık (yalnız okuma); app_meta kapalıdır
  await db.doc('app_config/gundem').set({
    updated_ms: now,
    items: r.top.map(({ s, o, d }) => ({ id: s.id, title: s.title, url: s.url || '', source: s.source || '', sources: (s.srcs || []).length, category_id: s.cat || '', onem: o.puan, dogruluk: d.puan })),
  });
}

async function runGundemRapor(db, { now = Date.now(), token = '', fetchImpl = fetch } = {}) {
  const cfgRef = db.doc('app_meta/social');
  const config = (await cfgRef.get()).data() || {};
  const st = (await db.doc('notify_state/news').get()).data() || {};
  const stories = st.stories || [];
  // Uygulama seçimi her turda güncellenir (ucuz, okuma yok)
  let r = null;
  try { r = build(stories, { now }); await writeAppPicks(db, r, now); } catch { /* uygulama seçimi yazılamazsa rapor yine denenir */ }

  const stateRef = db.doc('notify_state/gundem_rapor');
  const state = (await stateRef.get()).data() || {};
  const force = config.gundem_rapor_simdi === true;
  const due = force || (config.gundem_rapor_enabled !== false && hourOf(now) >= (Number(config.gundem_rapor_saat) || 19) && state.last_day !== dayStr(now));
  if (!due) return { status: 'bekle' };
  if (!token || !config.owner_chat_id) return { status: 'telegram yok' };
  let posted = [];
  try {
    const snap = await db.collection('social_log').where('at', '>=', Timestamp.fromMillis(now - 24 * 3_600_000)).limit(300).get();
    posted = snap.docs.map((d) => d.data()).filter((x) => x.make && !x.dry_run && !x.errors).map((x) => x.title || '');
  } catch { /* yok say */ }
  r = build(stories, { now, postedTitles: posted });
  await require('./social').telegramSend(fetchImpl, token, config.owner_chat_id, text(r, now), { html: false });
  if (force) await cfgRef.set({ gundem_rapor_simdi: false }, { merge: true });
  else await stateRef.set({ last_day: dayStr(now), last_at: now }, { merge: true });
  return { status: 'gönderildi' };
}

module.exports = { build, text, runGundemRapor, writeAppPicks };
