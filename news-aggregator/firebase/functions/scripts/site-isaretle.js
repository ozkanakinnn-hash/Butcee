'use strict';

/** Bir kerelik: uygulamada yayında (verified) olan haberleri sitede de listele (site_listed=true). */
const { getFirestore } = require('firebase-admin/firestore');
const { initAdmin } = require('./init-admin');

if (require.main === module) {
  (async () => {
    initAdmin();
    const db = getFirestore();
    const snap = await db.collection('articles').where('verified', '==', true).limit(3000).get();
    let n = 0;
    for (const d of snap.docs) {
      if (d.get('site_listed') === true) continue;
      await d.ref.update({ site_listed: true });
      n += 1;
    }
    console.log(`site_listed işaretlendi: ${n} / ${snap.size}`);
  })().catch((err) => { console.error(err.message); process.exit(1); });
}
