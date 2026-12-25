const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "dealer_alice_123";
const BOB_UID = "dealer_bob_456";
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

test("Unauthenticated users cannot read or write dealer data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("memos").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("products").doc("p1").set({
      brand: "Samsung",
      modelName: "Galaxy A16",
      variant: "6/128GB",
      buyPrice: 18000,
      sellPrice: 19500,
      stockQty: 10,
      lowStockThreshold: 2,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create product, update price with history, and adjust stock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 10000);
  const now = new Date(Date.now() - 1000);

  const productRef = aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1");
  await assertSucceeds(
    productRef.set({
      brand: "Xiaomi",
      modelName: "Redmi Note 14",
      variant: "8/128GB",
      buyPrice: 20000,
      sellPrice: 22000,
      stockQty: 15,
      lowStockThreshold: 3,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Price update action
  await assertSucceeds(
    productRef.update({
      buyPrice: 21000,
      sellPrice: 23200,
      updatedAt: now,
    })
  );

  // Price history entry (immutable)
  const histRef = productRef.collection("priceHistory").doc("hist_1");
  await assertSucceeds(
    histRef.set({
      productId: "prod_1",
      oldBuyPrice: 20000,
      newBuyPrice: 21000,
      oldSellPrice: 22000,
      newSellPrice: 23200,
      reason: "Company rate hike",
      createdAt: now,
    })
  );
  await assertFails(histRef.update({ reason: "tampered" }));
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").collection("priceHistory").doc("hist_1").delete());
  await assertSucceeds(histRef.delete());

  // Stock update action
  await assertSucceeds(
    productRef.update({
      stockQty: 12,
      updatedAt: now,
    })
  );

  // Reject ghost field & negative stock & immutable createdAt tamper
  await assertFails(
    productRef.update({
      stockQty: -1,
      updatedAt: now,
    })
  );
  await assertFails(
    productRef.update({
      brand: "Hack",
      ghostField: true,
      updatedAt: now,
    })
  );
  await assertFails(
    productRef.update({
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject ID field inside payload when @DocumentId is used
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_2").set({
      id: "prod_2",
      brand: "Vivo",
      modelName: "Y28",
      variant: "6/128GB",
      buyPrice: 15000,
      sellPrice: 16500,
      stockQty: 5,
      lowStockThreshold: 2,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Frozen sales memos and due payments are strictly immutable", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const memoRef = aliceDb.collection("users").doc(ALICE_UID).collection("memos").doc("memo_1");
  await assertSucceeds(
    memoRef.set({
      memoNumber: "MEMO-20261224-001",
      customerId: "cust_1",
      customerName: "রহিম টেলিকম",
      customerShopName: "Rahim Telecom",
      customerPhone: "01711000000",
      dateKey: "2026-12-24",
      monthKey: "2026-12",
      items: [
        {
          productId: "prod_1",
          brand: "Xiaomi",
          modelName: "Redmi Note 14",
          variant: "8/128GB",
          unitBuyPrice: 20000,
          unitSellPrice: 22000,
          quantity: 2,
          lineTotal: 44000,
          lineProfit: 4000,
        },
      ],
      totalUnits: 2,
      subtotal: 44000,
      discount: 1100,
      commissionPercent: 2.5,
      grandTotal: 42900,
      paidAmount: 20000,
      dueAmount: 22900,
      totalProfit: 2900,
      note: "Urgent delivery",
      createdAt: now,
    })
  );

  // Reject commissionPercent > 100
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("memos").doc("memo_bad_comm").set({
      memoNumber: "MEMO-20261224-009",
      customerId: "cust_1",
      customerName: "Test",
      customerShopName: "",
      customerPhone: "",
      dateKey: "2026-12-24",
      monthKey: "2026-12",
      items: [{ productId: "p1", brand: "A", modelName: "B", variant: "", unitBuyPrice: 100, unitSellPrice: 200, quantity: 1, lineTotal: 200, lineProfit: 100 }],
      totalUnits: 1,
      subtotal: 200,
      discount: 200,
      commissionPercent: 120,
      grandTotal: 0,
      paidAmount: 0,
      dueAmount: 0,
      totalProfit: -100,
      note: "",
      createdAt: now,
    })
  );

  // Memo cannot be modified after creation; only owner can delete (for full data reset)
  await assertFails(memoRef.update({ grandTotal: 1000 }));
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memos").doc("memo_1").delete());
  await assertSucceeds(memoRef.delete());

  // Invalid math (grandTotal != subtotal - discount) rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("memos").doc("memo_bad").set({
      memoNumber: "MEMO-20261224-002",
      customerId: "cust_1",
      customerName: "Test",
      customerShopName: "",
      customerPhone: "",
      dateKey: "2026-12-24",
      monthKey: "2026-12",
      items: [{ productId: "p1", brand: "A", modelName: "B", variant: "", unitBuyPrice: 100, unitSellPrice: 200, quantity: 1, lineTotal: 200, lineProfit: 100 }],
      totalUnits: 1,
      subtotal: 200,
      discount: 0,
      grandTotal: 150,
      paidAmount: 150,
      dueAmount: 0,
      totalProfit: 100,
      note: "",
      createdAt: now,
    })
  );

  // Due payment creation & immutability
  const payRef = aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_1");
  await assertSucceeds(
    payRef.set({
      customerId: "cust_1",
      customerName: "রহিম টেলিকম",
      amount: 5000,
      method: "BKASH",
      note: "TrxID OK",
      dateKey: "2026-12-24",
      monthKey: "2026-12",
      createdAt: now,
    })
  );
  await assertFails(payRef.update({ amount: 100 }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_1").delete());
  await assertSucceeds(payRef.delete());
});

test("Cross-user isolation blocks other dealers from accessing data", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("customers").doc("cust_b").set({
      name: "Bob Buyer",
      shopName: "Bob Store",
      phone: "01800000000",
      address: "Dhaka",
      totalPurchase: 50000,
      totalDue: 10000,
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("customers").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("customers").doc("cust_b").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("customers").doc("cust_b").update({
      totalDue: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Future timestamps are rejected and customer deletion requires zero due", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const future = new Date(Date.now() + 60000);

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_future").set({
      name: "Future",
      shopName: "",
      phone: "",
      address: "",
      totalPurchase: 0,
      totalDue: 0,
      createdAt: future,
      updatedAt: future,
    })
  );

  const custDueRef = aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_due");
  await assertSucceeds(
    custDueRef.set({
      name: "Karim Telecom",
      shopName: "Karim Mobile",
      phone: "01900000000",
      address: "Mirpur",
      totalPurchase: 20000,
      totalDue: 5000,
      createdAt: past,
      updatedAt: past,
    })
  );
  // Cannot delete customer with unpaid due
  await assertFails(custDueRef.delete());

  // Settle due -> deletion allowed
  await assertSucceeds(
    custDueRef.update({
      totalDue: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(custDueRef.delete());
});

test("Empty subcollection list succeeds for owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("customers").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("memos").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("payments").get());
});
