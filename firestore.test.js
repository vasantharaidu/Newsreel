const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_news_01";
const ALICE_EMAIL = "alice@example.com";
const BOB_UID = "bob_news_02";
const ADMIN_UID = "admin_owner_01";
const ADMIN_EMAIL = "vasantharaidu@gmail.com";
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

function sampleCrashLog(userId, now, overrides = {}) {
  return Object.assign(
    {
      userId,
      exceptionType: "java.lang.OutOfMemoryError",
      message: "Failed to allocate video frame buffer",
      stackTrace: "at com.example.data.YouTubeVideoRenderer.render(YouTubeVideoRenderer.kt:120)",
      threadName: "DefaultDispatcher-worker-1",
      isFatal: false,
      appVersionName: "1.0",
      appVersionCode: 1,
      deviceManufacturer: "Google",
      deviceModel: "Pixel 8",
      androidRelease: "15",
      sdkInt: 35,
      supportedAbis: "arm64-v8a",
      lastScreen: "Export",
      lastAction: "Render 4K MP4",
      occurredAtMs: Date.now() - 5000,
      diagnosisCategory: "RENDER_CODEC_OOM",
      diagnosisSummary: "High-resolution video encoding exceeded device codec/heap memory.",
      rectificationAction: "Stepped default render quality down to 1080p @ 30fps and cleared stalled checkpoint.",
      rectificationStatus: "AUTO_RECTIFIED",
      autoTriggerSource: "STARTUP_AUTO_TRIGGER",
      rectifiedAtMs: Date.now() - 1000,
      autoRectified: true,
      createdAt: now,
      updatedAt: now,
    },
    overrides
  );
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("shorts").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("crash_logs").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("crash_logs").doc("c1").set(sampleCrashLog(ALICE_UID, now))
  );
  await assertFails(unauth.collection("access_requests").doc(ALICE_UID).get());
});

test("User-generated files (shorts, voice_profiles, exports) are strictly blocked from Firestore", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(alice.collection("users").doc(ALICE_UID).collection("shorts").get());
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("shorts").doc("s1").set({ userId: ALICE_UID, title: "Test", createdAt: now, updatedAt: now }));
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("voice_profiles").get());
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("voice_profiles").doc("v1").set({ userId: ALICE_UID, displayName: "Test", createdAt: now, updatedAt: now }));
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("exports").get());
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("exports").doc("e1").set({ userId: ALICE_UID, shortId: "s1", createdAt: now, updatedAt: now }));

  // Even admin cannot write user-generated collections to Firestore
  await assertFails(admin.collection("users").doc(ALICE_UID).collection("shorts").doc("s2").set({ userId: ALICE_UID, title: "Test", createdAt: now, updatedAt: now }));
});

test("Owner can log auto-rectified crashes and reconcile pending cloud crash logs", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const created = new Date(Date.now() - 10000);
  const crashRef = alice.collection("users").doc(ALICE_UID).collection("crash_logs").doc("crash_01");

  // Create crash log with pending status
  await assertSucceeds(
    crashRef.set(
      sampleCrashLog(ALICE_UID, created, {
        rectificationStatus: "PENDING",
        autoRectified: false,
        diagnosisSummary: "",
        rectificationAction: "",
      })
    )
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("crash_logs").get());

  // Auto-trigger reconciles rectification fields
  await assertSucceeds(
    crashRef.update({
      diagnosisCategory: "RENDER_CODEC_OOM",
      diagnosisSummary: "Auto-diagnosed codec OOM",
      rectificationAction: "Stepped down quality to 1080p",
      rectificationStatus: "AUTO_RECTIFIED",
      autoTriggerSource: "CLOUD_RECONCILE_TRIGGER",
      rectifiedAtMs: Date.now() - 1000,
      autoRectified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable field tampering on update
  await assertFails(
    crashRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    crashRef.update({
      exceptionType: "TamperedException",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp on create
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("crash_logs").doc("crash_future").set(
      sampleCrashLog(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Reject @DocumentId field injection on create
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("crash_logs").doc("crash_id").set(
      sampleCrashLog(ALICE_UID, created, { id: "crash_id" })
    )
  );

  await assertSucceeds(crashRef.delete());
});

test("Cross-user crash log access is blocked while admin can inspect", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("crash_logs").doc("bob_crash").set(
      sampleCrashLog(BOB_UID, created)
    );
  });

  const alice = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  await assertFails(alice.collection("users").doc(BOB_UID).collection("crash_logs").get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("crash_logs").doc("bob_crash").get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("crash_logs").doc("bob_crash").update({
    autoRectified: false,
    updatedAt: created,
  }));

  await assertSucceeds(admin.collection("users").doc(BOB_UID).collection("crash_logs").doc("bob_crash").get());
});

test("Access requests enforce owner pending creation and admin approval", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 5000);
  const reqRef = alice.collection("access_requests").doc(ALICE_UID);

  // Cannot self-approve
  await assertFails(
    reqRef.set({
      userId: ALICE_UID,
      email: ALICE_EMAIL,
      displayName: "Alice",
      note: "Please approve",
      status: "APPROVED",
      requestedAtMs: Date.now() - 5000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    reqRef.set({
      userId: ALICE_UID,
      email: ALICE_EMAIL,
      displayName: "Alice",
      note: "Please approve",
      status: "PENDING",
      requestedAtMs: Date.now() - 5000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    admin.collection("access_requests").doc(ALICE_UID).update({
      status: "APPROVED",
      reviewedBy: ADMIN_EMAIL,
      adminNote: "Welcome",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
