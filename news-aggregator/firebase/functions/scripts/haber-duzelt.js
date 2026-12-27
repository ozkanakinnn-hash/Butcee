'use strict';

/**
 * Yayındaki bir haberin başlığını/özetini elle düzeltir (editör düzeltmesi): scripts/duzelt/<dosya>.json
 * { id, baslik, ozet?, neden? }. Olaydaki bütün haber belgelerine yazar; görsel başlık kartıysa kart yeni başlıkla
 * yeniden çizilir. Bildirim GÖNDERMEZ, X'e paylaşmaz.
 * Yalnız "öne çıkanlar" maddeleri için: { noktalar: [{ id, eski, yeni }] } (yeni: null → madde çıkarılır).
 *   node scripts/haber-duzelt.js <dosya adı>
 */
const path = require('path');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { initAdmin } = require('./init-admin');

/** Toplu düzeltme: { haberler: [{ id, baslik?, ozet?, konu?, gizle? }] }; gizle → akış ve siteden çıkar (belge silinmez). */
async function topluDuzelt(db, liste = [], opts = {}) {
  const out = [];
  for (const d of liste) {
    try {
      if (d.baslik) out.push((await duzelt(db, d, opts)).yeni);
      if (d.konu) out.push(`${d.id.slice(0, 6)} → ${d.konu}: ${(await require('../src/editor-ozet').konuUygula(db, d.id, d.konu, { zorla: true })) || 'aynı'}`);
      if (d.gizle) { await db.doc(`articles/${d.id}`).update({ verified: false, site_listed: false, elle_gizlendi: d.gizle }); out.push(`${d.id.slice(0, 6)} gizlendi`); }
    } catch (e) { out.push(`${String(d.id).slice(0, 6)} HATA ${e.message}`); }
  }
  return out;
}

async function duzelt(db, d, { now = Date.now(), kartFn } = {}) {
  if (!d || !/^[\w-]{6,}$/.test(String(d.id || '')) || String(d.baslik || '').trim().length < 15) throw new Error('Geçersiz düzeltme dosyası');
  const ref = db.doc(`articles/${d.id}`);
  const snap = await ref.get();
  if (!snap.exists) throw new Error('Haber bulunamadı');
  const a = snap.data() || {};
  const u = { ai_title: d.baslik.trim(), elle_duzeltme_at: now, bildirim_baslik: '' }; // eski kısa bildirim başlığı da yanlış olabilir
  if (d.ozet) u['brief.text'] = d.ozet.trim();
  if (d.neden) u['brief.why'] = d.neden.trim();
  if (Array.isArray(d.maddeler)) u['brief.points'] = d.maddeler;
  const kw = require('../src/text').searchKeywords(d.baslik);
  if (kw.length) u.search_keywords = FieldValue.arrayUnion(...kw);
  if (a.visual && a.visual.kind === 'kart') {
    const cat = a.category_id ? (a.kategori_once || a.category_id.id || '') : '';
    // Betik ortamında varsayılan depolama alanı tanımlı değil: projenin alanı açıkça verilir
    const upload = kartFn ? undefined : (png, o) => {
      const { getApp } = require('firebase-admin/app');
      const bucket = require('firebase-admin/storage').getStorage().bucket(`${getApp().options.projectId || process.env.GCLOUD_PROJECT}.firebasestorage.app`);
      return require('../src/kart').uploadPng(png, { ...o, bucket });
    };
    const kc = await (kartFn || require('../src/gorsel').baslikKarti)({ id: d.id, cat, title: d.baslik }, { baslik: d.baslik, now, upload });
    if (kc && kc.url) u.visual = { ...a.visual, url: kc.url };
  }
  const ids = [...new Set([d.id, ...((a.story_items || []).map((i) => i && i.id).filter(Boolean))])];
  for (const id of ids) {
    const r = db.doc(`articles/${id}`);
    if (id === d.id) await r.update(u);
    else await r.update({ ai_title: u.ai_title, ...(u['brief.text'] ? { 'brief.text': u['brief.text'] } : {}) }).catch(() => {});
  }
  return { eski: a.ai_title || '', yeni: u.ai_title, belge: ids.length, kart: Boolean(u.visual) };
}

/** Özet maddelerini birebir eşleşen eski metin üzerinden düzeltir; metin bu arada değiştiyse dokunmaz. */
async function noktaDuzelt(db, liste = []) {
  const say = { duzeltilen: 0, cikarilan: 0, atlanan: 0 };
  for (const id of [...new Set(liste.map((x) => x.id))]) {
    const ref = db.doc(`articles/${id}`);
    const points = (((await ref.get()).data() || {}).brief || {}).points;
    const isler = liste.filter((x) => x.id === id);
    if (!Array.isArray(points)) { say.atlanan += isler.length; continue; }
    const yeni = points.map((p) => { const d = isler.find((x) => x.eski === p); return d ? d.yeni : p; }).filter(Boolean);
    for (const x of isler) say[!points.includes(x.eski) ? 'atlanan' : x.yeni ? 'duzeltilen' : 'cikarilan'] += 1;
    if (JSON.stringify(yeni) !== JSON.stringify(points)) await ref.update({ 'brief.points': yeni });
  }
  return say;
}

if (require.main === module) {
  const ad = String(process.argv[2] || '').replace(/[^\w-]/g, '');
  initAdmin();
  const d = require(path.join(__dirname, 'duzelt', `${ad}.json`));
  (Array.isArray(d.haberler) ? topluDuzelt(getFirestore(), d.haberler) : Array.isArray(d.noktalar) ? noktaDuzelt(getFirestore(), d.noktalar) : duzelt(getFirestore(), d))
    .then((r) => { console.log('Haber düzeltildi:', JSON.stringify(r)); process.exit(0); })
    .catch((err) => { console.error(err.message); process.exit(1); });
}

module.exports = { topluDuzelt, duzelt, noktaDuzelt };
