const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "vendor_alice_cm";
const BOB_UID = "vendor_bob_cm";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validPackagePayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    trackingCode: "CM-DLA-4821",
    itemTitle: "2x Ankara Fabrics",
    carrier: "Général Express",
    status: "PREPARING",
    paymentMethod: "MTN MoMo Paid",
    codAmountXaf: 25000,
    originCity: "Douala",
    originQuarter: "Mboppi",
    originLandmark: "Face Pharmacie Mboppi",
    originLat: 4.0511,
    originLng: 9.7679,
    destinationCity: "Yaoundé",
    destinationQuarter: "Mokolo",
    destinationLandmark: "Carrefour Mokolo",
    destinationLat: 3.848,
    destinationLng: 11.5021,
    currentLocation: "Douala · Mboppi",
    currentLat: 4.0511,
    currentLng: 9.7679,
    routeProgress: 0.08,
    senderName: "Amina Ngo",
    senderPhone: "+237 677 112 233",
    senderBusiness: "Amina Mode Douala",
    receiverName: "Jean-Paul Mbarga",
    receiverPhone: "+237 699 445 566",
    notes: "Call receiver 15 mins before arrival",
    sentAt: past,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validEventPayload(uid, packageId, overrides = {}) {
  return {
    userId: uid,
    packageId,
    status: "PREPARING",
    location: "Douala · Mboppi",
    description: "Shipment registered by Amina Ngo via Général Express",
    lat: 4.0511,
    lng: 9.7679,
    createdAt: new Date(Date.now() - 3000),
    ...overrides,
  };
}

function validAlertPayload(uid, packageId, overrides = {}) {
  return {
    userId: uid,
    packageId,
    trackingCode: "CM-DLA-4821",
    title: "Shipment Dispatched · CM-DLA-4821",
    message: "2x Ankara Fabrics sent from Douala · Mboppi to Yaoundé.",
    status: "PREPARING",
    unread: true,
    createdAt: new Date(Date.now() - 3000),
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

test("Unauthenticated user: denied read and write on packages, events, and alerts", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/packages`).get());
  await assertFails(
    unauthDb
      .doc(`users/${ALICE_UID}/packages/pkg_1`)
      .set(validPackagePayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/alerts`).get());
});

test("Owner: atomic Kotlin create batch (package + event + alert) succeeds and list queries work", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const pkgRef = aliceDb.doc(`users/${ALICE_UID}/packages/pkg_1`);
  const eventRef = aliceDb.doc(`users/${ALICE_UID}/packages/pkg_1/events/evt_1`);
  const alertRef = aliceDb.doc(`users/${ALICE_UID}/alerts/alt_1`);

  const batch = aliceDb.batch();
  batch.set(pkgRef, validPackagePayload(ALICE_UID));
  batch.set(eventRef, validEventPayload(ALICE_UID, "pkg_1"));
  batch.set(alertRef, validAlertPayload(ALICE_UID, "pkg_1"));
  await assertSucceeds(batch.commit());

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/packages`).get());
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/packages/pkg_1/events`).get()
  );
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/alerts`).get());
});

test("Owner: status update succeeds until DELIVERED, then terminal state locks further updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const pkgRef = aliceDb.doc(`users/${ALICE_UID}/packages/pkg_1`);
  await assertSucceeds(pkgRef.set(validPackagePayload(ALICE_UID)));

  // Valid partial status update (IN_TRANSIT at Edéa)
  await assertSucceeds(
    pkgRef.update({
      status: "IN_TRANSIT",
      currentLocation: "Edéa · Highway N3",
      currentLat: 3.8,
      currentLng: 10.1333,
      routeProgress: 0.55,
      notes: "Passed Edéa toll gate",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable field mutation must fail
  await assertFails(
    pkgRef.update({
      trackingCode: "CM-FAKE-9999",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow/ghost field injection must fail
  await assertFails(
    pkgRef.update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid partial editDetails update before DELIVERED
  await assertSucceeds(
    pkgRef.update({
      itemTitle: "3x Ankara Fabrics",
      carrier: "Finexs Voyages",
      paymentMethod: "Cash on Delivery",
      codAmountXaf: 35000,
      originQuarter: "Akwa",
      originLandmark: "Near Saker",
      destinationQuarter: "Bastos",
      destinationLandmark: "Blue Gate",
      senderName: "Amina Ngo",
      senderPhone: "+237 677 112 233",
      senderBusiness: "Amina Mode",
      receiverName: "Jean-Paul Mbarga",
      receiverPhone: "+237 699 445 566",
      notes: "Call on arrival",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Mark DELIVERED succeeds
  await assertSucceeds(
    pkgRef.update({
      status: "DELIVERED",
      currentLocation: "Yaoundé · Mokolo",
      currentLat: 3.848,
      currentLng: 11.5021,
      routeProgress: 1.0,
      notes: "Signed by Jean-Paul Mbarga",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Post-DELIVERED update must be blocked (terminal state lock)
  await assertFails(
    pkgRef.update({
      status: "DELAYED",
      currentLocation: "Douala",
      currentLat: 4.0511,
      currentLng: 9.7679,
      routeProgress: 0.5,
      notes: "Reopened",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Cross-user isolation: Bob cannot read, update, or delete Alice's packages or alerts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb
      .doc(`users/${ALICE_UID}/packages/pkg_1`)
      .set(validPackagePayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb
      .doc(`users/${ALICE_UID}/alerts/alt_1`)
      .set(validAlertPayload(ALICE_UID, "pkg_1"))
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.doc(`users/${ALICE_UID}/packages/pkg_1`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/packages`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/packages/pkg_1`).update({
      status: "DELAYED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.doc(`users/${ALICE_UID}/packages/pkg_1`).delete());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/alerts`).get());
});

test("Schema validation: rejects @DocumentId 'id' key, future timestamps, invalid status, and orphaned events", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Reject 'id' field in payload
  await assertFails(
    aliceDb
      .doc(`users/${ALICE_UID}/packages/pkg_bad_id`)
      .set(validPackagePayload(ALICE_UID, { id: "pkg_bad_id" }))
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb
      .doc(`users/${ALICE_UID}/packages/pkg_future`)
      .set(
        validPackagePayload(ALICE_UID, {
          sentAt: new Date(Date.now() + 60000),
        })
      )
  );

  // Reject invalid status enum
  await assertFails(
    aliceDb
      .doc(`users/${ALICE_UID}/packages/pkg_status`)
      .set(validPackagePayload(ALICE_UID, { status: "LOST_IN_SPACE" }))
  );

  // Reject orphaned event when parent package does not exist
  await assertFails(
    aliceDb
      .doc(`users/${ALICE_UID}/packages/nonexistent_pkg/events/evt_orphan`)
      .set(validEventPayload(ALICE_UID, "nonexistent_pkg"))
  );

  // Alert mark-read update succeeds only for 'unread' field
  const alertRef = aliceDb.doc(`users/${ALICE_UID}/alerts/alt_1`);
  await assertSucceeds(alertRef.set(validAlertPayload(ALICE_UID, "pkg_1")));
  await assertSucceeds(alertRef.update({ unread: false }));
  await assertFails(alertRef.update({ title: "Tampered Title" }));
});

test("Carrier Phone GPS: owner can stream valid GPS fixes and stop broadcast; invalid coordinates and other users are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const pkgRef = aliceDb.doc(`users/${ALICE_UID}/packages/pkg_gps`);
  await assertSucceeds(pkgRef.set(validPackagePayload(ALICE_UID)));

  // Valid live carrier phone GPS update near Edéa
  await assertSucceeds(
    pkgRef.update({
      carrierGpsActive: true,
      carrierLat: 3.8012,
      carrierLng: 10.1345,
      carrierAccuracyMeters: 9.5,
      carrierSpeedKmh: 52.4,
      carrierBearing: 96.0,
      carrierGpsUpdatedAt: new Date(Date.now() - 1000),
      currentLocation: "Live GPS · Near Edéa (1 km)",
      currentLat: 3.8012,
      currentLng: 10.1345,
      routeProgress: 0.48,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Stop carrier GPS broadcast
  await assertSucceeds(
    pkgRef.update({
      carrierGpsActive: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject out-of-range latitude
  await assertFails(
    pkgRef.update({
      carrierGpsActive: true,
      carrierLat: 120.0,
      carrierLng: 10.1345,
      carrierGpsUpdatedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject cross-user GPS spoof by Bob
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/packages/pkg_gps`).update({
      carrierGpsActive: true,
      carrierLat: 4.05,
      carrierLng: 9.76,
      carrierGpsUpdatedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

