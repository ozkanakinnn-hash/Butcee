'use strict';

/**
 * Büyüme (Aralık 2026): Pazar 20:00 "Haftanın 5 olayı" X dizisi. Son 7 günün doğrulanmış olaylarından en çok
 * kaynakta yer alan 5'i (her kategoriden en çok 2), yapay zekâ başlığı + tek cümle özetiyle. Son gönderi soruyla
 * biter (etkileşim) ve etiketler sondadır. Günlük dizi gibi Telegram onayına gelir; 15 dk içinde karar yoksa
 * otomatik paylaşılır (dizi-onay). Ayar: app_meta/social.x_haftalik=false → kapalı.
 */

const { aiFields } = require('./make');

const fmtDay = (ms) => new Intl.DateTimeFormat('tr-TR', { timeZone: 'Europe/Istanbul', day: 'numeric', month: 'long' }).format(new Date(ms));
const msOf = (v) => (v && typeof v.toMillis === 'function' ? v.toMillis() : Number(v) || 0);
const catOf = (a) => (a.category_id && typeof a.category_id === 'object' ? a.category_id.id || '' : String(a.category_id || '').split('/').pop());

/** Saf: makale listesinden haftanın olayları. */
function pickWeek(articles = [], now = Date.now(), n = 5) {
  const week = articles
    .filter((a) => a.verified === true && now - msOf(a.verified_at) <= 7 * 86_400_000)
    .map((a) => ({ ...a, ...aiFields(a), cat: catOf(a), k: Number((a.brief && a.brief.n) || a.source_count) || 0 }))
    .filter((a) => a.title && a.ozet1)
    .sort((x, y) => y.k - x.k);
  const out = [];
  const perCat = {};
  for (const a of week) {
    if (out.length >= n) break;
    if ((perCat[a.cat] || 0) >= 2) continue;
    if (out.some((o) => o.title === a.title)) continue;
    perCat[a.cat] = (perCat[a.cat] || 0) + 1;
    out.push(a);
  }
  return out;
}

const fit = (t, n) => (t.length <= n ? t : `${t.slice(0, n - 1).trimEnd()}…`);

/** Saf: dizi metinleri (her biri ≤ 280). */
function weekTweets(items = [], now = Date.now()) {
  if (items.length < 3) return [];
  const total = items.length + 2;
  const head = `1/${total} Haftanın ${items.length} olayı | ${fmtDay(now - 6 * 86_400_000)} – ${fmtDay(now)}\n\nBu hafta en çok kaynağın doğruladığı gelişmeler, kısa ve sade. Dizinin devamında.`;
  const body = items.map((a, i) => {
    const pre = `${i + 2}/${total} `;
    const src = a.k >= 2 ? `\n\n${a.k} bağımsız kaynakta doğrulandı.` : '';
    return `${pre}${fit(a.title, 120)}\n\n${fit(a.ozet1, 280 - pre.length - Math.min(a.title.length, 120) - src.length - 4)}${src}`;
  });
  const tags = ['#haftanınözeti', '#gündem'];
  const end = `${total}/${total} Sizce bu haftanın en önemli gelişmesi hangisiydi? Yorumlarda yazın.\n\n${tags.join(' ')}`;
  return [head, ...body, end].map((t) => t.slice(0, 280));
}

async function runWeekly(db, { token = '', fetchImpl = fetch, now = Date.now(), approve } = {}) {
  const config = (await db.doc('app_meta/social').get()).data() || {};
  if (config.x_haftalik === false) return { status: 'kapalı' };
  if (!token || !config.owner_chat_id) return { status: 'telegram yok' };
  const snap = await db.collection('articles').where('verified', '==', true).orderBy('verified_at', 'desc').limit(300).get();
  const items = pickWeek(snap.docs.map((d) => ({ id: d.id, ...d.data() })), now);
  const tweets = weekTweets(items, now);
  if (!tweets.length) return { status: 'yetersiz olay', count: items.length };
  // Kapak: olayın lisanslı fotoğrafı (Pixabay/Wikimedia) üstüne "Haftanın N olayı" + atıf; olmazsa ham fotoğraf
  const withPhoto = items.find((a) => a.visual && a.visual.url);
  let imageUrl = '';
  if (withPhoto) {
    const ai = require('./make').aiFields(withPhoto);
    imageUrl = (await require('./kart').cardUrl({ id: `haftalik-${now}`, title: `Haftanın ${items.length} olayı`, kategori: 'Gündem', kaynakSayisi: 0,
      photoUrl: ai.photoUrl || withPhoto.visual.url, credit: ai.credit, now, fetchImpl }).catch(() => '')) || withPhoto.visual.url;
  }
  const r = await (approve || require('./dizi-onay').requestThreadApproval)(db, {
    tweets, title: `Haftanın ${items.length} olayı`, token, chatId: config.owner_chat_id, fetchImpl, now, imageUrl,
  });
  return { status: r.status, count: tweets.length };
}

module.exports = { pickWeek, weekTweets, runWeekly };
