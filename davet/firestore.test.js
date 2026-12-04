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
        description: "Kapora ve sözleşme kontrolü",
        category: "Mekân",
        priority: "HIGH",
        status: "IN_PROGRESS",
        completed: false,
        dueDateLabel: "1 Haziran 2026",
        dueDateMillis: 1780272000000,
        estimatedCostTl: 45000,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Task partial update succeeds and rejects invalid priority
  await assertSucceeds(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("tasks").doc("task_1")
      .update({
        status: "COMPLETED",
        completed: true,
        updatedAt: pastDate(500),
      })
  );
  await assertFails(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("tasks").doc("task_1")
      .update({
        priority: "URGENT",
        updatedAt: pastDate(500),
      })
  );

  // Budgets subcollection: owner create & update succeed; invalid threshold & cross-user fail
  await assertSucceeds(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("budgets").doc("summary")
      .set({
        userId: ALICE_UID,
        eventId: "evt_1",
        totalBudgetTl: 350000,
        warningThresholdPercent: 85,
        notes: "Kır düğünü hedef bütçesi",
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("budgets").doc("summary")
      .update({
        totalBudgetTl: 380000,
        warningThresholdPercent: 90,
        updatedAt: pastDate(500),
      })
  );
  await assertFails(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("budgets").doc("summary")
      .update({
        warningThresholdPercent: 120,
        updatedAt: pastDate(500),
      })
  );
  await assertFails(
    bobDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("budgets").doc("summary")
      .get()
  );

  // Expenses subcollection: owner create, update, list succeed; invalid category, ghost field, cross-user fail
  await assertSucceeds(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("expenses").doc("exp_1")
      .set({
        userId: ALICE_UID,
        eventId: "evt_1",
        title: "Mekân Kiralama",
        category: "MEKAN",
        plannedAmountTl: 180000,
        actualAmountTl: 175000,
        paidAmountTl: 50000,
        paymentStatus: "PENDING",
        vendorName: "Saklı Bahçe",
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("expenses").doc("exp_1")
      .update({
        paidAmountTl: 175000,
        paymentStatus: "PAID",
        updatedAt: pastDate(500),
      })
  );
  await assertFails(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("expenses").doc("exp_bad")
      .set({
        userId: ALICE_UID,
        eventId: "evt_1",
        title: "Geçersiz Kalem",
        category: "INVALID_CAT",
        plannedAmountTl: 1000,
        actualAmountTl: 1000,
        paidAmountTl: 0,
        paymentStatus: "PENDING",
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertFails(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("expenses").doc("exp_1")
      .update({
        stripePaymentId: "pi_123",
        updatedAt: pastDate(500),
      })
  );
  await assertFails(
    bobDb
      .collection("users").doc(ALICE_UID)
      .collection("events").doc("evt_1")
      .collection("expenses").get()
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
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("events").doc("evt_1").collection("budgets").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("events").doc("evt_1").collection("expenses").get()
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

test("Owner can manage AI personalization profile; cross-user, ghost fields, and invalid enums fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  const prefRef = aliceDb
    .collection("users").doc(ALICE_UID)
    .collection("preferences").doc("aiProfile");

  // Owner create succeeds
  await assertSucceeds(
    prefRef.set({
      userId: ALICE_UID,
      enabled: true,
      preferredStyleTone: "Romantik & Editoryal",
      preferredBudgetTier: "Dengeli",
      guestCommunicationTone: "Samimi ve zarif",
      customPreferenceNote: "Açık hava ve doğal çiçek konsepti tercih edilsin.",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner read & partial update succeed
  await assertSucceeds(prefRef.get());
  await assertSucceeds(
    prefRef.update({
      preferredBudgetTier: "Premium",
      enabled: false,
      updatedAt: pastDate(500),
    })
  );

  // Invalid budget tier enum rejected
  await assertFails(
    prefRef.update({
      preferredBudgetTier: "UltraLuxury",
      updatedAt: pastDate(500),
    })
  );

  // Overlength custom note (>300 chars) rejected
  await assertFails(
    prefRef.update({
      customPreferenceNote: "a".repeat(305),
      updatedAt: pastDate(500),
    })
  );

  // Ghost field rejected
  await assertFails(
    prefRef.update({
      secretFlag: true,
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read & write rejected
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("preferences").doc("aiProfile").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("preferences").doc("aiProfile").set({
      userId: ALICE_UID,
      enabled: true,
      preferredStyleTone: "Modern",
      preferredBudgetTier: "Dengeli",
      guestCommunicationTone: "Samimi",
      customPreferenceNote: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner delete succeeds
  await assertSucceeds(prefRef.delete());
});
