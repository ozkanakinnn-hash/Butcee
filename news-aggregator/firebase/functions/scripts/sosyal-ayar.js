'use strict';

/**
 * app_meta/social belgesinde izin verilen ayarları değiştirir (Firestore Console'a girmeden).
 *   node scripts/sosyal-ayar.js "make_daily_cap=7, akis_dry_run=false"
 * Yalnızca aşağıdaki anahtarlar yazılabilir; webhook adresi, kanal gibi alanlara dokunulmaz.
 */

const { getFirestore } = require('firebase-admin/firestore');
const { initAdmin } = require('./init-admin');

const ALLOWED = {
  make_daily_cap: 'number', make_gap_min: 'number', make_gap_peak_min: 'number', ai_gap_min: 'number', breaking_instant_sources: 'number', breaking_gap_min: 'number', gundem_min_sources: 'number',
  send_akis: 'boolean', akis_dry_run: 'boolean', akis_bulten_birlikte: 'boolean',
  send_breaking: 'boolean', send_gundem: 'boolean', send_bulletin: 'boolean', test_ping: 'boolean',
  rapor_enabled: 'boolean', rapor_simdi: 'boolean', rapor_saat: 'number', patron_rapor_test: 'boolean', uyari_enabled: 'boolean',
  performans_enabled: 'boolean', panel_kur: 'boolean', buffer_kesif: 'boolean', performans_test: 'boolean', ogrenme: 'boolean', x_kart: 'boolean',
  kanal_kapat: 'boolean', kanal_ac: 'boolean',
  flood_enabled: 'boolean', flood_saat: 'number', flood_simdi: 'boolean', flood_onizle: 'boolean', app_link: 'boolean',
  make_ops_sync: 'number', make_ops_limit: 'number', make_reset_day: 'number', make_ops_per_post: 'number',
};

function parse(input) {
  const out = {};
  for (const part of String(input || '').split(',').map((s) => s.trim()).filter(Boolean)) {
    const [k, v] = part.split('=').map((s) => s.trim());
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
    if (!Object.keys(changes).length) return;
    const ref = getFirestore().doc('app_meta/social');
    const before = (await ref.get()).data() || {};
    await ref.set(changes, { merge: true });
    for (const [k, v] of Object.entries(changes)) console.log(`${k}: ${JSON.stringify(before[k])} → ${JSON.stringify(v)}`);
  })().catch((err) => { console.error(err.message); process.exit(1); });
}

module.exports = { parse, ALLOWED };
