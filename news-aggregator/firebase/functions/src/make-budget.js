'use strict';

/**
 * Make (make.com) aylık işlem bütçesi takibi. Make Free: ayda 1.000 işlem, her ayın `make_reset_day` gününde
 * (vars. 18) sıfırlanır. Mevcut senaryoda her X gönderisi 3 işlem (webhook + Google Tablolar + Buffer).
 *
 * Sunucu Make API'sine erişmez; gönderdiği her başarılı kaydı sayar (`notify_state/make_budget`).
 * Gerçek kullanımla eşitlemek için: app_meta/social.make_ops_sync = <Make'teki kullanılan işlem> (bir kez okunur, silinir).
 *
 * Günlük hak: (kalan işlem − kalan akışlar için ayrılan işlem) / işlem başına gönderi / kalan gün.
 * Akışlar (hafta içi 4, hafta sonu 1 gönderi) önce ayrılır; son dakika/gündem kalanı kullanır.
 */

const { FieldValue } = require('firebase-admin/firestore');

const TZ_OFFSET_MS = 3 * 3_600_000;
const DOC = 'notify_state/make_budget';

const istDate = (ms) => {
  const d = new Date(ms + TZ_OFFSET_MS);
  return { y: d.getUTCFullYear(), m: d.getUTCMonth(), d: d.getUTCDate() };
};

/** İçinde bulunulan dönemin başlangıcı ve bir sonraki sıfırlama günü (İstanbul tarihi, saf fonksiyon). */
function period(now, resetDay = 18) {
  const t = istDate(now);
  const startM = t.d >= resetDay ? t.m : t.m - 1;
  const start = new Date(Date.UTC(t.y, startM, resetDay));
  const next = new Date(Date.UTC(t.y, startM + 1, resetDay));
  const today = Date.UTC(t.y, t.m, t.d);
  return {
    key: start.toISOString().slice(0, 10),
    resetDate: next.toISOString().slice(0, 10),
    daysLeft: Math.max(1, Math.round((next.getTime() - today) / 86_400_000)),
    today,
  };
}

/** Sıfırlamaya kadar akışlara ayrılacak gönderi sayısı (bugün dahil; hafta içi 4, hafta sonu 1). */
function akisPostsLeft(now, resetDay = 18, akisOn = true, analizOn = false) {
  if (!akisOn) return 0;
  const p = period(now, resetDay);
  let n = 0;
  for (let i = 0; i < p.daysLeft; i += 1) {
    const dow = new Date(p.today + i * 86_400_000).getUTCDay();
    n += dow === 0 || dow === 6 ? 1 : 4 + (analizOn ? 1 : 0); // hafta içi 4 akış (+ Gündem Analizi)
  }
  return n;
}

/** Bütçe özeti (saf fonksiyon). */
function budgetSummary({ used = 0, now, config = {} }) {
  const limit = Number(config.make_ops_limit) || 1000;
  const perPost = Number(config.make_ops_per_post) || 3;
  const resetDay = Number(config.make_reset_day) || 18;
  const p = period(now, resetDay);
  const remaining = Math.max(0, limit - used);
  const akisReserve = akisPostsLeft(now, resetDay, config.send_akis === true, config.send_analiz !== false) * perPost;
  const forNews = Math.max(0, remaining - akisReserve);
  const dailyPosts = Math.floor(forNews / perPost / p.daysLeft);
  return { limit, used, remaining, perPost, resetDate: p.resetDate, daysLeft: p.daysLeft, akisReserve, dailyPosts, periodKey: p.key };
}

/** Firestore'dan okur; dönem değiştiyse sıfırlar, make_ops_sync varsa eşitler. */
async function loadBudget(db, config, now = Date.now()) {
  const p = period(now, Number(config.make_reset_day) || 18);
  const ref = db.doc(DOC);
  const cur = (await ref.get()).data() || {};
  let used = cur.period === p.key ? Number(cur.used) || 0 : 0;
  if (Number.isFinite(Number(config.make_ops_sync)) && config.make_ops_sync !== undefined && config.make_ops_sync !== null) {
    used = Number(config.make_ops_sync);
    await db.doc('app_meta/social').set({ make_ops_sync: FieldValue.delete() }, { merge: true });
  }
  if (cur.period !== p.key || used !== cur.used) await ref.set({ period: p.key, used }, { merge: true });
  return budgetSummary({ used, now, config });
}

/** Başarılı gönderiden sonra işlem sayacını artırır. */
async function addOps(db, config, now = Date.now(), posts = 1) {
  const perPost = Number(config.make_ops_per_post) || 3;
  const p = period(now, Number(config.make_reset_day) || 18);
  const ref = db.doc(DOC);
  const cur = (await ref.get()).data() || {};
  // Tek yazar (20 dk'lık tur sırayla çalışır) olduğu için oku-yaz yeterli.
  const base = cur.period === p.key ? Number(cur.used) || 0 : 0;
  await ref.set({ period: p.key, used: base + posts * perPost }, { merge: true });
}

module.exports = { period, akisPostsLeft, budgetSummary, loadBudget, addOps };
