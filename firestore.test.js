const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PARTNER_A_UID = "partner_a_uid";
const PARTNER_B_UID = "partner_b_uid";
const OUTSIDER_UID = "outsider_uid";
const WORKSPACE_ID = "ws_dinamo_001";
const INVITE_CODE = "DINAMO2026";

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

async function seedWorkspace() {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("workspaces").doc(WORKSPACE_ID).set({
      name: "DINAMO SPORT",
      ownerId: PARTNER_A_UID,
      memberUids: [PARTNER_A_UID, PARTNER_B_UID],
      inviteCode: INVITE_CODE,
      partnerAName: "Associé A",
      partnerAUid: PARTNER_A_UID,
      partnerBName: "Associé B",
      partnerBUid: PARTNER_B_UID,
      createdAt: now,
      updatedAt: now,
    });
  });
}

test("Unauthenticated user: denied on all collections", async () => {
  await seedWorkspace();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(PARTNER_A_UID).get());
  await assertFails(unauthDb.collection("workspaces").doc(WORKSPACE_ID).get());
  await assertFails(
    unauthDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("orders")
      .where("memberUids", "array-contains", PARTNER_A_UID)
      .get()
  );
  await assertFails(
    unauthDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("customers")
      .doc("cust_1")
      .set({ name: "Test" })
  );
});

test("Partner A: atomic workspace + settings + invite creation succeeds", async () => {
  const dbA = testEnv.authenticatedContext(PARTNER_A_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const batch = dbA.batch();
  batch.set(dbA.collection("workspaces").doc(WORKSPACE_ID), {
    name: "DINAMO SPORT",
    ownerId: PARTNER_A_UID,
    memberUids: [PARTNER_A_UID],
    inviteCode: INVITE_CODE,
    partnerAName: "Ghilas",
    partnerAUid: PARTNER_A_UID,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(
    dbA.collection("workspaces").doc(WORKSPACE_ID).collection("settings").doc("config"),
    {
      memberUids: [PARTNER_A_UID],
      stockReservationStatus: "CONFIRMEE",
      stockDeductionStatus: "EXPEDIEE",
      allowNegativeStock: false,
      deliveredCountsAsPaid: true,
      returnShippingCostRule: "DEDUCT_FROM_PROFIT",
      discountScope: "ORDER_ONLY",
      wilayas: ["16 - Alger", "31 - Oran"],
      expenseCategories: ["Publicité", "Transport"],
      nextOrderSeq: 1,
      updatedBy: PARTNER_A_UID,
      createdAt: now,
      updatedAt: now,
    }
  );
  batch.set(dbA.collection("workspace_invites").doc(INVITE_CODE), {
    workspaceId: WORKSPACE_ID,
    workspaceName: "DINAMO SPORT",
    ownerId: PARTNER_A_UID,
    active: true,
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());
});

test("Partner B: can join workspace using valid inviteCode, outsider with wrong code fails", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("workspaces").doc(WORKSPACE_ID).set({
      name: "DINAMO SPORT",
      ownerId: PARTNER_A_UID,
      memberUids: [PARTNER_A_UID],
      inviteCode: INVITE_CODE,
      partnerAName: "Associé A",
      partnerAUid: PARTNER_A_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  await assertFails(
    outsiderDb.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [PARTNER_A_UID, OUTSIDER_UID],
      partnerBUid: OUTSIDER_UID,
      partnerBName: "Pirate",
      lastJoinCode: "WRONGCODE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const dbB = testEnv.authenticatedContext(PARTNER_B_UID).firestore();
  await assertSucceeds(
    dbB.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [PARTNER_A_UID, PARTNER_B_UID],
      partnerBUid: PARTNER_B_UID,
      partnerBName: "Associé B",
      lastJoinCode: INVITE_CODE,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Orders, Customers, Products, Variants, StockMovements, Finances: partner CRUD & outsider denial", async () => {
  await seedWorkspace();
  const dbA = testEnv.authenticatedContext(PARTNER_A_UID).firestore();
  const dbB = testEnv.authenticatedContext(PARTNER_B_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const members = [PARTNER_A_UID, PARTNER_B_UID];
  const ws = dbA.collection("workspaces").doc(WORKSPACE_ID);

  // Create customer, product, variant, order
  await assertSucceeds(
    ws.collection("customers").doc("cust_1").set({
      memberUids: members,
      name: "Amine Benali",
      phone: "0550123456",
      normalizedPhone: "0550123456",
      wilaya: "16 - Alger",
      addresses: ["Hydra, Alger"],
      createdBy: PARTNER_A_UID,
      updatedBy: PARTNER_A_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    ws.collection("products").doc("prod_1").set({
      memberUids: members,
      reference: "PROCOMBAT-01",
      name: "PROCOMBAT — T-shirt + fuseau",
      type: "Sport",
      active: true,
      createdBy: PARTNER_A_UID,
      updatedBy: PARTNER_A_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    ws.collection("variants").doc("var_1").set({
      memberUids: members,
      productId: "prod_1",
      productName: "PROCOMBAT — T-shirt + fuseau",
      sku: "PROC-M-NOIR",
      size: "M",
      color: "Noir",
      salePriceDa: 4500.0,
      purchasePriceDa: 2400.0,
      stock: 20,
      reservedStock: 0,
      lowStockThreshold: 5,
      active: true,
      createdBy: PARTNER_A_UID,
      updatedBy: PARTNER_A_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    ws.collection("orders").doc("ord_1").set({
      memberUids: members,
      orderNumber: "CMD-0001",
      customerId: "cust_1",
      customerName: "Amine Benali",
      customerPhone: "0550123456",
      wilaya: "16 - Alger",
      address: "Hydra, Alger",
      deliveryMode: "DOMICILE",
      shippingFeeDa: 500.0,
      itemsSubtotalDa: 4500.0,
      discountDa: 0.0,
      manualAdjustmentDa: 0.0,
      totalPayableDa: 5000.0,
      paidAmountDa: 0.0,
      paymentStatus: "NON_PAYEE",
      status: "NOUVELLE",
      stockState: "NONE",
      itemCount: 1,
      itemsSummary: "1x PROCOMBAT (M, Noir)",
      createdBy: PARTNER_A_UID,
      updatedBy: PARTNER_A_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partner B can query with array-contains memberUids and update status
  await assertSucceeds(
    dbB
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("orders")
      .where("memberUids", "array-contains", PARTNER_B_UID)
      .get()
  );

  await assertSucceeds(
    dbB
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("orders")
      .doc("ord_1")
      .update({
        status: "CONFIRMEE",
        stockState: "RESERVED",
        updatedBy: PARTNER_B_UID,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Partner A cannot delete orders or stock movements (append-only protection)
  await assertFails(ws.collection("orders").doc("ord_1").delete());

  // Unfiltered list query (without memberUids filter) fails
  await assertFails(ws.collection("orders").get());

  // Outsider cannot read or write
  await assertFails(
    outsiderDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("orders")
      .where("memberUids", "array-contains", PARTNER_A_UID)
      .get()
  );
  await assertFails(
    outsiderDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("orders")
      .doc("ord_1")
      .get()
  );
});

test("Reject invalid timestamps, ghost fields, and @DocumentId 'id' injection", async () => {
  await seedWorkspace();
  const dbA = testEnv.authenticatedContext(PARTNER_A_UID).firestore();
  const ws = dbA.collection("workspaces").doc(WORKSPACE_ID);
  const now = new Date(Date.now() - 2000);
  const future = new Date(Date.now() + 60000);

  // Future timestamp rejected
  await assertFails(
    ws.collection("expenses").doc("exp_1").set({
      memberUids: [PARTNER_A_UID, PARTNER_B_UID],
      category: "Publicité",
      amountDa: 3000.0,
      expenseDate: "2026-11-28",
      description: "Meta Ads",
      userId: PARTNER_A_UID,
      userName: "Associé A",
      createdAt: future,
      updatedAt: future,
    })
  );

  // Ghost field 'id' rejected
  await assertFails(
    ws.collection("expenses").doc("exp_2").set({
      id: "exp_2",
      memberUids: [PARTNER_A_UID, PARTNER_B_UID],
      category: "Publicité",
      amountDa: 3000.0,
      expenseDate: "2026-11-28",
      description: "Meta Ads",
      userId: PARTNER_A_UID,
      userName: "Associé A",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid expense succeeds
  await assertSucceeds(
    ws.collection("expenses").doc("exp_3").set({
      memberUids: [PARTNER_A_UID, PARTNER_B_UID],
      category: "Publicité",
      amountDa: 3000.0,
      expenseDate: "2026-11-28",
      description: "Meta Ads",
      userId: PARTNER_A_UID,
      userName: "Associé A",
      createdAt: now,
      updatedAt: now,
    })
  );
});
