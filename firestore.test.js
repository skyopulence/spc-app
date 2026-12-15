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

// --- 7. SKY TRAVEL GUARDIAN: TIME-LIMITED LOCATION SHARING, EXPIRATION & PRIVACY ---

test("Guardian location_shares: opt-in share works for approved contact until expiry; expired, revoked, stranger, public list, and admin surveillance denied", async () => {
  const SUPPORT_UID = "support_staff_777";
  const STRANGER_UID = "stranger_999";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const supportDb = testEnv.authenticatedContext(SUPPORT_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("support_roles").doc(SUPPORT_UID).set({
      userId: SUPPORT_UID,
      role: "support_agent",
      active: true,
      grantedAt: new Date(Date.now() - 60000),
    });
  });

  const now = Date.now();
  const created = new Date(now - 5000);
  const validExpires = new Date(now + 30 * 60 * 1000);
  const excessiveExpires = new Date(now + 10 * 60 * 60 * 1000); // > 4h max

  const baseShare = {
    shareId: "share_01",
    ownerUid: ALICE_UID,
    ownerDisplayName: "Aarav Sharma",
    approvedContactUids: [BOB_UID],
    approvedContactNames: ["Bob Trusted"],
    latitude: 16.0544,
    longitude: 108.2022,
    accuracyMeters: 12.5,
    label: "Da Nang Beach Hotel",
    active: true,
    expiresAt: validExpires,
    createdAt: created,
    updatedAt: created,
  };

  // Reject > 4 hour sharing window
  await assertFails(
    aliceDb.collection("location_shares").doc("share_too_long").set({
      ...baseShare,
      shareId: "share_too_long",
      expiresAt: excessiveExpires,
    })
  );

  // Valid opt-in location share creation by owner
  await assertSucceeds(aliceDb.collection("location_shares").doc("share_01").set(baseShare));

  // Approved contact Bob can read active, unexpired share
  await assertSucceeds(bobDb.collection("location_shares").doc("share_01").get());

  // Stranger CANNOT read or list
  await assertFails(strangerDb.collection("location_shares").doc("share_01").get());
  await assertFails(strangerDb.collection("location_shares").get());

  // Even authorized support staff CANNOT read unrestricted user location shares (anti-surveillance)
  await assertFails(supportDb.collection("location_shares").doc("share_01").get());

  // Owner immediately revokes sharing (active = false) -> Bob immediately loses access
  await assertSucceeds(
    aliceDb.collection("location_shares").doc("share_01").update({
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("location_shares").doc("share_01").get());

  // Expired location share is automatically denied to approved contact Bob
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("location_shares").doc("share_expired").set({
      ...baseShare,
      shareId: "share_expired",
      active: true,
      createdAt: new Date(now - 7200 * 1000),
      updatedAt: new Date(now - 7200 * 1000),
      expiresAt: new Date(now - 60 * 1000),
    });
  });
  await assertFails(bobDb.collection("location_shares").doc("share_expired").get());
  // Owner can still see & delete their own expired record
  await assertSucceeds(aliceDb.collection("location_shares").doc("share_expired").get());
});

// --- 8. SKY TRAVEL GUARDIAN: SOS INTEGRITY, CONSENT, AUDIT LOGS & ADMIN AUTHORIZATION ---

test("Guardian SOS, immutable audit logs, moderation, and strict support role authorization", async () => {
  const SUPPORT_UID = "support_staff_777";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const supportDb = testEnv.authenticatedContext(SUPPORT_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  // Non-admin CANNOT self-grant support_roles
  await assertFails(
    aliceDb.collection("support_roles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      role: "super_admin",
      active: true,
      grantedAt: ts,
    })
  );

  // Seed legitimate server-managed support role
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("support_roles").doc(SUPPORT_UID).set({
      userId: SUPPORT_UID,
      role: "support_agent",
      active: true,
      grantedAt: ts,
    });
  });

  // Owner updates consent settings (location sharing off by default)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("guardian_consent").doc("settings").set({
      locationSharingConsent: false,
      sosLocationConsent: true,
      ageVerifiedAdult: true,
      minorSafetyRestricted: false,
      preferredCountryCode: "VN",
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("guardian_consent").doc("settings").get()
  );

  // Owner logs SOS with honest status (cannot falsely set acknowledged_by_support on create)
  const sosBase = {
    alertId: "sos_01",
    userId: ALICE_UID,
    membershipId: "SPC-2026-0042",
    countryCode: "VN",
    emergencyType: "medical",
    note: "Need clinic directions near hotel",
    latitude: 16.0544,
    longitude: 108.2022,
    accuracyMeters: 18.0,
    locationIncluded: true,
    deliveryStatus: "logged_cloud",
    trustedContactsNotifiedCount: 1,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sos_alerts").doc("sos_bad").set({
      ...sosBase,
      alertId: "sos_bad",
      deliveryStatus: "acknowledged_by_support",
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sos_alerts").doc("sos_01").set(sosBase)
  );
  // Authorized support can acknowledge SOS; Bob cannot read or tamper
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sos_alerts").doc("sos_01").get());
  await assertSucceeds(
    supportDb.collection("users").doc(ALICE_UID).collection("sos_alerts").doc("sos_01").update({
      deliveryStatus: "acknowledged_by_support",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable append-only audit log
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("log_01").set({
      logId: "log_01",
      userId: ALICE_UID,
      actionType: "sos_triggered",
      summary: "Member initiated SOS assistance screen",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("log_01").update({
      summary: "Tampered",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("log_01").delete()
  );

  // Verified emergency directory & official advisories: non-admin write DENIED; support write SUCCEEDS
  const verifiedEmergency = {
    countryCode: "VN",
    countryName: "Vietnam",
    policeNumber: "113",
    ambulanceNumber: "115",
    fireNumber: "114",
    touristPoliceNumber: "1800-599-920",
    spcSupportPhone: "+91-1800-572-0000",
    verificationSource: "Vietnam Ministry of Public Security / SPC Verified",
    updatedBy: ALICE_UID,
    updatedAt: ts,
  };
  await assertFails(aliceDb.collection("verified_emergencies").doc("VN").set(verifiedEmergency));
  await assertSucceeds(
    supportDb.collection("verified_emergencies").doc("VN").set({
      ...verifiedEmergency,
      updatedBy: SUPPORT_UID,
    })
  );
  await assertSucceeds(aliceDb.collection("verified_emergencies").doc("VN").get());

  // Country travel community rejects spoofing verified_support role & forbids GPS keys
  await assertFails(
    aliceDb.collection("guardian_communities").doc("VN").collection("posts").doc("p_spoof").set({
      postId: "p_spoof",
      countryCode: "VN",
      countryScope: "country:VN",
      category: "safety_update",
      senderId: ALICE_UID,
      senderName: "Aarav",
      senderRole: "verified_support",
      sourceLanguageCode: "en",
      sourceLanguageName: "English",
      originalText: "Fake support alert",
      ageAppropriateOnly: true,
      moderationStatus: "approved",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("guardian_communities").doc("VN").collection("posts").doc("p_ok").set({
      postId: "p_ok",
      countryCode: "VN",
      countryScope: "country:VN",
      category: "travel_info",
      senderId: ALICE_UID,
      senderName: "Aarav",
      senderRole: "member",
      sourceLanguageCode: "en",
      sourceLanguageName: "English",
      originalText: "Shuttle bus departs Da Nang hotel lobby at 08:30.",
      ageAppropriateOnly: true,
      moderationStatus: "approved",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Authorized support can moderate post; Bob cannot
  await assertFails(
    bobDb.collection("guardian_communities").doc("VN").collection("posts").doc("p_ok").update({
      moderationStatus: "removed",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    supportDb.collection("guardian_communities").doc("VN").collection("posts").doc("p_ok").update({
      moderationStatus: "flagged",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

