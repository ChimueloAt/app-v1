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
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user cannot read or write users, neighborhoods, or sos_alerts", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("neighborhoods").doc("VECINO-101").get());
  await assertFails(unauthDb.collection("sos_alerts").get());
  await assertFails(
    unauthDb.collection("sos_alerts").doc("alert_1").set({
      senderUid: ALICE_UID,
      neighborhoodId: "VECINO-101",
      memberUids: [ALICE_UID],
      status: "ACTIVE",
      locationLabel: "Av. Central 100",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Users collection enforces owner-only read, create, and immutable createdAt/userId on update without PII", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      neighborhoodId: "VECINO-101",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      neighborhoodId: "VECINO-202",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "ShouldBeRejected",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      neighborhoodId: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Neighborhood circle: create, join, filtered list succeed; unfiltered list and hijacking fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("neighborhoods").doc("VECINO-101").set({
      ownerUid: ALICE_UID,
      name: "Zona Norte",
      memberUids: [ALICE_UID],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    bobDb.collection("neighborhoods").doc("VECINO-101").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    charlieDb.collection("neighborhoods").doc("VECINO-101").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    bobDb.collection("neighborhoods").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("neighborhoods").get());
});

test("SOS alerts: anonymous neighborhood signal succeeds, neighbor receives via filtered query, outsider denied, terminal lock enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("neighborhoods").doc("VECINO-101").set({
      ownerUid: ALICE_UID,
      name: "Zona Norte",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: past,
      updatedAt: past,
    });
  });

  await assertSucceeds(
    aliceDb.collection("sos_alerts").doc("alert_1").set({
      senderUid: ALICE_UID,
      neighborhoodId: "VECINO-101",
      memberUids: [ALICE_UID, BOB_UID],
      status: "ACTIVE",
      latitude: -33.4489,
      longitude: -70.6693,
      accuracyMeters: 12.5,
      locationLabel: "Av. Roble 42",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    aliceDb.collection("sos_alerts").doc("alert_2").set({
      id: "alert_2",
      senderUid: ALICE_UID,
      neighborhoodId: "VECINO-101",
      memberUids: [ALICE_UID, BOB_UID],
      status: "ACTIVE",
      locationLabel: "Av. Roble 42",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    bobDb.collection("sos_alerts").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("sos_alerts").get());

  await assertFails(charlieDb.collection("sos_alerts").doc("alert_1").get());
  await assertFails(
    charlieDb.collection("sos_alerts").doc("alert_3").set({
      senderUid: CHARLIE_UID,
      neighborhoodId: "VECINO-101",
      memberUids: [CHARLIE_UID],
      status: "ACTIVE",
      locationLabel: "Av. Roble 42",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    bobDb.collection("sos_alerts").doc("alert_1").update({
      status: "RESOLVED",
      resolvedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("sos_alerts").doc("alert_1").update({
      status: "RESOLVED",
      resolvedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("sos_alerts").doc("alert_1").update({
      status: "RESOLVED",
      resolvedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
