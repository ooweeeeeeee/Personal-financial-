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

function validProfile(uid, ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    bankBalance: 1885.0,
    expectedInflow: 750.0,
    monthlyExtra: 500.0,
    calcExtra: 500.0,
    seeded: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPayStream(uid, ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    personName: "Emili",
    payAmount: 1400.0,
    frequency: "BI_WEEKLY",
    sortOrder: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validBill(uid, ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    name: "CAR (ATLAS)",
    amount: 510.0,
    dueDay: 16,
    paid: true,
    debtBalance: 29333.84,
    debtType: "HARD",
    sortOrder: 8,
    createdAt: ts,
    updatedAt: ts,
  };
}

// --- 1. Unauthenticated Denials ---

test("Unauthenticated user cannot read or write finance_profile, pay_streams, or bills", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("finance_profile").doc("main").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("finance_profile").doc("main").set(validProfile(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("pay_streams").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("bills").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_1").set(validBill(ALICE_UID))
  );
});

// --- 2. Finance Profile Owner CRUD & Security Bounds ---

test("Owner can create, read, and partially update finance_profile; rejects shadow fields & immutable edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID).collection("finance_profile").doc("main");
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(profileRef.set(validProfile(ALICE_UID, created)));
  await assertSucceeds(profileRef.get());

  // Partial update mirroring Kotlin FinanceRepository.updateCurrentCalc
  await assertSucceeds(
    profileRef.update({
      bankBalance: 2100.5,
      expectedInflow: 850.0,
      calcExtra: 500.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update mirroring Kotlin FinanceRepository.updateMonthlyExtra with custom description
  await assertSucceeds(
    profileRef.update({
      monthlyExtra: 650.0,
      monthlyExtraDescription: "Freelance Design & Rental Cashback",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Clearing monthlyExtraDescription to empty string is allowed
  await assertSucceeds(
    profileRef.update({
      monthlyExtra: 500.0,
      monthlyExtraDescription: "",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // DailyPay: log a $100 advance with $3.49 fee
  await assertSucceeds(
    profileRef.update({
      dailyPayAdvanceTotal: 100.0,
      dailyPayFeesTotal: 3.49,
      dailyPayTransferCount: 1,
      dailyPayDefaultFee: 3.49,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // DailyPay: payday clear resets advances/fees while preserving variable default fee
  await assertSucceeds(
    profileRef.update({
      dailyPayAdvanceTotal: 0.0,
      dailyPayFeesTotal: 0.0,
      dailyPayTransferCount: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // DailyPay: reject negative advance total
  await assertFails(
    profileRef.update({
      dailyPayAdvanceTotal: -25.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // DailyPay: reject out-of-range fee > 10000
  await assertFails(
    profileRef.update({
      dailyPayDefaultFee: 15000.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject monthlyExtraDescription over 120 chars
  await assertFails(
    profileRef.update({
      monthlyExtraDescription: "A".repeat(121),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject non-string monthlyExtraDescription
  await assertFails(
    profileRef.update({
      monthlyExtraDescription: 12345,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt edit
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost / shadow field
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    profileRef.update({
      bankBalance: 100.0,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

// --- 3. Pay Streams Owner CRUD & Validation ---

test("Owner can create, list, update, delete pay_streams; rejects invalid frequency or spoofed userId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const streamsCol = aliceDb.collection("users").doc(ALICE_UID).collection("pay_streams");
  const created = new Date(Date.now() - 10000);

  // Empty list query must succeed
  await assertSucceeds(streamsCol.get());

  // Valid create
  await assertSucceeds(streamsCol.doc("emili_pay").set(validPayStream(ALICE_UID, created)));

  // Ordered query matching Kotlin repository
  await assertSucceeds(streamsCol.orderBy("sortOrder").get());

  // Valid partial update
  await assertSucceeds(
    streamsCol.doc("emili_pay").update({
      personName: "Emili",
      payAmount: 1500.0,
      frequency: "BI_WEEKLY",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid frequency enum
  await assertFails(
    streamsCol.doc("bad_freq").set({
      ...validPayStream(ALICE_UID, created),
      frequency: "DAILY",
    })
  );

  // Reject negative payAmount
  await assertFails(
    streamsCol.doc("neg_pay").set({
      ...validPayStream(ALICE_UID, created),
      payAmount: -50.0,
    })
  );

  // Reject @DocumentId 'id' inside payload
  await assertFails(
    streamsCol.doc("with_id").set({
      id: "with_id",
      ...validPayStream(ALICE_UID, created),
    })
  );

  // Valid delete
  await assertSucceeds(streamsCol.doc("emili_pay").delete());
});

// --- 4. Monthly Bills Owner CRUD, Actions & Validation ---

test("Owner can create, list, toggle paid, log debt payment, edit, and delete bills", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const billsCol = aliceDb.collection("users").doc(ALICE_UID).collection("bills");
  const created = new Date(Date.now() - 10000);

  // Empty collection list succeeds
  await assertSucceeds(billsCol.get());

  // Create valid bill
  await assertSucceeds(billsCol.doc("bill_atlas").set(validBill(ALICE_UID, created)));

  // Ordered list query matching Kotlin repository
  await assertSucceeds(billsCol.orderBy("sortOrder").get());

  // Action: toggle paid status
  await assertSucceeds(
    billsCol.doc("bill_atlas").update({
      paid: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action: log debt payment
  await assertSucceeds(
    billsCol.doc("bill_atlas").update({
      debtBalance: 28823.84,
      debtType: "HARD",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action: quick debt check-in with APR and autoUpdateDebt
  await assertSucceeds(
    billsCol.doc("bill_atlas").update({
      amount: 525.0,
      debtBalance: 28750.0,
      debtType: "HARD",
      apr: 6.49,
      autoUpdateDebt: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action: toggle paid with automatic debt balance deduction & billing cycle stamp
  await assertSucceeds(
    billsCol.doc("bill_atlas").update({
      paid: true,
      debtBalance: 28380.49,
      debtType: "HARD",
      lastAutoUpdatedCycle: "2026-11",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject out-of-range APR > 100
  await assertFails(
    billsCol.doc("bill_atlas").update({
      apr: 150.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Action: full edit
  await assertSucceeds(
    billsCol.doc("bill_atlas").update({
      name: "Car (Atlas)",
      amount: 515.0,
      dueDay: 16,
      paid: true,
      debtBalance: 28308.84,
      debtType: "HARD",
      apr: 6.49,
      autoUpdateDebt: true,
      sortOrder: 8,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid dueDay > 31
  await assertFails(
    billsCol.doc("bad_day").set({
      ...validBill(ALICE_UID, created),
      dueDay: 35,
    })
  );

  // Reject invalid debtType
  await assertFails(
    billsCol.doc("bad_debt").set({
      ...validBill(ALICE_UID, created),
      debtType: "MEDIUM",
    })
  );

  // Reject empty bill name
  await assertFails(
    billsCol.doc("empty_name").set({
      ...validBill(ALICE_UID, created),
      name: "",
    })
  );

  // Reject shadow field on bill update
  await assertFails(
    billsCol.doc("bill_atlas").update({
      paid: true,
      ghostField: "hack",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid delete
  await assertSucceeds(billsCol.doc("bill_atlas").delete());
});

function validExtraIncome(uid, ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    title: "Side Hustle Design",
    amount: 350.0,
    sourceNote: "Weekend client project",
    sortOrder: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSavingsGoal(uid, ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    name: "Car Tires & Maintenance",
    category: "VEHICLE",
    note: "New all-season tires and oil change",
    currentAmount: 225.0,
    targetAmount: 800.0,
    monthlyContribution: 100.0,
    sortOrder: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validMonthlySnapshot(uid, ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    monthLabel: "November 2026",
    cycleKey: "2026-11",
    bankBalance: 1885.0,
    expectedInflow: 750.0,
    calcExtra: 500.0,
    dailyPayDeduction: 0.0,
    leftForMonth: 845.0,
    combinedIncome: 6200.0,
    extraIncomeTotal: 500.0,
    totalBills: 4199.59,
    billsPaidTotal: 1909.59,
    billsToGoTotal: 2290.0,
    paidBillCount: 14,
    totalBillCount: 16,
    monthlyNetDiff: 2500.41,
    totalDebt: 39006.63,
    totalSavings: 225.0,
    note: "Saved extra for tires",
    billsSummary: "Rent $2,150.00 (To Go) • Geico $262.00 (Paid)",
    extraIncomeSummary: "Side Hustle Design $350.00",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validDailySpend(uid, ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    amount: 14.75,
    itemName: "Iced Coffee & Pastry",
    importance: "IMPULSE",
    spendDate: "2026-11-28",
    deductFromDailySafe: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

// --- 5. Extra Income Items CRUD & Validation ---

test("Owner can create, list, update, delete extra_incomes; rejects invalid fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const extraCol = aliceDb.collection("users").doc(ALICE_UID).collection("extra_incomes");
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(extraCol.get());
  await assertSucceeds(extraCol.doc("extra_1").set(validExtraIncome(ALICE_UID, created)));
  await assertSucceeds(extraCol.orderBy("sortOrder").get());

  await assertSucceeds(
    extraCol.doc("extra_1").update({
      title: "Freelance Logo Work",
      amount: 425.0,
      sourceNote: "Monthly retainer",
      sortOrder: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject empty title
  await assertFails(
    extraCol.doc("bad_title").set({
      ...validExtraIncome(ALICE_UID, created),
      title: "",
    })
  );

  // Reject negative amount
  await assertFails(
    extraCol.doc("neg_amt").set({
      ...validExtraIncome(ALICE_UID, created),
      amount: -10.0,
    })
  );

  // Reject immutable createdAt edit
  await assertFails(
    extraCol.doc("extra_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(extraCol.doc("extra_1").delete());
});

// --- 6. Savings Goals CRUD & Validation ---

test("Owner can create, list, deposit/update, and delete savings_goals; rejects bad category or shadow fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const goalsCol = aliceDb.collection("users").doc(ALICE_UID).collection("savings_goals");
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(goalsCol.get());
  await assertSucceeds(goalsCol.doc("goal_1").set(validSavingsGoal(ALICE_UID, created)));
  await assertSucceeds(goalsCol.orderBy("sortOrder").get());

  // Quick deposit partial update
  await assertSucceeds(
    goalsCol.doc("goal_1").update({
      currentAmount: 325.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Full goal edit
  await assertSucceeds(
    goalsCol.doc("goal_1").update({
      name: "Japan Trip Fund",
      category: "TRIP",
      note: "Flights and hotels",
      currentAmount: 500.0,
      targetAmount: 3000.0,
      monthlyContribution: 250.0,
      sortOrder: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid category
  await assertFails(
    goalsCol.doc("bad_cat").set({
      ...validSavingsGoal(ALICE_UID, created),
      category: "CRYPTO",
    })
  );

  // Reject negative currentAmount
  await assertFails(
    goalsCol.doc("goal_1").update({
      currentAmount: -50.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow field
  await assertFails(
    goalsCol.doc("goal_1").update({
      currentAmount: 600.0,
      shadow: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(goalsCol.doc("goal_1").delete());
});

// --- 7. Monthly Snapshots Archive CRUD & Validation ---

test("Owner can create, list, edit note, and delete monthly_snapshots; rejects immutable financial edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const snapCol = aliceDb.collection("users").doc(ALICE_UID).collection("monthly_snapshots");
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(snapCol.get());
  await assertSucceeds(snapCol.doc("snap_2026_11").set(validMonthlySnapshot(ALICE_UID, created)));
  await assertSucceeds(snapCol.orderBy("createdAt", "desc").get());

  // Allowed metadata note/label update
  await assertSucceeds(
    snapCol.doc("snap_2026_11").update({
      monthLabel: "Nov 2026",
      note: "Updated end-of-month reflection",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject tampering with archived financial numbers on update
  await assertFails(
    snapCol.doc("snap_2026_11").update({
      bankBalance: 99999.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject empty monthLabel
  await assertFails(
    snapCol.doc("bad_snap").set({
      ...validMonthlySnapshot(ALICE_UID, created),
      monthLabel: "",
    })
  );

  await assertSucceeds(snapCol.doc("snap_2026_11").delete());
});

// --- 8. Daily Spends CRUD & Validation ---

test("Owner can create, list, update, and delete daily_spends; rejects invalid importance, date, or amount", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spendCol = aliceDb.collection("users").doc(ALICE_UID).collection("daily_spends");
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(spendCol.get());
  await assertSucceeds(spendCol.doc("spend_1").set(validDailySpend(ALICE_UID, created)));
  await assertSucceeds(spendCol.orderBy("createdAt", "desc").get());

  // Valid edit switching from IMPULSE to NECESSITY and toggling deductFromDailySafe
  await assertSucceeds(
    spendCol.doc("spend_1").update({
      amount: 42.5,
      itemName: "Weekly Groceries",
      importance: "NECESSITY",
      spendDate: "2026-11-28",
      deductFromDailySafe: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject zero or negative amount
  await assertFails(
    spendCol.doc("zero_amt").set({
      ...validDailySpend(ALICE_UID, created),
      amount: 0.0,
    })
  );
  await assertFails(
    spendCol.doc("neg_amt").set({
      ...validDailySpend(ALICE_UID, created),
      amount: -5.0,
    })
  );

  // Reject invalid importance enum
  await assertFails(
    spendCol.doc("bad_imp").set({
      ...validDailySpend(ALICE_UID, created),
      importance: "LUXURY",
    })
  );

  // Reject invalid date format
  await assertFails(
    spendCol.doc("bad_date").set({
      ...validDailySpend(ALICE_UID, created),
      spendDate: "11/28/2026",
    })
  );

  // Reject empty itemName
  await assertFails(
    spendCol.doc("empty_item").set({
      ...validDailySpend(ALICE_UID, created),
      itemName: "",
    })
  );

  // Reject shadow field on update
  await assertFails(
    spendCol.doc("spend_1").update({
      amount: 10.0,
      extraShadow: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(spendCol.doc("spend_1").delete());
});

// --- 9. Multi-User Cross-Tenant Isolation (All Collections) ---

test("Authenticated user cannot read, list, update, or delete another user's financial data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = new Date(Date.now() - 10000);
    await db.collection("users").doc(BOB_UID).collection("finance_profile").doc("main").set(validProfile(BOB_UID, ts));
    await db.collection("users").doc(BOB_UID).collection("pay_streams").doc("s1").set(validPayStream(BOB_UID, ts));
    await db.collection("users").doc(BOB_UID).collection("extra_incomes").doc("e1").set(validExtraIncome(BOB_UID, ts));
    await db.collection("users").doc(BOB_UID).collection("bills").doc("b1").set(validBill(BOB_UID, ts));
    await db.collection("users").doc(BOB_UID).collection("savings_goals").doc("g1").set(validSavingsGoal(BOB_UID, ts));
    await db.collection("users").doc(BOB_UID).collection("monthly_snapshots").doc("m1").set(validMonthlySnapshot(BOB_UID, ts));
    await db.collection("users").doc(BOB_UID).collection("daily_spends").doc("d1").set(validDailySpend(BOB_UID, ts));
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(BOB_UID).collection("extra_incomes").get());
  await assertFails(unauthDb.collection("users").doc(BOB_UID).collection("savings_goals").get());
  await assertFails(unauthDb.collection("users").doc(BOB_UID).collection("monthly_snapshots").get());
  await assertFails(unauthDb.collection("users").doc(BOB_UID).collection("daily_spends").get());

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("finance_profile").doc("main").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("finance_profile").doc("main").update({
      bankBalance: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("pay_streams").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("extra_incomes").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("bills").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("bills").doc("b1").delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("savings_goals").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("savings_goals").doc("g1").delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("monthly_snapshots").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("monthly_snapshots").doc("m1").delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("daily_spends").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("daily_spends").doc("d1").delete());

  // Alice cannot spoof userId inside her own subcollections
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bills").doc("spoof").set(validBill(BOB_UID))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("extra_incomes").doc("spoof").set(validExtraIncome(BOB_UID))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("savings_goals").doc("spoof").set(validSavingsGoal(BOB_UID))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("monthly_snapshots").doc("spoof").set(validMonthlySnapshot(BOB_UID))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_spends").doc("spoof").set(validDailySpend(BOB_UID))
  );
});

// --- 10. Shared Household Partner Invite, Live Sync, Batch Writes & Unlink Revocation ---

test("Partner invite code sharing grants real-time shared ledger access, preserves attribution, and revokes cleanly on unlink", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const ts = new Date(Date.now() - 15000);
  const inviteCode = "A7K9M2";

  // Seed Alice's existing financial data (simulating wife's existing data on her phone)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("finance_profile").doc("main").set(validProfile(ALICE_UID, ts))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_rent").set(validBill(ALICE_UID, ts))
  );

  // Before linking, Bob cannot read or write Alice's ledger
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("finance_profile").doc("main").get()
  );

  // Bob cannot add himself as a partner without a valid invite code
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("partners").doc(BOB_UID).set({
      hostUid: ALICE_UID,
      partnerUid: BOB_UID,
      partnerName: "Andrew",
      partnerEmail: "andrew@example.com",
      hostName: "Emili",
      inviteCode,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice creates a 6-character invite code and saves her HOST household_config
  await assertSucceeds(
    aliceDb.collection("household_invites").doc(inviteCode).set({
      code: inviteCode,
      hostUid: ALICE_UID,
      hostName: "Emili",
      hostEmail: "emili@example.com",
      expiresAtMillis: Date.now() + 48 * 60 * 60 * 1000,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("household_config").doc("main").set({
      userId: ALICE_UID,
      mode: "HOST",
      activeHostUid: ALICE_UID,
      hostName: "Emili",
      displayName: "Emili",
      activeInviteCode: inviteCode,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Anti-enumeration: nobody can list all household_invites
  await assertFails(bobDb.collection("household_invites").get());

  // Exact lookup by code succeeds for Bob
  const inviteSnap = await assertSucceeds(bobDb.collection("household_invites").doc(inviteCode).get());
  if (!inviteSnap.exists || inviteSnap.data().hostUid !== ALICE_UID) {
    throw new Error("Expected invite code to resolve to Alice's UID");
  }

  // Bob atomically redeems the invite: creates partner doc, saves his PARTNER config, and deletes one-time invite
  const joinTs = new Date(Date.now() - 8000);
  const joinBatch = bobDb.batch();
  joinBatch.set(
    bobDb.collection("users").doc(ALICE_UID).collection("partners").doc(BOB_UID),
    {
      hostUid: ALICE_UID,
      partnerUid: BOB_UID,
      partnerName: "Andrew",
      partnerEmail: "andrew@example.com",
      hostName: "Emili",
      inviteCode,
      createdAt: joinTs,
      updatedAt: joinTs,
    }
  );
  joinBatch.set(
    bobDb.collection("users").doc(BOB_UID).collection("household_config").doc("main"),
    {
      userId: BOB_UID,
      mode: "PARTNER",
      activeHostUid: ALICE_UID,
      hostName: "Emili",
      displayName: "Andrew",
      activeInviteCode: "",
      createdAt: joinTs,
      updatedAt: joinTs,
    }
  );
  joinBatch.delete(bobDb.collection("household_invites").doc(inviteCode));
  await assertSucceeds(joinBatch.commit());

  // Charlie still cannot read Alice's ledger or reuse the consumed invite code
  await assertFails(
    charlieDb.collection("users").doc(ALICE_UID).collection("finance_profile").doc("main").get()
  );
  await assertFails(
    charlieDb.collection("users").doc(ALICE_UID).collection("partners").doc("charlie_789").set({
      hostUid: ALICE_UID,
      partnerUid: "charlie_789",
      partnerName: "Charlie",
      partnerEmail: "charlie@example.com",
      hostName: "Emili",
      inviteCode,
      createdAt: joinTs,
      updatedAt: joinTs,
    })
  );

  // Bob can now read & update Alice's shared ledger with partner attribution across all collections!
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("finance_profile").doc("main").get()
  );
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("finance_profile").doc("main").update({
      bankBalance: 2450.0,
      updatedByName: "Andrew",
      lastActionSummary: "Updated Bank balance to $2,450.00",
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // Bob toggles Alice's existing bill paid with attribution
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_rent").update({
      paid: false,
      updatedByName: "Andrew",
      updatedAt: new Date(Date.now() - 3500),
    })
  );

  // Bob logs a Daily Spend with loggedByUid and loggedByName on Alice's shared ledger
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("daily_spends").doc("spend_bob_1").set({
      userId: ALICE_UID,
      amount: 18.75,
      itemName: "Coffee & Bagels",
      importance: "IMPULSE",
      spendDate: "2026-11-28",
      deductFromDailySafe: true,
      loggedByUid: BOB_UID,
      loggedByName: "Andrew",
      updatedByName: "Andrew",
      createdAt: new Date(Date.now() - 3000),
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Alice edits Bob's spend amount, preserving Bob's original loggedByUid while recording Alice as updatedByName
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_spends").doc("spend_bob_1").update({
      amount: 19.50,
      updatedByName: "Emili",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Reject spoofing original loggedByUid on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_spends").doc("spend_bob_1").update({
      loggedByUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Bob can also perform multi-document batch updates (e.g. resetting multiple bills) on the shared ledger
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_2").set({
      ...validBill(ALICE_UID, joinTs),
      updatedByName: "Andrew",
    })
  );
  const bobMultiBatch = bobDb.batch();
  bobMultiBatch.update(
    bobDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_rent"),
    { paid: true, updatedByName: "Andrew", updatedAt: new Date(Date.now() - 1000) }
  );
  bobMultiBatch.update(
    bobDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_2"),
    { paid: false, updatedByName: "Andrew", updatedAt: new Date(Date.now() - 1000) }
  );
  await assertSucceeds(bobMultiBatch.commit());

  // Unlink revocation: Alice removes Bob from partners -> Bob immediately loses access while Alice keeps all data
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("partners").doc(BOB_UID).delete()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("finance_profile").doc("main").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("daily_spends").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("finance_profile").doc("main").get()
  );
});


