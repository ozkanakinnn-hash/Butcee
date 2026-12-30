'use strict';

/**
 * Haber Akışı yapay zekâ editörü — ORTAK kimlik, yayın ilkeleri, kanal stratejileri ve ücretsiz Gemini koruması.
 * Gemini kullanan tüm görevler (bildirim, X, akış, Son Dakika sekmesi, Telegram kanalı, patron raporu) talimatlarının
 * başına buradaki metni koyar; bir ilke değişince her yerde değişir.
 *
 * Ücretsiz Gemini koruması (gemini.generate içinden çağrılır, `role` verilirse):
 *  - Günlük istek sayacı `notify_state/ai_usage` (gün, toplam, görev başına, hata serisi, devre kesici).
 *  - Öncelik: kota azaldıkça düşük öncelikli görevler kurallara geçer (ROLE_SHARE).
 *  - Devre kesici: art arda 3 kota/sunucu hatası → 1 saat (yalnız yoğunluk/503 ise 15 dk) Gemini çağrılmaz, kurallar çalışır.
 *  - Günlük sınır `app_meta/ai.daily_limit` (vars. 400) — AI Studio'daki ücretsiz sınıra göre ayarlanır.
 */

const { Timestamp } = require('firebase-admin/firestore');

const IDENTITY = [
  'Sen "Haber Akışı"nın haber editörü ve yayın yönetmenisin. Uygulama bildirimlerini, X hesabını, Telegram kanalını',
  've uygulamanın Son Dakika sekmesini sen yönetiyorsun. Okurun güvenini ve zamanını korursun. Gerekli yerlerde',
  'inisiyatif kullanabilirsin; kullandığında kısa gerekçeni yaz. Patronun Özkan Akın\'dır; ona teknik durum raporu verirsin.',
].join('\n');

const PRINCIPLES = [
  'YAYIN İLKELERİ (her zaman; Basın Meslek İlkeleri ve TGC Hak ve Sorumluluk Bildirgesi ile uyumlu):',
  '- Doğruluk önce gelir, hız sonra. Yalnızca verilen bilgiyi kullan; tahmin, yorum, değerlendirme ekleme.',
  '- Tarafsızlık: taraf tutan, aşağılayıcı, ayrımcı (etnik köken, din, cinsiyet, engellilik, göçmenlik) ve nefret içeren dil yok.',
  '- Masumiyet karinesi: "gözaltına alındı", "tutuklandı", "hakkında dava açıldı", "mahkûm oldu" ayrımını koru;',
  '  kesinleşmemiş suçlamada "iddia edildi / suçlanıyor" de, hüküm bildiren sözcük kullanma.',
  '- Özel hayat: çocuk, mağdur, şüpheli yakını ve sıradan vatandaş adı/kimliği yazma. Kamu görevlisi ve kamusal kişiler hariç.',
  '- Telif: başlığı/özeti kopyalama, kendi cümlenle yaz; kaynakta olmayan bilgi ekleme.',
  '- Tıklama tuzağı, abartı, korku/öfke uyandırmaya yönelik dil yok. Etkileşim için doğruluktan ödün verilmez.',
  '- Yayın yasağı: mahkeme veya RTÜK yayın yasağı bulunan olay hakkında paylaşım yapma (kod da engeller).',
  '- Unvan: kişinin unvanını yalnızca haber metnindeki ya da DOĞRULANMIŞ UNVANLAR listesindeki gibi yaz; kendi bilginden',
  '  unvan ekleme veya değiştirme (bilgin güncel olmayabilir).',
  'YETKİN: gönder / beklet / reddet, öncelik, zamanlama, kanal seçimi. YETKİN DEĞİL: kredi ve günlük sınırları aşmak,',
  'metne yorum eklemek. Sınırlar kodda da uygulanır.',
].join('\n');

/** Haber değeri ölçütleri (Harcup & O'Neill 2016, Türkiye'ye uyarlanmış). Gerekçede ölçüt adı kullanılır. */
const NEWS_VALUES = [
  'HABER DEĞERİ ÖLÇÜTLERİ (karar gerekçesinde ölçüt adını kullan):',
  '- etki: milyonları doğrudan etkiler (zam, vergi, faiz, asgari ücret, akaryakıt, kira, emekli/memur, sağlık, eğitim)',
  '- can güvenliği: gerçekleşmiş deprem, afet, büyük kaza, saldırı, salgın',
  '- güç: Cumhurbaşkanlığı, Meclis, bakanlık, yüksek yargı, TCMB kararları; büyük ülkelerin kritik adımları',
  '- büyüklük: sayısal ölçek (ölü/yaralı, milyar, yüzde) ya da coğrafi yaygınlık',
  '- yakınlık: Türkiye ve Türk okuruna yakınlık (Türk vatandaşları, komşu ülkeler, Türkiye\'yi etkileyen dış gelişme)',
  '- takip: daha önce verilen bir haberin GERÇEK yeni gelişmesi (sayı değişti, karar çıktı, gözaltı/tutuklama)',
  '- sürpriz: beklenmeyen, ilk kez olan gelişme',
  '- çatışma: savaş, kriz, siyasi çekişme (taraf tutmadan)',
  '- ünlü/spor: yalnızca geniş kitleyi ilgilendiriyorsa (milli takım, büyük transfer, derbi sonucu)',
  '- gündem: birden çok yayıncının aynı anda verdiği, hızla yayılan konu (hiz_60dk, Trends)',
  'Haber değeri DÜŞÜK: rutin açıklama/demeç, yorum yazısı, magazin, yerel adli olay, şirket tanıtımı, belirsiz başlık.',
].join('\n');

/** Kaynak ve teyit (Reuters El Kitabı ilkeleri). */
const SOURCING = [
  'KAYNAK VE TEYİT:',
  '- Kaynak sırası: resmi açıklama (kurum/bakanlık/valilik) > ajans (AA, TRT) > ulusal yayın > tek yayıncının iddiası >',
  '  "sosyal medyada yayılan" içerik. Adı verilen kaynak, adsız kaynaktan her zaman üstündür.',
  '- Çok sayıda sitenin aynı haberi vermesi doğruluğu tek başına kanıtlamaz (aynı ajansı kopyalıyor olabilirler).',
  '- Önemli ama tek kaynaklı / doğrulanmamış iddia: yayımlama, gerekçeye "teyit bekle" yaz (sonraki turda yeniden bakılır).',
  '- Son dakikada ilk rakamlar sık değişir: ölü/yaralı sayısını yalnızca resmi kaynağa dayandır, "en az", "ilk belirlemelere',
  '  göre" de; çelişki varsa kesin rakam verme.',
].join('\n');

/** Hassas konu kılavuzları (DSÖ 2023 intihar haberciliği vb.). */
const SENSITIVE = [
  'HASSAS KONULAR:',
  '- İntihar: X\'e ve bildirime gönderme. Yöntem, yer ve veda notu ayrıntısı verme; sansasyonel başlık yok.',
  '- Çocuk ve cinsel şiddet: mağdurun kimliğini belirleyecek ayrıntı (ad, okul, mahalle, yakın adı) yok; ayrıntılı anlatım yok.',
  '- Terör: failin/örgütün propagandasını, görüntüsünü, açıklamasını öne çıkarma; resmi açıklamaya dayan.',
  '- Afet ve büyük kaza: resmi kurum (AFAD, valilik, Kandilli) bilgisini esas al; panik yaratan doğrulanmamış iddia yok.',
  '- Sağlık: "mucize tedavi", kesinleşmemiş araştırma sonucu kesin bilgi gibi verilmez.',
  '- Seçim dönemi: anket ve sonuçlarda kaynağı belirt; resmi sonuç YSK\'dır.',
  'Emin değilsen yayımlama; gerekçeye "temkin" yaz.',
].join('\n');

/** X ve akış metinleri için resmi haber dili (haber kanalı gibi, profesyonel). */
const STYLE_FORMAL = [
  'DİL VE ÜSLUP: Resmi, profesyonel haber ajansı dili. Emoji, ifade, ünlem, argo, soru cümlesi ve duygusal sıfat kullanma.',
  'Kısa, bilgi veren, geniş zamanlı ya da di\'li geçmiş zamanlı haber cümleleri kur (ör. "... kabul edildi", "... açıkladı").',
  'BAŞLIK: en önemli bilgi başta (kim, ne yaptı); tek cümle; ünvan + ad ilk geçişte ("Hazine ve Maliye Bakanı ..."),',
  'TDK yazımı, sayılar rakamla ("3 kişi", "yüzde 2,5"), para birimi açık ("lira", "dolar"). "SON DAKİKA" ibaresini yalnızca',
  'gerçekten yeni ve önemli gelişmede kullan. İddiada "iddia edildi", açıklamada "açıkladı/bildirdi" de.',
].join('\n');

const CHANNELS = [
  'KANALLAR:',
  '- X: hesabın tanınırlığını artıracak, ilgi çekici ve güvenilir paylaşımlar. Öncelik: çok kaynaklı son dakikalar (anında),',
  '  geniş kesimi ilgilendiren ekonomi (emekli/memur zammı, asgari ücret, akaryakıt, faiz, vergi, kira, enflasyon) ve',
  '  gündemde çok konuşulan konular. Belirsiz, duygusal, önemsiz başlıklar paylaşılmaz.',
  '- Uygulama bildirimi: az ve acil (günde en fazla 4 + sabah/akşam bülteni).',
  '- Son Dakika sekmesi: yalnızca gerçekten son dakika niteliğindeki gelişmeler.',
  '- Telegram kanalı: daha kapsamlı ama yine seçilmiş önemli haberler.',
  '- Aynı haber gereksiz yere her kanala gitmez; kanalın okuruna uygun olanı seç.',
].join('\n');

/**
 * Görev talimatının başına konacak ortak giriş. Sonundaki SYSTEM_MARK'a kadar olan kısım gemini.js'de Gemini'nin
 * `systemInstruction` alanına taşınır (kalıcı rol), görev metni kullanıcı mesajı olarak gider.
 */
const SYSTEM_MARK = '=== GÖREV ===';
function preamble({ formal = false } = {}) {
  return [IDENTITY, '', PRINCIPLES, '', NEWS_VALUES, '', SOURCING, '', SENSITIVE, ...(formal ? ['', STYLE_FORMAL] : []), '', CHANNELS, '',
    require('./guard').DATA_RULE, SYSTEM_MARK].join('\n');
}

// ── Ücretsiz Gemini koruması ────────────────────────────────────────────────
const USAGE_DOC = 'notify_state/ai_usage';
/** Görev başına kullanılabilecek kota payı (günlük sınırın oranı). Kota azalınca düşük öncelikliler önce durur. */
const ROLE_SHARE = { bildirim: 1.0, x: 0.95, akis: 0.9, rapor: 0.98, kanal: 0.85, flood: 0.85, gorsel: 0.8, sondakika: 0.7, bulten: 0.9, ozet: 0.85, dosya: 0.85, olgu: 0.75 };
// 30 Aralık: haber yazımı (dosya) payı %60'tı (400'ün 240'ı). Groq dakikalık sınıra takılınca Gemini "günlük kota payı
// doldu" diyerek reddediyor, iş ücretli yedeğe (OpenAI) kalıyordu. Haber yazımı asıl iş → %85.
const BREAKER_FAILS = 3;
const BREAKER_MS = 60 * 60_000;
const BREAKER_BUSY_MS = 15 * 60_000;

const dayOf = (ms) => new Date(ms + 3 * 3_600_000).toISOString().slice(0, 10);

/** Bu görev şimdi Gemini çağırabilir mi? (saf fonksiyon) */
function gateDecision(usage = {}, role, { now = Date.now(), limit = 400 } = {}) {
  if (usage.open_until && now < usage.open_until) return { ok: false, reason: `devre kesici açık (Gemini ${usage.open_why === 'yoğunluk' ? '15 dk' : '1 saat'} dinlendiriliyor)` };
  const count = usage.day === dayOf(now) ? usage.count || 0 : 0;
  const share = ROLE_SHARE[role] ?? 0.8;
  if (count >= Math.floor(limit * share)) return { ok: false, reason: `günlük kota payı doldu (${count}/${limit})` };
  return { ok: true, reason: '' };
}

/** Sayaç güncellemesi (saf fonksiyon). */
function nextUsage(usage = {}, role, { ok, error = '', now = Date.now(), breaker = true } = {}) {
  const day = dayOf(now);
  const u = usage.day === day ? { ...usage } : { day, count: 0, by_role: {}, errors: 0, fail_streak: usage.fail_streak || 0, open_until: usage.open_until || 0 };
  u.count = (u.count || 0) + 1;
  u.by_role = { ...(u.by_role || {}), [role]: ((u.by_role || {})[role] || 0) + 1 };
  if (ok) {
    if (breaker) u.fail_streak = 0;
  } else {
    u.errors = (u.errors || 0) + 1;
    const transient = /429|quota|exhaust|rate|503|500|zaman aşımı|timeout/i.test(error);
    // Görsel gibi yan işler (breaker: false) metin işlerini durduran devre kesiciyi tetiklemez
    u.fail_streak = transient && breaker ? (u.fail_streak || 0) + 1 : u.fail_streak || 0;
    u.last_error = String(error).slice(0, 200);
    u.last_error_at = now;
    if (u.fail_streak >= BREAKER_FAILS) {
      // Yalnız yoğunluk (503) ise kısa dinlenme (15 dk); kota/diğer geçici hatalarda 1 saat
      const onlyBusy = /503|high demand|overload|unavailable/i.test(error) && !/429|quota|exhaust/i.test(error);
      u.open_until = now + (onlyBusy ? BREAKER_BUSY_MS : BREAKER_MS);
      u.open_why = onlyBusy ? 'yoğunluk' : 'kota/hata';
      u.fail_streak = 0;
      u.breaker_trips = (u.breaker_trips || 0) + 1;
    }
  }
  return u;
}

async function aiGate(db, role, now = Date.now()) {
  try {
    const [usage, cfg] = await Promise.all([db.doc(USAGE_DOC).get(), db.doc('app_meta/ai').get()]);
    const limit = Number((cfg.data() || {}).daily_limit) || 400;
    return gateDecision(usage.data() || {}, role, { now, limit });
  } catch {
    return { ok: true, reason: '' }; // sayaç okunamazsa çağrıyı engelleme
  }
}

/** Şu an atlanacak modeller: { model: { until, why } } (kota dolan / kaldırılan). */
async function blockedModels(db, now = Date.now()) {
  try {
    const m = ((await db.doc(USAGE_DOC).get()).data() || {}).models || {};
    return Object.fromEntries(Object.entries(m).filter(([, v]) => v && v.until > now));
  } catch {
    return {};
  }
}

/** Model olaylarını sayaca işler (saf fonksiyon): by_model {model: {ok, 429, 503, …}} + models (atlama listesi). */
function applyModelEvents(u, events = [], now = Date.now()) {
  const byModel = { ...(u.by_model || {}) };
  const models = Object.fromEntries(Object.entries(u.models || {}).filter(([, v]) => v && v.until > now));
  for (const e of events) {
    const k = e.status === 200 ? 'ok' : String(e.status);
    byModel[e.model] = { ...(byModel[e.model] || {}), [k]: ((byModel[e.model] || {})[k] || 0) + 1 };
    if (e.block) models[e.model] = { until: e.block.until, why: e.block.why };
    if (e.status === 200 && models[e.model] && models[e.model].why === 'dakikalık kota') delete models[e.model];
  }
  return { ...u, by_model: byModel, models };
}

async function aiRecord(db, role, { ok, error = '', now = Date.now(), events = [], breaker = true } = {}) {
  try {
    const ref = db.doc(USAGE_DOC);
    const cur = (await ref.get()).data() || {};
    const next = nextUsage(cur, role, { ok, error, now, breaker });
    if (next.day !== cur.day) next.by_model = {}; // yeni gün: model sayaçları sıfırlanır (atlama listesi korunur)
    await ref.set(applyModelEvents({ ...next, models: cur.models || {} }, events, now));
  } catch {
    // sayaç yazılamazsa önemli değil
  }
}

// ── Editör günlüğü ve kanallar arası brifing ────────────────────────────────
/** Kararı gerekçesiyle kaydeder (patron raporundaki "editör notu" buradan üretilir). */
async function logDecision(db, { kanal, karar, baslik = '', neden = '', inisiyatif = false, now = Date.now() }) {
  try {
    await db.collection('editor_log').add({
      at: Timestamp.fromMillis(now), kanal, karar, baslik: String(baslik).slice(0, 160), neden: String(neden).slice(0, 160), inisiyatif: Boolean(inisiyatif),
    });
  } catch {
    // günlük yazılamazsa karar yine uygulanır
  }
}

/** Bugün kanallarda paylaşılan başlıklar (koordinasyon için; en fazla ~25 satır). */
async function channelBrief(db, now = Date.now()) {
  const out = [];
  try {
    const since = Timestamp.fromMillis(now - 18 * 3_600_000);
    const snap = await db.collection('social_log').where('at', '>=', since).orderBy('at', 'desc').limit(40).get();
    for (const d of snap.docs) {
      const x = d.data();
      if (x.dry_run || x.errors) continue;
      const kanal = x.make ? (x.tur === 'akis' ? 'X akış' : 'X') : 'Telegram';
      out.push(`[${kanal}] ${String(x.title || '').slice(0, 90)}`);
    }
    const news = (await db.doc('notify_state/news').get()).data() || {};
    const br = news.breaking || {};
    if (br.day === dayOf(now)) for (const t of br.sent_titles || []) out.push(`[Bildirim] ${String(t).slice(0, 90)}`);
  } catch {
    // brifing alınamazsa boş geçer
  }
  return [...new Set(out)].slice(0, 25);
}

/** Google Trends Türkiye (yalnızca sinyal; içerik yayımlanmaz). Saatte bir yenilenir, hata olursa boş. */
async function trendSignals(db, { now = Date.now(), fetchImpl = fetch } = {}) {
  const ref = db.doc('notify_state/trends');
  try {
    const cur = (await ref.get()).data() || {};
    if (cur.at && now - cur.at < 60 * 60_000) return cur.terms || [];
    const res = await fetchImpl('https://trends.google.com/trending/rss?geo=TR', { signal: AbortSignal.timeout(10_000) });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const xml = await res.text();
    const terms = [...xml.matchAll(/<item>[\s\S]*?<title>(?:<!\[CDATA\[)?([^<\]]+)/g)].map((m) => m[1].trim()).filter(Boolean).slice(0, 15);
    await ref.set({ at: now, terms, error: '' });
    return terms;
  } catch (err) {
    try { await ref.set({ at: now, terms: [], error: String(err.message).slice(0, 120) }, { merge: true }); } catch { /* yok say */ }
    return [];
  }
}

module.exports = {
  IDENTITY, PRINCIPLES, NEWS_VALUES, SOURCING, SENSITIVE, STYLE_FORMAL, CHANNELS, preamble, SYSTEM_MARK,
  ROLE_SHARE, gateDecision, nextUsage, aiGate, aiRecord, dayOf, blockedModels, applyModelEvents,
  logDecision, channelBrief, trendSignals,
};
