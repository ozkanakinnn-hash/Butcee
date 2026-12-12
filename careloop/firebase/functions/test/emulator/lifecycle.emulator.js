// Stok uzlaştırma, doz ile uyarı kapatma, bildirim (alıcısız yol) ve hesap silme tetiklerini
// Firestore + Functions + Auth emülatöründe gerçekten çalıştırır.
//   firebase emulators:exec --only firestore,functions,auth --project demo-careloop \
//     "node --test --test-concurrency=1 functions/test/emulator/*.emulator.js"
// Not: Gerçek FCM gönderimi emülatörde yoktur; yalnız token bulunmayan yol doğrulanır.
const test = require("node:test");
const assert = require("node:assert");
const path = require("node:path");
const req = require("node:module").createRequire(path.join(__dirname, "..", "..", "package.json"));
const { initializeApp, getApps } = req("firebase-admin/app");
const { getFirestore } = req("firebase-admin/firestore");
const { getAuth } = req("firebase-admin/auth");

const DB = "(default)";
assert.ok(process.env.FIRESTORE_EMULATOR_HOST, "Emülatör gerekli");
process.env.FIREBASE_AUTH_EMULATOR_HOST ||= "127.0.0.1:9099";
if (!getApps().length) initializeApp({ projectId: process.env.GCLOUD_PROJECT || "demo-careloop" });
const db = getFirestore(DB);

async function waitFor(fn, ms = 20000) {
  const end = Date.now() + ms;
  for (;;) {
    const v = await fn();
    if (v) return v;
    if (Date.now() > end) return null;
    await new Promise((r) => setTimeout(r, 300));
  }
}

test("stok uzlaştırma: sınır dışı stok işlem içinde [0, 10000] aralığına çekilir", async () => {
  const pat = db.collection("patientProfiles").doc("pat_stock");
  await pat.set({ ownerUid: "o_stock" });
  await pat.collection("medications").doc("m_high").set({ name: "A", stockQuantity: 20000 });
  await pat.collection("medications").doc("m_neg").set({ name: "B", stockQuantity: -5 });
  const high = await waitFor(async () => {
    const d = await pat.collection("medications").doc("m_high").get();
    return d.get("stockQuantity") === 10000 ? d : null;
  });
  assert.ok(high, "yüksek stok kırpılmadı");
  const neg = await waitFor(async () => {
    const d = await pat.collection("medications").doc("m_neg").get();
    return d.get("stockQuantity") === 0 ? d : null;
  });
  assert.ok(neg, "negatif stok düzeltilmedi");
  await pat.collection("medications").doc("m_ok").set({ name: "C", stockQuantity: 12 });
  await new Promise((r) => setTimeout(r, 3000));
  const ok = await pat.collection("medications").doc("m_ok").get();
  assert.strictEqual(ok.get("stockQuantity"), 12);
  assert.strictEqual(ok.get("updatedAt"), undefined, "geçerli belgeye gereksiz yazım yapıldı");
});

test("bakıcı uyarısı: alıcısı olmayan uyarı 'no_recipients' olarak işaretlenir; doz alınınca uyarı kapanır", async () => {
  const pat = db.collection("patientProfiles").doc("pat_alert");
  await pat.set({ ownerUid: "o_alert" });
  const alertRef = pat.collection("caregiverAlerts").doc("esc_log9");
  await alertRef.set({ acknowledged: false, type: "overdue_dose", medicationName: "A" });
  const delivered = await waitFor(async () => {
    const d = await alertRef.get();
    return d.get("deliveryStatus") ? d : null;
  });
  assert.ok(delivered, "bildirim tetiği çalışmadı");
  assert.strictEqual(delivered.get("deliveryStatus"), "no_recipients");

  await pat.collection("doseLogs").doc("log9").set({ status: "taken", actorUid: "o_alert" });
  const acked = await waitFor(async () => {
    const d = await alertRef.get();
    return d.get("acknowledged") === true ? d : null;
  });
  assert.ok(acked, "doz alınınca uyarı kapanmadı");
  assert.strictEqual(acked.get("acknowledgedByUid"), "o_alert");
});

test("hesap silme: sahip olunan profil silinir, bakıcı izleri temizlenir ve anonimleşir, Auth kullanıcısı silinir", async () => {
  const uid = "del_user";
  await getAuth().createUser({ uid, email: "del@example.com" });
  await db.collection("users").doc(uid).set({ displayName: "Silinecek" });
  const own = db.collection("patientProfiles").doc("pat_del_own");
  await own.set({ ownerUid: uid });
  await own.collection("medications").doc("m1").set({ name: "X", stockQuantity: 3 });
  const other = db.collection("patientProfiles").doc("pat_del_other");
  await other.set({ ownerUid: "o_other", caregiverUids: [uid], authorizedUids: ["o_other", uid] });
  await db.collection("caregiverLinks").doc("l_del").set({ patientId: "pat_del_other", caregiverUid: uid, status: "active" });
  await other.collection("activityLog").doc("act1").set({ actorUid: uid, actorName: "Silinecek", viewerUids: ["o_other", uid] });

  await db.collection("deletionRequests").doc(uid).set({ status: "pending", requestedAt: new Date() });
  const done = await waitFor(async () => {
    const r = await db.collection("deletionRequests").doc(uid).get();
    return r.get("status") === "completed" || r.get("status") === "failed" ? r : null;
  }, 40000);
  assert.ok(done, "silme isteği sonuçlanmadı");
  assert.strictEqual(done.get("status"), "completed", JSON.stringify(done.data()));

  assert.strictEqual((await own.get()).exists, false, "sahip olunan profil silinmedi");
  assert.strictEqual((await own.collection("medications").get()).size, 0);
  assert.strictEqual((await db.collection("users").doc(uid).get()).exists, false);
  const o = await other.get();
  assert.ok(!(o.get("caregiverUids") || []).includes(uid));
  assert.ok(!(o.get("authorizedUids") || []).includes(uid));
  assert.strictEqual((await db.collection("caregiverLinks").doc("l_del").get()).exists, false);
  const act = await other.collection("activityLog").doc("act1").get();
  assert.strictEqual(act.get("actorUid"), "deleted_user");
  assert.strictEqual(act.get("actorName"), "");
  assert.ok(!(act.get("viewerUids") || []).includes(uid));
  await assert.rejects(getAuth().getUser(uid), "Auth kullanıcısı silinmedi");
});
