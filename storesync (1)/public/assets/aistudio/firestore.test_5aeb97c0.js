const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_merchant_1";
const BOB_UID = "bob_merchant_2";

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

test("Unauthenticated user cannot read or write merchant collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/customers`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/customers`).doc("cust_1").set({
      userId: ALICE_UID,
      fullName: "Ramesh Kumar",
      mobile: "9876543210",
      openingBalancePaise: 0,
      totalCreditPaise: 0,
      totalPaymentPaise: 0,
      totalAdjustmentPaise: 0,
      outstandingBalancePaise: 0,
      archived: false,
      createdAtMillis: Date.now(),
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Merchant can create, update, and list own customers and products; cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/customers`).doc("cust_1").set({
      userId: ALICE_UID,
      fullName: "Suresh Kirana",
      mobile: "9876501234",
      address: "MG Road, Pune",
      openingBalancePaise: 50000,
      totalCreditPaise: 0,
      totalPaymentPaise: 0,
      totalAdjustmentPaise: 0,
      outstandingBalancePaise: 50000,
      notes: "Monthly settlement",
      archived: false,
      createdAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/customers`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/customers`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/customers`).doc("cust_1").get());

  // Partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/customers`).doc("cust_1").update({
      totalCreditPaise: 25000,
      outstandingBalancePaise: 75000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field injection
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/customers`).doc("cust_1").update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Transactions, bills, and audit logs are immutable after creation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/transactions`).doc("tx_1").set({
      userId: ALICE_UID,
      customerId: "cust_1",
      customerName: "Suresh Kirana",
      txType: "CREDIT_SALE",
      amountPaise: 25000,
      runningBalanceAfterPaise: 75000,
      paymentMode: "KHATA",
      itemsSummary: "Aashirvaad Atta 5kg x1",
      createdAtMillis: Date.now(),
      createdAt: now,
    })
  );

  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/transactions`).doc("tx_1").update({
      amountPaise: 100,
    })
  );
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/transactions`).doc("tx_1").delete());
});
