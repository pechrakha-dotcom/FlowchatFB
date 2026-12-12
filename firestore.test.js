const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_123";
const BOB_UID = "bob_other_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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

test("Unauthenticated user: denied across workspace, flows, contacts, messages, broadcasts", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("flows").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("contacts").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("broadcasts").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("flows").doc("flow_1").set({
      userId: ALICE_UID,
      name: "Unauthorized",
      channel: "MESSENGER",
      triggerType: "KEYWORD",
      triggerKeyword: "hi",
      active: true,
      runsCount: 0,
      ctrPercent: 0,
      steps: [],
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Workspace profile: owner create, channel update, and cross-user/shadow-field denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Sokha",
      workspaceName: "Sokha Coffee Studio",
      channels: ["MESSENGER", "INSTAGRAM", "TELEGRAM"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial channel toggle update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      channels: ["MESSENGER", "INSTAGRAM", "TELEGRAM", "WHATSAPP"],
      updatedAt: pastDate(1000),
    })
  );

  // Shadow field injection must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read & write must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      workspaceName: "Hacked",
      updatedAt: pastDate(500),
    })
  );
});

test("Automation flows: Kotlin create, toggle, edit, list, and strict validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  const flowPayload = {
    userId: ALICE_UID,
    name: "Welcome Messenger Bot",
    channel: "MESSENGER",
    triggerType: "KEYWORD",
    triggerKeyword: "menu",
    active: true,
    runsCount: 0,
    ctrPercent: 0,
    steps: [
      {
        id: "step_1",
        type: "MESSAGE",
        title: "Welcome Greeting",
        content: "សួស្តី! សូមស្វាគមន៍មកកាន់ហាងយើងខ្ញុំ។",
        actionValue: "View Menu",
      },
    ],
    createdAt: created,
    updatedAt: created,
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("flows").doc("flow_1").set(flowPayload)
  );

  // Owner list query succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("flows").get());

  // Toggle active status succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("flows").doc("flow_1").update({
      active: false,
      updatedAt: pastDate(1000),
    })
  );

  // Edit flow definition succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("flows").doc("flow_1").update({
      name: "Welcome Bot v2",
      channel: "INSTAGRAM",
      triggerType: "IG_COMMENT",
      triggerKeyword: "promo",
      active: true,
      steps: flowPayload.steps,
      updatedAt: pastDate(500),
    })
  );

  // Immutable createdAt tamper must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("flows").doc("flow_1").update({
      createdAt: pastDate(200),
      active: true,
      updatedAt: pastDate(200),
    })
  );

  // Extra @DocumentId 'id' field in create payload must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("flows").doc("flow_bad_id").set({
      ...flowPayload,
      id: "flow_bad_id",
    })
  );

  // Future timestamp must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("flows").doc("flow_future").set({
      ...flowPayload,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user list and read must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("flows").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("flows").doc("flow_1").get());
});

test("Contacts & Messages: parent existence check, live chat updates, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Orphaned message without parent contact must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc("missing_contact")
      .collection("messages")
      .doc("msg_orphan")
      .set({
        userId: ALICE_UID,
        contactId: "missing_contact",
        senderType: "AGENT",
        text: "Orphan message",
        createdAt: created,
      })
  );

  // Create contact
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc("contact_1").set({
      userId: ALICE_UID,
      name: "Dara Sok",
      handle: "@dara.kh",
      channel: "INSTAGRAM",
      subscribed: true,
      automationPaused: false,
      conversationStatus: "OPEN",
      tags: ["VIP", "CoffeeLover"],
      notes: "Asked about iced latte promo",
      lastMessage: "សួស្តី បង!",
      unreadCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create message under existing contact succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc("contact_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        contactId: "contact_1",
        senderType: "BOT",
        text: "សួស្តី Dara! នេះជាម៉ឺនុយពិសេសរបស់យើង។",
        flowName: "Welcome Messenger Bot",
        createdAt: pastDate(1000),
      })
  );

  // Update contact lastMessage + unreadCount succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc("contact_1").update({
      lastMessage: "សួស្តី Dara! នេះជាម៉ឺនុយពិសេសរបស់យើង។",
      unreadCount: 0,
      conversationStatus: "OPEN",
      tags: ["VIP", "CoffeeLover"],
      updatedAt: pastDate(500),
    })
  );

  // Messages are immutable (update denied)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc("contact_1")
      .collection("messages")
      .doc("msg_1")
      .update({ text: "Edited history" })
  );

  // Cross-user contact/message access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("contacts").get());
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc("contact_1")
      .collection("messages")
      .get()
  );
});

test("Broadcast campaigns: draft edit, terminal SENT lock, and invalid status rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("broadcasts").doc("bc_1").set({
      userId: ALICE_UID,
      title: "Weekend 20% Off Promo",
      channel: "OMNICHANNEL",
      targetTag: "VIP",
      messageBody: "បញ្ចុះតម្លៃ 20% ចុងសប្តាហ៍នេះសម្រាប់អតិថិជន VIP!",
      status: "DRAFT",
      recipientCount: 42,
      openRatePercent: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Edit draft succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("broadcasts").doc("bc_1").update({
      title: "Weekend 25% Off VIP Promo",
      channel: "MESSENGER",
      targetTag: "VIP",
      messageBody: "បញ្ចុះតម្លៃ 25%!",
      recipientCount: 45,
      updatedAt: pastDate(2000),
    })
  );

  // Transition DRAFT -> SENT succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("broadcasts").doc("bc_1").update({
      status: "SENT",
      recipientCount: 45,
      openRatePercent: 78,
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock: modifying SENT campaign must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("broadcasts").doc("bc_1").update({
      title: "Retroactive tamper",
      channel: "MESSENGER",
      targetTag: "VIP",
      messageBody: "Tampered",
      recipientCount: 45,
      updatedAt: pastDate(500),
    })
  );
});
