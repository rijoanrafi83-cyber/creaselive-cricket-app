const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_cricket_123";
const BOB_UID = "bob_cricket_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, now) {
  return {
    userId: uid,
    displayName: "Virat Sharma",
    playerRole: "ALL_ROUNDER",
    battingStyle: "RIGHT_HAND",
    bowlingStyle: "MEDIUM",
    favoriteTeam: "India",
    matchesPlayed: 12,
    careerRuns: 486,
    careerBallsFaced: 390,
    highestScore: 89,
    careerOuts: 9,
    careerFours: 46,
    careerSixes: 18,
    fifties: 4,
    hundreds: 0,
    careerWickets: 15,
    careerBallsBowled: 210,
    careerRunsConceded: 245,
    fiveWicketHauls: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function validMatch(uid, now) {
  return {
    userId: uid,
    title: "IND vs AUS 3rd T20I",
    format: "T20I",
    venue: "MCG Melbourne",
    teamA: "India",
    teamACode: "IND",
    teamB: "Australia",
    teamBCode: "AUS",
    totalOvers: 20,
    maxOversPerBowler: 4,
    tossWinner: "India",
    tossDecision: "BAT",
    status: "LIVE",
    currentInnings: 1,
    innings1Score: 42,
    innings1Wickets: 1,
    innings1Balls: 24,
    innings1Team: "India",
    innings2Score: 0,
    innings2Wickets: 0,
    innings2Balls: 0,
    innings2Team: "Australia",
    target: 0,
    resultText: "1st Innings in progress",
    streamUrl: "",
    snapshotJson: "{}",
    createdAt: now,
    updatedAt: now,
  };
}

function validBall(uid, now) {
  return {
    userId: uid,
    sequence: 1,
    innings: 1,
    overNumber: 0,
    ballInOver: 1,
    displayLabel: "4",
    batterName: "R. Sharma",
    bowlerName: "M. Starc",
    runsBat: 4,
    extraRuns: 0,
    extraType: "NONE",
    wicket: false,
    wicketType: "",
    dismissedBatter: "",
    milestoneTag: "",
    commentary: "FOUR! Crisp cover drive to the ropes.",
    teamScoreAfter: 4,
    teamWicketsAfter: 0,
    createdAt: now,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("matches").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("matches")
      .doc("match_1")
      .set(validMatch(ALICE_UID, now))
  );
});

test("Owner can create, read, and update own UserProfile; cross-user blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());

  // Partial update preserves createdAt and userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Virat K.",
      careerRuns: 550,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      careerRuns: 600,
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Owner can score matches, lock COMPLETED status, and log ball-by-ball commentary", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const matchRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("matches")
    .doc("match_01");

  await assertSucceeds(matchRef.set(validMatch(ALICE_UID, created)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("matches").get()
  );

  // Reject `@DocumentId` id field in write payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("matches")
      .doc("match_02")
      .set({ ...validMatch(ALICE_UID, created), id: "match_02" })
  );

  // Create and list ball commentary
  const ballRef = matchRef.collection("balls").doc("ball_0001");
  await assertSucceeds(ballRef.set(validBall(ALICE_UID, created)));
  await assertSucceeds(matchRef.collection("balls").orderBy("sequence", "desc").get());
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("matches")
      .doc("match_01")
      .collection("balls")
      .get()
  );

  // Ball updates are immutable
  await assertFails(ballRef.update({ runsBat: 6 }));

  // Undo can delete ball while match is LIVE, then re-record it
  await assertSucceeds(ballRef.delete());
  await assertSucceeds(ballRef.set(validBall(ALICE_UID, created)));

  // Update match to completed
  await assertSucceeds(
    matchRef.update({
      status: "COMPLETED",
      resultText: "India won by 6 wickets",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Completed match rejects score tampering but allows streamUrl update
  await assertFails(
    matchRef.update({
      innings1Score: 999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    matchRef.update({
      streamUrl: "https://example.com/highlights.mp4",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Completed match rejects creating new balls or deleting existing balls
  await assertFails(
    matchRef.collection("balls").doc("ball_0002").set(validBall(ALICE_UID, created))
  );
  await assertFails(ballRef.delete());

  // After parent match deletion, child ball cleanup is permitted
  await assertSucceeds(matchRef.delete());
  await assertSucceeds(ballRef.delete());
});
