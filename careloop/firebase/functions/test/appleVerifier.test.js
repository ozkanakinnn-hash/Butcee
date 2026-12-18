const test = require("node:test");
const assert = require("node:assert");
const { mapAppleTransaction, AppleAppStoreVerifier } = require("../lib/careloopCore.js");

const base = { bundleId: "com.ozkanakin.careloop", productId: "com.ozkanakin.careloop.plus.monthly", originalTransactionId: "1000" };

test("aktif Apple aboneliği premium döner", () => {
  const r = mapAppleTransaction({ ...base, expiresDate: 2000 }, base.productId, 1000);
  assert.equal(r.isPremium, true);
  assert.equal(r.status, "active");
  assert.equal(r.originalTransactionId, "1000");
});

test("süresi dolmuş abonelik premium değildir", () => {
  const r = mapAppleTransaction({ ...base, expiresDate: 500 }, base.productId, 1000);
  assert.equal(r.isPremium, false);
  assert.equal(r.status, "expired");
});

test("iade edilmiş abonelik geçersizdir", () => {
  const r = mapAppleTransaction({ ...base, expiresDate: 2000, revocationDate: 900 }, base.productId, 1000);
  assert.equal(r.valid, false);
  assert.equal(r.isPremium, false);
});

test("yanlış paket ve bilinmeyen ürün reddedilir", () => {
  assert.throws(() => mapAppleTransaction({ ...base, bundleId: "x", expiresDate: 2000 }, "", 1000), /APPLE_BUNDLE_MISMATCH/);
  assert.throws(() => mapAppleTransaction({ ...base, productId: "x", expiresDate: 2000 }, "", 1000), /APPLE_UNKNOWN_PRODUCT/);
  assert.throws(() => mapAppleTransaction({ ...base, expiresDate: 2000 }, "com.ozkanakin.careloop.plus.yearly", 1000), /APPLE_PRODUCT_MISMATCH/);
});

test("boş işlem reddedilir", async () => {
  await assert.rejects(new AppleAppStoreVerifier().verify({ uid: "u", platform: "apple_app_store", productId: "", purchaseToken: "" }), /INVALID_APP_STORE_TRANSACTION/);
});
