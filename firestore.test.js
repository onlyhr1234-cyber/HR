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
const CHARLIE_UID = "charlie_uid_789";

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

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated users are blocked from all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("public_profiles").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("videos").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("conversations").where("participantIds", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("Private user PII isolation: owner can read/write, other user cannot", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "spoof@gmail.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Public profiles: owner can create/update without ghost fields; queries require visibility filter", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice.hr",
      displayName: "Alice",
      bio: "Short-form creator",
      avatarPreset: "crimson",
      visibility: "public",
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Update username & bio cleanly
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      username: "alice_studio",
      bio: "Updated bio",
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field / role spoofing
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject cross-user profile modification
  await assertFails(
    bobDb.collection("public_profiles").doc(ALICE_UID).update({
      bio: "Hacked",
      updatedAt: pastDate(500),
    })
  );

  // Filtered query succeeds, unfiltered fails
  await assertSucceeds(
    bobDb.collection("public_profiles").where("visibility", "==", "public").get()
  );
  await assertFails(bobDb.collection("public_profiles").get());
});

test("Video posts, likes, and comments enforce ownership, schema bounds, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Alice creates a video post (no @DocumentId 'id' field)
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_1").set({
      authorId: ALICE_UID,
      authorUsername: "alice.hr",
      authorDisplayName: "Alice",
      authorAvatarPreset: "crimson",
      caption: "Neon night walk #hr",
      templateId: "neon_pulse",
      templateTitle: "Neon Pulse",
      headlineOverlay: "NIGHT WALK",
      accentColorHex: "#FF385C",
      posterPreset: "kinetic",
      soundtrackTitle: "Midnight Synth 124 BPM",
      durationSec: 15,
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("videos").doc("vid_future").set({
      authorId: ALICE_UID,
      authorUsername: "alice.hr",
      authorDisplayName: "Alice",
      authorAvatarPreset: "crimson",
      caption: "Future post",
      templateId: "neon_pulse",
      templateTitle: "Neon Pulse",
      headlineOverlay: "TEST",
      accentColorHex: "#FF385C",
      posterPreset: "kinetic",
      soundtrackTitle: "Synth",
      durationSec: 15,
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject ID field in payload
  await assertFails(
    aliceDb.collection("videos").doc("vid_id_trap").set({
      id: "vid_id_trap",
      authorId: ALICE_UID,
      authorUsername: "alice.hr",
      authorDisplayName: "Alice",
      authorAvatarPreset: "crimson",
      caption: "Bad id field",
      templateId: "neon_pulse",
      templateTitle: "Neon Pulse",
      headlineOverlay: "TEST",
      accentColorHex: "#FF385C",
      posterPreset: "kinetic",
      soundtrackTitle: "Synth",
      durationSec: 15,
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob reads public feed with visibility filter
  await assertSucceeds(bobDb.collection("videos").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("videos").get());

  // Bob likes vid_1 (+1) and adds liked_videos marker
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("liked_videos").doc("vid_1").set({
      userId: BOB_UID,
      videoId: "vid_1",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("videos").doc("vid_1").update({
      likesCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot edit Alice's caption or jump likesCount by +100
  await assertFails(
    bobDb.collection("videos").doc("vid_1").update({
      caption: "Hijacked",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("videos").doc("vid_1").update({
      likesCount: 100,
      updatedAt: pastDate(500),
    })
  );

  // Bob posts a comment and increments commentsCount
  await assertSucceeds(
    bobDb.collection("videos").doc("vid_1").collection("comments").doc("c_1").set({
      videoId: "vid_1",
      authorId: BOB_UID,
      authorUsername: "bob.dev",
      authorAvatarPreset: "cyan",
      text: "Amazing transitions!",
      createdAt: pastDate(800),
    })
  );
  await assertSucceeds(
    bobDb.collection("videos").doc("vid_1").collection("comments").where("videoId", "==", "vid_1").get()
  );
  await assertSucceeds(
    bobDb.collection("videos").doc("vid_1").update({
      commentsCount: 1,
      updatedAt: pastDate(800),
    })
  );

  // Bob cannot delete Alice's video
  await assertFails(bobDb.collection("videos").doc("vid_1").delete());
});

test("Real-time DMs: participants can chat privately; third parties are strictly blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const convoId = `${ALICE_UID}_${BOB_UID}`;
  const ts = pastDate(3000);

  // Alice starts a conversation with Bob
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convoId).set({
      participantIds: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantUsernames: { [ALICE_UID]: "alice.hr", [BOB_UID]: "bob.dev" },
      lastMessageText: "Hey Bob, loved your reel!",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice sends a message
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convoId).collection("messages").doc("msg_1").set({
      conversationId: convoId,
      senderId: ALICE_UID,
      participantIds: [ALICE_UID, BOB_UID],
      text: "Hey Bob, loved your reel!",
      createdAt: ts,
    })
  );

  // Bob lists his conversations and messages cleanly using array-contains
  await assertSucceeds(
    bobDb.collection("conversations").where("participantIds", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convoId).collection("messages").where("participantIds", "array-contains", BOB_UID).get()
  );

  // Bob replies and updates conversation preview
  await assertSucceeds(
    bobDb.collection("conversations").doc(convoId).collection("messages").doc("msg_2").set({
      conversationId: convoId,
      senderId: BOB_UID,
      participantIds: [ALICE_UID, BOB_UID],
      text: "Thanks Alice! Which template did you use?",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convoId).update({
      lastMessageText: "Thanks Alice! Which template did you use?",
      lastMessageSenderId: BOB_UID,
      lastMessageAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Charlie (non-participant) cannot read, list, or inject messages
  await assertFails(charlieDb.collection("conversations").doc(convoId).get());
  await assertFails(
    charlieDb.collection("conversations").doc(convoId).collection("messages").where("participantIds", "array-contains", BOB_UID).get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc(convoId).collection("messages").doc("msg_3").set({
      conversationId: convoId,
      senderId: CHARLIE_UID,
      participantIds: [ALICE_UID, BOB_UID],
      text: "Sneaky injection",
      createdAt: pastDate(500),
    })
  );
});
