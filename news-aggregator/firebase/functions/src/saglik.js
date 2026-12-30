'use strict';

/**
 * Güvenlik ağı (1.1.2): sunucunun kendi sağlık alarmı — 30 dakikada bir, sorun varsa sahibin Telegram sohbetine.
 * GitHub'daki saatlik kontrol yalnız varsayılan dalda çalıştığı için Firebase içinde ayrı bir bekçi.
 * Denetimler (saf `checkHealth` → sorun listesi):
 *  - haber: son 90 dakikada yeni haber yok (çekim durdu / kota / faturalandırma)
 *  - bulten: içinde bulunulan bülten diliminin belgesi saatinden 45 dk sonra hâlâ yok
 *  - dogrulama: gündüz (09–23) son 6 saatte doğrulanmış olay yok (yapay zekâ editörü durdu)
 *  - deprem: deprem denetimi 15 dakikadır çalışmadı
 *  - piyasa: piyasa verisi 3 saattir güncellenmedi
 *  - x: Buffer'ın son sonucu hata
 *  - yz: bugün Groq/Gemini çağrılarının yarıdan fazlası hata (en az 10 çağrı)
 *  - butce: OpenAI aylık sınırının %80'i doldu (denetim durdu) / sınır doldu (yalnız ücretsiz modeller) — seviye başına bir kez
 *  - yazar: ücretsiz modeller son 1 saatte 3+ işi yazamadı (nöbetçi, src/nobetci.js)
 *  - alarm_sayisi: fiyat alarmı belgeleri tur başına okuma sınırının yarısını geçti
 * Bu bekçinin de bekçisi: GitHub'daki scripts/dis-bekci.js (Firebase dururken de çalışır).
 * Tekrar yok: aynı sorun 6 saatte bir hatırlatılır; düzelince "✅ düzeldi" gider. Durum: notify_state/saglik.
 * Kapatmak: app_meta/social.saglik_alarm = false.
 */

const MIN = 60_000;
const ms = (v) => (v && typeof v.toMillis === 'function' ? v.toMillis() : Number(v) || 0);

/** Saf: anlık görüntüden sorunlar. @returns {{key: string, text: string}[]} */
function checkHealth(snap, now = Date.now()) {
  const out = [];
  const add = (key, text, ek = {}) => out.push({ key, text, ...ek });
  const { istanbulHourMinute } = require('./quiet-hours');
  const { hour } = istanbulHourMinute(new Date(now));
  if (snap.lastArticleMs && now - snap.lastArticleMs > 90 * MIN) {
    add('haber', `Haber çekimi durmuş olabilir: son haber ${Math.round((now - snap.lastArticleMs) / MIN)} dk önce.`);
  }
  if (snap.bulletinDue && !snap.bulletinExists) add('bulten', `Bülten üretilmedi: ${snap.bulletinId}.`);
  if (hour >= 9 && hour < 23 && snap.lastVerifiedMs && now - snap.lastVerifiedMs > 6 * 60 * MIN) {
    add('dogrulama', `Yapay zekâ editörü durmuş olabilir: son doğrulanmış olay ${Math.round((now - snap.lastVerifiedMs) / 3_600_000)} saat önce.`);
  }
  if (snap.quakeCheckedMs && now - snap.quakeCheckedMs > 15 * MIN) add('deprem', 'Deprem denetimi 15 dakikadır çalışmıyor.');
  if (snap.marketMs && now - snap.marketMs > 3 * 60 * MIN) add('piyasa', 'Piyasa verisi 3 saattir güncellenmedi.');
  if (/^hata/i.test(String(snap.bufferStatus || ''))) add('x', `X gönderimi hata veriyor: ${String(snap.bufferStatus).slice(0, 160)}`);
  if (snap.aiCalls >= 10 && snap.aiErrors / snap.aiCalls > 0.5) add('yz', `Yapay zekâ çağrılarının çoğu hata veriyor (${snap.aiErrors}/${snap.aiCalls}).`);
  const b = snap.butce;
  if (b && b.limit > 0) {
    const oran = b.harcanan / b.limit;
    const usd = (m) => `${(m / 1e6).toFixed(2).replace('.', ',')} $`;
    // Aynı ayda seviye değişmedikçe yeniden yazılmaz (tekrar: 40 gün)
    if (b.limit - b.harcanan < 15_000) add('butce', `OpenAI aylık sınırı doldu (${usd(b.harcanan)} / ${usd(b.limit)}): ay sonuna kadar yalnız ücretsiz modeller çalışacak.`, { duzey: 2, tekrarMs: 40 * 86_400_000 });
    else if (oran >= 0.8) add('butce', `OpenAI bütçesinin %${Math.floor(oran * 100)} kadarı harcandı (${usd(b.harcanan)} / ${usd(b.limit)}): denetim durdu, kalan yedek yazara ayrıldı.`, { duzey: 1, tekrarMs: 40 * 86_400_000 });
  }
  if (snap.alarmBelge > 0) add('alarm_sayisi', `Fiyat alarmı kaydı ${snap.alarmBelge} oldu (tur başına sınır ${require('./fiyat-alarm').EN_COK_BELGE}). Olağan dışıysa kötüye kullanım olabilir.`, { tekrarMs: 24 * 60 * MIN });
  if ((snap.bosArt || 0) >= 3) {
    const yedek = snap.yedekAcik && !(b && b.limit - b.harcanan < 15_000);
    const nedenler = [...(snap.nobetKapali || []), ...(snap.geminiDosya ? [`gemini: ${snap.geminiDosya}`] : [])];
    add('yazar', `Ücretsiz modeller son 1 saatte ${snap.bosArt} işi yazamadı${nedenler.length ? ` (${nedenler.join('; ')})` : ''}. ${yedek ? 'Yedek yazar (OpenAI) devrede.' : 'Haberler sırada bekliyor; yazı uydurulmuyor.'}`);
  }
  return out;
}

/** Saf: önceki durum + yeni sorunlar → gönderilecek mesajlar ve yeni durum. */
function planAlerts(active = {}, problems = [], now = Date.now()) {
  const next = {};
  const lines = [];
  for (const p of problems) {
    const prev = active[p.key];
    const due = !prev || (p.duzey || 0) > (prev.duzey || 0) || now - (prev.sent || 0) >= (p.tekrarMs || 6 * 60 * MIN);
    next[p.key] = { since: prev ? prev.since : now, sent: due ? now : prev.sent, text: p.text, ...(p.duzey ? { duzey: p.duzey } : {}) };
    if (due) lines.push(`⚠️ ${p.text}`);
  }
  for (const [k, v] of Object.entries(active)) {
    if (!next[k]) lines.push(`✅ Düzeldi: ${String(v.text || k).slice(0, 120)}`);
  }
  return { next, text: lines.length ? ['🩺 Haber Akışı sağlık', ...lines].join('\n') : '' };
}

async function snapshot(db, now) {
  const safe = async (f, d) => { try { return await f(); } catch { return d; } };
  const last = await safe(async () => {
    const q = await db.collection('articles').orderBy('published_at', 'desc').limit(1).get();
    return q.empty ? 0 : ms(q.docs[0].get('published_at'));
  }, 0);
  const lastVerified = await safe(async () => {
    const q = await db.collection('articles').where('verified', '==', true).orderBy('verified_at', 'desc').limit(1).get();
    return q.empty ? 0 : ms(q.docs[0].get('verified_at'));
  }, 0);
  const { bulletinSlot } = require('./notify');
  const { slot, id } = bulletinSlot(now);
  const { minute } = require('./quiet-hours').istanbulHourMinute(new Date(now));
  const bulletinDue = minute >= slot.minute + 45 && minute < slot.minute + 180;
  const bulletinExists = bulletinDue ? await safe(async () => (await db.doc(`briefings/${id}`).get()).exists, true) : true;
  const quake = await safe(async () => (await db.doc('notify_state/earthquake').get()).data() || {}, {});
  const market = await safe(async () => (await db.doc('market/latest').get()).data() || {}, {});
  const social = await safe(async () => (await db.doc('app_meta/social').get()).data() || {}, {});
  const usage = await safe(async () => (await db.doc('notify_state/ai_usage').get()).data() || {}, {});
  const day = new Intl.DateTimeFormat('en-CA', { timeZone: 'Europe/Istanbul' }).format(new Date(now));
  const g = usage.groq || {};
  const today = g.day === day ? g : {};
  const ai = await safe(async () => (await db.doc('app_meta/ai').get()).data() || {}, {});
  const h = ai.hibrit_editor || {};
  const defter = await safe(async () => (await db.doc(`hibrit_butce/${day.slice(0, 7)}`).get()).data() || {}, {});
  const fa = await safe(async () => (await db.doc('notify_state/fiyat_alarm').get()).data() || {}, {});
  const nb = require('./nobetci');
  const nobet = nb.durum(await nb.oku(db), now);
  return {
    lastArticleMs: last, lastVerifiedMs: lastVerified, bulletinDue, bulletinExists, bulletinId: id,
    quakeCheckedMs: ms(quake.checked_at), marketMs: ms(market.updated_at), bufferStatus: social.buffer_status || '',
    aiCalls: Number(today.count || 0), aiErrors: Number(today.errors || 0), alarmOff: social.saglik_alarm === false,
    ownerChatId: social.owner_chat_id || '',
    butce: h.openai === true ? { harcanan: (Number(defter.spent_micros) || 0) + (Number(defter.reserved_micros) || 0), limit: require('./openai-editor').limitMikro(h) } : null,
    alarmBelge: now - ms(fa.at) < 90 * MIN ? Number(fa.docs) || 0 : 0,
    bosArt: nobet.bosArt, nobetKapali: nobet.kapali, yedekAcik: h.openai === true && h.yedek === true,
    // Haber yazımında Gemini neden kullanılamıyor? (uyarıda Groq'la birlikte gösterilir)
    geminiDosya: require('./editor').gateDecision(usage, 'dosya', { now, limit: Number(ai.daily_limit) || 400 }).reason || '',
  };
}

async function runHealth(db, { token = '', now = Date.now(), fetchImpl = fetch } = {}) {
  const snap = await snapshot(db, now);
  if (snap.alarmOff) return { status: 'kapalı' };
  const problems = checkHealth(snap, now);
  const ref = db.doc('notify_state/saglik');
  const st = (await ref.get()).data() || {};
  const { next, text } = planAlerts(st.active || {}, problems, now);
  if (text && token && snap.ownerChatId) {
    try { await require('./social').telegramSend(fetchImpl, token, snap.ownerChatId, text, { html: false }); } catch { /* bir sonraki tur */ }
  }
  await ref.set({ active: next, checked_at: now }, { merge: false });
  return { status: problems.length ? 'sorun' : 'iyi', problems: problems.map((p) => p.key), sent: Boolean(text) };
}

module.exports = { checkHealth, planAlerts, runHealth };
