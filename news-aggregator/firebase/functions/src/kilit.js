'use strict';

/**
 * Yayın kilidi (Aralık 2026): 5 dakikalık tur 9 dakikaya kadar sürebildiği için iki tur aynı anda çalışabilir ve aynı
 * haberi iki kez X'e gönderebilirdi. X'e gönderim yapan adımlar bu kilidi alan tek turda çalışır; kilit süreli
 * olduğundan tur çökse de kendiliğinden açılır. Kayıt: locks/{ad} = { owner, until, at } (yalnız sunucu yazar).
 */

const crypto = require('node:crypto');

const newOwner = () => crypto.randomBytes(6).toString('hex');

/** Kilidi almaya çalışır (Firestore transaction). Başkası tutuyor ve süresi dolmadıysa false. */
async function acquire(db, name, { owner, ttlMs = 9 * 60_000, now = Date.now() } = {}) {
  const ref = db.doc(`locks/${name}`);
  return db.runTransaction(async (tx) => {
    const d = (await tx.get(ref)).data() || {};
    if (d.owner && d.owner !== owner && Number(d.until || 0) > now) return false;
    tx.set(ref, { owner, until: now + ttlMs, at: now });
    return true;
  });
}

/** Kilidi bırakır (yalnız sahibi). */
async function release(db, name, { owner } = {}) {
  const ref = db.doc(`locks/${name}`);
  await db.runTransaction(async (tx) => {
    const d = (await tx.get(ref)).data() || {};
    if (d.owner === owner) tx.set(ref, { owner: '', until: 0, at: d.at || 0 });
  });
}

module.exports = { acquire, release, newOwner };
