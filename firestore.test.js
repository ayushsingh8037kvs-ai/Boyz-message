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
const CHARLIE_UID = "charlie_789";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("directory").doc("AAJ-ALICE-01").get());
  await assertFails(unauthDb.collection("conversations").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(
    unauthDb.collection("conversations").doc("conv_1").set({
      title: "Hack",
      createdByUid: ALICE_UID,
      memberUids: [ALICE_UID],
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("User profile: owner can create/read/update; cross-user read and ghost fields rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      personalId: "AAJ-ALICE-01",
      bio: "Hello",
      email: "alice@example.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Partial update allowed on mutable fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Updated",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp or immutable createdAt edit or ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      personalId: "AAJ-BOB-01",
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Directory: non-PII exact lookup allowed for signed-in users; unfiltered list blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("directory").doc("AAJ-ALICE-01").set({
      userId: ALICE_UID,
      personalId: "AAJ-ALICE-01",
      displayName: "Alice",
      updatedAt: now,
    })
  );

  // Exact lookup by Personal ID succeeds for Bob
  await assertSucceeds(bobDb.collection("directory").doc("AAJ-ALICE-01").get());
  // Unfiltered directory scraping is blocked
  await assertFails(bobDb.collection("directory").get());
  // Bob cannot overwrite Alice's Personal ID record
  await assertFails(
    bobDb.collection("directory").doc("AAJ-ALICE-01").update({
      displayName: "Spoofed",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Reject email PII inside public directory
  await assertFails(
    bobDb.collection("directory").doc("AAJ-BOB-01").set({
      userId: BOB_UID,
      personalId: "AAJ-BOB-01",
      displayName: "Bob",
      email: "bob@example.com",
      updatedAt: now,
    })
  );
});

test("Conversations & messages: participants share messages and read receipts; outsiders blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Alice creates shared conversation with Bob
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_ab").set({
      title: "Alice & Bob",
      createdByUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      lastMessagePreview: "New cloud chat",
      lastMessageSenderUid: ALICE_UID,
      lastMessageAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered participant list query matches Kotlin repository
  await assertSucceeds(
    bobDb.collection("conversations").where("memberUids", "array-contains", BOB_UID).get()
  );
  // Unfiltered query blocked
  await assertFails(charlieDb.collection("conversations").get());
  // Outsider cannot read conversation
  await assertFails(charlieDb.collection("conversations").doc("conv_ab").get());

  // Alice sends message with denormalized memberUids (no `id` field)
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_ab").collection("messages").doc("msg_1").set({
      senderUid: ALICE_UID,
      senderName: "Alice",
      text: "Hey Bob!",
      memberUids: [ALICE_UID, BOB_UID],
      mediaType: "TEXT",
      readByUids: [ALICE_UID],
      createdAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Bob lists messages with matching memberUids filter
  await assertSucceeds(
    bobDb
      .collection("conversations")
      .doc("conv_ab")
      .collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Bob marks message read (dark blue double tick sync)
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_ab").collection("messages").doc("msg_1").update({
      readByUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob updates conversation lastMessage preview
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_ab").update({
      lastMessagePreview: "Hey Bob!",
      lastMessageSenderUid: ALICE_UID,
      lastMessageAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot rewrite message text or impersonate Alice
  await assertFails(
    bobDb.collection("conversations").doc("conv_ab").collection("messages").doc("msg_1").update({
      text: "Tampered",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv_ab").collection("messages").doc("msg_2").set({
      senderUid: CHARLIE_UID,
      senderName: "Charlie",
      text: "Intrusion",
      memberUids: [CHARLIE_UID],
      mediaType: "TEXT",
      readByUids: [CHARLIE_UID],
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Checking a non-existent deterministic conversation ID is allowed (returns exists == false)
  await assertSucceeds(
    aliceDb.collection("conversations").doc("c_alice_123_charlie_789").get()
  );

  // Reject `@DocumentId` `id` field in create payload
  await assertFails(
    aliceDb.collection("conversations").doc("conv_ab").collection("messages").doc("msg_bad").set({
      id: "msg_bad",
      senderUid: ALICE_UID,
      senderName: "Alice",
      text: "Has id field",
      memberUids: [ALICE_UID, BOB_UID],
      mediaType: "TEXT",
      readByUids: [ALICE_UID],
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Calls signaling: caller rings callee, callee accepts/declines, outsiders blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_ab_call").set({
      title: "Bob",
      createdByUid: ALICE_UID,
      creatorName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerUid: ALICE_UID,
      callerName: "Alice",
      calleeUid: BOB_UID,
      calleeName: "Bob",
      conversationId: "conv_ab_call",
      callType: "VIDEO",
      status: "RINGING",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob lists calls filtered by memberUids and accepts
  await assertSucceeds(
    bobDb.collection("calls").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Outsider Charlie cannot read, accept, or create fake call in Alice/Bob conversation
  await assertFails(charlieDb.collection("calls").doc("call_1").get());
  await assertFails(
    charlieDb.collection("calls").doc("call_1").update({
      status: "ENDED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    charlieDb.collection("calls").doc("call_bad").set({
      callerUid: CHARLIE_UID,
      callerName: "Charlie",
      calleeUid: BOB_UID,
      calleeName: "Bob",
      conversationId: "conv_ab_call",
      callType: "VOICE",
      status: "RINGING",
      memberUids: [BOB_UID, CHARLIE_UID],
      createdAt: created,
      updatedAt: created,
    })
  );
});
