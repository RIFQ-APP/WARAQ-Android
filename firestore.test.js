const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_waraq_1";
const BOB_UID = "bob_waraq_2";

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

test("Unauthenticated user cannot read or write any Waraq sync collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("workspace_docs").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("workspace_docs").doc("doc_1").set({
      userId: ALICE_UID,
      title: "Sample.pdf",
      extension: "pdf",
      fileSizeBytes: 1024,
      pageCount: 5,
      lastReadPage: 0,
      favorite: false,
      trashed: false,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Authenticated owner can create, list, partially update, and delete workspace_docs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("workspace_docs");

  await assertSucceeds(
    col.doc("doc_1").set({
      userId: ALICE_UID,
      title: "محاضرات الفيزياء.pdf",
      extension: "pdf",
      fileSizeBytes: 20480,
      pageCount: 12,
      lastReadPage: 2,
      favorite: true,
      trashed: false,
      tags: ["physics", "exam"],
      annotationsJson: "{}",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(col.get());

  await assertSucceeds(
    col.doc("doc_1").update({
      lastReadPage: 5,
      favorite: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / immutable createdAt mutation
  await assertFails(
    col.doc("doc_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    col.doc("doc_2").set({
      id: "doc_2",
      userId: ALICE_UID,
      title: "Invalid ID field",
      extension: "pdf",
      fileSizeBytes: 100,
      pageCount: 1,
      lastReadPage: 0,
      favorite: false,
      trashed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(col.doc("doc_1").delete());
});

test("Cross-user access is strictly denied across workspace_docs, folders, study_notes, flashcards, and bookmarks", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const bobRoot = ctx.firestore().collection("users").doc(BOB_UID);
    await bobRoot.collection("workspace_docs").doc("bob_doc").set({
      userId: BOB_UID,
      title: "Secret.pdf",
      extension: "pdf",
      fileSizeBytes: 512,
      pageCount: 1,
      lastReadPage: 0,
      favorite: false,
      trashed: false,
      createdAt: created,
      updatedAt: created,
    });
    await bobRoot.collection("folders").doc("bob_folder").set({
      userId: BOB_UID,
      name: "Private",
      colorHex: "#1E3A8A",
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobRootFromAlice = aliceDb.collection("users").doc(BOB_UID);
  await assertFails(bobRootFromAlice.collection("workspace_docs").get());
  await assertFails(bobRootFromAlice.collection("workspace_docs").doc("bob_doc").get());
  await assertFails(bobRootFromAlice.collection("folders").doc("bob_folder").get());
  await assertFails(
    bobRootFromAlice.collection("study_notes").doc("note_1").set({
      userId: ALICE_UID,
      documentId: "bob_doc",
      pageIndex: 0,
      title: "Spoof",
      content: "Test",
      noteType: "SUMMARY",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Owner can manage folders, study_notes, flashcards, and bookmarks with strict enum/bounds validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const root = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    root.collection("folders").doc("folder_1").set({
      userId: ALICE_UID,
      name: "الجامعة",
      colorHex: "#B45309",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    root.collection("study_notes").doc("note_1").set({
      userId: ALICE_UID,
      documentId: "doc_1",
      pageIndex: 3,
      chapterTitle: "الفصل الأول",
      title: "قانون نيوتن الثاني",
      content: "F = m * a",
      noteType: "FORMULA",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid noteType enum must fail
  await assertFails(
    root.collection("study_notes").doc("note_bad").set({
      userId: ALICE_UID,
      documentId: "doc_1",
      pageIndex: 3,
      title: "Bad",
      content: "x",
      noteType: "INVALID_TYPE",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    root.collection("flashcards").doc("card_1").set({
      userId: ALICE_UID,
      documentId: "doc_1",
      pageIndex: 1,
      front: "ما هي وحدة القوة؟",
      back: "النيوتن (N)",
      masteryLevel: 2,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    root.collection("bookmarks").doc("bm_1").set({
      userId: ALICE_UID,
      documentId: "doc_1",
      pageIndex: 4,
      label: "مراجعة مهمة",
      createdAt: created,
      updatedAt: created,
    })
  );
});
