'use strict';

/**
 * İLK BİLDİRİM (26 Aralık 2026): yurt içindeki BÜYÜK OLAYI tek büyük yayıncı verince, 3. yayıncı beklenmeden SON DAKİKA
 * bildirimi. Yalnız src/ilk-bilgi.js'nin uygulamada yayımladığı haberler buraya gelir (büyük olay süzgeci, guard,
 * tekrar denetimi ve kendi cümlemizle metin orada).
 *
 * Ek şartlar: olay yurt içinde; ücretsiz ve ücretli hakemin İKİSİ de "acil" dedi; gece (23.59–08.00) değil;
 * günde en çok 3; son SON DAKİKA'dan en az 10 dk sonra; aynı olay "Tümü" kitlesine son 24 saatte gitmedi.
 *
 * GÖNDERİM KAPALIDIR: app_meta/social.ilk_bildirim === true değilse yalnız "gönderilseydi" kaydı tutulur
 * (notify_state/ilk_bildirim). Açmak kullanıcı onayı ister.
 */

const { logger } = require('firebase-functions');
const { fold, isNightSilent } = require('./quiet-hours');

const BELGE = 'notify_state/ilk_bildirim';
const GUNLUK = 3;
const ARALIK_MS = 10 * 60_000;
const SAKLA_MS = 7 * 24 * 3_600_000;
const gunOf = (ms) => new Date(ms + 3 * 3_600_000).toISOString().slice(0, 10);

// Başlıkta il adı geçmeyen haberler için büyük ilçeler; kişi adıyla karışmasın diye yalnız yer ekiyle ("Beyoğlu'nda")
const ILCE = ['Adalar', 'Arnavutköy', 'Ataşehir', 'Avcılar', 'Bağcılar', 'Bahçelievler', 'Bakırköy', 'Başakşehir', 'Bayrampaşa', 'Beşiktaş', 'Beykoz',
  'Beylikdüzü', 'Beyoğlu', 'Büyükçekmece', 'Çatalca', 'Çekmeköy', 'Esenler', 'Esenyurt', 'Eyüpsultan', 'Fatih', 'Gaziosmanpaşa', 'Güngören', 'Kadıköy',
  'Kağıthane', 'Kartal', 'Küçükçekmece', 'Maltepe', 'Pendik', 'Sancaktepe', 'Sarıyer', 'Silivri', 'Sultanbeyli', 'Sultangazi', 'Şile', 'Şişli', 'Tuzla',
  'Ümraniye', 'Üsküdar', 'Zeytinburnu', 'Çankaya', 'Keçiören', 'Mamak', 'Etimesgut', 'Sincan', 'Altındağ', 'Yenimahalle', 'Polatlı', 'Gölbaşı',
  'Bornova', 'Buca', 'Karşıyaka', 'Konak', 'Çiğli', 'Gaziemir', 'Menemen', 'Aliağa', 'Torbalı', 'Bodrum', 'Marmaris', 'Fethiye', 'Alanya', 'Manavgat',
  'İnegöl', 'Gebze', 'Tarsus', 'İskenderun', 'Çorlu', 'Çerkezköy', 'Kuşadası'];
const ILCE_RE = new RegExp(`(^|[^\\p{L}])(${ILCE.join('|')})['’]?(n?[dt][ae](n|ki)?)(?!\\p{L})`, 'u');

/** Metindeki ilçe ("Pendik'te", "Pendik ilçesinde"); yoksa ''. Kişi adıyla karışmasın diye yalnız yer kalıbıyla (saf). */
const ILCE_ADI = new RegExp(`(?<!\\p{L})(${ILCE.join('|')})(?:['’]?n?[dt][ae](?:n|ki)?(?!\\p{L})| ilçe)`, 'u');
const ilceOf = (t) => fold((ILCE_ADI.exec(String(t || '')) || [])[1] || '');

/** Olay yurt içinde mi? (saf) Yer belli değilse HAYIR: bildirim için yer bilgisi şart. */
function yurtIci(story = {}) {
  const baslik = String(story.title || '');
  if (require('./sondakika-temizle').YURTDISI.test(fold(baslik))) return false;
  const { detectCities } = require('./cities');
  if (detectCities(baslik).length || ILCE_RE.test(baslik)) return true;
  // Başlıkta yer yoksa özetin ilk cümlesi; orada yurt dışı bir yer de geçiyorsa belirsizdir
  const ilk = String(story.sum || '').split(/(?<=[.!?])\s/)[0];
  if (require('./sondakika-temizle').YURTDISI.test(fold(ilk))) return false;
  return detectCities(ilk).length > 0 || ILCE_RE.test(ilk) || /^başkentte /iu.test(ilk);
}

/** Bildirim mesajı (saf). `v`: ilk-bilgi.js'nin yazdığı ve doğrulanmış metin. */
function mesaj(story, v, now) {
  const { buildNewsMessage, topicFor } = require('./notify');
  const { kisaOzet } = require('./bildirim-metni');
  const kaynak = story.srcs.slice(0, 2).join(' ve ');
  const m = buildNewsMessage({ categoryId: 'son-dakika', categoryName: 'Son Dakika', breaking: true, now: new Date(now),
    articles: [{ id: story.id, data: { title: v.title, summary: '', source_name: kaynak, original_url: story.url || '', published_at: { toMillis: () => story.first_ms || now } } }] });
  delete m.topic;
  const ozet = kisaOzet(v.brief && v.brief.text);
  return { ...m, condition: `'${topicFor('son-dakika')}' in topics && 'lvl_all' in topics`, // normal SON DAKİKA ile aynı kitle
    ttlMs: 2 * 3_600_000, haber: { baslik: v.title, ozet },
    notification: { title: m.notification.title, body: [v.title, ozet, `Bu bilgiyi şimdilik yalnız ${kaynak} verdi.`].filter(Boolean).join('\n') } };
}

/** Engel nedeni (saf; '' = gönderilebilir). */
function engel(story, { cift, st = {}, gonderilen = [], now, k }) {
  if (!yurtIci(story)) return 'yurt içi değil ya da yer belirsiz';
  if (cift !== true) return 'ikinci denetim onayı yok';
  if (isNightSilent(new Date(now))) return 'gece';
  const giden = (st.liste || []).filter((x) => !x.engel);
  if (giden.filter((x) => gunOf(x.at) === gunOf(now)).length >= GUNLUK) return 'günlük sınır';
  const son = Math.max(0, ...giden.map((x) => x.at), ...gonderilen.filter((x) => x.tur === 'son_dakika' && (x.kime || []).includes('tumu')).map((x) => x.at || 0));
  if (now - son < ARALIK_MS) return 'son bildirimden 10 dakika geçmedi';
  const gh = require('./gonderilen');
  if (giden.some((x) => now - x.at < gh.PENCERE_MS && gh.ayniOlay(x.b, k.a))) return 'aynı olay 24 saat içinde';
  return gh.engel(gonderilen, k, now);
}

/** @returns {Promise<{durum: string, engel?: string}|null>} durum: engel | dene | gitti | hata; null = daha önce işlendi */
async function ilkBildirim(db, story, v, { cift = false, acik = false, now = Date.now(), messaging } = {}) {
  const gh = require('./gonderilen');
  const ref = db.doc(BELGE);
  const m = mesaj(story, v, now);
  const k = gh.kayit(m, { now, tur: 'son_dakika', ham: story.title, story });
  const gonderilen = await gh.oku(db, now);
  // Kayıt ve günlük sınır tek işlemde: iki iş aynı anda çalışsa da haber bir kez işlenir
  const satir = await db.runTransaction(async (tx) => {
    const st = (await tx.get(ref)).data() || {};
    const liste = (st.liste || []).filter((x) => now - x.at < SAKLA_MS);
    if (liste.some((x) => x.id === story.id)) return null;
    const neden = engel(story, { cift, st: { liste }, gonderilen, now, k });
    const s = { id: story.id, at: now, dk: Math.round((now - (story.first_ms || now)) / 60_000), s: story.srcs.join(', '), h: String(story.title).slice(0, 160), b: v.title.slice(0, 160),
      m: m.notification.body.slice(0, 500), durum: neden ? 'engel' : acik ? 'gidiyor' : 'dene', ...(neden ? { engel: neden } : {}) };
    tx.set(ref, { liste: [...liste, s].slice(-60), updated_at: now });
    return s;
  });
  if (!satir) return null;
  if (satir.durum !== 'gidiyor') { logger.info('İlk bildirim (gönderilmedi)', { durum: satir.durum, engel: satir.engel || '', baslik: satir.b }); return { durum: satir.durum, engel: satir.engel }; }

  const [sahip] = await gh.sahiplen(db, [k], now);
  let durum = 'hata'; let hata = sahip;
  if (!sahip) {
    try {
      const { toWire } = require('./notify');
      const res = await (messaging || require('firebase-admin/messaging').getMessaging()).sendEach([toWire(m)]);
      if (res.successCount) { durum = 'gitti'; hata = ''; await require('./notification-log').logSentMessages(db, [m], res.responses, { now }).catch(() => {}); }
      else hata = String((((res.responses || [])[0] || {}).error || {}).message || 'gönderilemedi').slice(0, 160);
    } catch (err) { hata = err.message.slice(0, 160); }
    if (durum === 'hata') await gh.birak(db, [k]).catch(() => {});
  }
  await db.runTransaction(async (tx) => {
    const liste = ((await tx.get(ref)).data() || {}).liste || [];
    tx.set(ref, { liste: liste.map((x) => (x.id === story.id ? { ...x, durum, ...(hata ? { engel: hata } : {}) } : x)), updated_at: now });
  });
  logger.info('İlk bildirim', { durum, hata, baslik: satir.b });
  return { durum, ...(hata ? { engel: hata } : {}) };
}

module.exports = { ilceOf, ilkBildirim, yurtIci, engel, mesaj, BELGE, GUNLUK };
