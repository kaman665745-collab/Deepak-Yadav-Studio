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

function buildUserProfilePayload(uid) {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Maya Creator",
    email: "creator@example.com",
    photoUrl: "https://example.com/avatar.png",
    preferredResolution: "1080p",
    preferredFps: 30,
    preferredTheme: "DARK_STUDIO",
    preferredLanguage: "English",
    cloudBackupEnabled: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function buildProjectPayload(uid) {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Tokyo Cyber Cut",
    aspectRatio: "9:16",
    durationMs: 15000,
    clipCount: 3,
    audioTrackCount: 1,
    textLayerCount: 2,
    resolution: "1080p",
    fps: 30,
    draftStatus: "DRAFT",
    filterPreset: "CYBER_NEON",
    templateId: "tpl_cyber_pulse",
    timelineJson: "{\"clips\":[],\"aspectRatio\":\"9:16\"}",
    createdAt: ts,
    updatedAt: ts,
  };
}

function buildAiAssetPayload(uid) {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    kind: "SCRIPT",
    prompt: "30s cinematic travel hook",
    resultText: "HOOK: Show alpine sunrise at 0-3s...",
    modelUsed: "gemini-3.8-flash",
    grounded: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write user profiles, projects, or AI assets", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(buildUserProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set(buildProjectPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("ai_assets").get()
  );
});

test("Owner can create, read, and update user profile; rejects extra fields, future timestamps, and immutable field tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(buildUserProfilePayload(ALICE_UID)));
  await assertSucceeds(profileRef.get());

  // Listing /users is always denied
  await assertFails(aliceDb.collection("users").get());

  // Partial update matching MayaFirestoreRepository.updateUserSettings
  await assertSucceeds(
    profileRef.update({
      preferredResolution: "4K",
      preferredFps: 60,
      preferredTheme: "MIDNIGHT_OLED",
      preferredLanguage: "Japanese",
      cloudBackupEnabled: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject modifying immutable createdAt
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject unexpected shadow/ghost field
  await assertFails(
    profileRef.update({
      role: "admin",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject tampered future timestamp
  const futureProfile = buildUserProfilePayload(BOB_UID);
  futureProfile.updatedAt = new Date(Date.now() + 60000);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(BOB_UID).set(futureProfile));
});

test("Owner can create, list (orderBy updatedAt), rename, update, and delete projects; rejects @DocumentId id and invalid enums", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectsCol = aliceDb.collection("users").doc(ALICE_UID).collection("projects");

  // Empty collection list succeeds (no existing() in allow list)
  await assertSucceeds(projectsCol.orderBy("updatedAt", "desc").get());

  // Create valid project matching buildVideoProjectCreateMap
  await assertSucceeds(projectsCol.doc("proj_alpha_1").set(buildProjectPayload(ALICE_UID)));

  // List query matching MayaFirestoreRepository.observeProjects
  await assertSucceeds(projectsCol.orderBy("updatedAt", "desc").get());

  // Rename partial update matching MayaFirestoreRepository.renameProject
  await assertSucceeds(
    projectsCol.doc("proj_alpha_1").update({
      title: "Tokyo Cyber Cut v2",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Full edit update matching MayaFirestoreRepository.saveProject
  await assertSucceeds(
    projectsCol.doc("proj_alpha_1").update({
      title: "Tokyo Final Export",
      aspectRatio: "16:9",
      durationMs: 22000,
      clipCount: 4,
      audioTrackCount: 2,
      textLayerCount: 3,
      resolution: "4K",
      fps: 60,
      draftStatus: "EXPORTED",
      filterPreset: "CINEMA_TEAL",
      timelineJson: "{\"clips\":[{\"id\":\"c1\"}]}",
      exportedFilePath: "/data/user/0/app/files/exports/final.mp4",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject writing @DocumentId 'id' inside payload
  await assertFails(
    projectsCol.doc("proj_with_id").set({
      id: "proj_with_id",
      ...buildProjectPayload(ALICE_UID),
    })
  );

  // Reject invalid FPS
  await assertFails(
    projectsCol.doc("proj_bad_fps").set({
      ...buildProjectPayload(ALICE_UID),
      fps: 120,
    })
  );

  // Delete succeeds
  await assertSucceeds(projectsCol.doc("proj_alpha_1").delete());
});

test("Cross-user isolation blocks Bob from reading, listing, modifying, or deleting Alice's profile, projects, and AI assets", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(buildUserProfilePayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_secret").set(buildProjectPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_assets").doc("asset_secret").set(buildAiAssetPayload(ALICE_UID))
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_secret").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_secret").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_secret").delete()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("ai_assets").doc("asset_secret").get()
  );
});

test("Owner can create, list (orderBy createdAt), and delete AI Studio assets; rejects invalid kind", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aiCol = aliceDb.collection("users").doc(ALICE_UID).collection("ai_assets");

  await assertSucceeds(aiCol.doc("asset_1").set(buildAiAssetPayload(ALICE_UID)));
  await assertSucceeds(aiCol.orderBy("createdAt", "desc").get());

  await assertFails(
    aiCol.doc("asset_bad").set({
      ...buildAiAssetPayload(ALICE_UID),
      kind: "UNKNOWN_KIND",
    })
  );

  await assertSucceeds(aiCol.doc("asset_1").delete());
});
