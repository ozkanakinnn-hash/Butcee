'use strict';

/**
 * Bülten güvencesi: sabah 08:30 ve akşam 19:00 gündeminin MUTLAKA yazılması.
 *
 * Normalde bülten haber çekiminin (fetchRssFeeds, 20 dk) sonunda planNotifications ile oluşur. Çekim gecikir, hata
 * verir ya da o anda hikâye listesi yetersiz kalırsa `briefings/latest` bir önceki dilimde kalıyor ve uygulama dünkü
 * bülteni gösteriyordu. Bu iş, bülten saatlerinde 10 dakikada bir çalışır (index.js → briefingTick):
 *
 *  1. Şu anki dilimin belgesi (`briefings/{gün}-{am|pm}`) zaten varsa hiçbir şey yapmaz.
 *  2. Yoksa `notify_state/news.stories`'ten üretir; yetmezse son 14 saatin haberlerinden (articles) hikâye kurar.
 *  3. Bülten saatindeyse ve bildirim henüz gitmediyse bildirimi gönderir. `notify_state/news.bulletin.last` alanı
 *     işlemle (transaction) "sahiplenilir" → haber çekimiyle aynı anda çalışsa da bildirim iki kez gitmez.
 */

const { Timestamp } = require('firebase-admin/firestore');
const { logger } = require('firebase-functions');
const { mergeStories } = require('./importance');
const {
  bulletinSlot, pickBriefingStories, buildBriefing, buildBulletinMessage, writeExtras, withAiSummary, toWire, BULLETIN_ITEMS,
} = require('./notify');

const ARTICLE_LOOKBACK_MS = 14 * 3_600_000;
const ARTICLE_LIMIT = 400;

/** Son 14 saatin haberlerinden hikâye listesi (notify_state boş/yetersizse). */
async function storiesFromArticles(db, now) {
  const snap = await db
    .collection('articles')
    .where('published_at', '>=', Timestamp.fromMillis(now - ARTICLE_LOOKBACK_MS))
    .orderBy('published_at', 'desc')
    .limit(ARTICLE_LIMIT)
    .get();
  const articles = snap.docs.map((d) => ({ id: d.id, data: d.data() }));
  return mergeStories([], articles, { now }).stories;
}

/**
 * Şu anki dilimin bültenini garanti eder.
 * @returns {Promise<{status: string, id: string, source?: string, sent?: number}>}
 */
async function ensureBriefing(db, { messaging, now = Date.now(), fromArticles = storiesFromArticles, summarize } = {}) {
  const { slot, slotDay, key, id, inWindow } = bulletinSlot(now);
  const stateRef = db.doc('notify_state/news');

  const existing = await db.doc(`briefings/${id}`).get();
  let picks = null;
  let aiSummary = existing.exists ? existing.data().ai_summary || '' : '';
  if (!existing.exists) {
    const state = (await stateRef.get()).data() || {};
    let { picks: p, fresh } = pickBriefingStories(state.stories || [], now);
    let source = 'hikâyeler';
    if (p.length < 2) {
      ({ picks: p, fresh } = pickBriefingStories(await fromArticles(db, now), now));
      source = 'haberler';
    }
    if (p.length < 2) {
      logger.warn('Bülten üretilemedi: yeterli haber yok', { id });
      return { status: 'haber yok', id };
    }
    const briefing = buildBriefing(slot, slotDay, p, now, fresh);
    aiSummary = await writeExtras(db, briefing, [], { notified: inWindow, summarize });
    picks = p;
    logger.info('Bülten yedek işle oluşturuldu', { id, source, items: p.length });
    if (!inWindow || slot.notify === false) return { status: 'oluşturuldu', id, source };
  } else if (!inWindow || slot.notify === false) {
    return { status: 'güncel', id };
  } else {
    // Belge var; bildirim gitti mi? (gittiyse iş yok)
    const bul = ((await stateRef.get()).data() || {}).bulletin || {};
    if (bul.last === key) return { status: 'güncel', id };
    picks = (existing.data().items || []).map((i) => ({
      id: i.id, title: i.title, url: i.url, source: i.source, image: i.image, cat: i.category_id,
    }));
    if (picks.length < 2) return { status: 'güncel', id };
  }

  // Bildirim: bülten saatinde, henüz gitmediyse (işlemle sahiplen)
  const claimed = await db.runTransaction(async (tx) => {
    const snap = await tx.get(stateRef);
    const bul = ((snap.data() || {}).bulletin) || {};
    if (bul.last === key) return false;
    tx.set(stateRef, { bulletin: { ...bul, last: key, last_ms: now, briefing_key: key } }, { merge: true });
    return true;
  });
  if (!claimed || !messaging) return { status: 'oluşturuldu', id };

  const gh = require('./gonderilen');
  // Özeti içi boş/yazılmamış haber manşet olmaz (hepsi öyleyse sıra değişmez); bkz. src/bildirim-metni.js
  const bm = require('./bildirim-metni');
  const okunan = new Map();
  const ilk = picks.slice(0, BULLETIN_ITEMS);
  const bos = new Set((await bm.bosHaberler(db, ilk.map((x) => ({ data: { article_id: x.id, title: x.title } })), { cache: okunan })).map((x) => x.id));
  const manset = require('./notify').mansetSec([...ilk].sort((a, b) => Number(bos.has(a.id)) - Number(bos.has(b.id))), await gh.oku(db, now), now);
  const msg = withAiSummary(buildBulletinMessage(slot, manset, now, id), aiSummary);
  // Bildirim gitti → Make'e de iletilsin (social.js briefings/latest.notified'a bakar)
  await db.doc(`briefings/${id}`).set({ notified: true }, { merge: true });
  const latest = await db.doc('briefings/latest').get();
  if (latest.exists && latest.data().id === id) await db.doc('briefings/latest').set({ notified: true }, { merge: true });
  try {
    const [ham] = await require('./notify').polishWithAi(db, [msg]);
    const polished = bm.bicimle(ham, await bm.haberOku(db, msg.data.article_id, okunan));
    // Ortak hafıza: haber turu aynı bülteni şu anda gönderiyorsa ikinci kez gitmez
    const k = gh.kayit(polished, { now, tur: 'bulten', ham: msg.data.title, anahtar: `bulten:${key}` });
    const [neden] = await gh.sahiplen(db, [k], now);
    if (neden) return { status: 'güncel', id };
    let res;
    try { res = await messaging.sendEach([toWire(polished)]); } catch (err) { await gh.birak(db, [k]).catch(() => {}); throw err; }
    await require('./notification-log').logSentMessages(db, [polished], res.responses, { now });
    logger.info('Bülten bildirimi yedek işle gönderildi', { id, sent: res.successCount });
    return { status: 'gönderildi', id, sent: res.successCount };
  } catch (err) {
    logger.error('Bülten bildirimi gönderilemedi', { id, error: err.message });
    return { status: 'bildirim hatası', id };
  }
}

module.exports = { ensureBriefing, storiesFromArticles };
