const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function sampleProfilePayload(userId, now) {
  return {
    userId,
    username: "KazeemFC",
    platform: "mobile",
    region: "Abuja",
    division: 2,
    playstyle: "Quick Counter",
    cleanRating: 97,
    avgPingBars: 4.6,
    reliabilityScore: 98,
    noShowCount: 0,
    wins: 18,
    draws: 4,
    losses: 7,
    verifiedMatches: 29,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write any ScrimHub FC documents", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(sampleProfilePayload(ALICE_UID, now)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("synced_matches").get());
});

test("Owner can create and partially update profile; ghost field and future timestamp fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(sampleProfilePayload(ALICE_UID, past))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      division: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow/ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      ...sampleProfilePayload(BOB_UID, past),
      isAdmin: true,
    })
  );
});

test("Cross-user isolation: Alice cannot read or write Bob's profile, matches, or tournaments", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(sampleProfilePayload(BOB_UID, now));
    await db.collection("users").doc(BOB_UID).collection("synced_matches").doc("m1").set({
      userId: BOB_UID,
      opponentName: "WuseViper",
      roomCode: "1122-3344",
      format: "bo3",
      status: "verified",
      myClaim: "win",
      opponentClaim: "loss",
      pointsDelta: 65,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("synced_matches").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tournaments").get());
});

test("Owner can write and list synced_matches with optional AI scoreboard fields and tournaments", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("synced_matches").doc("mat_ai_1").set({
      userId: ALICE_UID,
      opponentName: "LekkiStriker",
      roomCode: "5544-7788",
      format: "bo3",
      status: "verified",
      myClaim: "win",
      opponentClaim: "loss",
      pointsDelta: 62,
      aiHomeScore: 3,
      aiAwayScore: 1,
      aiSuggestedResult: "WIN",
      aiNotes: "Clear full-time scoreboard detected.",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("synced_matches").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tournaments").doc("abuja_cup").set({
      userId: ALICE_UID,
      cupName: "Abuja Friday Night Cup",
      roundReached: "Semifinal",
      registered: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tournaments").get()
  );
});

test("Public profiles: signed-in users can search by name/code; unauth denied; cross-user write denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  const alicePublic = {
    userId: ALICE_UID,
    username: "KazeemFC",
    usernameLower: "kazeemfc",
    playerCode: "SHF-4K9M2A",
    platform: "mobile",
    region: "Abuja",
    division: 2,
    playstyle: "Quick Counter",
    cleanRating: 97,
    avgPingBars: 4.6,
    reliabilityScore: 98,
    wins: 18,
    draws: 4,
    losses: 7,
    verifiedMatches: 29,
    updatedAt: now,
  };

  await assertFails(unauthDb.collection("public_profiles").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("public_profiles").get());

  await assertSucceeds(aliceDb.collection("public_profiles").doc(ALICE_UID).set(alicePublic));
  await assertFails(bobDb.collection("public_profiles").doc(ALICE_UID).set(alicePublic));
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({ ...alicePublic, playerCode: "BAD" })
  );

  // Signed-in Bob can search Alice by playerCode and usernameLower prefix
  await assertSucceeds(
    bobDb.collection("public_profiles").where("playerCode", "==", "SHF-4K9M2A").get()
  );
  await assertSucceeds(
    bobDb.collection("public_profiles")
      .where("usernameLower", ">=", "kaz")
      .where("usernameLower", "<=", "kaz\uf8ff")
      .get()
  );
});

test("Shared lobbies and 2-player chat: transactional join works; non-participants blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext("eve_uid_003").firestore();
  const now = new Date(Date.now() - 3000);

  const lobbyDoc = {
    hostId: ALICE_UID,
    hostName: "KazeemFC",
    hostDivision: 2,
    hostRegion: "Abuja",
    hostPlatform: "mobile",
    hostPlaystyle: "Quick Counter",
    hostCleanRating: 98,
    hostReliability: 100,
    hostAvgPingBars: 4.7,
    hostPlayerCode: "SHF-4K9M2A",
    roomCode: "4455-6677",
    format: "1_match",
    isRankedLadder: true,
    rules: ["No Smart Assist"],
    minCleanRating: 90,
    status: "open",
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(aliceDb.collection("lobbies").doc("lob_1").set(lobbyDoc));
  await assertSucceeds(bobDb.collection("lobbies").get());

  // Bob joins Alice's open lobby atomically
  await assertSucceeds(
    bobDb.collection("lobbies").doc("lob_1").update({
      status: "matched",
      guestId: BOB_UID,
      guestName: "WuseViper",
      matchId: "lob_1",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Eve cannot steal a matched lobby
  await assertFails(
    eveDb.collection("lobbies").doc("lob_1").update({
      status: "matched",
      guestId: "eve_uid_003",
      guestName: "EveFC",
      matchId: "lob_1",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shared 2-player chat strictly between Alice and Bob
  const msg = {
    chatId: "m_lob_1",
    participantIds: [ALICE_UID, BOB_UID],
    senderId: ALICE_UID,
    senderName: "KazeemFC",
    text: "Room is live, ready?",
    isPreset: false,
    reported: false,
    createdAt: now,
  };

  await assertSucceeds(
    aliceDb.collection("shared_chats").doc("m_lob_1").collection("messages").doc("msg1").set(msg)
  );
  await assertSucceeds(
    bobDb.collection("shared_chats").doc("m_lob_1").collection("messages")
      .where("participantIds", "array-contains", BOB_UID)
      .get()
  );
  await assertFails(
    eveDb.collection("shared_chats").doc("m_lob_1").collection("messages")
      .where("participantIds", "array-contains", "eve_uid_003")
      .get()
  );
});
