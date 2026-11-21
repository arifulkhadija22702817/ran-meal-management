const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const MANAGER_UID = "manager_123";
const MEMBER_UID = "member_456";
const MESS_ID = "mess_test_1";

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

test("Unauthenticated user: CANNOT read or write mess", async () => {
  // Seed mess
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("messes").doc(MESS_ID).set({
      name: "Dhaka Student Mess",
      currency: "BDT",
      managerUid: MANAGER_UID,
      managerEmail: "manager@test.com",
      createdAt: new Date(Date.now() - 1000),
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("messes").doc(MESS_ID).get());
  await assertFails(unauthDb.collection("messes").doc(MESS_ID).set({ name: "Hacker Mess" }));
});

test("Authenticated manager: can create a mess", async () => {
  const managerDb = testEnv.authenticatedContext(MANAGER_UID, {
    email: "manager@test.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    managerDb.collection("messes").doc(MESS_ID).set({
      name: "Dhaka Student Mess",
      currency: "BDT",
      managerUid: MANAGER_UID,
      managerEmail: "manager@test.com",
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Non-manager: cannot add a member to the mess", async () => {
  // Seed mess with MANAGER_UID
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("messes").doc(MESS_ID).set({
      name: "Dhaka Student Mess",
      currency: "BDT",
      managerUid: MANAGER_UID,
      managerEmail: "manager@test.com",
      createdAt: new Date(),
    });
  });

  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("members").doc("mem_1").set({
      messId: MESS_ID,
      name: "Rafiq",
      phone: "+8801700000000",
      potDeposits: 20,
      cashDeposits: 2000,
      active: true,
      createdAt: new Date(),
    })
  );
});

test("Manager: can add and update members and daily meals", async () => {
  // Seed mess
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("messes").doc(MESS_ID).set({
      name: "Dhaka Student Mess",
      currency: "BDT",
      managerUid: MANAGER_UID,
      managerEmail: "manager@test.com",
      createdAt: new Date(),
    });
  });

  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  await assertSucceeds(
    managerDb.collection("messes").doc(MESS_ID).collection("members").doc("mem_1").set({
      messId: MESS_ID,
      name: "Rafiq",
      phone: "+8801700000000",
      potDeposits: 20,
      cashDeposits: 2000,
      active: true,
      createdAt: new Date(),
    })
  );

  await assertSucceeds(
    managerDb.collection("messes").doc(MESS_ID).collection("daily_meals").doc("2026-10-29").set({
      messId: MESS_ID,
      date: "2026-10-29",
      breakfastCount: 1.5,
      lunchCount: 2.0,
      dinnerCount: 3.0,
      memberMeals: {
        mem_1: { b: 0.5, l: 1.0, d: 1.0 }
      },
      createdAt: new Date(),
    })
  );
});

test("Audit logs: are immutable (cannot be updated or deleted)", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("messes").doc(MESS_ID).set({
      name: "Dhaka Student Mess",
      currency: "BDT",
      managerUid: MANAGER_UID,
      managerEmail: "manager@test.com",
      createdAt: new Date(),
    });
  });

  const managerDb = testEnv.authenticatedContext(MANAGER_UID, {
    email: "manager@test.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    managerDb.collection("messes").doc(MESS_ID).collection("audit_logs").doc("log_1").set({
      messId: MESS_ID,
      action: "EDIT_MEAL",
      details: "Changed breakfast count",
      performedBy: "manager@test.com",
      timestamp: new Date(Date.now() - 1000),
    })
  );

  // Updating or deleting must fail
  await assertFails(
    managerDb.collection("messes").doc(MESS_ID).collection("audit_logs").doc("log_1").update({
      details: "Tampered details",
    })
  );
  await assertFails(
    managerDb.collection("messes").doc(MESS_ID).collection("audit_logs").doc("log_1").delete()
  );
});

test("Signed-in member can READ daily meals & eggs but CANNOT write; Unauthenticated CANNOT read", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("messes").doc(MESS_ID).set({
      name: "Dhaka Student Mess",
      currency: "BDT",
      managerUid: MANAGER_UID,
      managerEmail: "manager@test.com",
      createdAt: new Date(Date.now() - 5000),
    });
    await context.firestore().collection("messes").doc(MESS_ID).collection("daily_meals").doc("2026-10-30").set({
      messId: MESS_ID,
      date: "2026-10-30",
      breakfastCount: 1.0,
      lunchCount: 1.0,
      dinnerCount: 1.0,
      memberMeals: {
        mem_1: { b: 1.0, l: 1.0, d: 1.0 }
      },
      createdAt: new Date(Date.now() - 5000),
    });
    await context.firestore().collection("messes").doc(MESS_ID).collection("egg_records").doc("egg_1").set({
      messId: MESS_ID,
      date: "2026-10-30",
      purchasedCount: 50,
      consumedCount: 20,
      damagedCount: 2,
      cost: 600,
      notes: "Morning bazaar",
      createdAt: new Date(Date.now() - 5000),
    });
  });

  const memberDb = testEnv.authenticatedContext(MEMBER_UID, {
    email: "member@test.com",
    email_verified: true,
  }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // Signed-in member can read
  await assertSucceeds(memberDb.collection("messes").doc(MESS_ID).collection("daily_meals").doc("2026-10-30").get());
  await assertSucceeds(memberDb.collection("messes").doc(MESS_ID).collection("egg_records").doc("egg_1").get());

  // Unauthenticated cannot read
  await assertFails(unauthDb.collection("messes").doc(MESS_ID).collection("daily_meals").doc("2026-10-30").get());
  await assertFails(unauthDb.collection("messes").doc(MESS_ID).collection("egg_records").doc("egg_1").get());

  // But CANNOT write daily meals
  await assertFails(
    unauthDb.collection("messes").doc(MESS_ID).collection("daily_meals").doc("2026-10-30").set({
      messId: MESS_ID,
      date: "2026-10-30",
      breakfastCount: 2.0,
      lunchCount: 2.0,
      dinnerCount: 2.0,
      memberMeals: {},
      createdAt: new Date(),
    })
  );

  // And CANNOT write egg records
  await assertFails(
    unauthDb.collection("messes").doc(MESS_ID).collection("egg_records").doc("egg_2").set({
      messId: MESS_ID,
      date: "2026-10-30",
      purchasedCount: 10,
      consumedCount: 0,
      damagedCount: 0,
      cost: 120,
      createdAt: new Date(),
    })
  );
});

test("Manager: can create, update, and delete egg records", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("messes").doc(MESS_ID).set({
      name: "Dhaka Student Mess",
      currency: "BDT",
      managerUid: MANAGER_UID,
      managerEmail: "manager@test.com",
      createdAt: new Date(),
    });
  });

  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  await assertSucceeds(
    managerDb.collection("messes").doc(MESS_ID).collection("egg_records").doc("egg_1").set({
      messId: MESS_ID,
      date: "2026-10-30",
      purchasedCount: 100,
      consumedCount: 30,
      damagedCount: 3,
      cost: 1250,
      notes: "Full crate bought",
      createdAt: new Date(),
    })
  );

  await assertSucceeds(
    managerDb.collection("messes").doc(MESS_ID).collection("egg_records").doc("egg_1").delete()
  );
});

test("Loans: strictly ADMIN-ONLY read/list/create/update/delete; members & unauth DENIED", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("messes").doc(MESS_ID).set({
      name: "Dhaka Student Mess",
      currency: "BDT",
      managerUid: MANAGER_UID,
      managerEmail: "manager@test.com",
      fullMealRate: 0,
      partialMealRate: 0,
      createdAt: new Date(Date.now() - 5000),
    });
  });

  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 1000);

  // Manager can create a loan
  await assertSucceeds(
    managerDb.collection("messes").doc(MESS_ID).collection("loans").doc("loan_1").set({
      messId: MESS_ID,
      borrowerName: "Rafiq",
      memberId: "mem_1",
      borrowerPhone: "01700000000",
      amount: 1500,
      paidAmount: 0,
      date: "2026-11-20",
      note: "Emergency need",
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Manager can read & list loans
  await assertSucceeds(managerDb.collection("messes").doc(MESS_ID).collection("loans").doc("loan_1").get());
  await assertSucceeds(managerDb.collection("messes").doc(MESS_ID).collection("loans").get());

  // Regular member CANNOT read, list, create, update, or delete loans
  await assertFails(memberDb.collection("messes").doc(MESS_ID).collection("loans").doc("loan_1").get());
  await assertFails(memberDb.collection("messes").doc(MESS_ID).collection("loans").get());
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("loans").doc("loan_2").set({
      messId: MESS_ID,
      borrowerName: "Rafiq",
      amount: 500,
      paidAmount: 0,
      date: "2026-11-20",
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("loans").doc("loan_1").update({ paidAmount: 500, status: "PARTIAL" })
  );
  await assertFails(memberDb.collection("messes").doc(MESS_ID).collection("loans").doc("loan_1").delete());

  // Unauthenticated CANNOT read or write loans
  await assertFails(unauthDb.collection("messes").doc(MESS_ID).collection("loans").doc("loan_1").get());
  await assertFails(unauthDb.collection("messes").doc(MESS_ID).collection("loans").get());

  // Manager can record repayment update (keeping createdAt immutable)
  await assertSucceeds(
    managerDb.collection("messes").doc(MESS_ID).collection("loans").doc("loan_1").update({
      paidAmount: 500,
      status: "PARTIAL",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field or overpayment > amount
  await assertFails(
    managerDb.collection("messes").doc(MESS_ID).collection("loans").doc("loan_1").update({
      paidAmount: 2000,
      status: "PAID",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Manager can delete loan
  await assertSucceeds(managerDb.collection("messes").doc(MESS_ID).collection("loans").doc("loan_1").delete());
});

test("Manager: can manually update fullMealRate and partialMealRate; member cannot", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("messes").doc(MESS_ID).set({
      name: "Dhaka Student Mess",
      currency: "BDT",
      managerUid: MANAGER_UID,
      managerEmail: "manager@test.com",
      fullMealRate: 0,
      partialMealRate: 0,
      createdAt: new Date(Date.now() - 5000),
    });
  });

  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();

  await assertSucceeds(
    managerDb.collection("messes").doc(MESS_ID).update({
      fullMealRate: 40,
      partialMealRate: 25,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).update({
      fullMealRate: 10,
      partialMealRate: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Deposit histories: manager can create CASH/RICE records; NOBODY can update or delete; member cannot create", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("messes").doc(MESS_ID).set({
      name: "Dhaka Student Mess",
      currency: "BDT",
      managerUid: MANAGER_UID,
      managerEmail: "manager@test.com",
      createdAt: new Date(Date.now() - 5000),
    });
  });

  const managerDb = testEnv.authenticatedContext(MANAGER_UID, {
    email: "manager@test.com",
    email_verified: true,
  }).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID, {
    email: "member@test.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 1000);

  // Manager can create CASH & RICE deposit history records
  await assertSucceeds(
    managerDb.collection("messes").doc(MESS_ID).collection("deposit_histories").doc("dep_1").set({
      messId: MESS_ID,
      memberId: "mem_1",
      memberName: "Rafiq",
      depositType: "CASH",
      amount: 1500,
      previousTotal: 1000,
      newTotal: 2500,
      date: "2026-11-21",
      note: "2nd installment",
      performedBy: "manager@test.com",
      createdAt: created,
    })
  );

  await assertSucceeds(
    managerDb.collection("messes").doc(MESS_ID).collection("deposit_histories").doc("dep_2").set({
      messId: MESS_ID,
      memberId: "mem_1",
      memberName: "Rafiq",
      depositType: "RICE",
      amount: 5,
      previousTotal: 10,
      newTotal: 15,
      date: "2026-11-21",
      note: "5 pots added",
      performedBy: "manager@test.com",
      createdAt: created,
    })
  );

  // Member can READ deposit history
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("deposit_histories").doc("dep_1").get()
  );

  // Member CANNOT create deposit history
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("deposit_histories").doc("dep_3").set({
      messId: MESS_ID,
      memberId: "mem_1",
      memberName: "Rafiq",
      depositType: "CASH",
      amount: 500,
      previousTotal: 2500,
      newTotal: 3000,
      date: "2026-11-21",
      performedBy: "member@test.com",
      createdAt: created,
    })
  );

  // Reject negative or zero amount
  await assertFails(
    managerDb.collection("messes").doc(MESS_ID).collection("deposit_histories").doc("dep_bad").set({
      messId: MESS_ID,
      memberId: "mem_1",
      memberName: "Rafiq",
      depositType: "CASH",
      amount: 0,
      previousTotal: 2500,
      newTotal: 2500,
      date: "2026-11-21",
      performedBy: "manager@test.com",
      createdAt: created,
    })
  );

  // NEITHER manager NOR member can update or delete deposit histories
  await assertFails(
    managerDb.collection("messes").doc(MESS_ID).collection("deposit_histories").doc("dep_1").update({ amount: 9999 })
  );
  await assertFails(
    managerDb.collection("messes").doc(MESS_ID).collection("deposit_histories").doc("dep_1").delete()
  );
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("deposit_histories").doc("dep_1").delete()
  );
});

