'use strict';

/**
 * Haber bildirimleri — "az ama önemli" (Firebase Cloud Messaging, konu/koşul tabanlı).
 *
 * Kullanıcı uygulamada bildirim YOĞUNLUĞU seçer; uygulama buna göre konulara abone olur:
 *   Sadece önemli : lvl_important + calm (+ bulletin)        → önemli son dakika + günde 3 bülten  (~4–6/gün)
 *   Dengeli       : lvl_balanced  + calm (+ bulletin)        → + kategori özetleri saatte en fazla 1 (~8–12/gün)
 *   Tümü          : lvl_all            (+ bulletin)          → her son dakika + kategori özetleri 18 dk'da bir
 * Kategori konuları (news_<kategori>) seviye konusuyla birlikte koşulda kullanılır:
 *   "('news_ekonomi' in topics || 'news_spor' in topics) && 'lvl_balanced' in topics"
 *
 * Önem: aynı olayı kaç FARKLI yayıncının verdiği (src/importance.js hikâye kümeleri). 3+ yayıncı (ya da son dakika
 * kaynağından deprem/afet/savaş gibi kritik haber) → "önemli son dakika". Tıklama tuzağı/magazin başlıkları
 * bildirime girmez. Günlük üst sınırlar ve gece sessiz saatleri uygulanır.
 *
 * Mesajlar cihaza VERİ mesajı olarak gider (kind=news_alert); Android uygulaması bildirimi kendisi oluşturur ve
 * üzerine "Daha az bildirim" düğmesi ekler (LessNotificationsReceiver). iOS için apns uyarısı eklenir.
 * Durum `notify_state/news` belgesinde (1 okuma + 1 yazma / çalışma).
 */

const { getMessaging } = require('firebase-admin/messaging');
const { logger } = require('firebase-functions');
const { isQuietHour, isNightSilent, isCritical } = require('./quiet-hours');
const { scoreStory, developmentKeys, shouldRenotify, LEVEL } = require('./scoring');

const CATEGORY_COOLDOWN_MS = 2 * 60 * 60 * 1000;
const BREAKING_COOLDOWN_MS = 10 * 60 * 1000;
const BREAKING_CATEGORY_ID = 'son-dakika';
const MAX_BREAKING_AGE_MS = 3 * 60 * 60 * 1000;
const MINOR_DUP_MS = 6 * 3_600_000;
const titleTokens = (t) => new Set(require('./quiet-hours').fold(t || '').split(/[^a-z0-9]+/).filter((w) => w.length >= 3));
/** Başlık son 6 saatte gönderilenlerden birine çok benziyor mu? (ortak kelime / uzun başlık ≥ %70; yeni ayrıntı içeren gelişme geçer) */
function similarToRecent(title, recent = [], now = Date.now()) {
  const a = titleTokens(title);
  if (!a.size) return false;
  return (recent || []).some((x) => {
    if (now - (x.at || 0) >= MINOR_DUP_MS) return false;
    const b = titleTokens(x.t);
    const inter = [...a].filter((w) => b.has(w)).length;
    return inter / Math.max(a.size, b.size) >= 0.7;
  });
} // eski haberi "son dakika" diye gönderme

const topicFor = (categoryId) => `news_${categoryId}`;

function trimText(text, max) {
  return text.length <= max ? text : text.slice(0, max - 1).trimEnd() + '…';
}

/** Bildirimde yayıncı başlığı süsleri temizlenir: "SON DAKİKA |", "FLAŞ:" önekleri ve sondaki ünlemler. */
function temizBaslik(t) {
  return String(t || '')
    .replace(/^\s*(son dak[iıİI]ka|fla[şŞ]|flas|s[ıI]cak geli[şŞ]me|son geli[şŞ]me)\s*[|:\-–—]?\s*/iu, '')
    .replace(/\s*!+\s*$/u, '').replace(/!+/g, '.').replace(/\s{2,}/g, ' ').trim();
}

/**
 * Saate göre bülten adı (TSİ): 05–11 Sabah, 11–15 Öğle, 15–21 Akşam, 21–05 Gece Bülteni. Özet ve bülten bildirimlerinde
 * başlık olarak kullanılır; gövde tek haber gibi görünür (rakip örneği: "Daily Bundle" madde listesi yerine).
 */
function bultenAdi(now = Date.now()) {
  const h = new Date((typeof now === 'number' ? now : now.getTime()) + 3 * 3_600_000).getUTCHours();
  if (h >= 5 && h < 11) return 'Sabah Bülteni';
  if (h >= 11 && h < 15) return 'Öğle Bülteni';
  if (h >= 15 && h < 21) return 'Akşam Bülteni';
  return 'Gece Bülteni';
}

/**
 * Bildirim kanalları (uygulamadaki NotificationService.channels ile aynı):
 *  breaking_news  : Son Dakika — telefonun varsayılan bildirim sesi (kullanıcı kanal ayarından değiştirebilir), yüksek öncelik
 *  news           : kategori özetleri — varsayılan ses
 *  quiet          : gece 00:00–08:00 — sessiz (olağanüstü durum haberleri hariç)
 */
// İÇ ETİKET: telefona bu hâliyle gitmez. Göndermeden önce src/bildirim-metni.js başlığa haberi, altına özeti yazar.
const BREAKING_TITLE = 'SON DAKİKA';
const ONEMLI_TITLE = 'ÖNEMLİ GELİŞME'; // yalnız ilk bildirimde; devamı "YENİ GELİŞME" (src/devam.js)
const BRAND_COLOR = '#0B1F3A'; // lacivert (logo)

/** Tek bir kategori bildirimi için FCM mesajı oluşturur (saf fonksiyon; test edilir). */
function buildNewsMessage({ categoryId, categoryName, articles, breaking = false, now = new Date() }) {
  const sorted = [...articles].sort((a, b) => b.data.published_at.toMillis() - a.data.published_at.toMillis());
  const top = sorted[0];
  const more = sorted.length - 1;
  const title = breaking ? BREAKING_TITLE : categoryName;
  // Gece sessiz: deprem/afet/savaş/olağanüstü hal gibi son dakika haberleri hariç.
  const critical = breaking && isCritical(top.data.title, top.data.summary);
  const quiet = isQuietHour(now) && !critical;
  const channelId = quiet ? 'quiet' : breaking ? 'breaking_news' : 'news';
  // Telif ve şeffaflık: her bildirimde haberin kaynağı belirtilir (ör. "Kaynak: AA").
  const source = top.data.source_name ? `Kaynak: ${top.data.source_name}` : '';
  const extra = !breaking && more > 0 ? `ve ${more} haber daha` : '';
  const footer = [source, extra].filter(Boolean).join(' · ');
  const body = trimText(temizBaslik(top.data.title), 160 - (footer ? footer.length + 1 : 0)) + (footer ? `\n${footer}` : '');
  const image = top.data.image_url && top.data.has_original_image !== false ? top.data.image_url : undefined;

  return {
    topic: topicFor(categoryId),
    notification: { title, body, ...(image ? { imageUrl: image } : {}) },
    data: {
      type: 'article',
      category_id: categoryId,
      article_id: top.id,
      url: top.data.original_url,
      title: top.data.title,
      source: top.data.source_name || '',
    },
    android: {
      priority: breaking && !quiet ? 'high' : 'normal',
      collapseKey: topicFor(categoryId), // aynı kategoriden gelen eski bildirim yenisiyle değişir
      notification: {
        channelId,
        tag: topicFor(categoryId),
        icon: 'ic_stat_news',
        color: BRAND_COLOR,
      },
    },
  };
}


/** Kategori özeti profilleri (seviye başına ayrı kuyruk). */
const PROFILES = {
  all: { level: 'lvl_all', gapMs: 90 * 60 * 1000, cooldownMs: 3 * 60 * 60 * 1000, dailyCap: 10 },
  // Dengeli bütçesi (günde en fazla 8): 2 bülten + en fazla 4 son dakika/önemli gelişme + en fazla 2 özet
  balanced: { level: 'lvl_balanced', gapMs: 3 * 60 * 60 * 1000, cooldownMs: 6 * 60 * 60 * 1000, dailyCap: 2 },
};
/** Özete girmek için bir hikâyeyi en az kaç farklı yayıncı vermiş olmalı (tek kaynaklı rutin haber akışta kalır). */
const DIGEST_MIN_SOURCES = 3;
const DIGEST_STORY_MAX_AGE_MS = 12 * 3_600_000; // özet: ilk haberi 12 saatten eski hikâye gönderilmez
/** Tek kategori gönderilebilmesi için gereken minimum yayıncı sayısı. */
const DIGEST_SINGLE_MIN_SOURCES = 3;
/** Gece özet gönderilmez (23:00–08:00); biriken önemli haberleri sabah bülteni toplar. */
const DIGEST_NIGHT_START_MIN = 23 * 60;
const DIGEST_NIGHT_END_MIN = 8 * 60;
/** Bülten saatine bu kadar yakınken ayrıca özet gönderilmez (bülten zaten gündemi verir). */
const DIGEST_BULLETIN_MARGIN_MIN = 90;
const DIGEST_GAP_MS = PROFILES.all.gapMs;
/** Tek özet bildirimde en fazla kategori (FCM koşulu en fazla 5 konu alır: 3 kategori + seviye). */
const DIGEST_MAX_CATEGORIES = 3;

const CALM_TOPIC = 'calm'; // "Sadece önemli" + "Dengeli"
const BULLETIN_TOPIC = 'bulletin';
const MAJOR_MIN_SOURCES = 3;
const MAJOR_COOLDOWN_MS = 30 * 60 * 1000;
const MAJOR_DAILY_CAP = 6;
/** calm (Sadece önemli + Dengeli) için günlük son dakika/önemli gelişme sınırı — KRİTİK dahil. Yalnızca yapay zekânın
 *  "gece=true" (gerçekleşmiş can güvenliği olayı) dediği haber bu sınırı aşabilir. */
const CALM_DAILY_CAP = 6; // 22 Aralık: 4 → 6 (akşam saatlerindeki önemli haberler sınıra takılıyordu)
/** Geniş kitle haberi (asgari ücret, emekli maaşı, zam, faiz kararı…) günlük sınırdan ayrıca en çok bu kadar muaf. */
const GENIS_KITLE_EK = 2;
const MAJOR_MAX_AGE_MS = 2 * 60 * 60 * 1000;
const MAJOR_SKIP_CATEGORIES = new Set(['spor', 'magazin']); // son dakika kaynağı değilse
// Günde 4 bülten (uygulamadaki Bugün → günün bülteni). Bildirim yalnız sabah ve akşam (notify: false → yalnız belge).
const BULLETIN_SLOTS = [
  { minute: 8 * 60 + 30, title: '5 dakikada gündem', key: 'am', name: 'Sabah gündemi' },
  { minute: 12 * 60 + 30, title: 'Öğle gündemi', key: 'noon', name: 'Öğle gündemi', notify: false },
  { minute: 19 * 60, title: 'Akşam gündemi', key: 'pm', name: 'Akşam gündemi' },
  { minute: 22 * 60 + 30, title: 'Gece gündemi', key: 'night', name: 'Gece gündemi', notify: false },
];
const BULLETIN_WINDOW_MIN = 120; // slot saatinden sonra en geç 2 saat içinde
const BULLETIN_ITEMS = 4; // bildirimde görünen satır
const BRIEFING_ITEMS = 7; // uygulamadaki "5 dakikada gündem" ekranı

const { mergeStories, pruneStories, isClickbait } = require('./importance');
const { ROUTINE } = require('./scoring');
const { fold } = require('./quiet-hours');

/** Metni normalize edip ROUTINE kalıplarından herhangi birine uyuyorsa true. */
const isRoutine = (text) => { const t = fold(text); return ROUTINE.some((re) => re.test(t)); };

const levelCondition = (categoryIds, level) => {
  const cats = categoryIds.map((id) => `'${topicFor(id)}' in topics`);
  const left = cats.length > 1 ? `(${cats.join(' || ')})` : cats[0];
  return `${left} && '${level}' in topics`;
};

/** İstanbul tarihine göre gün anahtarı ve günün dakikası. */
function istanbulClock(ms) {
  const parts = Object.fromEntries(
    new Intl.DateTimeFormat('en-CA', { timeZone: 'Europe/Istanbul', year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
      .formatToParts(new Date(ms)).map((p) => [p.type, p.value]),
  );
  return { day: `${parts.year}-${parts.month}-${parts.day}`, minute: Number(parts.hour) * 60 + Number(parts.minute) };
}

/** Bekleyen kategori kaydı (Firestore'da saklanır; yalnızca düz alanlar). */
function pendingEntry(categoryId, categoryName, articles, prev) {
  const sorted = [...articles].sort((a, b) => b.data.published_at.toMillis() - a.data.published_at.toMillis());
  const top = sorted[0];
  return {
    category_id: categoryId,
    name: categoryName,
    article_id: top.id,
    title: top.data.title,
    url: top.data.original_url,
    source: top.data.source_name || '',
    image: top.data.image_url && top.data.has_original_image !== false ? top.data.image_url : '',
    newest_ms: top.data.published_at.toMillis(),
    count: sorted.length + (prev ? prev.count : 0),
  };
}

/** Biriken haberler özetinin üst satırı (25 Aralık, sahibin onayı). */
const OZET_BASLIK = 'Öne Çıkanlar';

/**
 * Özet bildirimi (biriken haberler): başlık "Öne Çıkanlar"; "… Bülteni" yalnız asıl bültenin adıdır. Gövde TEK haber gibi (en öne çıkan haberin başlığı +
 * kaynak). Madde madde liste yok (22 Aralık, sahibin isteği). Diğer kategoriler uygulamadaki bültende görünür.
 */
function buildDigestMessage(entries, now = new Date(), level = 'lvl_all') {
  const top = entries[0];
  const footer = top.source ? `Kaynak: ${top.source}` : '';
  const body = trimText(temizBaslik(top.title), 160 - (footer ? footer.length + 1 : 0)) + (footer ? `\n${footer}` : '');
  const quiet = isQuietHour(now);
  const image = top.image || '';
  return {
    condition: levelCondition(entries.map((e) => e.category_id), level),
    notification: { title: OZET_BASLIK, body, ...(image ? { imageUrl: image } : {}) },
    data: {
      type: 'article',
      category_id: entries[0].category_id,
      article_id: entries[0].article_id,
      url: entries[0].url,
      title: entries[0].title,
      source: entries[0].source,
      digest: entries.map((e) => e.category_id).join(','),
    },
    android: {
      priority: 'normal',
      collapseKey: 'news_digest',
      notification: { channelId: quiet ? 'quiet' : 'news', tag: 'news_digest', icon: 'ic_stat_news', color: BRAND_COLOR },
    },
  };
}

const inBulletinMargin = (minute) =>
  BULLETIN_SLOTS.some((b) => b.notify !== false && Math.abs(minute - b.minute) < DIGEST_BULLETIN_MARGIN_MIN);
const digestNight = (minute) => minute >= DIGEST_NIGHT_START_MIN || minute < DIGEST_NIGHT_END_MIN;

/**
 * Bir profilin (seviye) kategori özetini planlar.
 * Kuyrukta yalnızca "bu kategoride yeni haber var" bilgisi tutulur; gönderirken her kategorinin, son gönderimden beri
 * EN ÇOK yayıncının verdiği hikâyesi seçilir (en az DIGEST_MIN_SOURCES). Böyle bir hikâye yoksa kategori özete girmez.
 * Başlıkta haber SAYISI yazmaz (eskiden "187 yeni haber" gibi şişen sayılar gidiyordu).
 */
function planDigest(profile, st, categoryAdds, now, stories = [], gonderilen = []) {
  const gh = require('./gonderilen');
  const kitle = gh.kimeOf({ condition: `'${profile.level}' in topics` });
  const lastSent = { ...(st.last_sent || {}) };
  const pending = { ...(st.pending || {}) };
  const sentList = (st.sent_ids || []).filter((x) => now - (x.at || 0) < 36 * 3_600_000);
  const sentIds = new Set(sentList.map((x) => x.id));
  const { day, minute } = istanbulClock(now);
  let count = st.day === day ? st.count || 0 : 0;
  for (const [categoryId, { name, articles }] of categoryAdds) {
    pending[categoryId] = pendingEntry(categoryId, name, articles, pending[categoryId]);
  }
  const messages = [];
  let lastDigestAt = st.last_digest_at || 0;
  // Gece: kuyruk boşaltılır (sabah bülteni gündemi toplar; sabah eski haber özeti gitmesin).
  if (digestNight(minute)) {
    return { messages, state: { last_sent: lastSent, pending: {}, last_digest_at: lastDigestAt, day, count, sent_ids: sentList.slice(-60) } };
  }
  if (now - lastDigestAt >= profile.gapMs && count < profile.dailyCap && !inBulletinMargin(minute)) {
    const ready = Object.values(pending)
      .filter((e) => now - (lastSent[e.category_id] || 0) >= profile.cooldownMs)
      .map((e) => {
        const best = stories
          .filter((x) => x.cat === e.category_id && x.srcs.length >= DIGEST_MIN_SOURCES)
          .filter((x) => x.last_ms > (lastSent[e.category_id] || 0) && !isClickbait(x.title))
          // Hikâye eskiyse (ilk haber 12 saatten eski) ya da daha önce özette gittiyse tekrar gönderilmez:
          // eski hikâyeye yeni haber eklenince last_ms tazelenir ama başlık eski kalır ("maç hazırlıkları başladı").
          .filter((x) => now - (x.first_ms || x.last_ms) <= DIGEST_STORY_MAX_AGE_MS && !sentIds.has(x.id))
          // Ortak hafıza: son dakika ya da bülten bildirimiyle bu kitleye giden haber özette tekrar gitmez
          .filter((x) => !gh.gittiMi(gonderilen, { id: x.id, basliklar: [x.title] }, kitle, now))
          .sort((a, b) => b.srcs.length - a.srcs.length || b.last_ms - a.last_ms)[0];
        return best
          ? { ...e, article_id: best.id, title: best.title, url: best.url, source: best.source || e.source,
            image: best.image || '', newest_ms: best.last_ms, sources: best.srcs.length }
          : null;
      })
      .filter(Boolean)
      .sort((a, b) => b.sources - a.sources || b.newest_ms - a.newest_ms)
      .slice(0, DIGEST_MAX_CATEGORIES);
    if (ready.length === 1 && ready[0].sources >= DIGEST_SINGLE_MIN_SOURCES) {
      const e = ready[0];
      const articles = [{ id: e.article_id, data: {
        title: e.title, original_url: e.url, source_name: e.source, image_url: e.image,
        has_original_image: Boolean(e.image), published_at: { toMillis: () => e.newest_ms },
      } }];
      const msg = buildNewsMessage({ categoryId: e.category_id, categoryName: e.name, articles, now: new Date(now) });
      delete msg.topic;
      msg.condition = levelCondition([e.category_id], profile.level);
      msg.ttlMs = 2 * 3_600_000; // 2sa — eski bildirim gece teslim edilmesin
      messages.push(msg);
    } else if (ready.length > 1) {
      const msg = buildDigestMessage(ready, new Date(now), profile.level);
      msg.ttlMs = 2 * 3_600_000; // 2sa — eski bildirim gece teslim edilmesin
      messages.push(msg);
    }
    for (const e of ready) {
      lastSent[e.category_id] = now;
      delete pending[e.category_id];
      sentList.push({ id: e.article_id, at: now });
    }
    if (ready.length) {
      lastDigestAt = now;
      count += 1;
    }
  }
  return { messages, state: { last_sent: lastSent, pending, last_digest_at: lastDigestAt, day, count, sent_ids: sentList.slice(-60) } };
}

/**
 * Bildirim tazeliği (22 Aralık 2026): olay dosyası yeni haber aldıkça "taze" sayılıyordu; 16:22'de başlayan
 * "Asgari ücrette üçüncü toplantı bugün yapılıyor" dosyası, ücret açıklandıktan saatler sonra (23:30 TSİ) ilk kez
 * bildirildi. Kural:
 *  - İlk bildirim olay ilk görüldükten sonraki 6 saat içinde gider. 25 Aralık: haber bildirim eşiğine geç ulaştıysa
 *    (yeterli yayıncı geç geldi) yaş eşiğe ulaştığı andan sayılır: `esik_ms`den sonra 2 saat; olay en çok 12 saatlik.
 *  - Başlığı gelecek/süreç bildiren olay ("bugün yapılıyor", "yapılacak", "bekleniyor", "başlıyor", "toplanıyor")
 *    ilk görülmesinden 1 saat sonra hiç bildirilmez: o an çoktan geçmiştir.
 */
const GELECEK_ZAMAN = /\b(bugün|yarın|bu akşam|birazdan)\b|yap[ıi]l[ıi]yor|yap[ıi]lacak|bekleniyor|başl[ıi]yor|toplan[ıi]yor|toplanacak|açıklanacak|görüşülecek/i;
function bildirimTaze(s = {}, now = Date.now()) {
  const ilk = s.first_ms || s.last_ms || now;
  if (!s.notified_ms && now - ilk > 6 * 3_600_000) {
    const esikTaze = s.esik_ms && now - s.esik_ms <= 2 * 3_600_000 && now - ilk <= 12 * 3_600_000;
    if (!esikTaze) return false;
  }
  if (GELECEK_ZAMAN.test(String(s.title || '')) && now - ilk > 60 * 60_000) return false;
  return true;
}

/** Önemli son dakika mesajı (hikâyeden). */
function buildMajorMessage(story, now, score = null) {
  const articles = [{ id: story.id, data: {
    title: story.title, original_url: story.url, source_name: story.source, image_url: story.image,
    has_original_image: Boolean(story.image), published_at: { toMillis: () => story.last_ms },
  } }];
  const msg = buildNewsMessage({ categoryId: BREAKING_CATEGORY_ID, categoryName: 'Son Dakika', articles, breaking: true, now: new Date(now) });
  delete msg.topic;
  msg.condition = `'${topicFor(BREAKING_CATEGORY_ID)}' in topics && '${CALM_TOPIC}' in topics`;
  // Başlık seviyeye göre: kritik → SON DAKİKA, önemli → ÖNEMLİ GELİŞME
  // SON DAKİKA başlığı için konu da acil olmalı: 26 Aralık'ta yapay zekâ "kritik" dedi diye "Yarısı Bizden kampanyası" SON DAKİKA gitti
  // Yayıncı sayısı (5+) tek başına yetmez: 2 yayıncıyla da kritik sayılacak konu (can güvenliği, faiz, istifa…), kesinti ya da geniş kitle haberi
  const { scoreStory } = require('./scoring');
  const acilKonu = scoreStory({ ...story, sum: '', srcs: story.srcs.slice(0, 2) }, { now }).level === LEVEL.CRITICAL || require('./sondakika-temizle').seviye({ title: story.title, brief: { n: 9 } }) === 'flas'
    || require('./sondakika-temizle').buyukKesinti(story.title) || require('./make').genisKitle(story.title);
  const critical = (score ? score.level === LEVEL.CRITICAL : story.br) && acilKonu;
  if (!critical) msg.notification.title = ONEMLI_TITLE;
  else msg.notification.title = BREAKING_TITLE;
  // Gece gönderilen can güvenliği haberi sessiz kanala düşmesin (buildNewsMessage saat 00–08'de 'quiet' seçer)
  if (score && score.night) {
    msg.android.notification.channelId = 'breaking_news';
    msg.android.priority = 'high';
  }
  if (score) msg.data.level = String(score.level);
  msg.android.collapseKey = 'news_major';
  msg.android.notification.tag = `major_${story.id}`;
  msg.data.importance = String(story.srcs.length);
  return msg;
}

/**
 * Şu anki gündem dilimi: 08:30–19:00 sabah, 19:00–08:30 akşam (gece yarısından sonra önceki günün akşamı).
 * Uygulama da aynı kuralla "beklenen bülten" kimliğini hesaplar (eski bülteni göstermemek için).
 */
function bulletinSlot(now) {
  const clock = istanbulClock(now);
  // Saatten önceki en son dilim; ilk dilimden (08:30) önce dünün son dilimi (gece)
  const past = BULLETIN_SLOTS.filter((b) => clock.minute >= b.minute);
  const slot = past.length ? past[past.length - 1] : BULLETIN_SLOTS[BULLETIN_SLOTS.length - 1];
  const slotDay = past.length ? clock.day : istanbulClock(now - 12 * 3_600_000).day;
  const inWindow = slotDay === clock.day && clock.minute >= slot.minute && clock.minute < slot.minute + BULLETIN_WINDOW_MIN;
  return { slot, slotDay, key: `${slotDay}#${slot.key}`, id: `${slotDay}-${slot.key}`, inWindow };
}

/** Bülten için haberler: son 14 saatte en çok yayıncının verdiği (tıklama tuzağı hariç). */
function pickBriefingStories(stories, now) {
  const since = now - 14 * 3_600_000;
  // Hikâye bülten penceresinde BAŞLAMIŞ olmalı (ilk haber ≤ 16 saat): eski hikâyeye eklenen yeni haber onu güncel yapmaz
  // 22 Aralık: "toplantı bugün yapılıyor" gibi süreç başlıkları 2 saat sonra bültene girmez (o an geçmiştir)
  const fresh = stories.filter((x) => x.last_ms > since && now - (x.first_ms || x.last_ms) <= 16 * 3_600_000
    && !isClickbait(x.title) && !require('./guard').blockReason(x, now)
    && !(GELECEK_ZAMAN.test(String(x.title || '')) && now - (x.first_ms || x.last_ms) > 2 * 3_600_000));
  // Sıralama yayıncı sayısı × tazelik: Gece bülteninin manşeti sabahki (10 saatlik) haber olmasın.
  // ilk görülme ≤3 sa: tam puan, ≤8 sa: yarım, daha eski: çeyrek.
  const agirlik = (x) => { const yas = now - (x.first_ms || x.last_ms); return x.srcs.length * (yas <= 3 * 3_600_000 ? 1 : yas <= 8 * 3_600_000 ? 0.5 : 0.25); };
  // 23 Aralık: rutin "son durum" haberleri bültene girmez; aynı olay (iki deprem haberi, benzer başlıklar) bir kez girer.
  const sd = require('./sondakika-temizle');
  const picks = [];
  let depremVar = false;
  for (const x of [...fresh].sort((a, b) => agirlik(b) - agirlik(a) || b.last_ms - a.last_ms)) {
    if (picks.length >= BRIEFING_ITEMS) break;
    const t = String(x.title || '');
    if (sd.rutinBaslik(t) || /\?/.test(t)) continue; // soru başlığı ("hangi ürünler takıldı?") bültene girmez
    const deprem = sd.depremBuyuklugu(t) !== null;
    if (deprem && depremVar) continue;
    if (picks.some((p) => sd.benzer(t, p.title))) continue;
    if (deprem) depremVar = true;
    picks.push(x);
  }
  return { picks, fresh };
}

/** "5 dakikada gündem" belgesi (briefings/{gün}-{am|pm}); uygulama ekranı bunu okur. */
function buildBriefing(slot, day, stories, now, pool = stories) {
  const item = (x) => ({
    id: x.id, title: x.title, url: x.url, source: x.source || '', image: x.image || '', category_id: x.cat || '',
    sources: x.srcs.slice(0, 12), source_count: x.srcs.length, summary: x.sum || '',
  });
  // İlgi alanlarına göre kısa bölümler: her kategoriden en çok kaynaklı 3 başlık (uygulama kullanıcının seçtiklerini gösterir)
  const byCategory = {};
  for (const x of [...pool].sort((a, b) => b.srcs.length - a.srcs.length || b.last_ms - a.last_ms)) {
    if (!x.cat || x.cat === BREAKING_CATEGORY_ID) continue;
    const list = (byCategory[x.cat] = byCategory[x.cat] || []);
    if (list.length < 3) list.push(item(x));
  }
  return {
    by_category: byCategory,
    id: `${day}-${slot.key}`,
    slot: slot.key,
    title: slot.name,
    day,
    created_ms: now,
    items: stories.map(item),
  };
}

/** Bülten bildiriminin manşeti: son 24 saatte hiçbir kitleye bildirilmemiş ilk haber (hepsi gittiyse sıra değişmez). Saf. */
function mansetSec(picks = [], hafiza = [], now = Date.now()) {
  const gh = require('./gonderilen');
  const i = picks.findIndex((x) => !gh.gittiMi(hafiza, { id: x.id, basliklar: [x.title] }, ['tumu', 'dengeli', 'onemli'], now));
  return i > 0 ? [picks[i], ...picks.filter((_, j) => j !== i)] : picks;
}

/** Günün bülteni (en çok kaynağın verdiği haberler). */
function buildBulletinMessage(slot, stories, now, briefingId = '') {
  // Başlık bülten adı ("Sabah Bülteni"), gövde manşet haber (tek haber gibi); bültenin tamamı uygulamada açılır
  const top = stories[0];
  const footer = [top.source ? `Kaynak: ${top.source}` : '', stories.length > 1 ? `bültende ${stories.length - 1} haber daha` : ''].filter(Boolean).join(' · ');
  return {
    topic: BULLETIN_TOPIC,
    notification: {
      title: bultenAdi(now),
      body: trimText(temizBaslik(top.title), 160 - (footer ? footer.length + 1 : 0)) + (footer ? `\n${footer}` : ''),
      ...(top.image ? { imageUrl: top.image } : {}),
    },
    data: {
      type: 'article', category_id: top.cat || '', article_id: top.id, url: top.url, title: top.title, source: top.source,
      bulletin: '1', briefing_id: briefingId,
    },
    android: {
      priority: 'normal',
      collapseKey: 'news_bulletin',
      notification: { channelId: isQuietHour(new Date(now)) ? 'quiet' : 'news', tag: 'news_bulletin', icon: 'ic_stat_news', color: BRAND_COLOR },
    },
  };
}

/**
 * Teşhis (durum raporu için, gönderim yapmaz): son 6 saatin en çok yayıncılı hikâyeleri hangi kapıda elendi?
 * Sıra planNotifications'daki "önemli gelişme" süzgeciyle aynı.
 */
function bildirimTeshis(state = {}, { now = Date.now(), verifyMin = NOTIFY_VERIFY_DEFAULT, aiEnabled = true, limit = 12 } = {}) {
  const { dogrulukPuani } = require('./puan');
  const { scoreStory, shouldRenotify } = require('./scoring');
  const decisions = state.ai_decisions || {};
  const br = state.breaking || {};
  const night = isNightSilent(new Date(now));
  const mk = require('./make');
  return (state.stories || [])
    .filter((s) => s && s.srcs && now - (s.last_ms || 0) <= 6 * 3_600_000)
    .sort((a, b) => b.srcs.length - a.srcs.length)
    .slice(0, limit)
    .map((s) => {
      const score = scoreStory(s, { now, maxAgeMs: MAJOR_MAX_AGE_MS });
      const puan = dogrulukPuani(s, { now }).puan;
      let neden = '';
      if (score.level > LEVEL.IMPORTANT) neden = `önem düşük (${score.reason})`;
      else if (require('./guard').blockReason(s, now)) neden = `güvenlik: ${require('./guard').blockReason(s, now)}`;
      else if (verifyMin && puan < verifyMin) neden = `doğruluk puanı ${puan} < ${verifyMin}`;
      else if (night && !score.night) neden = 'gece sessizliği';
      else if (!bildirimTaze(s, now)) neden = 'bayat (6 saatten eski, eşiğe 2 saat içinde ulaşmamış ya da geçmiş süreç başlığı)';
      else if (!shouldRenotify(s, score, { now }).ok) neden = `tekrar kapısı: ${shouldRenotify(s, score, { now }).reason}`;
      else if (aiEnabled && !(decisions[s.id] && decisions[s.id].ok) && !(s.srcs.length >= 5 && (mk.genisKitle(s.title) || mk.isOlaganustu(s.title)))) neden = decisions[s.id] ? `yapay zekâ: hayır (${decisions[s.id].neden || ''})` : 'yapay zekâ kararı yok';
      else if ((br.major_count || 0) >= CALM_DAILY_CAP) neden = 'günlük sınır';
      else neden = s.notified_ms ? 'bildirildi' : 'aday (sıradaki turda)';
      return { baslik: s.title, kaynak: s.srcs.length, seviye: score.level, puan, neden, bildirildi: Boolean(s.notified_ms) };
    });
}

/**
 * Çalışma sonuçlarından gönderilecek bildirimleri seçer (saf fonksiyon; test edilir).
 * @returns {{messages: object[], nextState: object}}
 */
const NOTIFY_VERIFY_DEFAULT = 75;

function planNotifications({ results, categories, state = {}, now = Date.now(), ai = null, verifyMin = 0, gonderilen = [], atla = new Set(), devam = false }) {
  // `devam`: bildirilmiş olayın yeni gelişmesini src/devam.js kendi metniyle yollar; burada yeniden seçilmez.
  // `atla`: özeti henüz yok/içi boş haberler (src/bildirim-metni.js). Bildirime seçilmez, "gönderildi" de sayılmaz; özeti
  // düzelince sonraki turda yeniden aday olur.
  const gh = require('./gonderilen');
  const hafiza = [...gonderilen]; // son 24 saatte gidenler + bu planda eklenenler (son dakika, bülten, özet ortak)
  const planla = (m, o = {}) => { m.plan = { ham: (m.data || {}).title || '', ...o }; hafiza.push(gh.kayit(m, { now, ...o })); messages.push(m); };
  // 1.2: yalnız doğrulanmış olaylar bildirilir (app_meta/ai.verify_min; 0 = kapalı). Deprem uyarıları ayrı modülde, etkilenmez.
  const { dogrulukPuani } = require('./puan');
  const verified = (x) => !verifyMin || dogrulukPuani(x, { now }).puan >= verifyMin;
  const messages = [];
  const next = {};

  // 1) Yeni haberler → kategori kuyrukları (son dakika kategorisi hariç) ve hikâyeler
  const byCategory = new Map();
  const forStories = [];
  for (const r of results) {
    for (const a of r.addedArticles || []) {
      forStories.push(a);
      const id = a.data.category_id && a.data.category_id.id;
      if (!id || id === BREAKING_CATEGORY_ID || isClickbait(a.data.title || '')) continue;
      const category = categories.get(id);
      if (!category) continue;
      if (!byCategory.has(id)) byCategory.set(id, { name: category.name || id, articles: [] });
      byCategory.get(id).articles.push(a);
    }
    for (const a of r.breakingArticles || []) forStories.push({ ...a, breaking: true });
  }
  // 2) Hikâyeler (önem) — aynı haber farklı akışlarda tekrar gelirse yayıncı bir kez sayılır
  const { stories } = mergeStories(state.stories || [], forStories, { now, devKeys: developmentKeys });
  // Aşama 2: önem (0–100) ve ayrı doğruluk (0–100) puanı hikâyeye yazılır (bilgi; karar mantığı değişmez)
  const esik = verifyMin || NOTIFY_VERIFY_DEFAULT;
  {
    const { puanla } = require('./puan');
    for (const x of stories) {
      const onceki = x.dogruluk;
      try { puanla(x, { now }); } catch { /* puan yazılamazsa önemli değil */ }
      // Bildirim eşiğine ilk ulaştığı an (yaş bundan sayılır). Bu alan yokken eşiği geçmiş eski olaylar yeni sayılmaz.
      if (!x.esik_ms && x.dogruluk >= esik) x.esik_ms = onceki >= esik ? x.first_ms || now : now;
    }
  }

  // "Bu haberi kimler verdi?": bu çalışmada yayıncı sayısı artan (2+) hikâyeler → haber belgesine kaynak listesi
  const before = new Map((state.stories || []).map((x) => [x.id, x.srcs.length]));
  const sourceUpdates = stories
    .filter((x) => x.srcs.length >= 2 && x.srcs.length !== before.get(x.id))
    .map((x) => {
      const items = require('./importance').storyItems(x);
      const conflict = require('./trust').conflicts(x.nums);
      return {
        id: x.id,
        srcs: x.srcs.slice(0, 12),
        // Olay dosyası: aynı olaydaki her haber belgesine aynı karşılaştırma yazılır (zayıf eşleşmeler hariç)
        ids: items.filter((i) => !i.w).map((i) => i.id),
        items,
        ...(Object.keys(conflict).length ? { conflict } : {}),
      };
    });

  // 3) Puanlanmış bildirim (src/scoring.js): seviye 1 beklemeden ve sınırsız, seviye 2 aralık + günlük sınırla.
  //    Gece 23:59–08:00: yalnızca can güvenliği (deprem/savaş/saldırı/afet) gönderilir, diğerleri sabahı bekler.
  //    Seviye 3–4 hiç bildirilmez; özet ve "5 dakikada gündem" içinde görünürler.
  const br = { ...(state.breaking || {}) };
  const { day } = istanbulClock(now);
  if (br.day !== day) Object.assign(br, { day, major_count: 0, kitle_count: 0, sent_titles: [] });
  const night = isNightSilent(new Date(now));
  // Ortak hafıza: bülten/özet/başka kümede "Sadece önemli" kitlesine giden olay "bildirilmiş" sayılır; yeniden ancak
  // gerçek gelişmede (shouldRenotify) gider. Yalnız Dengeli'ye gittiyse son dakika "Sadece önemli"ye gönderilir.
  for (const s of stories) {
    if (s.notified_ms) continue;
    const e = gh.gittiMi(hafiza, { id: s.id, basliklar: [s.title] }, ['onemli'], now);
    if (!e) continue;
    Object.assign(s, { notified_ms: e.at, notified_srcs: e.n || s.srcs.length, notified_level: e.lvl || LEVEL.IMPORTANT, notify_count: 1,
      pending_dev: (s.dev || []).filter((k) => !(e.dev || []).includes(k)) });
  }
  const ranked = stories
    .map((s) => ({ s, score: scoreStory(s, { now, maxAgeMs: MAJOR_MAX_AGE_MS }) }))
    .filter(({ score }) => score.level <= LEVEL.IMPORTANT)
    .filter(({ s }) => !require('./guard').blockReason(s, now)) // Faz 1 yayın güvenliği
    .filter(({ s }) => !atla.has(s.id))
    .filter(({ s }) => verified(s)) // 1.2: teyitli (doğrulanmış) olay
    .filter(({ s }) => bildirimTaze(s, now)) // 22 Aralık: 4 saatlik "toplantı bugün yapılıyor" bildirimi gitti
    .filter(({ score }) => !night || score.night)
    .map((e) => ({ ...e, gate: shouldRenotify(e.s, e.score, { now }) }))
    .filter((e) => e.gate.ok && !(devam && e.s.notified_ms))
    .sort((a, b) => a.score.level - b.score.level
      || Number(b.score.night) - Number(a.score.night)
      || b.s.srcs.length - a.s.srcs.length
      || require('./trust').velocity(b.s, now) - require('./trust').velocity(a.s, now)
      || b.s.last_ms - a.s.last_ms);
  // Karar: yapay zekâ açıksa (ai.enabled) calm bildirimini Gemini seçer (src/ai-notify.js); kararı olmayan adaylar
  // aiPending ile döner, çağıran Gemini'ye sorup planı yeniden kurar. Kapalıysa eski kurallar.
  // Her iki durumda calm için günlük sınır KRİTİK dahil CALM_DAILY_CAP; yalnız gece/can güvenliği kararı aşabilir.
  const { pruneDecisions, MAX_CANDIDATES } = require('./ai-notify');
  const decisions = { ...pruneDecisions(state.ai_decisions, now), ...((ai && ai.decisions) || {}) };
  next.ai_decisions = decisions;
  const capOk = () => (br.major_count || 0) < CALM_DAILY_CAP && now - (br.last_major_at || 0) >= MAJOR_COOLDOWN_MS;
  // Geniş kitleyi doğrudan ilgilendiren haber (5+ yayıncı) sınır dolmuş olsa da gider (günde en çok GENIS_KITLE_EK)
  const kitleOk = (s) => require('./make').genisKitle(s.title) && s.srcs.length >= 5 && (br.kitle_count || 0) < GENIS_KITLE_EK
    && now - (br.last_major_at || 0) >= 10 * 60_000;
  let pick = null;
  if (ai && ai.enabled) {
    next.aiPending = ranked.filter((e) => !decisions[e.s.id]).slice(0, MAX_CANDIDATES).map((e) => ({ story: e.s, score: e.score }));
    // Hızlı şerit: geniş kitle haberi ya da olağanüstü olay 5+ yayıncıdaysa yapay zekâ kararı beklenmez/aşılır
    // (22 Aralık: asgari ücret açıklaması bildirimi kaçtı)
    const acil = (x) => x.srcs.length >= 5 && (require('./make').genisKitle(x.title) || require('./make').isOlaganustu(x.title));
    const chosen = ranked
      .filter((e) => (decisions[e.s.id] && decisions[e.s.id].ok) || acil(e.s))
      .filter((e) => !night || (decisions[e.s.id] && decisions[e.s.id].gece))
      .find((e) => (decisions[e.s.id] && decisions[e.s.id].gece) || capOk() || kitleOk(e.s));
    if (chosen) {
      const d = decisions[chosen.s.id] || { kritik: false, gece: false, neden: 'hızlı şerit (geniş kitle/olağanüstü, 5+ yayıncı)' };
      pick = { ...chosen, score: { ...chosen.score, level: d.kritik || d.gece ? LEVEL.CRITICAL : LEVEL.IMPORTANT, night: d.gece, reason: `AI: ${d.neden}` } };
    }
  } else {
    pick = ranked.find(({ s, score }) => (score.level === LEVEL.CRITICAL && score.night) || capOk() || kitleOk(s)) || null;
  }
  if (pick) {
    const { s, score, gate } = pick;
    if (!capOk() && kitleOk(s)) br.kitle_count = (br.kitle_count || 0) + 1; // sınır dışı geniş kitle hakkı
    const m = buildMajorMessage(s, now, score);
    const gelisme = Boolean(s.notified_ms);
    if (gelisme) m.notification.title = require('./devam').GELISME_BASLIK;
    if (!gelisme && gh.gittiMi(hafiza, { id: s.id, basliklar: [s.title] }, ['dengeli'], now)) {
      m.condition = `'${topicFor(BREAKING_CATEGORY_ID)}' in topics && 'lvl_important' in topics`;
    }
    planla(m, { tur: gelisme ? 'gelisme' : 'onemli', story: s });
    // Bildirim geçmişi: tekrar yalnız gerçek gelişmede açılır (scoring.shouldRenotify).
    s.notified_ms = now;
    s.notified_level = score.level;
    s.notified_srcs = s.srcs.length;
    s.notify_count = (s.notify_count || 0) + 1;
    s.pending_dev = [];
    s.major_ms = now; // eski alan: geriye uyum
    br.last_major_at = now;
    br.major_count = (br.major_count || 0) + 1;
    br.sent_titles = [...(br.sent_titles || []), s.title].slice(-12);
    next.last_pick = { id: s.id, level: score.level, reason: score.reason, why: gate.reason };
  }

  // 4) Son dakika ("Tümü"), 10 dk aralıkla. 25 Aralık: tek yayıncının "son dakika" akışı yetmez; OLAY 3+ yayıncıda
  //    olmalı (4,5+ deprem 2+) ve yalnız olağanüstü olay ya da geniş kitle haberi (sondakika-temizle.seviye) gider.
  const mkM = require('./make');
  const sdM = require('./sondakika-temizle');
  const hakemler = Object.fromEntries(Object.entries(state.hakem || {}).filter(([, d]) => d && now - (d.at || 0) < 24 * 3_600_000));
  next.hakem = hakemler;
  const minor = stories
    .filter((s) => !atla.has(s.id))
    .filter((s) => now - (s.last_ms || 0) < 60 * 60_000 && now - (s.first_ms || s.last_ms || 0) < MAX_BREAKING_AGE_MS)
    .filter((s) => s.id !== br.last_minor_id && !isClickbait(s.title || '') && !isRoutine(s.title || ''))
    .filter((s) => { const sv = sdM.seviye({ title: s.title, brief: { n: s.srcs.length } }); return sv === 'flas' || (sv && mkM.genisKitle(s.title)); })
    .filter((s) => !(hakemler[s.id] && hakemler[s.id].acil === false && !mkM.genisKitle(s.title))) // FLAŞ hakemi reddetti
    .filter((s) => bildirimTaze(s, now) && !require('./guard').blockReason(s, now))
    .filter((s) => !similarToRecent(s.title, br.minor_recent, now) && !gh.gittiMi(hafiza, { id: s.id, basliklar: [s.title] }, ['tumu'], now))
    .sort((a, b) => b.srcs.length - a.srcs.length || b.last_ms - a.last_ms);
  if (!night && minor.length && now - (br.last_minor_at || 0) >= BREAKING_COOLDOWN_MS) {
    const s = minor[0];
    const articles = [{ id: s.id, data: { title: s.title, summary: s.sum || '', original_url: s.url, source_name: s.source, image_url: s.image,
      has_original_image: Boolean(s.image), published_at: { toMillis: () => s.last_ms } } }];
    const msg = buildNewsMessage({ categoryId: BREAKING_CATEGORY_ID, categoryName: 'Son Dakika', articles, breaking: true, now: new Date(now) });
    delete msg.topic;
    msg.condition = `'${topicFor(BREAKING_CATEGORY_ID)}' in topics && '${PROFILES.all.level}' in topics`;
    planla(msg, { tur: 'son_dakika', story: s });
    br.last_minor_at = now;
    br.last_minor_id = s.id;
    br.minor_recent = [...(br.minor_recent || []).filter((x) => now - x.at < MINOR_DUP_MS), { t: String(s.title || '').slice(0, 160), at: now }].slice(-30);
  }
  next.breaking = br;

  // 5) Bülten (sabah / akşam)
  const bul = { ...(state.bulletin || {}) };
  const { slot, slotDay, key, inWindow } = bulletinSlot(now);
  let briefing = null;
  if (bul.briefing_key !== key || (inWindow && bul.last !== key)) {
    const { picks, fresh } = pickBriefingStories(stories, now);
    if (picks.length >= 2) {
      briefing = buildBriefing(slot, slotDay, picks, now, fresh);
      bul.briefing_key = key;
      // Bildirim yalnızca bülten saatinde ve bildirimli dilimde (öğle/gece yalnız belge)
      if (inWindow && bul.last !== key && slot.notify !== false) {
        planla(buildBulletinMessage(slot, mansetSec([...picks.slice(0, BULLETIN_ITEMS)].sort((a, b) => Number(atla.has(a.id)) - Number(atla.has(b.id))), hafiza, now), now, briefing.id), { tur: 'bulten', anahtar: `bulten:${key}` });
        bul.last = key;
        bul.last_ms = now;
      }
    }
  }
  next.bulletin = bul;

  // 6) Kategori özetleri en son: aynı turda son dakika ya da bültenle giden haber özete girmez
  for (const [k, profile] of Object.entries(PROFILES)) {
    const { messages: m, state: s } = planDigest(profile, state[k] || {}, byCategory, now, (verifyMin ? stories.filter(verified) : stories).filter((x) => !atla.has(x.id)), hafiza);
    for (const x of m) planla(x, { tur: 'ozet' });
    next[k] = s;
  }
  next.stories = pruneStories(stories, { now, keepSinceMs: bul.last_ms });

  return { messages, nextState: next, briefing, sourceUpdates };
}

/**
 * FCM'e giden biçim: Android'de VERİ mesajı (uygulama bildirimi kendisi kurar, "Daha az bildirim" düğmesiyle),
 * iOS'ta apns uyarısı. İç biçim (notification alanlı) kayıt ve testler için korunur.
 */
function toWire(m) {
  // Yabancı alfabe (yapay zekâ hatası) bildirimde görünmez: o harfler atılır
  const temiz = (t) => String(t || '').replace(/[\p{Script=Han}\p{Script=Hiragana}\p{Script=Katakana}\p{Script=Hangul}\p{Script=Cyrillic}\p{Script=Arabic}\p{Script=Greek}\p{Script=Hebrew}\p{Script=Thai}\p{Script=Devanagari}、。「」]+/gu, '').trim();
  const n = { ...m.notification, title: temiz(m.notification.title), body: temiz(m.notification.body) };
  const an = (m.android && m.android.notification) || {};
  const data = {};
  for (const [k, v] of Object.entries(m.data || {})) data[k] = String(v ?? '');
  Object.assign(data, {
    kind: 'news_alert',
    n_title: n.title,
    n_body: n.body || '',
    // 24 Aralık: bildirimde görsel gösterilmez (alakasız stok fotoğraf haberi yanlış temsil ediyordu); yalnız metin
    n_image: '',
    n_channel: an.channelId || 'news',
    n_tag: an.tag || '',
  });
  return {
    ...(m.token ? { token: m.token } : m.topic ? { topic: m.topic } : { condition: m.condition }),
    data,
    android: { priority: (m.android && m.android.priority) || 'normal', collapseKey: m.android && m.android.collapseKey, ttl: m.ttlMs || 6 * 3_600_000 },
    apns: {
      headers: { 'apns-priority': an.channelId === 'quiet' ? '5' : '10' },
      payload: {
        aps: {
          alert: { title: n.title, body: n.body || '' },
          // iPhone: son dakika ayrı, diğer haber bildirimleri tek grupta (yığın) toplanır.
          'thread-id': an.channelId === 'breaking_news' ? 'breaking' : an.tag === 'news_bulletin' ? 'bulletin' : 'news',
          // Gece (quiet kanalı): sessiz ve pasif; aksi halde varsayılan ses.
          ...(an.channelId === 'quiet' ? { 'interruption-level': 'passive' } : { sound: 'default' }),
        },
      },
    },
  };
}

/** Bülten gövdesi: AI özeti varsa özet + ilk iki başlık, yoksa başlık listesi (saf fonksiyon). */
function withAiSummary(message, aiSummary) {
  // Bülten bildirimi artık tek haber biçiminde (başlık: bülten adı, gövde: manşet); AI özeti uygulamadaki bültende
  if (message && message.notification && !String(message.notification.body || '').includes('• ')) return message;
  if (!message || !aiSummary) return message;
  const lines = String(message.notification.body || '').split('\n').filter((l) => l.startsWith('• ')).slice(0, 2);
  return { ...message, notification: { ...message.notification, body: [trimText(aiSummary, 320), ...lines].join('\n') } };
}

/**
 * Gündem belgesi (+ Gemini AI özeti) ve "kimler verdi" listeleri. Haber silinmişse (telif/temizlik) güncelleme atlanır —
 * belge yeniden oluşturulmaz (update kullanılır). Hata bildirimleri bozmaz.
 * `notified`: bu bülten bildirim olarak gönderildi → social.js Make'e de bir kez iletir.
 * @returns {Promise<string>} AI özeti (yoksa boş)
 */
async function writeExtras(db, briefing, sourceUpdates = [], { notified = false, summarize } = {}) {
  let aiSummary = '';
  try {
    if (briefing) briefing = await aiBriefing(db, briefing);
    if (briefing) {
      const { Timestamp } = require('firebase-admin/firestore');
      try {
        aiSummary = await (summarize || require('./gemini').summarizeBriefing)(briefing.items, { db });
      } catch (err) {
        logger.warn('AI özeti alınamadı', { error: err.message });
      }
      // Hibrit editör (varsayılan off). Anahtar bülten kimliği: writeExtras'ı çağıran iki iş (bildirim turu ve
      // ensureBriefing) aynı dilim için en çok BİR ücretli çağrı yapar (geçitteki atomik claim + önbellek).
      try {
        const hb = await require('./hibrit-editor').hibritUygula({ db, aiCfg: await require('./gemini').loadAiConfig(db), role: 'bulten',
          jobKey: `bulten:${briefing.id}`, sources: (briefing.items || []).map((i) => ({ id: i.id, title: i.title, summary: i.summary || '' })),
          context: async () => ({ hafiza: await require('./akis').loadHistory(db, Date.now()) }), freeValue: aiSummary || null });
        if (hb && hb.uygula) aiSummary = hb.status === 'ready' ? hb.value : '';
        if (require('./guard').yabanciAlfabe(aiSummary)) aiSummary = ''; // yabancı alfabeli özet yayınlanmaz
      } catch (err) {
        logger.warn('Hibrit editör atlandı', { error: err.message });
      }
      const doc = { ...briefing, ai_summary: aiSummary, notified, created_at: Timestamp.fromMillis(briefing.created_ms) };
      await db.doc(`briefings/${briefing.id}`).set(doc);
      await db.doc('briefings/latest').set(doc);
    }
    await Promise.allSettled(
      sourceUpdates.flatMap((u) => [...new Set([u.id, ...(u.ids || [])])].map((id) => db.doc(`articles/${id}`).update({
        also_by: u.srcs,
        source_count: u.srcs.length,
        ...(u.items ? { story_id: u.id, story_items: u.items, story_conflict: u.conflict || {} } : {}),
      }))),
    );
  } catch (err) {
    logger.warn('Gündem/kaynak listesi yazılamadı', { error: err.message });
  }
  return aiSummary;
}

/**
 * Bülten maddeleri: olayın yapay zekâ başlığı varsa yayıncı başlığının yerine; görsel yalnız lisanslı olay görseli
 * (yoksa boş — yayıncı fotoğrafı kullanılmaz). Okunamayan madde olduğu gibi kalır (görseli kaldırılır).
 */
async function aiBriefing(db, briefing) {
  const items = await Promise.all((briefing.items || []).map(async (i) => {
    const out = { ...i, image: '' };
    try {
      const a = (await db.doc(`articles/${i.id}`).get()).data() || {};
      out.title = a.ai_title || temizBaslik(i.title); // yayıncı başlığı kalırsa "Son dakika:" öneki ve ünlem atılır
      if (a.visual && a.visual.url) out.image = a.visual.url;
      if (a.verified === true) out.verified = true;
    } catch { /* madde korunur */ }
    return out;
  }));
  return { ...briefing, items };
}

/**
 * 1.1.1 (telif + Apple 4.2.2): bildirimde yayıncı başlığı ve fotoğrafı kullanılmaz. Olayın yapay zekâ başlığı
 * (articles/{id}.ai_title) varsa gövdedeki yayıncı başlığının yerine konur; görsel yalnız olayın lisanslı görseli
 * (visual.url) — yoksa bildirim görselsiz gider. Okunamazsa mesaj yalnız görselsiz hâle getirilir.
 */
async function polishWithAi(db, messages) {
  const out = [];
  for (const m of messages) {
    const data = { ...(m.data || {}) };
    const n = { ...(m.notification || {}) };
    delete n.imageUrl;
    const id = data.article_id;
    if (id) {
      try {
        const a = (await db.doc(`articles/${id}`).get()).data() || {};
        const ai = String(a.ai_title || '').trim();
        const pub = String(data.title || a.title || '').trim();
        if (ai && pub) {
          const probe = pub.slice(0, 30);
          n.body = String(n.body || '').split('\n').map((line) => {
            const at = line.indexOf(probe);
            if (at < 0) return line;
            return line.slice(0, at) + trimText(ai, Math.max(60, line.length - at + 10));
          }).join('\n');
          data.title = ai;
        }
        if (a.visual && a.visual.url) n.imageUrl = a.visual.url;
      } catch { /* görselsiz, yayıncı başlığı korunur */ }
    }
    out.push({ ...m, data, notification: n });
  }
  return out;
}

/**
 * FLAŞ hakemi (src/flas-hakemi.js): "SON DAKİKA" etiketli mesajlar için karar. "Acil değil" → önemli gelişme olarak
 * gider; "Tümü"ye giden olağanüstü olay iddiası ise hiç gitmez. Karar 24 saat saklanır (nextState.hakem) ve haberin
 * FLAŞ etiketi de kalkar (articles.sd_hakem=false). Hakem yanıt vermezse mesaj kurallarla kaldığı gibi gider.
 */
async function flasDenetle(db, messages, nextState, { aiCfg = {}, now = Date.now(), hakem, acik = true } = {}) {
  const out = [];
  const kararlar = (nextState.hakem = nextState.hakem || {});
  for (const m of messages) {
    const id = (m.data || {}).article_id;
    const story = id && (nextState.stories || []).find((s) => s.id === id);
    if (!acik || !story || m.notification.title !== BREAKING_TITLE) { out.push(m); continue; }
    let d = kararlar[id];
    if (!d) {
      try { d = await (hakem || require('./flas-hakemi').flasMi)(db, story, { aiCfg, now }); } catch { d = null; }
      if (d && typeof d.acil === 'boolean') {
        kararlar[id] = { acil: d.acil, kim: d.kim || '', at: now };
        if (!d.acil) await db.doc(`articles/${id}`).update({ sd_hakem: false }).catch(() => {});
      }
    }
    if (!d || d.acil !== false) { out.push(m); continue; }
    logger.info('FLAŞ hakemi: acil değil', { baslik: story.title, kim: d.kim, neden: d.neden });
    if ((m.plan || {}).tur === 'son_dakika' && !require('./make').genisKitle(story.title)) continue;
    out.push({ ...m, notification: { ...m.notification, title: ONEMLI_TITLE } });
  }
  return out;
}

/** Bildirimleri gönderir ve durumu kaydeder. Hata bildirimi çekimi bozmaz. */
/** app_meta/ai.notify_ai (vars. true): calm bildirimlerini Gemini seçsin mi. */
async function aiNotifyEnabled(db) {
  try {
    const d = (await db.doc('app_meta/ai').get()).data() || {};
    require('./trust').setOverrides(d.guven);
    return d.enabled !== false && d.notify_ai !== false;
  } catch {
    return false;
  }
}

async function sendNewsNotifications(db, results, categories, { messaging = getMessaging(), now = Date.now(), summarize, judge, hakem, devamGen } = {}) {
  const gh = require('./gonderilen');
  const ref = db.doc('notify_state/news');
  try {
    const snap = await ref.get();
    const state = snap.data() || {};
    const aiEnabled = (await aiNotifyEnabled(db)) && Boolean(process.env.GEMINI_API_KEY || judge);
    const aiCfg = (await db.doc('app_meta/ai').get().catch(() => null))?.data?.() || {};
    // Bildirim eşiği uygulama akışı eşiğinden AYRI (Aralık 2026): akışa daha çok olay girerken (verify_min düşük)
    // bildirimler yalnız güçlü doğrulanmış olaylarda kalır. Ayar: app_meta/ai.notify_verify_min (vars. 75).
    const verifyMin = aiCfg.notify_verified === false ? 0 : Number(aiCfg.notify_verify_min) || NOTIFY_VERIFY_DEFAULT;
    const gonderilen = await gh.oku(db, now);
    const sosyal = (await db.doc('app_meta/social').get().catch(() => null))?.data?.() || {};
    const devam = aiEnabled && sosyal.devam !== false; // "Yeni gelişme" / "Düzeltme" bildirimleri
    let planned = planNotifications({ results, categories, state, now, ai: { enabled: aiEnabled }, verifyMin, gonderilen, devam });
    let kararlar;
    const pending = planned.nextState.aiPending || [];
    if (aiEnabled && pending.length) {
      // Gemini'ye bugün gönderilenlerle birlikte adayları sor, kararlarla planı yeniden kur (plan saf fonksiyondur).
      const { judgeCandidates } = require('./ai-notify');
      const sentToday = ((state.breaking || {}).day === istanbulClock(now).day && (state.breaking || {}).sent_titles) || [];
      const { decisions, error } = await judgeCandidates(pending, sentToday, { db, now, generate: judge });
      if (error) logger.warn('AI bildirim editörü yanıt vermedi, kurallar kullanıldı', { error });
      kararlar = decisions;
      planned = planNotifications({ results, categories, state, now, ai: { enabled: true, decisions }, verifyMin, gonderilen, devam });
      logger.info('AI bildirim kararları', { decisions: Object.entries(decisions).map(([id, d]) => `${id.slice(0, 6)}:${d.ok ? 'GÖNDER' : 'hayır'}${d.kritik ? '/kritik' : ''} ${d.neden}`) });
    }
    // Özeti henüz yazılmamış ya da içi boş ("takımların rakipleri belirlendi") haber bildirilmez: o haber atlanıp plan
    // yeniden kurulur, sıradaki haber seçilir. Atlanan haber "gönderildi" sayılmaz; özeti düzelince yeniden aday olur.
    const bm = require('./bildirim-metni');
    const okunan = new Map();
    const atla = new Set();
    const bekleyen = [];
    for (let i = 0; i < 12 && planned.messages.length; i += 1) {
      const yeni = (await bm.bosHaberler(db, planned.messages, { cache: okunan, sonDakika: BREAKING_TITLE })).filter((x) => !atla.has(x.id));
      if (!yeni.length) break;
      for (const x of yeni) { if (!atla.has(x.id)) bekleyen.push({ ...x, at: now }); atla.add(x.id); }
      planned = planNotifications({ results, categories, state, now, ai: { enabled: aiEnabled, ...(kararlar ? { decisions: kararlar } : {}) }, verifyMin, gonderilen, atla, devam });
    }
    if (bekleyen.length) logger.info('Bildirim bekletildi (özet yok/içi boş)', { haberler: bekleyen.map((x) => `${x.neden}: ${x.t}`) });
    planned.nextState.bekleyen = [...(state.bekleyen || []).filter((x) => !atla.has(x.id) && now - x.at < 24 * 3_600_000), ...bekleyen].slice(-20);
    delete planned.nextState.aiPending;
    // Doğrulama kuyruğu: tek kaynaklı iddialar otomatik yayımlanmaz, patron raporunda listelenir.
    try {
      const g = require('./guard');
      const claims = (planned.nextState.stories || []).filter((s) => !s.vq && now - (s.last_ms || 0) < 3 * 3_600_000
        && g.isUnverifiedClaim(s.title, s.sum, (s.srcs || []).length));
      if (claims.length) {
        await g.queueForVerification(db, claims, now);
        for (const s of claims.slice(0, 5)) s.vq = true;
      }
    } catch (err) {
      logger.warn('Doğrulama kuyruğu yazılamadı', { error: err.message });
    }
    const { nextState, briefing, sourceUpdates } = planned;
    const hasBulletin = planned.messages.some((m) => m.topic === BULLETIN_TOPIC);
    const aiSummary = await writeExtras(db, briefing, sourceUpdates, { notified: hasBulletin, summarize });
    // Bülten bildirimine AI özeti eklenir (özet yoksa başlık listesi kalır).
    let messages = await polishWithAi(db, planned.messages.map((m) => (m.topic === BULLETIN_TOPIC ? withAiSummary(m, aiSummary) : m)));
    // FLAŞ hakemi: "SON DAKİKA" başlıklı bildirim gitmeden önce "şu an gerçekten acil mi?" denetimi
    messages = await flasDenetle(db, messages, nextState, { aiCfg, now, hakem, acik: aiEnabled });
    // Son biçim: üstte haber, altta 1–2 cümle özet ve kaynak. Hakemin "acil değil" dediği haberin özeti yoksa gitmez.
    {
      const bos = new Set((await bm.bosHaberler(db, messages.filter((m) => m.topic !== BULLETIN_TOPIC), { cache: okunan, sonDakika: BREAKING_TITLE })).map((x) => x.id));
      for (const s of nextState.stories || []) if (bos.has(s.id) && s.notified_ms === now) delete s.notified_ms;
      messages = messages.filter((m) => m.topic === BULLETIN_TOPIC || !bos.has((m.data || {}).article_id));
      messages = await Promise.all(messages.map(async (m) => bm.bicimle(m, await bm.haberOku(db, (m.data || {}).article_id || '-', okunan))));
    }
    if (sosyal.devam_dene === true) await require('./devam').devamDene(db, { now, gen: devamGen }).catch((err) => logger.warn('Devam denemesi', { error: err.message }));
    // Bildirdiğimiz haberin devamı: metni hazır gelir ("YENİ GELİŞME" / "DÜZELTME"). Hatası diğer bildirimleri bozmaz.
    if (devam) {
      try {
        const { haberOf, runDevam } = require('./devam');
        const haberler = results.flatMap((r) => [...(r.addedArticles || []), ...(r.breakingArticles || [])]).map((a) => haberOf(a, now));
        messages.push(...await runDevam(db, { haberler, stories: nextState.stories, gonderilen, now, gece: isNightSilent(new Date(now)), sahip: sosyal.owner_chat_id, gen: devamGen }));
      } catch (err) { logger.warn('Haberin devamı çalışmadı', { error: err.message }); }
    }
    // Ortak hafıza: göndermeden hemen önce sahiplenilir (aynı anda çalışan bülten işi ya da aynı metin ikinci kez gidemez)
    const kayitlar = messages.map((m) => gh.kayit(m, { now, ...(m.plan || {}) }));
    const engeller = messages.length ? await gh.sahiplen(db, kayitlar, now) : [];
    if (engeller.some(Boolean)) logger.info('Tekrar bildirim engellendi', { engeller: engeller.map((e, i) => (e ? `${e}: ${kayitlar[i].a.slice(0, 60)}` : '')).filter(Boolean) });
    messages = messages.filter((_, i) => !engeller[i]);
    await Promise.allSettled(messages.filter((m) => m.once).map((m) => m.once())); // uygulamadaki haber bildirimden önce düzelir
    const alinan = kayitlar.filter((_, i) => !engeller[i]);
    if (messages.length === 0) {
      await ref.set(nextState); // kuyruk ve hikâyeler her çalışmada güncellenir (birleştirme değil: silinenler gitsin)
      return { sent: 0 };
    }
    let res;
    try { res = await messaging.sendEach(messages.map(toWire)); } catch (err) { await gh.birak(db, alinan).catch(() => {}); throw err; }
    await ref.set(nextState);
    await require('./notification-log').logSentMessages(db, messages, res.responses, { now });
    const failed = res.responses.filter((r) => !r.success).map((r) => r.error && r.error.message);
    if (res.failureCount > 0) {
      // Patron raporu için gönderim hatası sayacı (gün bazında)
      try {
        const { day } = istanbulClock(now);
        const h = (await db.doc('notify_state/health').get()).data() || {};
        await db.doc('notify_state/health').set({ notify_failed_day: day, notify_failed: (h.notify_failed_day === day ? h.notify_failed || 0 : 0) + res.failureCount, notify_last_error: String(failed[0] || '').slice(0, 160) }, { merge: true });
      } catch { /* önemli değil */ }
    }
    logger.info('Haber bildirimleri gönderildi', {
      sent: res.successCount,
      failed: res.failureCount,
      targets: messages.map((m) => m.topic || m.condition),
      ...(failed.length ? { errors: failed } : {}),
    });
    return { sent: res.successCount, failed: res.failureCount, targets: messages.map((m) => m.topic || m.condition) };
  } catch (err) {
    logger.error('Haber bildirimi gönderilemedi', { error: err.message });
    return { sent: 0, error: err.message };
  }
}

module.exports = {
  buildMajorMessage, bildirimTeshis, bildirimTaze, mansetSec, flasDenetle,
  polishWithAi,
  aiBriefing,
  planDigest,
  similarToRecent,
  BREAKING_TITLE,
  BULLETIN_SLOTS,
  bultenAdi,
  temizBaslik,
  BULLETIN_ITEMS,
  bulletinSlot,
  pickBriefingStories,
  buildBriefing,
  buildBulletinMessage,
  writeExtras,
  withAiSummary,
  CALM_TOPIC,
  BULLETIN_TOPIC,
  PROFILES,
  buildDigestMessage,
  DIGEST_GAP_MS,
  buildNewsMessage,
  planNotifications,
  sendNewsNotifications,
  toWire,
  topicFor,
  istanbulClock,
  CATEGORY_COOLDOWN_MS,
  BREAKING_COOLDOWN_MS,
  MAJOR_DAILY_CAP,
  CALM_DAILY_CAP,
};
