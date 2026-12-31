const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_1";
const BOB_UID = "bob_other_2";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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

function sampleConfig(uid, ts = pastTime()) {
  return {
    userId: uid,
    ownerName: "Raghavendra Rao",
    ownerMobile: "9845012345",
    otpVerified: true,
    restaurantName: "Dakshin Spice House",
    restaurantAddress: "42 MG Road, Bengaluru",
    totalTables: 12,
    upiId: "dakshin.spice@okaxis",
    bankAccountHolder: "Dakshin Hospitality",
    bankName: "Axis Bank",
    bankAccountLast4: "4829",
    bankIfsc: "UTIB0000142",
    fssaiNumber: "11223344556677",
    fssaiVerified: true,
    gstNumber: "29AAACD1234F1Z5",
    gstRatePercent: 5.0,
    lastMenuChangeMonth: "",
    lastMenuChangeAction: "No changes yet",
    lastMenuChangeTimestamp: 0,
    setupCompleted: true,
    subscriptionPlan: "MONTHLY",
    subscriptionStartMillis: Date.now() - 100000,
    subscriptionExpiryMillis: Date.now() + 86400000,
    subscriptionAutoRenew: true,
    lastSubscriptionRef: "SUB-123456",
    createdAt: ts,
    updatedAt: ts,
  };
}

function sampleOrder(uid, ts = pastTime()) {
  return {
    userId: uid,
    orderCode: "TDK-1042",
    tableNumber: 4,
    customerName: "Ananya K.",
    itemsSummary: "2x Masala Dosa",
    itemsEncoded: "m1:Masala Dosa:2:180.0",
    subtotal: 360.0,
    gstAmount: 18.0,
    totalAmount: 378.0,
    paymentMethod: "GPAY_UPI",
    utrReference: "634589120477",
    claimedAmount: 378.0,
    paymentStatus: "PENDING_VERIFICATION",
    orderStatus: "AWAITING_BILLER",
    fraudRiskScore: 10,
    fraudFlags: "",
    aiAnalysisSummary: "Looks consistent.",
    chefMessage: "",
    billerNote: "",
    chefAlertAcknowledged: false,
    rated: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("orders").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("config").doc("main").set(sampleConfig(ALICE_UID)));
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("menuItems").doc("m1").get());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's restaurant", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("config").doc("main").set(sampleConfig(ALICE_UID));
    await db.collection("users").doc(ALICE_UID).collection("orders").doc("o1").set(sampleOrder(ALICE_UID));
  });

  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("config").doc("main").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("orders").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("orders").doc("o1").update({
    orderStatus: "SENT_TO_CHEF",
    paymentStatus: "VERIFIED",
    updatedAt: pastTime(1000),
  }));
});

test("Owner can create, update, and query config, menuItems, orders, notifications, ratings, logs, alerts, and payments", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTime(10000);

  // Config
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("config").doc("main").set(sampleConfig(ALICE_UID, created))
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("config").doc("main").update({
      restaurantName: "Dakshin Royal",
      updatedAt: pastTime(1000),
    })
  );
  // Immutable createdAt cannot change
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("config").doc("main").update({
      createdAt: pastTime(500),
      updatedAt: pastTime(500),
    })
  );

  // MenuItem
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("menuItems").doc("m1").set({
      userId: ALICE_UID,
      name: "Ghee Roast Dosa",
      description: "Crisp crepe with sambar",
      category: "Tiffin",
      priceRupees: 180.0,
      veg: true,
      imageKey: "dosa",
      spiceLevel: 2,
      prepMinutes: 12,
      ratingSum: 49.0,
      ratingCount: 10,
      available: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("menuItems").get()
  );

  // Order create + Biller verify update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("orders").doc("o1").set(sampleOrder(ALICE_UID, created))
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("orders").doc("o1").update({
      paymentStatus: "VERIFIED",
      orderStatus: "SENT_TO_CHEF",
      billerNote: "Verified UTR",
      chefAlertAcknowledged: false,
      updatedAt: pastTime(1000),
    })
  );

  // Rating, Notification, MenuLog, OwnerAlert, SubscriptionPayment
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("ratings").doc("r1").set({
      userId: ALICE_UID,
      orderId: "o1",
      menuItemId: "m1",
      dishName: "Ghee Roast Dosa",
      tableNumber: 4,
      stars: 5,
      comment: "Amazing!",
      createdAt: pastTime(1000),
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").set({
      userId: ALICE_UID,
      orderId: "o1",
      orderCode: "TDK-1042",
      tableNumber: 4,
      title: "Ready!",
      message: "Hot and ready.",
      readFlag: false,
      createdAt: pastTime(1000),
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").update({
      readFlag: true,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("menuLogs").doc("l1").set({
      userId: ALICE_UID,
      monthKey: "2026-12",
      actionType: "ADDED",
      itemName: "Podi Idli",
      priceRupees: 140.0,
      ownerName: "Raghavendra Rao",
      createdAt: pastTime(1000),
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("ownerAlerts").doc("a1").set({
      userId: ALICE_UID,
      title: "Expiring Soon",
      message: "4 days left",
      severity: "WARNING",
      readFlag: false,
      createdAt: pastTime(1000),
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("subscriptionPayments").doc("p1").set({
      userId: ALICE_UID,
      planName: "Monthly Plan",
      durationDays: 30,
      amountRupees: 999.0,
      gstRupees: 179.82,
      totalRupees: 1178.82,
      referenceId: "SUB-999",
      ownerName: "Raghavendra Rao",
      periodEndMillis: Date.now() + 86400000,
      createdAt: pastTime(1000),
    })
  );
});

test("Rejects shadow fields, invalid stars, future timestamps, and @DocumentId injection", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTime(5000);

  // Extra shadow field rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("orders").doc("bad1").set({
      ...sampleOrder(ALICE_UID, created),
      id: "bad1",
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("orders").doc("bad2").set(
      sampleOrder(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Invalid rating stars rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("ratings").doc("bad_r").set({
      userId: ALICE_UID,
      orderId: "o1",
      menuItemId: "m1",
      dishName: "Dosa",
      tableNumber: 1,
      stars: 9,
      comment: "",
      createdAt: created,
    })
  );
});

test("Shared restaurant invite codes enforce lookup-only access and block OWNER self-claim", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(5000);

  // Alice creates a CHEF invite
  await assertSucceeds(
    alice.collection("restaurantInvites").doc("CHEF2026").set({
      restaurantId: ALICE_UID,
      restaurantName: "Dakshin Spice House",
      role: "CHEF",
      createdBy: ALICE_UID,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can look up the exact code, cannot list all invites, cannot forge invites for Alice
  await assertSucceeds(bob.collection("restaurantInvites").doc("CHEF2026").get());
  await assertFails(bob.collection("restaurantInvites").get());
  await assertFails(
    bob.collection("restaurantInvites").doc("FAKE9999").set({
      restaurantId: ALICE_UID,
      restaurantName: "Spoof",
      role: "CHEF",
      createdBy: ALICE_UID,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot claim BILLER or OWNER using a CHEF invite
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("members").doc(BOB_UID).set({
      userId: BOB_UID,
      restaurantId: ALICE_UID,
      role: "BILLER",
      displayName: "Bob",
      email: "bob@example.com",
      inviteCode: "CHEF2026",
      active: true,
      joinedAt: ts,
      updatedAt: ts,
    })
  );

  // Bob joins with matching CHEF invite
  await assertSucceeds(
    bob.collection("users").doc(ALICE_UID).collection("members").doc(BOB_UID).set({
      userId: BOB_UID,
      restaurantId: ALICE_UID,
      role: "CHEF",
      displayName: "Chef Bob",
      email: "bob@example.com",
      inviteCode: "CHEF2026",
      active: true,
      joinedAt: ts,
      updatedAt: ts,
    })
  );

  // Bob's userProfile cannot claim OWNER role on Alice's restaurant
  await assertFails(
    bob.collection("userProfiles").doc(BOB_UID).set({
      userId: BOB_UID,
      activeRestaurantId: ALICE_UID,
      activeRole: "OWNER",
      activeRestaurantName: "Dakshin Spice House",
      inviteCodeUsed: "CHEF2026",
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bob.collection("userProfiles").doc(BOB_UID).set({
      userId: BOB_UID,
      activeRestaurantId: ALICE_UID,
      activeRole: "CHEF",
      activeRestaurantName: "Dakshin Spice House",
      inviteCodeUsed: "CHEF2026",
      updatedAt: ts,
    })
  );
});

test("Role-based isolation restricts Chef, Biller, and Customer access and honors revocation", async () => {
  const CHEF_UID = "chef_user_3";
  const BILLER_UID = "biller_user_4";
  const CUST_UID = "customer_user_5";
  const ts = pastTime(8000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("config").doc("main").set(sampleConfig(ALICE_UID, ts));
    await db.collection("users").doc(ALICE_UID).collection("orders").doc("o1").set(sampleOrder(ALICE_UID, ts));
    await db.collection("users").doc(ALICE_UID).collection("ownerAlerts").doc("a1").set({
      userId: ALICE_UID, title: "Private", message: "Billing", severity: "INFO", readFlag: false, createdAt: ts,
    });
    await db.collection("users").doc(ALICE_UID).collection("subscriptionPayments").doc("p1").set({
      userId: ALICE_UID, planName: "Monthly", durationDays: 30, amountRupees: 999, gstRupees: 179.82,
      totalRupees: 1178.82, referenceId: "GPA.123", ownerName: "Alice", periodEndMillis: Date.now() + 86400000, createdAt: ts,
    });
    for (const [mUid, role, code] of [
      [CHEF_UID, "CHEF", "CHEF1111"],
      [BILLER_UID, "BILLER", "BILL2222"],
      [CUST_UID, "CUSTOMER", "CUST3333"],
    ]) {
      await db.collection("users").doc(ALICE_UID).collection("members").doc(mUid).set({
        userId: mUid, restaurantId: ALICE_UID, role, displayName: role, email: `${role.toLowerCase()}@example.com`,
        inviteCode: code, active: true, joinedAt: ts, updatedAt: ts,
      });
    }
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const chef = testEnv.authenticatedContext(CHEF_UID).firestore();
  const biller = testEnv.authenticatedContext(BILLER_UID).firestore();
  const cust = testEnv.authenticatedContext(CUST_UID).firestore();

  // Owner-only secrets blocked for all non-owners
  for (const ctx of [chef, biller, cust]) {
    await assertFails(ctx.collection("users").doc(ALICE_UID).collection("ownerAlerts").get());
    await assertFails(ctx.collection("users").doc(ALICE_UID).collection("subscriptionPayments").get());
    await assertFails(ctx.collection("users").doc(ALICE_UID).collection("config").doc("main").update({
      restaurantName: "Hacked", updatedAt: pastTime(1000),
    }));
  }

  // Chef can update cooking status, cannot verify payments
  await assertSucceeds(chef.collection("users").doc(ALICE_UID).collection("orders").doc("o1").update({
    orderStatus: "COOKING", chefAlertAcknowledged: true, updatedAt: pastTime(1000),
  }));
  await assertFails(chef.collection("users").doc(ALICE_UID).collection("orders").doc("o1").update({
    paymentStatus: "VERIFIED", updatedAt: pastTime(1000),
  }));

  // Biller can verify payments
  await assertSucceeds(biller.collection("users").doc(ALICE_UID).collection("orders").doc("o1").update({
    paymentStatus: "VERIFIED", orderStatus: "SENT_TO_CHEF", billerNote: "Cleared", updatedAt: pastTime(1000),
  }));

  // Customer can place PENDING order, cannot place pre-VERIFIED order, cannot verify payment
  await assertSucceeds(cust.collection("users").doc(ALICE_UID).collection("orders").doc("cust_ok").set(
    sampleOrder(ALICE_UID, pastTime(2000))
  ));
  await assertFails(cust.collection("users").doc(ALICE_UID).collection("orders").doc("cust_bad").set({
    ...sampleOrder(ALICE_UID, pastTime(2000)),
    paymentStatus: "VERIFIED",
    orderStatus: "SENT_TO_CHEF",
  }));
  await assertFails(cust.collection("users").doc(ALICE_UID).collection("orders").doc("cust_ok").update({
    orderStatus: "READY", updatedAt: pastTime(1000),
  }));

  // Owner revokes Chef -> Chef immediately loses access
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("members").doc(CHEF_UID).update({
    active: false, updatedAt: pastTime(500),
  }));
  await assertFails(chef.collection("users").doc(ALICE_UID).collection("orders").get());
});

