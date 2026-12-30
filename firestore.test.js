const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const crypto = require("node:crypto");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const ADMIN_UID = "admin_uid_009";
const ADMIN_EMAIL = "lakminiirosha6@gmail.com";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function pastDate(ms = 5000) {
  return new Date(Date.now() - ms);
}

function sha256(str) {
  return crypto.createHash("sha256").update(str).digest("hex");
}

test("Username reservation and hashed phone lookup enforce uniqueness & privacy", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    alice.collection("usernames").doc("alice_lk").set({
      userId: ALICE_UID,
      username: "alice_lk",
      createdAt: now,
    })
  );
  // Bob cannot read list of usernames
  await assertFails(bob.collection("usernames").get());
  // Bob can get exact username to check availability
  await assertSucceeds(bob.collection("usernames").doc("alice_lk").get());
  // Bob cannot delete Alice's username
  await assertFails(bob.collection("usernames").doc("alice_lk").delete());

  const phoneHash = sha256("94771234567");
  await assertSucceeds(
    alice.collection("phone_index").doc(phoneHash).set({
      userId: ALICE_UID,
      displayName: "Alice",
      username: "alice_lk",
      createdAt: now,
    })
  );
  // Exact hash lookup allowed; list scraping strictly blocked
  await assertSucceeds(bob.collection("phone_index").doc(phoneHash).get());
  await assertFails(bob.collection("phone_index").get());
});

test("Invite-gated direct chat: cannot create direct chat until invite is accepted", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(10000);
  const inviteId = `inv_${ALICE_UID}_${BOB_UID}`;
  const directId = `direct_${ALICE_UID}_${BOB_UID}`;

  // Alice sends pending invite to Bob
  await assertSucceeds(
    alice.collection("invites").doc(inviteId).set({
      fromUid: ALICE_UID,
      fromName: "Alice",
      fromUsername: "alice_lk",
      toUid: BOB_UID,
      toName: "Bob",
      toUsername: "bob_lk",
      memberUids: [ALICE_UID, BOB_UID],
      source: "username",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Direct chat creation MUST FAIL while invite is pending
  await assertFails(
    alice.collection("chats").doc(directId).set({
      memberUids: [ALICE_UID, BOB_UID],
      chatType: "direct",
      inviteId,
      createdBy: ALICE_UID,
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessageText: "",
      lastMessageSenderId: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot self-accept her own invite
  await assertFails(
    alice.collection("invites").doc(inviteId).update({
      status: "accepted",
      updatedAt: pastDate(2000),
    })
  );

  // Bob accepts invite
  await assertSucceeds(
    bob.collection("invites").doc(inviteId).update({
      status: "accepted",
      updatedAt: pastDate(2000),
    })
  );

  // Now direct chat creation SUCCEEDS
  await assertSucceeds(
    alice.collection("chats").doc(directId).set({
      memberUids: [ALICE_UID, BOB_UID],
      chatType: "direct",
      inviteId,
      createdBy: ALICE_UID,
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessageText: "",
      lastMessageSenderId: "",
      createdAt: pastDate(1500),
      updatedAt: pastDate(1500),
    })
  );

  // Photo message with empty text allowed
  await assertSucceeds(
    alice.collection("chats").doc(directId).collection("messages").doc("img_1").set({
      chatId: directId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "",
      imageData: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQ==",
      messageType: "image",
      memberUids: [ALICE_UID, BOB_UID],
      seenBy: [ALICE_UID],
      deleted: false,
      edited: false,
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
});

test("Admin (verified email only) can ban users, view reports, and inspect reported messages; spoofed email blocked", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const spoofAdmin = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const realAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = pastDate(8000);

  // Alice creates report against Bob
  await assertSucceeds(
    alice.collection("reports").doc("rep_1").set({
      reporterUid: ALICE_UID,
      reporterName: "Alice",
      reporterUsername: "alice_lk",
      reportedUserId: BOB_UID,
      reportedName: "Bob",
      reportedUsername: "bob_lk",
      reportedAbout: "Hello",
      chatId: "direct_a_b",
      reason: "Spam messages",
      status: "open",
      chatMessagesSnapshot: [{ senderId: BOB_UID, senderName: "Bob", text: "spam", hasImage: false, createdAtMs: Date.now() }],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Spoofed unverified admin CANNOT read reports or ban
  await assertFails(spoofAdmin.collection("reports").get());
  await assertFails(
    spoofAdmin.collection("banned").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "bob_lk",
      reason: "Spoof",
      bannedBy: ADMIN_EMAIL,
      createdAt: now,
    })
  );

  // Real verified admin CAN read reports & ban Bob
  await assertSucceeds(realAdmin.collection("reports").get());
  await assertSucceeds(
    realAdmin.collection("banned").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "bob_lk",
      reason: "Spam",
      bannedBy: ADMIN_EMAIL,
      createdAt: now,
    })
  );
  await assertSucceeds(
    realAdmin.collection("reports").doc("rep_1").update({
      status: "banned",
      updatedAt: pastDate(1000),
    })
  );

  // Banned Bob cannot send new invites or reports
  await assertFails(
    bob.collection("invites").doc(`inv_${BOB_UID}_${ALICE_UID}`).set({
      fromUid: BOB_UID,
      fromName: "Bob",
      toUid: ALICE_UID,
      toName: "Alice",
      memberUids: [BOB_UID, ALICE_UID],
      source: "username",
      status: "pending",
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Bob can check his own ban doc; Alice cannot list all bans
  await assertSucceeds(bob.collection("banned").doc(BOB_UID).get());
  await assertFails(alice.collection("banned").get());
});

test("App version config: only verified admin can publish updates; signed-in users can read version doc", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const realAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = pastDate(2000);

  // Regular user cannot publish update
  await assertFails(
    alice.collection("app_config").doc("version").set({
      latestVersionCode: 2,
      latestVersionName: "1.1",
      minRequiredVersionCode: 2,
      releaseNotes: "Unauthorized update",
      downloadUrl: "https://example.com/app",
      updatedBy: "alice@example.com",
      updatedAt: now,
    })
  );

  // Admin cannot publish unsafe javascript: URL
  await assertFails(
    realAdmin.collection("app_config").doc("version").set({
      latestVersionCode: 2,
      latestVersionName: "1.1",
      minRequiredVersionCode: 2,
      releaseNotes: "Bad url",
      downloadUrl: "javascript:alert(1)",
      updatedBy: ADMIN_EMAIL,
      updatedAt: now,
    })
  );

  // Verified admin can publish valid update
  await assertSucceeds(
    realAdmin.collection("app_config").doc("version").set({
      latestVersionCode: 2,
      latestVersionName: "1.1",
      minRequiredVersionCode: 2,
      updateTitle: "New Update",
      releaseNotes: "Bug fixes and speed improvements",
      downloadUrl: "https://example.com/katha.apk",
      updatedBy: ADMIN_EMAIL,
      updatedAt: now,
    })
  );

  // Signed-in users can read version doc; cannot list app_config
  await assertSucceeds(alice.collection("app_config").doc("version").get());
  await assertFails(alice.collection("app_config").get());
});

test("WhatsApp features: voice notes, polls, starring, pin/mute/archive/block, read receipts, and group leave", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(8000);

  // User private prefs (pin/mute/archive/block/readReceiptsEnabled)
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      language: "si",
      readReceiptsEnabled: true,
      pinnedChatIds: [],
      mutedChatIds: [],
      archivedChatIds: [],
      blockedUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      readReceiptsEnabled: false,
      pinnedChatIds: ["grp_1"],
      mutedChatIds: ["grp_1"],
      archivedChatIds: [],
      blockedUids: [BOB_UID],
      updatedAt: pastDate(2000),
    })
  );
  // Bob cannot update Alice's preferences
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      pinnedChatIds: ["evil"],
      updatedAt: pastDate(1000),
    })
  );

  // Group chat with Alice (creator) and Bob
  await assertSucceeds(
    alice.collection("chats").doc("grp_1").set({
      memberUids: [ALICE_UID, BOB_UID],
      chatType: "group",
      title: "Team",
      createdBy: ALICE_UID,
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessageText: "",
      lastMessageSenderId: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Voice note message
  await assertSucceeds(
    alice.collection("chats").doc("grp_1").collection("messages").doc("voice_1").set({
      chatId: "grp_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "",
      audioData: "data:audio/mp4;base64,AAAAIGZ0eXBpc29t",
      audioDurationSec: 5,
      messageType: "audio",
      memberUids: [ALICE_UID, BOB_UID],
      seenBy: [ALICE_UID],
      deleted: false,
      edited: false,
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );

  // Poll message & Bob voting & starring
  await assertSucceeds(
    alice.collection("chats").doc("grp_1").collection("messages").doc("poll_1").set({
      chatId: "grp_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Lunch?",
      pollQuestion: "Lunch?",
      pollOptions: ["Rice", "Kottu"],
      pollVotes: {},
      messageType: "poll",
      memberUids: [ALICE_UID, BOB_UID],
      seenBy: [ALICE_UID],
      deleted: false,
      edited: false,
      createdAt: pastDate(2500),
      updatedAt: pastDate(2500),
    })
  );
  await assertSucceeds(
    bob.collection("chats").doc("grp_1").collection("messages").doc("poll_1").update({
      pollVotes: { [BOB_UID]: 1 },
      starredBy: [BOB_UID],
      updatedAt: pastDate(1500),
    })
  );

  // Bob (non-creator) can leave the group cleanly
  await assertSucceeds(
    bob.collection("chats").doc("grp_1").update({
      memberUids: [ALICE_UID],
      updatedAt: pastDate(1000),
    })
  );
});


