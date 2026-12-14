'use strict';

/**
 * Ana ekran widget'ları için tek belge: app_config/widget (herkese açık okuma; iOS widget'ı sunucudan kendisi çeker,
 * Android widget'ını uygulama doldurur). Tek okuma = gündemin ilk 4 başlığı, son ve en büyük deprem (24 saat),
 * Dolar / Euro / gram altın, canlı maçlar. `json` alanı düz JSON metnidir (Swift'te JSONDecoder ile çözülür).
 * Yalnız içerik değişince yazılır (her turda 1 okuma seti, çoğu zaman 0 yazma).
 */

const crypto = require('node:crypto');
const { Timestamp } = require('firebase-admin/firestore');

/** Belge içeriği (saf fonksiyon). */
function buildWidget({ briefing = {}, quakes = {}, market = {}, live = [], verified = [] } = {}, now = Date.now()) {
  // 1.1.1: başlıklar doğrulanmış olaylardan, yapay zekâ başlığıyla (yayıncı başlığı yok). Hiç yoksa boş.
  const items = verified.filter((a) => a && a.ai_title).slice(0, 4)
    .map((a) => ({ id: String(a.id || ''), t: String(a.ai_title).slice(0, 140), s: String(a.source_name || ''), n: Number((a.brief && a.brief.n) || a.source_count) || 0 }));
  const qs = (quakes.items || []).filter((q) => q && Number.isFinite(q.mag) && now - (q.time_ms || 0) <= 24 * 3_600_000);
  const pack = (q) => (q ? { m: Math.round(q.mag * 10) / 10, p: String(q.place || 'Türkiye').slice(0, 60), at: q.time_ms, d: Number.isFinite(q.depth) ? Math.round(q.depth) : null } : null);
  const latestQuake = qs.slice().sort((a, b) => b.time_ms - a.time_ms)[0];
  const strongest = qs.slice().sort((a, b) => b.mag - a.mag)[0];
  const mk = Object.fromEntries((market.items || []).filter((i) => ['usdtry', 'eurtry', 'gram_gold'].includes(i.id))
    .map((i) => [i.id, { v: i.value, c: i.change_pct ?? null }]));
  const matches = live.slice(0, 3).map((m) => ({
    h: (m.home && (m.home.short || m.home.name)) || '', a: (m.away && (m.away.short || m.away.name)) || '',
    gh: (m.goals && m.goals.home) ?? 0, ga: (m.goals && m.goals.away) ?? 0, min: (m.status && m.status.elapsed) ?? null,
  }));
  return { v: 1, slot: briefing.slot || '', headlines: items, quake: pack(latestQuake), strongest: pack(strongest), quakes24: qs.length, market: mk, live: matches };
}

async function runWidget(db, { now = Date.now() } = {}) {
  const [b, q, m, lv, vf] = await Promise.all([
    db.doc('briefings/latest').get(), db.doc('quakes/latest').get(), db.doc('market/latest').get(),
    db.collection('matches').where('is_live', '==', true).limit(3).get().catch(() => ({ docs: [] })),
    db.collection('articles').where('verified', '==', true).orderBy('verified_at', 'desc').limit(4).get().catch(() => ({ docs: [] })),
  ]);
  const verified = vf.docs.map((d) => ({ id: d.id, ...d.data() }));
  const doc = buildWidget({ briefing: b.data() || {}, quakes: q.data() || {}, market: m.data() || {}, live: lv.docs.map((d) => d.data()), verified }, now);
  const json = JSON.stringify(doc);
  const hash = crypto.createHash('sha1').update(json).digest('hex').slice(0, 16);
  const ref = db.doc('app_config/widget');
  const cur = (await ref.get()).data() || {};
  if (cur.hash === hash) return { status: 'aynı' };
  await ref.set({ json, hash, updated_at: Timestamp.fromMillis(now), updated_ms: now });
  return { status: 'yazıldı', headlines: doc.headlines.length, quakes24: doc.quakes24 };
}

module.exports = { buildWidget, runWidget };
