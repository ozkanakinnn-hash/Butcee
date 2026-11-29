'use strict';

/**
 * Yayın yasağı (mahkeme / RTÜK) — kullanıcı talimatı (29 Kasım 2026): yasak haberi geldiği an
 *  1) olay hakkında hiçbir kanalda otomatik paylaşım yapılmaz (guard.blockReason → 'yayın yasağı', 7 gün),
 *  2) son 48 saatte yayımlanan ilgili haberler uygulamadan, bildirim geçmişinden ve bültenden SİLİNİR,
 *  3) Telegram kanalındaki ilgili mesajlar silinir (mesaj kimliği kayıtlıysa),
 *  4) X gönderileri Buffer/X API ile silinemediği için bağlantıları sahibine "elle sil" listesi olarak gider,
 *  5) sahibe Telegram'dan hemen bildirim gider.
 * Yasak haberinin kendisi ("... yayın yasağı getirildi") silinmez; yasak duyurusu yasak kapsamında değildir.
 * Eşleşme kelime köküyle yapılır: olaya özgü en az 1 kelime (yer/kurum adı) + 1 olay kelimesi ya da 2 özgü kelime.
 * Özgü kelime çıkarılamayan yasakta otomatik silme yapılmaz, sahibe "elle kontrol" bildirimi gider.
 * Kayıtlar: `yayin_yasagi/{id}` (terimler, süre, silinenler), `takedowns` (type: yayin_yasagi).
 */

const crypto = require('node:crypto');
const { Timestamp } = require('firebase-admin/firestore');
const { fold } = require('./quiet-hours');

const BAN_RE = /yayin yasagi/;
// Yasak duyurusu DEĞİL: kaldırılması, ihlal/ceza haberleri, genel tartışma
const NOT_NOTICE = /yasagi (kaldirildi|sona erdi)|yasagina uymayan|yasagini ihlal|yasagi ihlal|ceza yagdi|para cezasi|yayin yasaklari ve/;
const BAN_DAYS = 7;
const LOOKBACK_MS = 48 * 3_600_000;
const GENERIC = ['saldiri', 'patlama', 'olay', 'kaza', 'yangin', 'operasyon', 'cinayet', 'silahli', 'bombali', 'teror', 'catisma',
  'rehine', 'intihar', 'katliam', 'olum', 'yarali', 'facia', 'cokme', 'kundak', 'bicakli', 'catis', 'kavga', 'baskin'];
const STOP = new Set(['yayin', 'yasagi', 'yasak', 'getirildi', 'konuldu', 'karari', 'karar', 'iliskin', 'yonelik', 'hakkinda', 'ilgili',
  'icin', 'olan', 'oldugu', 'oldu', 'yasanan', 'meydana', 'gelen', 'sonra', 'once', 'mahkeme', 'mahkemesi', 'rtuk', 'hakimligi',
  'sulh', 'ceza', 'gizlilik', 'sorusturma', 'sorusturmaya', 'kisinin', 'kisi', 'dakika', 'son', 'haber', 'haberi', 'uygulandi',
  'getiren', 'getirdi', 'resmi', 'aciklama', 'acikladi', 'tarafindan', 'nedeniyle', 'uzerine', 'bugun', 'dun', 'gece', 'sabah',
  'aksam', 'turkiye', 'ilk', 'yeni', 'buyuk', 'kucuk', 'devam', 'ediyor', 'edildi', 'kararla', 'kararina', 'hakim', 'savcilik']);

let active = [];
/** Etkin yasakları belleğe alır (guard için). */
function setActive(list) { active = Array.isArray(list) ? list : []; }
function getActive() { return active; }

const stem = (w) => (w.length <= 6 ? w : w.slice(0, Math.max(6, w.length - 3)));

/** Başlıktan olay terimleri: özgü (yer/kurum/ad) ve olay (saldırı, patlama…) kökleri. Saf fonksiyon. */
function extractTerms(title) {
  const words = String(title || '').split(/\s+/).map((w) => fold(w.split(/['’]/)[0]).replace(/[^a-z0-9çğıöşü]/g, '')).filter(Boolean);
  const specific = new Set();
  const generic = new Set();
  for (const w of words) {
    if (w.length < 4 || STOP.has(w) || /^\d+$/.test(w)) continue;
    const g = GENERIC.find((x) => w.startsWith(x));
    if (g) generic.add(g);
    else specific.add(stem(w));
  }
  return { specific: [...specific].slice(0, 6), generic: [...generic] };
}

/** Metin yasakla eşleşiyor mu? (saf fonksiyon) */
function matchesBan(text, ban) {
  const words = fold(text || '').split(/[^a-z0-9çğıöşü]+/).filter(Boolean);
  const has = (s) => words.some((w) => w.startsWith(s));
  const spec = (ban.specific || []).filter(has).length;
  const gen = (ban.generic || []).filter(has).length;
  return spec >= 1 && (gen >= 1 || spec >= 2);
}

/** Bu metin bir yasak duyurusu mu? */
const isBanNotice = (text) => { const t = fold(text || ''); return BAN_RE.test(t) && !NOT_NOTICE.test(t); };

/** guard için: etkin bir yasakla eşleşiyorsa neden metni, yoksa ''. */
function bannedReason(story, now = Date.now()) {
  const text = `${story.title || ''} ${story.sum || story.summary || ''}`;
  if (isBanNotice(text)) return '';
  for (const b of active) {
    if ((b.until || 0) > now && (b.specific || []).length && matchesBan(text, b)) return 'yayın yasağı';
  }
  return '';
}

async function loadActive(db, now = Date.now()) {
  try {
    const snap = await db.collection('yayin_yasagi').where('until', '>', now).limit(50).get();
    setActive(snap.docs.map((d) => ({ id: d.id, ...d.data() })));
  } catch { /* okunamazsa önceki liste kalır */ }
  return active;
}

const toMs = (t) => (t && t.toMillis ? t.toMillis() : Number(t) || 0);

/** Yeni yasak için temizlik: haberler, bildirim kaydı, bülten, Telegram kanalı; X bağlantıları listelenir. */
async function enforce(db, ban, { now = Date.now(), token = '', bufferKey = '', fetchImpl = fetch } = {}) {
  const since = Timestamp.fromMillis(now - LOOKBACK_MS);
  const out = { haber: 0, bildirim: 0, telegram: 0, bulten: 0, x: [], hatalar: [] };
  const hit = (...t) => { const s = t.filter(Boolean).join(' '); return !isBanNotice(s) && matchesBan(s, ban); };

  // 1) Uygulamadaki haberler
  try {
    const snap = await db.collection('articles').where('created_at', '>=', since).select('title', 'summary', 'original_url').limit(5000).get();
    const docs = snap.docs.filter((d) => hit(d.get('title'), d.get('summary')));
    for (let i = 0; i < docs.length; i += 400) {
      const b = db.batch();
      docs.slice(i, i + 400).forEach((d) => b.delete(d.ref));
      await b.commit();
    }
    out.haber = docs.length;
    out.ornek = docs.slice(0, 5).map((d) => String(d.get('title') || '').slice(0, 90));
  } catch (err) { out.hatalar.push(`haberler: ${err.message}`); }

  // 2) Bildirim geçmişi (uygulamadaki "Bildirimler" sekmesi; telefona ulaşmış bildirim geri alınamaz)
  try {
    const snap = await db.collection('notifications').where('sent_at', '>=', since).limit(2000).get();
    const docs = snap.docs.filter((d) => hit(d.get('title'), d.get('body'), d.get('article_title')));
    for (const d of docs) await d.ref.delete();
    out.bildirim = docs.length;
  } catch (err) { out.hatalar.push(`bildirimler: ${err.message}`); }

  // 3) Bülten (uygulamadaki son bülten maddeleri)
  try {
    const ref = db.doc('briefings/latest');
    const br = (await ref.get()).data();
    if (br && Array.isArray(br.items)) {
      const items = br.items.filter((x) => !hit(x.title, x.summary));
      if (items.length !== br.items.length) { out.bulten = br.items.length - items.length; await ref.set({ items }, { merge: true }); }
    }
  } catch (err) { out.hatalar.push(`bülten: ${err.message}`); }

  // 4) Telegram kanalı ve X kayıtları
  try {
    const snap = await db.collection('social_log').where('at', '>=', since).limit(500).get();
    for (const d of snap.docs) {
      const x = d.data();
      if (x.dry_run || !hit(x.title)) continue;
      if (!x.make && x.tg_message_id && x.tg_chat && token) {
        try {
          const r = await fetchImpl(`https://api.telegram.org/bot${token}/deleteMessage`, {
            method: 'POST', headers: { 'content-type': 'application/json' },
            body: JSON.stringify({ chat_id: x.tg_chat, message_id: x.tg_message_id }), signal: AbortSignal.timeout(15_000),
          });
          const body = await r.json().catch(() => ({}));
          if (r.ok && body.ok !== false) { out.telegram += 1; await d.ref.update({ silindi: 'yayin_yasagi' }); } else out.hatalar.push(`telegram: ${body.description || r.status}`);
        } catch (err) { out.hatalar.push(`telegram: ${err.message}`); }
      } else if (!x.make && !x.tg_message_id) {
        out.hatalar.push(`telegram kaydında mesaj kimliği yok (elle silin): ${String(x.title).slice(0, 60)}`);
      }
    }
  } catch (err) { out.hatalar.push(`social_log: ${err.message}`); }

  // 5) X: Buffer'dan gönderilmiş gönderiler → bağlantı listesi (silme X'te elle)
  if (bufferKey) {
    try {
      const { posts } = await require('./performans').fetchPosts({ key: bufferKey, start: now - LOOKBACK_MS, end: now + 60_000, fetchImpl, maxPages: 2 });
      out.x = posts.filter((p) => hit(p.text)).map((p) => p.externalLink || p.id).slice(0, 10);
    } catch (err) { out.hatalar.push(`buffer: ${err.message}`); }
  }
  return out;
}

function alertText(ban, res) {
  const lines = [
    '⚠️ YAYIN YASAĞI tespit edildi',
    `Duyuru: ${require('./guard').sanitize(ban.title, 160)}`,
    `Olay terimleri: ${[...(ban.specific || []), ...(ban.generic || [])].join(', ') || '(çıkarılamadı)'}`,
    `Otomatik paylaşım ${BAN_DAYS} gün durduruldu (X, Telegram, bildirim, bülten, akış).`,
  ];
  if (!(ban.specific || []).length) {
    lines.push('Olaya özgü kelime çıkarılamadı → otomatik SİLME YAPILMADI. Lütfen elle kontrol edin.');
    return lines.join('\n');
  }
  lines.push('', `Silinen: ${res.haber} haber, ${res.bildirim} bildirim kaydı, ${res.bulten} bülten maddesi, ${res.telegram} Telegram kanal mesajı`);
  for (const t of res.ornek || []) lines.push(`• ${t}`);
  if (res.x.length) {
    lines.push('', '❗ X\'te ELLE SİLİNMESİ gereken gönderiler (Buffer/X API ile silinemiyor):');
    for (const l of res.x) lines.push(l);
  } else lines.push('X: ilgili gönderi bulunamadı.');
  if (res.hatalar.length) lines.push('', `Uyarılar: ${res.hatalar.slice(0, 4).join(' | ')}`);
  lines.push('', 'Telefonlara ulaşmış bildirimler geri alınamaz. Yasağı kaldırmak: /yasaklar');
  return lines.join('\n').slice(0, 3900);
}

/**
 * Bir tur: etkin yasakları yükler, son 40 dakikadaki haberlerde yeni yasak duyurusu arar, bulursa uygular ve bildirir.
 * @returns {Promise<{status: string, yeni?: number}>}
 */
async function runYasak(db, { now = Date.now(), token = '', bufferKey = '', fetchImpl = fetch } = {}) {
  await loadActive(db, now);
  const snap = await db.collection('articles').where('created_at', '>=', Timestamp.fromMillis(now - 40 * 60_000)).select('title', 'summary').limit(1500).get();
  const notices = snap.docs.filter((d) => isBanNotice(`${d.get('title') || ''} ${d.get('summary') || ''}`));
  let yeni = 0;
  for (const d of notices.slice(0, 3)) {
    const title = d.get('title') || '';
    const terms = extractTerms(title);
    const key = crypto.createHash('sha1').update([...terms.specific].sort().join('|') || fold(title)).digest('hex').slice(0, 16);
    const ref = db.collection('yayin_yasagi').doc(key);
    if ((await ref.get()).exists) continue;
    const ban = { title, ...terms, at: now, until: now + BAN_DAYS * 86_400_000, article_id: d.id };
    await ref.set(ban);
    active = [...active, { id: key, ...ban }];
    const res = terms.specific.length ? await enforce(db, ban, { now, token, bufferKey, fetchImpl }) : { haber: 0, bildirim: 0, bulten: 0, telegram: 0, x: [], hatalar: [] };
    await ref.set({ sonuc: { haber: res.haber, bildirim: res.bildirim, bulten: res.bulten, telegram: res.telegram, x: res.x, hatalar: res.hatalar.slice(0, 5) } }, { merge: true });
    try { await db.collection('takedowns').add({ type: 'yayin_yasagi', target: key, removed: res.haber, note: title.slice(0, 160), at: Timestamp.fromMillis(now) }); } catch { /* kayıt */ }
    const cfg = (await db.doc('app_meta/social').get()).data() || {};
    if (token && cfg.owner_chat_id) {
      try { await require('./social').telegramSend(fetchImpl, token, cfg.owner_chat_id, alertText(ban, res), { html: false }); } catch { /* bildirim gidemezse kayıt yine var */ }
    }
    yeni += 1;
  }
  return { status: yeni ? 'yeni yasak' : 'yok', yeni, etkin: active.length };
}

/** Panel: etkin yasaklar listesi ve kaldırma. */
async function listText(db, now = Date.now()) {
  const list = await loadActive(db, now);
  if (!list.length) return 'Etkin yayın yasağı yok.';
  const lines = ['⛔ Etkin yayın yasakları (otomatik paylaşım durduruldu):'];
  list.forEach((b, i) => lines.push(`${i + 1}. ${String(b.title).slice(0, 90)} — ${new Date(b.until).toISOString().slice(0, 10)} tarihine kadar`));
  lines.push('', 'Kaldırmak: /yasak_kaldir <numara>');
  return lines.join('\n');
}

async function removeByIndex(db, idx, now = Date.now()) {
  const list = await loadActive(db, now);
  const b = list[Number(idx) - 1];
  if (!b) return 'Geçersiz numara. /yasaklar ile listeyi görün.';
  await db.collection('yayin_yasagi').doc(b.id).set({ until: now, kaldirildi: now }, { merge: true });
  setActive(list.filter((x) => x.id !== b.id));
  return `Yasak kaldırıldı: ${String(b.title).slice(0, 90)} (silinen haberler geri gelmez).`;
}

module.exports = { BAN_RE, extractTerms, matchesBan, isBanNotice, bannedReason, setActive, getActive, loadActive, enforce, alertText, runYasak, listText, removeByIndex };
