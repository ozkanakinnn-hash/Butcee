'use strict';

/**
 * Haber Akışı — Cloud Functions (Firebase Blaze planı)
 *
 *  fetchRssFeeds     : 5 dakikada bir haber çekimi + bildirimler, ardından piyasa verisi ve bakım işleri
 *  sonDakikaNobeti   : dakikada bir hızlı kaynaklar; acil haber ana turu beklemez
 *  cleanupOldArticles: her gece 04:00'te 30 günden eski haberleri siler
 *  briefingTick      : bülten saatlerinde 10 dk'da bir; o dilimin gündemi yazılmadıysa üretir ve bildirimi gönderir
 *  footballTick      : dakikada bir canlı skor turu (maç yoksa API isteği yapmadan saniyeler içinde biter)
 *
 * Dağıtım (Cloud Shell): docs/FIREBASE_TASIMA.md
 * Gizli değerler (Secret Manager): HIGHLIGHTLY_API_KEY (ücretsiz canlı skor, öncelikli) ve FOOTBALL_API_KEY
 * (API-Football, ücretli plan). Kullanılmayana `-` girilir: `firebase functions:secrets:set <AD>`
 */

const { initializeApp } = require('firebase-admin/app');
const { getFirestore } = require('firebase-admin/firestore');
const { getMessaging } = require('firebase-admin/messaging');
const { onSchedule } = require('firebase-functions/v2/scheduler');
const { onRequest } = require('firebase-functions/v2/https');
const { runSocial } = require('./src/social');
const { setGlobalOptions } = require('firebase-functions/v2');
const { defineSecret } = require('firebase-functions/params');
const { logger } = require('firebase-functions');
const { ingestAllSources, deleteOldArticles } = require('./src/ingest');
const { runMaintenance } = require('./src/maintenance');
const { updateMarket } = require('./src/market');
const { ApiFootball } = require('./src/football');
const { Highlightly } = require('./src/football-highlightly');
const { tick } = require('./src/football-job');

initializeApp();

// Aynı görev üst üste binmesin (maxInstances 1); bölge Firestore'dan bağımsız seçilebilir.
setGlobalOptions({ region: 'europe-west1', maxInstances: 1 });

const FOOTBALL_API_KEY = defineSecret('FOOTBALL_API_KEY');
// Ücretsiz canlı skor: Highlightly (Basic plan, günde 100 istek). Tanımlıysa API-Football yerine kullanılır.
const HIGHLIGHTLY_API_KEY = defineSecret('HIGHLIGHTLY_API_KEY');
// Telegram kanalı için bot jetonu (BotFather). Yoksa kurulumda "-" girilir; paylaşım o zaman hiçbir şey yapmaz.
const TELEGRAM_BOT_TOKEN = defineSecret('TELEGRAM_BOT_TOKEN');
// Bülten AI özeti (Gemini). Model `app_meta/ai.model` belgesinden değiştirilir; anahtar yoksa özet atlanır.
const GEMINI_API_KEY = defineSecret('GEMINI_API_KEY');
// Groq (ücretsiz): Gemini yanıt veremeyince yedek. Kurulum: firebase functions:secrets:set GROQ_API_KEY
const GROQ_API_KEY = defineSecret('GROQ_API_KEY');
// Pixabay (ücretsiz, gerçek stok fotoğraf): doğrulanmış olay görselleri. Kurulum: firebase functions:secrets:set PIXABAY_API_KEY
const PIXABAY_API_KEY = defineSecret('PIXABAY_API_KEY');
// Faz 4: X performans ölçümü (Buffer kişisel API anahtarı, yalnız okuma). Yoksa "-" girilir; haftalık rapor atlanır.
const BUFFER_API_KEY = defineSecret('BUFFER_API_KEY');
// Only hybrid-editor callers; mode/budget/deadline still gate every call.
const OPENAI_API_KEY = defineSecret('OPENAI_API_KEY');
const usable = (k) => Boolean(k && k.trim() && k.trim() !== '-');

exports.fetchRssFeeds = onSchedule(
  {
    // Aralık 2026: 5 dakikada bir (son dakika ve olağanüstü olaylar X'e ve uygulamaya hızlı düşsün). Ağır/acil olmayan
    // işler (bakım) eskisi gibi 20 dakikada bir çalışır (yavasTur). Piyasa ve fiyat alarmı her turda.
    schedule: 'every 5 minutes',
    timeZone: 'Europe/Istanbul',
    timeoutSeconds: 540, // dizi + yapay zekâ yedek modelleri turu 300 sn'yi aşmasın (haber çekimi kesilmesin)
    memory: '512MiB',
    retryCount: 0, // bir sonraki çalışma zaten 5 dk sonra
    secrets: [TELEGRAM_BOT_TOKEN, GEMINI_API_KEY, GROQ_API_KEY, PIXABAY_API_KEY, BUFFER_API_KEY, OPENAI_API_KEY],
  },
  async () => {
    const r = await require('./src/son-dakika-nobeti').anaTur(getFirestore(), haberTuru);
    if (r.status !== 'tamam') logger.warn('Haber turu atlandı', r);
  }
);

/** 5 dakikalık ana haber turu (haber_tur kilidiyle çalışır; dakikalık nöbetle aynı anda çalışmaz). */
async function haberTuru() {
    const db = getFirestore();
    const yavasTur = new Date().getUTCMinutes() % 20 < 5; // 20 dakikada bir: :00, :20, :40 turları
    // Aşama 5: X gönderimi önce Buffer API (anahtar varsa), hata olursa Make
    { const k = BUFFER_API_KEY.value(); require('./src/x-gonder').setKey(usable(k) ? k : ''); }
    try { await require('./src/x-gonder').kesif(db); } catch (err) { logger.warn('Buffer keşif hatası', { error: err.message }); }
    // Gemini: anahtarın erişebildiği modeller günde bir kez listelenir → yoğunluk/kota anında ek yedek modeller (kota harcamaz)
    try {
      const dm = await require('./src/gemini').discoverModels(db);
      if (dm.status === 'tamam') logger.info('Gemini modelleri', { count: dm.count, extras: dm.extras });
      else if (dm.status === 'hata') logger.warn('Gemini model listesi alınamadı', { error: dm.error });
    } catch (err) { logger.warn('Gemini model keşfi hatası', { error: err.message }); }
    // Groq yedeği: günde bir kez bağlantı denetimi + model listesi (durum raporunda "Groq: bağlandı")
    try {
      const gq = await require('./src/groq').checkGroq(db);
      if (gq.status !== 'güncel') logger.info('Groq denetimi', gq);
    } catch (err) { logger.warn('Groq denetimi hatası', { error: err.message }); }
    // Etkin yayın yasakları önce yüklenir: bu turdaki bildirim/paylaşım kararları yasaklı olayı atlar
    try { await require('./src/yasak').loadActive(db); } catch (err) { logger.warn('Yasak listesi okunamadı', { error: err.message }); }
    const ingest = await ingestAllSources(db);
    try {
      // Yeni yayın yasağı duyurusu → ilgili haber/bildirim/Telegram silinir, sahibe bildirim (src/yasak.js)
      const token = TELEGRAM_BOT_TOKEN.value();
      const key = BUFFER_API_KEY.value();
      const y = await require('./src/yasak').runYasak(db, { token: usable(token) ? token.trim() : '', bufferKey: usable(key) ? key.trim() : '' });
      if (y.status !== 'yok') logger.warn('Yayın yasağı', y);
    } catch (err) {
      logger.warn('Yayın yasağı denetimi hatası', { error: err.message });
    }
    try {
      // Son Dakika sekmesi editörü (Gemini): son dakika niteliği olmayanları sekmeden çıkarır; yedek: değişiklik yok
      const { curateBreaking } = require('./src/sondakika');
      const sd = await curateBreaking(db, (ingest && ingest.results) || []);
      if (sd.status !== 'aday yok') logger.info('Son Dakika sekmesi', sd);
    } catch (err) {
      logger.warn('Son Dakika sekmesi hatası', { error: err.message });
    }
    try { await require('./src/ilk-bilgi').runIlkBilgi(db); } catch (err) { logger.warn('İlk bilgi hatası', { error: err.message }); }
    // Ek işler: hata verirlerse haber çekimi başarısız sayılmasın.
    // Uygulamada boş kategori sekmesi gösterilmesin: son 3 günde doğrulanmış olayı olan kategoriler (app_config/kategoriler)
    if (yavasTur) try { const kd = await require('./src/kategori-durum').runKategoriDurum(db); logger.info('Dolu kategoriler', kd); } catch (err) { logger.warn('Dolu kategoriler', { error: err.message }); }
    // Son Dakika sekmesi: 3 saatten eski / sıradan haberler Gündem'e taşınır (her turda; hafif sorgu)
    try {
      const soc = (await db.doc('app_meta/social').get()).data() || {};
      if (soc.son_dakika_temizle !== false) { const t = await require('./src/sondakika-temizle').runSonDakikaTemizle(db, { token: usable(TELEGRAM_BOT_TOKEN.value()) ? TELEGRAM_BOT_TOKEN.value().trim() : '' }); if (t.tasinan || t.yukselen || t.isaretKalkan || t.alarm) logger.info('Son dakika masası', t); }
    } catch (err) { logger.warn('Son dakika temizliği', { error: err.message }); }
    if (yavasTur) try { await require('./src/x-gonder').eskiKayitlariSil(db); } catch (err) { logger.warn('Yayın kaydı temizliği', { error: err.message }); }
    if (yavasTur) try {
      logger.info('Bakım', await runMaintenance(db));
    } catch (err) {
      logger.warn('Bakım hatası', { error: err.message });
    }
    try {
      // Piyasa her turda (5 dk): anlık piyasa alarmı (sert hareket/rekor → X) için güncel veri
      logger.info('Piyasa', await updateMarket(db));
    } catch (err) {
      logger.warn('Piyasa hatası', { error: err.message });
    }
    // Yayın kilidi: tur 9 dk'ya kadar sürebilir, bir sonraki tur başlamış olabilir. X'e gönderen adımlar yalnız kilidi
    // alan turda çalışır (aynı haber iki kez gitmesin). Kilit alınamazsa bu turda X adımları atlanır.
    const kilit = require('./src/kilit');
    const kilitSahibi = kilit.newOwner();
    let xKilit = false;
    try { xKilit = await kilit.acquire(db, 'x_yayin', { owner: kilitSahibi }); } catch (err) { logger.warn('Yayın kilidi alınamadı', { error: err.message }); }
    if (!xKilit) logger.warn('Yayın kilidi başka turda: bu turda X adımları atlandı');
    if (xKilit) try {
      const pa = await require('./src/x-piyasa').runMarketAlarm(db);
      if (!['yok', 'gece', 'kapalı'].includes(pa.status)) logger.info('Piyasa alarmı (X)', pa);
    } catch (err) {
      logger.warn('Piyasa alarmı hatası', { error: err.message });
    }
    if (xKilit) try {
      // Resmi Gazete: 07:30 TSİ sonrası günün fihristi; haber niteliğindeki kararlar X'e (günde en çok 3)
      const rgz = await require('./src/resmi-gazete').runResmiGazete(db);
      if (!['bekle', 'kapalı', 'X kapalı'].includes(rgz.status)) logger.info('Resmi Gazete', rgz);
    } catch (err) {
      logger.warn('Resmi Gazete hatası', { error: err.message });
    }
    try {
      const fa = await require('./src/fiyat-alarm').runAlarms(db, getMessaging());
      if (fa.sent || fa.removed) logger.info('Fiyat alarmı', fa);
    } catch (err) {
      logger.warn('Fiyat alarmı hatası', { error: err.message });
    }
    if (xKilit) try {
      const token = TELEGRAM_BOT_TOKEN.value();
      const r = await runSocial(db, { token: usable(token) ? token.trim() : '' });
      if (r.status !== 'kapalı' && r.status !== 'bekle') logger.info('Sosyal paylaşım', r);
    } catch (err) {
      logger.warn('Sosyal paylaşım hatası', { error: err.message });
    }
    if (xKilit) try {
      const { runMake } = require('./src/make');
      const token = TELEGRAM_BOT_TOKEN.value();
      const m = await runMake(db, { token: usable(token) ? token.trim() : '' });
      if (!['kapalı', 'bekle', 'make kapalı'].includes(m.status)) logger.info('Make', m);
    } catch (err) {
      logger.warn('Make hatası', { error: err.message });
    }
    if (xKilit) try {
      // X akışları: hafta içi 07:30/12:30/18:30/23:30, hafta sonu 20:30 (app_meta/social.send_akis ile açılır)
      const { runAkis } = require('./src/akis');
      const a = await runAkis(db);
      if (!['kapalı', 'bekle', 'make kapalı'].includes(a.status)) logger.info('Akış', a);
    } catch (err) {
      logger.warn('Akış hatası', { error: err.message });
    }
    if (xKilit) try {
      // Günlük Gündem Analizi (hafta içi 16:00 TSİ, X)
      const { runAnaliz } = require('./src/analiz');
      const an = await runAnaliz(db);
      if (!['kapalı', 'bekle', 'make kapalı'].includes(an.status)) logger.info('Gündem Analizi', an);
    } catch (err) {
      logger.warn('Gündem Analizi hatası', { error: err.message });
    }
    if (xKilit) try { await kilit.release(db, 'x_yayin', { owner: kilitSahibi }); } catch { /* süre dolunca açılır */ }
    try {
      // Günlük Telegram raporu (yalnızca sahibin özel sohbetine): her gün 12:00 TSİ sonrası ilk turda
      const { runRapor } = require('./src/rapor');
      const token = TELEGRAM_BOT_TOKEN.value();
      const r = await runRapor(db, { token: usable(token) ? token.trim() : '' });
      if (r.status !== 'bekle') logger.info('Günlük rapor', { status: r.status });
    } catch (err) {
      logger.warn('Günlük rapor hatası', { error: err.message });
    }
    try {
      // Aşama 3: günlük kalite raporu (09:00 TSİ sonrası ilk tur, sahibe; elle /kalite)
      const token = TELEGRAM_BOT_TOKEN.value();
      const k = await require('./src/kalite-rapor').runKaliteRapor(db, { token: usable(token) ? token.trim() : '' });
      if (k.status !== 'bekle') logger.info('Kalite raporu', k);
    } catch (err) {
      logger.warn('Kalite raporu hatası', { error: err.message });
    }
    try {
      // Aşama 6: günlük gündem raporu (19:00 TSİ sonrası, sahibe) + uygulama için editör seçimi (app_config/gundem)
      const token = TELEGRAM_BOT_TOKEN.value();
      const g = await require('./src/gundem-rapor').runGundemRapor(db, { token: usable(token) ? token.trim() : '' });
      if (g.status !== 'bekle') logger.info('Gündem raporu', g);
    } catch (err) {
      logger.warn('Gündem raporu hatası', { error: err.message });
    }
    try {
      // Editör özeti: önemli olaylara yapay zekâ editörünün kendi cümleleriyle özeti (haber detayında; turda ≤3, günde ≤60)
      const b = await require('./src/editor-ozet').runBriefs(db);
      if (b.status === 'tamam') logger.info('Editör özetleri', { out: b.out });
    } catch (err) {
      logger.warn('Editör özeti hatası', { error: err.message });
    }
    try {
      // Ana ekran widget'ları: gündem + deprem + piyasa + canlı maç tek belgede (yalnız değişince yazılır)
      const w = await require('./src/widget-doc').runWidget(db);
      if (w.status === 'yazıldı') logger.info('Widget belgesi', w);
    } catch (err) {
      logger.warn('Widget belgesi hatası', { error: err.message });
    }
    try {
      // Günlük X dizisi TASLAĞI (flood): her gün flood_saat (vars. 20) TSİ sonrası, yalnız sahibin Telegram'ına; yayın yok
      const token = TELEGRAM_BOT_TOKEN.value();
      const f = await require('./src/flood').runFlood(db, { token: usable(token) ? token.trim() : '' });
      if (f.status !== 'bekle') logger.info('Günlük X dizisi', { status: f.status, count: (f.tweets || []).length, cards: (f.cards || []).length });
    } catch (err) {
      logger.warn('Günlük X dizisi hatası', { error: err.message });
    }
    try {
      // Haftalık X performansı (pazartesi 12:00 TSİ sonrası; Buffer metrikleri) + sınırlı öğrenme ipucu
      const { runPerformans } = require('./src/performans');
      const token = TELEGRAM_BOT_TOKEN.value();
      const key = BUFFER_API_KEY.value();
      const p = await runPerformans(db, { token: usable(token) ? token.trim() : '', bufferKey: usable(key) ? key.trim() : '' });
      if (p.status !== 'bekle') logger.info('Haftalık performans', { status: p.status });
    } catch (err) {
      logger.warn('Haftalık performans hatası', { error: err.message });
    }
    try {
      // Günlük yorum listesi (21:00 TSİ sonrası, sahibe): son 48 saatte yorum alan X gönderileri
      const token = TELEGRAM_BOT_TOKEN.value();
      const key = BUFFER_API_KEY.value();
      const y = await require('./src/x-yorum').runYorum(db, { token: usable(token) ? token.trim() : '', bufferKey: usable(key) ? key.trim() : '' });
      if (!['bekle', 'kapalı'].includes(y.status)) logger.info('Yorum listesi', y);
    } catch (err) {
      logger.warn('Yorum listesi hatası', { error: err.message });
    }
    try {
      // Telegram yönetim paneli kurulumu (panel_kur=true iken bir kez) + 30 günden eski komut kayıtları
      const panel = require('./src/panel');
      const token = TELEGRAM_BOT_TOKEN.value();
      const k = await panel.setupPanel(db, { token: usable(token) ? token.trim() : '' });
      if (k.status !== 'bekle') logger.info('Telegram paneli', k);
      await panel.cleanupAdminLog(db);
      await require('./src/ornek').cleanup(db);
    } catch (err) {
      logger.warn('Telegram paneli hatası', { error: err.message });
    }
    try {
      // Acil teknik uyarılar (patrona, 6 saatte bir aynı sorun)
      const { runAlerts } = require('./src/rapor');
      const token = TELEGRAM_BOT_TOKEN.value();
      const a = await runAlerts(db, { token: usable(token) ? token.trim() : '' });
      if (a.status === 'uyarı') logger.info('Acil uyarı', a);
    } catch (err) {
      logger.warn('Acil uyarı hatası', { error: err.message });
    }
}

/**
 * Son dakika nöbeti (25 Aralık 2026): yaklaşık 10 hızlı kaynak dakikada bir okunur; acil haber ana turu beklemez.
 * Düşük işlemci payı (gcf_gen1) + eşzamanlılık 1: dakikalık çalışmanın maliyeti düşük kalsın.
 */
exports.sonDakikaNobeti = onSchedule(
  { schedule: 'every 1 minutes', timeZone: 'Europe/Istanbul', timeoutSeconds: 170, memory: '512MiB', cpu: 'gcf_gen1', concurrency: 1, retryCount: 0,
    secrets: [TELEGRAM_BOT_TOKEN, GEMINI_API_KEY, GROQ_API_KEY, PIXABAY_API_KEY, BUFFER_API_KEY, OPENAI_API_KEY] },
  async () => {
    const xGonder = async (db) => {
      const xg = require('./src/x-gonder');
      const k = BUFFER_API_KEY.value();
      xg.setKey(usable(k) ? k : '');
      const token = TELEGRAM_BOT_TOKEN.value();
      const m = await require('./src/make').runMake(db, { token: usable(token) ? token.trim() : '' });
      return m.sent && m.sent.length ? m.sent : m.status;
    };
    try {
      const r = await require('./src/son-dakika-nobeti').runNobet(getFirestore(), { xGonder });
      if (r.status === 'tamam') logger.info('Son dakika nöbeti', r);
    } catch (err) { logger.warn('Son dakika nöbeti hatası', { error: err.message }); }
  }
);

exports.cleanupOldArticles = onSchedule(
  { schedule: '0 4 * * *', timeZone: 'Europe/Istanbul', timeoutSeconds: 540 },
  async () => {
    await deleteOldArticles(getFirestore(), Number(process.env.ARTICLE_RETENTION_DAYS || 30));
  }
);

// Bülten güvencesi: sabah (08:30–10:59), öğle (12:30–13:59), akşam (19:00–21:59), gece (22:30–23:59) 10 dakikada bir. Gündem belgesi o dilim için yazılmadıysa
// (haber çekimi gecikti/hata verdi) üretir; bildirim gitmediyse gönderir. Uygulama böylece dünkü bülteni göstermez.
exports.briefingTick = onSchedule(
  { schedule: '30,40,50 8 * * *', timeZone: 'Europe/Istanbul', timeoutSeconds: 180, memory: '512MiB', retryCount: 1, secrets: [GEMINI_API_KEY, GROQ_API_KEY, OPENAI_API_KEY] },
  async () => runBriefingTick(),
);
exports.briefingTickLate = onSchedule(
  { schedule: '*/10 9,10,12,13,19,20,21,22,23 * * *', timeZone: 'Europe/Istanbul', timeoutSeconds: 180, memory: '512MiB', retryCount: 1, secrets: [GEMINI_API_KEY, GROQ_API_KEY, OPENAI_API_KEY] },
  async () => runBriefingTick(),
);
async function runBriefingTick() {
  const { ensureBriefing } = require('./src/briefing-job');
  try { await require('./src/yasak').loadActive(getFirestore()); } catch { /* yasak listesi okunamazsa bülten yine üretilir */ }
  const r = await ensureBriefing(getFirestore(), { messaging: getMessaging() });
  if (r.status !== 'güncel') logger.info('Bülten güvencesi', r);
}

// Büyüme: hafta içi 09:30 ve 18:30 piyasa gönderisi (X; Buffer → Make yedeği)
exports.piyasaX = onSchedule(
  { schedule: '30 9,18 * * 1-5', timeZone: 'Europe/Istanbul', timeoutSeconds: 120, memory: '256MiB', retryCount: 1, secrets: [BUFFER_API_KEY] },
  async () => {
    const k = BUFFER_API_KEY.value();
    require('./src/x-gonder').setKey(usable(k) ? k : '');
    const db = getFirestore();
    try { await updateMarket(db); } catch { /* son bilinen değerle devam */ }
    const hour = Number(new Intl.DateTimeFormat('en-GB', { timeZone: 'Europe/Istanbul', hour: '2-digit', hourCycle: 'h23' }).format(new Date()));
    logger.info('Piyasa X', await require('./src/x-piyasa').postMarket(db, hour >= 12 ? 'kapanis' : 'acilis'));
  }
);

// Büyüme: Pazar 20:00 "Haftanın 5 olayı" dizisi (Telegram onayı; onaylanmazsa paylaşılmaz)
exports.haftalikX = onSchedule(
  { schedule: '0 20 * * 0', timeZone: 'Europe/Istanbul', timeoutSeconds: 120, memory: '256MiB', retryCount: 1, secrets: [TELEGRAM_BOT_TOKEN] },
  async () => {
    const token = TELEGRAM_BOT_TOKEN.value();
    logger.info('Haftalık X', await require('./src/x-haftalik').runWeekly(getFirestore(), { token: usable(token) ? token.trim() : '' }));
  }
);

// Güvenlik ağı: 30 dakikada bir sunucu sağlığı (haber çekimi, bülten, yapay zekâ editörü, deprem, piyasa, X);
// sorun varsa sahibe Telegram alarmı, düzelince bildirim. Kapatmak: app_meta/social.saglik_alarm=false.
exports.saglikTick = onSchedule(
  { schedule: 'every 30 minutes', timeZone: 'Europe/Istanbul', timeoutSeconds: 60, memory: '256MiB', retryCount: 0, secrets: [TELEGRAM_BOT_TOKEN] },
  async () => {
    const token = TELEGRAM_BOT_TOKEN.value();
    const r = await require('./src/saglik').runHealth(getFirestore(), { token: usable(token) ? token.trim() : '' });
    if (r.status !== 'iyi') logger.info('Sağlık', r);
    try {
      // Haftalık yapay zekâ karnesi (pazartesi 10.00 TSİ sonrası bir kez)
      const k = await require('./src/karne').runKarne(getFirestore(), { token: usable(token) ? token.trim() : '' });
      if (k.status !== 'bekle') logger.info('Haftalık karne', k);
    } catch (err) { logger.warn('Haftalık karne hatası', { error: err.message }); }
  }
);

// Deprem uyarısı: 2 dakikada bir AFAD (yedek EMSC); M≥4.5 'deprem' konusuna, M≥5 son dakika abonelerine de.
exports.earthquakeTick = onSchedule(
  { schedule: 'every 2 minutes', timeZone: 'Europe/Istanbul', timeoutSeconds: 90, memory: '512MiB', retryCount: 0, secrets: [BUFFER_API_KEY] },
  async () => {
    const { runEarthquake } = require('./src/earthquake');
    const r = await runEarthquake(getFirestore(), getMessaging());
    // Büyüme: büyük deprem haber turunu beklemeden X'e (Buffer → Make yedeği); hata deprem bildirimini etkilemez
    if (r.alertQuakes && r.alertQuakes.length) {
      try {
        const k = BUFFER_API_KEY.value();
        require('./src/x-gonder').setKey(usable(k) ? k : '');
        r.x = await require('./src/x-deprem').postQuakes(getFirestore(), r.alertQuakes);
      } catch (err) { r.x = { status: `hata: ${err.message}` }; }
    }
    delete r.alertQuakes;
    if (r.status !== 'tamam' || (r.alerts && r.alerts.length)) logger.info('Deprem', r);
  }
);

exports.footballTick = onSchedule(
  {
    schedule: 'every 1 minutes',
    timeZone: 'Europe/Istanbul',
    timeoutSeconds: 120,
    memory: '256MiB',
    retryCount: 0,
    secrets: [FOOTBALL_API_KEY, HIGHLIGHTLY_API_KEY],
  },
  async () => {
    const hl = HIGHLIGHTLY_API_KEY.value();
    const af = FOOTBALL_API_KEY.value();
    const makeApi = () =>
      usable(hl) ? new Highlightly({ key: hl.trim() }) : usable(af) ? new ApiFootball({ key: af.trim() }) : null;
    makeApi.provider = usable(hl) ? 'highlightly' : usable(af) ? 'api-football' : null;
    // fast: istek hakkı yeterliyse görev içinde 15 sn'de bir kontrol (ücretli planda gol anında)
    const result = await tick(getFirestore(), makeApi, getMessaging(), Date.now(), { fast: true });
    // Maç günü teşhisi: yalnızca hiç maç yokken sessiz (bekleme/kısıtlama nedenleri de günlükte görünsün)
    if (result !== 'idle') console.log(`Futbol turu: ${result}`);
  }
);

// Aşama 3: Telegram yönetim paneli (yalnızca sahibin özel sohbeti; gizli başlıkla doğrulanır). Kurulum: sosyal_ayar panel_kur=true
// 1.1.2: paylaşılan haber sayfası (hosting /h/** → bu fonksiyon). Uygulama yüklüyse App Links ile uygulamada açılır.
exports.haberSayfasi = onRequest({ timeoutSeconds: 20, memory: '256MiB', maxInstances: 3, invoker: 'public' }, (req, res) =>
  require('./src/haber-sayfa').handle(getFirestore(), req, res));

exports.telegramWebhook = onRequest(
  { timeoutSeconds: 60, memory: '512MiB', secrets: [TELEGRAM_BOT_TOKEN, BUFFER_API_KEY], invoker: 'public', maxInstances: 2 },
  async (req, res) => {
    const token = TELEGRAM_BOT_TOKEN.value();
    { const k = BUFFER_API_KEY.value(); require('./src/x-gonder').setKey(usable(k) ? k : ''); }
    await require('./src/panel').handleRequest(getFirestore(), req, res, { token: usable(token) ? token.trim() : '' });
  }
);
