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
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "mirshahmuhammad1247@gmail.com";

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

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("tournaments").get());
  await assertFails(unauth.collection("announcements").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      role: "player",
      displayName: "Anon",
      email: "",
      ign: "",
      ffUid: "",
      region: "PK",
      teamName: "",
      fcmToken: "",
      banned: false,
      muted: false,
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile: player can create own player profile, cannot self-promote to admin or ban-evade", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      role: "player",
      displayName: "Alice",
      email: "alice@example.com",
      ign: "AliceFF",
      ffUid: "123456789",
      region: "Asia",
      teamName: "Phoenix",
      fcmToken: "",
      banned: false,
      muted: false,
      createdAt: now,
    })
  );

  // Allowed profile update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      ign: "AlicePro",
      ffUid: "999888777",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Forbidden role escalation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Forbidden ghost field (Shadow Update)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Spoofed admin email without email_verified=true cannot read Bob
  const spooferDb = testEnv.authenticatedContext("spoof_1", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spooferDb.collection("users").doc(ALICE_UID).get());
});

test("Tournaments & Registrations: admin creates tournament, player registers, admin approves", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const future = new Date(Date.now() + 86400000);

  await assertSucceeds(
    adminDb.collection("tournaments").doc("tour_1").set({
      title: "Subject Cup S1",
      description: "Squad BR community clash",
      mode: "Squad BR",
      startAt: future,
      slots: 12,
      registeredCount: 0,
      entryRules: "Free entry",
      prizeInfo: "Trophy",
      rules: "Fair play",
      status: "upcoming",
      createdBy: ADMIN_UID,
      createdAt: past,
    })
  );

  // Player cannot create tournament
  await assertFails(
    aliceDb.collection("tournaments").doc("tour_2").set({
      title: "Fake Cup",
      description: "Nope",
      mode: "Squad BR",
      startAt: future,
      slots: 12,
      registeredCount: 0,
      entryRules: "Free",
      prizeInfo: "None",
      rules: "None",
      status: "upcoming",
      createdBy: ALICE_UID,
      createdAt: past,
    })
  );

  // Solo registration without atomically reserving a slot must fail
  await assertFails(
    aliceDb.collection("registrations").doc(`tour_1_${ALICE_UID}`).set({
      tournamentId: "tour_1",
      tournamentTitle: "Subject Cup S1",
      userId: ALICE_UID,
      teamName: "Phoenix",
      contact: "03001234567",
      paymentMethod: "jazzcash",
      paymentProofBase64: "dGVzdF9wYXltZW50X3NjcmVlbnNob3Q=",
      players: [],
      status: "pending",
      reviewedBy: "",
      createdAt: past,
    })
  );

  // Atomic registration + slot reservation succeeds
  const aliceBatch = aliceDb.batch();
  aliceBatch.update(aliceDb.collection("tournaments").doc("tour_1"), { registeredCount: 1 });
  aliceBatch.set(aliceDb.collection("registrations").doc(`tour_1_${ALICE_UID}`), {
    tournamentId: "tour_1",
    tournamentTitle: "Subject Cup S1",
    userId: ALICE_UID,
    teamName: "Phoenix",
    contact: "03001234567",
    paymentMethod: "jazzcash",
    paymentProofBase64: "dGVzdF9wYXltZW50X3NjcmVlbnNob3Q=",
    players: [],
    status: "pending",
    reviewedBy: "",
    createdAt: past,
  });
  await assertSucceeds(aliceBatch.commit());

  // Registration without screenshot must fail even in batch
  const bobNoProofBatch = bobDb.batch();
  bobNoProofBatch.update(bobDb.collection("tournaments").doc("tour_1"), { registeredCount: 2 });
  bobNoProofBatch.set(bobDb.collection("registrations").doc(`tour_1_${BOB_UID}`), {
    tournamentId: "tour_1",
    tournamentTitle: "Subject Cup S1",
    userId: BOB_UID,
    teamName: "NoProofSquad",
    contact: "03111234567",
    paymentMethod: "easypaisa",
    paymentProofBase64: "",
    players: [],
    status: "pending",
    reviewedBy: "",
    createdAt: past,
  });
  await assertFails(bobNoProofBatch.commit());

  // Bob cannot read Alice's registration or list all registrations
  await assertFails(bobDb.collection("registrations").doc(`tour_1_${ALICE_UID}`).get());
  await assertFails(bobDb.collection("registrations").get());

  // Alice's scoped query succeeds
  await assertSucceeds(
    aliceDb.collection("registrations").where("userId", "==", ALICE_UID).get()
  );

  // Player cannot self-approve
  await assertFails(
    aliceDb.collection("registrations").doc(`tour_1_${ALICE_UID}`).update({
      status: "approved",
      reviewedBy: ALICE_UID,
    })
  );

  // Admin approves after checking payment screenshot (slot already held at 1)
  await assertSucceeds(
    adminDb.collection("registrations").doc(`tour_1_${ALICE_UID}`).update({
      status: "approved",
      reviewedBy: ADMIN_UID,
    })
  );
});

test("Slot Cap & Decline Release: 12-team cap blocks extra registrations until admin declines and frees slot", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const future = new Date(Date.now() + 86400000);

  // Create a 12-team tournament with 11 slots already taken
  await assertSucceeds(
    adminDb.collection("tournaments").doc("tour_cap").set({
      title: "12 Team Cap Cup",
      description: "Full lock test",
      mode: "Squad BR",
      startAt: future,
      slots: 12,
      registeredCount: 11,
      entryRules: "JazzCash",
      prizeInfo: "Trophy",
      rules: "Fair play",
      status: "upcoming",
      createdBy: ADMIN_UID,
      createdAt: past,
    })
  );

  // Player cannot tamper with tournament slots or status
  await assertFails(
    bobDb.collection("tournaments").doc("tour_cap").update({
      slots: 20,
      registeredCount: 12,
    })
  );

  // 12th team (Alice) reserves the final slot (11 -> 12) as pending
  const batch12 = aliceDb.batch();
  batch12.update(aliceDb.collection("tournaments").doc("tour_cap"), { registeredCount: 12 });
  batch12.set(aliceDb.collection("registrations").doc(`tour_cap_${ALICE_UID}`), {
    tournamentId: "tour_cap",
    tournamentTitle: "12 Team Cap Cup",
    userId: ALICE_UID,
    teamName: "Team12",
    contact: "03001234567",
    paymentMethod: "jazzcash",
    paymentProofBase64: "cHJvb2YxMg==",
    players: [],
    status: "pending",
    reviewedBy: "",
    createdAt: past,
  });
  await assertSucceeds(batch12.commit());

  // 13th team (Bob) is blocked because registeredCount == slots (12/12 full)
  const batch13 = bobDb.batch();
  batch13.update(bobDb.collection("tournaments").doc("tour_cap"), { registeredCount: 13 });
  batch13.set(bobDb.collection("registrations").doc(`tour_cap_${BOB_UID}`), {
    tournamentId: "tour_cap",
    tournamentTitle: "12 Team Cap Cup",
    userId: BOB_UID,
    teamName: "Team13",
    contact: "03111234567",
    paymentMethod: "easypaisa",
    paymentProofBase64: "cHJvb2YxMw==",
    players: [],
    status: "pending",
    reviewedBy: "",
    createdAt: past,
  });
  await assertFails(batch13.commit());

  // Admin declines Alice -> frees 1 slot (12 -> 11)
  const declineBatch = adminDb.batch();
  declineBatch.update(adminDb.collection("registrations").doc(`tour_cap_${ALICE_UID}`), {
    status: "rejected",
    reviewedBy: ADMIN_UID,
  });
  declineBatch.update(adminDb.collection("tournaments").doc("tour_cap"), { registeredCount: 11 });
  await assertSucceeds(declineBatch.commit());

  // Now Bob can take the freed 12th slot (11 -> 12)
  const batchBobRetry = bobDb.batch();
  batchBobRetry.update(bobDb.collection("tournaments").doc("tour_cap"), { registeredCount: 12 });
  batchBobRetry.set(bobDb.collection("registrations").doc(`tour_cap_${BOB_UID}`), {
    tournamentId: "tour_cap",
    tournamentTitle: "12 Team Cap Cup",
    userId: BOB_UID,
    teamName: "TeamBob",
    contact: "03111234567",
    paymentMethod: "easypaisa",
    paymentProofBase64: "cHJvb2Zib2I=",
    players: [],
    status: "pending",
    reviewedBy: "",
    createdAt: past,
  });
  await assertSucceeds(batchBobRetry.commit());
});

test("Support Threads & Messages: strict owner isolation & anti-admin-spoofing", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("supportThreads").doc("th_1").set({
      userId: ALICE_UID,
      userIgn: "AliceFF",
      subject: "Room ID help",
      status: "open",
      priority: "normal",
      classification: "FAQ_ANSWERABLE",
      lastMessageAt: past,
      aiSummary: "",
      aiDraftReply: "",
      unreadByAdmin: true,
      unreadByPlayer: false,
    })
  );

  await assertSucceeds(
    aliceDb.collection("supportMessages").doc("m_1").set({
      threadId: "th_1",
      threadOwnerId: ALICE_UID,
      senderId: ALICE_UID,
      senderRole: "player",
      text: "Where is room ID?",
      aiGenerated: false,
      createdAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("supportMessages").doc("m_2").set({
      threadId: "th_1",
      threadOwnerId: ALICE_UID,
      senderId: "admin_ai",
      senderRole: "ai",
      text: "Check Main GC 15 mins before match.",
      aiGenerated: true,
      createdAt: past,
    })
  );

  // Player cannot spoof human admin reply
  await assertFails(
    aliceDb.collection("supportMessages").doc("m_3").set({
      threadId: "th_1",
      threadOwnerId: ALICE_UID,
      senderId: ALICE_UID,
      senderRole: "admin",
      text: "I am admin",
      aiGenerated: false,
      createdAt: past,
    })
  );

  // Bob cannot read Alice's messages; Alice's scoped query succeeds
  await assertFails(bobDb.collection("supportMessages").where("threadId", "==", "th_1").get());
  await assertSucceeds(
    aliceDb.collection("supportMessages")
      .where("threadId", "==", "th_1")
      .where("threadOwnerId", "==", ALICE_UID)
      .get()
  );

  // Admin can reply
  await assertSucceeds(
    adminDb.collection("supportMessages").doc("m_4").set({
      threadId: "th_1",
      threadOwnerId: ALICE_UID,
      senderId: ADMIN_UID,
      senderRole: "admin",
      text: "Room ID posted in Main GC.",
      aiGenerated: false,
      createdAt: past,
    })
  );
});

test("Main GC Announcements & Notifications: players read-only on Main GC", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(
    aliceDb.collection("announcements").doc("ann_1").set({
      title: "Spam",
      body: "Player post",
      pinned: false,
      postType: "announcement",
      tournamentId: "",
      createdBy: ALICE_UID,
      createdAt: past,
    })
  );

  await assertSucceeds(
    adminDb.collection("announcements").doc("ann_1").set({
      title: "Season 1 Open",
      body: "Register now!",
      pinned: true,
      postType: "announcement",
      tournamentId: "",
      createdBy: ADMIN_UID,
      createdAt: past,
    })
  );

  await assertSucceeds(aliceDb.collection("announcements").get());

  // Notification read mark
  await assertSucceeds(
    adminDb.collection("notifications").doc("n_1").set({
      userId: ALICE_UID,
      title: "Approved",
      body: "Your squad is in",
      notifType: "registration",
      referenceId: "tour_1",
      read: false,
      createdAt: past,
    })
  );

  await assertSucceeds(aliceDb.collection("notifications").where("userId", "in", [ALICE_UID, "ALL"]).get());
  await assertSucceeds(aliceDb.collection("notifications").doc("n_1").update({ read: true }));
});

test("Joined-Team Room Chat: only joined teams + admins can read; only admins can send", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const future = new Date(Date.now() + 86400000);

  await assertSucceeds(
    adminDb.collection("tournaments").doc("tour_chat").set({
      title: "Room Chat Cup",
      description: "Exclusive squad room",
      mode: "Squad BR",
      startAt: future,
      slots: 48,
      registeredCount: 1,
      entryRules: "Approved only",
      prizeInfo: "Trophy",
      rules: "Fair play",
      status: "live",
      createdBy: ADMIN_UID,
      createdAt: past,
    })
  );

  // Admin adds Alice as joined member, Bob is NOT joined
  await assertSucceeds(
    adminDb.collection("tournaments").doc("tour_chat").collection("chatMembers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      teamName: "Phoenix",
      tournamentId: "tour_chat",
      joinedAt: past,
    })
  );

  // Player cannot self-add to chatMembers
  await assertFails(
    bobDb.collection("tournaments").doc("tour_chat").collection("chatMembers").doc(BOB_UID).set({
      userId: BOB_UID,
      teamName: "Sneaky",
      tournamentId: "tour_chat",
      joinedAt: past,
    })
  );

  // Admin sends room message
  await assertSucceeds(
    adminDb.collection("tournaments").doc("tour_chat").collection("chatMessages").doc("msg_1").set({
      tournamentId: "tour_chat",
      senderId: ADMIN_UID,
      senderName: "Subject Admin",
      title: "ROOM ID & PASS",
      text: "Room ID: 987654 | Pass: 2026",
      pinned: true,
      createdAt: past,
    })
  );

  // Non-joined player (Bob) CANNOT read or list messages
  await assertFails(
    bobDb.collection("tournaments").doc("tour_chat").collection("chatMessages").doc("msg_1").get()
  );
  await assertFails(
    bobDb.collection("tournaments").doc("tour_chat").collection("chatMessages").get()
  );

  // Joined player (Alice) CAN read/list messages
  await assertSucceeds(
    aliceDb.collection("tournaments").doc("tour_chat").collection("chatMessages").doc("msg_1").get()
  );
  await assertSucceeds(
    aliceDb.collection("tournaments").doc("tour_chat").collection("chatMessages").get()
  );

  // Joined player (Alice) CANNOT send/modify/delete messages (only admin can send)
  await assertFails(
    aliceDb.collection("tournaments").doc("tour_chat").collection("chatMessages").doc("msg_2").set({
      tournamentId: "tour_chat",
      senderId: ALICE_UID,
      senderName: "AliceFF",
      title: "",
      text: "Hello everyone!",
      pinned: false,
      createdAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("tournaments").doc("tour_chat").collection("chatMessages").doc("msg_1").delete()
  );
});

test("Payment Config, Sponsors & Admin Invites: admin-write, player-read, invited-admin creation", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  // Players cannot modify payment config
  await assertFails(
    bobDb.collection("appConfig").doc("payment").set({
      jazzCashNumber: "03000000000",
      jazzCashName: "Hacker",
      easypaisaNumber: "",
      easypaisaName: "",
      entryFeeNote: "Free",
      instructions: "",
      updatedAt: past,
    })
  );

  // Admin updates JazzCash & Easypaisa numbers
  await assertSucceeds(
    adminDb.collection("appConfig").doc("payment").set({
      jazzCashNumber: "03001234567",
      jazzCashName: "Subject Admin",
      easypaisaNumber: "03451234567",
      easypaisaName: "Subject Admin",
      entryFeeNote: "Rs. 500 per Squad",
      instructions: "Send screenshot after payment",
      updatedAt: past,
    })
  );
  await assertSucceeds(bobDb.collection("appConfig").doc("payment").get());

  // Admin adds sponsor billboard; players can read, cannot write
  await assertFails(
    bobDb.collection("sponsors").doc("sp_1").set({
      brandName: "FakeSponsor",
      tagline: "Hack",
      badgeText: "NEW",
      linkUrl: "",
      imageBase64: "",
      orderIndex: 0,
      active: true,
      createdAt: past,
    })
  );
  await assertSucceeds(
    adminDb.collection("sponsors").doc("sp_1").set({
      brandName: "RedVolt Energy",
      tagline: "Fueling Free Fire Champions",
      badgeText: "OFFICIAL PARTNER",
      linkUrl: "https://example.com",
      imageBase64: "",
      orderIndex: 0,
      active: true,
      createdAt: past,
    })
  );
  await assertSucceeds(bobDb.collection("sponsors").get());

  // Admin pre-authorizes Alice's email as admin
  await assertSucceeds(
    adminDb.collection("adminInvites").doc("alice@example.com").set({
      email: "alice@example.com",
      addedBy: ADMIN_UID,
      createdAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      role: "admin",
      displayName: "Alice Admin",
      email: "alice@example.com",
      ign: "AliceAdmin",
      ffUid: "111222",
      region: "PK",
      teamName: "",
      fcmToken: "",
      banned: false,
      muted: false,
      createdAt: past,
    })
  );
});

