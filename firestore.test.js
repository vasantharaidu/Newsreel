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
const BOB_UID = "bob_news_02";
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

function sampleShort(userId, now) {
  return {
    userId,
    title: "Chennai Metro Phase 2 Update",
    sourceHeadline: "Chennai Metro Phase 2 corridor completes key trial run",
    sourceUrl: "https://example.com/news/metro",
    sourceName: "The Hindu",
    sourceAuthor: "Staff Reporter",
    sourcePublishedLabel: "2h ago",
    sourceImageUrl: "https://example.com/images/metro.jpg",
    sourceImageCredit: "The Hindu",
    videoFormatMode: "SHORT",
    language: "BILINGUAL",
    category: "Tamil Nadu",
    hook: "Big update for Chennai commuters today!",
    scriptBody: "சென்னை மெட்ரோ 2ம் கட்ட சோதனை ஓட்டம் வெற்றி. Chennai Metro Phase 2 trial run completed.",
    cta: "Subscribe for daily Tamil and English news shorts.",
    youtubeTitle: "Chennai Metro Phase 2 Big Update #Shorts",
    youtubeDescription: "Latest Tamil and English breaking update on Chennai Metro.",
    hashtags: ["#TamilNews", "#ChennaiMetro", "#Shorts"],
    backgroundPreset: "TECH",
    captions: [
      { startMs: 0, endMs: 2500, text: "Chennai Metro Phase 2!", accentWord: "Chennai" },
      { startMs: 2500, endMs: 6000, text: "சோதனை ஓட்டம் வெற்றி", accentWord: "வெற்றி" },
    ],
    editConfig: {
      layoutStyle: "TICKER_BROADCAST",
      captionAnimation: "POP_SCALE",
      sceneMotion: "KEN_BURNS_ZOOM",
      captionAccentColor: "AMBER_GOLD",
      musicTrack: "BREAKING_PULSE",
      customMusicFileName: "",
      musicVolume: 0.22,
      voiceVolume: 1.0,
      autoDuckMusic: true,
      captionScale: 1.0,
      playbackSpeed: 1.0,
      showTickerBar: true,
      showProgressBar: true,
      showWaveform: true,
    },
    localVoiceoverReady: false,
    audioDurationMs: 32000,
    status: "SCRIPT_READY",
    createdAt: now,
    updatedAt: now,
  };
}

function sampleVoiceProfile(userId, now) {
  return {
    userId,
    displayName: "My News Anchor Voice",
    provider: "ELEVENLABS",
    preferredLanguage: "BILINGUAL",
    elevenLabsVoiceId: "voice_abc123",
    sampleFileName: "my_sample.m4a",
    stability: 0.5,
    similarityBoost: 0.78,
    sampleDurationMs: 45000,
    status: "READY",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("shorts").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("shorts").doc("s1").set(sampleShort(ALICE_UID, now)));
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("voice_profiles").doc("v1").set(sampleVoiceProfile(ALICE_UID, now)));
});

test("Owner can create, list, partially update, and delete shorts", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const shortRef = alice.collection("users").doc(ALICE_UID).collection("shorts").doc("short_1");

  await assertSucceeds(shortRef.set(sampleShort(ALICE_UID, created)));
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("shorts").get());

  await assertSucceeds(
    shortRef.update({
      localVoiceoverReady: true,
      audioFileName: "short_1_voice.m4a",
      audioDurationMs: 42000,
      status: "VOICE_READY",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    shortRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId `id` field injection on create
  const withId = Object.assign({}, sampleShort(ALICE_UID, created), { id: "short_2" });
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("shorts").doc("short_2").set(withId)
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("shorts").doc("short_future").set(
      sampleShort(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  await assertSucceeds(shortRef.delete());
});

test("Cross-user access is strictly blocked", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("shorts").doc("bob_short").set(sampleShort(BOB_UID, now));
    await ctx.firestore().collection("users").doc(BOB_UID).collection("voice_profiles").doc("bob_voice").set(sampleVoiceProfile(BOB_UID, now));
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.collection("users").doc(BOB_UID).collection("shorts").get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("shorts").doc("bob_short").get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("voice_profiles").doc("bob_voice").get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("shorts").doc("bob_short").update({ title: "Hijacked", updatedAt: now }));
});

test("Owner can manage voice profiles and create validated export records", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("voice_profiles").doc("voice_1").set(sampleVoiceProfile(ALICE_UID, now))
  );

  // Export without parent short fails
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("exports").doc("exp_orphan").set({
      userId: ALICE_UID,
      shortId: "missing_short",
      formatKey: "SHORTS_9_16",
      width: 1080,
      height: 1920,
      durationMs: 32000,
      fileName: "short_9_16.mp4",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create parent short then export record
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("shorts").doc("short_parent").set(sampleShort(ALICE_UID, now))
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("exports").doc("exp_1").set({
      userId: ALICE_UID,
      shortId: "short_parent",
      formatKey: "SHORTS_9_16",
      width: 1080,
      height: 1920,
      durationMs: 32000,
      fileName: "short_9_16.mp4",
      srtFileName: "short_9_16.srt",
      vttFileName: "short_9_16.vtt",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject ghost field shadow update on voice profile
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("voice_profiles").doc("voice_1").update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
