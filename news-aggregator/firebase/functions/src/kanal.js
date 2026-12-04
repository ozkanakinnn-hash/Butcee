'use strict';

/**
 * Telegram KANAL paylaşımını aç/kapat (social.js yalnızca `channel` doluysa kanala gönderir).
 * Kapatırken kanal adresi `channel_kapali` alanına saklanır, açarken geri taşınır → adres kaybolmaz, X/Make etkilenmez,
 * deploy gerektirmez (eski kod da `channel` boşsa kanala göndermez). Sahibin özel sohbeti (rapor, panel, dizi) etkilenmez.
 */
async function setChannel(db, open) {
  const ref = db.doc('app_meta/social');
  const c = (await ref.get()).data() || {};
  if (!open) {
    if (!c.channel) return { changed: false, text: c.channel_kapali ? `Telegram kanalı zaten kapalı (${c.channel_kapali}).` : 'Kanal ayarı zaten boş.' };
    await ref.set({ channel: '', channel_kapali: c.channel }, { merge: true });
    return { changed: true, text: `⏸ Telegram kanalına haber gönderimi KAPATILDI (${c.channel}). X ve özel sohbet etkilenmez. Açmak: /kanal_ac` };
  }
  if (c.channel) return { changed: false, text: `Telegram kanalı zaten açık (${c.channel}).` };
  if (!c.channel_kapali) return { changed: false, text: 'Saklanmış kanal adresi yok; açılamadı.' };
  await ref.set({ channel: c.channel_kapali, channel_kapali: '' }, { merge: true });
  return { changed: true, text: `▶️ Telegram kanalına haber gönderimi AÇILDI (${c.channel_kapali}).` };
}

module.exports = { setChannel };
