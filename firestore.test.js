const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_123";
const BOB = "bob_456";
const CHARLIE = "charlie_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function past(ms = 5000) {
  return new Date(Date.now() - ms);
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("profiles").doc(ALICE).get());
  await assertFails(db.collection("majlises").get());
  await assertFails(db.collection("calls").get());
  await assertFails(db.collection("users").doc(ALICE).get());
});

test("Profiles & private users enforce owner isolation and no PII leak", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const now = past();

  await assertSucceeds(
    alice.collection("profiles").doc(ALICE).set({
      userId: ALICE,
      displayName: "أحمد",
      usernameTag: "ahmed_123",
      status: "online",
      bio: "مرحباً بكم في المجلس",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE).set({
      userId: ALICE,
      email: "alice@example.com",
      ringtoneEnabled: true,
      backgroundCallListener: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can read Alice's public profile & list discovery profiles matching rule filter
  await assertSucceeds(bob.collection("profiles").doc(ALICE).get());
  await assertSucceeds(
    bob.collection("profiles").where("status", "in", ["online", "in_voice", "dnd", "offline"]).get()
  );
  // Bob CANNOT modify Alice's profile or read her private user doc
  await assertFails(bob.collection("profiles").doc(ALICE).update({ displayName: "Hacked", updatedAt: past(1000) }));
  await assertFails(bob.collection("users").doc(ALICE).get());
  await assertFails(alice.collection("users").get());
  // Future timestamp rejected
  await assertFails(
    alice.collection("profiles").doc(ALICE).update({
      bio: "future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Majlis creation, invite join, channels, messages & voice presence work securely", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE).firestore();
  const now = past(10000);

  // Alice creates a Majlis (no @DocumentId `id` field!)
  await assertSucceeds(
    alice.collection("majlises").doc("majlis_1").set({
      ownerId: ALICE,
      name: "مجلس التقنية",
      description: "نقاشات تقنية وغرف صوتية",
      inviteCode: "MAJLIS01",
      iconKey: "dome",
      memberUids: [ALICE],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice creates invite lookup
  await assertSucceeds(
    alice.collection("majlis_invites").doc("MAJLIS01").set({
      inviteCode: "MAJLIS01",
      majlisId: "majlis_1",
      majlisName: "مجلس التقنية",
      ownerId: ALICE,
      createdAt: now,
    })
  );

  // Unfiltered majlis query rejected; filtered query succeeds
  await assertFails(alice.collection("majlises").get());
  await assertSucceeds(alice.collection("majlises").where("memberUids", "array-contains", ALICE).get());

  // Bob looks up exact invite code (get succeeds, list fails)
  await assertSucceeds(bob.collection("majlis_invites").doc("MAJLIS01").get());
  await assertFails(bob.collection("majlis_invites").get());

  // Bob cannot read majlis before joining
  await assertFails(bob.collection("majlises").doc("majlis_1").get());

  // Bob joins himself safely
  await assertSucceeds(
    bob.collection("majlises").doc("majlis_1").update({
      memberUids: [ALICE, BOB],
      updatedAt: past(8000),
    })
  );

  // Charlie cannot hijack ownerId or add Bob
  await assertFails(
    charlie.collection("majlises").doc("majlis_1").update({
      ownerId: CHARLIE,
      updatedAt: past(7000),
    })
  );

  // Alice creates a voice channel & text channel
  await assertSucceeds(
    alice.collection("majlises").doc("majlis_1").collection("channels").doc("ch_text").set({
      majlisId: "majlis_1",
      name: "العام",
      kind: "text",
      topic: "سوالف المجلس",
      memberUids: [ALICE, BOB],
      createdBy: ALICE,
      createdAt: past(7000),
      updatedAt: past(7000),
    })
  );
  await assertSucceeds(
    alice.collection("majlises").doc("majlis_1").collection("channels").doc("ch_voice").set({
      majlisId: "majlis_1",
      name: "ديوانية الصوت",
      kind: "voice",
      memberUids: [ALICE, BOB],
      createdBy: ALICE,
      createdAt: past(7000),
      updatedAt: past(7000),
    })
  );

  // Bob sends a message in ch_text & queries messages with memberUids filter
  await assertSucceeds(
    bob.collection("majlises").doc("majlis_1").collection("channels").doc("ch_text").collection("messages").doc("msg_1").set({
      majlisId: "majlis_1",
      channelId: "ch_text",
      senderId: BOB,
      senderName: "خالد",
      body: "السلام عليكم جميعاً",
      kind: "text",
      memberUids: [ALICE, BOB],
      createdAt: past(6000),
    })
  );
  await assertSucceeds(
    alice.collection("majlises").doc("majlis_1").collection("channels").doc("ch_text").collection("messages")
      .where("memberUids", "array-contains", ALICE).get()
  );
  // Charlie cannot read Alice/Bob's message doc, unfiltered list, or spoofed ALICE filter
  await assertFails(
    charlie.collection("majlises").doc("majlis_1").collection("channels").doc("ch_text").collection("messages").doc("msg_1").get()
  );
  await assertFails(
    charlie.collection("majlises").doc("majlis_1").collection("channels").doc("ch_text").collection("messages").get()
  );
  await assertFails(
    charlie.collection("majlises").doc("majlis_1").collection("channels").doc("ch_text").collection("messages")
      .where("memberUids", "array-contains", ALICE).get()
  );

  // Bob joins voice room presence
  await assertSucceeds(
    bob.collection("majlises").doc("majlis_1").collection("channels").doc("ch_voice").collection("voice_members").doc(BOB).set({
      userId: BOB,
      displayName: "خالد",
      muted: false,
      deafened: false,
      speaking: true,
      audioLevel: 65,
      memberUids: [ALICE, BOB],
      joinedAt: past(5000),
      updatedAt: past(5000),
    })
  );
  // Alice cannot spoof Bob's mute state
  await assertFails(
    alice.collection("majlises").doc("majlis_1").collection("channels").doc("ch_voice").collection("voice_members").doc(BOB).update({
      muted: true,
      updatedAt: past(4000),
    })
  );
});

test("Direct threads & messages isolate participants", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE).firestore();
  const threadId = `${ALICE}_${BOB}`;
  const now = past(5000);

  // First-message flow: checking whether a new thread exists must succeed (returns exists=false)
  await assertSucceeds(alice.collection("direct_threads").doc(threadId).get());

  await assertSucceeds(
    alice.collection("direct_threads").doc(threadId).set({
      participantUids: [ALICE, BOB],
      lastMessage: "هلا خالد",
      lastSenderId: ALICE,
      lastMessageStatus: "sent",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bob.collection("direct_threads").where("participantUids", "array-contains", BOB).get()
  );
  await assertSucceeds(
    bob.collection("direct_threads").doc(threadId).update({
      lastMessageStatus: "read",
    })
  );
  await assertFails(charlie.collection("direct_threads").doc(threadId).get());

  await assertSucceeds(
    alice.collection("direct_threads").doc(threadId).collection("messages").doc("dm_1").set({
      threadId,
      senderId: ALICE,
      senderName: "أحمد",
      body: "هلا خالد",
      kind: "text",
      status: "sent",
      participantUids: [ALICE, BOB],
      createdAt: now,
    })
  );
  await assertFails(
    charlie.collection("direct_threads").doc(threadId).collection("messages").doc("dm_1").get()
  );
});

test("Calls signaling enforces participant isolation and terminal state locking", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE).firestore();
  const now = past(5000);

  // Alice rings Bob
  await assertSucceeds(
    alice.collection("calls").doc("call_1").set({
      callerId: ALICE,
      callerName: "أحمد",
      calleeId: BOB,
      calleeName: "خالد",
      kind: "direct",
      status: "ringing",
      participantUids: [ALICE, BOB],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Charlie cannot read call
  await assertFails(charlie.collection("calls").doc("call_1").get());
  // Caller cannot answer own call
  await assertFails(
    alice.collection("calls").doc("call_1").update({
      status: "answered",
      updatedAt: past(3000),
    })
  );
  // Bob queries his incoming calls & answers
  await assertSucceeds(
    bob.collection("calls").where("participantUids", "array-contains", BOB).get()
  );
  await assertSucceeds(
    bob.collection("calls").doc("call_1").update({
      status: "answered",
      updatedAt: past(3000),
    })
  );
  // Alice ends the call
  await assertSucceeds(
    alice.collection("calls").doc("call_1").update({
      status: "ended",
      updatedAt: past(1000),
    })
  );
  // Terminal state lock: cannot reopen an ended call
  await assertFails(
    bob.collection("calls").doc("call_1").update({
      status: "answered",
      updatedAt: past(500),
    })
  );
});
