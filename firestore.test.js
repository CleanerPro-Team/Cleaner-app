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

function buildValidProfilePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Nishant",
    email: "nishant@gmail.com",
    authProvider: "google",
    deviceLabel: "My Phone",
    avatarId: 0,
    storageGoalFreeGb: 10,
    themeMode: "LIGHT",
    greetingStyle: "ADAPTIVE",
    largeFileThresholdMb: 50,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function buildValidCleanupLogPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    deviceLabel: "My Phone",
    categorySummary: "Temp & Cache, Empty Folders",
    deletedCount: 24,
    reclaimedBytes: 15728640,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write profiles or cleanup logs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(buildValidProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("cleanupLogs").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleanupLogs")
      .doc("log_1")
      .set(buildValidCleanupLogPayload(ALICE_UID))
  );
});

test("Owner can create, read, and partially update their profile (Google & Phone OTP)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(buildValidProfilePayload(ALICE_UID))
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update preserving immutable userId & createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Nishant Singh",
      storageGoalFreeGb: 15,
      themeMode: "DARK",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Phone-authenticated profile payload (omits optional email, sets phoneNumber)
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const phoneProfile = buildValidProfilePayload(BOB_UID, {
    authProvider: "phone",
    phoneNumber: "+919876543210",
  });
  delete phoneProfile.email;
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).set(phoneProfile));
});

test("Profile rules block cross-user reads/writes, collection listing, ghost fields, and createdAt tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(buildValidProfilePayload(ALICE_UID))
  );

  // Collection list on /users is blocked
  await assertFails(aliceDb.collection("users").get());
  await assertFails(bobDb.collection("users").get());

  // Cross-user PII read & write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow/ghost field injection rejected
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .set(buildValidProfilePayload(BOB_UID, { isAdmin: true }))
  );

  // @DocumentId `id` key rejected
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .set(buildValidProfilePayload(BOB_UID, { id: BOB_UID }))
  );

  // Future timestamp rejected
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .set(buildValidProfilePayload(BOB_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Immutable createdAt change rejected on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Owner can write, list, update, and delete cleanupLogs; non-owners cannot", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Empty subcollection list must succeed for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cleanupLogs").get()
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleanupLogs")
      .doc("log_01")
      .set(buildValidCleanupLogPayload(ALICE_UID))
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleanupLogs")
      .orderBy("createdAt", "desc")
      .limit(20)
      .get()
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleanupLogs")
      .doc("log_01")
      .update({
        categorySummary: "Temp & Cache, Duplicates",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Bob cannot read, list, create, or delete Alice's cleanupLogs
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cleanupLogs").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cleanupLogs").doc("log_01").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleanupLogs")
      .doc("log_02")
      .set(buildValidCleanupLogPayload(BOB_UID))
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cleanupLogs").doc("log_01").delete()
  );

  // Oversized or negative payload rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleanupLogs")
      .doc("log_bad")
      .set(buildValidCleanupLogPayload(ALICE_UID, { reclaimedBytes: -5 }))
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleanupLogs")
      .doc("log_01")
      .delete()
  );
});
