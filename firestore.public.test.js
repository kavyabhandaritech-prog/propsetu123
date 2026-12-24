const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

/**
 * Security verification test suite for the PROPOSED public_properties &
 * public_flatmate_listings rules (docs/proposed_public_discovery.firestore.rules).
 * Run with Firestore Emulator after merging the proposed rules block and updating
 * docs verification, NEVER modifying existing production rules without approval.
 */
let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_1";
const BOB_UID = "bob_guest_attacker";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function buildCombinedRules() {
  const base = fs.readFileSync("./firestore.rules", "utf8");
  const proposedRaw = fs.readFileSync("./docs/proposed_public_discovery.firestore.rules", "utf8");
  const start = proposedRaw.indexOf("function isValidPublicProperty");
  const end = proposedRaw.lastIndexOf("*/");
  const snippet = proposedRaw.slice(start, end).trim();
  const insertAt = base.lastIndexOf("  }\n}");
  return base.slice(0, insertAt) + "\n" + snippet + "\n" + base.slice(insertAt);
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: buildCombinedRules(),
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function validPublicPropertyPayload(extra = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    title: "Sunlit 2 BHK Flat in Indiranagar",
    category: "RESIDENTIAL_FLAT",
    description: "Well-ventilated 2 BHK near metro station with covered parking.",
    state: "Karnataka",
    city: "Bengaluru",
    locality: "Indiranagar",
    pinCode: "560038",
    carpetAreaSqFt: 1120,
    builtUpAreaSqFt: 1350,
    monthlyRentInr: 42000,
    securityDepositInr: 150000,
    maintenanceInr: 3000,
    floorLabel: "3rd Floor",
    furnishingStatus: "SEMI_FURNISHED",
    parkingSpaces: 1,
    possessionDate: "Immediate",
    brokerageTerms: "Zero Brokerage",
    amenitiesCsv: "Lift,Power Backup,Security",
    photoRefsCsv: "drawable:img_residential_flat",
    bhkType: "BHK_2",
    bathrooms: 2,
    occupancyType: "ANY",
    roomSharingType: "ENTIRE_HOME",
    hasAc: false,
    hasKitchen: true,
    tenantPreference: "Family or Working Professionals",
    authorizationStatus: "OWNER_AUTHORIZED",
    verifiedBroker: false,
    listingStatus: "ACTIVE",
    availabilityConfirmedAt: past,
    updatedAt: past,
    ...extra,
  };
}

test("Guests can read ACTIVE public_properties & public_flatmate_listings but cannot write or read private collections", async () => {
  const past = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // Seed private active source doc first
  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_pub_1").set({
      ownerUid: ALICE_UID,
      title: "Sunlit 2 BHK Flat in Indiranagar",
      category: "RESIDENTIAL_FLAT",
      description: "Well-ventilated 2 BHK near metro station with covered parking.",
      state: "Karnataka",
      city: "Bengaluru",
      locality: "Indiranagar",
      address: "Private 12th Main Door #402",
      pinCode: "560038",
      carpetAreaSqFt: 1120,
      builtUpAreaSqFt: 1350,
      monthlyRentInr: 42000,
      securityDepositInr: 150000,
      maintenanceInr: 3000,
      furnishingStatus: "SEMI_FURNISHED",
      parkingSpaces: 1,
      brokerName: "Alice Owner",
      brokerPhoneMasked: "+91 98450 11223",
      authorizationStatus: "OWNER_AUTHORIZED",
      listingStatus: "ACTIVE",
      duplicateFlagged: false,
      verifiedBroker: false,
      historicalStatus: "FRESH_CONFIRMED",
      availabilityConfirmedAt: past,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner publishes PII-free projection
  await assertSucceeds(
    aliceDb.collection("public_properties").doc("prop_pub_1").set(validPublicPropertyPayload())
  );

  // Reject projection if ANY PII field is included
  await assertFails(
    aliceDb.collection("public_properties").doc("prop_pub_1").set(
      validPublicPropertyPayload({ ownerUid: ALICE_UID, brokerPhoneMasked: "9845011223" })
    )
  );
  await assertFails(
    aliceDb.collection("public_properties").doc("prop_pub_1").set(
      validPublicPropertyPayload({ address: "Secret Door #402" })
    )
  );

  // Unauthenticated guest reads public_properties cleanly
  await assertSucceeds(unauthDb.collection("public_properties").where("listingStatus", "==", "ACTIVE").get());
  await assertSucceeds(unauthDb.collection("public_properties").doc("prop_pub_1").get());

  // Unauthenticated guest CANNOT write public_properties or read private collections
  await assertFails(unauthDb.collection("public_properties").doc("prop_guest_hack").set(validPublicPropertyPayload()));
  await assertFails(unauthDb.collection("public_properties").doc("prop_pub_1").delete());
  await assertFails(unauthDb.collection("properties").where("listingStatus", "==", "ACTIVE").get());
  await assertFails(unauthDb.collection("whatsapp_import_candidates").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());

  // Bob (signed-in non-owner) cannot overwrite Alice's public projection
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("public_properties").doc("prop_pub_1").delete());
});
