'use strict';

/**
 * Aşama 4 — Seviye 2 (hassas) X adayları için Telegram onayı.
 * Seviye 2: siyaset, büyük ekonomi kararı, kamu güvenliği (saldırı/patlama/terör), çelişkili rakam, doğruluk puanı < 50.
 * Bu adaylar Make'e doğrudan gitmez; sahibin Telegram sohbetine taslak gelir (metin, kart, kaynaklar, puanlar) ve
 * ✅ Onayla / ❌ Reddet düğmeleri. 60 dk içinde cevap yoksa düşer (haber bayatlamasın).
 * Idempotency: `x_onay/{haber_id}` durumu transaction ile değişir (bekliyor → onaylandı → gönderildi | reddedildi |
 * süresi doldu); aynı düğmeye iki kez basılsa da tek gönderi.
 * Ayar: app_meta/social.onay_seviyesi = "seviye2" (varsayılan) | "kapali" | "tumu".
 */

const { Timestamp } = require('firebase-admin/firestore');
const { fold } = require('./quiet-hours');

const TTL_MS = 60 * 60_000;
const RULES = [
  ['siyaset', /cumhurbaskan|\bmeclis|\btbmm|\bbakan\b|bakani\b|\bchp\b|\bakp\b|ak parti|\bmhp\b|dem parti|iyi parti|\bsecim|\bysk\b|anayasa|milletvekil|kabine|muhalefet|iktidar|genel baskan/],
  ['büyük ekonomi kararı', /faiz karar|politika faizi|asgari ucret|memur zam|emekli zam|zam orani|vergi (paketi|duzenleme|artis)|\btcmb\b|merkez bankasi|enflasyon (orani|rakam|verisi)|akaryakit zam/],
  ['kamu güvenliği', /saldiri|patlama|teror|bomba|rehine|silahli|catisma|tahliye/],
];

/** Hikâye Seviye 2 mi? Gerekçe metni ya da '' (saf fonksiyon). */
function seviye2(story, { now = Date.now() } = {}) {
  const t = fold(`${story.title || ''} ${story.sum || ''}`);
  const out = [];
  for (const [ad, re] of RULES) if (re.test(t)) out.push(ad);
  if (Object.keys(require('./trust').conflicts(story.nums)).length) out.push('rakam çelişkisi');
  const d = require('./puan').dogrulukPuani(story, { now }).puan;
  if (d < 50) out.push(`doğruluk ${d}`);
  return out.join(', ');
}

/** Otomatiğe alınabilecek gerekçeler (Aşama 9). Doğruluk < 50 hiçbir zaman muaf tutulamaz. */
const MUAF_ADAY = ['siyaset', 'büyük ekonomi kararı', 'kamu güvenliği', 'rakam çelişkisi'];

function needsApproval(story, config = {}, opts = {}) {
  const mode = config.onay_seviyesi || 'seviye2';
  if (mode === 'kapali') return '';
  const muaf = new Set((Array.isArray(config.onay_muaf) ? config.onay_muaf : []).filter((x) => MUAF_ADAY.includes(x)));
  const reasons = seviye2(story, opts).split(', ').filter(Boolean).filter((r) => !muaf.has(r));
  if (mode === 'tumu') return reasons.join(', ') || 'tüm paylaşımlar onaylı';
  return reasons.join(', ');
}

/** Son 14 günün onay geçmişinden otomatiğe alma önerileri (saf: kayıt listesi verilir). */
function otomatikOnerileri(records = [], muaf = []) {
  const by = {};
  for (const r of records) {
    for (const k of String(r.reason || '').split(', ')) {
      if (!MUAF_ADAY.includes(k) || muaf.includes(k)) continue;
      by[k] = by[k] || { ok: 0, ret: 0 };
      if (r.status === 'gönderildi') by[k].ok += 1;
      else if (r.status === 'reddedildi') by[k].ret += 1;
    }
  }
  return Object.entries(by).filter(([, v]) => v.ok + v.ret >= 5 && v.ret === 0 && v.ok / (v.ok + v.ret) >= 0.9)
    .map(([k, v]) => ({ neden: k, onay: v.ok }));
}

async function otomatikKomut(db, arg, { iptal = false } = {}) {
  const a = String(arg || '').trim();
  if (!MUAF_ADAY.includes(a)) return `Geçerli seçenekler: ${MUAF_ADAY.join(', ')}. Örnek: /otomatik büyük ekonomi kararı`;
  const ref = db.doc('app_meta/social');
  const cur = ((await ref.get()).data() || {}).onay_muaf || [];
  const next = iptal ? cur.filter((x) => x !== a) : [...new Set([...cur, a])];
  await ref.set({ onay_muaf: next }, { merge: true });
  return iptal ? `🔒 "${a}" yeniden onaya bağlandı.` : `🤖 "${a}" haberleri artık onaysız (editör kurallarıyla) gidecek. Geri almak: /otomatik_iptal ${a}`;
}

const keyboard = (id) => ({ inline_keyboard: [[{ text: '✅ Onayla', callback_data: `onay:${id}` }, { text: '❌ Reddet', callback_data: `ret:${id}` }]] });

function draftText({ story, payload, reason, puanlar }) {
  return [
    '📝 X ONAY BEKLİYOR (60 dk)',
    `Neden: ${reason}`,
    `Puan: önem ${puanlar.onem} / doğruluk ${puanlar.dogruluk} · ${(story.srcs || []).length} kaynak: ${(story.srcs || []).slice(0, 5).join(', ')}`,
    '',
    payload.metin,
    payload.gorsel_kart ? `\nKart: ${payload.gorsel_kart}` : '',
  ].filter((x) => x !== '').join('\n').slice(0, 3900);
}

async function tg(fetchImpl, token, method, body) {
  const r = await fetchImpl(`https://api.telegram.org/bot${token}/${method}`, {
    method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify(body), signal: AbortSignal.timeout(15_000),
  });
  const b = await r.json().catch(() => ({}));
  if (!r.ok || b.ok === false) throw new Error(`Telegram ${method}: ${b.description || r.status}`);
  return b;
}

/** Taslağı kaydeder ve sahibine düğmeli mesaj gönderir. Aynı haber için ikinci kez taslak açılmaz. */
async function requestApproval(db, { story, payload, logEntry, reason, token, ownerChatId, fetchImpl = fetch, now = Date.now() }) {
  const ref = db.collection('x_onay').doc(String(story.id));
  if ((await ref.get()).exists) return { status: 'zaten var' };
  const p = require('./puan');
  const puanlar = { onem: p.onemPuani(story, { now }).puan, dogruluk: p.dogrulukPuani(story, { now }).puan };
  await ref.set({ status: 'bekliyor', reason, payload, log: logEntry, at: now, expires_at: now + TTL_MS, title: story.title });
  if (!token || !ownerChatId) {
    await ref.set({ status: 'süresi doldu', note: 'Telegram yok' }, { merge: true });
    return { status: 'telegram yok' };
  }
  const b = await tg(fetchImpl, token, 'sendMessage', { chat_id: ownerChatId, text: draftText({ story, payload, reason, puanlar }), reply_markup: keyboard(story.id), disable_web_page_preview: true });
  await ref.set({ tg_message_id: b.result && b.result.message_id }, { merge: true });
  return { status: 'onaya gönderildi' };
}

/**
 * Düğmeye basıldı (callback_query). Yalnızca sahip. Transaction ile tek sefer işlenir; onayda Make webhook'una gönderilir.
 * @returns {Promise<string>} kullanıcıya gösterilecek kısa sonuç
 */
async function handleCallback(db, cq, opts = {}) {
  const { token, fetchImpl = fetch, now = Date.now() } = opts;
  const config = (await db.doc('app_meta/social').get()).data() || {};
  if (String(cq.from && cq.from.id) !== String(config.owner_chat_id || '')) return '';
  const m = /^(onay|ret|dizi_ok|dizi_no):(.+)$/.exec(String(cq.data || ''));
  if (!m) return 'Bilinmeyen işlem';
  const ref = db.collection('x_onay').doc(m[2]);
  const go = m[1] === 'onay' || m[1] === 'dizi_ok';
  const decided = await db.runTransaction(async (tx) => {
    const d = (await tx.get(ref)).data();
    if (!d) return { msg: 'Taslak bulunamadı' };
    if (d.status !== 'bekliyor') return { msg: `Zaten işlendi: ${d.status}` };
    // Dizi: geç basılan düğme de geçerli (otomatik paylaşımdan önce), en çok 3 saat; haber taslağı: 60 dk
    const limit = d.kind === 'dizi' ? (d.at || 0) + require('./dizi-onay').DIZI_MAX_AGE_MS : d.expires_at;
    if (now > limit) {
      tx.set(ref, { status: 'süresi doldu' }, { merge: true });
      return { msg: d.kind === 'dizi' ? 'Süresi dolmuş (3 saat)' : 'Süresi dolmuş (60 dk)' };
    }
    tx.set(ref, { status: go ? 'onaylandı' : 'reddedildi', decided_at: now }, { merge: true });
    return { doc: d, go };
  });
  let msg = decided.msg;
  if (decided.doc && decided.doc.kind === 'dizi') {
    // Günlük X dizisi: yalnız Buffer (dizinin tamamı); Make yedeği yok
    if (!decided.go) {
      msg = '❌ Dizi paylaşılmadı.';
    } else {
      try {
        await require('./dizi-onay').publishThread(db, decided.doc, { fetchImpl, now, post: opts.post });
        await ref.set({ status: 'gönderildi', sent_at: now }, { merge: true });
        msg = `✅ Dizi X'te paylaşıldı (${(decided.doc.payload.dizi || []).length} gönderi).`;
      } catch (err) {
        await ref.set({ status: 'hata', error: err.message }, { merge: true });
        msg = `⚠️ Dizi paylaşılamadı: ${err.message}`.slice(0, 300);
      }
    }
  } else if (decided.doc) {
    const d = decided.doc;
    if (!decided.go) {
      msg = '❌ Reddedildi, X\'e gönderilmedi.';
      await require('./editor').logDecision(db, { kanal: 'X onay', karar: 'reddet', baslik: d.title, neden: 'patron reddetti', now });
      await require('./ornek').addExample(db, { kanal: 'x', karar: 'reddet', baslik: d.title, neden: `patron reddetti (${d.reason})`, kaynak: 'patron', now });
    } else {
      try {
        if (config.enabled !== true || config.x_enabled !== true) throw new Error('X paylaşımı kapalı');
        const sx = await require('./x-gonder').sendX(db, config, d.payload, { fetchImpl, now }); // Buffer → Make yedeği
        await db.collection('social_log').add({ ...d.log, at: Timestamp.fromMillis(now), make: true, dry_run: false, onay: true, via: sx.via });
        await ref.set({ status: 'gönderildi', sent_at: now }, { merge: true });
        await require('./editor').logDecision(db, { kanal: 'X onay', karar: 'gönder', baslik: d.title, neden: 'patron onayladı', now });
        await require('./ornek').addExample(db, { kanal: 'x', karar: 'gönder', baslik: d.title, neden: `patron onayladı (${d.reason})`, kaynak: 'patron', now });
        msg = '✅ Onaylandı ve X\'e gönderildi.';
      } catch (err) {
        await ref.set({ status: 'hata', error: err.message }, { merge: true });
        msg = `⚠️ Gönderilemedi: ${err.message}`;
      }
    }
  }
  if (token) {
    try { await tg(fetchImpl, token, 'answerCallbackQuery', { callback_query_id: cq.id, text: msg.slice(0, 190) }); } catch { /* yok say */ }
    if (cq.message && cq.message.chat) {
      try {
        await tg(fetchImpl, token, 'editMessageText', { chat_id: cq.message.chat.id, message_id: cq.message.message_id, text: `${String(cq.message.text || '').slice(0, 3500)}\n\n${msg}`, disable_web_page_preview: true });
      } catch { /* yok say */ }
    }
  }
  return msg;
}

/**
 * Süresi dolan taslakları kapatır (her Make turunda). Onay gerektiren içerik CEVAP GELMEDİ diye yayımlanmaz
 * (Aralık 2026, sahibin kuralı): dizi de süre dolunca düşer. Eski davranış (otomatik paylaşım): flood_otomatik=true.
 */
async function expireOld(db, now = Date.now(), { token = '', fetchImpl = fetch, post } = {}) {
  const snap = await db.collection('x_onay').where('status', '==', 'bekliyor').limit(50).get();
  let config = null;
  let n = 0;
  for (const d of snap.docs) {
    if (now <= (d.get('expires_at') || 0)) continue;
    const data = d.data();
    if (data.kind === 'dizi') {
      if (!config) config = (await db.doc('app_meta/social').get()).data() || {};
      const dz = require('./dizi-onay');
      const fresh = now - (data.at || 0) <= dz.DIZI_MAX_AGE_MS;
      if (config.flood_otomatik === true && fresh) {
        // Tek sefer: önce durumu "gönderiliyor" yap (eşzamanlı turlar ikinci kez atmasın)
        const claimed = await db.runTransaction(async (tx) => {
          const cur = (await tx.get(d.ref)).data() || {};
          if (cur.status !== 'bekliyor') return false;
          tx.set(d.ref, { status: 'gönderiliyor', auto: true }, { merge: true });
          return true;
        });
        if (!claimed) continue;
        let note;
        try {
          await dz.publishThread(db, data, { fetchImpl, now, post });
          await d.ref.set({ status: 'gönderildi', sent_at: now, auto: true }, { merge: true });
          note = `🤖 Onay gelmedi; dizi otomatik olarak X'te paylaşıldı (${(data.payload.dizi || []).length} gönderi).`;
        } catch (err) {
          await d.ref.set({ status: 'hata', error: err.message, auto: true }, { merge: true });
          note = `⚠️ Dizi otomatik paylaşılamadı: ${err.message}`.slice(0, 300);
        }
        if (token && config.owner_chat_id) {
          try { await tg(fetchImpl, token, 'sendMessage', { chat_id: config.owner_chat_id, text: `${note}
Konu: ${String(data.title || '').slice(0, 120)}`, disable_web_page_preview: true }); } catch { /* bildirim önemli değil */ }
        }
        n += 1;
        continue;
      }
    }
    await d.ref.set({ status: 'süresi doldu' }, { merge: true });
    n += 1;
  }
  return n;
}

async function pendingText(db, now = Date.now()) {
  const snap = await db.collection('x_onay').where('status', '==', 'bekliyor').limit(20).get();
  const live = snap.docs.filter((d) => now <= (d.get('expires_at') || 0));
  if (!live.length) return 'Onay bekleyen X taslağı yok.';
  return ['📝 Onay bekleyen X taslakları:', ...live.map((d) => `• ${String(d.get('title')).slice(0, 80)} — ${Math.max(0, Math.round((d.get('expires_at') - now) / 60_000))} dk kaldı`)].join('\n');
}

module.exports = { MUAF_ADAY, otomatikOnerileri, otomatikKomut, seviye2, needsApproval, draftText, requestApproval, handleCallback, expireOld, pendingText, TTL_MS };
