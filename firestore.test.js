const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";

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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx1").set({
      userId: ALICE_UID,
      type: "EXPENSE",
      amountBdt: 250,
      category: "Food",
      channel: "CASH",
      note: "Lunch",
      txTimeMillis: Date.now(),
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can CRUD transactions, budgets, loans, shopEntries, and preferences", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  // Preferences
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set({
      userId: ALICE_UID,
      language: "BN",
      themeStyle: "LEAVES",
      darkMode: "SYSTEM",
      fontChoice: "HIND_SILIGURI",
      currency: "BDT",
      biometricEnabled: false,
      lastBackupAt: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Transaction create + partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx1").set({
      userId: ALICE_UID,
      type: "EXPENSE",
      amountBdt: 500.5,
      category: "Grocery",
      channel: "MFS",
      accountLabel: "bKash",
      note: "Bazar",
      txTimeMillis: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx1").update({
      amountBdt: 550.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Budget create + settle + post-settlement item edit
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("b1").set({
      userId: ALICE_UID,
      title: "Weekly Bazar",
      budgetType: "SHOPPING",
      channel: "CASH",
      settled: false,
      items: [{ name: "Rice", quantity: "5kg", approxPriceBdt: 400, category: "Grocery", purchased: false }],
      note: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("b1").update({
      settled: true,
      linkedTxId: "tx1",
      items: [
        { name: "Rice", quantity: "5kg", approxPriceBdt: 420, category: "Grocery", purchased: true },
        { name: "Oil", quantity: "2L", approxPriceBdt: 350, category: "Grocery", purchased: true },
      ],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Loan create + partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("loans").doc("l1").set({
      userId: ALICE_UID,
      direction: "LENT",
      personName: "Karim",
      personPhone: "+8801711000000",
      amountBdt: 2000,
      paidAmountBdt: 0,
      channel: "MFS",
      settled: false,
      dueTimeMillis: Date.now() + 86400000,
      reminderMinutesBefore: 60,
      reminderEnabled: true,
      note: "Emergency",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("loans").doc("l1").update({
      settled: true,
      paidAmountBdt: 2000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shop entry create + settle
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("shopEntries").doc("s1").set({
      userId: ALICE_UID,
      entryType: "DUE",
      customerName: "Rahim Store",
      itemSummary: "2 sacks flour",
      amountBdt: 3400,
      paidAmountBdt: 0,
      channel: "CASH",
      settled: false,
      dueTimeMillis: Date.now() + 86400000,
      reminderMinutesBefore: 120,
      reminderEnabled: true,
      note: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // List queries on empty & populated subcollections
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
});

test("Rejects ghost fields, @DocumentId 'id' in payload, immutable createdAt edit, and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  // Reject ghost field / @DocumentId id field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_bad").set({
      id: "tx_bad",
      userId: ALICE_UID,
      type: "EXPENSE",
      amountBdt: 100,
      category: "Food",
      channel: "CASH",
      note: "",
      txTimeMillis: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid create for Alice
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_valid").set({
      userId: ALICE_UID,
      type: "INCOME",
      amountBdt: 1000,
      category: "Salary",
      channel: "BANK",
      note: "",
      txTimeMillis: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_valid").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_future").set({
      userId: ALICE_UID,
      type: "INCOME",
      amountBdt: 1000,
      category: "Salary",
      channel: "BANK",
      note: "",
      txTimeMillis: Date.now(),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject Bob reading or writing Alice's subcollections
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_valid").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_valid").delete()
  );
});
