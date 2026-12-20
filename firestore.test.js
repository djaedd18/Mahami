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

function validTaskPayload(userId, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId,
    title: "مراجعة خطة المشروع",
    notes: "تجهيز العرض التقديمي للاجتماع الصباحي",
    category: "WORK",
    priority: "HIGH",
    dueDateMillis: Date.now() + 3600000,
    reminderEnabled: true,
    reminderMinutesBefore: 15,
    repeatRule: "DAILY",
    completed: false,
    completedAtMillis: 0,
    snoozeCount: 0,
    smartNudge: true,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validSettingsPayload(userId, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId,
    morningDigestEnabled: true,
    morningDigestHour: 8,
    morningDigestMinute: 0,
    eveningReviewEnabled: true,
    eveningReviewHour: 21,
    eveningReviewMinute: 0,
    quietHoursEnabled: true,
    quietStartHour: 22,
    quietEndHour: 7,
    smartOverdueEscalation: true,
    autoSnoozeMinutes: 30,
    soundEnabled: true,
    vibrationEnabled: true,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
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

test("Unauthenticated user cannot read or write tasks or settings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set(validTaskPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").get()
  );
});

test("Owner can create, list, update, toggle completion, snooze, and delete tasks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tasksRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks");

  await assertSucceeds(tasksRef.doc("task_1").set(validTaskPayload(ALICE_UID)));
  await assertSucceeds(tasksRef.get());

  // Partial update: toggle completed
  await assertSucceeds(
    tasksRef.doc("task_1").update({
      completed: true,
      completedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update: snooze
  await assertSucceeds(
    tasksRef.doc("task_1").update({
      dueDateMillis: Date.now() + 1800000,
      snoozeCount: 1,
      reminderEnabled: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(tasksRef.doc("task_1").delete());
});

test("Cross-user access to tasks and settings is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("tasks").doc("bob_1").set(validTaskPayload(BOB_UID));
    await ctx.firestore().collection("users").doc(BOB_UID).collection("settings").doc("preferences").set(validSettingsPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tasks").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tasks").doc("bob_1").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("tasks").doc("bob_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("settings").doc("preferences").get()
  );
});

test("Rejects extra ghost fields, @DocumentId id field, invalid enums, future timestamps, and immutable field tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tasksRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks");

  // Extra id field forbidden
  await assertFails(tasksRef.doc("t_id").set({ ...validTaskPayload(ALICE_UID), id: "t_id" }));
  // Ghost field forbidden
  await assertFails(tasksRef.doc("t_ghost").set({ ...validTaskPayload(ALICE_UID), isAdmin: true }));
  // Invalid category
  await assertFails(tasksRef.doc("t_cat").set(validTaskPayload(ALICE_UID, { category: "UNKNOWN" })));
  // Empty title
  await assertFails(tasksRef.doc("t_empty").set(validTaskPayload(ALICE_UID, { title: "" })));
  // Future timestamp
  await assertFails(
    tasksRef.doc("t_future").set(validTaskPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Create valid task and verify immutable createdAt / userId cannot change
  await assertSucceeds(tasksRef.doc("t_immut").set(validTaskPayload(ALICE_UID)));
  await assertFails(
    tasksRef.doc("t_immut").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    tasksRef.doc("t_immut").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can manage notification settings only at preferences document", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const settingsRef = aliceDb.collection("users").doc(ALICE_UID).collection("settings");

  await assertSucceeds(settingsRef.doc("preferences").set(validSettingsPayload(ALICE_UID)));
  await assertSucceeds(settingsRef.doc("preferences").get());
  await assertSucceeds(
    settingsRef.doc("preferences").update({
      quietHoursEnabled: false,
      autoSnoozeMinutes: 15,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Wrong document id denied
  await assertFails(settingsRef.doc("other").set(validSettingsPayload(ALICE_UID)));
  // List on settings denied
  await assertFails(settingsRef.get());
  // Invalid hour range denied
  await assertFails(
    settingsRef.doc("preferences").update({
      morningDigestHour: 25,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
