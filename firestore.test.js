const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validCreatePayload(uid, overrides = {}) {
  const nowPast = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Alex Racer",
    photoUrl: "https://example.com/avatar.png",
    coins: 500,
    gems: 30,
    selectedCarId: "pulse",
    selectedTrackId: "COASTAL_HIGHWAY",
    bestScore: 0,
    totalDistanceMeters: 0,
    totalNearMisses: 0,
    totalCoinsCollected: 0,
    racesCompleted: 0,
    dailyStreakDay: 0,
    lastDailyClaimEpochDay: -1,
    lastFreeSpinEpochDay: -1,
    cars: {
      pulse: {
        unlocked: true,
        engineLevel: 0,
        nitroLevel: 0,
        handlingLevel: 0,
        tiresLevel: 0,
        paintId: "white",
        rimId: "silver_5",
        spoilerId: "stock",
      },
    },
    unlockedTracks: ["COASTAL_HIGHWAY"],
    claimedMilestones: [],
    purchaseHistory: [],
    createdAt: nowPast,
    updatedAt: nowPast,
    ...overrides,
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

test("Unauthenticated user: cannot read or write any user save", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validCreatePayload(ALICE_UID))
  );
});

test("Authenticated owner: valid create, read, and partial update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validCreatePayload(ALICE_UID))
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 1250,
      gems: 430,
      bestScore: 14800,
      racesCompleted: 3,
      purchaseHistory: [
        {
          productId: "gems_400",
          gemsAdded: 400,
          priceDisplay: "$5.00",
          purchasedAtMillis: Date.now(),
        },
      ],
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated user: cannot list users or read/write another user's save", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .set(validCreatePayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set(validCreatePayload(BOB_UID))
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      gems: 999999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).delete());
});

test("Security validation: rejects negative gems/coins, ghost fields, immutable createdAt change, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Negative gems rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validCreatePayload(ALICE_UID, { gems: -5 }))
  );

  // Ghost field rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validCreatePayload(ALICE_UID, { isAdmin: true }))
  );

  // Spoofed userId rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validCreatePayload(ALICE_UID, { userId: BOB_UID }))
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validCreatePayload(ALICE_UID, { updatedAt: new Date(Date.now() + 60000) }))
  );

  // Valid create, then reject immutable createdAt mutation on update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validCreatePayload(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
