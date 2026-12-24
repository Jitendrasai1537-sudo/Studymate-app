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

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Ananya Rao",
    email: "ananya@example.com",
    dailyGoalMinutes: 120,
    pomodoroMinutes: 25,
    shortBreakMinutes: 5,
    longBreakMinutes: 15,
    streakCount: 0,
    focusPoints: 0,
    selectedPlan: "FREE",
    preferredModel: "gemini-4-hydrogen",
    preferredLanguage: "English",
    soundEnabled: true,
    notificationsEnabled: true,
    darkThemeMode: "SYSTEM",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write any user data", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(db.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("notes").get());
});

test("Owner can create and partially update profile; ghost fields and immutable mutations fail", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(db.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created)));
  await assertSucceeds(db.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).update({
      dailyGoalMinutes: 180,
      focusPoints: 50,
      streakCount: 1,
      lastStudyDate: "2026-12-23",
      updatedAt: updated,
    })
  );

  // Ghost field rejected
  await assertFails(
    db.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: updated,
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    db.collection("users").doc(ALICE_UID).update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Future timestamp rejected
  await assertFails(
    db.collection("users").doc(ALICE_UID).update({
      dailyGoalMinutes: 90,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Listing /users root is denied
  await assertFails(db.collection("users").get());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      title: "Calculus Derivatives",
      content: "Chain rule notes",
      subject: "Mathematics",
      source: "MANUAL",
      pinned: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").update({
      title: "Tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Study sessions, tasks, subjects, flashcards, reminders, chats, messages, and documents match Kotlin payloads", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const nowTs = new Date(Date.now() - 1000);
  const userRef = db.collection("users").doc(ALICE_UID);

  // Session (no @DocumentId `id` field)
  await assertSucceeds(
    userRef.collection("sessions").doc("sess_1").set({
      subject: "Physics",
      mode: "POMODORO",
      durationSeconds: 1500,
      completed: true,
      lapCount: 0,
      dateKey: "2026-12-23",
      pointsEarned: 25,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Extra `id` key rejected
  await assertFails(
    userRef.collection("sessions").doc("sess_2").set({
      id: "sess_2",
      subject: "Physics",
      mode: "POMODORO",
      durationSeconds: 1500,
      completed: true,
      lapCount: 0,
      dateKey: "2026-12-23",
      pointsEarned: 25,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Subject
  await assertSucceeds(
    userRef.collection("subjects").doc("subj_1").set({
      name: "Physics",
      colorHex: "#5B21B6",
      weeklyTargetHours: 8,
      examDate: "2027-02-10",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Task + completion toggle
  await assertSucceeds(
    userRef.collection("tasks").doc("task_1").set({
      title: "Solve optics problems",
      subject: "Physics",
      chapter: "Ray Optics",
      priority: "HIGH",
      scheduledDate: "2026-12-23",
      plannedMinutes: 45,
      completed: false,
      dueDate: "2026-12-25",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    userRef.collection("tasks").doc("task_1").update({
      completed: true,
      updatedAt: nowTs,
    })
  );

  // Flashcard
  await assertSucceeds(
    userRef.collection("flashcards").doc("card_1").set({
      front: "What is Snell's Law?",
      back: "n1 sin(theta1) = n2 sin(theta2)",
      subject: "Physics",
      mastered: false,
      reviewCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    userRef.collection("flashcards").doc("card_1").update({
      mastered: true,
      reviewCount: 1,
      updatedAt: nowTs,
    })
  );

  // Reminder
  await assertSucceeds(
    userRef.collection("reminders").doc("rem_1").set({
      title: "Evening Revision",
      category: "STUDY",
      timeLabel: "19:30",
      repeatDaily: true,
      enabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Chat thread + messages
  await assertSucceeds(
    userRef.collection("chats").doc("chat_1").set({
      title: "Newton's Laws Explained",
      modelName: "gemini-4-hydrogen",
      language: "Bilingual",
      lastMessagePreview: "Explain in Telugu and English",
      messageCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    userRef.collection("chats").doc("chat_1").collection("messages").doc("msg_1").set({
      role: "user",
      text: "Explain Newton's second law in simple Telugu and English.",
      modeTag: "Explain",
      createdAt: ts,
    })
  );
  // Messages are immutable (no updates)
  await assertFails(
    userRef.collection("chats").doc("chat_1").collection("messages").doc("msg_1").update({
      text: "Changed",
    })
  );

  // Document AI
  await assertSucceeds(
    userRef.collection("documents").doc("doc_1").set({
      fileName: "chapter1.txt",
      mimeType: "text/plain",
      extractedText: "Photosynthesis converts light energy into chemical energy.",
      summary: "Plants use sunlight to make glucose.",
      sizeBytes: 56,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Empty & populated subcollection lists succeed for owner
  await assertSucceeds(userRef.collection("sessions").get());
  await assertSucceeds(userRef.collection("tasks").get());
  await assertSucceeds(userRef.collection("notes").get());
  await assertSucceeds(userRef.collection("flashcards").get());
  await assertSucceeds(userRef.collection("reminders").get());
  await assertSucceeds(userRef.collection("chats").get());
  await assertSucceeds(userRef.collection("chats").doc("chat_1").collection("messages").get());
  await assertSucceeds(userRef.collection("documents").get());
});
