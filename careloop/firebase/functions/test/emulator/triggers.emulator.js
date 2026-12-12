// Firestore + Functions emülatöründe tetikleri GERÇEKTEN çalıştıran entegrasyon testi.
// Çalıştırma (repo kökünden):
//   firebase emulators:exec --only firestore,functions --project demo-careloop \
//     "node --test functions/test/emulator/triggers.emulator.js"
// Normal `node --test test/*.test.js` bunu çalıştırmaz (emülatör gerekir).
const test = require("node:test");
const assert = require("node:assert");
const path = require("node:path");
const req = require("node:module").createRequire(path.join(__dirname, "..", "..", "package.json"));
const { initializeApp } = req("firebase-admin/app");
const { getFirestore } = req("firebase-admin/firestore");

const DB = "(default)";
assert.ok(process.env.FIRESTORE_EMULATOR_HOST, "Emülatör gerekli");
initializeApp({ projectId: process.env.GCLOUD_PROJECT || "demo-careloop" });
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

const P = "pat_emul";
const pat = db.collection("patientProfiles").doc(P);

test("setup", async () => {
  await db.collection("users").doc("owner1").set({ displayName: "Sahip" });
  await db.collection("users").doc("cg1").set({ displayName: "Bakıcı" });
  await pat.set({ ownerUid: "owner1", caregiverUids: ["cg1"], authorizedUids: ["owner1", "cg1"] });
  await db.collection("caregiverLinks").doc("link1").set({
    patientId: P, caregiverUid: "cg1", ownerUid: "owner1", status: "active",
    canViewMeds: true, canViewVitals: false, canViewAppointments: true,
  });
});

test("ölçüm ve randevu tetikleri aktivite kaydı yazar; izin viewerUids'i belirler", async () => {
  await pat.collection("vitalMeasurements").doc("v1").set({ actorUid: "cg1", type: "pulse", authorizedUids: ["owner1", "cg1"] });
  await pat.collection("appointments").doc("a1").set({ actorUid: "owner1", authorizedUids: ["owner1", "cg1"] });
  const vital = await waitFor(async () => (await pat.collection("activityLog").where("action", "==", "vital_added").get()).docs[0]);
  assert.ok(vital, "vital aktivitesi yazılmadı");
  assert.deepStrictEqual(vital.get("viewerUids"), ["owner1"], "ölçüm izni olmayan bakıcı göremez");
  assert.strictEqual(vital.get("actorName"), "Bakıcı");
  const appt = await waitFor(async () => (await pat.collection("activityLog").where("action", "==", "appointment_added").get()).docs[0]);
  assert.ok(appt, "randevu aktivitesi yazılmadı");
  assert.deepStrictEqual([...appt.get("viewerUids")].sort(), ["cg1", "owner1"]);
});

test("stok yenileme geçmişi aktivite kaydı üretir, bekleyen kayıt üretmez", async () => {
  await pat.collection("stockHistory").doc("s_pending").set({ actorUid: "owner1", reason: "refill", delta: 10, pending: true });
  await pat.collection("stockHistory").doc("s1").set({ actorUid: "owner1", reason: "refill", delta: 30, medicationName: "İlaç A" });
  const s = await waitFor(async () => (await pat.collection("activityLog").where("refId", "==", "s1").get()).docs[0]);
  assert.ok(s, "stok aktivitesi yazılmadı");
  assert.strictEqual(s.get("detail"), "+30");
  const pending = (await pat.collection("activityLog").where("refId", "==", "s_pending").get()).size;
  assert.strictEqual(pending, 0);
});

test("bakıcı bağlantısı iptal edilince erişim ve aktivite görünürlüğü kaldırılır", async () => {
  await db.collection("caregiverLinks").doc("link1").update({ status: "revoked" });
  const done = await waitFor(async () => {
    const p = await pat.get();
    return !(p.get("caregiverUids") || []).includes("cg1") ? p : null;
  });
  assert.ok(done, "caregiverUids temizlenmedi");
  assert.ok(!(done.get("authorizedUids") || []).includes("cg1"));
  const cleaned = await waitFor(async () => {
    const left = (await pat.collection("activityLog").where("viewerUids", "array-contains", "cg1").get()).size;
    const subLeft = (await pat.collection("appointments").where("authorizedUids", "array-contains", "cg1").get()).size;
    return left === 0 && subLeft === 0;
  });
  assert.ok(cleaned, "aktivite viewerUids / alt koleksiyon authorizedUids temizlenmedi");
});
