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

function validProfilePayload(uid, email = "alice@gmail.com", mobile = "+919876543210") {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    email,
    mobileNumber: mobile,
    displayName: "Alice",
    themeId: "cyber_navy",
    autoScanOnPaste: true,
    syncedToAdmin: true,
    createdAt: now,
    updatedAt: now,
  };
}

function validScanPayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    snippet: "SBI KYC account blocked click http://fake.xyz",
    fullInput: "Dear SBI customer update KYC via http://fake.xyz",
    category: "TEXT",
    riskScore: 90,
    verdict: "HIGH_RISK",
    summary: "Phishing KYC alert",
    redFlags: ["Suspicious .xyz domain", "Urgency language"],
    sourceInsight: "Suspicious domain pattern",
    aiAdviceHindi: "इस लिंक पर क्लिक न करें।",
    safeReplyHindi: "मैं बैंक ऐप से स्वयं जांच कर लूँगा।",
    engine: "GEMINI_AI",
    timestampMillis: Date.now() - 1000,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write any user profile or scan record", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("scans").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_1").set(validScanPayload(ALICE_UID))
  );
});

test("Authenticated owner can create, update allowed fields, and isolate their own profile and scans", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  // Create profile
  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));

  // Partial update on themeId
  await assertSucceeds(
    profileRef.update({
      themeId: "emerald_matrix",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject future timestamp (> request.time)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_future").set({
      ...validScanPayload(ALICE_UID),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Create and list own scan records
  const scanRef = profileRef.collection("scans").doc("scan_1");
  await assertSucceeds(scanRef.set(validScanPayload(ALICE_UID)));
  await assertSucceeds(profileRef.collection("scans").orderBy("timestampMillis", "desc").get());
  await assertSucceeds(scanRef.delete());
});

test("Cross-user isolation: Bob cannot read, write, list, or delete Alice data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID));
    await db.collection("users").doc(ALICE_UID).collection("scans").doc("alice_scan_1").set(validScanPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scans").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scans").doc("alice_scan_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scans").doc("alice_scan_1").delete());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scans").doc("bob_inject").set(validScanPayload(BOB_UID)));
});

test("Reject invalid category, out-of-range riskScore, or redundant id field in scan payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const scansCol = aliceDb.collection("users").doc(ALICE_UID).collection("scans");

  await assertFails(
    scansCol.doc("bad_score").set({
      ...validScanPayload(ALICE_UID),
      riskScore: 150,
    })
  );
  await assertFails(
    scansCol.doc("bad_category").set({
      ...validScanPayload(ALICE_UID),
      category: "UNKNOWN",
    })
  );
  await assertFails(
    scansCol.doc("extra_id").set({
      ...validScanPayload(ALICE_UID),
      id: "extra_id",
    })
  );
});
