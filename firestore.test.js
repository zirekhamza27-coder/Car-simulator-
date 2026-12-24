const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function sampleProfilePayload(userId, now) {
  return {
    userId,
    displayName: "Hamza Sürücü",
    cash: 25000,
    selectedCarId: "tofas_sahin",
    steeringModeName: "WHEEL",
    timeOfDayName: "NIGHT",
    weatherModeName: "CLEAR",
    soundEnabled: true,
    totalDriftScore: 1500,
    bestDriftSession: 900,
    totalBackfires: 12,
    lastDailyClaimDay: 20446,
    dailyStreak: 2,
    activeMapName: "YAVUZELI",
    graphicsQualityName: "ULTRA",
    createdAt: now,
    updatedAt: now,
  };
}

function sampleCarPayload(userId, carId, now) {
  return {
    userId,
    carId,
    owned: true,
    paintHex: 0xffe53935,
    paintFinishName: "METALLIC",
    carbonHood: false,
    exhaustTypeId: 2,
    flamePresetId: 0,
    backfireLevel: 3,
    neonHex: 0xffff6b1a,
    spoilerTypeId: 1,
    rimStyleId: 2,
    caliperHex: 0xffffc107,
    stanceDrop: 0.85,
    engineLevel: 2,
    turboLevel: 2,
    brakeLevel: 1,
    handlingLevel: 2,
    nosLevel: 1,
    createdAt: now,
    updatedAt: now,
  };
}

function sampleRecordPayload(userId, levelId, now) {
  return {
    userId,
    levelId,
    bestStars: 3,
    bestTimeSec: 24.5,
    completed: true,
    createdAt: now,
    updatedAt: now,
  };
}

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

test("Unauthenticated user cannot read or write any user data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .set(sampleProfilePayload(ALICE_UID, past))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("cars").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("records").get()
  );
});

test("Owner can create, read, update profile and rejects ghost/immutable/future fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(sampleProfilePayload(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Valid partial update preserving userId & createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cash: 32500,
      activeMapName: "GAZIANTEP",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt change
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cash: 50000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject invalid enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      activeMapName: "ISTANBUL",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject negative cash
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cash: -100,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user access is strictly denied across profile, cars, and records", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(sampleProfilePayload(BOB_UID, created));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("cars")
      .doc("tofas_sahin")
      .set(sampleCarPayload(BOB_UID, "tofas_sahin", created));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("records")
      .doc("1")
      .set(sampleRecordPayload(BOB_UID, 1, created));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      cash: 99999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("cars").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("cars")
      .doc("tofas_sahin")
      .set(sampleCarPayload(BOB_UID, "tofas_sahin", created))
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("records").get()
  );
});

test("Owner can list empty subcollections and manage cars and level records", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Empty subcollections list cleanly without PERMISSION_DENIED
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cars").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("records").get()
  );

  // Create car & update partial tuning
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cars")
      .doc("tofas_sahin")
      .set(sampleCarPayload(ALICE_UID, "tofas_sahin", created))
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cars")
      .doc("tofas_sahin")
      .update({
        backfireLevel: 5,
        stanceDrop: 1.0,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject out-of-range tuning level
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cars")
      .doc("tofas_sahin")
      .update({
        backfireLevel: 99,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Create record & reject invalid star rating
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("records")
      .doc("1")
      .set(sampleRecordPayload(ALICE_UID, 1, created))
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("records")
      .doc("2")
      .set({ ...sampleRecordPayload(ALICE_UID, 2, created), bestStars: 5 })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cars")
      .doc("bad.id.with.dots")
      .set(sampleCarPayload(ALICE_UID, "bad.id.with.dots", created))
  );
});
