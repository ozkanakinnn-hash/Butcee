'use strict';

/**
 * HAFTALIK YAPAY ZEKÂ KARNESİ (25 Aralık 2026): pazartesi 10.00 TSİ sonrası bir kez, sahibin Telegram sohbetine.
 * Hangi model kaç çağrıda kaç hata yaptı, ortalama süre; OpenAI ajanları kaç iş yaptı, kaç sent harcadı; ayın kalanı.
 * Kaynak: notify_state/nobetci (sayaçlar), hibrit_isler (ücretli işler), hibrit_butce/{ay}. Yapay zekâ çağrısı yapmaz.
 * Kapatmak: app_meta/social.karne=false. Durum: notify_state/karne.
 */

const TZ = 3 * 3_600_000;
const HAFTA = 7 * 86_400_000;
const AD = { yazar: 'Yedek yazar', denetci: 'Denetçi', hakem: 'FLAŞ hakemi', diger: 'Test (gölge)' };

function karneZamani({ now, state = {}, config = {} }) {
  if (config.karne === false) return false;
  const y = new Date(now + TZ);
  const gun = y.toISOString().slice(0, 10);
  return y.getUTCDay() === 1 && y.getUTCHours() >= 10 && state.gun !== gun;
}

/** Saf: ham veriden karne. */
function karne({ gunler = {}, isler = [], butce = {}, limit = 0 } = {}, now = Date.now()) {
  const modeller = {};
  for (const [g, m] of Object.entries(gunler)) {
    if (now - Date.parse(`${g}T00:00:00Z`) > HAFTA + 86_400_000) continue;
    for (const [k, e] of Object.entries(m)) {
      const o = modeller[k] || { ad: e.ad || k, n: 0, hata: 0, ms: 0 };
      modeller[k] = { ad: o.ad, n: o.n + (e.n || 0), hata: o.hata + (e.hata || 0), ms: o.ms + (e.ms || 0) };
    }
  }
  const ajan = {};
  for (const i of isler) {
    const a = i.ajan || (i.mode === 'yedek' ? 'yazar' : 'diger');
    const o = ajan[a] || { n: 0, ok: 0, duzeltti: 0, reddetti: 0, mikro: 0 };
    ajan[a] = { n: o.n + 1, ok: o.ok + (i.status === 'ok' ? 1 : 0), duzeltti: o.duzeltti + (i.decision === 'revise' ? 1 : 0), reddetti: o.reddetti + (i.decision === 'reject' ? 1 : 0), mikro: o.mikro + (Number(i.charged_micros) || 0) };
  }
  return {
    modeller: Object.values(modeller).sort((a, b) => b.n - a.n).map((m) => ({ ad: m.ad, n: m.n, hata: m.hata, sn: m.n > m.hata ? m.ms / (m.n - m.hata) / 1000 : 0 })),
    ajan, ayHarcama: (Number(butce.spent_micros) || 0) / 1e6, limit: limit / 1e6,
  };
}

const usd = (x, n = 2) => `${x.toFixed(n).replace('.', ',')} $`;
function karneMetni(k) {
  const L = ['📊 HAFTALIK YAPAY ZEKÂ KARNESİ', '', 'Ücretsiz modeller:'];
  if (!k.modeller.length) L.push('   kayıt yok');
  for (const m of k.modeller.slice(0, 8)) L.push(`   ${m.ad}: ${m.n} deneme, ${m.hata} hata${m.sn ? `, ort. ${m.sn.toFixed(1).replace('.', ',')} sn` : ''}`);
  L.push('', 'OpenAI ajanları:');
  const a = Object.entries(k.ajan);
  if (!a.length) L.push('   bu hafta çalışmadı');
  for (const [ad, o] of a) {
    const ek = ad === 'hakem' ? `${o.reddetti} FLAŞ geri çevrildi` : ad === 'denetci' ? `${o.duzeltti} düzeltme, ${o.reddetti} ret` : `${o.duzeltti} metin`;
    L.push(`   ${AD[ad] || ad}: ${o.n} iş, ${ek}, ${usd(o.mikro / 1e6, 3)}`);
  }
  L.push('', `Bu ay harcanan: ${usd(k.ayHarcama)} / ${usd(k.limit)}`);
  return L.join('\n');
}

async function topla(db, now = Date.now()) {
  const dene = async (f, y) => { try { return await f(); } catch { return y; } };
  const ay = new Date(now + TZ).toISOString().slice(0, 7);
  const [nb, isler, butce, ai] = await Promise.all([
    dene(async () => (await db.doc('notify_state/nobetci').get()).data() || {}, {}),
    dene(async () => (await db.collection('hibrit_isler').where('at', '>=', now - HAFTA).limit(1000).get()).docs.map((d) => d.data()), []),
    dene(async () => (await db.doc(`hibrit_butce/${ay}`).get()).data() || {}, {}),
    dene(async () => (await db.doc('app_meta/ai').get()).data() || {}, {}),
  ]);
  return { gunler: nb.gunler || {}, isler, butce, limit: require('./openai-editor').limitMikro(ai.hibrit_editor || {}) };
}

async function runKarne(db, { now = Date.now(), token = '', fetchImpl = fetch } = {}) {
  const config = (await db.doc('app_meta/social').get()).data() || {};
  const ref = db.doc('notify_state/karne');
  if (!token || !config.owner_chat_id || !karneZamani({ now, state: (await ref.get()).data() || {}, config })) return { status: 'bekle' };
  const metin = karneMetni(karne(await topla(db, now), now));
  await require('./social').telegramSend(fetchImpl, token, config.owner_chat_id, metin.slice(0, 4000), { html: false });
  await ref.set({ gun: new Date(now + TZ).toISOString().slice(0, 10), at: now });
  return { status: 'gönderildi' };
}

module.exports = { karne, karneMetni, karneZamani, topla, runKarne };
