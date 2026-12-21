'use strict';

/**
 * Faz 4 — ölçüm: X gönderilerinin performansı (Buffer API, kişisel anahtar BUFFER_API_KEY, ücretsiz planda ayda 1.000 istek).
 * - Pazartesi 12:00 TSİ sonrası ilk turda geçen haftanın (Pzt–Paz) gönderileri okunur, sahibin Telegram sohbetine
 *   yalnızca istatistik içeren "Haftalık X performansı" mesajı gider (patron raporundan ayrı mesaj).
 * - Sınırlı öğrenme: en iyi kategori ve saat dilimi `app_meta/ai.ogrenme` belgesine yazılır; X editörüne (ai-x) yalnızca
 *   İPUCU olarak verilir. Yayın ilkeleri, güvenlik denetimleri ve kredi sınırları değişmez.
 * - Kapatmak: app_meta/social.performans_enabled=false (rapor), app_meta/social.ogrenme=false (ipucu).
 * - Elle deneme: app_meta/social.performans_test=true → bir sonraki turda gönderilir (öğrenme yazılmaz), bayrak sıfırlanır.
 */

const { Timestamp } = require('firebase-admin/firestore');

const API = 'https://api.buffer.com/graphql';
const TZ_OFFSET_MS = 3 * 3_600_000;
const DAY = 86_400_000;
const MIN_POSTS = 3; // öğrenme için bir grupta en az gönderi
const TG_LIMIT = 3900;

const TUR_AD = { gelisme: 'Gelişme', teyit: 'Teyit', son_dakika: 'Son dakika', gundem: 'Gündem', akis: 'Akış', analiz: 'Gündem Analizi', bulten: 'Bülten', deprem: 'Deprem', piyasa: 'Piyasa', dizi: 'Dizi', haftalik: 'Haftanın olayları', resmi: 'Resmî Gazete', diger: 'Diğer' };
const DILIM_AD = { sabah: 'Sabah 06–11', ogle: 'Öğle 11–15', aksam: 'Akşam 15–20', gece: 'Gece 20–06' };

const fmt = (n) => new Intl.NumberFormat('tr-TR').format(Math.round(n || 0));
const fmt1 = (n) => new Intl.NumberFormat('tr-TR', { maximumFractionDigits: 1 }).format(n || 0);

/** Geçen haftanın (TSİ Pazartesi 00:00 – Pazar 23:59) aralığı ve anahtarı. */
function lastWeek(now) {
  const d = new Date(now + TZ_OFFSET_MS);
  const dow = (d.getUTCDay() + 6) % 7; // Pazartesi=0
  const thisMonday = Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate() - dow) - TZ_OFFSET_MS;
  const start = thisMonday - 7 * DAY;
  return { start, end: thisMonday, key: new Date(start + TZ_OFFSET_MS).toISOString().slice(0, 10) };
}

function dilim(ms) {
  const h = new Date(ms + TZ_OFFSET_MS).getUTCHours();
  if (h >= 6 && h < 11) return 'sabah';
  if (h >= 11 && h < 15) return 'ogle';
  if (h >= 15 && h < 20) return 'aksam';
  return 'gece';
}

/** Haftalık rapor zamanı mı? (Pazartesi 12:00 TSİ sonrası, bu hafta gönderilmediyse) */
function performansDue({ now, state = {}, config = {} }) {
  if (config.performans_test === true) return true;
  if (config.performans_enabled === false) return false;
  const d = new Date(now + TZ_OFFSET_MS);
  if (d.getUTCDay() !== 1 || d.getUTCHours() < (Number(config.rapor_saat) || 12)) return false;
  return state.last_week !== lastWeek(now).key;
}

const POSTS_QUERY = `query Posts($input: PostsInput!, $first: Int, $after: String) {
  posts(input: $input, first: $first, after: $after) {
    edges { node { id status text sentAt dueAt channelService externalLink assets { __typename } metrics { type value } } }
    pageInfo { hasNextPage endCursor }
  }
}`;

async function gql(fetchImpl, key, query, variables) {
  const res = await fetchImpl(API, {
    method: 'POST',
    headers: { Authorization: `Bearer ${key}`, 'Content-Type': 'application/json' },
    body: JSON.stringify({ query, variables }),
  });
  const body = await res.json().catch(() => ({}));
  if (!res.ok || (body.errors && body.errors.length)) {
    const msg = (body.errors && body.errors[0] && body.errors[0].message) || `HTTP ${res.status}`;
    throw new Error(`Buffer API: ${String(msg).slice(0, 160)}`);
  }
  return body.data || {};
}

/**
 * Aralıktaki gönderilen X gönderilerini okur. Önce sunucu tarafı filtre + sıralama denenir; şema kabul etmezse
 * filtresiz okunur ve tarih süzgeci kodda uygulanır (en fazla `maxPages` sayfa → istek sınırı korunur).
 */
async function fetchPosts({ key, orgId, start, end, fetchImpl = fetch, maxPages = 8 }) {
  if (!orgId) {
    const a = await gql(fetchImpl, key, '{ account { organizations { id } } }', {});
    orgId = a.account && a.account.organizations && a.account.organizations[0] && a.account.organizations[0].id;
    if (!orgId) throw new Error('Buffer API: organizasyon bulunamadı');
  }
  const variants = [
    { organizationId: orgId, filter: { status: ['sent'], dueAt: { start: new Date(start).toISOString(), end: new Date(end).toISOString() } }, sort: [{ field: 'dueAt', direction: 'desc' }] },
    { organizationId: orgId },
  ];
  let lastErr = null;
  for (const input of variants) {
    try {
      const out = [];
      let after = null;
      for (let page = 0; page < maxPages; page++) {
        const d = await gql(fetchImpl, key, POSTS_QUERY, { input, first: 100, after });
        const conn = d.posts || {};
        const nodes = (conn.edges || []).map((e) => e && e.node).filter(Boolean);
        out.push(...nodes);
        // Sıralı okumada aralığın başından eskiye inildiyse dur
        const oldest = nodes.length ? Math.min(...nodes.map((n) => Date.parse(n.sentAt || n.dueAt) || Infinity)) : -Infinity;
        if (!conn.pageInfo || !conn.pageInfo.hasNextPage || (input.sort && oldest < start)) break;
        after = conn.pageInfo.endCursor;
      }
      return { orgId, posts: out.filter((p) => {
        const t = Date.parse(p.sentAt || '');
        return p.status === 'sent' && t >= start && t < end && (!p.channelService || p.channelService === 'twitter');
      }) };
    } catch (err) { lastErr = err; }
  }
  throw lastErr || new Error('Buffer API: okunamadı');
}

const metric = (p, type) => {
  const m = (p.metrics || []).find((x) => x && x.type === type);
  return m ? Number(m.value) || 0 : 0;
};

/** Gönderinin türü: social_log kaydıyla (zaman ±3 dk + bağlantı) eşleştirilir; yoksa metinden tahmin edilir. */
function classify(post, logs) {
  const t = Date.parse(post.sentAt);
  const text = String(post.text || '');
  // Metninden kesin anlaşılan türler (kayıt eşleşmesinden önce)
  const byText = textTur(text);
  if (byText) return { tur: byText, kategori: '', baslik: '' };
  const near = logs.filter((l) => Math.abs(l.at - t) <= 3 * 60_000);
  // Buffer bağlantıları kısaltabilir: önce bağlantı, yoksa zamanca en yakın kayıt
  const hit = near.find((l) => l.url && text.includes(l.url))
    || near.sort((a, b) => Math.abs(a.at - t) - Math.abs(b.at - t))[0] || null;
  if (hit) return { tur: hit.tur || 'diger', kategori: hit.cat || '', baslik: hit.title || '' };
  if (/SON DAKİKA/.test(text)) return { tur: 'son_dakika', kategori: '', baslik: '' };
  return { tur: 'gundem', kategori: '', baslik: '' };
}

/** Gönderi metninden tür (yoksa ''): GELİŞME/TEYİT, dizi, haftalık, akış, analiz, deprem, piyasa. */
function textTur(text) {
  const t = String(text || '');
  if (/^GELİŞME \|/.test(t)) return 'gelisme';
  if (/^TEYİT \|/.test(t)) return 'teyit';
  if (/^1\/\d+ Haftanın/.test(t)) return 'haftalik';
  if (/^\d+\/\d+ /.test(t)) return 'dizi';
  if (/^(Sabah|Öğle|Akşam|Gece) Akışı \|/.test(t)) return 'akis';
  if (/^Gündem Analizi \|/.test(t)) return 'analiz';
  if (/büyüklüğünde deprem/.test(t) && /#deprem/.test(t)) return 'deprem';
  if (/piyasalar \|/i.test(t.split('\n')[0]) || /^PİYASA \|/.test(t)) return 'piyasa';
  if (/^RESM[İÎ] GAZETE \|/i.test(t)) return 'resmi';
  return '';
}

/**
 * Zayıf tür (isteğe bağlı içerikler): haftada ≥3 gönderisi olup ortalama gösterimi genel ortalamanın yarısının altında
 * kalan tür. Varsayılan 4 hafta üst üste zayıf kalırsa sahibe öneri gider (son dakika, gündem, gelişme, deprem önerilmez).
 * Saf fonksiyon. @returns {{zayif: object (tür → ardışık hafta), kapat: Array<{tur, ayar}>}}
 */
const AZALTILABILIR = { dizi: 'flood_enabled', haftalik: 'x_haftalik', akis: 'send_akis', analiz: 'send_analiz', piyasa: 'x_piyasa' };
function zayifTurler(sum, prev = {}, { hafta = 4 } = {}) {
  const genel = sum.n ? sum.total.gosterim / sum.n : 0;
  const zayif = {};
  const kapat = [];
  for (const [tur, ayar] of Object.entries(AZALTILABILIR)) {
    const g = sum.byTur[tur];
    if (!g || g.n < MIN_POSTS || !genel || g.ort >= genel / 2) continue;
    zayif[tur] = (prev[tur] || 0) + 1;
    if (zayif[tur] >= hafta) kapat.push({ tur, ayar });
  }
  return { zayif, kapat };
}

/** Saf fonksiyon: gönderi listesi → haftalık özet. */
function summarize(posts, logs = []) {
  const rows = posts.map((p) => {
    const c = classify(p, logs);
    const t = Date.parse(p.sentAt);
    return {
      id: p.id, at: t, tur: c.tur, kategori: c.kategori, dilim: dilim(t), kart: (p.assets || []).length > 0,
      baslik: c.baslik || String(p.text || '').split('\n')[0].replace(/^SON DAKİKA \| /, '').slice(0, 90),
      gosterim: metric(p, 'impressions'), tiklama: metric(p, 'clicks'), begeni: metric(p, 'reactions'),
      yeniden: metric(p, 'reposts'), yorum: metric(p, 'comments'),
    };
  });
  const group = (keyFn) => {
    const g = {};
    for (const r of rows) {
      const k = keyFn(r);
      if (!k) continue;
      g[k] = g[k] || { n: 0, gosterim: 0, tiklama: 0, etkilesim: 0 };
      g[k].n += 1; g[k].gosterim += r.gosterim; g[k].tiklama += r.tiklama; g[k].etkilesim += r.begeni + r.yeniden + r.yorum;
    }
    for (const v of Object.values(g)) { v.ort = v.n ? v.gosterim / v.n : 0; v.tik_ort = v.n ? v.tiklama / v.n : 0; }
    return g;
  };
  const total = rows.reduce((a, r) => ({
    gosterim: a.gosterim + r.gosterim, tiklama: a.tiklama + r.tiklama, begeni: a.begeni + r.begeni,
    yeniden: a.yeniden + r.yeniden, yorum: a.yorum + r.yorum,
  }), { gosterim: 0, tiklama: 0, begeni: 0, yeniden: 0, yorum: 0 });
  const sorted = [...rows].sort((a, b) => b.gosterim - a.gosterim || b.tiklama - a.tiklama);
  return {
    n: rows.length, total,
    etkilesimOrani: total.gosterim ? ((total.begeni + total.yeniden + total.yorum + total.tiklama) / total.gosterim) * 100 : 0,
    byTur: group((r) => r.tur), byDilim: group((r) => r.dilim), byKart: group((r) => (r.kart ? 'kartlı' : 'kartsız')),
    byKategori: group((r) => r.kategori || ''),
    top: sorted.slice(0, 3), bottom: sorted.length > 3 ? sorted.slice(-3).reverse() : [],
  };
}

const best = (g) => {
  const c = Object.entries(g).filter(([, v]) => v.n >= MIN_POSTS).sort((a, b) => b[1].ort - a[1].ort);
  return c.length ? { ad: c[0][0], ort: Math.round(c[0][1].ort), n: c[0][1].n } : null;
};

/** Sınırlı öğrenme: yalnızca en iyi kategori/saat dilimi/tür (her grupta ≥3 gönderi). */
function learning(sum, weekKey) {
  if (sum.n < MIN_POSTS * 2) return null;
  const kat = best(sum.byKategori);
  const dil = best(sum.byDilim);
  const tur = best(sum.byTur);
  if (!kat && !dil && !tur) return null;
  return {
    hafta: weekKey, gonderi: sum.n, ort_gosterim: Math.round(sum.total.gosterim / sum.n),
    ...(kat ? { en_iyi_kategori: kat } : {}), ...(dil ? { en_iyi_dilim: dil } : {}), ...(tur ? { en_iyi_tur: tur } : {}),
  };
}

/** X editörüne verilecek tek satırlık ipucu (yoksa boş). */
function learningHint(o) {
  if (!o || !o.hafta) return '';
  const parts = [];
  if (o.en_iyi_kategori) parts.push(`en çok gösterim alan kategori ${o.en_iyi_kategori.ad} (ort. ${o.en_iyi_kategori.ort})`);
  if (o.en_iyi_dilim) parts.push(`en iyi saat dilimi ${DILIM_AD[o.en_iyi_dilim.ad] || o.en_iyi_dilim.ad} (ort. ${o.en_iyi_dilim.ort})`);
  if (o.en_iyi_tur) parts.push(`en iyi tür ${TUR_AD[o.en_iyi_tur.ad] || o.en_iyi_tur.ad}`);
  if (!parts.length) return '';
  return `GEÇEN HAFTA ÖLÇÜM (${o.hafta} haftası, ${o.gonderi} gönderi, ort. ${o.ort_gosterim} gösterim): ${parts.join('; ')}. `
    + 'Yalnızca İPUCU: haber değeri, yayın ilkeleri ve güvenlik kuralları her zaman önce gelir; bu bilgiyle önemsiz haber gönderme.';
}

/** Telegram metni (düz metin, yalnızca istatistik). */
function performansText(sum, { start, end }) {
  const d = (ms) => new Intl.DateTimeFormat('tr-TR', { timeZone: 'Europe/Istanbul', day: 'numeric', month: 'long' }).format(new Date(ms));
  const lines = [`📈 Haftalık X performansı (${d(start)} – ${d(end - 1)})`, ''];
  if (!sum.n) {
    lines.push('Bu aralıkta gönderilmiş X gönderisi bulunamadı.');
    return lines.join('\n');
  }
  const t = sum.total;
  lines.push(
    `Gönderi: ${fmt(sum.n)} | Gösterim: ${fmt(t.gosterim)} (ort. ${fmt(t.gosterim / sum.n)})`,
    `Tıklama: ${fmt(t.tiklama)} | Beğeni: ${fmt(t.begeni)} | Yeniden paylaşım: ${fmt(t.yeniden)} | Yorum: ${fmt(t.yorum)}`,
    `Etkileşim oranı: %${fmt1(sum.etkilesimOrani)}`,
  );
  const block = (title, g, names = {}) => {
    const e = Object.entries(g).sort((a, b) => b[1].ort - a[1].ort);
    if (!e.length) return;
    lines.push('', title);
    for (const [k, v] of e) lines.push(`• ${names[k] || k}: ${v.n} gönderi, ort. ${fmt(v.ort)} gösterim, ${fmt1(v.tik_ort)} tıklama`);
  };
  block('Türe göre', sum.byTur, TUR_AD);
  block('Saat dilimine göre (TSİ)', sum.byDilim, DILIM_AD);
  block('Görsel kart', sum.byKart);
  block('Kategoriye göre', sum.byKategori);
  const row = (r) => `• ${r.baslik} — ${fmt(r.gosterim)} gösterim, ${fmt(r.tiklama)} tıklama (${TUR_AD[r.tur] || r.tur})`;
  if (sum.top.length) { lines.push('', 'En çok gösterim alan 3'); sum.top.forEach((r) => lines.push(row(r))); }
  if (sum.bottom.length) { lines.push('', 'En az gösterim alan 3'); sum.bottom.forEach((r) => lines.push(row(r))); }
  lines.push('', '(Buffer metrikleri günde bir güncellenir; son günün sayıları eksik olabilir.)');
  let text = lines.join('\n');
  if (text.length > TG_LIMIT) text = `${text.slice(0, TG_LIMIT - 1)}…`;
  return text;
}

async function readLogs(db, start, end) {
  const snap = await db.collection('social_log')
    .where('at', '>=', Timestamp.fromMillis(start - 5 * 60_000)).where('at', '<', Timestamp.fromMillis(end + 5 * 60_000))
    .limit(1000).get();
  return snap.docs.map((d) => d.data()).filter((l) => l.make === true || ['akis', 'analiz'].includes(l.tur))
    .filter((l) => l.dry_run !== true)
    .map((l) => ({ at: l.at && l.at.toMillis ? l.at.toMillis() : 0, tur: l.tur, url: l.url || '', cat: l.cat || '', title: l.title || '' }));
}

/**
 * Bir tur: zamanıysa geçen haftanın performansını okur, sahibine gönderir, öğrenme ipucunu yazar.
 * @returns {Promise<{status: string, text?: string}>}
 */
/**
 * Para kazanma takibi (X İçerik Üreticisi Gelir Paylaşımı): son 3 ayda ≥5M organik gösterim + ≥500 onaylı takipçi
 * + X Premium. Haftalık gösterimler notify_state/performans.gosterim_hafta'da tutulur; son 13 hafta toplanır.
 * Hedef/takipçi: app_meta/social.gelir_hedef_gosterim (vars. 5.000.000), x_onayli_takipci (elle girilir). Saf fonksiyon.
 */
function gelirText(hist = {}, config = {}) {
  const keys = Object.keys(hist).sort().slice(-13);
  const toplam = keys.reduce((a, k) => a + (Number(hist[k]) || 0), 0);
  const hedef = Number(config.gelir_hedef_gosterim) || 5000000;
  const son = Number(hist[keys[keys.length - 1]]) || 0;
  const gereken = Math.ceil(hedef / 13);
  const lines = ['', '💰 Gelir paylaşımı hedefi (son 13 hafta)',
    `• Gösterim: ${fmt(toplam)} / ${fmt(hedef)} (%${fmt1((toplam / hedef) * 100)}), ${keys.length} haftalık veri`,
    `• Haftalık gereken ort.: ${fmt(gereken)} | geçen hafta: ${fmt(son)}${son >= gereken ? ' ✅' : ` (x${fmt1(gereken / Math.max(son, 1))} artmalı)`}`];
  const tk = Number(config.x_onayli_takipci);
  if (tk >= 0 && config.x_onayli_takipci !== undefined) lines.push(`• Onaylı takipçi: ${fmt(tk)} / 500${tk >= 500 ? ' ✅' : ''}`);
  else lines.push('• Onaylı takipçi: app_meta/social.x_onayli_takipci alanına elle girin (hedef 500).');
  if (toplam >= hedef && tk >= 500) lines.push('🎉 Eşikler tamam: X → Para kazanma → Gelir paylaşımı başvurusu yapılabilir (X Premium gerekir).');
  return lines.join('\n');
}

async function runPerformans(db, { now = Date.now(), token = '', bufferKey = '', fetchImpl = fetch } = {}) {
  const cfgRef = db.doc('app_meta/social');
  const config = (await cfgRef.get()).data() || {};
  const stateRef = db.doc('notify_state/performans');
  const state = (await stateRef.get()).data() || {};
  if (!performansDue({ now, state, config })) return { status: 'bekle' };
  const test = config.performans_test === true;
  const week = lastWeek(now);
  const done = async (status, extra = {}) => {
    await cfgRef.set({ performans_status: status, performans_run_at: Timestamp.fromMillis(now), ...(test ? { performans_test: false } : {}) }, { merge: true });
    if (!test) await stateRef.set({ last_week: week.key, last_at: now, ...extra }, { merge: true });
    return { status };
  };
  if (!bufferKey) return done('Buffer anahtarı yok (BUFFER_API_KEY)');
  if (!token || !config.owner_chat_id) return done('Telegram jetonu / owner_chat_id yok');

  let posts;
  try {
    ({ posts } = await fetchPosts({ key: bufferKey, orgId: config.buffer_org_id || '', start: week.start, end: week.end, fetchImpl }));
  } catch (err) {
    // Hata: bu hafta tekrar denensin diye state yazılmaz (bir sonraki turda yeniden)
    await cfgRef.set({ performans_status: `hata: ${err.message}`, performans_run_at: Timestamp.fromMillis(now), ...(test ? { performans_test: false } : {}) }, { merge: true });
    return { status: `hata: ${err.message}` };
  }
  let logs = [];
  try { logs = await readLogs(db, week.start, week.end); } catch { logs = []; }
  const sum = summarize(posts, logs);
  let text = performansText(sum, week);
  try { text = `${text}\n${await require('./ornek').karneText(db, week)}`.slice(0, 3950); } catch { /* karne olmadan da gider */ }
  const gosterimHafta = { ...(state.gosterim_hafta || {}), [week.key]: sum.total.gosterim };
  try { text = `${text}\n${gelirText(gosterimHafta, config)}`; } catch { /* takip olmadan da gider */ }
  try { text = `${text}\n${await stratejiText(db, sum, { now, fetchImpl })}`.slice(0, 3990); } catch { /* strateji olmadan da gider */ }
  const { telegramSend } = require('./social');
  try {
    await telegramSend(fetchImpl, token, config.owner_chat_id, text, { html: false });
  } catch (err) {
    await cfgRef.set({ performans_status: `telegram hatası: ${err.message}`, ...(test ? { performans_test: false } : {}) }, { merge: true });
    return { status: `hata: ${err.message}` };
  }
  // Ölçüme göre azaltma (Aralık 2026): en az 4 hafta üst üste zayıf kalan isteğe bağlı tür için sahibe GEREKÇELİ ÖNERİ
  // gider; sistem kendi kendine kapatmaz. Eski otomatik kapatma: x_otomatik_azalt=true. Hafta sayısı: x_azalt_hafta.
  let zayif = state.zayif || {};
  if (!test && config.x_otomatik_azalt !== false) {
    const z = zayifTurler(sum, zayif, { hafta: Number(config.x_azalt_hafta) || 4 });
    zayif = z.zayif;
    if (z.kapat.length) {
      const otomatik = config.x_otomatik_azalt === true;
      if (otomatik) await cfgRef.set(Object.fromEntries(z.kapat.map((k) => [k.ayar, false])), { merge: true });
      const names = z.kapat.map((k) => `${TUR_AD[k.tur] || k.tur} (${k.ayar}=false)`).join(', ');
      const hafta = Number(config.x_azalt_hafta) || 4;
      const metin = otomatik
        ? `⚙️ Otomatik azaltma: ${hafta} haftadır ortalamanın yarısının altında kalan tür kapatıldı: ${names}. Yeniden açmak için ayarı true yapın.`
        : `💡 Öneri: ${hafta} haftadır gösterimi ortalamanın yarısının altında kalan tür(ler): ${names}. Kapatmak isterseniz bu ayarı false yapın; sistem kendisi kapatmadı.`;
      try { await telegramSend(fetchImpl, token, config.owner_chat_id, metin, { html: false }); } catch { /* rapor zaten gitti */ }
    }
  }
  if (!test && config.ogrenme !== false) {
    const o = learning(sum, week.key);
    if (o) await db.doc('app_meta/ai').set({ ogrenme: { ...o, at: Timestamp.fromMillis(now) } }, { merge: true });
  }
  const r = await done(`gönderildi (${sum.n} gönderi, ${fmt(sum.total.gosterim)} gösterim)${test ? ' [deneme]' : ''}`, { gosterim_hafta: gosterimHafta, zayif });
  return { ...r, text };
}

/** Aşama 9: gelecek hafta için 3 strateji önerisi (Gemini; yoksa kural). Doğruluk/tarafsızlık ilkesi sabittir. */
async function stratejiText(db, sum, { now = Date.now(), fetchImpl = fetch, generate } = {}) {
  if (!sum.n) return '';
  const veri = {
    gonderi: sum.n, ort_gosterim: Math.round(sum.total.gosterim / sum.n),
    tur: Object.fromEntries(Object.entries(sum.byTur).map(([k, v]) => [k, Math.round(v.ort)])),
    dilim: Object.fromEntries(Object.entries(sum.byDilim).map(([k, v]) => [k, Math.round(v.ort)])),
    kategori: Object.fromEntries(Object.entries(sum.byKategori).map(([k, v]) => [k, Math.round(v.ort)])),
    kart: Object.fromEntries(Object.entries(sum.byKart).map(([k, v]) => [k, Math.round(v.ort)])),
  };
  const prompt = [require('./editor').preamble(),
    'GÖREV: Geçen haftanın X ölçümlerine (ortalama gösterim) bakarak gelecek hafta için EN FAZLA 3 kısa, uygulanabilir içerik',
    'stratejisi öner (saat dilimi, tür, kategori, görsel kart). Yalnızca verilen sayılara dayan; sayı uydurma. Doğruluk ve',
    'tarafsızlıktan ödün veren, tık tuzağı ya da kışkırtıcı öneri YAZMA. Veri az ise bunu söyle.',
    `VERİ: ${JSON.stringify(veri)}`,
    'Yalnızca JSON: {"oneriler":["...","...","..."]}'].join('\n');
  let oneriler = [];
  try {
    const gem = require('./gemini');
    const gen = generate || (async (p) => gem.generate(p, { config: await gem.loadAiConfig(db), fetchImpl, maxOutputTokens: 2048, timeoutMs: 45_000, json: true, db, role: 'rapor', now }));
    const r = await gen(prompt);
    if (r.text) {
      const s = String(r.text).replace(/```(?:json)?/gi, '');
      const o = JSON.parse(s.slice(s.indexOf('{'), s.lastIndexOf('}') + 1));
      oneriler = (Array.isArray(o.oneriler) ? o.oneriler : []).map((x) => String(x).slice(0, 200)).slice(0, 3);
    }
  } catch { oneriler = []; }
  if (!oneriler.length) {
    const o = learning(sum, '-');
    if (o && o.en_iyi_dilim) oneriler.push(`En iyi saat dilimi ${DILIM_AD[o.en_iyi_dilim.ad] || o.en_iyi_dilim.ad}: önemli haberleri bu dilimde önceliklendirin.`);
    if (o && o.en_iyi_kategori) oneriler.push(`En çok gösterim alan kategori ${o.en_iyi_kategori.ad}: bu kategoride haber değeri yüksek gelişmeleri kaçırmayın.`);
    if (!oneriler.length) oneriler.push('Veri az: en az 2 hafta ölçüm biriktikten sonra strateji önerilecek.');
  }
  return ['', '📌 Gelecek hafta stratejisi (öneri)', ...oneriler.map((x) => `• ${x}`)].join('\n');
}

/** ai-x için: ipucu açıksa ve 14 günden yeni ise metni döndürür. */
async function loadLearningHint(db, now = Date.now()) {
  try {
    const social = (await db.doc('app_meta/social').get()).data() || {};
    if (social.ogrenme === false) return '';
    const ai = (await db.doc('app_meta/ai').get()).data() || {};
    const o = ai.ogrenme;
    const at = o && o.at && o.at.toMillis ? o.at.toMillis() : 0;
    if (!o || now - at > 14 * DAY) return '';
    return learningHint(o);
  } catch { return ''; }
}

module.exports = {
  textTur, zayifTurler, metric, lastWeek, dilim, performansDue, fetchPosts, classify, summarize, learning, learningHint, performansText,
  runPerformans, loadLearningHint, POSTS_QUERY, stratejiText, gelirText,
};
