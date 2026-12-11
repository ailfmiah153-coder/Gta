const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_los_santosh";
const BOB_UID = "bob_los_santosh";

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

test("Unauthenticated users are blocked from all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("lobbies").where("visibility", "==", "PUBLIC").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Rogue",
      cash: 5000,
      missionsCompleted: 0,
      favoriteVehicle: "BANSHEE",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile isolation, valid create/update, and ghost-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Rousan_Player",
      cash: 15000,
      missionsCompleted: 0,
      favoriteVehicle: "BANSHEE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cash: 25000,
      missionsCompleted: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/write fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ cash: 0, updatedAt: new Date(Date.now() - 1000) }));

  // Ghost field & future timestamp fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cash: 30000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Custom missions subcollection CRUD and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("missions").doc("mission_1").set({
      userId: ALICE_UID,
      title: "Vinewood Sprint",
      briefing: "Race from Downtown to Vinewood Hills.",
      objectiveType: "RACE",
      district: "Vinewood Hills",
      startX: 0,
      startZ: 0,
      targetX: 40,
      targetZ: -210,
      rewardCash: 12000,
      timeLimitSec: 90,
      wantedStars: 2,
      vehicleType: "BANSHEE",
      aiGenerated: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // List own missions works
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("missions").get());

  // Cross-user mission access fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("missions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("missions").doc("mission_1").delete());

  // Cannot include @DocumentId `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("missions").doc("mission_2").set({
      id: "mission_2",
      userId: ALICE_UID,
      title: "Bad ID Field",
      briefing: "Should fail.",
      objectiveType: "RACE",
      district: "Downtown",
      startX: 0,
      startZ: 0,
      targetX: 50,
      targetZ: 50,
      rewardCash: 5000,
      timeLimitSec: 60,
      wantedStars: 0,
      vehicleType: "KURUMA",
      aiGenerated: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Multiplayer lobby join/leave, live player sync, and voice packet security", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Alice creates public lobby
  await assertSucceeds(
    aliceDb.collection("lobbies").doc("lobby_main").set({
      hostUid: ALICE_UID,
      name: "Los Santosh Free Mode",
      visibility: "PUBLIC",
      status: "ACTIVE",
      memberUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered lobby query succeeds; unfiltered query fails
  await assertSucceeds(bobDb.collection("lobbies").where("visibility", "==", "PUBLIC").get());
  await assertFails(bobDb.collection("lobbies").get());

  // Bob joins lobby
  await assertSucceeds(
    bobDb.collection("lobbies").doc("lobby_main").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob writes own player state; cannot spoof Alice's player doc
  await assertSucceeds(
    bobDb.collection("lobbies").doc("lobby_main").collection("players").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      publicLobby: true,
      x: 12.5,
      y: 0.0,
      z: -34.0,
      yaw: 1.2,
      speed: 24.5,
      inVehicle: true,
      vehicleType: "BUZZARD",
      wantedStars: 1,
      talking: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    bobDb.collection("lobbies").doc("lobby_main").collection("players").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Spoof",
      publicLobby: true,
      x: 0,
      y: 0,
      z: 0,
      yaw: 0,
      speed: 0,
      inVehicle: false,
      vehicleType: "BANSHEE",
      wantedStars: 0,
      talking: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Query aligned with rules succeeds; unfiltered players list fails
  await assertSucceeds(
    aliceDb.collection("lobbies").doc("lobby_main").collection("players").where("publicLobby", "==", true).get()
  );
  await assertFails(
    aliceDb.collection("lobbies").doc("lobby_main").collection("players").get()
  );

  // Voice packet create succeeds and is immutable
  await assertSucceeds(
    bobDb.collection("lobbies").doc("lobby_main").collection("voice_comms").doc("pkt_1").set({
      userId: BOB_UID,
      senderName: "Bob",
      publicLobby: true,
      audioBase64: "AAAA////BBBBCCCC",
      sampleRate: 8000,
      durationMs: 1200,
      posX: 12.5,
      posZ: -34.0,
      createdAt: now,
    })
  );
  await assertFails(
    bobDb.collection("lobbies").doc("lobby_main").collection("voice_comms").doc("pkt_1").update({
      senderName: "Edited",
    })
  );
  await assertSucceeds(
    aliceDb.collection("lobbies").doc("lobby_main").collection("voice_comms").where("publicLobby", "==", true).get()
  );
});
