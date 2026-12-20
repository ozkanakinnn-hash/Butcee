'use strict';

/**
 * Günlük yorum listesi (sahibin Telegram'ına): son 48 saatte yorum alan X gönderileri, en çok yorum alan önce,
 * bağlantılarıyla. Amaç: sahibin günde ~10 dk yorumlara yanıt vermesi (etkileşim erişimi artırır).
 * Her gün x_yorum_saat (vars. 21) TSİ sonrası ilk turda bir kez. Kapatmak: x_yorum_listesi=false.
 * Buffer metrikleri günde bir güncellenir; yanıtlanıp yanıtlanmadığı bilinmez (yalnız yorum sayısı).
 */

const dayKey = (ms) => new Intl.DateTimeFormat('en-CA', { timeZone: 'Europe/Istanbul', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date(ms));
const hourOf = (ms) => Number(new Intl.DateTimeFormat('en-GB', { timeZone: 'Europe/Istanbul', hour: '2-digit', hourCycle: 'h23' }).format(new Date(ms)));

/** Saf fonksiyon: gönderiler → Telegram metni (yorum yoksa ''). */
function yorumText(posts, { metric }) {
  const rows = posts
    .map((p) => ({ n: metric(p, 'comments'), g: metric(p, 'impressions'), t: String(p.text || '').split('\n')[0].slice(0, 80), link: p.externalLink || '' }))
    .filter((r) => r.n > 0)
    .sort((a, b) => b.n - a.n || b.g - a.g)
    .slice(0, 10);
  if (!rows.length) return '';
  const lines = ['💬 Yorum alan X gönderileri (son 48 saat)', 'Yanıt vermek erişimi artırır; günde ~10 dk yeterli.', ''];
  for (const r of rows) lines.push(`• ${r.n} yorum · ${r.g} gösterim — ${r.t}${r.link ? `\n  ${r.link}` : ''}`);
  return lines.join('\n').slice(0, 3900);
}

async function runYorum(db, { now = Date.now(), token = '', bufferKey = '', fetchImpl = fetch } = {}) {
  const config = (await db.doc('app_meta/social').get()).data() || {};
  if (config.x_yorum_listesi === false) return { status: 'kapalı' };
  const ref = db.doc('notify_state/x_yorum');
  const st = (await ref.get()).data() || {};
  const today = dayKey(now);
  if (st.last_day === today || hourOf(now) < (Number(config.x_yorum_saat) || 21)) return { status: 'bekle' };
  if (!bufferKey || !token || !config.owner_chat_id) return { status: 'anahtar yok' };
  const perf = require('./performans');
  let posts = [];
  try {
    ({ posts } = await perf.fetchPosts({ key: bufferKey, orgId: config.buffer_org_id || '', start: now - 48 * 3_600_000, end: now, fetchImpl, maxPages: 3 }));
  } catch (err) {
    return { status: `hata: ${err.message}` }; // bir sonraki turda yeniden
  }
  const text = yorumText(posts, perf);
  if (text) await require('./social').telegramSend(fetchImpl, token, config.owner_chat_id, text, { html: false });
  await ref.set({ last_day: today, last_count: text ? text.split('\n• ').length - 1 : 0 }, { merge: true });
  return { status: text ? 'gönderildi' : 'yorum yok' };
}

module.exports = { yorumText, runYorum };
