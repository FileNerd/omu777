const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_explorer";
const BOB_UID = "bob_explorer";
const MOD_UID = "mod_user";
const ADMIN_EMAIL = "mr1513spy@gmail.com";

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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user cannot read or write locations or profiles", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("locations").where("status", "==", "approved").get());
  await assertFails(unauth.collection("profiles").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("locations").doc("loc_1").set({
      name: "Test Ridge",
      slug: "test-ridge",
      description: "Historic watchtower overlooking the pine valley.",
      state: "Uttarakhand",
      district: "Almora",
      latitude: 29.5971,
      longitude: 79.6591,
      coordinatesProtected: false,
      category: "Historical ruins",
      tags: ["ridge"],
      condition: "ruined",
      accessibility: "public_access",
      safetyHazards: ["Steep slopes"],
      submittedBy: ALICE_UID,
      submittedByName: "Alice",
      status: "pending_review",
      mediaCount: 0,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Profile creation blocks self-assigned admin/moderator roles and allows explorer edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const ts = pastDate();

  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_pahad",
      fullName: "Alice",
      role: "admin",
      suspended: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_pahad",
      fullName: "Alice",
      state: "Uttarakhand",
      role: "explorer",
      suspended: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Explorer can update biography and state, cannot escalate role
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      biography: "Documenting Kumaon heritage trails.",
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      role: "moderator",
      updatedAt: pastDate(1000),
    })
  );
});

test("Email spoofing with email_verified=false cannot gain bootstrap admin privileges", async () => {
  const spoofedDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofedDb.collection("moderators").doc(ALICE_UID).set({
      userId: ALICE_UID,
      grantedBy: "spoof_uid",
      createdAt: pastDate(),
    })
  );

  const realAdminDb = testEnv.authenticatedContext("real_admin", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    realAdminDb.collection("moderators").doc(MOD_UID).set({
      userId: MOD_UID,
      grantedBy: "real_admin",
      createdAt: pastDate(),
    })
  );
});

test("Locations enforce pending/draft submission, query alignment, and moderator approval", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const modDb = testEnv.authenticatedContext(MOD_UID).firestore();
  const ts = pastDate(10000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("moderators").doc(MOD_UID).set({
      userId: MOD_UID,
      grantedBy: "real_admin",
      createdAt: ts,
    });
  });

  // Cannot create location directly as approved
  await assertFails(
    aliceDb.collection("locations").doc("loc_bad").set({
      name: "Old Dak Bungalow",
      slug: "old-dak-bungalow",
      description: "Stone rest house along an old bridal road.",
      state: "Uttarakhand",
      district: "Nainital",
      latitude: 29.3803,
      longitude: 79.4636,
      coordinatesProtected: false,
      category: "Colonial-era buildings",
      tags: ["colonial"],
      condition: "partially_abandoned",
      accessibility: "public_access",
      safetyHazards: ["Structural instability"],
      submittedBy: ALICE_UID,
      submittedByName: "Alice",
      status: "approved",
      mediaCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid pending_review submission (no @DocumentId id key)
  await assertSucceeds(
    aliceDb.collection("locations").doc("loc_1").set({
      name: "Old Dak Bungalow",
      slug: "old-dak-bungalow",
      description: "Stone rest house along an old bridal road.",
      state: "Uttarakhand",
      district: "Nainital",
      latitude: 29.3803,
      longitude: 79.4636,
      coordinatesProtected: false,
      category: "Colonial-era buildings",
      tags: ["colonial"],
      condition: "partially_abandoned",
      accessibility: "public_access",
      safetyHazards: ["Structural instability"],
      submittedBy: ALICE_UID,
      submittedByName: "Alice",
      status: "pending_review",
      mediaCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot list unfiltered locations or read Alice's pending_review location
  await assertFails(bobDb.collection("locations").get());
  await assertFails(bobDb.collection("locations").doc("loc_1").get());

  // Alice can list her own submissions
  await assertSucceeds(
    aliceDb.collection("locations").where("submittedBy", "==", ALICE_UID).get()
  );

  // Bob cannot approve loc_1
  await assertFails(
    bobDb.collection("locations").doc("loc_1").update({
      status: "approved",
      updatedAt: pastDate(1000),
    })
  );

  // Moderator approves loc_1
  await assertSucceeds(
    modDb.collection("locations").doc("loc_1").update({
      status: "approved",
      moderationNotes: "Verified coordinates and sources.",
      approvedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Now Bob can query approved locations
  await assertSucceeds(
    bobDb.collection("locations").where("status", "==", "approved").get()
  );
});

test("Saved locations are strictly isolated per user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_locations").doc("loc_1").set({
      locationId: "loc_1",
      locationName: "Old Dak Bungalow",
      collectionName: "Favorites",
      state: "Uttarakhand",
      category: "Colonial-era buildings",
      createdAt: ts,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("saved_locations").get()
  );
});

test("Community posts and replies enforce authorship and replyCount increment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("community_posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      title: "Garhwal Stone Watchtowers",
      body: "Collecting archival references on medieval stone garhis in Pauri.",
      topic: "History",
      replyCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    bobDb.collection("community_posts").doc("post_1").collection("replies").doc("rep_1").set({
      postId: "post_1",
      authorId: BOB_UID,
      authorName: "Bob",
      body: "Check the 1910 Gazetteer for Garhwal District.",
      createdAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    bobDb.collection("community_posts").doc("post_1").update({
      replyCount: 1,
      updatedAt: pastDate(1000),
    })
  );
});
