'use strict';

/**
 * PATRON RAPORU — yalnızca sahibin Telegram özel sohbetine (app_meta/social.owner_chat_id); kanala gitmez, haber içermez.
 * Her gün `rapor_saat` (vars. 12) TSİ sonrası ilk turda; hemen göndermek için `rapor_simdi = true`.
 *
 *  📊 İstatistikler (son 24 saat): giren haber, bildirim, X ve Telegram paylaşımları, Make kredisi, Gemini kullanımı
 *  🛠 Teknik durum: kural tabanlı kontroller (🟢/🟡/🔴) — RSS, haber çekimi, Make/webhook, X akışları, Telegram,
 *     Gemini (kota/devre kesici), bildirim gönderimi, canlı skor, Firestore okuma
 *  🧠 Editör değerlendirmesi (Gemini): sorunlar + çözüm adımları + geliştirme önerileri (yedek: kural tabanlı liste)
 *  📝 Editör notu: kanallara giden/reddedilen sayıları, inisiyatif kararları
 *
 * Acil uyarı (runAlerts): her turda birkaç ucuz kontrol; 🔴 durumda 12:00'ı beklemeden yazar (aynı sorun 6 saatte bir).
 * Gemini'ye giden teknik veride webhook adresi, jeton ve anahtarlar maskelenir.
 */

const { Timestamp } = require('firebase-admin/firestore');

const TZ_OFFSET_MS = 3 * 3_600_000;
const WINDOW_MS = 24 * 3_600_000;
const TG_LIMIT = 4000;
const ALERT_REPEAT_MS = 6 * 3_600_000;

const local = (ms) => {
  const d = new Date(ms + TZ_OFFSET_MS);
  return { day: d.toISOString().slice(0, 10), hour: d.getUTCHours() };
};
const fmt = (n) => new Intl.NumberFormat('tr-TR').format(n || 0);
const toMs = (ts) => (ts && typeof ts.toMillis === 'function' ? ts.toMillis() : Number(ts) || 0);
const ago = (ms, now) => (ms ? `${Math.round((now - ms) / 60_000)} dk önce` : 'hiç');

/** Webhook adresi, jeton ve anahtar gibi gizli değerleri maskeler (Gemini'ye ve Telegram'a gitmeden önce). */
function mask(text) {
  return String(text || '')
    .replace(/https?:\/\/([^/\s]+)\/\S*/g, 'https://$1/…')
    .replace(/\b(bot)?\d{6,}:[A-Za-z0-9_-]{20,}\b/g, '[jeton]')
    .replace(/\bAIza[0-9A-Za-z_-]{20,}\b/g, '[anahtar]')
    .replace(/\b[A-Za-z0-9_-]{32,}\b/g, '[gizli]');
}

/** Rapor şimdi gitmeli mi? (saf fonksiyon) */
function reportDue({ now, state = {}, config = {} }) {
  if (config.rapor_enabled === false || !config.owner_chat_id) return false;
  if (config.rapor_simdi === true || config.patron_rapor_test === true) return true;
  const L = local(now);
  const hour = Number.isFinite(Number(config.rapor_saat)) ? Number(config.rapor_saat) : 12;
  return L.hour >= hour && state.last_day !== L.day;
}

/** Bildirim kayıtlarını sayar (saf fonksiyon). */
function countNotifications(docs) {
  let news = 0;
  let breaking = 0;
  let bulletin = 0;
  let sport = 0;
  for (const n of docs) {
    const topics = Array.isArray(n.topics) ? n.topics : [];
    if (n.type === 'article') {
      news += 1;
      if (topics.some((t) => /son-dakika/.test(t))) breaking += 1;
      if (topics.includes('bulletin')) bulletin += 1;
    } else sport += 1;
  }
  return { total: docs.length, news, breaking, bulletin, other: sport };
}

const LEVEL_ICON = { ok: '🟢', warn: '🟡', bad: '🔴' };

/**
 * Teknik kontroller (saf fonksiyon). Girdi: Firestore'dan toplanmış ham durum.
 * @returns {Array<{alan: string, durum: 'ok'|'warn'|'bad', detay: string, cozum?: string}>}
 */
function technicalChecks(s, now) {
  const out = [];
  const add = (alan, durum, detay, cozum = '') => out.push({ alan, durum, detay, ...(cozum ? { cozum } : {}) });

  // Haber çekimi
  const age = s.newestArticleMs ? (now - s.newestArticleMs) / 60_000 : Infinity;
  if (age > 120) add('Haber çekimi', 'bad', `son haber ${Number.isFinite(age) ? Math.round(age) + ' dk' : 'yok'} önce`, 'Firebase Console → Functions → fetchRssFeeds kayıtlarına bakın; gerekirse yeniden deploy.');
  else if (age > 60) add('Haber çekimi', 'warn', `son haber ${Math.round(age)} dk önce`, 'Gece saatlerinde normal olabilir; gündüz sürerse fetchRssFeeds kayıtlarına bakın.');
  else add('Haber çekimi', 'ok', `son haber ${Math.round(age)} dk önce, 24 saatte ${fmt(s.articles24h)} haber`);

  // RSS kaynakları
  const broken = (s.sources || []).filter((x) => x.active && (x.error_streak >= 3 || (x.last_error && x.stale)));
  const stale = (s.sources || []).filter((x) => x.active && x.stale && !broken.includes(x));
  if (broken.length) add('RSS kaynakları', 'bad', `${broken.length} kaynak hata veriyor: ${broken.slice(0, 5).map((x) => `${x.name} (${mask(x.last_error || 'hata')})`.slice(0, 80)).join('; ')}`, 'Kaynağın RSS adresi değişmiş olabilir: Actions → RSS Kaynak Kontrolü ile deneyin, çalışmıyorsa kaynağı kapatın (is_active: false).');
  else if (stale.length) add('RSS kaynakları', 'warn', `${stale.length} kaynak 6 saattir çekilmedi: ${stale.slice(0, 5).map((x) => x.name).join(', ')}`);
  else add('RSS kaynakları', 'ok', `${(s.sources || []).filter((x) => x.active).length} aktif kaynak sorunsuz`);

  // Make / webhook / X
  const mk = String(s.makeStatus || '');
  const xAd = s.makeKullanimda === false ? 'X paylaşımı (Buffer)' : 'Make / webhook (X)';
  if (s.makeErrors24h > 0 || /^hata/.test(mk)) add(xAd, 'bad', `24 saatte ${s.makeErrors24h} gönderim hatası. Son durum: ${mask(mk).slice(0, 140)}`, s.makeKullanimda === false ? 'Buffer bağlantısını (X kanalı) ve Buffer API anahtarını kontrol edin.' : 'Make → senaryo "Integration Webhooks, Google Sheets, Buffer" açık mı, Buffer bağlantısı geçerli mi kontrol edin.');
  else add(xAd, 'ok', `24 saatte ${fmt(s.xPosts24h)} X paylaşımı`);

  // X akışları
  const ak = String(s.akisStatus || '');
  if (s.sendAkis && /hata|yapay zekâ/.test(ak)) add('X akışları', 'warn', mask(ak).slice(0, 140), 'Gemini yanıt vermediyse akış o saat atlanır (yedek plan); sürerse Gemini durumuna bakın.');
  else add('X akışları', 'ok', s.sendAkis ? (ak ? mask(ak).slice(0, 100) : 'henüz akış yok') : 'kapalı (send_akis)');

  // Make kredisi
  const b = s.budget;
  if (s.makeKullanimda === false) add('Make kredisi', 'ok', 'kullanılmıyor: X gönderileri Buffer API ile gidiyor, Make kredisi harcanmıyor ve paylaşımları sınırlamıyor');
  else if (b) {
    const st = b.dailyPosts <= 0 ? 'bad' : b.dailyPosts < 3 ? 'warn' : 'ok';
    add('Make kredisi', st, `${b.used}/${b.limit} işlem, kalan ${b.remaining}, sıfırlanma ${b.resetDate} (${b.daysLeft} gün), son dakika/gündem için günlük hak ${b.dailyPosts}`,
      st === 'ok' ? '' : 'Kredi azaldı: make_daily_cap düşürülebilir ya da akış sayısı azaltılabilir.');
  }

  // Telegram kanalı
  if (s.tgErrors24h > 0) add('Telegram kanalı', 'warn', `24 saatte ${s.tgErrors24h} gönderim hatası`, 'Botun kanalda yönetici olduğunu ve "Mesaj gönder" yetkisini kontrol edin.');
  else add('Telegram kanalı', 'ok', `24 saatte ${fmt(s.tgPosts24h)} paylaşım`);

  // Gemini
  const u = s.aiUsage || {};
  const limit = s.aiLimit || 400;
  const count = u.day === local(now).day ? u.count || 0 : 0;
  if (u.open_until && now < u.open_until) add('Gemini (ücretsiz)', 'bad', `devre kesici açık (${Math.round((u.open_until - now) / 60_000)} dk daha). Son hata: ${mask(u.last_error).slice(0, 100)}`, 'Ücretsiz kota/sunucu hatası. Bu sürede kurallar çalışır; sık oluyorsa app_meta/ai.daily_limit düşürülebilir.');
  else if (count >= limit * 0.8) add('Gemini (ücretsiz)', 'warn', `bugün ${count}/${limit} istek (%${Math.round((count / limit) * 100)})`, 'Ücretsiz sınıra yaklaşıldı; düşük öncelikli görevler (Son Dakika sekmesi, kısa özetler) kurallara geçer.');
  else add('Gemini (ücretsiz)', 'ok', `bugün ${count}/${limit} istek, ${u.errors || 0} hata${s.aiLastError ? `; son hata: ${mask(s.aiLastError).slice(0, 80)}` : ''}`);

  // Bildirim gönderimi
  if (s.notifyFailed24h > 0) add('Uygulama bildirimi', 'warn', `24 saatte ${s.notifyFailed24h} gönderim hatası`, 'FCM hatası: Firebase Console → Cloud Messaging; APNs anahtarı (iOS) geçerli mi kontrol edin.');
  else add('Uygulama bildirimi', 'ok', `24 saatte ${fmt(s.notif.total)} bildirim`);

  // Canlı skor
  if (s.footballError) add('Canlı skor', 'warn', mask(s.footballError).slice(0, 120), 'Highlightly anahtarı/kotası: football_meta/state.last_error.');

  // Google Trends sinyali
  if (s.trendsError) add('Google Trends sinyali', 'warn', mask(s.trendsError).slice(0, 80), 'Yalnızca X editörüne sinyal; çalışmazsa editör sinyalsiz devam eder.');

  // Firestore okuma
  if ((s.readErrors || []).length) add('Firestore', 'warn', `rapor okuması sırasında ${s.readErrors.length} hata: ${s.readErrors.slice(0, 2).join('; ')}`, 'Dizin eksikse hata mesajındaki bağlantıdan oluşturun.');
  return out;
}

/** Editör günlüğü özeti (saf fonksiyon). */
function editorNote(logs) {
  const by = {};
  let initiative = 0;
  const rejected = [];
  for (const l of logs) {
    const k = l.kanal || '?';
    by[k] = by[k] || { gönder: 0, reddet: 0, diğer: 0 };
    if (l.karar === 'gönder') by[k].gönder += 1;
    else if (l.karar === 'reddet') { by[k].reddet += 1; if (rejected.length < 3) rejected.push(`${k}: "${require('./guard').sanitize(l.baslik, 50)}" — ${require('./guard').sanitize(l.neden, 80)}`); } else by[k].diğer += 1;
    if (l.inisiyatif) initiative += 1;
  }
  return { by, initiative, rejected };
}

function assessmentPrompt(summary, weekTitles = null) {
  const poll = Array.isArray(weekTitles) && weekTitles.length ? [
    '',
    'HAFTALIK ANKET ÖNERİSİ: Aşağıdaki, geçen hafta kanallarda paylaşılan başlıklardan X hesabı için 2 anket öner.',
    'Tarafsız, siyasi kutuplaştırmayan, geniş kesimi ilgilendiren (ekonomi, yaşam, teknoloji, spor) sorular; 2–4 seçenek,',
    'her seçenek en fazla 25 karakter. Patron anketi elle paylaşacak.',
    JSON.stringify(weekTitles.slice(0, 40)),
  ] : [];
  return [
    require('./editor').preamble(),
    'GÖREV: PATRONA TEKNİK DURUM RAPORU. Haber değil; uygulama, X otomasyonu, Make senaryosu, webhook, RSS, Firestore,',
    'Gemini ve bildirim altyapısının durumu. Aşağıdaki ölçümleri değerlendir.',
    '- Çözülmesi gereken sorunları önceliğe göre yaz; her biri için patronun yapacağı somut adımı ver.',
    '- kategori_ornekleri: her kategoriye giren kaynak ve örnek başlıklar. Bir kaynağın başlıklarının ÇOĞU kategorisiyle',
    '  açıkça uyuşmuyorsa sorun olarak yaz ve KANIT ver: kategori adı, kaynak adı ve verideki 2 örnek başlık (aynen).',
    '  Verilerde olmayan bir uyumsuzluğu ASLA yazma. Tek tük sapmaları yazma.',
    '- X akış durumundaki "atlanan N": yapay zekânın daha önce paylaşılmış ve yeni gelişmesi olmayan konuları tekrar',
    '  yazmamasıdır (tasarım gereği, tekrar önleme). Bunu sorun ya da öneri konusu yapma.',
    '- 0–3 teknik geliştirme önerisi ver; her öneri ölçümlerdeki somut bir sayıya dayanmalı. Şunları önerme:',
    '  make_kredi "kullanılmıyor" ise Make ile ilgili öneri; gemini.yuzde 80\'in altındaysa kota/önbellek önerisi;',
    '  zaten var olan bir aracı (kategori denetimi, kalite raporu, bildirim teşhisi) yeniden yapmayı. Gerek yoksa öneri yazma.',
    '- Sorun yoksa uydurma; "sorun yok" de. Kısa ve net yaz, Türkçe.',
    '',
    'ÖLÇÜMLER (JSON):',
    mask(JSON.stringify(summary)),
    '',
    ...poll,
    '',
    'Yalnızca JSON: {"degerlendirme":"tek cümle genel durum","sorunlar":[{"oncelik":"yüksek|orta|düşük","sorun":"...","cozum":"..."}],"oneriler":["..."]'
      + (poll.length ? ',"anketler":[{"soru":"...","secenekler":["...","..."]}]' : '') + '}',
  ].join('\n');
}

function parseAssessment(text) {
  try {
    const s = String(text || '').replace(/```(?:json)?/gi, '');
    const o = JSON.parse(s.slice(s.indexOf('{'), s.lastIndexOf('}') + 1));
    return {
      degerlendirme: String(o.degerlendirme || '').slice(0, 300),
      sorunlar: (Array.isArray(o.sorunlar) ? o.sorunlar : []).slice(0, 6),
      oneriler: (Array.isArray(o.oneriler) ? o.oneriler : []).slice(0, 3).map(String),
      anketler: (Array.isArray(o.anketler) ? o.anketler : []).slice(0, 2)
        .filter((a) => a && a.soru && Array.isArray(a.secenekler) && a.secenekler.length >= 2)
        .map((a) => ({ soru: String(a.soru).slice(0, 200), secenekler: a.secenekler.slice(0, 4).map((x) => String(x).slice(0, 25)) })),
    };
  } catch {
    return null;
  }
}

/** Telegram metni (saf fonksiyon, düz metin). */
function reportText({ now, stats, checks, assessment, note, aiError = '' }) {
  const when = new Intl.DateTimeFormat('tr-TR', { timeZone: 'Europe/Istanbul', dateStyle: 'long', timeStyle: 'short' }).format(new Date(now));
  const b = stats.budget;
  const lines = [
    `📊 Haber Akışı — patron raporu (${when})`,
    '(son 24 saat)',
    '',
    `📥 Giren haber: ${fmt(stats.articles24h)}${stats.topCats.length ? ` — ${stats.topCats.map((c) => `${c.name} ${fmt(c.count)}`).join(', ')}` : ''}`,
    `🔔 Uygulama bildirimi: ${fmt(stats.notif.total)} (haber ${fmt(stats.notif.news)}: son dakika ${fmt(stats.notif.breaking)}, bülten ${fmt(stats.notif.bulletin)}; maç/diğer ${fmt(stats.notif.other)})`,
    `𝕏 X paylaşımı: ${fmt(stats.xPosts24h)} (akış ${fmt(stats.xAkis24h)})`,
    `✈️ Telegram kanalı: ${fmt(stats.tgPosts24h)} paylaşım`,
    stats.makeKullanimda === false ? '💳 Make: kullanılmıyor (X Buffer ile)' : b ? `💳 Make kredisi: ${b.used}/${b.limit} (kalan ${b.remaining}, sıfırlanma ${b.resetDate}, bugün hak ${b.dailyPosts})` : '💳 Make kredisi: bilgi yok',
    `🤖 Gemini: bugün ${fmt(stats.aiCount)}/${fmt(stats.aiLimit)} istek (ücretsiz sürüm)`,
    '',
    '🛠 Teknik durum',
    ...checks.map((c) => `${LEVEL_ICON[c.durum]} ${c.alan}: ${c.detay}`),
  ];
  const fixes = checks.filter((c) => c.durum !== 'ok' && c.cozum);
  lines.push('', '🧠 Editör değerlendirmesi');
  if (assessment) {
    if (assessment.degerlendirme) lines.push(assessment.degerlendirme);
    for (const s of assessment.sorunlar) lines.push(`• [${s.oncelik || '-'}] ${s.sorun} → ${s.cozum}`);
    if (assessment.oneriler.length) {
      lines.push('', '💡 Geliştirme önerileri');
      for (const o of assessment.oneriler) lines.push(`• ${o}`);
    }
    if ((assessment.anketler || []).length) {
      lines.push('', '🗳 Haftalık X anket önerileri (elle paylaşın)');
      for (const a of assessment.anketler) lines.push(`• ${a.soru} — ${a.secenekler.join(' / ')}`);
    }
  } else {
    lines.push(`(Gemini yanıt vermedi${aiError ? `: ${mask(aiError).slice(0, 80)}` : ''} — kural tabanlı liste)`);
    if (fixes.length) for (const c of fixes) lines.push(`• ${c.alan} → ${c.cozum}`);
    else lines.push('• Çözülmesi gereken sorun görünmüyor.');
  }
  const v = stats.verify || [];
  lines.push('', `🔎 Doğrulama bekleyen / yayımlanmayan (24 saat): ${v.length}`);
  for (const x of v.slice(0, 3)) lines.push(`• ${require('./guard').sanitize(x.title, 70)} (${x.source}) — ${x.reason}`);
  lines.push('', '📝 Editör notu');
  const kanallar = Object.entries(note.by);
  if (kanallar.length) {
    for (const [k, v] of kanallar) lines.push(`• ${k}: ${v.gönder} gönder, ${v.reddet} reddet${v.diğer ? `, ${v.diğer} diğer` : ''}`);
    if (note.initiative) lines.push(`• İnisiyatif kararı: ${note.initiative}`);
    for (const r of note.rejected) lines.push(`• Reddedilen: ${r}`);
  } else lines.push('• Kayıtlı editör kararı yok.');
  let text = lines.join('\n');
  if (text.length > TG_LIMIT) text = `${text.slice(0, TG_LIMIT - 1)}…`;
  return text;
}

/** Firestore'dan ham durumu toplar. Her okuma ayrı korunur; hata rapora "Firestore" kontrolü olarak düşer. */
async function collectState(db, now, config) {
  const since = Timestamp.fromMillis(now - WINDOW_MS);
  const readErrors = [];
  const safe = async (label, fn, fallback) => {
    try { return await fn(); } catch (err) { readErrors.push(`${label}: ${String(err.message).slice(0, 60)}`); return fallback; }
  };
  const empty = { docs: [] };
  const [artSnap, notifSnap, catSnap, logSnap, edSnap, srcSnap, newest, aiUsage, aiCfg, health, football, trends] = await Promise.all([
    safe('articles', () => db.collection('articles').where('created_at', '>=', since).select('category_id', 'title', 'source_name').limit(5000).get(), empty),
    safe('notifications', () => db.collection('notifications').where('sent_at', '>=', since).select('type', 'topics').limit(5000).get(), empty),
    safe('categories', () => db.collection('categories').get(), empty),
    safe('social_log', () => db.collection('social_log').where('at', '>=', since).limit(500).get(), empty),
    safe('editor_log', () => db.collection('editor_log').where('at', '>=', since).limit(500).get(), empty),
    safe('sources', () => db.collection('sources').get(), empty),
    safe('son haber', () => db.collection('articles').orderBy('created_at', 'desc').limit(1).get(), empty),
    safe('ai_usage', async () => (await db.doc('notify_state/ai_usage').get()).data() || {}, {}),
    safe('app_meta/ai', async () => (await db.doc('app_meta/ai').get()).data() || {}, {}),
    safe('health', async () => (await db.doc('notify_state/health').get()).data() || {}, {}),
    safe('football', async () => (await db.doc('football_meta/state').get()).data() || {}, {}),
    safe('trends', async () => (await db.doc('notify_state/trends').get()).data() || {}, {}),
  ]);
  const verifySnap = await safe('verify_queue', () => db.collection('verify_queue').where('at', '>=', since).limit(50).get(), empty);
  const names = Object.fromEntries(catSnap.docs.map((d) => [d.id, d.get('name') || d.id]));
  const catCount = {};
  const catSamples = {};
  for (const d of artSnap.docs) {
    const c = d.get('category_id');
    const id = c && c.id ? c.id : String(c || 'diger');
    catCount[id] = (catCount[id] || 0) + 1;
    // Kategori eşleşme denetimi için kategori başına kaynak ve örnek başlık (en fazla 3)
    const smp = catSamples[id] || (catSamples[id] = []);
    if (smp.length < 3 && id !== 'son-dakika') smp.push(`${d.get('source_name') || '?'}: ${require('./guard').sanitize(d.get('title'), 80)}`);
  }
  const logs = logSnap.docs.map((d) => d.data()).filter((x) => !x.dry_run);
  const mk = logs.filter((x) => x.make);
  const tg = logs.filter((x) => !x.make);
  let budget = null;
  try { budget = await require('./make-budget').loadBudget(db, config, now); } catch (err) { readErrors.push(`make_budget: ${err.message}`); }
  const newestDoc = newest.docs[0];
  return {
    articles24h: artSnap.docs.length,
    catSamples: Object.fromEntries(Object.entries(catSamples).map(([id, v]) => [names[id] || id, v])),
    topCats: Object.entries(catCount).sort((a, b) => b[1] - a[1]).slice(0, 5).map(([id, count]) => ({ name: names[id] || id, count })),
    notif: countNotifications(notifSnap.docs.map((d) => ({ type: d.get('type'), topics: d.get('topics') }))),
    xPosts24h: mk.filter((x) => !x.errors).length,
    xAkis24h: mk.filter((x) => !x.errors && x.tur === 'akis').length,
    makeErrors24h: mk.filter((x) => x.errors).length,
    tgPosts24h: tg.filter((x) => !x.errors).length,
    tgErrors24h: tg.filter((x) => x.errors).length,
    makeStatus: config.make_status || '',
    akisStatus: config.akis_status || '',
    sendAkis: config.send_akis === true,
    // X Buffer API ile gidiyor; Make yalnız gonderici=make ya da make_yedek açıkken kredi harcar (30 Aralık)
    makeKullanimda: config.gonderici === 'make' || config.make_yedek === true,
    budget,
    sources: srcSnap.docs.map((d) => {
      const x = d.data();
      const fetched = toMs(x.last_fetched_at);
      return { name: x.source_name || d.id, active: x.is_active !== false, last_error: x.last_error || '', error_streak: x.error_streak || 0, stale: !fetched || now - fetched > 6 * 3_600_000 };
    }),
    newestArticleMs: newestDoc ? toMs(newestDoc.get('created_at')) : 0,
    aiUsage,
    aiLimit: Number(aiCfg.daily_limit) || 400,
    aiCount: aiUsage.day === local(now).day ? aiUsage.count || 0 : 0,
    aiLastError: aiCfg.last_error || '',
    notifyFailed24h: health.notify_failed_day === local(now).day ? health.notify_failed || 0 : 0,
    footballError: football.last_error || '',
    trendsError: trends.error || '',
    editorLogs: edSnap.docs.map((d) => d.data()),
    verify: verifySnap.docs.map((d) => ({ title: d.get('title') || '', source: d.get('source') || '', reason: d.get('reason') || '' })),
    readErrors,
  };
}

/**
 * Bir tur: rapor zamanıysa hazırlar ve sahibin Telegram sohbetine gönderir.
 * @returns {Promise<{status: string, text?: string}>}
 */
async function runRapor(db, { now = Date.now(), token = '', fetchImpl = fetch, generate, config: cfgIn } = {}) {
  const cfgRef = db.doc('app_meta/social');
  const config = cfgIn || (await cfgRef.get()).data() || {};
  const stateRef = db.doc('notify_state/rapor');
  const state = (await stateRef.get()).data() || {};
  if (!reportDue({ now, state, config })) return { status: 'bekle' };
  if (!token) return { status: 'telegram jetonu yok' };

  const s = await collectState(db, now, config);
  const checks = technicalChecks(s, now);
  const note = editorNote(s.editorLogs);
  const summary = {
    istatistik: { haber: s.articles24h, bildirim: s.notif, x: s.xPosts24h, x_akis: s.xAkis24h, telegram: s.tgPosts24h, make_kredi: s.makeKullanimda === false ? 'kullanılmıyor (X Buffer API ile gidiyor; Make önerisi verme)' : s.budget, gemini: { bugun: s.aiCount, sinir: s.aiLimit, yuzde: s.aiLimit ? Math.round((s.aiCount / s.aiLimit) * 100) : null } },
    kontroller: checks,
    editor: note,
    kategori_ornekleri: s.catSamples,
  };
  const gem = require('./gemini');
  const gen = generate || (async (p) => gem.generate(p, { config: await gem.loadAiConfig(db), fetchImpl, maxOutputTokens: 4096, timeoutMs: 60_000, json: true, db, role: 'rapor', now }));
  // Pazartesi: geçen haftanın paylaşılan başlıklarından anket önerisi
  let weekTitles = null;
  if (new Date(now + TZ_OFFSET_MS).getUTCDay() === 1) {
    try {
      const wk = await db.collection('editor_log').where('at', '>=', Timestamp.fromMillis(now - 7 * 86_400_000)).limit(300).get();
      weekTitles = [...new Set(wk.docs.map((d) => d.data()).filter((l) => l.karar === 'gönder' && l.baslik).map((l) => require('./guard').sanitize(l.baslik, 120)))];
    } catch { weekTitles = null; }
  }
  const r = await gen(assessmentPrompt(summary, weekTitles));
  const assessment = r.text ? parseAssessment(r.text) : null;
  const text = reportText({ now, stats: s, checks, assessment, note, aiError: r.error || '' });

  const { telegramSend } = require('./social');
  let status;
  try {
    await telegramSend(fetchImpl, token, config.owner_chat_id, text, { html: false });
    status = 'gönderildi';
    // Elle (rapor_simdi) gönderim günlük 12:00 raporunu engellemez.
    if (config.rapor_simdi !== true && config.patron_rapor_test !== true) await stateRef.set({ last_day: local(now).day, last_at: now }, { merge: true });
  } catch (err) {
    status = `hata: ${err.message}`;
  }
  await cfgRef.set({
    rapor_status: `${status} (${s.articles24h} haber, ${s.notif.total} bildirim, ${checks.filter((c) => c.durum !== 'ok').length} uyarı)`,
    rapor_run_at: Timestamp.fromMillis(now),
    ...(config.rapor_simdi === true ? { rapor_simdi: false } : {}),
    ...(config.patron_rapor_test === true ? { patron_rapor_test: false } : {}),
  }, { merge: true });
  // 7 günden eski editör günlüğü silinir
  try {
    const old = await db.collection('editor_log').where('at', '<', Timestamp.fromMillis(now - 7 * 86_400_000)).limit(300).get();
    if (!old.empty) { const b = db.batch(); old.docs.forEach((d) => b.delete(d.ref)); await b.commit(); }
  } catch { /* önemli değil */ }
  return { status, text };
}

/** Acil uyarılar (her tur, ucuz): 🔴 durumda hemen yazar; aynı sorun için 6 saatte bir. (saf karar fonksiyonu) */
function pickAlerts(s, now, sent = {}) {
  const out = [];
  const add = (key, text) => { if (!sent[key] || now - sent[key] >= ALERT_REPEAT_MS) out.push({ key, text }); };
  const age = s.newestArticleMs ? (now - s.newestArticleMs) / 60_000 : Infinity;
  const hour = local(now).hour;
  if (age > 120 && hour >= 8) add('cekim', `🚨 Haber çekimi durmuş görünüyor: son haber ${Number.isFinite(age) ? Math.round(age) + ' dk' : 'hiç yok'} önce. Firebase → Functions → fetchRssFeeds kayıtlarına bakın.`);
  if (/^hata/.test(String(s.makeStatus || ''))) add('make', `🚨 Make/X gönderimi hata veriyor: ${mask(s.makeStatus).slice(0, 160)}. Make senaryosunun açık olduğunu kontrol edin.`);
  const u = s.aiUsage || {};
  if (u.open_until && now < u.open_until) add('gemini', `⚠️ Gemini (ücretsiz) art arda hata verdi, ${u.open_why === 'yoğunluk' ? '15 dk' : '1 saat'} dinlendiriliyor; bu sürede kurallar çalışıyor. Son hata: ${mask(u.last_error).slice(0, 100)}`);
  if (s.makeKullanimda !== false && s.budget && s.budget.dailyPosts <= 0) add('kredi', `⚠️ Make kredisi azaldı: ${s.budget.used}/${s.budget.limit}. Son dakika/gündem paylaşımları ${s.budget.resetDate} tarihine kadar durduruldu; akışlar sürüyor.`);
  return out;
}

async function runAlerts(db, { now = Date.now(), token = '', fetchImpl = fetch } = {}) {
  const config = (await db.doc('app_meta/social').get()).data() || {};
  if (!token || !config.owner_chat_id || config.uyari_enabled === false) return { status: 'kapalı' };
  const ref = db.doc('notify_state/alerts');
  const sent = (await ref.get()).data() || {};
  const newest = await db.collection('articles').orderBy('created_at', 'desc').limit(1).get().catch(() => ({ docs: [] }));
  let budget = null;
  try { budget = await require('./make-budget').loadBudget(db, config, now); } catch { /* yok */ }
  const s = {
    newestArticleMs: newest.docs[0] ? toMs(newest.docs[0].get('created_at')) : 0,
    makeStatus: config.make_status || '',
    aiUsage: (await db.doc('notify_state/ai_usage').get()).data() || {},
    makeKullanimda: config.gonderici === 'make' || config.make_yedek === true,
    budget,
  };
  const alerts = pickAlerts(s, now, sent);
  if (!alerts.length) return { status: 'sorun yok' };
  const { telegramSend } = require('./social');
  const done = {};
  for (const a of alerts) {
    try {
      await telegramSend(fetchImpl, token, config.owner_chat_id, a.text, { html: false });
      done[a.key] = now;
    } catch { /* sonraki turda yeniden */ }
  }
  if (Object.keys(done).length) await ref.set(done, { merge: true });
  return { status: 'uyarı', sent: Object.keys(done) };
}

module.exports = {
  mask, reportDue, countNotifications, technicalChecks, editorNote, assessmentPrompt, parseAssessment, reportText,
  runRapor, pickAlerts, runAlerts, collectState,
};
