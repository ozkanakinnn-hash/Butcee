'use strict';

/**
 * RSS → Firestore aktarımı ve mükerrer (duplicate) kontrolü.
 *
 * Mükerrer kontrolü 3 katmanlıdır:
 *  1. Belge kimliği = normalleştirilmiş original_url'nin hash'i. Aynı URL ikinci kez
 *     `create()` edilemez (Firestore ALREADY_EXISTS döner) → yarış durumunda bile güvenli.
 *  2. Yazmadan önce bu kimlikler `getAll` ile topluca okunur; var olanlar atlanır
 *     (gereksiz yazma maliyeti oluşmaz).
 *  3. content_hash (başlık + yayın günü) ile `in` sorgusu: aynı haber farklı URL ile
 *     (mobil adres, farklı kaynak) gelirse yine eklenmez.
 */

const { FieldValue, Timestamp } = require('firebase-admin/firestore');
const { logger } = require('firebase-functions');
const { fetchFeed } = require('./feed');
const {
  stripHtml,
  truncate,
  cleanTitle,
  normalizeUrl,
  extractImage,
  articleIdForUrl,
  contentHash,
  parsePublishedAt,
  searchKeywords,
} = require('./text');

const MAX_ITEMS_PER_FEED = 40;
const MAX_ARTICLE_AGE_DAYS = 7;
const FIRESTORE_IN_LIMIT = 30;
const SOURCE_CONCURRENCY = 5;
const BREAKING_CATEGORY_ID = 'son-dakika';
/**
 * 22 Aralık 2026: yayıncıların bu "son dakika/manşet" akışları aslında genel haber akışı (TRT 70, AA güncel 46,
 * Habertürk manşet 41 haber/gün). Son dakika kaynağı sayılmazlar; normal gündem kaynağı gibi işlenirler.
 * Gerçek editör seçimi son dakika akışları (NTV, Sözcü: günde 3–5 haber) sinyal olarak kalır.
 */
const GENEL_AKIS = new Set(['aa-guncel', 'haberturk-manset', 'trt-son-dakika']);
const sonDakikaKaynagi = (source = {}) => source.is_breaking === true && !GENEL_AKIS.has(source.id);
/**
 * Okuma kotası koruması: kaynağın bir önceki çalışmada gördüğü en yeni haberden bu kadar eski
 * haberler zaten işlenmiştir; veritabanına sorulmadan atlanır (geç yayınlananlar için pay bırakılır).
 */
const SEEN_WINDOW_MS = 45 * 60 * 1000;

/**
 * Bir RSS öğesini `articles` belgesine çevirir. Başlığı veya geçerli bağlantısı
 * olmayan öğeler için null döner.
 */
function buildArticle(item, { source, categoryRef, placeholderImageUrl, feedLink, now = new Date() }) {
  const originalUrl = normalizeUrl(item.link || item.guid || (item.id && String(item.id)));
  const title = cleanTitle(item.title);
  if (!originalUrl || !title) return null;

  const publishedAt = parsePublishedAt(item, now);
  if (now.getTime() - publishedAt.getTime() > MAX_ARTICLE_AGE_DAYS * 86_400_000) return null;

  // rss-parser, RSS <description> alanını `content` olarak da verir; Atom'da `summary` kullanılır.
  const rawSummary = item.description || item.summary || item.content || item.contentEncoded || '';
  let summary = truncate(stripHtml(rawSummary));
  if (summary === title) summary = '';

  // Telif: kaynak görsel kullanımına izin vermiyorsa (`sources.allow_images: false`) yayıncının görseli
  // alınmaz, kategori görseli kullanılır.
  const publisherImage = source.allow_images === false ? '' : extractImage(item, feedLink || originalUrl);
  const imageUrl = publisherImage || placeholderImageUrl || '';

  return {
    id: articleIdForUrl(originalUrl),
    data: {
      title,
      summary,
      image_url: imageUrl,
      has_original_image: imageUrl !== '' && imageUrl !== placeholderImageUrl,
      original_url: originalUrl,
      source_name: source.source_name || '',
      source_id: source.id,
      source_logo_url: source.logo_url || '',
      category_id: categoryRef || null,
      published_at: Timestamp.fromDate(publishedAt),
      content_hash: contentHash(title, publishedAt),
      search_keywords: searchKeywords(title, source.source_name || ''),
      // Yerel haberler: başlık/özette geçen iller (yoksa alan yazılmaz)
      ...(() => {
        const cities = require('./cities').citiesFor({ title, summary, sourceCity: source.city || '' });
        return cities.length ? { cities } : {};
      })(),
      // "Son Dakika" kaynaklarından gelen haberler işaretlenir; uygulamadaki Son Dakika sekmesi
      // orderBy('breaking_at') ile yalnızca bu alana sahip haberleri listeler (ek dizin gerekmez).
      ...(source.is_breaking ? { breaking_at: Timestamp.fromDate(publishedAt) } : {}),
      // Yalnızca kendi konu sekmesinde gösterilecek kaynak (Investing → Ekonomi); Tümü akışında görünmez.
      ...(source.topic_only ? { topic_only: true } : {}),
    },
  };
}

function chunk(array, size) {
  const out = [];
  for (let i = 0; i < array.length; i += size) out.push(array.slice(i, i + size));
  return out;
}

/** Aynı akış içindeki tekrarları (aynı kimlik veya aynı content_hash) eler. */
function dedupeWithinBatch(articles) {
  const seenIds = new Set();
  const seenHashes = new Set();
  return articles.filter((a) => {
    if (seenIds.has(a.id) || seenHashes.has(a.data.content_hash)) return false;
    seenIds.add(a.id);
    seenHashes.add(a.data.content_hash);
    return true;
  });
}

const existingEntry = (snap, candidate) => {
  const cat = snap.get('category_id');
  return {
    ref: snap.ref,
    hasBreaking: snap.get('breaking_at') != null,
    categoryId: cat ? (typeof cat === 'string' ? cat.split('/').pop() : cat.id) : null,
    tasindi: snap.get('kategori_ilk') != null, // sekmesi içeriğe göre düzeltildi (editor-ozet.konuUygula)
    candidate,
  };
};

/** Genel kategoriler: haber aynı zamanda konu kategorisinde (Ekonomi, Spor…) yayınlanmışsa oraya taşınır. */
const GENERAL_CATEGORY_IDS = new Set(['gundem', BREAKING_CATEGORY_ID]);

/**
 * Adayları veritabanıyla karşılaştırır.
 * @returns {{fresh: Array, existing: Array<{ref, hasBreaking: boolean, candidate}>}}
 *   fresh: yazılacak yeni haberler; existing: zaten var olanlar (Son Dakika işareti için).
 */
async function findExisting(db, articles) {
  if (articles.length === 0) return { fresh: [], existing: [] };
  const col = db.collection('articles');
  const existing = [];

  const snaps = await db.getAll(...articles.map((a) => col.doc(a.id)), { fieldMask: ['content_hash', 'breaking_at', 'category_id', 'kategori_ilk'] });
  const byId = new Map(snaps.filter((s) => s.exists).map((s) => [s.id, s]));
  let remaining = [];
  for (const a of articles) {
    const snap = byId.get(a.id);
    if (snap) existing.push(existingEntry(snap, a));
    else remaining.push(a);
  }

  const byHash = new Map();
  for (const hashes of chunk(remaining.map((a) => a.data.content_hash), FIRESTORE_IN_LIMIT)) {
    const qs = await col.where('content_hash', 'in', hashes).select('content_hash', 'breaking_at', 'category_id', 'kategori_ilk').get();
    qs.forEach((d) => byHash.set(d.get('content_hash'), d));
  }
  const fresh = [];
  for (const a of remaining) {
    const snap = byHash.get(a.data.content_hash);
    if (snap) existing.push(existingEntry(snap, a));
    else fresh.push(a);
  }
  return { fresh, existing };
}

/**
 * Son Dakika kaynağında görülen ama başka bir akıştan önce kaydedilmiş haberleri işaretler.
 * Yalnızca işareti olmayanlara yazılır (her haber en fazla bir kez güncellenir).
 */
async function markBreaking(db, existing) {
  const targets = existing.filter((e) => !e.hasBreaking);
  if (targets.length === 0) return 0;
  const batch = db.batch();
  targets.forEach((e) => batch.update(e.ref, { breaking_at: e.candidate.data.published_at }));
  await batch.commit();
  return targets.length;
}

/**
 * Yayıncılar aynı haberi hem genel (Gündem/Son Dakika) hem konu akışında (Ekonomi vb.) yayınlar.
 * Haber önce genel akıştan kaydedildiyse konu kategorisi boş kalıyordu → konu kategorisine taşınır.
 * Son Dakika sekmesi `breaking_at` alanına baktığı için taşınan haber orada da görünmeye devam eder.
 */
async function reassignToTopicCategory(db, existing, categoryRef) {
  if (!categoryRef || GENERAL_CATEGORY_IDS.has(categoryRef.id)) return 0;
  const targets = existing.filter((e) => !e.tasindi && (!e.categoryId || GENERAL_CATEGORY_IDS.has(e.categoryId))); // 27 Aralık: düzeltilen 4 haber ekonomiye geri dönmüştü
  if (targets.length === 0) return 0;
  const batch = db.batch();
  targets.forEach((e) => batch.update(e.ref, { category_id: categoryRef }));
  await batch.commit();
  return targets.length;
}

/** Yeni haberleri yazar. ALREADY_EXISTS (eşzamanlı çalışmada) hata sayılmaz. */
async function writeArticles(db, articles, onWritten) {
  if (articles.length === 0) return 0;
  let written = 0;
  const writer = db.bulkWriter();
  writer.onWriteError((err) => {
    if (err.code === 6 /* ALREADY_EXISTS */) return false;
    return err.failedAttempts < 3;
  });
  const col = db.collection('articles');
  const tasks = articles.map((a) =>
    writer
      .create(col.doc(a.id), { ...a.data, created_at: FieldValue.serverTimestamp() })
      .then(() => { written += 1; if (onWritten) onWritten(a); })
      .catch((err) => {
        if (err.code !== 6) logger.warn('Haber yazılamadı', { id: a.id, error: err.message });
      })
  );
  await writer.close();
  await Promise.all(tasks);
  return written;
}

/** Kategori dokümanlarını bir kez okuyup önbelleğe alır (placeholder görseli için). */
async function loadCategories(db) {
  const map = new Map();
  const snap = await db.collection('categories').get();
  snap.forEach((doc) => map.set(doc.id, { ref: doc.ref, ...doc.data() }));
  return map;
}

function resolveCategoryRef(db, value) {
  if (!value) return null;
  if (typeof value === 'string') {
    const id = value.includes('/') ? value.split('/').pop() : value;
    return db.collection('categories').doc(id);
  }
  return value; // Zaten DocumentReference
}

/** Tek bir kaynağı işler ve sonucu kaynak belgesine yazar. */
/** Deneme modundaki kaynak bu kadar art arda başarısız olursa kapatılır (20 dk'da bir → ≈2 saat). */
const PROBATION_MAX_ERRORS = 6;

/** `nobet`: dakikalık nöbet (src/son-dakika-nobeti.js) → yeni haber yoksa kaynak belgesine yazılmaz; `gorulen`: bellekteki işlenmiş kimlikler. */
async function ingestSource(db, sourceDoc, categories, { fetchImpl, now = new Date(), nobet = false, gorulen = null } = {}) {
  const raw = { id: sourceDoc.id, ...sourceDoc.data() };
  const source = { ...raw, is_breaking: sonDakikaKaynagi(raw) };
  const result = { source: source.source_name, fetched: 0, added: 0, notModified: false, error: null };

  try {
    const res = await fetchFeed(source.rss_url, {
      etag: source.etag,
      lastModified: source.last_modified,
      fetchImpl,
    });

    if (res.notModified) {
      result.notModified = true;
      if (nobet) return result;
      await sourceDoc.ref.update({ last_fetched_at: FieldValue.serverTimestamp(), last_error: null });
      return result;
    }

    // 22 Aralık 2026: hiçbir akış haberi doğrudan Son Dakika kategorisine yazmaz. Son dakika kararı olay düzeyinde
    // (src/sondakika-temizle.js) verilir; son dakika akışlarının haberleri Gündem'e (ya da kaynağın kategorisine) yazılır.
    const kat = categoryIdOf(source);
    const categoryRef = source.is_breaking || GENEL_AKIS.has(source.id) || kat === BREAKING_CATEGORY_ID
      ? db.collection('categories').doc(kat && kat !== BREAKING_CATEGORY_ID ? kat : 'gundem')
      : resolveCategoryRef(db, source.category_id);
    const category = categoryRef ? categories.get(categoryRef.id) : null;
    const ctx = {
      source,
      categoryRef,
      placeholderImageUrl: (category && category.placeholder_image_url) || process.env.DEFAULT_PLACEHOLDER_IMAGE_URL || '',
      feedLink: res.feed.link,
      now,
    };

    const items = (res.feed.items || []).slice(0, MAX_ITEMS_PER_FEED);
    result.fetched = items.length;
    // Deneme modundaki kaynak boş dönüyorsa hata gibi sayılır (bozuk/yanlış adres)
    if (source.probation && items.length === 0) throw new Error('Akış boş (deneme modu)');

    const builtAll = dedupeWithinBatch(items.map((it) => buildArticle(it, ctx)).filter(Boolean));
    // Konu kategorisi süzgeci: genel beslemeden konu kategorisine yalnızca konuyla eşleşen haberler (src/topic-filter.js)
    const { matchesTopic } = require('./topic-filter');
    const built = categoryRef ? builtAll.filter((a) => matchesTopic(categoryRef.id, a.data.title, a.data.summary)) : builtAll;
    if (built.length !== builtAll.length) result.topicFiltered = builtAll.length - built.length;
    const lastSeenMs = source.last_seen_published_at ? source.last_seen_published_at.toMillis() : 0;
    const candidates = built.filter((a) => a.data.published_at.toMillis() > lastSeenMs - SEEN_WINDOW_MS && !(gorulen && gorulen.has(`${source.id}:${a.id}`)));
    result.skippedSeen = built.length - candidates.length;
    const newestMs = Math.max(lastSeenMs, ...built.map((a) => a.data.published_at.toMillis()));
    result.durum = { etag: res.etag || null, last_modified: res.lastModified || null };
    if (nobet && candidates.length === 0) return result;
    const { fresh, existing } = await findExisting(db, candidates);
    // Bildirim modülü için: bu çalışmada yazılan haberler ve Son Dakika olarak işaretlenenler.
    result.addedArticles = [];
    result.added = await writeArticles(db, fresh, (a) => result.addedArticles.push(a));
    if (!source.is_breaking) {
      const moved = await reassignToTopicCategory(db, existing, categoryRef);
      if (moved) result.movedToCategory = moved;
    }
    if (source.is_breaking) {
      result.markedBreaking = await markBreaking(db, existing);
      result.breakingArticles = [
        ...result.addedArticles,
        ...existing.filter((e) => !e.hasBreaking).map((e) => ({ id: e.ref.id, data: e.candidate.data })),
      ];
    }

    if (gorulen) for (const a of candidates) gorulen.add(`${source.id}:${a.id}`);
    if (newestMs > 0) result.durum.last_seen_published_at = Timestamp.fromMillis(newestMs);

    await sourceDoc.ref.update({
      last_fetched_at: FieldValue.serverTimestamp(),
      last_error: null,
      etag: res.etag || null,
      last_modified: res.lastModified || null,
      last_added_count: result.added,
      error_streak: 0,
      ...(newestMs > 0 ? { last_seen_published_at: Timestamp.fromMillis(newestMs) } : {}),
    });
  } catch (err) {
    result.error = err.message;
    if (nobet) return result; // hata sayacı ve kaynak kapatma kararı yalnız ana turda
    logger.error('Kaynak işlenemedi', { source: source.source_name, url: source.rss_url, error: err.message });
    // Deneme modundaki yeni kaynak art arda PROBATION_MAX_ERRORS kez (≈2 saat) başarısızsa kendiliğinden kapatılır.
    const streak = (source.error_streak || 0) + 1;
    const retire = source.probation === true && streak >= PROBATION_MAX_ERRORS;
    if (retire) logger.warn('Deneme kaynağı kapatıldı', { source: source.source_name, url: source.rss_url, error: err.message });
    await sourceDoc.ref
      .update({
        last_fetched_at: FieldValue.serverTimestamp(),
        last_error: String(err.message).slice(0, 500),
        error_streak: streak,
        ...(retire ? { is_active: false, disabled_reason: `Deneme: art arda ${streak} hata — ${String(err.message).slice(0, 200)}` } : {}),
      })
      .catch(() => {});
  }
  return result;
}

/** Basit eşzamanlılık sınırı: aynı anda en fazla `limit` kaynak indirilir. */
async function mapWithConcurrency(items, limit, fn) {
  const results = new Array(items.length);
  let next = 0;
  async function worker() {
    while (next < items.length) {
      const i = next++;
      results[i] = await fn(items[i], i);
    }
  }
  await Promise.all(Array.from({ length: Math.min(limit, items.length) }, worker));
  return results;
}

/** Tüm aktif kaynakları işler. Zamanlanmış fonksiyon ve yerel betik bunu çağırır. */
/**
 * Kaynağa göre tarama aralığı (dakika). Tur 5 dakikada bir çalışır; kaynak, aralığı dolmadıysa bu turda atlanır.
 *  - Son dakika, gündem, dünya, ekonomi, kamu personeli, Resmî Gazete, savunma: her tur (5 dk)
 *  - Spor/kulüpler ve diğerleri: 10 dk · teknoloji, bilim, sağlık, eğitim, kripto: 15 dk · yaşam/kültür/otomobil: 20 dk
 *  - Oyun, moda, seyahat, magazin, girişim: 30 dk
 *  - Art arda hata veren kaynak geri çekilir: 3 hata → 10, 4 → 20, 5 → 40, 6+ → 60 dk
 *  - Kaynak belgesinde `tarama_dk` varsa o kullanılır. Kapatmak: app_meta/social.tarama_dinamik = false
 * Saf fonksiyon.
 */
const HIZLI_KATEGORI = new Set(['gundem', 'son-dakika', 'dunya', 'ekonomi', 'kamu-personeli', 'resmi-gazete', 'savunma']);
const KATEGORI_DK = {
  teknoloji: 15, bilim: 15, saglik: 15, egitim: 15, kripto: 15, formula1: 15, basketbol: 15,
  yasam: 20, 'kultur-sanat': 20, otomobil: 20, havacilik: 20, 'cevre-iklim': 20,
  'oyun-gaming': 30, 'moda-guzellik': 30, seyahat: 30, magazin: 30, girisim: 30,
};
function categoryIdOf(source) {
  const c = source.category_id;
  if (!c) return '';
  if (typeof c === 'string') return c.split('/').pop();
  return c.id || '';
}
function taramaDakika(source = {}) {
  const streak = Number(source.error_streak) || 0;
  if (streak >= 3) return streak >= 6 ? 60 : [10, 20, 40][streak - 3];
  if (Number(source.tarama_dk) > 0) return Number(source.tarama_dk);
  if (sonDakikaKaynagi(source)) return 5;
  const cat = categoryIdOf(source);
  if (HIZLI_KATEGORI.has(cat)) return 5;
  return KATEGORI_DK[cat] || 10;
}
function taramaZamani(source = {}, nowMs = Date.now()) {
  const last = source.last_fetched_at && source.last_fetched_at.toMillis ? source.last_fetched_at.toMillis() : 0;
  if (!last) return true;
  // 1 dk tolerans: tur saatleri kaydığında 5 dk'lık kaynak bir tur atlanmasın
  return nowMs - last >= (taramaDakika(source) - 1) * 60_000;
}

async function ingestAllSources(db, options = {}) {
  const [sourcesSnap, categories, socialSnap] = await Promise.all([
    db.collection('sources').where('is_active', '==', true).get(),
    loadCategories(db),
    db.doc('app_meta/social').get().catch(() => null),
  ]);
  const dinamik = !(socialSnap && socialSnap.exists && (socialSnap.data() || {}).tarama_dinamik === false) && options.hepsi !== true;
  const nowMs = options.now ? new Date(options.now).getTime() : Date.now();
  const due = dinamik ? sourcesSnap.docs.filter((d) => taramaZamani(d.data(), nowMs)) : sourcesSnap.docs;

  const results = await mapWithConcurrency(due, SOURCE_CONCURRENCY, (doc) =>
    ingestSource(db, doc, categories, options)
  );

  const summary = {
    sources: results.length,
    skipped: sourcesSnap.docs.length - due.length,
    added: results.reduce((n, r) => n + r.added, 0),
    failed: results.filter((r) => r.error).length,
    notModified: results.filter((r) => r.notModified).length,
  };
  if (options.notify !== false) {
    const { sendNewsNotifications } = require('./notify');
    summary.notifications = await sendNewsNotifications(db, results, categories, options.notifyOptions);
  }
  logger.info('RSS çekimi tamamlandı', {
    ...summary,
    details: results.map(({ addedArticles, breakingArticles, durum, ...rest }) => rest),
  });
  return { summary, results };
}

/** Belirtilen günden eski haberleri siler (veritabanı maliyetini sabit tutar). */
async function deleteOldArticles(db, maxAgeDays = 30) {
  const cutoff = Timestamp.fromMillis(Date.now() - maxAgeDays * 86_400_000);
  let deleted = 0;
  for (;;) {
    const snap = await db.collection('articles').where('published_at', '<', cutoff).limit(400).get();
    if (snap.empty) break;
    const batch = db.batch();
    snap.docs.forEach((d) => batch.delete(d.ref));
    await batch.commit();
    deleted += snap.size;
    if (snap.size < 400) break;
  }
  logger.info('Eski haberler silindi', { deleted, maxAgeDays });
  return deleted;
}

module.exports = {
  loadCategories,
  buildArticle,
  dedupeWithinBatch,
  findExisting,
  reassignToTopicCategory,
  markBreaking,
  writeArticles,
  ingestSource,
  ingestAllSources,
  deleteOldArticles,
  mapWithConcurrency,
  taramaDakika,
  taramaZamani,
  MAX_ARTICLE_AGE_DAYS,
  BREAKING_CATEGORY_ID,
  GENEL_AKIS,
  sonDakikaKaynagi,
};
