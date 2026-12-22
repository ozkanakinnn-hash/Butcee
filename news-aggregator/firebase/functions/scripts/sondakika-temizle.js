'use strict';

/** Son Dakika sekmesi temizliğini bir kez çalıştırır (eski/sıradan son-dakika haberleri → Gündem). */
const { getFirestore } = require('firebase-admin/firestore');
const { initAdmin } = require('./init-admin');

if (require.main === module) {
  initAdmin();
  require('../src/sondakika-temizle').runSonDakikaTemizle(getFirestore(), { limit: 400 })
    .then((r) => console.log('Son dakika temizliği:', JSON.stringify(r)))
    .catch((err) => { console.error(err.message); process.exit(1); });
}
