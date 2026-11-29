const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    unauthDb
      .collection("shared_templates")
      .where("publicVisible", "==", true)
      .get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      subscriptionTier: "FREE",
      cloudProjectsCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("UserProfile: owner create/read/update succeeds; cross-user and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Gumah Alajaj",
      email: "gumah@example.com",
      subscriptionTier: "FREE",
      cloudProjectsCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserving createdAt & userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Gumah Studio",
      cloudProjectsCount: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user PII read denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Shadow/ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      subscriptionTier: "FREE",
      cloudProjectsCount: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("CloudProject: owner & collaborator access, empty list succeeds, cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Empty subcollection list succeeds without existing() error
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set({
        userId: ALICE_UID,
        title: "Cinematic Reel",
        projectType: "VIDEO",
        aspectRatio: "9:16",
        durationMs: 15000,
        timelineJson: "{\"clips\":[]}",
        colorPresetName: "Teal and Orange",
        collaboratorUids: [BOB_UID],
        createdAt: created,
        updatedAt: created,
      })
  );

  // Collaborator can read & update allowed timeline fields
  await assertSucceeds(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .get()
  );
  await assertSucceeds(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .update({
        timelineJson: "{\"clips\":[{\"id\":\"c1\"}]}",
        durationMs: 18000,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Collaborator cannot rename or delete owner's project
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .update({
        title: "Hijacked",
        updatedAt: new Date(Date.now() - 500),
      })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .delete()
  );

  // Reject @DocumentId `id` field injection on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_2")
      .set({
        id: "proj_2",
        userId: ALICE_UID,
        title: "Bad Payload",
        projectType: "VIDEO",
        aspectRatio: "16:9",
        durationMs: 1000,
        timelineJson: "{}",
        collaboratorUids: [],
        createdAt: created,
        updatedAt: created,
      })
  );
});

test("CloudExportRecord: immutable log create & list work; update fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("exports")
      .doc("exp_1")
      .set({
        userId: ALICE_UID,
        projectTitle: "Quran Surah Al-Mulk",
        resolution: "1080p",
        fps: 60,
        codec: "H.264",
        fileSizeBytes: 12450000,
        shareCode: "MIDAD-991",
        createdAt: created,
      })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("exports")
      .doc("exp_1")
      .update({ resolution: "8K" })
  );
});

test("SharedTemplate: filtered query succeeds; unfiltered query fails; download increment works", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("shared_templates").doc("tpl_1").set({
      ownerId: ALICE_UID,
      authorName: "Alice",
      title: "Golden Kaaba Reel",
      category: "Quran",
      description: "9:16 golden calligraphy template",
      aspectRatio: "9:16",
      templatePayloadJson: "{\"theme\":\"gold\"}",
      publicVisible: true,
      downloadsCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("shared_templates").doc("tpl_private").set({
      ownerId: ALICE_UID,
      authorName: "Alice",
      title: "Private Draft",
      category: "Cinematic",
      description: "Internal",
      aspectRatio: "16:9",
      templatePayloadJson: "{\"theme\":\"dark\"}",
      publicVisible: false,
      downloadsCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered queries matching rules succeed
  await assertSucceeds(
    bobDb
      .collection("shared_templates")
      .where("publicVisible", "==", true)
      .get()
  );
  await assertSucceeds(
    aliceDb
      .collection("shared_templates")
      .where("ownerId", "==", ALICE_UID)
      .get()
  );

  // Unfiltered list query denied
  await assertFails(bobDb.collection("shared_templates").get());

  // Bob cannot read Alice's private template
  await assertFails(bobDb.collection("shared_templates").doc("tpl_private").get());

  // Bob can increment public template download count by 1
  await assertSucceeds(
    bobDb.collection("shared_templates").doc("tpl_1").update({
      downloadsCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot alter public template title
  await assertFails(
    bobDb.collection("shared_templates").doc("tpl_1").update({
      title: "Vandalized",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
