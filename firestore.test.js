const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = "demo-no-project";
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

test("Unauthenticated user cannot read videos", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("videos").get());
});

test("Authenticated user can create a valid video", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_1").set({
      userId: ALICE_UID,
      channelName: "Alice Channel",
      title: "My First Video",
      videoUrl: "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
      youtubeVideoId: "dQw4w9WgXcQ",
      thumbnailUrl: "https://img.youtube.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
      isShort: false,
      category: "Music",
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSeconds: 212,
      createdAt: new Date(),
    })
  );
});

test("User cannot forge another user's userId on video create", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("videos").doc("vid_bad").set({
      userId: BOB_UID,
      channelName: "Bob Impersonator",
      title: "Malicious Video",
      videoUrl: "https://www.youtube.com/watch?v=123",
      isShort: true,
      createdAt: new Date(),
    })
  );
});

test("Authenticated user can read public videos", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("videos").doc("vid_public").set({
      userId: BOB_UID,
      channelName: "Bob's Hub",
      title: "Public Video",
      videoUrl: "https://www.youtube.com/watch?v=abc",
      isShort: true,
      createdAt: new Date(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("videos").doc("vid_public").get());
});

test("User cannot modify another user's video details", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("videos").doc("bob_vid").set({
      userId: BOB_UID,
      channelName: "Bob's Hub",
      title: "Bob's Video",
      videoUrl: "https://www.youtube.com/watch?v=abc",
      isShort: false,
      createdAt: new Date(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("videos").doc("bob_vid").update({
      title: "Hacked by Alice",
    })
  );
});

test("User can manage their own liked videos", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("likes").doc("vid_1").set({
      videoId: "vid_1",
      userId: ALICE_UID,
      videoTitle: "Awesome Video",
      isShort: false,
      createdAt: new Date(),
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("likes").doc("vid_1").get()
  );
});
