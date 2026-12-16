'use strict';

/**
 * Günlük X dizisi için Telegram onayı: taslak Telegram'a gelir, ardından "✅ X'te paylaş / ❌ Paylaşma" düğmeli mesaj.
 * Onayda dizinin tamamı (ilk gönderide görsel) Buffer'ın dizi (thread) özelliğiyle X'e gider.
 *  - Make yedeği KULLANILMAZ: Make yolu yalnız ilk gönderiyi atar, dizi yarım kalırdı. Buffer hata verirse paylaşım yapılmaz.
 *  - Süre: 3 saat (bayat konu paylaşılmasın). Kayıt: x_onay/{dizi-...} (kind: 'dizi'); haber onaylarıyla aynı koleksiyon,
 *    /onaylar listesinde ve süre dolumunda (onay.expireOld) birlikte görünür.
 *  - /dizi_son: son üretilen diziyi (notify_state/flood) yeniden onaya sunar (deneme / geç karar için).
 */

const DIZI_TTL_MS = 15 * 60_000; // onay penceresi: bu sürede karar verilmezse dizi OTOMATİK paylaşılır (flood_otomatik=false → düşer)
const DIZI_MAX_AGE_MS = 3 * 60 * 60_000; // otomatik paylaşım için üst yaş (bayat konu gitmesin)

const keyboard = (id) => ({ inline_keyboard: [[{ text: "✅ X'te paylaş", callback_data: `dizi_ok:${id}` }, { text: '❌ Paylaşma', callback_data: `dizi_no:${id}` }]] });

function promptText({ title, count, minutes = DIZI_TTL_MS / 60_000 }) {
  return [`🧵 Bu diziyi X'te paylaşayım mı? (${count} gönderi, ilk gönderide görsel)`, title ? `Konu: ${title}` : '', `${minutes} dk içinde karar vermezsen OTOMATİK paylaşılır; durdurmak için ❌ Paylaşma.`]
    .filter(Boolean).join('\n');
}

async function tg(fetchImpl, token, method, body) {
  const isForm = body instanceof FormData;
  const r = await fetchImpl(`https://api.telegram.org/bot${token}/${method}`, {
    method: 'POST', ...(isForm ? {} : { headers: { 'content-type': 'application/json' } }), body: isForm ? body : JSON.stringify(body), signal: AbortSignal.timeout(20_000),
  });
  const b = await r.json().catch(() => ({}));
  if (!r.ok || b.ok === false) throw new Error(`Telegram ${method}: ${b.description || r.status}`);
  return b;
}

/**
 * Diziyi onaya sunar: görseli Storage'a yükler, x_onay kaydını açar, düğmeli mesaj gönderir.
 * @param {{tweets: string[], png?: Buffer, imageUrl?: string, title?: string}} dizi
 */
async function requestThreadApproval(db, { tweets, png = null, imageUrl = '', title = '', token, chatId, fetchImpl = fetch, now = Date.now(), upload } = {}) {
  const texts = (tweets || []).map((t) => String(t || '').trim()).filter(Boolean);
  if (texts.length < 2) return { status: 'dizi yok' };
  if (!token || !chatId) return { status: 'telegram yok' };
  const id = `dizi-${now}`;
  let url = imageUrl;
  let imgErr = '';
  if (!url && png) {
    try { url = await (upload || require('./kart').uploadPng)(png, { id, now }); } catch (err) { imgErr = err.message; }
  }
  const payload = { metin: texts[0], dizi: texts, gorsel_kart: url || '', baslik: title || texts[0].slice(0, 120), kategori: 'dizi', haber_id: id };
  const ref = db.collection('x_onay').doc(id);
  await ref.set({ kind: 'dizi', status: 'bekliyor', reason: 'günlük dizi', payload, at: now, expires_at: now + DIZI_TTL_MS, title: payload.baslik, ...(imgErr ? { gorsel_hata: imgErr.slice(0, 200) } : {}) });
  const text = promptText({ title, count: texts.length }) + (url ? '' : '\n(Görsel yüklenemedi; dizi görselsiz gider.)');
  const b = await tg(fetchImpl, token, 'sendMessage', { chat_id: chatId, text, reply_markup: keyboard(id), disable_web_page_preview: true });
  await ref.set({ tg_message_id: b.result && b.result.message_id }, { merge: true });
  return { status: 'onaya gönderildi', id, imageUrl: url };
}

/** Onaylanan diziyi X'e gönderir (yalnız Buffer). Hata fırlatır. */
async function publishThread(db, d, { fetchImpl = fetch, now = Date.now(), post } = {}) {
  const config = (await db.doc('app_meta/social').get()).data() || {};
  const xg = require('./x-gonder');
  const r = await (post || xg.bufferPost)(d.payload, { channelId: config.buffer_channel_id || xg.DEFAULT_CHANNEL, fetchImpl });
  const { Timestamp } = require('firebase-admin/firestore');
  await db.collection('social_log').add({
    at: Timestamp.fromMillis(now), haber_id: d.payload.haber_id, baslik: d.payload.baslik, kategori: 'dizi', tur: 'dizi',
    gonderi: (d.payload.dizi || []).length, make: false, dry_run: false, onay: true, via: 'buffer', buffer_id: r.id || '',
  });
  return r;
}

/** /dizi_son: son dizi taslağını (notify_state/flood) yeniden onaya sunar. Görsel kayıtlıysa aynısı, yoksa konuya özgü çizim. */
async function resendLast(db, { token, chatId, fetchImpl = fetch, now = Date.now() } = {}) {
  const st = (await db.doc('notify_state/flood').get()).data() || {};
  const tweets = Array.isArray(st.preview) ? st.preview : [];
  if (tweets.length < 2) return 'Kayıtlı dizi taslağı yok. Önce /flood ile bir dizi hazırlatın.';
  let png = null;
  if (!st.gorsel_url) {
    const { topicIcon, renderScene } = require('./kart');
    const topic = { title: st.konu || tweets[0], sum: tweets.slice(1, 3).join(' ') };
    png = renderScene({ icon: topicIcon(topic), seed: st.konu_id || st.konu || tweets[0], acil: false });
  }
  const r = await requestThreadApproval(db, { tweets, png, imageUrl: st.gorsel_url || '', title: st.konu || '', token, chatId, fetchImpl, now });
  return r.status === 'onaya gönderildi' ? '' : `Dizi onaya sunulamadı: ${r.status}`;
}

module.exports = { DIZI_TTL_MS, DIZI_MAX_AGE_MS, keyboard, promptText, requestThreadApproval, publishThread, resendLast };
