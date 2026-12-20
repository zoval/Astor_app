const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_astor_01";
const BOB_UID = "bob_astor_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validDebtPayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    title: "Apartment Deposit",
    counterparty: "Marcus Vance",
    direction: "OWED_BY_ME",
    category: "RENT_BILLS",
    totalAmountCents: 200000,
    paidAmountCents: 0,
    dueDateMillis: Date.now() + 86400000 * 14,
    reminderEnabled: true,
    reminderDaysBefore: 3,
    notes: "Split security deposit",
    settled: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validPaymentPayload(userId, debtId, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId,
    debtId,
    debtTitle: "Apartment Deposit",
    counterparty: "Marcus Vance",
    direction: "OWED_BY_ME",
    amountCents: 50000,
    paidAtMillis: Date.now() - 3600000,
    method: "BANK_TRANSFER",
    note: "First installment",
    createdAt: now,
    ...overrides,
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

test("Unauthenticated users cannot read or write debts or payments", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("debts").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("payments").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("debts")
      .doc("debt_1")
      .set(validDebtPayload(ALICE_UID))
  );
});

test("Owner can create, list, partially update, and delete debts matching Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const debtsCol = aliceDb.collection("users").doc(ALICE_UID).collection("debts");

  // Create debt with optional dueDateMillis present
  await assertSucceeds(debtsCol.doc("debt_1").set(validDebtPayload(ALICE_UID)));

  // Create debt with optional dueDateMillis omitted (mirrors Kotlin filterValues { it != null })
  const noDueDate = validDebtPayload(ALICE_UID, {
    title: "Dinner Split",
    counterparty: "Elena Rostova",
    direction: "OWED_TO_ME",
    category: "PERSONAL",
    totalAmountCents: 8500,
    reminderEnabled: false,
  });
  delete noDueDate.dueDateMillis;
  await assertSucceeds(debtsCol.doc("debt_2").set(noDueDate));

  // List query matching Kotlin observeDebts()
  await assertSucceeds(debtsCol.get());

  // Partial payment balance update
  await assertSucceeds(
    debtsCol.doc("debt_1").update({
      paidAmountCents: 200000,
      settled: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reminder toggle update
  await assertSucceeds(
    debtsCol.doc("debt_1").update({
      reminderEnabled: false,
      reminderDaysBefore: 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Delete debt
  await assertSucceeds(debtsCol.doc("debt_2").delete());
});

test("Security bounds reject ghost fields, extra @DocumentId 'id', immutable mutations, overpayment, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const debtsCol = aliceDb.collection("users").doc(ALICE_UID).collection("debts");

  await assertSucceeds(debtsCol.doc("debt_1").set(validDebtPayload(ALICE_UID)));

  // Reject @DocumentId 'id' field in create payload
  await assertFails(
    debtsCol.doc("debt_id_bad").set(validDebtPayload(ALICE_UID, { id: "debt_id_bad" }))
  );

  // Shadow Update Test: ghost field rejected on create and update
  await assertFails(
    debtsCol.doc("debt_ghost").set(validDebtPayload(ALICE_UID, { isVerified: true }))
  );
  await assertFails(
    debtsCol.doc("debt_1").update({
      title: "Updated",
      isVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating immutable createdAt
  await assertFails(
    debtsCol.doc("debt_1").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject settled flag mismatch (paid < total but settled == true)
  await assertFails(
    debtsCol.doc("debt_1").update({
      paidAmountCents: 50000,
      settled: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject overpayment (paidAmountCents > totalAmountCents)
  await assertFails(
    debtsCol.doc("debt_1").update({
      paidAmountCents: 250000,
      settled: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    debtsCol
      .doc("debt_future")
      .set(validDebtPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );
});

test("Owner can record and delete payments linked to an existing debt; updates and orphan payments are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const debtsCol = aliceDb.collection("users").doc(ALICE_UID).collection("debts");
  const paymentsCol = aliceDb.collection("users").doc(ALICE_UID).collection("payments");

  // Orphan payment (non-existent debtId) must fail
  await assertFails(
    paymentsCol.doc("pay_orphan").set(validPaymentPayload(ALICE_UID, "missing_debt"))
  );

  // Seed parent debt first
  await assertSucceeds(debtsCol.doc("debt_1").set(validDebtPayload(ALICE_UID)));

  // Valid payment creation succeeds
  await assertSucceeds(
    paymentsCol.doc("pay_1").set(validPaymentPayload(ALICE_UID, "debt_1"))
  );

  // Queries matching Kotlin observePayments() and observePaymentsForDebt()
  await assertSucceeds(paymentsCol.orderBy("paidAtMillis", "desc").get());
  await assertSucceeds(paymentsCol.where("debtId", "==", "debt_1").get());

  // Payments are immutable (updates forbidden)
  await assertFails(paymentsCol.doc("pay_1").update({ amountCents: 99999 }));

  // Owner can delete/reverse a payment
  await assertSucceeds(paymentsCol.doc("pay_1").delete());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's debts or payments", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("debts")
      .doc("alice_debt")
      .set(validDebtPayload(ALICE_UID));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("payments")
      .doc("alice_pay")
      .set(validPaymentPayload(ALICE_UID, "alice_debt"));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("debts").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("debts").doc("alice_debt").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("debts")
      .doc("alice_debt")
      .update({ notes: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("payments").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("payments")
      .doc("alice_pay")
      .delete()
  );
});
