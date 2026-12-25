'use strict';

/**
 * SON DAKİKA MASASI (22 Aralık 2026) — tek karar, tek alan.
 *
 * Sorun: son dakika kararı üç yerde ayrı veriliyordu. Uygulamanın Son Dakika sekmesi `category_id == son-dakika`
 * haberleri, kırmızı "Son Dakika" etiketi ise `breaking_at` alanı (3 saat) gösteriyordu. Yayıncıların "son dakika"
 * RSS akışlarının çoğu genel haber akışı (TRT 70, AA güncel 46, Habertürk manşet 41 haber/gün); gerçek editör seçimi
 * son dakika akışları (NTV, Sözcü) günde 3–5 haber veriyor. Sonuç: sekmede saatler önceki sıradan haberler,
 * Gündem'de "Son Dakika" etiketli ama sekmede olmayan haberler (Bakan Bolat).
 *
 * Kural (ajans modeli): karar AKIŞA göre değil OLAYA göre verilir ve iki alan birlikte yazılır:
 *   son dakika ⇔ category_id = son-dakika VE breaking_at var (uygulama ikisine de bakar → sekme = etiket).
 * Kademeler (sd_seviye):
 *   flas       — olağanüstü/can güvenliği olayı (deprem, yangın, patlama, çökme, saldırı, can kaybı) ve 3+ yayıncı
 *                (4,5+ deprem 2+); özeti yazan yapay zekâ "şu an süren acil olay değil" dediyse FLAŞ olmaz (brief.acil)
 *   son_dakika — geniş kitle haberi (asgari ücret, zam, faiz, emekli…) 2+ yayıncı, ya da konu ne olursa olsun 6+ yayıncı
 *   (Telegram /sondakika <id> ile editör elle son dakika yapar, /sondakika_kaldir <id> ile kaldırır.)
 * Yaşam döngüsü: son gelişmeden (özetin son güncellenmesi) 2 saat sonra, en geç ilk doğrulamadan 4 saat sonra haber
 * eski kategorisine (yoksa Gündem'e) döner ve etiketi kalkar. Yeni gelişme gelirse (2 saat içinde) yeniden yükselir.
 * Uygulama güncellemesi gerektirmez. Kapatmak: app_meta/social.son_dakika_temizle=false
 */

const PENCERE_MS = 2 * 3_600_000; // son gelişmeden bu kadar sonra Gündem'e geçer
const AZAMI_MS = 4 * 3_600_000; // bir olay en fazla bu kadar son dakikada kalır
const TAZE_MS = 3 * 3_600_000; // uygulamadaki etiket süresi (eski haberlerdeki artık işaret temizliği)
const ALARM_KAYNAK = 8; // bu kadar yayıncının verdiği haber bizde yoksa editöre uyarı
const ACIL_ALARM_MS = 10 * 60_000; // acil haber 3. yayıncıdan bu kadar sonra hâlâ yayında değilse editöre uyarı
/** Acil haber gecikti mi? (3+ yayıncı, son dakika adayı, 3. yayıncının üstünden 10 dk geçti; hakemin reddettiği olay sayılmaz) */
function acilGecikti(s = {}, now = Date.now(), hakem = {}) {
  if ((s.srcs || []).length < FLAS_KAYNAK || (hakem[s.id] || {}).acil === false || !sdAdayi(s)) return false;
  const an = (Array.isArray(s.seen) && s.seen[FLAS_KAYNAK - 1]) || s.last_ms || 0;
  return an > 0 && now - an >= ACIL_ALARM_MS;
}

const ms = (v) => (v && typeof v.toMillis === 'function' ? v.toMillis() : v instanceof Date ? v.getTime() : Number(v) || 0);
const catId = (c) => (!c ? '' : typeof c === 'string' ? c.split('/').pop() : c.id || '');
// En yüksek değer: özet 2 yayıncıdayken yazılıp haber 3'e çıkınca kademe eski sayıda (brief.n) kalıyordu
const kaynakSayisi = (a = {}) => Math.max(Number(a.brief && a.brief.n) || 0, Number(a.source_count) || 0, Array.isArray(a.sources) ? a.sources.length : 0) || 1;
const FLAS_KAYNAK = 3; // 25 Aralık: 2 → 3 (iki yayıncılı FLAŞ'ların çoğu yanlıştı); büyüklüğü yazan deprem 2 yayıncıyla

/** Kademe: 'flas' | 'son_dakika' | '' (yalnız içerik ve yayıncı sayısına göre; zaman bakmaz). */
/**
 * Rutin/servis başlığı: piyasa "son durum", fiyat listesi, analiz ("mercek altında") — haber değeri olsa da son dakika
 * değildir ve bülteni doldurmamalıdır (23 Aralık sabahı: "Dolar, euro ve akaryakıt fiyatlarında son durum" SON DAKİKA'ydı).
 */
const RUTIN = /son durum|g[oö]zler .{0,40}(verisi|karar)|fiyatlar[ıi]nda|fiyatlar[ıi] (ne kadar|bug[uü]n)|mercek alt[ıi]nda|piyasalarda|g[uü]ne (nas[ıi]l )?ba[sş]lad[ıi]|canl[ıi] (takip|izle|anlat)|kapan[ıi][sş] (fiyat|seviye)|a[cç][ıi]l[ıi][sş] (fiyat|seviye)|[ıi]n son hali|g[uü]ncel (fiyat|liste)/i;
const rutinBaslik = (t = '') => RUTIN.test(String(t));

/** Deprem başlığı ve büyüklüğü: 4,5'ten küçük (ya da büyüklüğü yazmayan) deprem son dakika değildir. */
function depremBuyuklugu(t = '') {
  const s = String(t);
  if (!/deprem|sars[ıi]nt[ıi]/i.test(s)) return null;
  const m = /(\d{1,2})(?:[,.](\d))?\s*(?:b[uü]y[uü]kl[uü][gğ]|ml\b|mw\b|şiddet)/i.exec(s);
  if (m) return Number(`${m[1]}.${m[2] || 0}`);
  const d = /\b([1-9])[,.](\d)\b/.exec(s); // "Van'da 5,4" gibi yalın büyüklük
  return d ? Number(`${d[1]}.${d[2]}`) : 0;
}
const kucukDeprem = (t = '') => { const b = depremBuyuklugu(t); return b !== null && b < 4.5; };

/**
 * Hayatı durduran kesinti (saf): boğaz, havalimanı, metro, otoyol, köprü kapanması ya da büyük elektrik/internet kesintisi.
 * Planlı kesinti duyurusu ("22 ilçede elektrik kesintisi", BEDAŞ), gelecek zaman, yeniden açılma ve yurt dışı sayılmaz.
 * 25 Aralık: "İstanbul Boğazı'nda gemi trafiği askıya alındı" 2 yayıncıyla 38 dakika sırada bekledi, son dakika olmadı.
 */
const KESINTI_YER = /bogaz(i|in)?('?n?d[ae]|'?ndan)? .{0,25}(gemi|trafi|gecis)|gemi trafi|(istanbul|canakkale) bogazi|havaliman|havaalan|hava sahasi|metro(da|su|bus| )|marmaray|hizli tren|tren sefer|otoyol|\btem\b|\be-5\b|koprusu|tuneli|feribot|vapur|ucuslar|ucak sefer/;
const KESINTI_OLAY = /askiya al(in)?di|\bdurdu(ruldu)?\b|durma noktasina|(trafige|ulasima|ucuslara|gecislere|gemi trafigine) kapa(n|til)di|kapatildi|(seferler|ucuslar)\w*( \w+)? (iptal|yapilam|aksadi)|felc/;
const ENERJI = /(elektrik|internet)\w* .{0,30}(kesildi|coktu)|karanliga gomuldu/;
const PLANLI = /[ae]cak|planl|duyur|ne zaman|saatlik|saat surecek|bedas|ayedas|uedas|mahalle|bakim|calisma nedeniyle|yeniden|tekrar acil|normale|sona erdi|kaldirildi|genelge|sahte|gorusme|muzakere|proje|ihale|insaat|bilet|turnuva|gecen yil|yillar/;
const YURTDISI = /\babd|avrupa|almanya|fransa|ingiltere|italya|ispanya|yunan|bulgar|rusya|ukrayna|cin'?d|japon|hindistan|pakistan|iran|irak|suriye|israil|gazze|lubnan|beyrut|yemen|misir|kanada|avustralya|londra|paris|berlin|moskova|new york|tahran|kiev|hurmuz|suveys|korfez|dubai|katar|kuveyt|arabistan|belcika|hollanda|isvicre|polonya|kore|brezilya|meksika/;
function buyukKesinti(t = '') {
  const x = require('./quiet-hours').fold(String(t)).replace(/[’`´]/g, "'");
  if (PLANLI.test(x) || YURTDISI.test(x)) return false;
  return (KESINTI_YER.test(x) && KESINTI_OLAY.test(x)) || ENERJI.test(x);
}

/** Kademe: 'flas' | 'son_dakika' | '' (yalnız içerik ve yayıncı sayısına göre; zaman bakmaz). */
function seviye(a = {}, { flasKaynak = FLAS_KAYNAK } = {}) {
  const mk = require('./make');
  // Yalnız kendi (yapay zekâ) başlığımız: yayıncı başlığındaki "saldırı/ölü" gibi geçen kelimeler (anma mesajı,
  // dava haberi) yanlışlıkla FLAŞ yapıyordu. Kendi başlığı yoksa yayıncı başlığı.
  const baslik = a.ai_title || a.title || '';
  const n = kaynakSayisi(a);
  if (rutinBaslik(baslik) || kucukDeprem(baslik)) return '';
  // FLAŞ yalnız olayın kendisi: açıklama/tepki ("saldırılara tolerans göstermeyecek", "kınadı") ve siber saldırı FLAŞ değil
  const beyan = /(^|\s)and[ıi](?=$|[\s.,:;])|(^|\s)anma|an[ıi]ld|siber|a[cç][ıi]klama|tepki|k[ıi]nad|k[ıi]n[ıi]yor|uyard[ıi]|uyar[ıi]s[ıi]|tolerans|g[oö]stermeyecek|de[gğ]erlendir|mesaj[ıi]?\b|[sş]art[ıi]yla|tahliye|tutuklu|tutukland|g[oö]zalt|dava|duru[sş]ma/i.test(baslik);
  // Yapay zekâ denetimi: özeti yazan model (brief.acil) ya da FLAŞ hakemi (sd_hakem) "acil değil" dediyse FLAŞ yok
  const aiRet = (a.brief && a.brief.acil === false) || a.sd_hakem === false;
  const yeter = n >= flasKaynak || (n >= 2 && depremBuyuklugu(baslik) >= 4.5);
  if (yeter && !beyan && !aiRet && (mk.isOlaganustu(baslik) || require('./gorsel').hassasOlay(baslik))) return 'flas';
  // İlk bilgi olarak hakem onayıyla çıkmış haber ikinci yayıncıyla son dakikada kalır (FLAŞ yine 3 yayıncı ister)
  if (a.ilk_onay === true && n >= 2 && !beyan && !aiRet) return 'son_dakika';
  // Boğaz/havalimanı/metro kapanması gibi hayatı durduran kesinti: 2 yayıncı (FLAŞ değil; bildirim ve X kuralları değişmez)
  if (n >= 2 && !beyan && !aiRet && buyukKesinti(baslik)) return 'son_dakika';
  // Geniş kitle (asgari ücret, zam, faiz…) en az 3 yayıncı; konu ne olursa olsun 6+ yayıncı
  if (n >= 6 || (n >= 3 && mk.genisKitle(baslik))) return 'son_dakika';
  return '';
}

/** Geriye uyumluluk: gerçek son dakika mı? (zaman bakmaz) */
const gercekSonDakika = (a = {}) => Boolean(seviye(a));

/**
 * Tek karar: bu haber ŞU AN son dakika mı?
 * @returns {{sd: boolean, seviye: string, neden: string}}
 */
function karar(a = {}, now = Date.now()) {
  const ilk = ms(a.verified_at) || ms(a.breaking_at) || ms(a.published_at);
  const son = Math.max(ilk, ms(a.brief && a.brief.at), ms(a.sd_elle_at));
  if (a.sd_elle === false) return { sd: false, seviye: '', neden: 'editör kaldırdı' };
  if (a.sd_elle === true && now - ms(a.sd_elle_at) <= PENCERE_MS) return { sd: true, seviye: a.sd_seviye || 'son_dakika', neden: 'editör' };
  if (a.ilk_bilgi === true) return { sd: true, seviye: 'ilk', neden: 'ilk bilgi' }; // süresini src/ilk-bilgi.js izler
  const sv = seviye(a);
  if (!sv) return { sd: false, seviye: '', neden: 'sıradan' };
  if (!ilk || now - son > PENCERE_MS || now - ilk > AZAMI_MS) return { sd: false, seviye: sv, neden: 'eski' };
  return { sd: true, seviye: sv, neden: '' };
}

/** Geriye uyumluluk: son-dakika kategorisinden çıkarılmalı mı? ('' = kalmalı) */
function tasinmali(a = {}, now = Date.now()) {
  const k = karar({ verified_at: a.breaking_at, ...a }, now);
  return k.sd ? '' : k.neden === 'sıradan' ? 'sıradan' : 'eski';
}

/** Kararı belgeye uygulamak için gereken alan değişiklikleri (değişiklik yoksa null). */
function guncelleme(a = {}, k, { now = Date.now(), FieldValue, Timestamp, db } = {}) {
  if (k.seviye === 'ilk') return null; // alanlarını ilk-bilgi.js yazar
  const cat = catId(a.category_id);
  const u = {};
  if (k.sd) {
    if (cat !== 'son-dakika') {
      u.category_id = db.doc('categories/son-dakika');
      u.kategori_once = cat || 'gundem';
    }
    if (!a.breaking_at) u.breaking_at = Timestamp.fromMillis(Math.max(ms(a.brief && a.brief.at), ms(a.verified_at)) || now);
    if (a.sd_seviye !== k.seviye) u.sd_seviye = k.seviye;
    // Kalıcı geçmiş (uygulamadaki "son 24 saat" zaman çizelgesi): ilk son dakika anı ve en yüksek kademe; silinmez
    // sd_at = bizde son dakikaya girdiği an (kalite raporundaki gecikme ölçümü bununla yapılır)
    if (!a.sd_at) u.sd_at = Timestamp.fromMillis(now);
    if (a.sd_kademe !== 'flas' && a.sd_kademe !== k.seviye) u.sd_kademe = k.seviye;
  } else {
    if (cat === 'son-dakika') {
      const once = catId(a.kategori_once);
      u.category_id = db.doc(`categories/${once && once !== 'son-dakika' ? once : 'gundem'}`);
      u.kategori_neden = k.neden;
    }
    if (a.breaking_at) {
      u.breaking_at = FieldValue.delete();
      u.breaking_kaynak = a.breaking_at;
    }
    if (a.sd_seviye) u.sd_seviye = FieldValue.delete();
  }
  return Object.keys(u).length ? u : null;
}

/** Başlık parmak izi: 4+ harfli kelimelerin ilk 5 harfi (Türkçe ekleri kabaca atar). */
function izler(t = '') {
  const f = String(t).toLocaleLowerCase('tr').normalize('NFC').replace(/[^\p{L}\p{N} ]+/gu, ' ');
  return new Set(f.split(/\s+/).filter((w) => w.length >= 4).map((w) => w.slice(0, 5)));
}
const benzer = (x, y) => {
  const a = izler(x); const b = izler(y);
  if (!a.size || !b.size) return false;
  let ortak = 0;
  for (const w of a) if (b.has(w)) ortak += 1;
  return ortak >= 3 && ortak / (a.size + b.size - ortak) >= 0.4;
};

/**
 * Aynı konunun ikinci kopyası son dakikada görünmez: son dakika adayları içinde benzer başlıklılardan en çok yayıncılı
 * (eşitse en yeni) kalır, ötekiler "tekrar" olarak Gündem'e/kendi kategorisine döner. @returns {string[]} kimlikler
 */
function tekrarBul(liste = [], now = Date.now()) {
  const adaylar = liste.filter((x) => karar(x.a, now).sd)
    .sort((p, q) => kaynakSayisi(q.a) - kaynakSayisi(p.a) || ms(q.a.verified_at) - ms(p.a.verified_at));
  const kalan = [];
  const tekrar = [];
  for (const x of adaylar) {
    const t = x.a.ai_title || x.a.title || '';
    if (x.a.sd_elle !== true && kalan.some((y) => benzer(t, y))) tekrar.push(x.id);
    else kalan.push(t);
  }
  return tekrar;
}

/** Çok yayıncının verdiği ama bizde doğrulanmış olarak çıkmamış haber → editöre (Telegram) bir kez uyarı. */
async function kacanAlarm(db, { now, token, fetchImpl, chatId }) {
  if (!token || !chatId) return 0;
  const news = (await db.doc('notify_state/news').get()).data() || {};
  const brief = (await db.doc('notify_state/brief').get()).data() || {};
  const done = brief.done || {};
  const ref = db.doc('notify_state/sondakika_alarm');
  const st = (await ref.get()).data() || {};
  const gonderildi = { ...(st.ids || {}) };
  const yeni = (news.stories || []).filter((s) => s && s.id && Array.isArray(s.srcs) && (s.srcs.length >= ALARM_KAYNAK || acilGecikti(s, now, news.hakem || {}))
    && now - (s.first_ms || s.last_ms || 0) <= 90 * 60_000 && !(done[s.id] && done[s.id].pub) && !gonderildi[s.id]);
  if (!yeni.length) return 0;
  for (const s of yeni.slice(0, 3)) {
    const text = `${s.srcs.length >= ALARM_KAYNAK ? '⚠️ Kaçan haber olabilir' : '⏱ Acil haber gecikti'}: ${s.srcs.length} yayıncı verdi, bizde henüz yayında değil.\n\n${String(s.title || '').slice(0, 200)}\nKaynaklar: ${s.srcs.slice(0, 6).join(', ')}\n\nSon dakika yapmak için: /sondakika ${s.id}`;
    try {
      await fetchImpl(`https://api.telegram.org/bot${token}/sendMessage`, { method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ chat_id: chatId, text, disable_web_page_preview: true }) });
    } catch { /* uyarı ana işi bozmaz */ }
    gonderildi[s.id] = now;
  }
  const kalan = Object.fromEntries(Object.entries(gonderildi).filter(([, t]) => now - t < 86_400_000));
  await ref.set({ ids: kalan, last_at: now });
  return yeni.length;
}

async function runSonDakikaTemizle(db, { now = Date.now(), limit = 150, token = '', fetchImpl = fetch } = {}) {
  const { FieldValue, Timestamp } = require('firebase-admin/firestore');
  const env = { now, FieldValue, Timestamp, db };
  const sonuc = { incelenen: 0, tasinan: 0, yukselen: 0, neden: {}, isaretKalkan: 0 };
  const gorulen = new Set();
  const tekrarlar = new Set();
  // 25 Aralık: belgedeki yayıncı sayısı yalnız özet yazılınca (en erken 3 saatte bir) güncelleniyordu; 20 dakikada 6
  // yayıncıya çıkan haber 3 saat sonra son dakika oluyordu. Güncel sayı her turda hikâye listesinden alınır.
  const guncelN = new Map();
  try {
    for (const s of ((await db.doc('notify_state/news').get()).data() || {}).stories || []) if (s && s.id && Array.isArray(s.srcs)) guncelN.set(s.id, s.srcs.length);
  } catch { /* liste okunamazsa belgedeki sayı kullanılır */ }
  const oku = (d) => {
    const a = d.data() || {};
    const n = guncelN.get(d.id || d.ref.id) || 0;
    return n > kaynakSayisi(a) ? { ...a, source_count: n, sayi_yeni: n } : a;
  };
  const uygula = async (d) => {
    if (gorulen.has(d.id || d.ref.id)) return;
    gorulen.add(d.id || d.ref.id);
    const a = oku(d);
    sonuc.incelenen += 1;
    let k = karar(a, now);
    if (k.sd && tekrarlar.has(d.id || d.ref.id)) k = { sd: false, seviye: k.seviye, neden: 'tekrar' };
    const u = guncelleme(a, k, env);
    if (!u && !a.sayi_yeni) return;
    await d.ref.update({ ...(u || {}), ...(a.sayi_yeni ? { source_count: a.sayi_yeni } : {}) });
    if (!u) return;
    if (u.category_id && k.sd) sonuc.yukselen += 1;
    else if (u.category_id) { sonuc.tasinan += 1; sonuc.neden[k.neden] = (sonuc.neden[k.neden] || 0) + 1; }
    else if (u.breaking_at && !k.sd) sonuc.isaretKalkan += 1;
  };
  // 1) Son 4 saatte doğrulanmış olaylar: kararı uygula (yükselt / indir / etiketi düzelt)
  try {
    const son = await db.collection('articles').where('verified', '==', true)
      .where('verified_at', '>=', Timestamp.fromMillis(now - AZAMI_MS)).orderBy('verified_at', 'desc').limit(300).get();
    for (const id of tekrarBul(son.docs.map((d) => ({ id: d.id || d.ref.id, a: oku(d) })), now)) tekrarlar.add(id);
    for (const d of son.docs) await uygula(d);
  } catch (err) { sonuc.hata = err.message.slice(0, 160); /* dizin yoksa 2. adım yine çalışır */ }
  // 2) Sekmede kalmış eski haberler (4 saatten eski doğrulanmış son-dakika kayıtları)
  const sd = await db.collection('articles').where('category_id', '==', db.doc('categories/son-dakika'))
    .where('verified', '==', true).limit(limit).get();
  for (const d of sd.docs) await uygula(d);
  // 3) Doğrulanmamış (akışta görünmeyen) haberlerde kalan "son dakika" işaretleri: gerçek değilse kaldırılır
  try {
    const br = await db.collection('articles').where('breaking_at', '>=', Timestamp.fromMillis(now - TAZE_MS)).limit(400).get();
    for (const d of br.docs) {
      if (gorulen.has(d.id || d.ref.id)) continue;
      const a = d.data() || {};
      if (gercekSonDakika(a)) continue;
      await d.ref.update({ breaking_at: FieldValue.delete(), breaking_kaynak: a.breaking_at || null });
      sonuc.isaretKalkan += 1;
    }
  } catch { /* işaret temizliği ana işi bozmaz */ }
  // 4) Kaçan haber uyarısı (editöre)
  try {
    const soc = (await db.doc('app_meta/social').get()).data() || {};
    if (soc.kacan_alarm !== false) sonuc.alarm = await kacanAlarm(db, { now, token, fetchImpl, chatId: soc.owner_chat_id });
  } catch { /* uyarı ana işi bozmaz */ }
  return sonuc;
}

/** Telegram editör komutu: /sondakika [id|bağlantı] — boşsa şu anki son dakikaları listeler. */
/**
 * Son dakika ADAYI mı? (hikâye düzeyinde, özet yazılmadan önce) — editör özetinin hızlı şeridi bununla aynı kuralı
 * kullanır: son dakika olacak haber saatlik özet payını beklemez (23 Aralık: ortanca gecikme 194 dk'ydı).
 */
function sdAdayi(story = {}) {
  // Özet 2 yayıncıda hazırlanmaya başlar (3. yayıncı gelince FLAŞ bekletilmesin); FLAŞ etiketi yine 3 yayıncıyla
  return Boolean(seviye({ title: story.title || '', brief: { n: (story.srcs || []).length } }, { flasKaynak: 2 }));
}

/** Tek haberi hemen karara bağla (özet yazılıp yayına girdiği anda; bir sonraki turu beklemeden). */
async function tekHaber(db, id, { now = Date.now(), n = 0 } = {}) {
  const { FieldValue, Timestamp } = require('firebase-admin/firestore');
  const ref = db.doc(`articles/${id}`);
  const snap = await ref.get();
  if (!snap.exists) return null;
  let a = snap.data() || {};
  if (a.verified !== true) return null;
  const artti = n > kaynakSayisi(a); // `n`: hikâyenin güncel yayıncı sayısı
  if (artti) a = { ...a, source_count: n };
  const k = karar(a, now);
  const u = guncelleme(a, k, { now, FieldValue, Timestamp, db });
  if (u || artti) await ref.update({ ...(u || {}), ...(artti ? { source_count: n } : {}) });
  return k.sd ? k.seviye : '';
}

async function elleKomut(db, arg = '', { kaldir = false, now = Date.now() } = {}) {
  const id = String(arg || '').trim().split(/[\s/]+/).filter(Boolean).pop() || '';
  if (!id) {
    const snap = await db.collection('articles').where('category_id', '==', db.doc('categories/son-dakika')).where('verified', '==', true).limit(20).get();
    const satir = snap.docs.map((d) => { const a = d.data() || {}; return `• ${a.sd_seviye === 'flas' ? 'FLAŞ' : 'SON DAKİKA'} — ${(a.ai_title || a.title || '').slice(0, 90)} (${d.id})`; });
    return satir.length ? `🔴 Şu an son dakikada ${satir.length} haber:\n${satir.join('\n')}\n\nKaldırmak: /sondakika_kaldir <kimlik>` : 'Şu an son dakikada haber yok. Eklemek: /sondakika <kimlik veya haberakisi.web.app/h/… bağlantısı>';
  }
  if (!/^[\w-]{6,}$/.test(id)) return 'Geçersiz kimlik.';
  const ref = db.doc(`articles/${id}`);
  const snap = await ref.get();
  if (!snap.exists) return 'Haber bulunamadı.';
  const a = snap.data() || {};
  const { FieldValue, Timestamp } = require('firebase-admin/firestore');
  const yeni = { ...a, sd_elle: !kaldir, sd_elle_at: Timestamp.fromMillis(now) };
  const u = guncelleme(a, karar(yeni, now), { now, FieldValue, Timestamp, db }) || {};
  await ref.update({ ...u, sd_elle: !kaldir, sd_elle_at: Timestamp.fromMillis(now) });
  const baslik = (a.ai_title || a.title || '').slice(0, 120);
  if (kaldir) return `✅ Son dakikadan kaldırıldı: ${baslik}`;
  return a.verified ? `🔴 Son dakika yapıldı (2 saat): ${baslik}` : `🔴 İşaretlendi ama haber henüz doğrulanmamış (özeti yok); özet yazılınca sekmede görünür: ${baslik}`;
}

module.exports = { YURTDISI, buyukKesinti, acilGecikti, FLAS_KAYNAK, sdAdayi, tekHaber, rutinBaslik, kucukDeprem, depremBuyuklugu, tekrarBul, benzer, runSonDakikaTemizle, tasinmali, gercekSonDakika, seviye, karar, guncelleme, elleKomut, kacanAlarm, TAZE_MS, PENCERE_MS, AZAMI_MS };
