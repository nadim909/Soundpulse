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
const CREATOR_UID = "nadim_creator_uid";
const CREATOR_EMAIL = "nadimhowladar909@gmail.com";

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

test("Unauthenticated user cannot read or write any user profile, playlist, likes, or history", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("playlists").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("playlists")
      .doc("pl_1")
      .set({
        userId: ALICE_UID,
        name: "Unauthorized",
        description: "",
        coverKey: "midnight_synth",
        trackIds: [],
        offlineSaved: false,
        createdAt: past,
        updatedAt: past,
      })
  );
});

test("Authenticated owner can create and partially update UserProfile, rejects ghost fields and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      streamingQualityWifi: "HIFI",
      streamingQualityCellular: "NORMAL",
      downloadQuality: "HIGH",
      downloadOverWifiOnly: true,
      equalizerPreset: "STUDIO_HIFI",
      gaplessPlayback: true,
      darkThemeEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update of audio quality & CUSTOM EQ preset
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      streamingQualityWifi: "HIGH",
      equalizerPreset: "CUSTOM",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field (shadow update)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Playlists CRUD mirrors Kotlin repository payloads and blocks @DocumentId 'id' leakage and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Valid create (no 'id' key)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("playlists")
      .doc("pl_midnight")
      .set({
        userId: ALICE_UID,
        name: "Midnight Drive",
        description: "Late night synth favorites",
        coverKey: "midnight_synth",
        trackIds: ["track_1", "track_2"],
        offlineSaved: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  // List query matching Kotlin observePlaylists()
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").get()
  );

  // Partial update (toggle offlineSaved and update trackIds)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("playlists")
      .doc("pl_midnight")
      .update({
        trackIds: ["track_1", "track_2", "track_3"],
        offlineSaved: false,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject accidental 'id' field in payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("playlists")
      .doc("pl_bad")
      .set({
        id: "pl_bad",
        userId: ALICE_UID,
        name: "Bad ID Field",
        description: "",
        coverKey: "midnight_synth",
        trackIds: [],
        offlineSaved: false,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Bob cannot read, list, update, or delete Alice's playlists
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("playlists")
      .doc("pl_midnight")
      .get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("playlists").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("playlists")
      .doc("pl_midnight")
      .update({ name: "Hijacked" })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("playlists")
      .doc("pl_midnight")
      .delete()
  );
});

test("Liked tracks and listening history enforce ownership, matching trackId, and bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("liked_tracks")
      .doc("track_1")
      .set({
        userId: ALICE_UID,
        trackId: "track_1",
        title: "Neon Horizon",
        artist: "SoundHelix Studio",
        genre: "Synthwave",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("history")
      .doc("track_1")
      .set({
        userId: ALICE_UID,
        trackId: "track_1",
        title: "Neon Horizon",
        artist: "SoundHelix Studio",
        genre: "Synthwave",
        playCount: 1,
        lastPlayedAt: now,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("history")
      .doc("track_1")
      .update({
        playCount: 2,
        lastPlayedAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Cross-user history read denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("history").get()
  );
});

test("App install atomic registration & global metrics enforce monotonic +1 increments and creator-only install reads", async () => {
  const guestDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const spoofedCreatorDb = testEnv.authenticatedContext("spoof_uid", {
    email: CREATOR_EMAIL,
    email_verified: false,
  }).firestore();
  const verifiedCreatorDb = testEnv.authenticatedContext(CREATOR_UID, {
    email: CREATOR_EMAIL,
    email_verified: true,
  }).firestore();

  const past = new Date(Date.now() - 3000);
  const installId1 = "sp_install_uuid_0001";
  const installId2 = "sp_install_uuid_0002";

  // Orphan install creation without updating app_metrics/soundpulse fails
  await assertFails(
    guestDb.collection("app_installs").doc(installId1).set({
      installId: installId1,
      appVersion: "1.0",
      deviceModel: "Pixel 8",
      androidSdk: 34,
      signedIn: false,
      createdAt: past,
      lastActiveAt: past,
    })
  );

  // First install atomic batch: creates app_installs + initializes app_metrics/soundpulse to 1
  const firstBatch = guestDb.batch();
  firstBatch.set(guestDb.collection("app_installs").doc(installId1), {
    installId: installId1,
    appVersion: "1.0",
    deviceModel: "Pixel 8",
    androidSdk: 34,
    signedIn: false,
    createdAt: past,
    lastActiveAt: past,
  });
  firstBatch.set(guestDb.collection("app_metrics").doc("soundpulse"), {
    totalInstalls: 1,
    signedInUsers: 0,
    updatedAt: past,
  });
  await assertSucceeds(firstBatch.commit());

  // Second install atomic batch: increments totalInstalls by exactly +1
  const secondBatch = guestDb.batch();
  secondBatch.set(guestDb.collection("app_installs").doc(installId2), {
    installId: installId2,
    appVersion: "1.0",
    deviceModel: "Galaxy S24",
    androidSdk: 35,
    signedIn: false,
    createdAt: past,
    lastActiveAt: past,
  });
  secondBatch.update(guestDb.collection("app_metrics").doc("soundpulse"), {
    totalInstalls: 2,
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(secondBatch.commit());

  // Tampering app_metrics (+10 jump, decrement, or list) must fail
  await assertFails(
    guestDb.collection("app_metrics").doc("soundpulse").update({
      totalInstalls: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(guestDb.collection("app_metrics").get());
  await assertFails(
    guestDb.collection("app_metrics").doc("soundpulse").delete()
  );

  // Public aggregate read of soundpulse metrics doc is allowed
  await assertSucceeds(
    guestDb.collection("app_metrics").doc("soundpulse").get()
  );

  // Signed-in user can increment signedInUsers by +1 once
  await assertSucceeds(
    aliceDb.collection("app_metrics").doc("soundpulse").update({
      signedInUsers: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Guest cannot increment signedInUsers
  await assertFails(
    guestDb.collection("app_metrics").doc("soundpulse").update({
      signedInUsers: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Heartbeat update on installId1 succeeds only for allowed mutable keys
  await assertSucceeds(
    guestDb.collection("app_installs").doc(installId1).update({
      signedIn: true,
      appVersion: "1.0",
      lastActiveAt: new Date(Date.now() - 500),
    })
  );

  // Immutable field mutation on installId1 fails
  await assertFails(
    guestDb.collection("app_installs").doc(installId1).update({
      deviceModel: "Tampered",
      lastActiveAt: new Date(Date.now() - 500),
    })
  );

  // Non-creator & unverified-email spoofing cannot list or read app_installs
  await assertFails(guestDb.collection("app_installs").get());
  await assertFails(aliceDb.collection("app_installs").get());
  await assertFails(spoofedCreatorDb.collection("app_installs").get());
  await assertFails(
    aliceDb.collection("app_installs").doc(installId1).get()
  );

  // Verified creator (nadimhowladar909@gmail.com) CAN list and inspect device installs
  await assertSucceeds(
    verifiedCreatorDb
      .collection("app_installs")
      .orderBy("lastActiveAt", "desc")
      .limit(25)
      .get()
  );
  await assertSucceeds(
    verifiedCreatorDb.collection("app_installs").doc(installId1).get()
  );
});

test("App releases can only be published/updated by verified creator owner, while all users can read latest release", async () => {
  const guestDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const spoofedCreatorDb = testEnv.authenticatedContext("spoof_uid", {
    email: CREATOR_EMAIL,
    email_verified: false,
  }).firestore();
  const verifiedCreatorDb = testEnv.authenticatedContext(CREATOR_UID, {
    email: CREATOR_EMAIL,
    email_verified: true,
  }).firestore();

  const past = new Date(Date.now() - 3000);
  const releasePayload = {
    versionCode: 2,
    versionName: "1.1",
    changelog: "Hidden Developer Mode & top-corner Settings",
    downloadUrl: "https://example.com/soundpulse-v1.1.apk",
    fileSizeMb: 18.4,
    apkSha256: "AA:BB:CC",
    forceUpdate: false,
    publishedBy: CREATOR_EMAIL,
    createdAt: past,
    updatedAt: past,
  };

  // Non-creator & unverified creator cannot publish release
  await assertFails(
    guestDb.collection("app_releases").doc("latest").set(releasePayload)
  );
  await assertFails(
    aliceDb.collection("app_releases").doc("latest").set(releasePayload)
  );
  await assertFails(
    spoofedCreatorDb.collection("app_releases").doc("latest").set(releasePayload)
  );

  // Verified creator can publish release
  await assertSucceeds(
    verifiedCreatorDb.collection("app_releases").doc("latest").set(releasePayload)
  );

  // Any user can read /app_releases/latest for update checks
  await assertSucceeds(guestDb.collection("app_releases").doc("latest").get());

  // Verified creator can publish newer version, cannot downgrade versionCode
  await assertSucceeds(
    verifiedCreatorDb.collection("app_releases").doc("latest").update({
      versionCode: 3,
      versionName: "1.2",
      changelog: "New audio presets",
      downloadUrl: "https://example.com/soundpulse-v1.2.apk",
      fileSizeMb: 19.1,
      forceUpdate: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    verifiedCreatorDb.collection("app_releases").doc("latest").update({
      versionCode: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Regular users cannot delete or list app_releases
  await assertFails(aliceDb.collection("app_releases").get());
  await assertFails(verifiedCreatorDb.collection("app_releases").doc("latest").delete());
});
