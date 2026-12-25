'use strict';

/**
 * GÜNLÜK KALİTE RAPORU (Aşama 3, 23 Aralık 2026) — her sabah 09:00 TSİ sonrası ilk turda, yalnız sahibin Telegram
 * sohbetine. Ajans masası gözüyle son 24 saat:
 *   1. Son dakika: kaç olay, FLAŞ/SON DAKİKA dağılımı, ilk yayıncıya göre gecikme (ortanca / en kötü)
 *   2. Kaçan haber: 8+ yayıncının verdiği ama bizde yayına girmeyen olaylar
 *   3. Bildirim ve X: kaç tane, kusurlu başlık (soru, ünlem, tık tuzağı, geçmiş süreç başlığı) var mı
 *   4. Yayın: doğrulanmış haber sayısı, görselsiz oranı, görsel türleri
 *   5. Yapay zekâ: özet çağrısı / yayına giren, sağlayıcı hataları
 *   6. Bülten: madde sayısı, tekrar eden olay
 *   7. 25 Aralık: aynı kişiye tekrar bildirim, haber çıkmayan saatler (08–24), yanlış FLAŞ, başı kesik özet maddesi
 * Sonunda 100 üzerinden kalite puanı ve "bugün düzeltilecekler" listesi.
 * Kapatmak: app_meta/social.kalite_rapor=false · Elle: Telegram /kalite (kalite_simdi bayrağı)
 */

const { Timestamp } = require('firebase-admin/firestore');

const TZ_OFFSET_MS = 3 * 3_600_000;
const SAAT = 9; // TSİ
const GUN_MS = 86_400_000;
const KACAN_KAYNAK = 8;

const ms = (v) => (v && typeof v.toMillis === 'function' ? v.toMillis() : v instanceof Date ? v.getTime() : Number(v) || 0);
const gunAnahtari = (now) => new Date(now + TZ_OFFSET_MS).toISOString().slice(0, 10);
const saatTr = (t) => new Date(ms(t) + TZ_OFFSET_MS).toISOString().slice(11, 16);
const kisalt = (t, n = 70) => { const s = String(t || '').replace(/\s+/g, ' ').trim(); return s.length > n ? `${s.slice(0, n - 1)}…` : s; };

/** Rapor zamanı mı? (her gün 09:00 TSİ sonrası bir kez; elle bayrakla her an) */
function raporZamani({ now, state = {}, config = {} }) {
  if (config.kalite_rapor === false) return false;
  if (config.kalite_simdi === true) return true;
  const yerel = new Date(now + TZ_OFFSET_MS);
  return yerel.getUTCHours() >= SAAT && state.gunluk_gun !== gunAnahtari(now);
}

/** Kusurlu başlık: soru/ünlem, tık tuzağı ya da saati geçmiş süreç başlığı. Kusur adını döner ('' = temiz). */
function baslikKusuru(t = '') {
  const s = String(t || '');
  if (!s.trim()) return '';
  if (require('./importance').isClickbait(s)) return 'tık tuzağı';
  if (/\?/.test(s)) return 'soru başlığı';
  if (/!/.test(s)) return 'ünlem';
  if (/\b(bugün|yarın)\b.*(yap[ıi]l[ıi]yor|yap[ıi]lacak|toplan[ıi]yor|bekleniyor)/i.test(s)) return 'süreç başlığı';
  return '';
}

/** Başı kesik madde: küçük harfle başlayan cümle ("bin 7 kişi", "skorla kazandı"); "iPhone", "e-Devlet" gibi adlar hariç. */
const kesikMadde = (t = '') => /^[a-zçğıöşü]/u.test(String(t).trim()) && !/^(i(Phone|Pad|OS|Cloud|Mac)|e-|eBay|xAI|mRNA|macOS|visionOS|watchOS)/u.test(String(t).trim());

/** Aynı kitleye 24 saatte ikinci kez giden aynı metin (saf). Kitle kaydı olmayan eski kayıtlar sayılmaz. */
function tekrarBildirim(liste = []) {
  const { ayniMetin } = require('./gonderilen');
  const l = liste.filter((n) => Array.isArray(n.kime) && n.type === 'article').sort((a, b) => ms(a.sent_at) - ms(b.sent_at))
    .map((n) => ({ saat: saatTr(n.sent_at), govde: n.haber || String(n.body || '').split('\n')[0], kime: n.kime }));
  return l.filter((n, i) => l.slice(0, i).some((o) => o.kime.some((k) => n.kime.includes(k)) && ayniMetin(o.govde, n.govde)));
}

/** Son 24 saatte (08.00–24.00 TSİ) hiç haber yayına girmeyen saatler (saf). */
function bosSaatler(dogrulanan = [], now = Date.now()) {
  const dolu = new Set(dogrulanan.map((a) => Math.floor(ms(a.verified_at) / 3_600_000)));
  const son = Math.floor(now / 3_600_000);
  const out = [];
  for (let h = son - 24; h < son; h += 1) {
    const yerel = new Date(h * 3_600_000 + TZ_OFFSET_MS).getUTCHours();
    if (yerel >= 8 && !dolu.has(h)) out.push(`${String(yerel).padStart(2, '0')}.00`);
  }
  return out;
}

const ortanca = (arr) => {
  if (!arr.length) return null;
  const a = [...arr].sort((x, y) => x - y);
  const m = Math.floor(a.length / 2);
  return a.length % 2 ? a[m] : Math.round((a[m - 1] + a[m]) / 2);
};

/**
 * Saf hesap: toplanan ham veriden rapor özeti.
 * @param {object} v { sd: [], dogrulanan: [], bildirimler: [], x: [], hikayeler: [], briefDone: {}, brief: {}, aiUsage: {}, bulten: {} }
 */
function ozetle(v = {}, now = Date.now()) {
  const sd = (v.sd || []).filter((a) => a.verified !== false);
  const gecikmeler = sd
    .map((a) => Math.round((ms(a.sd_at) - ms(a.published_at)) / 60_000))
    .filter((d) => Number.isFinite(d) && d >= 0 && d < 24 * 60);
  const flas = sd.filter((a) => a.sd_kademe === 'flas').length;
  const yanlisFlas = sd.filter((a) => a.sd_kademe === 'flas' && require('./sondakika-temizle').seviye(a) !== 'flas');

  const dogrulanan = v.dogrulanan || [];
  const gorselsiz = dogrulanan.filter((a) => !(a.visual && a.visual.url));
  const gorselTur = {};
  for (const a of dogrulanan) { const k = (a.visual && a.visual.kind) || 'yok'; gorselTur[k] = (gorselTur[k] || 0) + 1; }

  const bildirimler = (v.bildirimler || []).map((n) => {
    const govde = n.haber || String(n.body || '').split('\n')[0];
    return { saat: saatTr(n.sent_at), baslik: n.title || '', govde, kusur: baslikKusuru(govde) };
  });
  const x = (v.x || []).filter((p) => p.durum === 'yayinlandi' || p.durum === 'belirsiz')
    .map((p) => ({ saat: saatTr(p.at), tur: p.tur || '', baslik: p.baslik || '', kusur: baslikKusuru(p.baslik) }));
  const xBasarisiz = (v.x || []).filter((p) => p.durum === 'basarisiz').length;

  const tekrarB = tekrarBildirim(v.bildirimler);
  // Haber kaydı hiç okunamadıysa (sorgu hatası) boş saat sayılmaz
  const bos = dogrulanan.some((a) => ms(a.verified_at)) ? bosSaatler(dogrulanan, now) : [];
  const kesik = dogrulanan.filter((a) => ((a.brief && a.brief.points) || []).some(kesikMadde));
  const done = v.briefDone || {};
  const kacan = (v.hikayeler || [])
    .filter((s) => s && s.id && Array.isArray(s.srcs) && s.srcs.length >= KACAN_KAYNAK
      && now - (s.first_ms || s.last_ms || 0) <= GUN_MS && !(done[s.id] && done[s.id].pub)
      && !require('./importance').isClickbait(s.title || ''))
    .sort((a, b) => b.srcs.length - a.srcs.length);

  const bultenMaddeler = ((v.bulten && v.bulten.items) || []).map((i) => i.title || '');
  const sdMod = require('./sondakika-temizle');
  let bultenTekrar = 0;
  bultenMaddeler.forEach((t, i) => { if (bultenMaddeler.slice(0, i).some((u) => sdMod.benzer(t, u))) bultenTekrar += 1; });

  const ai = v.aiUsage || {};
  const brief = v.brief || {};

  // Puan: 100'den düşülür (her kusur görünür bir sebeple)
  const cezalar = [];
  const ceza = (n, neden) => { if (n > 0) cezalar.push({ n, neden }); };
  const xKusurlu = x.filter((p) => p.kusur);
  const bKusurlu = bildirimler.filter((b) => b.kusur);
  ceza(xKusurlu.length * 10, `${xKusurlu.length} kusurlu X gönderisi`);
  ceza(bKusurlu.length * 8, `${bKusurlu.length} kusurlu bildirim`);
  ceza(Math.min(kacan.length, 4) * 5, `${kacan.length} kaçan büyük haber`);
  const gorselsizYuzde = dogrulanan.length ? Math.round((gorselsiz.length / dogrulanan.length) * 100) : 0;
  ceza(Math.min(15, Math.floor(gorselsizYuzde / 2)), `görselsiz yayın %${gorselsizYuzde}`);
  const orta = ortanca(gecikmeler);
  if (orta !== null && orta > 30) ceza(Math.min(15, Math.round((orta - 30) / 4)), `son dakika gecikmesi ortanca ${orta} dk`);
  ceza(xBasarisiz * 3, `${xBasarisiz} başarısız X gönderimi`);
  ceza(bultenTekrar * 4, `bültende ${bultenTekrar} tekrar`);
  ceza(tekrarB.length * 6, `${tekrarB.length} tekrar bildirim`);
  ceza(yanlisFlas.length * 5, `${yanlisFlas.length} yanlış FLAŞ`);
  ceza(Math.min(20, bos.length * 5), `haber çıkmayan ${bos.length} saat (${bos.join(', ')})`);
  ceza(Math.min(10, kesik.length * 2), `${kesik.length} haberde başı kesik madde`);
  if (!sd.length) ceza(5, '24 saatte hiç son dakika yok (eşik çok sıkı olabilir)');
  if (sd.length > 25) ceza(5, `24 saatte ${sd.length} son dakika (eşik gevşek olabilir)`);
  const puan = Math.max(0, 100 - cezalar.reduce((t, c) => t + c.n, 0));

  return {
    puan, cezalar,
    sd: { toplam: sd.length, flas, yanlisFlas: yanlisFlas.map((a) => a.ai_title || a.title || ''), sonDakika: sd.length - flas, gecikmeOrtanca: orta, gecikmeEnKotu: gecikmeler.length ? Math.max(...gecikmeler) : null,
      liste: sd.slice(0, 12).map((a) => ({ saat: saatTr(a.sd_at), kademe: a.sd_kademe === 'flas' ? 'FLAŞ' : 'SD', baslik: a.ai_title || a.title || '' })) },
    kacan: kacan.slice(0, 5).map((s) => ({ kaynak: s.srcs.length, baslik: s.title || '' })),
    bildirim: { toplam: bildirimler.length, kusurlu: bKusurlu, tekrar: tekrarB },
    x: { toplam: x.length, kusurlu: xKusurlu, basarisiz: xBasarisiz, turler: x.reduce((o, p) => ({ ...o, [p.tur]: (o[p.tur] || 0) + 1 }), {}) },
    yayin: { bosSaat: bos, kesikMadde: kesik.length, dogrulanan: dogrulanan.length, gorselsiz: gorselsiz.length, gorselsizYuzde, gorselTur },
    ai: { cagri: Number(brief.count) || 0, yayina: Number(brief.published) || 0, geminiCagri: Number(ai.count) || 0, geminiHata: Number(ai.errors) || 0 },
    bulten: { madde: bultenMaddeler.length, tekrar: bultenTekrar, ad: (v.bulten && v.bulten.title) || '' },
  };
}

/** Telegram metni (düz yazı). */
function raporMetni(o, now = Date.now()) {
  const L = [];
  const tarih = new Date(now + TZ_OFFSET_MS).toISOString().slice(0, 10).split('-').reverse().join('.');
  const yildiz = o.puan >= 85 ? '🟢' : o.puan >= 65 ? '🟡' : '🔴';
  L.push(`📋 GÜNLÜK KALİTE RAPORU · ${tarih}`, `${yildiz} Kalite puanı: ${o.puan}/100 (son 24 saat)`, '');
  L.push(`🔴 SON DAKİKA: ${o.sd.toplam} olay (FLAŞ ${o.sd.flas} · SON DAKİKA ${o.sd.sonDakika})`);
  if (o.sd.gecikmeOrtanca !== null) L.push(`   İlk yayıncıya göre gecikme: ortanca ${o.sd.gecikmeOrtanca} dk · en kötü ${o.sd.gecikmeEnKotu} dk`);
  for (const t of o.sd.yanlisFlas.slice(0, 4)) L.push(`   ✗ yanlış FLAŞ: ${kisalt(t, 55)}`);
  for (const s of o.sd.liste) L.push(`   ${s.saat} ${s.kademe} ${kisalt(s.baslik, 60)}`);
  L.push('');
  L.push(o.kacan.length ? `⚠️ KAÇAN HABER (${KACAN_KAYNAK}+ yayıncı, bizde yok): ${o.kacan.length}` : '✅ Kaçan büyük haber yok');
  for (const k of o.kacan) L.push(`   ${k.kaynak} yayıncı · ${kisalt(k.baslik, 60)}`);
  L.push('');
  L.push(`🔔 Bildirim: ${o.bildirim.toplam}${o.bildirim.kusurlu.length ? ` · ${o.bildirim.kusurlu.length} kusurlu` : ' · kusur yok'}`);
  for (const b of o.bildirim.kusurlu.slice(0, 4)) L.push(`   ${b.saat} (${b.kusur}) ${kisalt(b.govde, 55)}`);
  for (const b of o.bildirim.tekrar.slice(0, 4)) L.push(`   ${b.saat} (tekrar) ${kisalt(b.govde, 55)}`);
  const turler = Object.entries(o.x.turler).map(([k, n]) => `${k || 'diğer'} ${n}`).join(', ');
  L.push(`𝕏 Gönderi: ${o.x.toplam}${turler ? ` (${turler})` : ''}${o.x.kusurlu.length ? ` · ${o.x.kusurlu.length} kusurlu` : ' · kusur yok'}${o.x.basarisiz ? ` · ${o.x.basarisiz} başarısız` : ''}`);
  for (const p of o.x.kusurlu.slice(0, 4)) L.push(`   ${p.saat} (${p.kusur}) ${kisalt(p.baslik, 55)}`);
  L.push('');
  const tur = Object.entries(o.yayin.gorselTur).sort((a, b) => b[1] - a[1]).map(([k, n]) => `${k} ${n}`).join(', ');
  L.push(`📰 Yayına giren: ${o.yayin.dogrulanan} haber · görselsiz ${o.yayin.gorselsiz} (%${o.yayin.gorselsizYuzde})`, `   Görseller: ${tur || '-'}`);
  L.push(o.yayin.bosSaat.length ? `   Haber çıkmayan saatler: ${o.yayin.bosSaat.join(', ')}` : '   08.00–24.00 arası her saat haber çıktı');
  if (o.yayin.kesikMadde) L.push(`   Başı kesik madde: ${o.yayin.kesikMadde} haber`);
  L.push(`🤖 Özet: bugün ${o.ai.cagri} çağrı → ${o.ai.yayina} yayında · Gemini ${o.ai.geminiCagri} çağrı, ${o.ai.geminiHata} hata`);
  L.push(`🗞 ${o.bulten.ad || 'Bülten'}: ${o.bulten.madde} madde${o.bulten.tekrar ? ` · ${o.bulten.tekrar} tekrar` : ' · tekrar yok'}`);
  L.push('');
  if (o.cezalar.length) {
    L.push('🛠 Bugün düzeltilecekler:');
    for (const c of o.cezalar.sort((a, b) => b.n - a.n)) L.push(`   • ${c.neden} (−${c.n})`);
  } else L.push('🛠 Düzeltilecek bir şey görünmüyor.');
  return L.join('\n');
}

/** Firestore'dan son 24 saatin ham verisi (her sorgu kendi hatasını yutar; eksik bölüm boş görünür). */
async function topla(db, now = Date.now()) {
  const since = Timestamp.fromMillis(now - GUN_MS);
  const dene = async (f, yedek) => { try { return await f(); } catch { return yedek; } };
  const [sd, dogrulanan, bildirimler, x, news, brief, aiUsage, bulten] = await Promise.all([
    dene(async () => (await db.collection('articles').where('sd_at', '>=', since).orderBy('sd_at', 'desc').limit(60).get()).docs.map((d) => d.data()), []),
    dene(async () => (await db.collection('articles').where('verified', '==', true).where('verified_at', '>=', since).orderBy('verified_at', 'desc').limit(400).get()).docs.map((d) => d.data()), []),
    dene(async () => (await db.collection('notifications').where('sent_at', '>=', since).orderBy('sent_at', 'desc').limit(150).get()).docs.map((d) => d.data()), []),
    dene(async () => (await db.collection('x_yayin').where('at', '>=', now - GUN_MS).orderBy('at', 'desc').limit(150).get()).docs.map((d) => d.data()), []),
    dene(async () => (await db.doc('notify_state/news').get()).data() || {}, {}),
    dene(async () => (await db.doc('notify_state/brief').get()).data() || {}, {}),
    dene(async () => (await db.doc('notify_state/ai_usage').get()).data() || {}, {}),
    dene(async () => (await db.doc('briefings/latest').get()).data() || {}, {}),
  ]);
  return { sd, dogrulanan, bildirimler, x, hikayeler: news.stories || [], briefDone: brief.done || {}, brief, aiUsage, bulten };
}

async function runKaliteRapor(db, { now = Date.now(), token = '', fetchImpl = fetch } = {}) {
  const cfgRef = db.doc('app_meta/social');
  const config = (await cfgRef.get()).data() || {};
  const stateRef = db.doc('notify_state/kalite');
  const state = (await stateRef.get()).data() || {};
  if (!raporZamani({ now, state, config })) return { status: 'bekle' };
  if (!token || !config.owner_chat_id) return { status: 'telegram yok' };
  const o = ozetle(await topla(db, now), now);
  const text = raporMetni(o, now);
  await require('./social').telegramSend(fetchImpl, token, config.owner_chat_id, text.slice(0, 4000), { html: false });
  // Elle (/kalite) gönderim günlük 09:00 raporunu engellemez
  const elle = config.kalite_simdi === true;
  await stateRef.set({ ...(elle ? {} : { gunluk_gun: gunAnahtari(now) }), last_at: now, puan: o.puan, gecmis: [...(state.gecmis || []), { gun: gunAnahtari(now), puan: o.puan }].slice(-30) }, { merge: true });
  if (config.kalite_simdi === true) await cfgRef.set({ kalite_simdi: false }, { merge: true });
  return { status: 'gönderildi', puan: o.puan };
}

module.exports = { kesikMadde, tekrarBildirim, bosSaatler, runKaliteRapor, ozetle, raporMetni, raporZamani, baslikKusuru, topla, ortanca };
