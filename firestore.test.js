const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_01";
const BOB_UID = "bob_uid_02";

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

test("Unauthenticated users are denied across private and community collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("public_profiles").where("showInSearch", "==", true).get());
  await assertFails(unauthDb.collection("community_posts").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("conversations").where("memberUids", "array-contains", ALICE_UID).get());
});

test("Private user PII isolation: Alice can create/read/update own profile; Bob is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Rahman",
      jexoraId: "alice_jxr",
      email: "alice@example.com",
      bio: "AI researcher",
      preferredLanguage: "en",
      allowFriendRequests: true,
      showInSearch: true,
      readReceipts: true,
      profileCompleted: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or modify Alice's private PII doc
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ bio: "Hacked" }));

  // Alice cannot write an extra ghost field or mutate createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Updated AI researcher",
      preferredLanguage: "bn",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Public profiles enforce showInSearch filter on list queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Rahman",
      fullNameLower: "alice rahman",
      jexoraId: "alice_jxr",
      jexoraIdLower: "alice_jxr",
      showInSearch: true,
      allowFriendRequests: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query succeeds
  await assertSucceeds(bobDb.collection("public_profiles").where("showInSearch", "==", true).get());
  // Unfiltered list query fails
  await assertFails(bobDb.collection("public_profiles").get());
});

test("Community posts, comments, likes, and accepted solution permissions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("community_posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice Rahman",
      authorJexoraId: "alice_jxr",
      title: "How to optimize Compose LazyColumn?",
      body: "Looking for best practices with stable keys.",
      category: "Tech & AI",
      visibility: "PUBLIC",
      likesCount: 0,
      commentsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered public list query succeeds; unfiltered fails
  await assertSucceeds(bobDb.collection("community_posts").where("visibility", "==", "PUBLIC").get());
  await assertFails(bobDb.collection("community_posts").get());

  // Bob adds a comment
  await assertSucceeds(
    bobDb.collection("community_posts").doc("post_1").collection("comments").doc("c_1").set({
      postId: "post_1",
      postAuthorId: ALICE_UID,
      postVisibility: "PUBLIC",
      authorId: BOB_UID,
      authorName: "Bob Karim",
      authorJexoraId: "bob_k",
      body: "Use key = { it.id } and remember derivedStateOf.",
      acceptedSolution: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot mark his own comment as acceptedSolution
  await assertFails(
    bobDb.collection("community_posts").doc("post_1").collection("comments").doc("c_1").update({
      acceptedSolution: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice (post author) CAN mark Bob's comment as acceptedSolution
  await assertSucceeds(
    aliceDb.collection("community_posts").doc("post_1").collection("comments").doc("c_1").update({
      acceptedSolution: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Messenger conversations, denormalized messages, and friend requests isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_03").firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("friend_requests").doc("req_1").set({
      fromUid: ALICE_UID,
      fromName: "Alice Rahman",
      fromJexoraId: "alice_jxr",
      toUid: BOB_UID,
      toName: "Bob Karim",
      toJexoraId: "bob_k",
      participants: [ALICE_UID, BOB_UID],
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob accepts request; Charlie cannot read or update
  await assertFails(charlieDb.collection("friend_requests").doc("req_1").get());
  await assertSucceeds(
    bobDb.collection("friend_requests").doc("req_1").update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Terminal state locking: cannot update after ACCEPTED
  await assertFails(
    bobDb.collection("friend_requests").doc("req_1").update({
      status: "REJECTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Conversation & message
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").set({
      type: "DIRECT",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      lastMessage: "Salam!",
      lastMessageAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").set({
      conversationId: "conv_1",
      senderId: ALICE_UID,
      senderName: "Alice Rahman",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Salam!",
      deliveryStatus: "SENT",
      readBy: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member query succeeds; non-member Charlie is denied
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_1").collection("messages")
      .where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(charlieDb.collection("conversations").doc("conv_1").get());
  await assertFails(
    charlieDb.collection("conversations").doc("conv_1").collection("messages").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv_1").collection("messages")
      .where("memberUids", "array-contains", ALICE_UID).get()
  );
});

test("User subcollections (Medical, Drive, Stored Files) enforce owner-only access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("stored_files").doc("file_1").set({
      userId: ALICE_UID,
      fileName: "prescription_notes.txt",
      mimeType: "text/plain",
      sizeBytes: 1024,
      storageLocation: "LOCAL_VAULT",
      backupVerified: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("stored_files").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("stored_files").get());
});

test("Verified admin (karimbd457@gmail.com) can review reports and moderate posts; unverified or regular users are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const spoofDb = testEnv.authenticatedContext("spoof_uid", { email: "karimbd457@gmail.com", email_verified: false }).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", { email: "karimbd457@gmail.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      targetType: "POST",
      targetId: "post_1",
      reason: "Spam link",
      createdAt: now,
    })
  );

  // Regular user & unverified spoof account cannot read or delete reports
  await assertFails(aliceDb.collection("reports").doc("rep_1").get());
  await assertFails(aliceDb.collection("reports").get());
  await assertFails(spoofDb.collection("reports").get());
  await assertFails(spoofDb.collection("reports").doc("rep_1").delete());

  // Verified admin CAN read and delete reports
  await assertSucceeds(adminDb.collection("reports").get());
  await assertSucceeds(adminDb.collection("reports").doc("rep_1").delete());
});

test("FCM device tokens enforce strict owner-only isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("tok_abc123").set({
      userId: ALICE_UID,
      token: "fcm_sample_token_value_1234567890",
      platform: "ANDROID_API_35",
      appVersion: "1.0",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read, list, update, or delete Alice's device tokens
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("tok_abc123").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("tok_abc123").delete());

  // Alice can refresh her own token
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("tok_abc123").update({
      token: "fcm_refreshed_token_value_0987654321",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Retention mode & notification privacy preferences validate cleanly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Rahman",
      jexoraId: "alice_jxr",
      email: "alice@example.com",
      preferredLanguage: "en",
      allowFriendRequests: true,
      showInSearch: true,
      readReceipts: true,
      profileCompleted: true,
      retentionMode: "HOURS_24",
      notificationsEnabled: true,
      hideMessagePreview: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid retentionMode is rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      retentionMode: "HOURS_5",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid retentionMode & privacy update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      retentionMode: "HOURS_72",
      hideMessagePreview: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Admin announcements allow verified admin publish/delete and signed-in read only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const spoofDb = testEnv.authenticatedContext("spoof_uid", { email: "karimbd457@gmail.com", email_verified: false }).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", { email: "karimbd457@gmail.com", email_verified: true }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  // Regular & unverified users cannot publish
  await assertFails(
    aliceDb.collection("admin_announcements").doc("ann_1").set({
      authorId: ALICE_UID,
      title: "Unauthorized",
      body: "Should fail",
      createdAt: now,
    })
  );
  await assertFails(
    spoofDb.collection("admin_announcements").doc("ann_1").set({
      authorId: "spoof_uid",
      title: "Spoof",
      body: "Should fail",
      createdAt: now,
    })
  );

  // Verified admin publishes announcement
  await assertSucceeds(
    adminDb.collection("admin_announcements").doc("ann_1").set({
      authorId: "admin_uid",
      title: "Scheduled Maintenance",
      body: "System update tonight.",
      createdAt: now,
    })
  );

  // Signed-in users can read; unauthenticated denied
  await assertSucceeds(aliceDb.collection("admin_announcements").get());
  await assertFails(unauthDb.collection("admin_announcements").get());

  // Regular user cannot delete; verified admin can delete
  await assertFails(aliceDb.collection("admin_announcements").doc("ann_1").delete());
  await assertSucceeds(adminDb.collection("admin_announcements").doc("ann_1").delete());
});


