'use strict';

/**
 * Yayındaki bir haberin başlığını/özetini elle düzeltir (editör düzeltmesi): scripts/duzelt/<dosya>.json
 * { id, baslik, ozet?, neden? }. Olaydaki bütün haber belgelerine yazar; görsel başlık kartıysa kart yeni başlıkla
 * yeniden çizilir. Bildirim GÖNDERMEZ, X'e paylaşmaz.
 *   node scripts/haber-duzelt.js solunum-2026-12-24
 */
const path = require('path');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { initAdmin } = require('./init-admin');

async function duzelt(db, d, { now = Date.now(), kartFn } = {}) {
  if (!d || !/^[\w-]{6,}$/.test(String(d.id || '')) || String(d.baslik || '').trim().length < 15) throw new Error('Geçersiz düzeltme dosyası');
  const ref = db.doc(`articles/${d.id}`);
  const snap = await ref.get();
  if (!snap.exists) throw new Error('Haber bulunamadı');
  const a = snap.data() || {};
  const u = { ai_title: d.baslik.trim(), elle_duzeltme_at: now };
  if (d.ozet) u['brief.text'] = d.ozet.trim();
  if (d.neden) u['brief.why'] = d.neden.trim();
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

if (require.main === module) {
  const ad = String(process.argv[2] || '').replace(/[^\w-]/g, '');
  initAdmin();
  const d = require(path.join(__dirname, 'duzelt', `${ad}.json`));
  duzelt(getFirestore(), d)
    .then((r) => { console.log('Haber düzeltildi:', JSON.stringify(r)); process.exit(0); })
    .catch((err) => { console.error(err.message); process.exit(1); });
}

module.exports = { duzelt };
