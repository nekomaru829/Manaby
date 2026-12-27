const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid";
const BOB = "bob_uid";
const EVE = "eve_uid";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "ハルト",
    dailyGoalMinutes: 60,
    totalStudyMinutes: 0,
    points: 0,
    streakDays: 0,
    highScore: 0,
    alertSoundEnabled: true,
    alertVibrateEnabled: true,
    reminderHour: 21,
    reminderMinute: 30,
    lastStudyDate: "",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validScore(name, mins = 25) {
  return {
    displayName: name,
    todayMinutes: mins,
    weeklyMinutes: mins,
    totalMinutes: mins,
    points: mins,
    lastDateKey: "2026-12-19",
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any Manaby data", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE).get());
  await assertFails(db.collection("users").doc(ALICE).set(validProfile(ALICE, ts)));
  await assertFails(db.collection("users").doc(ALICE).collection("sessions").get());
  await assertFails(db.collection("studyRooms").doc("ROOM01").get());
  await assertFails(db.collection("studyRooms").get());
});

test("User profile: owner CRUD works, cross-user and ghost fields fail, future timestamp fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const past = new Date(Date.now() - 5000);
  const future = new Date(Date.now() + 60000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE).set(validProfile(ALICE, past)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      dailyGoalMinutes: 90,
      points: 120,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user blocked
  await assertFails(bobDb.collection("users").doc(ALICE).get());
  await assertFails(bobDb.collection("users").doc(ALICE).update({ points: 9999 }));

  // Ghost field & list blocked
  await assertFails(aliceDb.collection("users").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      points: 130,
      updatedAt: future,
    })
  );
});

test("User subcollections: sessions, reviewItems, checklistItems, diaries isolate by owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const past = new Date(Date.now() - 5000);

  // Sessions
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("sessions").doc("s1").set({
      subject: "数学",
      durationMinutes: 30,
      earnedPoints: 30,
      note: "二次関数",
      dateKey: "2026-12-19",
      createdAt: past,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("sessions").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("sessions").get());

  // Review items (no `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("reviewItems").doc("r1").set({
      subject: "英語",
      question: "关系代名詞 which と that の違いは？",
      choices: ["A", "B", "C", "D"],
      answerIndex: 0,
      explanation: "非制限用法では that は使えません。",
      mistakePoint: "カンマ直後に that を選びやすい",
      hint: "カンマがあるか確認しよう",
      status: "NEEDS_REVIEW",
      wrongCount: 1,
      correctCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("reviewItems").doc("r1").update({
      status: "MASTERED",
      correctCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("reviewItems").doc("r2").set({
      id: "r2",
      subject: "数学",
      question: "Q",
      choices: [],
      answerIndex: -1,
      explanation: "E",
      mistakePoint: "",
      hint: "",
      status: "NEEDS_REVIEW",
      wrongCount: 0,
      correctCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Checklist items
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("checklistItems").doc("c1").set({
      title: "数学のワーク",
      category: "提出物",
      checked: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("checklistItems").doc("c1").update({
      checked: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Diary entries
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("diaries").doc("2026-12-19").set({
      dateKey: "2026-12-19",
      content: "今日はヒントのおかげで自力で解けた！",
      tomorrowGoalMinutes: 75,
      mood: "GREAT",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("StudyRooms: create, code lookup, friend join, self-only score update, and filtered list", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const past = new Date(Date.now() - 5000);

  // Alice creates room
  await assertSucceeds(
    aliceDb.collection("studyRooms").doc("AB12CD").set({
      roomCode: "AB12CD",
      roomName: "高3 放課後組",
      hostUid: ALICE,
      memberUids: [ALICE],
      memberScores: { [ALICE]: validScore("アリス", 45) },
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob looks up room by exact code and joins
  await assertSucceeds(bobDb.collection("studyRooms").doc("AB12CD").get());
  await assertSucceeds(
    bobDb.collection("studyRooms").doc("AB12CD").update({
      memberUids: [ALICE, BOB],
      [`memberScores.${BOB}`]: validScore("ボブ", 30),
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Bob updates ONLY his own score
  await assertSucceeds(
    bobDb.collection("studyRooms").doc("AB12CD").update({
      [`memberScores.${BOB}`]: validScore("ボブ", 60),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot tamper with Alice's score!
  await assertFails(
    bobDb.collection("studyRooms").doc("AB12CD").update({
      [`memberScores.${ALICE}`]: validScore("アリス", 0),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Filtered list query succeeds for member; unfiltered list fails
  await assertSucceeds(
    aliceDb.collection("studyRooms").where("memberUids", "array-contains", ALICE).get()
  );
  await assertFails(aliceDb.collection("studyRooms").get());

  // Non-member cannot overwrite room scores
  await assertFails(
    eveDb.collection("studyRooms").doc("AB12CD").update({
      [`memberScores.${ALICE}`]: validScore("ハッキング", 0),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Only host can delete
  await assertFails(bobDb.collection("studyRooms").doc("AB12CD").delete());
  await assertSucceeds(aliceDb.collection("studyRooms").doc("AB12CD").delete());
});

test("PublicProfiles, customization fields, and Follow/Follower zero-trust isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const past = new Date(Date.now() - 5000);

  // UserProfile customization update succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).set(validProfile(ALICE, past)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      friendCode: "MNB4K2",
      bio: "毎日コツコツ数学を頑張る！",
      equippedSkin: "skin_mint",
      equippedBg: "bg_sky",
      equippedEmote: "emote_fire",
      equippedAnim: "anim_float",
      ownedItems: ["skin_cobalt", "skin_mint", "bg_desk", "bg_sky", "emote_hi", "emote_fire", "anim_none", "anim_float"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // PublicProfile create by owner
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE).set({
      userId: ALICE,
      friendCode: "MNB4K2",
      displayName: "ハルト",
      bio: "毎日コツコツ数学を頑張る！",
      equippedSkin: "skin_mint",
      equippedBg: "bg_sky",
      equippedEmote: "emote_fire",
      equippedAnim: "anim_float",
      todayMinutes: 40,
      totalMinutes: 300,
      streakDays: 5,
      highScore: 600,
      updatedAt: past,
    })
  );

  // Bob can read Alice's publicProfile & capped list, but cannot tamper or run uncapped list
  await assertSucceeds(bobDb.collection("publicProfiles").doc(ALICE).get());
  await assertSucceeds(bobDb.collection("publicProfiles").where("friendCode", "==", "MNB4K2").limit(5).get());
  await assertSucceeds(bobDb.collection("publicProfiles").limit(12).get());
  await assertFails(bobDb.collection("publicProfiles").get());
  await assertFails(bobDb.collection("publicProfiles").limit(50).get());
  await assertFails(bobDb.collection("publicProfiles").doc(ALICE).update({ displayName: "乗っ取り", updatedAt: new Date(Date.now() - 1000) }));

  // Bob follows Alice: Bob creates /users/BOB/following/ALICE and /users/ALICE/followers/BOB
  await assertSucceeds(
    bobDb.collection("users").doc(BOB).collection("following").doc(ALICE).set({
      targetUid: ALICE,
      displayName: "ハルト",
      friendCode: "MNB4K2",
      createdAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE).collection("followers").doc(BOB).set({
      followerUid: BOB,
      displayName: "ボブ",
      createdAt: past,
    })
  );

  // Self-follow and spoofing another follower fail
  await assertFails(
    bobDb.collection("users").doc(BOB).collection("following").doc(BOB).set({
      targetUid: BOB,
      displayName: "ボブ",
      friendCode: "XXXXXX",
      createdAt: past,
    })
  );
  await assertFails(
    eveDb.collection("users").doc(ALICE).collection("followers").doc(BOB).set({
      followerUid: BOB,
      displayName: "偽装",
      createdAt: past,
    })
  );

  // Reading private following/followers is owner-only
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("followers").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("followers").get());
  await assertFails(eveDb.collection("users").doc(BOB).collection("following").get());

  // Unfollow succeeds for Bob
  await assertSucceeds(bobDb.collection("users").doc(BOB).collection("following").doc(ALICE).delete());
  await assertSucceeds(bobDb.collection("users").doc(ALICE).collection("followers").doc(BOB).delete());
});
