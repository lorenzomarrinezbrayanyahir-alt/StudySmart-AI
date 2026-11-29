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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user: denied across all user subcollections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/studyBlocks`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/examDecks`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/examAttempts`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/wordSearchScores`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/customWordPacks`).get());

  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/studyBlocks`).doc("block_1").set({
      title: "Repaso Cálculo",
      subject: "Matemáticas",
      dayOfWeek: 1,
      startTime: "16:00",
      durationMinutes: 45,
      completed: false,
      focusMinutesLogged: 0,
      priority: "ALTA",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("StudyBlocks: valid create, partial updates, and security bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  const blockRef = aliceDb.collection(`users/${ALICE_UID}/studyBlocks`).doc("block_1");
  await assertSucceeds(
    blockRef.set({
      title: "Derivadas e Integrales",
      subject: "Matemáticas",
      dayOfWeek: 2,
      startTime: "18:00",
      durationMinutes: 60,
      completed: false,
      focusMinutesLogged: 0,
      priority: "ALTA",
      createdAt: past,
      updatedAt: past,
    })
  );

  // List succeeds for owner
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/studyBlocks`).get());

  // Partial toggle completion
  await assertSucceeds(
    blockRef.update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial log focus minutes
  await assertSucceeds(
    blockRef.update({
      focusMinutesLogged: 25,
      completed: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field (@DocumentId id)
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/studyBlocks`).doc("block_2").set({
      id: "block_2",
      title: "Física",
      subject: "Física",
      dayOfWeek: 3,
      startTime: "10:00",
      durationMinutes: 30,
      completed: false,
      focusMinutesLogged: 0,
      priority: "MEDIA",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/studyBlocks`).doc("block_3").set({
      title: "Física",
      subject: "Física",
      dayOfWeek: 3,
      startTime: "10:00",
      durationMinutes: 30,
      completed: false,
      focusMinutesLogged: 0,
      priority: "MEDIA",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    blockRef.update({
      completed: false,
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Cross-user Bob denied
  await assertFails(bobDb.collection(`users/${ALICE_UID}/studyBlocks`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/studyBlocks`).doc("block_1").get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/studyBlocks`).doc("block_1").update({
      completed: false,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/studyBlocks`).doc("block_1").delete());
});

test("ExamDecks and Questions: relational parent check and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Orphan question without parent deck must fail
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/examDecks/missing_deck/questions`)
      .doc("q_1")
      .set({
        prompt: "¿Cuánto es 2+2?",
        options: ["3", "4", "5", "6"],
        correctIndex: 1,
        explanation: "Suma básica.",
        createdAt: past,
        updatedAt: past,
      })
  );

  // Create parent deck
  const deckRef = aliceDb.collection(`users/${ALICE_UID}/examDecks`).doc("deck_1");
  await assertSucceeds(
    deckRef.set({
      title: "Parcial de Biología",
      subject: "Biología",
      durationMinutes: 20,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Create valid question under existing deck
  const qRef = deckRef.collection("questions").doc("q_1");
  await assertSucceeds(
    qRef.set({
      prompt: "¿Qué orgánulo produce ATP?",
      options: ["Ribosoma", "Mitocondria", "Aparato de Golgi", "Lisosoma"],
      correctIndex: 1,
      explanation: "La mitocondria realiza la respiración celular.",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Invalid correctIndex out of range fails
  await assertFails(
    deckRef.collection("questions").doc("q_bad").set({
      prompt: "Pregunta inválida",
      options: ["A", "B"],
      correctIndex: 3,
      explanation: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // List questions succeeds for owner, fails for Bob
  await assertSucceeds(deckRef.collection("questions").get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/examDecks/deck_1/questions`).get());
});

test("ExamAttempts, WordSearchScores, and CustomWordPacks: create/list/immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  const attemptRef = aliceDb.collection(`users/${ALICE_UID}/examAttempts`).doc("att_1");
  await assertSucceeds(
    attemptRef.set({
      deckTitle: "Simulacro Historia",
      subject: "Historia",
      score: 8,
      totalQuestions: 10,
      elapsedSeconds: 320,
      passed: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  // Attempts are immutable
  await assertFails(attemptRef.update({ score: 10 }));

  const scoreRef = aliceDb.collection(`users/${ALICE_UID}/wordSearchScores`).doc("ws_1");
  await assertSucceeds(
    scoreRef.set({
      category: "Biología Celular",
      wordsFound: 8,
      totalWords: 8,
      elapsedSeconds: 95,
      hintsUsed: 1,
      scorePoints: 850,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(scoreRef.update({ scorePoints: 99999 }));

  const packRef = aliceDb.collection(`users/${ALICE_UID}/customWordPacks`).doc("pack_1");
  await assertSucceeds(
    packRef.set({
      title: "Vocabulario Química",
      words: ["ATOMO", "ENLACE", "MOLECULA", "ION"],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Update pack succeeds for owner
  await assertSucceeds(
    packRef.update({
      title: "Vocabulario Química Orgánica",
      words: ["ATOMO", "ENLACE", "MOLECULA", "CARBONO"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Too few words fails
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/customWordPacks`).doc("pack_bad").set({
      title: "Corto",
      words: ["UNO", "DOS"],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob denied
  await assertFails(bobDb.collection(`users/${ALICE_UID}/wordSearchScores`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/customWordPacks`).get());
});

test("GameStats WordSearchStreak: create, toggle, increment, and security bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  const streakRef = aliceDb.collection(`users/${ALICE_UID}/gameStats`).doc("wordSearch");
  await assertSucceeds(
    streakRef.set({
      streakEnabled: true,
      currentStreak: 0,
      bestStreak: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Update streak on win
  await assertSucceeds(
    streakRef.update({
      streakEnabled: true,
      currentStreak: 3,
      bestStreak: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    streakRef.update({
      currentStreak: 4,
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject negative streak
  await assertFails(
    streakRef.update({
      currentStreak: -1,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Cross-user Bob denied
  await assertFails(bobDb.collection(`users/${ALICE_UID}/gameStats`).doc("wordSearch").get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/gameStats`).doc("wordSearch").update({
      currentStreak: 99,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

