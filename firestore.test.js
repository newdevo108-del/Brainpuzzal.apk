const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_player_01";
const BOB_UID = "bob_player_02";
const ADMIN_UID = "admin_user_01";
const ADMIN_EMAIL = "sk853649@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    displayName: "Puzzle Player",
    email: `${uid}@example.com`,
    currentLevel: 1,
    totalScore: 0,
    puzzlesSolved: 0,
    hintsRemaining: 5,
    avatarColorIndex: 0,
    completedDailyDates: [],
    completedWeeklyIds: [],
    unlockedAchievements: [],
    banned: false,
    adsRemoved: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validLeaderboardPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    displayName: "Puzzle Player",
    avatarColorIndex: 0,
    currentLevel: 1,
    totalScore: 150,
    puzzlesSolved: 1,
    visible: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validChallengePayload(adminUid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    title: "Weekly Arrow Sprint",
    challengeType: "WEEKLY",
    dateKey: "2026-W50",
    difficulty: "HARD",
    gridSize: 7,
    seed: 202650,
    rewardPoints: 500,
    active: true,
    createdBy: adminUid,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validAppConfigPayload(adminUid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    adsEnabled: true,
    gameDifficulty: "EXPERT",
    announcementTitle: "Holiday Tournament",
    announcementBody: "Complete daily puzzles to earn the December trophy!",
    announcementActive: true,
    maintenanceMode: false,
    updatedBy: adminUid,
    updatedAt: now,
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

test("Unauthenticated users can read public visible leaderboard only; cannot write or access private collections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("leaderboard")
      .doc(ALICE_UID)
      .set(validLeaderboardPayload(ALICE_UID, { visible: true }));
    await ctx
      .firestore()
      .collection("leaderboard")
      .doc(BOB_UID)
      .set(validLeaderboardPayload(BOB_UID, { visible: false }));
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  // Public non-PII visible leaderboard is readable without login
  await assertSucceeds(
    unauthDb.collection("leaderboard").where("visible", "==", true).get()
  );
  // Hidden/banned leaderboard entry & unfiltered leaderboard query must fail
  await assertFails(unauthDb.collection("leaderboard").doc(BOB_UID).get());
  await assertFails(unauthDb.collection("leaderboard").get());
  // Writes to leaderboard without login must fail
  await assertFails(
    unauthDb
      .collection("leaderboard")
      .doc("guest_spoof")
      .set(validLeaderboardPayload("guest_spoof"))
  );
  // Private user profiles remain strictly blocked without login
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID))
  );
  // Active challenges & global app_config are public non-PII read-only, while unfiltered/writes fail
  await assertSucceeds(
    unauthDb.collection("challenges").where("active", "==", true).get()
  );
  await assertFails(unauthDb.collection("challenges").get());
  await assertSucceeds(unauthDb.collection("app_config").doc("global").get());
  await assertFails(
    unauthDb.collection("app_config").doc("global").set(validAppConfigPayload("guest"))
  );
});

test("User profile: owner can create/update own profile; shadow fields, self-ban, and cross-user PII reads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create mirroring Kotlin repository
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID))
  );

  // Valid partial update mirroring Kotlin progress save
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currentLevel: 2,
      totalScore: 250,
      puzzlesSolved: 1,
      completedDailyDates: ["2026-12-14"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost/shadow field on create
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .set({ ...validUserPayload(BOB_UID), isAdmin: true })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject future timestamp tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalScore: 999,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject PII cross-user read and list
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Leaderboard: authenticated users can query visible=true; unfiltered query and spoofing fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("leaderboard")
      .doc(ALICE_UID)
      .set(validLeaderboardPayload(ALICE_UID, { totalScore: 500 }))
  );
  await assertSucceeds(
    bobDb
      .collection("leaderboard")
      .doc(BOB_UID)
      .set(validLeaderboardPayload(BOB_UID, { totalScore: 800 }))
  );

  // Filtered Kotlin query matches rules
  await assertSucceeds(
    aliceDb.collection("leaderboard").where("visible", "==", true).get()
  );

  // Unfiltered query must fail
  await assertFails(aliceDb.collection("leaderboard").get());

  // Cross-user leaderboard modification must fail
  await assertFails(
    aliceDb.collection("leaderboard").doc(BOB_UID).update({
      totalScore: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Admin security: verified admin email can manage users, challenges, and app_config; unverified spoofed email fails", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .set(validUserPayload(ALICE_UID));
    await ctx
      .firestore()
      .collection("leaderboard")
      .doc(ALICE_UID)
      .set(validLeaderboardPayload(ALICE_UID));
  });

  // Spoofed admin email with email_verified: false MUST fail
  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofedAdminDb.collection("users").get());
  await assertFails(
    spoofedAdminDb
      .collection("challenges")
      .doc("chal_1")
      .set(validChallengePayload("spoof_uid"))
  );

  // Verified admin succeeds across all admin controls
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      banned: true,
      totalScore: 999,
      currentLevel: 10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("leaderboard").doc(ALICE_UID).update({
      visible: false,
      totalScore: 999,
      currentLevel: 10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    adminDb
      .collection("challenges")
      .doc("weekly_2026_w50")
      .set(validChallengePayload(ADMIN_UID, { difficulty: "EXPERT" }))
  );
  await assertSucceeds(
    adminDb
      .collection("app_config")
      .doc("global")
      .set(validAppConfigPayload(ADMIN_UID, { gameDifficulty: "MASTER" }))
  );
  // Invalid gameDifficulty value must fail even for Admin
  await assertFails(
    adminDb
      .collection("app_config")
      .doc("global")
      .update({ gameDifficulty: "INVALID_TIER", updatedBy: ADMIN_UID, updatedAt: new Date(Date.now() - 500) })
  );

  // Regular player can read active challenges & global app_config, but cannot write them
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(
    bobDb.collection("challenges").where("active", "==", true).get()
  );
  await assertSucceeds(bobDb.collection("app_config").doc("global").get());
  await assertFails(
    bobDb
      .collection("challenges")
      .doc("bob_chal")
      .set(validChallengePayload(BOB_UID))
  );
  await assertFails(
    bobDb
      .collection("app_config")
      .doc("global")
      .update({ adsEnabled: false, updatedBy: BOB_UID, updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Guest players: high-entropy guest can sync non-PII record; listing/banning/deleting are Admin-only", async () => {
  const GUEST_ID = "guest_a8k3m9p2q7x4w1z6";
  const now = new Date(Date.now() - 5000);
  const validGuestPayload = {
    guestId: GUEST_ID,
    displayName: "Guest-K7M4P",
    avatarColorIndex: 2,
    currentLevel: 1,
    totalScore: 0,
    puzzlesSolved: 0,
    banned: false,
    createdAt: now,
    updatedAt: now,
  };

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  // Guest can create and update own high-entropy non-PII record
  await assertSucceeds(
    unauthDb.collection("guest_players").doc(GUEST_ID).set(validGuestPayload)
  );
  await assertSucceeds(
    unauthDb.collection("guest_players").doc(GUEST_ID).update({
      currentLevel: 3,
      totalScore: 420,
      puzzlesSolved: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Guest cannot create with weak/short ID, shadow fields, or banned=true
  await assertFails(
    unauthDb.collection("guest_players").doc("guest_short").set({
      ...validGuestPayload,
      guestId: "guest_short",
    })
  );
  await assertFails(
    unauthDb.collection("guest_players").doc("guest_b1c2d3e4f5g6h7i8").set({
      ...validGuestPayload,
      guestId: "guest_b1c2d3e4f5g6h7i8",
      banned: true,
    })
  );
  await assertFails(
    unauthDb.collection("guest_players").doc("guest_c1d2e3f4g5h6i7j8").set({
      ...validGuestPayload,
      guestId: "guest_c1d2e3f4g5h6i7j8",
      email: "pii@example.com",
    })
  );

  // Unauthenticated and non-admin users CANNOT list or delete guest players
  await assertFails(unauthDb.collection("guest_players").get());
  await assertFails(bobDb.collection("guest_players").get());
  await assertFails(unauthDb.collection("guest_players").doc(GUEST_ID).delete());
  await assertFails(bobDb.collection("guest_players").doc(GUEST_ID).delete());

  // Verified Admin CAN list, edit, ban, and delete guest players
  await assertSucceeds(adminDb.collection("guest_players").get());
  await assertSucceeds(
    adminDb.collection("guest_players").doc(GUEST_ID).update({
      currentLevel: 10,
      totalScore: 2500,
      banned: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Banned guest can no longer update their record
  await assertFails(
    unauthDb.collection("guest_players").doc(GUEST_ID).update({
      totalScore: 9999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(adminDb.collection("guest_players").doc(GUEST_ID).delete());
});
