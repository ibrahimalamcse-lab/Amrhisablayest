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

test("Owner can CRUD preferences, transactions, budgets, loans, shopEntries, categories, and savedItems", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  // Preferences (including new themes & autoSyncEnabled)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set({
      userId: ALICE_UID,
      language: "BN",
      themeStyle: "COBALT_GOLD",
      darkMode: "SYSTEM",
      fontChoice: "HIND_SILIGURI",
      fontScale: 1.0,
      currency: "BDT",
      biometricEnabled: false,
      swipeToDeleteEnabled: true,
      autoSyncEnabled: true,
      hideHomeAmounts: false,
      hideScreenshotAmounts: true,
      homeBlurLevelDp: 12.0,
      lastBackupAt: Date.now(),
      lastDriveBackupAt: 0,
      lastCloudSyncAt: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").update({
      autoSyncEnabled: false,
      hideHomeAmounts: true,
      hideScreenshotAmounts: false,
      homeBlurLevelDp: 24.0,
      themeStyle: "ROYAL_VIOLET",
      updatedAt: new Date(Date.now() - 500),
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

  // Budget create + item actualPriceBdt + settle (both with and without linkedTxId)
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
        { name: "Rice", quantity: "5kg", approxPriceBdt: 400, actualPriceBdt: 420, category: "Grocery", purchased: true },
        { name: "Oil", quantity: "2L", approxPriceBdt: 350, actualPriceBdt: 340, category: "Grocery", purchased: true },
      ],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Copy budget and settle without adding expense to main account (no linkedTxId)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("b2_copy").set({
      userId: ALICE_UID,
      title: "Weekly Bazar (Copy)",
      budgetType: "SHOPPING",
      channel: "CASH",
      settled: true,
      items: [{ name: "Rice", quantity: "5kg", approxPriceBdt: 400, actualPriceBdt: 410, category: "Grocery", purchased: true }],
      note: "",
      createdAt: ts,
      updatedAt: ts,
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

  // Shop entry create + continuous hisab update (add due & partial payment)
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
      history: [{ id: "h1", deltaType: "INITIAL", amountBdt: 3400, channel: "CASH", note: "Opening", timeMillis: Date.now() }],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("shopEntries").doc("s1").update({
      amountBdt: 4000,
      paidAmountBdt: 1500,
      settled: false,
      history: [
        { id: "h1", deltaType: "INITIAL", amountBdt: 3400, channel: "CASH", note: "Opening", timeMillis: Date.now() },
        { id: "h2", deltaType: "DUE_ADDED", amountBdt: 600, channel: "CASH", note: "Sugar", timeMillis: Date.now() },
        { id: "h3", deltaType: "PAYMENT", amountBdt: 1500, channel: "MFS", note: "bKash", timeMillis: Date.now() }
      ],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Talikhata books & entries
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("books").doc("bk1").set({
      userId: ALICE_UID,
      name: "Pharmacy Business",
      bookType: "BUSINESS",
      description: "Daily counter khata",
      archived: false,
      updatedMillis: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookEntries").doc("be1").set({
      userId: ALICE_UID,
      bookId: "bk1",
      entryType: "DUE_GIVEN",
      titleOrPerson: "Kamal Uddin",
      phone: "+8801712000000",
      amountBdt: 1800,
      paidAmountBdt: 500,
      settled: false,
      channel: "CASH",
      note: "Medicine credit",
      entryTimeMillis: Date.now(),
      history: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Separate Savings Vault (Gold & Bank)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savings").doc("sav_gold").set({
      userId: ALICE_UID,
      title: "Family Gold",
      category: "GOLD",
      institution: "Bank Locker",
      accountNumber: "L-204",
      balanceBdt: 260000,
      targetBdt: 500000,
      goldQuantity: 2.0,
      goldUnit: "VORI",
      interestRateNote: "22K",
      note: "Savings gold",
      updatedMillis: Date.now(),
      history: [{ id: "sh1", deltaType: "DEPOSIT", amountBdt: 260000, channel: "CASH", note: "Initial", timeMillis: Date.now() }],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Categories & savedItems
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").doc("cat_food").set({
      userId: ALICE_UID,
      name: "Food",
      txType: "EXPENSE",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedItems").doc("item_rice").set({
      userId: ALICE_UID,
      name: "Rice",
      defaultCategory: "Grocery",
      lastPriceBdt: 400,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("books").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savings").get()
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
