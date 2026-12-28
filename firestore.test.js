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

function sampleBaseCv(uid, createdAt) {
  return {
    userId: uid,
    title: "Master Software Engineer CV",
    fileName: "master_cv.pdf",
    fileSizeBytes: 124560,
    pageCount: 2,
    localPdfPath: "/data/user/0/com.aistudio.cvatelier.kvrxmp/files/cvs/abc.pdf",
    contactHeader: "Alice Doe\nalice@example.com\nLondon, UK",
    extractedSummary: "Senior Android & Kotlin engineer with 8 years of experience.",
    extractedText: "EXPERIENCE\nStaff Engineer at Acme Corp (2022-Present)",
    detectedSkills: ["Kotlin", "Jetpack Compose", "Coroutines"],
    createdAt,
    updatedAt: createdAt,
  };
}

function sampleVariant(uid, baseCvId, createdAt) {
  return {
    userId: uid,
    baseCvId,
    baseCvTitle: "Master Software Engineer CV",
    jobTitle: "Staff Android Engineer",
    companyName: "Monzo",
    jobDescription: "Build reliable banking apps in Kotlin and Jetpack Compose.",
    contactHeader: "Alice Doe\nalice@example.com\nLondon, UK",
    tailoredHeadline: "Staff Android Engineer | Kotlin & Compose Specialist",
    tailoredSummary: "Product-focused Android engineer delivering scalable Compose experiences.",
    tailoredSkills: ["Kotlin", "Jetpack Compose", "Coroutines", "Testing"],
    tailoredExperience: ["Staff Engineer||Acme Corp||2022-Present||Led Compose migration\nReduced crashes by 45%"],
    tailoredEducation: "BSc Computer Science, University of Leeds",
    tailoredProjects: "CV Atelier — AI resume tailoring studio",
    atsMatchScore: 88,
    matchedKeywords: ["Kotlin", "Jetpack Compose"],
    missingKeywords: ["GraphQL"],
    tailorNotes: "Highlighted mobile architecture and Compose leadership.",
    tone: "TECHNICAL",
    status: "READY",
    createdAt,
    updatedAt: createdAt,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write cvs or variants", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(db.collection(`users/${ALICE_UID}/cvs`).get());
  await assertFails(db.doc(`users/${ALICE_UID}/cvs/cv_1`).set(sampleBaseCv(ALICE_UID, ts)));
  await assertFails(db.collection(`users/${ALICE_UID}/variants`).get());
  await assertFails(db.doc(`users/${ALICE_UID}/variants/var_1`).set(sampleVariant(ALICE_UID, "cv_1", ts)));
});

test("Owner can create, list, rename, and delete base CV matching Kotlin schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cvs").doc("cv_1").set(sampleBaseCv(ALICE_UID, ts))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cvs").orderBy("updatedAt", "desc").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cvs").doc("cv_1").update({
      title: "Updated Master CV",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Full Base CV content edit
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cvs").doc("cv_1").update({
      title: "Principal Engineer CV",
      contactHeader: "Alice Doe\nalice.new@example.com\nRemote",
      extractedSummary: "Updated summary for principal roles.",
      extractedText: "EXPERIENCE\nPrincipal Engineer at Acme",
      detectedSkills: ["Kotlin", "Compose", "Architecture"],
      updatedAt: new Date(Date.now() - 400),
    })
  );
  // Re-link local PDF metadata
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cvs").doc("cv_1").update({
      localPdfPath: "/data/user/0/com.aistudio.cvatelier.kvrxmp/files/cvs/relinked.pdf",
      fileName: "master_v2.pdf",
      fileSizeBytes: 185000,
      pageCount: 3,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  // Reject mixing PDF re-link with unrelated title mutation in one write
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cvs").doc("cv_1").update({
      title: "Mixed Edit",
      fileName: "mixed.pdf",
      updatedAt: new Date(Date.now() - 250),
    })
  );
  // Reject @DocumentId id field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cvs").doc("cv_2").set({
      ...sampleBaseCv(ALICE_UID, ts),
      id: "cv_2",
    })
  );
  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cvs").doc("cv_3").set(
      sampleBaseCv(ALICE_UID, new Date(Date.now() + 60000))
    )
  );
  // Reject immutable createdAt change
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cvs").doc("cv_1").update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );
  // Reject shadow field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cvs").doc("cv_1").update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cvs").doc("cv_1").delete()
  );
});

test("Owner can create, update status/content, and delete tailored variants", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("variants").doc("var_1").set(
      sampleVariant(ALICE_UID, "cv_1", ts)
    )
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("variants").orderBy("updatedAt", "desc").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("variants").doc("var_1").update({
      status: "APPLIED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("variants").doc("var_1").update({
      jobTitle: "Senior Staff Android Engineer",
      companyName: "Monzo Bank",
      contactHeader: "Alice Doe\nalice@example.com",
      tailoredHeadline: "Updated Headline",
      tailoredSummary: "Updated summary",
      tailoredSkills: ["Kotlin", "Compose"],
      tailoredExperience: ["Lead Engineer||Acme||2022-Now||Shipped v2"],
      tailoredEducation: "BSc CS",
      tailoredProjects: "CV Atelier",
      tailorNotes: "Adjusted focus",
      atsMatchScore: 93,
      matchedKeywords: ["Kotlin", "Compose", "Reliability"],
      missingKeywords: [],
      status: "APPLIED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Reject invalid status enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("variants").doc("var_1").update({
      status: "SUBMITTED",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  // Reject invalid baseCvId mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("variants").doc("var_1").update({
      baseCvId: "other_cv",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  // Reject ATS score > 100
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("variants").doc("var_2").set({
      ...sampleVariant(ALICE_UID, "cv_1", ts),
      atsMatchScore: 150,
    })
  );
  // Allow creating full-fidelity variant with certifications, languages, awards, references, and attached pages
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("variants").doc("var_full").set({
      ...sampleVariant(ALICE_UID, "cv_1", ts),
      tailoredCertifications: "AWS Solutions Architect — Associate\nPMP Certified",
      tailoredLanguages: "English (Native), Shona (Fluent)",
      tailoredAwards: "Employee of the Year 2024",
      tailoredReferences: "Available upon request",
      attachedPageIndices: [2, 3],
    })
  );
  // Allow updating attached certificate page indices independently
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("variants").doc("var_full").update({
      attachedPageIndices: [2, 3, 4],
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Cross-user access to cvs and variants is strictly denied", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${BOB_UID}/cvs/bob_cv`).set(sampleBaseCv(BOB_UID, ts));
    await db.doc(`users/${BOB_UID}/variants/bob_var`).set(sampleVariant(BOB_UID, "bob_cv", ts));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.doc(`users/${BOB_UID}/cvs/bob_cv`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/cvs`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/cvs/bob_cv`).update({ title: "Hijacked", updatedAt: ts }));
  await assertFails(aliceDb.doc(`users/${BOB_UID}/variants/bob_var`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/variants`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/variants/bob_var`).delete());
});

function sampleApplication(uid, variantId, createdAt) {
  const nowMs = Date.now();
  return {
    userId: uid,
    variantId,
    jobTitle: "Staff Android Engineer",
    companyName: "Monzo",
    channel: "GMAIL",
    stage: "SENT",
    recipientEmail: "careers@monzo.com",
    recipientPhone: "",
    subject: "Application: Staff Android Engineer — Monzo",
    coverMessage: "Dear Monzo Hiring Team, please find my tailored CV attached.",
    atsMatchScore: 88,
    appliedAtMs: nowMs - 3600 * 1000,
    followUpDueMs: nowMs + 5 * 24 * 3600 * 1000,
    followUpCount: 0,
    nextAction: "Follow up if no reply",
    notes: "Found via LinkedIn; referral pending.",
    createdAt,
    updatedAt: createdAt,
  };
}

test("Owner can create, list, update stage/follow-up, and delete tracked applications", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("applications").doc("app_1").set(
      sampleApplication(ALICE_UID, "var_1", ts)
    )
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("applications").orderBy("updatedAt", "desc").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("applications").doc("app_1").update({
      stage: "INTERVIEW",
      nextAction: "Technical interview on Thursday",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("applications").doc("app_1").update({
      followUpCount: 1,
      followUpDueMs: Date.now() + 5 * 24 * 3600 * 1000,
      nextAction: "Follow up #1 sent via Gmail",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Reject invalid stage enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("applications").doc("app_1").update({
      stage: "HIRED_MAGIC",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  // Reject invalid channel enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("applications").doc("app_2").set({
      ...sampleApplication(ALICE_UID, "", ts),
      channel: "TELEGRAM",
    })
  );
  // Reject immutable variantId mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("applications").doc("app_1").update({
      variantId: "var_other",
      updatedAt: new Date(Date.now() - 250),
    })
  );
  // Reject followUpCount > 50
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("applications").doc("app_1").update({
      followUpCount: 99,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("applications").doc("app_1").delete()
  );
});

test("Unauthenticated and cross-user access to applications is strictly denied", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${BOB_UID}/applications/bob_app`).set(sampleApplication(BOB_UID, "bob_var", ts));
  });

  const anonDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(anonDb.collection(`users/${BOB_UID}/applications`).get());
  await assertFails(anonDb.doc(`users/${BOB_UID}/applications/anon_app`).set(sampleApplication(BOB_UID, "", ts)));

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.doc(`users/${BOB_UID}/applications/bob_app`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/applications`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/applications/bob_app`).update({ stage: "REJECTED", updatedAt: ts }));
  await assertFails(aliceDb.doc(`users/${BOB_UID}/applications/bob_app`).delete());
});
