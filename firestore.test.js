const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function pastDate(offsetMs = 1000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("events").get());
  await assertFails(unauthDb.collection("packages").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      selectedPlan: "starter",
      kvkkAiConsent: false,
      dataRetentionDays: 365,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Owner can create and update user profile; ghost fields and cross-user access fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Elif Yilmaz",
      email: "elif@example.com",
      selectedPlan: "starter",
      kvkkAiConsent: false,
      dataRetentionDays: 365,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      kvkkAiConsent: true,
      selectedPlan: "premium",
      updatedAt: pastDate(1000),
    })
  );

  // Immutable createdAt change rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Bob cannot read or modify Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(500),
    })
  );
});

test("Owner can create, update, and list events with subcollections; cross-user and orphan writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  // Orphan guest write before parent event exists must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("events")
      .doc("evt_1")
      .collection("guests")
      .doc("guest_1")
      .set({
        userId: ALICE_UID,
        eventId: "evt_1",
        fullName: "Ayse Demir",
        rsvpStatus: "ATTENDING",
        partySize: 2,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Create event (NO `id` field, optional nulls omitted)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("events").doc("evt_1").set({
      userId: ALICE_UID,
      title: "Zeynep & Ahmet Dugunu",
      eventType: "Düğün",
      hostNames: "Zeynep & Ahmet",
      eventDate: "15 Haziran 2026",
      eventDateMillis: 1781529600000,
      startTime: "19:00",
      venueName: "Sakli Bahce Davet Alani",
      address: "Besiktas, Istanbul",
      templateCategory: "Çiçekli",
      accentColorHex: "#C4964C",
      shareToken: "dvt_zeynep_ahmet_9911",
      albumOpen: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Including `id` field fails (parity with @DocumentId)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("events").doc("evt_2").set({
      id: "evt_2",
      userId: ALICE_UID,
      title: "Bad Event",
      eventType: "Nişan",
      hostNames: "A & B",
      eventDate: "10 Ekim 2026",
      eventDateMillis: 1791628800000,
      startTime: "18:00",
      venueName: "Salon",
      templateCategory: "Klasik",
      accentColorHex: "#C4964C",
      shareToken: "token_12345678",
      albumOpen: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update on event succeeds (shareToken & createdAt preserved)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("events").doc("evt_1").update({
      templateCategory: "Gold ve Lüks",
      fontStyleKey: "romantic",
      textPlacement: "bottom",
      eventProgram: "19:00 Kokteyl • 20:00 Nikâh",
      albumOpen: false,
      updatedAt: pastDate(1000),
    })
  );

  // Mutating immutable shareToken fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("events").doc("evt_1").update({
      shareToken: "new_hacked_token_999",
      updatedAt: pastDate(500),
    })
  );

  // Subcollections: guest, task, memory, voiceNote
  await assertSucceeds(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("guests").doc("guest_1")
      .set({
        userId: ALICE_UID,
        eventId: "evt_1",
        fullName: "Ayse Demir",
        rsvpStatus: "ATTENDING",
        partySize: 2,
        groupTag: "Gelin Tarafı",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("tasks").doc("task_1")
      .set({
        userId: ALICE_UID,
        eventId: "evt_1",
        title: "Salon rezervasyonu",
        category: "Mekân",
        completed: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("memories").doc("mem_1")
      .set({
        userId: ALICE_UID,
        eventId: "evt_1",
        guestName: "Kerem",
        mediaType: "PHOTO",
        localFileUri: "file:///data/user/0/app/files/photo1.jpg",
        fileName: "photo1.jpg",
        fileSizeBytes: 245000,
        aiCategory: "Dans",
        blurryFlag: false,
        bestShotFlag: true,
        organizerApproved: true,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("memories").doc("mem_1")
      .update({
        organizerApproved: false,
        updatedAt: pastDate(500),
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("voiceNotes").doc("voice_1")
      .set({
        userId: ALICE_UID,
        eventId: "evt_1",
        guestName: "Selin",
        localAudioPath: "/data/user/0/app/files/voice1.m4a",
        durationSeconds: 18,
        createdAt: now,
        updatedAt: now,
      })
  );

  // List queries succeed for owner
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("events").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("events").doc("evt_1").collection("guests").get()
  );

  // Cross-user read & write fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("events").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("events").doc("evt_1").collection("memories").get()
  );

  // Packages read allowed for signed-in users, write denied
  await assertSucceeds(aliceDb.collection("packages").get());
  await assertFails(
    aliceDb.collection("packages").doc("starter").set({
      code: "starter",
      name: "Baslangic",
      priceLabel: "0 TL",
      features: ["QR"],
      sortOrder: 1,
    })
  );
});
