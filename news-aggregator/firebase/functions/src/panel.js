'use strict';

/**
 * Aşama 3 — Telegram yönetim paneli (komutlar). Bot, sahibin (app_meta/social.owner_chat_id) özel sohbetinden gelen
 * komutlara cevap verir; diğer herkes SESSİZCE yok sayılır. Webhook isteği Telegram'ın gizli başlığıyla doğrulanır
 * (`X-Telegram-Bot-Api-Secret-Token`, bot jetonundan türetilir; ayrı gizli anahtar gerekmez).
 * Her komut `admin_log`'a yazılır (30 gün). Aynı güncelleme iki kez gelirse (Telegram yeniden denemesi) bir kez işlenir.
 *
 * Kurulum: `sosyal_ayar: panel_kur=true` → bir sonraki turda setWebhook + komut listesi (panel_status'ta sonuç).
 * Not: webhook açıkken Bot API getUpdates çalışmaz (Telegram kuralı).
 */

const crypto = require('node:crypto');
const { Timestamp } = require('firebase-admin/firestore');

const TG_LIMIT = 3900;
const COMMANDS = [
  ['durum', 'Teknik durum (🟢🟡🔴)'],
  ['gundem', 'Şu an en önemli 10 haber (önem / doğruluk puanı)'],
  ['gundem_rapor', 'Günlük gündem raporunu şimdi gönder (Top 10, yükselenler, çelişkiler, X önerisi)'],
  ['flood', 'Günlük X dizisi taslağını şimdi hazırla (≤20 dk; onay düğmesiyle paylaşılır)'],
  ['dizi_son', 'Son X dizisini yeniden onaya sun (✅ X\'te paylaş düğmesi, 3 saat)'],
  ['kaynaklar', 'Hata veren / çekilmeyen RSS kaynakları'],
  ['kuyruk', 'Doğrulama bekleyen haberler (24 saat)'],
  ['rapor', 'Patron raporunu şimdi gönder (≤20 dk)'],
  ['kalite', 'Günlük kalite raporunu şimdi gönder (≤5 dk)'],
  ['performans', 'Haftalık X performansını şimdi gönder (≤20 dk)'],
  ['onaylar', 'Onay bekleyen X taslakları'],
  ['hata', 'Editör hatasını deftere yaz: /hata başlık | ne yanlıştı'],
  ['ornekler', 'Editörün sizden öğrendikleri'],
  ['takvim', 'Gündem takvimi (ekle: /takvim_ekle 2026-12-11 14:00 Olay)'],
  ['unvan', 'Doğrulanmış unvanlar (ekle: /unvan Ad Soyad = Unvan)'],
  ['yasaklar', 'Etkin yayın yasakları (otomatik paylaşım durdurulan olaylar)'],
  ['kota', 'Bugünkü X gönderi sayısı ve yapay zekâ kota kullanımı'],
  ['golge', '100 puanlık gölge yayın puanı ile bugünkü X seçiminin karşılaştırması'],
  ['acil_durdur', 'ACİL: tüm X paylaşımını durdur, bekleyen onayları iptal et (açmak: /x_ac)'],
  ['sondakika', 'Son dakikadaki haberler; /sondakika <kimlik veya haber bağlantısı> ile 2 saatliğine son dakika yap'],
  ['sondakika_kaldir', 'Haberi son dakikadan kaldır: /sondakika_kaldir <kimlik>'],
  ['dryrun', 'Deneme kipi: /dryrun ac (paylaşmaz, yalnız kaydeder) · /dryrun kapat'],
  ['x_ac', 'X otomatik paylaşımını aç'],
  ['x_kapat', 'X otomatik paylaşımını kapat'],
  ['kanal_kapat', 'Telegram kanalına haber gönderimini kapat'],
  ['kanal_ac', 'Telegram kanalına haber gönderimini aç'],
  ['akis_ac', 'X akışlarını aç'],
  ['akis_kapat', 'X akışlarını kapat'],
  ['esik', 'Doğrulanmış akış eşiği (ör. /esik 70; şu anki için /esik)'],
  ['yz_groq', 'Yapay zekâ: Groq ana, Gemini yedek'],
  ['yz_gemini', 'Yapay zekâ: Gemini ana, Groq yedek'],
  ['yardim', 'Komut listesi'],
];

/** Webhook gizli başlığı: bot jetonundan türetilir (Telegram: 1–256 karakter, A-Z a-z 0-9 _ -). */
function secretFor(token) {
  return crypto.createHash('sha256').update(`haber-panel:${token}`).digest('hex').slice(0, 48);
}

/** "/durum@BotAdi arg" → { cmd: 'durum', arg: '...' } */
function parseCommand(text) {
  const m = /^\/([a-z_]+)(?:@\w+)?(?:\s+([\s\S]*))?$/i.exec(String(text || '').trim());
  return m ? { cmd: m[1].toLowerCase(), arg: (m[2] || '').trim() } : null;
}

const fit = (t) => (t.length > TG_LIMIT ? `${t.slice(0, TG_LIMIT - 1)}…` : t);
const san = (t, n = 90) => require('./guard').sanitize(t, n);

async function cmdDurum(db, now) {
  const r = require('./rapor');
  const config = (await db.doc('app_meta/social').get()).data() || {};
  const s = await r.collectState(db, now, config);
  const checks = r.technicalChecks(s, now);
  const icon = { ok: '🟢', warn: '🟡', bad: '🔴' };
  const b = s.budget;
  return [
    '🛠 Teknik durum',
    ...checks.map((c) => `${icon[c.durum] || '•'} ${c.alan}: ${c.detay}`),
    '',
    `X: ${config.x_enabled === true ? 'açık' : 'KAPALI'} · Akış: ${config.send_akis === true ? 'açık' : 'KAPALI'}`,
    b ? `Make kredisi: ${b.used}/${b.limit}, bugün hak ${b.dailyPosts}` : '',
    `Son 24 saat: ${s.articles24h} haber, ${s.notif.total} bildirim, ${s.xPosts24h} X, ${s.tgPosts24h} Telegram`,
  ].filter(Boolean).join('\n');
}

async function cmdGundem(db, now) {
  const st = (await db.doc('notify_state/news').get()).data() || {};
  const top = require('./puan').enOnemliler(st.stories || [], { now, n: 10 });
  if (!top.length) return 'Son 12 saatte puanlanacak haber yok.';
  const lines = ['📰 Şu an en önemli 10 haber', '(önem / doğruluk, 0–100; ayrı ölçülerdir)', ''];
  top.forEach(({ s, o, d }, i) => {
    lines.push(`${i + 1}. [${o.puan} / ${d.puan}] ${san(s.title)} — ${(s.srcs || []).length} kaynak`);
    if (d.puan < 50) lines.push(`   ⚠️ ${d.notlar.join(', ')}`);
  });
  return lines.join('\n');
}

async function cmdKaynaklar(db) {
  const snap = await db.collection('sources').get();
  const now = Date.now();
  const toMs = (t) => (t && t.toMillis ? t.toMillis() : 0);
  const all = snap.docs.map((d) => ({ id: d.id, ...d.data() })).filter((x) => x.is_active !== false);
  const broken = all.filter((x) => x.last_error);
  const stale = all.filter((x) => !x.last_error && now - toMs(x.last_fetched_at) > 6 * 3_600_000);
  const lines = [`📡 RSS kaynakları: ${all.length} aktif, ${broken.length} hatalı, ${stale.length} 6 saattir çekilmemiş`];
  for (const x of broken.slice(0, 15)) lines.push(`🔴 ${x.source_name || x.id}: ${san(x.last_error, 80)}${x.error_streak ? ` (${x.error_streak} kez)` : ''}`);
  for (const x of stale.slice(0, 10)) lines.push(`🟡 ${x.source_name || x.id}`);
  if (!broken.length && !stale.length) lines.push('🟢 Sorun yok.');
  return lines.join('\n');
}

async function cmdKuyruk(db, now) {
  const snap = await db.collection('verify_queue').where('at', '>=', Timestamp.fromMillis(now - 86_400_000)).limit(30).get();
  if (snap.empty) return '🔎 Son 24 saatte doğrulama bekleyen haber yok.';
  const lines = [`🔎 Doğrulama bekleyen / otomatik yayımlanmayan: ${snap.size}`];
  for (const d of snap.docs.slice(0, 15)) lines.push(`• ${san(d.get('title'), 80)} (${d.get('source') || '?'}) — ${d.get('reason') || ''}`);
  return lines.join('\n');
}

async function cmdKota(db, now) {
  const dayOf = (ms) => new Date(ms + 3 * 3_600_000).toISOString().slice(0, 10);
  const [u, ai, mk, soc] = await Promise.all([
    db.doc('notify_state/ai_usage').get(), db.doc('app_meta/ai').get(), db.doc('notify_state/make').get(), db.doc('app_meta/social').get(),
  ]);
  const usage = u.data() || {};
  const today = dayOf(now);
  const limit = Number((ai.data() || {}).daily_limit) || 400;
  const gem = usage.day === today ? usage : {};
  const gq = (usage.groq || {}).day === today ? usage.groq : {};
  const m = mk.data() || {};
  const cfg = soc.data() || {};
  const roles = Object.entries(gem.by_role || {}).sort((a, b) => b[1] - a[1]).map(([k, v]) => `${k}=${v}`).join(', ');
  return [
    `📊 Kota (${today})`,
    `X haber gönderisi: ${m.day === require('./make').dayKeyOf(now) ? m.count || 0 : 0} / ${Number(cfg.make_daily_cap) || 30}${cfg.dry_run ? ' (DENEME kipi)' : ''}${cfg.x_enabled === false ? ' (X KAPALI)' : ''}`,
    `Gemini: ${gem.count || 0} / ${limit} çağrı, ${gem.errors || 0} hata${usage.open_until && now < usage.open_until ? ' — devre kesici AÇIK' : ''}`,
    roles ? `  görevler: ${roles}` : '',
    `Groq: ${gq.count || 0} çağrı, ${gq.errors || 0} hata`,
  ].filter(Boolean).join('\n');
}

/** ACİL DURDUR: X kapatılır, deneme kipi açılır, bekleyen tüm onay taslakları iptal edilir. */
async function cmdAcilDurdur(db, now) {
  await db.doc('app_meta/social').set({ x_enabled: false, acil_durdur_at: now }, { merge: true });
  let n = 0;
  try {
    const snap = await db.collection('x_onay').where('status', '==', 'bekliyor').limit(100).get();
    for (const d of snap.docs) { await d.ref.set({ status: 'iptal', iptal_at: now, neden: 'acil durdurma' }, { merge: true }); n += 1; }
  } catch { /* liste okunamazsa X yine kapalı */ }
  return `🛑 ACİL DURDURMA: X paylaşımı KAPATILDI${n ? `, ${n} bekleyen onay iptal edildi` : ''}. Buffer'da önceden sıraya alınmış gönderi yoktur (hepsi anında gönderilir). Açmak: /x_ac`;
}

async function setFlag(db, patch, msg) {
  await db.doc('app_meta/social').set(patch, { merge: true });
  return msg;
}

/**
 * Tek güncellemeyi işler. Saf değil (Firestore okur/yazar) ama Telegram'a göndermez; cevap metnini döndürür.
 * @returns {Promise<{reply: string, chatId?: string, ignored?: string}>}
 */
async function handleUpdate(db, update, opts = {}) {
  const { now = Date.now() } = opts;
  const msg = update && update.message;
  if (!msg || !msg.chat) return { reply: '', ignored: 'mesaj değil' };
  const config = (await db.doc('app_meta/social').get()).data() || {};
  const owner = String(config.owner_chat_id || '');
  const chatId = String(msg.chat.id);
  if (!owner || chatId !== owner || msg.chat.type !== 'private') return { reply: '', ignored: 'yetkisiz sohbet' };

  // Aynı güncelleme bir kez (Telegram yeniden denemesi)
  const stRef = db.doc('notify_state/panel');
  const id = Number(update.update_id) || 0;
  const fresh = await db.runTransaction(async (tx) => {
    const st = (await tx.get(stRef)).data() || {};
    if (id && id <= (st.last_update_id || 0)) return false;
    tx.set(stRef, { last_update_id: id, last_at: now }, { merge: true });
    return true;
  });
  if (!fresh) return { reply: '', ignored: 'tekrar' };

  const c = parseCommand(msg.text);
  let reply;
  try {
    switch (c && c.cmd) {
      case 'durum': reply = await cmdDurum(db, now); break;
      case 'gundem': reply = await cmdGundem(db, now); break;
      case 'sondakika': reply = await require('./sondakika-temizle').elleKomut(db, c.arg, { now }); break;
      case 'sondakika_kaldir': reply = await require('./sondakika-temizle').elleKomut(db, c.arg, { kaldir: true, now }); break;
      case 'kaynaklar': reply = await cmdKaynaklar(db); break;
      case 'kuyruk': reply = await cmdKuyruk(db, now); break;
      case 'dizi_son': reply = await require('./dizi-onay').resendLast(db, { token: opts.token, chatId, fetchImpl: opts.fetchImpl, now }); break;
      case 'kalite': reply = await setFlag(db, { kalite_simdi: true }, '📋 Kalite raporu bir sonraki turda (en geç 5 dk) gelecek.'); break;
      case 'rapor': reply = await setFlag(db, { rapor_simdi: true }, '📊 Patron raporu bir sonraki turda (en geç 20 dk) gelecek.'); break;
      case 'kanal_kapat': reply = (await require('./kanal').setChannel(db, false)).text; break;
      case 'kanal_ac': reply = (await require('./kanal').setChannel(db, true)).text; break;
      case 'flood': reply = await setFlag(db, { flood_simdi: true }, '🧵 Günlük X dizisi taslağı bir sonraki turda (en geç 20 dk) gelecek. Sonunda "✅ X\'te paylaş" düğmesi olacak; basmazsanız yayınlanmaz.'); break;
      case 'gundem_rapor': reply = await setFlag(db, { gundem_rapor_simdi: true }, '🗞 Günlük gündem raporu bir sonraki turda (en geç 20 dk) gelecek.'); break;
      case 'performans': reply = await setFlag(db, { performans_test: true }, '📈 Haftalık X performansı bir sonraki turda (en geç 20 dk) gelecek.'); break;
      case 'hata': reply = await require('./ornek').hataKomut(db, c.arg, now); break;
      case 'ornekler': reply = await require('./ornek').orneklerText(db, now); break;
      case 'otomatik': reply = await require('./onay').otomatikKomut(db, c.arg); break;
      case 'otomatik_iptal': reply = await require('./onay').otomatikKomut(db, c.arg, { iptal: true }); break;
      case 'onaylar': reply = await require('./onay').pendingText(db, now); break;
      case 'onay_kapat': reply = await setFlag(db, { onay_seviyesi: 'kapali' }, '⏸ X onay sistemi KAPATILDI: hassas haberler de kurallarla otomatik gider. Açmak: /onay_ac'); break;
      case 'onay_ac': reply = await setFlag(db, { onay_seviyesi: 'seviye2' }, '✅ X onay sistemi AÇIK: hassas (Seviye 2) haberler önce size gelir.'); break;
      case 'takvim': reply = await require('./baglam').takvimText(db, now); break;
      case 'takvim_ekle': reply = await require('./baglam').takvimEkle(db, c.arg); break;
      case 'takvim_sil': reply = await require('./baglam').takvimSil(db, c.arg); break;
      case 'unvan': case 'unvanlar': reply = await require('./baglam').unvanKomut(db, c.arg); break;
      case 'yasaklar': reply = await require('./yasak').listText(db, now); break;
      case 'yasak_kaldir': reply = await require('./yasak').removeByIndex(db, c.arg, now); break;
      case 'gonderici_buffer': reply = await setFlag(db, { gonderici: 'buffer' }, '✅ X gönderimi: Buffer API (hata olursa Make yedeği).'); break;
      case 'gonderici_make': reply = await setFlag(db, { gonderici: 'make' }, '✅ X gönderimi: yalnız Make senaryosu.'); break;
      case 'esik': {
        const v = Number(String(c.arg || '').replace('%', ''));
        if (!c.arg) {
          const cur = ((await db.doc('app_meta/ai').get()).data() || {}).verify_min || require('./editor-ozet').VERIFY_DEFAULT;
          reply = `✅ Doğrulanmış akış eşiği: %${cur}. Değiştirmek: /esik 70 (50–95)`;
        } else if (!Number.isFinite(v) || v < 50 || v > 95) {
          reply = 'Eşik 50 ile 95 arasında olmalı. Örnek: /esik 70';
        } else {
          await db.doc('app_meta/ai').set({ verify_min: Math.round(v) }, { merge: true });
          reply = `✅ Doğrulanmış akış eşiği %${Math.round(v)} oldu. Bir sonraki turda (≤20 dk) akış buna göre güncellenir.`;
        }
        break;
      }
      case 'yz_groq': await db.doc('app_meta/ai').set({ primary: 'groq' }, { merge: true }); reply = '🤖 Yapay zekâ: Groq ANA, Gemini yedek.'; break;
      case 'yz_gemini': await db.doc('app_meta/ai').set({ primary: 'gemini' }, { merge: true }); reply = '🤖 Yapay zekâ: Gemini ANA, Groq yedek.'; break;
      case 'kota': reply = await cmdKota(db, now); break;
      case 'golge': reply = require('./puan').golgeOzet((await db.doc('notify_state/golge_puan').get()).data() || {}); break;
      case 'acil_durdur': reply = await cmdAcilDurdur(db, now); break;
      case 'dryrun': {
        const a = String(c.arg || '').toLowerCase();
        if (/^(ac|aç|on|1|evet)$/.test(a)) reply = await setFlag(db, { dry_run: true }, '🧪 Deneme kipi AÇIK: X\'e gönderilmez, metinler social_log\'a yazılır. Kapatmak: /dryrun kapat');
        else if (/^(kapat|off|0|hayir|hayır)$/.test(a)) reply = await setFlag(db, { dry_run: false }, '✅ Deneme kipi KAPALI: X paylaşımı normal.');
        else reply = `Deneme kipi şu an: ${config.dry_run ? 'AÇIK' : 'kapalı'}. Kullanım: /dryrun ac · /dryrun kapat`;
        break;
      }
      case 'x_ac': reply = await setFlag(db, { x_enabled: true }, '✅ X otomatik paylaşımı AÇILDI.'); break;
      case 'x_kapat': reply = await setFlag(db, { x_enabled: false }, '⏸ X otomatik paylaşımı KAPATILDI (akışlar ve analiz dahil). Açmak: /x_ac'); break;
      case 'akis_ac': reply = await setFlag(db, { send_akis: true }, '✅ X akışları AÇILDI.'); break;
      case 'akis_kapat': reply = await setFlag(db, { send_akis: false }, '⏸ X akışları KAPATILDI. Açmak: /akis_ac'); break;
      case 'start': case 'yardim': case 'help': default:
        reply = ['🤖 Haber Akışı yönetim paneli', ...COMMANDS.map(([k, d]) => `/${k} — ${d}`)].join('\n');
    }
  } catch (err) {
    reply = `Komut çalıştırılamadı: ${String(err.message).slice(0, 120)}`;
  }
  try {
    await db.collection('admin_log').add({ at: Timestamp.fromMillis(now), komut: c ? c.cmd : '(metin)', sonuc: reply.split('\n')[0].slice(0, 120) });
  } catch { /* kayıt yazılamazsa komut yine çalışmıştır */ }
  return { reply: fit(reply), chatId };
}

/** HTTP isteği (Cloud Functions onRequest) → doğrula, işle, cevapla. Telegram'a her zaman 200 döner (yeniden deneme olmasın). */
async function handleRequest(db, req, res, { token, fetchImpl = fetch } = {}) {
  if (req.method !== 'POST' || !token) { res.status(404).send(''); return; }
  if (req.get('X-Telegram-Bot-Api-Secret-Token') !== secretFor(token)) { res.status(403).send(''); return; }
  try {
    // Aşama 4: X onay düğmeleri
    if (req.body && req.body.callback_query) {
      await require('./onay').handleCallback(db, req.body.callback_query, { token, fetchImpl });
      res.status(200).send('ok');
      return;
    }
    const r = await handleUpdate(db, req.body || {}, { token, fetchImpl });
    if (r.reply) await require('./social').telegramSend(fetchImpl, token, r.chatId, r.reply, { html: false });
  } catch (err) {
    require('firebase-functions').logger.warn('Panel hatası', { error: err.message });
  }
  res.status(200).send('ok');
}

/** Webhook ve komut listesini kurar (app_meta/social.panel_kur=true iken bir kez). */
async function setupPanel(db, { token, projectId = process.env.GCLOUD_PROJECT, region = 'europe-west1', fetchImpl = fetch } = {}) {
  const ref = db.doc('app_meta/social');
  const cfg = (await ref.get()).data() || {};
  if (cfg.panel_kur !== true) return { status: 'bekle' };
  let status;
  try {
    if (!token) throw new Error('Telegram jetonu yok');
    const url = `https://${region}-${projectId}.cloudfunctions.net/telegramWebhook`;
    const call = async (method, body) => {
      const r = await fetchImpl(`https://api.telegram.org/bot${token}/${method}`, {
        method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify(body), signal: AbortSignal.timeout(15_000),
      });
      const b = await r.json().catch(() => ({}));
      if (!r.ok || b.ok === false) throw new Error(`${method}: ${b.description || r.status}`);
    };
    await call('setWebhook', { url, secret_token: secretFor(token), allowed_updates: ['message', 'callback_query'], drop_pending_updates: true });
    await call('setMyCommands', { commands: COMMANDS.map(([command, description]) => ({ command, description })), scope: { type: 'all_private_chats' } });
    status = 'kuruldu';
  } catch (err) {
    status = `hata: ${err.message}`;
  }
  await ref.set({ panel_kur: false, panel_status: status, panel_at: Timestamp.now() }, { merge: true });
  return { status };
}

/** 30 günden eski admin_log kayıtlarını siler. */
async function cleanupAdminLog(db, now = Date.now()) {
  const old = await db.collection('admin_log').where('at', '<', Timestamp.fromMillis(now - 30 * 86_400_000)).limit(200).get();
  if (old.empty) return 0;
  const b = db.batch();
  old.docs.forEach((d) => b.delete(d.ref));
  await b.commit();
  return old.size;
}

module.exports = { COMMANDS, secretFor, parseCommand, handleUpdate, handleRequest, setupPanel, cleanupAdminLog };
