const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_rc_123";
const BOB_UID = "bob_rc_456";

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

test("Unauthenticated users cannot read or write profile, memory, or sessions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/profile`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/profile/settings`).set({
      userId: ALICE_UID,
      displayName: "Alice",
      selectedCharacterId: "ananya",
      selectedRoomId: "study_room",
      languageCode: "en-US",
      graphicsQuality: "HIGH",
      outfitMode: "PROFESSIONAL",
      routineSimulationEnabled: true,
      createdAt: now,
    })
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/sessions`).get());
});

test("Authenticated owner: Kotlin profile create & partial update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const profileRef = aliceDb.doc(`users/${ALICE_UID}/profile/settings`);

  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      displayName: "Alice",
      selectedCharacterId: "ananya",
      selectedRoomId: "study_room",
      languageCode: "en-US",
      graphicsQuality: "HIGH",
      outfitMode: "PROFESSIONAL",
      hairstyleId: "layered_bob",
      hairColorHex: "#1E1B18",
      eyeColorHex: "#3B281E",
      voiceStyle: "warm_mentor",
      speakingSpeed: 1.0,
      gestureIntensity: 1.0,
      expressionIntensity: 0.9,
      routineSimulationEnabled: true,
      slowMotionEnabled: false,
      fixedCameraEnabled: false,
      cameraPreset: "MEDIUM_SHOT",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    profileRef.update({
      selectedCharacterId: "sarah",
      languageCode: "mr-IN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/profile/shadow`).set({
      userId: ALICE_UID,
      displayName: "Alice",
      selectedCharacterId: "ananya",
      selectedRoomId: "study_room",
      languageCode: "en-US",
      graphicsQuality: "HIGH",
      outfitMode: "PROFESSIONAL",
      routineSimulationEnabled: true,
      isAdmin: true,
      createdAt: created,
    })
  );
});

test("Authenticated owner: character memory CRUD, reset, and session logging obey rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/characterMemories/ananya`).set({
      userId: ALICE_UID,
      characterId: "ananya",
      summary: "Practiced STAR interview answers with balanced pacing.",
      recentTopics: ["Interview confidence", "Open-palm framing"],
      preferredLanguage: "en-US",
      interactionCount: 3,
      lastRoomId: "interview_room",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/characterMemories/ananya`).delete()
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/sessions/session_1`).set({
      userId: ALICE_UID,
      characterId: "kavya",
      mode: "INTERVIEW",
      environmentId: "interview_room",
      languageCode: "hi-IN",
      title: "Technical Interview Drill",
      overallScore: 88,
      clarityScore: 90,
      postureScore: 86,
      eyeOrientationScore: 87,
      gestureScore: 89,
      feedbackSummary: "Steady shoulder alignment and concise answers.",
      turnsCount: 6,
      cameraPracticeUsed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject @DocumentId `id` leakage & out-of-range score
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/sessions/session_bad`).set({
      id: "session_bad",
      userId: ALICE_UID,
      characterId: "kavya",
      mode: "INTERVIEW",
      environmentId: "interview_room",
      languageCode: "en-US",
      title: "Invalid",
      overallScore: 105,
      feedbackSummary: "Bad score",
      turnsCount: 1,
      createdAt: created,
    })
  );
});

test("Cross-user isolation blocks Bob from reading or writing Alice's Academy records", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${ALICE_UID}/profile/settings`).set({
      userId: ALICE_UID,
      displayName: "Alice",
      selectedCharacterId: "ananya",
      selectedRoomId: "study_room",
      languageCode: "en-US",
      graphicsQuality: "HIGH",
      outfitMode: "PROFESSIONAL",
      routineSimulationEnabled: true,
      createdAt: new Date(Date.now() - 10000),
      updatedAt: new Date(Date.now() - 10000),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.doc(`users/${ALICE_UID}/profile/settings`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/sessions`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/characterMemories/ananya`).delete()
  );
});
