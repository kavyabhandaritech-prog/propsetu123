const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_broker_1";
const BOB_UID = "bob_tenant_2";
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

function validPropertyPayload(uid, extra = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    ownerUid: uid,
    localProfileId: "broker_1",
    title: "Prime BKC Grade-A Office Suite",
    category: "OFFICE_SPACE",
    description: "Well-lit corner commercial suite in Bandra Kurla Complex.",
    state: "Maharashtra",
    city: "Mumbai",
    locality: "BKC",
    address: "Plot G-12, Bandra Kurla Complex",
    pinCode: "400051",
    carpetAreaSqFt: 2500,
    builtUpAreaSqFt: 3100,
    monthlyRentInr: 450000,
    securityDepositInr: 2700000,
    maintenanceInr: 25000,
    floorLabel: "6th Floor",
    furnishingStatus: "FULLY_FURNISHED",
    parkingSpaces: 4,
    possessionDate: "Immediate",
    brokerageTerms: "1 Month Rent",
    amenitiesCsv: "100% DG Backup,24/7 Security",
    brokerName: "Rajesh Sharma",
    brokerPhoneMasked: "+91 98200 •••••",
    authorizationStatus: "OWNER_AUTHORIZED",
    listingStatus: "ACTIVE",
    duplicateFlagged: false,
    verifiedBroker: false,
    availabilityConfirmedAt: past,
    createdAt: past,
    updatedAt: past,
    ...extra,
  };
}

test("Unauthenticated users cannot read or write properties or user profiles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("properties").where("listingStatus", "==", "ACTIVE").get());
  await assertFails(unauthDb.collection("properties").doc("prop_1").set(validPropertyPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("User profile enforces UID ownership and blocks self-assigned ADMIN or VERIFIED escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Broker",
      email: "alice@example.com",
      phone: "9820145678",
      role: "BROKER",
      city: "Mumbai",
      state: "Maharashtra",
      verificationStatus: "PENDING",
      preferredLanguage: "en",
      onboardingCompleted: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject self-assigned ADMIN role
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      fullName: "Bob Escalator",
      role: "ADMIN",
      city: "Mumbai",
      state: "Maharashtra",
      verificationStatus: "PENDING",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject cross-user read of PII profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Reject self-modifying verificationStatus
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      verificationStatus: "VERIFIED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Properties enforce ownerUid writes, block @DocumentId id injection, and validate partial updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create succeeds
  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_1").set(validPropertyPayload(ALICE_UID))
  );

  // Reject ghost `id` field
  await assertFails(
    aliceDb.collection("properties").doc("prop_2").set(validPropertyPayload(ALICE_UID, { id: "prop_2" }))
  );

  // Reject self-verification
  await assertFails(
    aliceDb.collection("properties").doc("prop_3").set(validPropertyPayload(ALICE_UID, { verifiedBroker: true }))
  );

  // Partial update by owner (one-tap status & availability confirmation) succeeds
  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_1").update({
      listingStatus: "PAUSED",
      availabilityConfirmedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot modify Alice's listing
  await assertFails(
    bobDb.collection("properties").doc("prop_1").update({
      listingStatus: "ACTIVE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Client aligned queries succeed; unfiltered queries fail
  await assertSucceeds(aliceDb.collection("properties").where("ownerUid", "==", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("properties").where("listingStatus", "==", "ACTIVE").get());
  await assertFails(bobDb.collection("properties").get());
});

test("User-scoped subcollections (drafts, requirements, saved_properties) enforce owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("listing_drafts").doc("current_draft").set({
      title: "Draft Retail Shop",
      category: "RETAIL_SHOP",
      city: "Pune",
      locality: "Koregaon Park",
      stepIndex: 2,
      payloadJson: "{\"title\":\"Draft Retail Shop\"}",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("listing_drafts").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("listing_drafts").get()
  );

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("requirements").doc("req_1").set({
      userId: BOB_UID,
      businessName: "Kala Retail",
      showBusinessPublicly: false,
      category: "RETAIL_SHOP",
      city: "Bengaluru",
      state: "Karnataka",
      preferredLocalities: "Indiranagar",
      minAreaSqFt: 1200,
      maxAreaSqFt: 2500,
      minBudgetInr: 100000,
      maxBudgetInr: 300000,
      possessionTimeline: "Immediate",
      specialRequirements: "High street frontage",
      status: "OPEN",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("requirements").get());
});

test("Collaborations isolate participants and lock terminal states", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_3").firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    bobDb.collection("collaborations").doc("collab_1").set({
      propertyId: "prop_1",
      propertyTitle: "Prime BKC Grade-A Office Suite",
      listingBrokerUid: ALICE_UID,
      listingBrokerName: "Alice",
      partnerBrokerUid: BOB_UID,
      partnerBrokerName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      requirementSummary: "Fintech seeking 2500 sqft",
      clientInfoShared: false,
      agreedBrokerageSplit: "50:50",
      status: "PENDING",
      auditHistory: "Proposed by Bob",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(aliceDb.collection("collaborations").where("participantUids", "array-contains", ALICE_UID).get());
  await assertFails(charlieDb.collection("collaborations").doc("collab_1").get());

  await assertSucceeds(
    aliceDb.collection("collaborations").doc("collab_1").update({
      status: "COMPLETED",
      auditHistory: "Proposed by Bob\nCompleted",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state cannot be mutated afterwards
  await assertFails(
    aliceDb.collection("collaborations").doc("collab_1").update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Property import batches and records enforce ownership and require explicit consent before publish", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("import_batches").doc("batch_1").set({
      sourceType: "WHATSAPP_EXPORT",
      sourceLabel: "Mumbai_Brokers.txt",
      submittedByUserId: ALICE_UID,
      submittedByName: "Alice Broker",
      totalItems: 1,
      processedItems: 1,
      approvedCount: 0,
      status: "READY_FOR_REVIEW",
      auditNote: "Imported 1 candidate",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("import_batches").get()
  );

  const baseRecord = {
    batchId: "batch_1",
    sourceType: "WHATSAPP_EXPORT",
    sourceReference: "Mumbai_Brokers.txt • Broker A",
    rawAdvertisementText: "2500 sqft office available in BKC rent 4.5L",
    submittedByUserId: ALICE_UID,
    submittedByName: "Alice Broker",
    title: "BKC Office Suite",
    category: "OFFICE_SPACE",
    city: "Mumbai",
    locality: "BKC",
    address: "G Block BKC",
    pinCode: "400051",
    carpetAreaSqFt: 2500,
    builtUpAreaSqFt: 3000,
    monthlyRentInr: 450000,
    securityDepositInr: 1800000,
    floorLabel: "5th Floor",
    furnishingStatus: "FULLY_FURNISHED",
    amenitiesCsv: "Parking, Lift",
    brokerageTerms: "1 Month Rent",
    availabilityDate: "Immediate",
    photoRefsCsv: "",
    extractedContactHint: "9820012345",
    missingFieldsCsv: "",
    validationWarningsCsv: "",
    potentialDuplicatePropertyId: "",
    potentialDuplicateTitle: "",
    potentialDuplicateOwnerId: "",
    potentialDuplicateScore: 0,
    duplicateMatchReason: "",
    authorizationStatus: "OWNER_AUTHORIZED",
    authorizationConfirmed: false,
    contactPhotoConsentConfirmed: false,
    brokerFactsConfirmed: false,
    status: "EXTRACTED",
    linkedPropertyId: "",
    adminReviewNotes: "",
    auditHistory: "Extracted via AI",
    createdAt: past,
    updatedAt: past,
  };

  // Reject creating an import record directly as PUBLISHED
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("property_import_records").doc("imp_bad").set({
      ...baseRecord,
      authorizationConfirmed: true,
      contactPhotoConsentConfirmed: true,
      brokerFactsConfirmed: true,
      status: "PUBLISHED",
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("property_import_records").doc("imp_1").set(baseRecord)
  );

  // Reject publishing without all 3 explicit consent confirmations
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("property_import_records").doc("imp_1").update({
      authorizationConfirmed: true,
      contactPhotoConsentConfirmed: false,
      brokerFactsConfirmed: true,
      status: "PUBLISHED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Succeeds when all 3 consent flags are true
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("property_import_records").doc("imp_1").update({
      authorizationConfirmed: true,
      contactPhotoConsentConfirmed: true,
      brokerFactsConfirmed: true,
      status: "PUBLISHED",
      linkedPropertyId: "prop_1",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("property_import_records").get()
  );
});

test("Multi-city requirements, Lease records (requiring human review for reminders), and append-only Passport events", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // 1. Multi-city expansion requirement succeeds
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("requirements").doc("req_multi").set({
      userId: BOB_UID,
      businessName: "Vikas Pharma Retail",
      showBusinessPublicly: true,
      category: "RETAIL_SHOP",
      city: "Pune",
      state: "Maharashtra",
      preferredLocalities: "Baner, Kothrud",
      minAreaSqFt: 800,
      maxAreaSqFt: 1500,
      minBudgetInr: 75000,
      maxBudgetInr: 180000,
      possessionTimeline: "Within 60 days",
      specialRequirements: "3-city retail rollout",
      expansionMode: true,
      branchCount: 4,
      multiCityPlanJson: "Pune|Baner, Kothrud|800|1500|180000;;Bengaluru|Indiranagar|900|1600|220000",
      status: "OPEN",
      createdAt: past,
      updatedAt: past,
    })
  );

  // 2. Lease record blocks reminderEnabled=true if humanReviewedConfirmed=false
  const baseLease = {
    ownerUserId: ALICE_UID,
    propertyId: "prop_1",
    propertyTitle: "Prime BKC Grade-A Office Suite",
    documentName: "BKC_Lease_2025.pdf",
    sourceType: "PDF_DOCUMENT",
    rawDocumentExcerpt: "Clause 4: 5% annual escalation after 12 months. Lock-in 24 months.",
    landlordName: "Horizon Realty LLP",
    tenantName: "FinTech India Pvt Ltd",
    monthlyRentInr: 450000,
    securityDepositInr: 2700000,
    leaseStartDate: "01 Apr 2025",
    leaseEndDate: "31 Mar 2028",
    lockInPeriod: "24 months",
    noticePeriod: "3 months",
    escalationClause: "5% annual escalation",
    escalationQuote: "Clause 4: Rent shall escalate by 5% every 12 months.",
    lockInQuote: "Clause 6: 24 months lock-in from commencement.",
    noticeQuote: "Clause 7: Either party may give 3 months prior written notice.",
    renewalDate: "01 Jan 2028",
    renewalQuote: "Clause 9: Renewal notice due 90 days prior to 31 Mar 2028.",
    maintenanceTerms: "Tenant pays CAM charges directly to society.",
    maintenanceQuote: "Clause 11: Monthly society CAM payable by Lessee.",
    reminderDate: "01 Jan 2028",
    reminderEnabled: true,
    humanReviewedConfirmed: false,
    reviewNotes: "",
    createdAt: past,
    updatedAt: past,
  };

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("lease_records").doc("lease_bad").set(baseLease)
  );

  // Succeeds when humanReviewedConfirmed is true
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("lease_records").doc("lease_1").set({
      ...baseLease,
      humanReviewedConfirmed: true,
    })
  );

  // Cross-user read of lease records fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("lease_records").get()
  );

  // 3. Property passport events: only property owner can append, and nobody can update or delete
  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_1").set(validPropertyPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_1").collection("passport_events").doc("evt_1").set({
      propertyId: "prop_1",
      eventType: "AVAILABILITY_CONFIRMED",
      title: "Availability Re-confirmed",
      detail: "Broker confirmed suite available for immediate lease.",
      actorName: "Alice Broker",
      createdAt: past,
    })
  );
  // Bob cannot append passport event to Alice's property
  await assertFails(
    bobDb.collection("properties").doc("prop_1").collection("passport_events").doc("evt_bob").set({
      propertyId: "prop_1",
      eventType: "STATUS_CHANGE",
      title: "Tampered",
      detail: "Bob tried to edit Alice's property history",
      actorName: "Bob",
      createdAt: past,
    })
  );
  // Signed-in users can read passport events, but cannot mutate or delete them
  await assertSucceeds(
    bobDb.collection("properties").doc("prop_1").collection("passport_events").get()
  );
  await assertFails(
    aliceDb.collection("properties").doc("prop_1").collection("passport_events").doc("evt_1").update({
      title: "Edited History",
    })
  );
  await assertFails(
    aliceDb.collection("properties").doc("prop_1").collection("passport_events").doc("evt_1").delete()
  );
});

test("Residential-First roles (OWNER, PG_HOSTEL_OPERATOR, FLATMATE_SEEKER), flatmate_listings, and historical listing protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // New residential roles allowed on self-create; ADMIN still blocked
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Rajeshwari Owner",
      role: "OWNER",
      city: "Bengaluru",
      state: "Karnataka",
      verificationStatus: "PENDING",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      fullName: "Devika Flatmate",
      role: "FLATMATE_SEEKER",
      city: "Bengaluru",
      state: "Karnataka",
      verificationStatus: "PENDING",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Flatmate listing creation & owner-only mutation
  await assertSucceeds(
    bobDb.collection("flatmate_listings").doc("fm_101").set({
      posterUid: BOB_UID,
      posterName: "Devika",
      posterRoleLabel: "UX Designer",
      listingIntent: "LOOKING_FOR_FLATMATE",
      title: "Private Room in 3 BHK Indiranagar",
      city: "Bengaluru",
      state: "Karnataka",
      locality: "Indiranagar",
      bhkConfiguration: "BHK_3",
      roomType: "PRIVATE_ROOM",
      occupancyType: "WORKING_PROFESSIONALS",
      furnishingStatus: "FULLY_FURNISHED",
      rentPerPersonInr: 22000,
      depositPerPersonInr: 60000,
      hideContactUntilConnected: true,
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("flatmate_listings").where("status", "==", "ACTIVE").get()
  );
  await assertFails(
    aliceDb.collection("flatmate_listings").doc("fm_101").update({
      rentPerPersonInr: 15000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Historical property archive CANNOT be published directly as ACTIVE
  await assertFails(
    aliceDb.collection("properties").doc("prop_hist_bad").set(
      validPropertyPayload(ALICE_UID, {
        category: "RESIDENTIAL_FLAT",
        bhkType: "BHK_2",
        historicalStatus: "HISTORICAL",
        listingStatus: "ACTIVE",
      })
    )
  );

  // Confirmed residential property succeeds
  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_res_ok").set(
      validPropertyPayload(ALICE_UID, {
        category: "RESIDENTIAL_FLAT",
        bhkType: "BHK_2",
        bathrooms: 2,
        occupancyType: "ANY",
        roomSharingType: "ENTIRE_HOME",
        hasAc: true,
        hasKitchen: true,
        historicalStatus: "FRESH_CONFIRMED",
        listingStatus: "ACTIVE",
      })
    )
  );

  // Audit log append-only
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("log_1").set({
      actorUserId: ALICE_UID,
      actorName: "Rajeshwari Owner",
      actorRole: "OWNER",
      action: "RESIDENTIAL_PUBLISHED",
      targetType: "PROPERTY",
      targetId: "prop_res_ok",
      detail: "Published verified 2BHK residential listing.",
      createdAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("log_1").delete()
  );
});

test("whatsapp_import_candidates restricts PII & staging strictly to Admins and enforces 3-check conversion gate", async () => {
  const ADMIN_UID = "admin_platform_1";
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("admins").doc(ADMIN_UID).set({ role: "ADMIN" });
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 5000);

  const baseCandidate = {
    batchId: "wacsv_543",
    sourceFileName: "whatsapp_543.csv",
    sourceRowNumber: 12,
    sourceReference: "BLR Group • Ramesh (Row #12)",
    sourceGroupName: "BLR Group",
    senderName: "Ramesh",
    originalMessageDate: "2025-09-14",
    originalMessageTimestampMs: 1757808000000,
    rawMessageText: "2 BHK flat in Indiranagar rent 42K call 9845011223",
    rawContactPhone: "9845011223",
    maskedContactHint: "+91 98450 •••••",
    messageClass: "AVAILABLE_PROPERTIES",
    classificationConfidence: 88,
    extractedTitle: "2 BHK Flat in Indiranagar",
    category: "RESIDENTIAL_FLAT",
    bhkType: "BHK_2",
    city: "Bengaluru",
    locality: "Indiranagar",
    monthlyRentInr: 42000,
    securityDepositInr: 150000,
    carpetAreaSqFt: 1100,
    furnishingStatus: "SEMI_FURNISHED",
    brokerageTerms: "Zero Brokerage",
    availabilityDate: "Immediate",
    amenitiesCsv: "Parking",
    historicalStatus: "HISTORICAL",
    reviewStatus: "NEEDS_CONFIRMATION",
    duplicateScore: 0,
    duplicateCandidateId: "",
    duplicatePropertyId: "",
    duplicateReason: "",
    messageHash: "abc123",
    availabilityConfirmed: false,
    detailsConfirmed: false,
    permissionConfirmed: false,
    adminConfirmationNote: "",
    convertedPropertyId: "",
    auditTrail: "Imported for admin preview",
    importedByUserId: ADMIN_UID,
    importedByName: "Platform Admin",
    createdAt: past,
    updatedAt: past,
  };

  // Non-admins and unauthenticated callers cannot write or read personal contact PII
  await assertFails(
    unauthDb.collection("whatsapp_import_candidates").doc("cand_1").set(baseCandidate)
  );
  await assertFails(
    aliceDb.collection("whatsapp_import_candidates").doc("cand_1").set({
      ...baseCandidate,
      importedByUserId: ALICE_UID,
    })
  );

  // Admin cannot auto-verify/auto-publish historical candidate on create
  await assertFails(
    adminDb.collection("whatsapp_import_candidates").doc("cand_bad").set({
      ...baseCandidate,
      reviewStatus: "VERIFIED",
      convertedPropertyId: "prop_99",
      availabilityConfirmed: true,
      detailsConfirmed: true,
      permissionConfirmed: true,
    })
  );

  // Admin can stage candidate cleanly
  await assertSucceeds(
    adminDb.collection("whatsapp_import_candidates").doc("cand_1").set(baseCandidate)
  );
  await assertSucceeds(adminDb.collection("whatsapp_import_candidates").get());

  // Non-admin cannot read or list staged candidates containing rawContactPhone
  await assertFails(aliceDb.collection("whatsapp_import_candidates").doc("cand_1").get());
  await assertFails(aliceDb.collection("whatsapp_import_candidates").get());
  await assertFails(unauthDb.collection("whatsapp_import_candidates").doc("cand_1").get());

  // Admin cannot mark VERIFIED / converted without all 3 confirmation booleans
  await assertFails(
    adminDb.collection("whatsapp_import_candidates").doc("cand_1").update({
      reviewStatus: "VERIFIED",
      convertedPropertyId: "prop_converted_1",
      availabilityConfirmed: true,
      detailsConfirmed: false,
      permissionConfirmed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin succeeds once all 3 confirmations + convertedPropertyId are present
  await assertSucceeds(
    adminDb.collection("whatsapp_import_candidates").doc("cand_1").update({
      reviewStatus: "VERIFIED",
      convertedPropertyId: "prop_converted_1",
      availabilityConfirmed: true,
      detailsConfirmed: true,
      permissionConfirmed: true,
      adminConfirmationNote: "Confirmed with owner",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Verified admin email kavyabhandaritech@gmail.com controls listingPrivate and all property statuses", async () => {
  const verifiedAdminDb = testEnv
    .authenticatedContext("kavya_uid_1", {
      email: "kavyabhandaritech@gmail.com",
      email_verified: true,
    })
    .firestore();
  const unverifiedAdminDb = testEnv
    .authenticatedContext("kavya_uid_unverified", {
      email: "kavyabhandaritech@gmail.com",
      email_verified: false,
    })
    .firestore();
  const nonAdminDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 5000);

  // Admin can create a draft property with listingCode and purpose and store owner contact in listingPrivate
  await assertSucceeds(
    verifiedAdminDb.collection("properties").doc("prop_admin_1").set(
      validPropertyPayload("kavya_uid_1", {
        listingCode: "PS-101",
        purpose: "sale",
        listingStatus: "DRAFT",
        pinCode: "",
        address: "",
      })
    )
  );
  await assertSucceeds(
    verifiedAdminDb.collection("listingPrivate").doc("prop_admin_1").set({
      listingId: "prop_admin_1",
      ownerName: "Suresh Nair",
      ownerPhone: "9845099887",
      sourceMessage: "Raw WhatsApp post with private phone",
      notes: "Called owner on Tuesday",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Verified admin can list all properties (including DRAFT) and read listingPrivate
  await assertSucceeds(verifiedAdminDb.collection("properties").get());
  await assertSucceeds(verifiedAdminDb.collection("listingPrivate").doc("prop_admin_1").get());
  await assertSucceeds(verifiedAdminDb.collection("listingPrivate").get());

  // Unverified email, non-admin, and unauthenticated users are denied listingPrivate & unfiltered properties
  await assertFails(unverifiedAdminDb.collection("listingPrivate").doc("prop_admin_1").get());
  await assertFails(nonAdminDb.collection("listingPrivate").doc("prop_admin_1").get());
  await assertFails(nonAdminDb.collection("listingPrivate").get());
  await assertFails(
    nonAdminDb.collection("listingPrivate").doc("prop_admin_2").set({
      listingId: "prop_admin_2",
      ownerName: "Intruder",
      ownerPhone: "9999999999",
      sourceMessage: "",
      notes: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(unauthDb.collection("listingPrivate").doc("prop_admin_1").get());
  await assertFails(nonAdminDb.collection("properties").doc("prop_admin_1").get());
  await assertFails(nonAdminDb.collection("properties").get());
});





