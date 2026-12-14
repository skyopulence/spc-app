const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_spc_123";
const BOB_UID = "bob_spc_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUnlinkedProfile(uid, ts) {
  return {
    userId: uid,
    membershipId: "UNLINKED",
    membershipStatus: "unlinked",
    cardNumber: "",
    cardValidThru: "",
    accountSource: "pending_link",
    membershipVerified: false,
    displayName: "Aarav Sharma",
    countryCode: "IN",
    countryName: "India",
    countryFlag: "🇮🇳",
    nativeLanguageCode: "hi",
    nativeLanguageName: "Hindi (हिन्दी)",
    interestTrack: "hospitality",
    membershipTier: "explorer",
    totalXp: 0,
    completedModulesCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validVerifiedProfile(uid, membershipId, ts, overrides = {}) {
  return {
    userId: uid,
    membershipId,
    membershipStatus: "lifetime",
    cardNumber: "SPC-8842-0019",
    cardValidThru: "LIFETIME",
    accountSource: "website_synced",
    membershipVerified: true,
    displayName: "Aarav Sharma",
    countryCode: "IN",
    countryName: "India",
    countryFlag: "🇮🇳",
    nativeLanguageCode: "hi",
    nativeLanguageName: "Hindi (हिन्दी)",
    interestTrack: "hospitality",
    membershipTier: "ambassador",
    totalXp: 0,
    completedModulesCount: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validMembershipIndex(membershipId, uid, ts) {
  return {
    membershipId,
    userId: uid,
    createdAt: ts,
  };
}

function validTravelBooking(bookingId, membershipId, ts, overrides = {}) {
  return {
    bookingId,
    membershipId,
    bookingCode: "SPC-VN-8841",
    destination: "Da Nang, Vietnam",
    resortName: "SKY Coastal Wellness Resort",
    checkInDate: "2026-11-12",
    checkOutDate: "2026-11-17",
    status: "confirmed",
    guestCount: 2,
    itineraryNotes: "Airport transfer & breakfast included",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validProgress(moduleId, ts) {
  return {
    moduleId,
    completed: true,
    audioProgressPercent: 100,
    bestQuizScore: 100,
    quizAttempts: 1,
    lastLanguageCode: "hi",
    xpEarned: 150,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validMessage(channelId, senderId, ts) {
  return {
    channelId,
    channelScope: `club:${channelId}`,
    senderId,
    senderName: "Aarav Sharma",
    senderCountry: "India",
    senderCountryFlag: "🇮🇳",
    sourceLanguageCode: "hi",
    sourceLanguageName: "Hindi",
    originalText: "नमस्ते दोस्तों! वियतनाम रिट्रीट के बारे में कौन जानता है?",
    createdAt: ts,
    updatedAt: ts,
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

// --- 1. UNAUTHENTICATED ACCESS PREVENTION ---

test("Unauthenticated user: cannot read or write profiles, membership index, or travel bookings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUnlinkedProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("membership_index").doc("SPC-2026-0001").get());
  await assertFails(
    unauthDb.collection("membership_index").doc("SPC-2026-0001").set(validMembershipIndex("SPC-2026-0001", ALICE_UID, ts))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("travel_bookings").get()
  );
});

// --- 2. DUPLICATE MEMBERSHIP ID PREVENTION & AUTHORITATIVE ACCOUNT LINKING ---

test("Authoritative membership linking: atomic claim succeeds once; duplicate claim by another user and membershipId mutation fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const sharedMid = "SPC-2026-0042";

  // Reject creating a verified profile without claiming /membership_index/{mid}
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validVerifiedProfile(ALICE_UID, sharedMid, created))
  );

  // Atomic batch claim of /membership_index/{mid} + verified /users/{ALICE_UID} succeeds
  const aliceBatch = aliceDb.batch();
  aliceBatch.set(
    aliceDb.collection("membership_index").doc(sharedMid),
    validMembershipIndex(sharedMid, ALICE_UID, created)
  );
  aliceBatch.set(
    aliceDb.collection("users").doc(ALICE_UID),
    validVerifiedProfile(ALICE_UID, sharedMid, created)
  );
  await assertSucceeds(aliceBatch.commit());

  // Owner can read own membership_index doc; Bob cannot read or list membership_index
  await assertSucceeds(aliceDb.collection("membership_index").doc(sharedMid).get());
  await assertFails(bobDb.collection("membership_index").doc(sharedMid).get());
  await assertFails(aliceDb.collection("membership_index").get());

  // DUPLICATE PREVENTION: Bob attempting to claim the exact same SPC Membership ID is REJECTED
  await assertFails(
    bobDb.collection("membership_index").doc(sharedMid).set(validMembershipIndex(sharedMid, BOB_UID, created))
  );

  // DUPLICATE PREVENTION: Bob attempting to create his profile referencing Alice's membershipId is REJECTED
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(validVerifiedProfile(BOB_UID, sharedMid, created))
  );

  // IMMUTABILITY: Alice cannot update or delete the membership_index lock
  await assertFails(
    aliceDb.collection("membership_index").doc(sharedMid).update({ userId: BOB_UID })
  );
  await assertFails(
    aliceDb.collection("membership_index").doc(sharedMid).delete()
  );

  // IMMUTABILITY: Alice cannot mutate her already-linked membershipId to a different ID
  const hijackBatch = aliceDb.batch();
  hijackBatch.set(
    aliceDb.collection("membership_index").doc("SPC-2026-9999"),
    validMembershipIndex("SPC-2026-9999", ALICE_UID, new Date(Date.now() - 1000))
  );
  hijackBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    membershipId: "SPC-2026-9999",
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertFails(hijackBatch.commit());

  // Action 4: Authoritative profile & card refresh (keeping membershipId immutable) succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cardValidThru: "LIFETIME",
      membershipStatus: "lifetime",
      nativeLanguageCode: "vi",
      nativeLanguageName: "Vietnamese (Tiếng Việt)",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

// --- 3. UNLINKED PROFILE -> ONE-TIME VERIFIED LINKING & PREFERENCES/XP ---

test("Member profile: unlinked create, one-time verified linking, preferences/XP sync, and strict anti-abuse checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Reject self-escalated tier on unlinked create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validUnlinkedProfile(ALICE_UID, created),
      membershipTier: "visionary",
    })
  );

  // Reject shadow/ghost field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validUnlinkedProfile(ALICE_UID, created),
      isAdmin: true,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validUnlinkedProfile(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Valid unlinked create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUnlinkedProfile(ALICE_UID, created))
  );

  // Owner read succeeds; Bob read fails; list on /users fails
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());

  // Action 1: Update native language & country
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      countryCode: "VN",
      countryName: "Vietnam",
      countryFlag: "🇻🇳",
      nativeLanguageCode: "vi",
      nativeLanguageName: "Vietnamese (Tiếng Việt)",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Action 2: Sync XP and tier progression
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalXp: 300,
      completedModulesCount: 2,
      membershipTier: "ambassador",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action 3: One-time verified link from UNLINKED -> claimed SPC Membership ID via batch
  const linkBatch = aliceDb.batch();
  linkBatch.set(
    aliceDb.collection("membership_index").doc("SPC-2026-0099"),
    validMembershipIndex("SPC-2026-0099", ALICE_UID, new Date(Date.now() - 500))
  );
  linkBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    membershipId: "SPC-2026-0099",
    membershipStatus: "active",
    cardNumber: "SPC-4410-0099",
    cardValidThru: "12/2028",
    accountSource: "google_linked",
    membershipVerified: true,
    updatedAt: new Date(Date.now() - 500),
  });
  await assertSucceeds(linkBatch.commit());

  // Reject cross-user update
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

// --- 4. TRAVEL BOOKINGS TESTS (/users/{userId}/travel_bookings/{bookingId}) ---

test("Travel bookings: owner can sync and manage bookings; cross-user, invalid status, and membershipId tampering rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Owner can list empty subcollection; Bob cannot
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("travel_bookings").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("travel_bookings").get());

  // Valid create by owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("travel_bookings")
      .doc("bk_vietnam_01")
      .set(validTravelBooking("bk_vietnam_01", "SPC-2026-0042", created))
  );

  // Reject invalid booking status
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("travel_bookings")
      .doc("bk_bad")
      .set(validTravelBooking("bk_bad", "SPC-2026-0042", created, { status: "free_vip" }))
  );

  // Valid update by owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("travel_bookings")
      .doc("bk_vietnam_01")
      .update({
        status: "completed",
        itineraryNotes: "Checked out smoothly",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Reject immutable membershipId tampering on booking update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("travel_bookings")
      .doc("bk_vietnam_01")
      .update({
        membershipId: "SPC-9999-FAKE",
        updatedAt: new Date(Date.now() - 300),
      })
  );

  // Cross-user read & delete rejected
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("travel_bookings").doc("bk_vietnam_01").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("travel_bookings").doc("bk_vietnam_01").delete()
  );
});

// --- 5. TRAINING PROGRESS TESTS (/users/{userId}/training_progress/{moduleId}) ---

test("Training progress: owner can list, create, update; cross-user and invalid scores rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("training_progress").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("training_progress").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("training_progress")
      .doc("spc_vision_01")
      .set(validProgress("spc_vision_01", created))
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("training_progress")
      .doc("spc_vision_02")
      .set({ ...validProgress("spc_vision_02", created), bestQuizScore: 150 })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("training_progress")
      .doc("spc_vision_01")
      .update({
        quizAttempts: 2,
        lastLanguageCode: "vi",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("training_progress").doc("spc_vision_01").get()
  );
});

// --- 6. COMMUNITY CHAT TESTS (/community_channels/{channelId}/messages/{messageId}) ---

test("Community messages: signed-in members can post and read with channelScope filter; unfiltered, unauth, spoofing, and cross-user edits fail", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertFails(
    unauthDb.collection("community_channels").doc("global_lounge").collection("messages")
      .where("channelScope", "==", "club:global_lounge")
      .get()
  );

  await assertFails(
    aliceDb.collection("community_channels").doc("global_lounge").collection("messages")
      .doc("msg_spoof")
      .set(validMessage("global_lounge", BOB_UID, created))
  );

  await assertFails(
    aliceDb.collection("community_channels").doc("invalid_room").collection("messages")
      .doc("msg_1")
      .set(validMessage("invalid_room", ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection("community_channels").doc("global_lounge").collection("messages")
      .doc("msg_1")
      .set(validMessage("global_lounge", ALICE_UID, created))
  );

  await assertSucceeds(
    bobDb.collection("community_channels").doc("global_lounge").collection("messages")
      .where("channelScope", "==", "club:global_lounge")
      .get()
  );

  await assertFails(
    bobDb.collection("community_channels").doc("global_lounge").collection("messages").get()
  );

  await assertFails(
    bobDb.collection("community_channels").doc("global_lounge").collection("messages")
      .doc("msg_1")
      .update({ originalText: "Tampered", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    bobDb.collection("community_channels").doc("global_lounge").collection("messages")
      .doc("msg_1")
      .delete()
  );

  await assertSucceeds(
    aliceDb.collection("community_channels").doc("global_lounge").collection("messages")
      .doc("msg_1")
      .update({ originalText: "अपडेटेड संदेश", updatedAt: new Date(Date.now() - 500) })
  );
  await assertSucceeds(
    aliceDb.collection("community_channels").doc("global_lounge").collection("messages")
      .doc("msg_1")
      .delete()
  );
});
