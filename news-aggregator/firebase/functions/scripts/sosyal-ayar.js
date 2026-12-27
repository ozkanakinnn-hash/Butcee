'use strict';

/**
 * app_meta/social belgesinde izin verilen ayarları değiştirir (Firestore Console'a girmeden).
 *   node scripts/sosyal-ayar.js "make_daily_cap=7, akis_dry_run=false"
 * Yalnızca aşağıdaki anahtarlar yazılabilir; webhook adresi, kanal gibi alanlara dokunulmaz.
 */

const { getFirestore } = require('firebase-admin/firestore');
const { initAdmin } = require('./init-admin');

const ALLOWED = {
  x_resmi_gazete: 'boolean', x_piyasa_alarm: 'boolean', x_gundem_soz: 'boolean', x_yazili_kart: 'boolean', x_kart_foto_ara: 'boolean', flood_enabled: 'boolean', x_yorum_listesi: 'boolean', x_yorum_saat: 'number', x_otomatik_azalt: 'boolean', x_hizli_serit: 'boolean', x_gelisme: 'boolean', x_gelisme_gunluk: 'number', full_feed: 'boolean', bulletin_paper: 'boolean', share_links: 'boolean', x_olaganustu: 'boolean', make_daily_cap: 'number', make_gap_min: 'number', make_gap_peak_min: 'number', ai_gap_min: 'number', breaking_instant_sources: 'number', breaking_gap_min: 'number', gundem_min_sources: 'number',
  send_akis: 'boolean', akis_dry_run: 'boolean', akis_bulten_birlikte: 'boolean',
  send_breaking: 'boolean', send_gundem: 'boolean', send_bulletin: 'boolean', test_ping: 'boolean',
  rapor_enabled: 'boolean', rapor_simdi: 'boolean', kalite_rapor: 'boolean', kalite_simdi: 'boolean', kacan_alarm: 'boolean', nobet: 'boolean', ilk_bilgi: 'boolean', ilk_bildirim: 'boolean', hakem_dene: 'boolean', devam: 'boolean', devam_dene: 'boolean', x_flas_hakem: 'boolean', rapor_saat: 'number', patron_rapor_test: 'boolean', uyari_enabled: 'boolean',
  performans_enabled: 'boolean', panel_kur: 'boolean', buffer_kesif: 'boolean', performans_test: 'boolean', ogrenme: 'boolean', x_kart: 'boolean',
  kanal_kapat: 'boolean', kanal_ac: 'boolean',
  flood_enabled: 'boolean', flood_saat: 'number', flood_simdi: 'boolean', flood_onizle: 'boolean', app_link: 'boolean',
  x_toplam_gunluk: 'number', x_site_link: 'boolean', x_site_link_yanit: 'boolean', x_gece_bas: 'number', x_gece_bit: 'number', x_teyit: 'boolean', x_azalt_hafta: 'number', x_ozet_zorunlu: 'boolean',
  x_deprem: 'boolean', x_deprem_min: 'number', x_piyasa: 'boolean', x_haftalik: 'boolean', flood_otomatik: 'boolean', x_kart_hepsi: 'boolean', x_kaynak_yanit: 'boolean', saglik_alarm: 'boolean', karne: 'boolean',
  make_ops_sync: 'number', make_ops_limit: 'number', make_reset_day: 'number', make_ops_per_post: 'number',
};

// Yapay zekâ ayarları (app_meta/ai): groq_models=model1|model2 (sıra; atlama listesi sıfırlanır), yz_ana=groq|gemini
const AI_KEYS = { groq_models: 'models', yz_ana: 'primary' };

function parse(input) {
  const out = {};
  for (const part of String(input || '').split(',').map((s) => s.trim()).filter(Boolean)) {
    const [k, v] = part.split('=').map((s) => s.trim());
    if (k === 'groq_models') {
      const list = String(v || '').split('|').map((x) => x.trim()).filter((x) => /^[\w./:-]{2,80}$/.test(x));
      if (!list.length) throw new Error('groq_models: model1|model2 biçiminde olmalı');
      out.groq_models = list.slice(0, 5);
      continue;
    }
    if (k === 'notify_verify_min') {
      const n = Number(v);
      if (!Number.isFinite(n) || n < 50 || n > 95) throw new Error('notify_verify_min 50–95 olmalı');
      out.notify_verify_min = Math.round(n);
      continue;
    }
    if (k === 'brief_daily') {
      // Editör özeti günlük yapay zekâ çağrısı sınırı (app_meta/ai); saatlik paya bölünür
      const n = Number(v);
      if (!Number.isFinite(n) || n < 50 || n > 400) throw new Error('brief_daily 50–400 olmalı');
      out.brief_daily = Math.round(n);
      continue;
    }
    if (k === 'verify_min') {
      const n = Number(v);
      if (!Number.isFinite(n) || n < 50 || n > 95) throw new Error('verify_min 50–95 olmalı');
      out.verify_min = Math.round(n);
      continue;
    }
    if (k === 'onay_seviyesi') {
      // X haber onayı: kapali = son dakika/gündem anında gider, seviye2 = hassaslar onaya, tumu = hepsi onaya
      if (!['kapali', 'seviye2', 'tumu'].includes(v)) throw new Error('onay_seviyesi kapali, seviye2 ya da tumu olmalı');
      out.onay_seviyesi = v;
      continue;
    }
    // Hibrit editör (app_meta/ai.hibrit_editor): hibrit_mod=off|shadow|enforce, hibrit_openai=true|false,
    // hibrit_butce_usd=Haber Akışı aylık üst sınırı (0–2; ortak 10 USD'nin alt limiti), hibrit_gunluk=günlük çağrı sınırı. Ücretli çağrı için hepsi + OPENAI_API_KEY gerekir.
    if (k === 'hibrit_test_baslat') {
      if (v !== 'true') throw new Error('hibrit_test_baslat yalnız true olabilir');
      out.hibrit_test_baslat = true;
      continue;
    }
    // Yedek ajan: ücretsiz ajan yazamadığında OpenAI yazar (hibrit_yedek=true|false, hibrit_yedek_gunluk=0–50)
    if (k === 'hibrit_yedek') {
      if (!['true', 'false'].includes(v)) throw new Error('hibrit_yedek true/false olmalı');
      out.hibrit_yedek = v === 'true';
      continue;
    }
    // Denetçi ve FLAŞ hakemi ajanları (ayrı ayrı açılır; toplam yine aylık sınırın içinde)
    if (k === 'hibrit_denetci' || k === 'hibrit_hakem') {
      if (!['true', 'false'].includes(v)) throw new Error(`${k} true/false olmalı`);
      out[k] = v === 'true';
      continue;
    }
    if (k === 'hibrit_yedek_gunluk') {
      const n = Number(v);
      if (!Number.isFinite(n) || n < 0 || n > 50) throw new Error('hibrit_yedek_gunluk 0–50 olmalı');
      out.hibrit_yedek_gunluk = n;
      continue;
    }
    if (k === 'hibrit_mod') {
      if (!['off', 'shadow', 'enforce'].includes(v)) throw new Error('hibrit_mod off, shadow ya da enforce olmalı');
      out.hibrit_mod = v;
      continue;
    }
    if (k === 'hibrit_openai') {
      if (!['true', 'false'].includes(v)) throw new Error('hibrit_openai true/false olmalı');
      out.hibrit_openai = v === 'true';
      continue;
    }
    if (k === 'hibrit_butce_usd' || k === 'hibrit_gunluk') {
      const n = Number(v);
      const max = k === 'hibrit_butce_usd' ? 2 : 200;
      if (!Number.isFinite(n) || n < 0 || n > max) throw new Error(`${k} 0–${max} olmalı`);
      out[k] = n;
      continue;
    }
    // Yapay zekânın konu (sekme) ve "haber değil" kararı uygulansın mı (app_meta/ai.konu_duzelt; false → yalnız not edilir)
    if (k === 'konu_duzelt') {
      if (!['true', 'false'].includes(v)) throw new Error('konu_duzelt true/false olmalı');
      out.konu_duzelt = v === 'true';
      continue;
    }
    // İkinci modelin olgu denetimi uygulansın mı (app_meta/ai.olgu_denetim; false → hiç sorulmaz, ayar yok → yalnız not edilir)
    if (k === 'olgu_denetim') {
      if (!['true', 'false'].includes(v)) throw new Error('olgu_denetim true/false olmalı');
      out.olgu_denetim = v === 'true';
      continue;
    }
    if (k === 'yz_ana') {
      if (!['groq', 'gemini'].includes(v)) throw new Error('yz_ana groq ya da gemini olmalı');
      out.yz_ana = v;
      continue;
    }
    const type = ALLOWED[k];
    if (!type) throw new Error(`izin verilmeyen ayar: ${k}`);
    if (type === 'number') {
      const n = Number(v);
      if (!Number.isFinite(n) || n < 0 || n > 100000) throw new Error(`${k} sayı olmalı`);
      out[k] = n;
    } else {
      if (!['true', 'false'].includes(v)) throw new Error(`${k} true/false olmalı`);
      out[k] = v === 'true';
    }
  }
  if (!Object.keys(out).length) throw new Error('ayar verilmedi');
  if (out.hibrit_test_baslat && Object.keys(out).length !== 1) throw new Error('hibrit_test_baslat tek başına kullanılmalı');
  return out;
}

if (require.main === module) {
  (async () => {
    const changes = parse(process.argv[2]);
    initAdmin();
    // Kanal aç/kapat özel işlemdir (adres saklanır/geri taşınır), ayar olarak yazılmaz
    for (const k of ['kanal_kapat', 'kanal_ac']) {
      if (changes[k] === true) console.log((await require('../src/kanal').setChannel(getFirestore(), k === 'kanal_ac')).text);
      delete changes[k];
    }
    // Yapay zekâ ayarları app_meta/ai belgesine yazılır
    const ai = {};
    if (changes.groq_models) ai.groq_models = changes.groq_models;
    if (changes.yz_ana) ai.primary = changes.yz_ana;
    if (changes.brief_daily) ai.brief_daily = changes.brief_daily;
    delete changes.brief_daily;
    if ('konu_duzelt' in changes) ai.konu_duzelt = changes.konu_duzelt;
    delete changes.konu_duzelt;
    if ('olgu_denetim' in changes) ai.olgu_denetim = changes.olgu_denetim;
    delete changes.olgu_denetim;
    if (changes.verify_min) ai.verify_min = changes.verify_min;
    if (changes.notify_verify_min) ai.notify_verify_min = changes.notify_verify_min;
    const hib = {};
    if (changes.hibrit_test_baslat === true) Object.assign(hib, { mode: 'shadow', openai: true, butce_usd_ay: 0.30, shadow_until_ms: Date.now() + 72 * 3_600_000, openai_ayar: { gunluk_cagri: 10 } });
    if ('hibrit_yedek' in changes) { hib.yedek = changes.hibrit_yedek; if (changes.hibrit_yedek) hib.openai = true; }
    if ('hibrit_denetci' in changes) hib.denetci = changes.hibrit_denetci;
    if ('hibrit_hakem' in changes) hib.hakem = changes.hibrit_hakem;
    if ('hibrit_yedek_gunluk' in changes) hib.yedek_gunluk = changes.hibrit_yedek_gunluk;
    if ('hibrit_mod' in changes) hib.mode = changes.hibrit_mod;
    if ('hibrit_openai' in changes) hib.openai = changes.hibrit_openai;
    if ('hibrit_butce_usd' in changes) hib.butce_usd_ay = changes.hibrit_butce_usd;
    if ('hibrit_gunluk' in changes) hib.openai_ayar = { gunluk_cagri: changes.hibrit_gunluk };
    if (Object.keys(hib).length) ai.hibrit_editor = hib; // merge: true → diğer alanlar korunur
    for (const k of ['hibrit_mod', 'hibrit_openai', 'hibrit_butce_usd', 'hibrit_gunluk', 'hibrit_test_baslat', 'hibrit_yedek', 'hibrit_yedek_gunluk', 'hibrit_denetci', 'hibrit_hakem']) delete changes[k];
    delete changes.verify_min;
    delete changes.notify_verify_min;
    delete changes.groq_models;
    delete changes.yz_ana;
    if (Object.keys(ai).length) {
      const db = getFirestore();
      const aref = db.doc('app_meta/ai');
      const before = (await aref.get()).data() || {};
      await aref.set(ai, { merge: true });
      for (const [k, v] of Object.entries(ai)) console.log(`app_meta/ai.${k}: ${JSON.stringify(before[k])} → ${JSON.stringify(v)}`);
      if (ai.groq_models) {
        // Eski (yanlış adlı) modellerin atlama kaydı temizlenir
        await db.doc('notify_state/ai_usage').set({ groq: { blocks: {} } }, { merge: true });
        const u = (await db.doc('notify_state/ai_usage').get()).data() || {};
        if (u.groq && u.groq.blocks && Object.keys(u.groq.blocks).length) {
          const { FieldValue } = require('firebase-admin/firestore');
          await db.doc('notify_state/ai_usage').update({ 'groq.blocks': FieldValue.delete() });
        }
        console.log('Groq atlama listesi temizlendi');
      }
    }
    // Uygulama uzaktan anahtarları app_config/main belgesine yazılır (uygulama güncellemesi gerekmez)
    const app = {};
    for (const k of ['full_feed', 'bulletin_paper', 'share_links']) {
      if (k in changes) { app[k] = changes[k]; delete changes[k]; }
    }
    if (Object.keys(app).length) {
      const aref = getFirestore().doc('app_config/main');
      const before = (await aref.get()).data() || {};
      await aref.set(app, { merge: true });
      for (const [k, v] of Object.entries(app)) console.log(`app_config/main.${k}: ${JSON.stringify(before[k])} → ${JSON.stringify(v)}`);
    }
    if (!Object.keys(changes).length) return;
    const ref = getFirestore().doc('app_meta/social');
    const before = (await ref.get()).data() || {};
    await ref.set(changes, { merge: true });
    for (const [k, v] of Object.entries(changes)) console.log(`${k}: ${JSON.stringify(before[k])} → ${JSON.stringify(v)}`);
  })().catch((err) => { console.error(err.message); process.exit(1); });
}

module.exports = { parse, ALLOWED };
