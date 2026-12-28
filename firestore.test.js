const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "mr_alice_uid_1";
const BOB_UID = "mr_bob_uid_2";
const MASTER_UID = "master_mithun_uid";
const BUCKET_ALICE = "bucket_alice_0123456789abcdef0123456789abcdef";
const BUCKET_BOB = "bucket_bob_0123456789abcdef0123456789abcdef01";

const ALICE_TOKEN = {
  email: "alice.mr@example.com",
  email_verified: true,
  name: "Rajesh Kumar",
};
const BOB_TOKEN = {
  email: "bob.mr@example.com",
  email_verified: true,
  name: "Vikram Singh",
};
const MASTER_TOKEN = {
  email: "mithunbasak56@gmail.com",
  email_verified: true,
  name: "Mithun Basak",
};
const SPOOFED_MASTER_TOKEN = {
  email: "mithunbasak56@gmail.com",
  email_verified: false,
  name: "Fake Reviewer",
};

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function buildValidUserProfile(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    displayName: "Rajesh Kumar",
    email: "alice.mr@example.com",
    mrName: "Rajesh Kumar",
    role: "MR",
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function buildValidMrAccount(mrLoginId, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    mrLoginId,
    mrName: "Rajesh Kumar",
    passwordSalt: "c2FsdF8xMjM0NTY3ODkwMTI=",
    passwordVerifier: "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08",
    encryptedBucketKey: "aXYxMjM0NTY3ODkwMTI6Y2lwaGVydGV4dF9leGFtcGxlX3BheWxvYWQ=",
    active: true,
    createdByEmail: "mithunbasak56@gmail.com",
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function buildValidAllocatedConsumer(bucketKey, mrLoginId, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    bucketKey,
    assignedMrLoginId: mrLoginId,
    assignedMrName: "Rajesh Kumar",
    consumerNo: "1045001289",
    consumerName: "Suresh Patel",
    masterAddress: "Near Panchayat Bhawan",
    masterVillage: "Rampur",
    masterMobileNo: "9876543210",
    masterDtrNo: "DTR-RMP-04",
    masterMeterNo: "SM882310",
    masterCategory: "DOM",
    masterLoad: "2.0 kW",
    masterConnectionStatus: "Running",
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function buildValidFieldResponse(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    submittedByEmail: "alice.mr@example.com",
    submittedByName: "Rajesh Kumar",
    mrLoginId: "rajesh01",
    mrName: "Rajesh Kumar",
    consumerNo: "1045001289",
    consumerName: "Suresh Patel",
    masterCategory: "DOM",
    masterLoad: "2.0 kW",
    masterConnectionStatus: "Running",
    masterAddress: "Near Panchayat Bhawan",
    masterVillage: "Rampur",
    visitedVillage: "Rampur",
    masterMobileNo: "9876543210",
    mobileStatus: "CORRECT",
    correctedMobileNo: "",
    masterDtrNo: "DTR-RMP-04",
    dtrStatus: "OK",
    correctedDtrNo: "",
    masterMeterNo: "SM882310",
    connectionStatus: "RUNNING",
    meterReading: "1452.5",
    tdcReason: "",
    smartMeterNo: "",
    masterConsumerNo: "",
    latitude: "26.3229",
    longitude: "91.0063",
    locationAccuracyMeters: "6.4",
    photoThumbnailBase64: "",
    hasPhoto: true,
    remarks: "Meter verified cleanly",
    reviewStatus: "PENDING_REVIEW",
    reviewNote: "",
    reviewedByEmail: "",
    createdAt: past,
    updatedAt: past,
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

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("field_responses").get());
  await assertFails(unauthDb.collection("mr_accounts").doc("rajesh01").get());
  await assertFails(
    unauthDb
      .collection("mr_buckets")
      .doc(BUCKET_ALICE)
      .collection("consumers")
      .where("bucketKey", "==", BUCKET_ALICE)
      .get()
  );
  await assertFails(
    unauthDb
      .collection("field_responses")
      .doc("mr_alice_uid_1_1045001289")
      .set(buildValidFieldResponse(ALICE_UID))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(buildValidUserProfile(ALICE_UID))
  );
});

test("MR accounts & Master secrets: only Master creates/lists/edits; MR cannot list or read master_secrets", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_TOKEN).firestore();
  const masterDb = testEnv.authenticatedContext(MASTER_UID, MASTER_TOKEN).firestore();
  const spoofedDb = testEnv
    .authenticatedContext("spoof_uid", SPOOFED_MASTER_TOKEN)
    .firestore();
  const past = new Date(Date.now() - 5000);

  // Non-master & spoofed master cannot create MR accounts
  await assertFails(
    aliceDb.collection("mr_accounts").doc("rajesh01").set(buildValidMrAccount("rajesh01"))
  );
  await assertFails(
    spoofedDb.collection("mr_accounts").doc("rajesh01").set(buildValidMrAccount("rajesh01"))
  );

  // Master creates MR account & master_secrets/key
  await assertSucceeds(
    masterDb.collection("mr_accounts").doc("rajesh01").set(buildValidMrAccount("rajesh01"))
  );
  await assertSucceeds(
    masterDb
      .collection("mr_accounts")
      .doc("rajesh01")
      .collection("master_secrets")
      .doc("key")
      .set({
        bucketKey: BUCKET_ALICE,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Signed-in MR can fetch specific mrLoginId doc, CANNOT list all mr_accounts, CANNOT read master_secrets, CANNOT mutate
  await assertSucceeds(aliceDb.collection("mr_accounts").doc("rajesh01").get());
  await assertFails(aliceDb.collection("mr_accounts").get());
  await assertFails(
    aliceDb
      .collection("mr_accounts")
      .doc("rajesh01")
      .collection("master_secrets")
      .doc("key")
      .get()
  );
  await assertFails(
    aliceDb.collection("mr_accounts").doc("rajesh01").update({
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Master can update & list MR accounts
  await assertSucceeds(masterDb.collection("mr_accounts").get());
  await assertSucceeds(
    masterDb.collection("mr_accounts").doc("rajesh01").update({
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Allocated consumer buckets: Master allots per MR; MR reads only their own bucket with bucketKey filter", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_TOKEN).firestore();
  const masterDb = testEnv.authenticatedContext(MASTER_UID, MASTER_TOKEN).firestore();

  // Master writes consumers to Alice's bucket and Bob's bucket
  await assertSucceeds(
    masterDb
      .collection("mr_buckets")
      .doc(BUCKET_ALICE)
      .collection("consumers")
      .doc("1045001289")
      .set(buildValidAllocatedConsumer(BUCKET_ALICE, "rajesh01"))
  );
  await assertSucceeds(
    masterDb
      .collection("mr_buckets")
      .doc(BUCKET_BOB)
      .collection("consumers")
      .doc("1045002104")
      .set(
        buildValidAllocatedConsumer(BUCKET_BOB, "vikram02", {
          assignedMrName: "Vikram Singh",
          consumerNo: "1045002104",
          consumerName: "Mohan Lal",
        })
      )
  );

  // Alice cannot allot or mutate consumer allocations
  await assertFails(
    aliceDb
      .collection("mr_buckets")
      .doc(BUCKET_ALICE)
      .collection("consumers")
      .doc("1045009999")
      .set(buildValidAllocatedConsumer(BUCKET_ALICE, "rajesh01", { consumerNo: "1045009999" }))
  );

  // Alice cannot list top-level mr_buckets
  await assertFails(aliceDb.collection("mr_buckets").get());

  // With decrypted bucketKey, Alice reads ONLY her allotted consumers
  await assertSucceeds(
    aliceDb
      .collection("mr_buckets")
      .doc(BUCKET_ALICE)
      .collection("consumers")
      .where("bucketKey", "==", BUCKET_ALICE)
      .get()
  );

  // Mismatched bucketKey query fails
  await assertFails(
    aliceDb
      .collection("mr_buckets")
      .doc(BUCKET_ALICE)
      .collection("consumers")
      .where("bucketKey", "==", BUCKET_BOB)
      .get()
  );
});

test("User profile: owner create & partial update succeed; role escalation and cross-user access fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_TOKEN).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, BOB_TOKEN).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(buildValidUserProfile(ALICE_UID))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      mrName: "Rajesh K.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc("escalated_profile")
      .set(buildValidUserProfile("escalated_profile", { role: "MASTER_ADMIN" }))
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      mrName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("MR field response: non-existent get() check + valid create & partial re-sync succeed; bad keys/timestamps/enums fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_TOKEN).firestore();
  const docId = `${ALICE_UID}_1045001289`;

  // Kotlin syncConsumerInspection calls docRef.get() before deciding set() vs update()
  const preCheckSnap = await assertSucceeds(
    aliceDb.collection("field_responses").doc(docId).get()
  );
  if (preCheckSnap.exists) {
    throw new Error("Expected initial field_responses doc not to exist");
  }

  await assertSucceeds(
    aliceDb
      .collection("field_responses")
      .doc(docId)
      .set(buildValidFieldResponse(ALICE_UID))
  );

  await assertSucceeds(
    aliceDb
      .collection("field_responses")
      .doc(docId)
      .update({
        meterReading: "1458.0",
        remarks: "Updated reading after double check",
        reviewStatus: "PENDING_REVIEW",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  await assertFails(
    aliceDb
      .collection("field_responses")
      .doc(`${ALICE_UID}_extra_id`)
      .set(buildValidFieldResponse(ALICE_UID, { id: `${ALICE_UID}_extra_id` }))
  );

  await assertFails(
    aliceDb
      .collection("field_responses")
      .doc(`${ALICE_UID}_auto_verify`)
      .set(buildValidFieldResponse(ALICE_UID, { reviewStatus: "VERIFIED" }))
  );

  await assertFails(
    aliceDb
      .collection("field_responses")
      .doc(`${ALICE_UID}_future_ts`)
      .set(
        buildValidFieldResponse(ALICE_UID, {
          createdAt: new Date(Date.now() + 60000),
          updatedAt: new Date(Date.now() + 60000),
        })
      )
  );

  await assertFails(
    aliceDb
      .collection("field_responses")
      .doc(`${ALICE_UID}_bad_enum`)
      .set(buildValidFieldResponse(ALICE_UID, { connectionStatus: "ACTIVE" }))
  );

  await assertFails(
    aliceDb
      .collection("field_responses")
      .doc(`${ALICE_UID}_huge_photo`)
      .set(
        buildValidFieldResponse(ALICE_UID, {
          photoThumbnailBase64: "A".repeat(160001),
        })
      )
  );

  await assertFails(
    aliceDb.collection("field_responses").doc(docId).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user isolation vs Master Admin central visibility & query alignment", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db
      .collection("field_responses")
      .doc(`${ALICE_UID}_1045001289`)
      .set(buildValidFieldResponse(ALICE_UID));
    await db
      .collection("field_responses")
      .doc(`${BOB_UID}_1045002104`)
      .set(
        buildValidFieldResponse(BOB_UID, {
          submittedByEmail: "bob.mr@example.com",
          submittedByName: "Vikram Singh",
          mrLoginId: "vikram02",
          mrName: "Vikram Singh",
          consumerNo: "1045002104",
          consumerName: "Mohan Lal",
        })
      );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_TOKEN).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, BOB_TOKEN).firestore();
  const masterDb = testEnv.authenticatedContext(MASTER_UID, MASTER_TOKEN).firestore();
  const spoofedDb = testEnv
    .authenticatedContext("spoof_uid", SPOOFED_MASTER_TOKEN)
    .firestore();

  await assertSucceeds(
    aliceDb.collection("field_responses").where("userId", "==", ALICE_UID).get()
  );

  await assertFails(aliceDb.collection("field_responses").get());
  await assertFails(
    aliceDb.collection("field_responses").doc(`${BOB_UID}_1045002104`).get()
  );
  await assertFails(
    bobDb.collection("field_responses").doc(`${ALICE_UID}_1045001289`).update({
      meterReading: "9999",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(spoofedDb.collection("field_responses").get());
  await assertFails(
    spoofedDb.collection("field_responses").doc(`${ALICE_UID}_1045001289`).update({
      reviewStatus: "VERIFIED",
      reviewNote: "Fake approval",
      reviewedByEmail: "mithunbasak56@gmail.com",
      reviewedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(masterDb.collection("field_responses").get());
  await assertSucceeds(
    masterDb.collection("field_responses").doc(`${BOB_UID}_1045002104`).get()
  );
});

test("Master Admin review workflow and VERIFIED lock enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_TOKEN).firestore();
  const masterDb = testEnv.authenticatedContext(MASTER_UID, MASTER_TOKEN).firestore();
  const docId = `${ALICE_UID}_1045001289`;

  await assertSucceeds(
    aliceDb
      .collection("field_responses")
      .doc(docId)
      .set(buildValidFieldResponse(ALICE_UID))
  );

  await assertSucceeds(
    masterDb.collection("field_responses").doc(docId).update({
      reviewStatus: "RECHECK",
      reviewNote: "Please retake photo clearly",
      reviewedByEmail: "mithunbasak56@gmail.com",
      reviewedAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("field_responses").doc(docId).update({
      remarks: "Retook clearer meter photo",
      reviewStatus: "PENDING_REVIEW",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    masterDb.collection("field_responses").doc(docId).update({
      reviewStatus: "VERIFIED",
      reviewNote: "Approved by Master Reviewer",
      reviewedByEmail: "mithunbasak56@gmail.com",
      reviewedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    masterDb.collection("field_responses").doc(docId).update({
      meterReading: "0",
      reviewStatus: "VERIFIED",
      reviewNote: "Tamper reading",
      reviewedByEmail: "mithunbasak56@gmail.com",
      reviewedAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertFails(
    aliceDb.collection("field_responses").doc(docId).update({
      remarks: "Trying to alter verified record",
      reviewStatus: "PENDING_REVIEW",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(aliceDb.collection("field_responses").doc(docId).delete());

  await assertSucceeds(masterDb.collection("field_responses").doc(docId).delete());
});

test("MR self-service credentials & mr_roster: MR can self-register unused ID, update own credentials, and cannot hijack others", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_TOKEN).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, BOB_TOKEN).firestore();
  const masterDb = testEnv.authenticatedContext(MASTER_UID, MASTER_TOKEN).firestore();
  const past = new Date(Date.now() - 5000);

  // Master publishes a non-sensitive MR roster entry for Rajesh Kumar
  await assertSucceeds(
    masterDb.collection("mr_roster").doc("rajesh_kumar").set({
      rosterId: "rajesh_kumar",
      mrName: "Rajesh Kumar",
      linkedMrLoginId: "",
      consumerCount: 42,
      updatedByEmail: "mithunbasak56@gmail.com",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Signed-in MR can list mr_roster to pick their MR name
  await assertSucceeds(aliceDb.collection("mr_roster").get());

  // Alice atomically self-creates her own MR login ID + master_secrets/key + links roster
  const selfAccount = buildValidMrAccount("rajesh_self_01", {
    createdByEmail: "alice.mr@example.com",
    ownerUid: ALICE_UID,
    credentialSource: "MR_SELF",
  });
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("mr_accounts").doc("rajesh_self_01"), selfAccount);
  batch.set(
    aliceDb.collection("mr_accounts").doc("rajesh_self_01").collection("master_secrets").doc("key"),
    {
      bucketKey: BUCKET_ALICE,
      createdAt: past,
      updatedAt: past,
    }
  );
  batch.update(aliceDb.collection("mr_roster").doc("rajesh_kumar"), {
    mrName: "Rajesh Kumar",
    linkedMrLoginId: "rajesh_self_01",
    updatedByEmail: "alice.mr@example.com",
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(batch.commit());

  // Alice can update her own self-created password/credentials
  await assertSucceeds(
    aliceDb.collection("mr_accounts").doc("rajesh_self_01").update({
      passwordSalt: "bmV3X3NhbHRfMTIzNDU2Nzg=",
      passwordVerifier: "1b16b1df538ba12dc3f97edbb85caa7050d46c148134290feba80f8236c83db9",
      encryptedBucketKey: "bmV3X2l2XzEyMzQ1Njc4OTAxMjpjaXBoZXJ0ZXh0X3BheWxvYWQ=",
      createdByEmail: "alice.mr@example.com",
      credentialSource: "MR_SELF",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Master can read master_secrets/key of Alice's self-created account to allot consumers
  await assertSucceeds(
    masterDb
      .collection("mr_accounts")
      .doc("rajesh_self_01")
      .collection("master_secrets")
      .doc("key")
      .get()
  );

  // Alice still cannot read master_secrets/key directly
  await assertFails(
    aliceDb
      .collection("mr_accounts")
      .doc("rajesh_self_01")
      .collection("master_secrets")
      .doc("key")
      .get()
  );

  // Bob cannot overwrite Alice's MR login ID or hijack her roster entry
  await assertFails(
    bobDb.collection("mr_accounts").doc("rajesh_self_01").update({
      passwordVerifier: "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
      credentialSource: "MR_SELF",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    bobDb.collection("mr_accounts").doc("bob_spoof").set(
      buildValidMrAccount("bob_spoof", {
        ownerUid: ALICE_UID,
        credentialSource: "MR_SELF",
      })
    )
  );
  const hijackBatch = bobDb.batch();
  hijackBatch.set(
    bobDb.collection("mr_accounts").doc("bob_hijack"),
    buildValidMrAccount("bob_hijack", {
      mrName: "Rajesh Kumar",
      createdByEmail: "bob.mr@example.com",
      ownerUid: BOB_UID,
      credentialSource: "MR_SELF",
    })
  );
  hijackBatch.update(bobDb.collection("mr_roster").doc("rajesh_kumar"), {
    mrName: "Rajesh Kumar",
    linkedMrLoginId: "bob_hijack",
    updatedByEmail: "bob.mr@example.com",
    updatedAt: new Date(Date.now() - 100),
  });
  await assertFails(hijackBatch.commit());
});

test("Dynamic Master Admin Gmail IDs: Master can add/switch Master Gmail; new Master gains full access; MRs denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_TOKEN).firestore();
  const rootMasterDb = testEnv.authenticatedContext(MASTER_UID, MASTER_TOKEN).firestore();
  const newMasterEmail = "new.master.admin@gmail.com";
  const newMasterToken = {
    email: newMasterEmail,
    email_verified: true,
    name: "New Master Admin",
  };
  const newMasterDb = testEnv.authenticatedContext("new_master_uid", newMasterToken).firestore();
  const past = new Date(Date.now() - 5000);

  // Non-master Alice cannot list master_admins, read Master's email doc, or create Master Admin
  await assertFails(aliceDb.collection("master_admins").get());
  await assertFails(aliceDb.collection("master_admins").doc("mithunbasak56@gmail.com").get());
  await assertFails(
    aliceDb.collection("master_admins").doc("alice.mr@example.com").set({
      email: "alice.mr@example.com",
      displayName: "Alice",
      active: true,
      isPrimary: true,
      addedByEmail: "alice.mr@example.com",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Alice CAN check her own non-existent email doc (returns exists=false without permission error)
  const aliceOwnSnap = await assertSucceeds(
    aliceDb.collection("master_admins").doc("alice.mr@example.com").get()
  );
  if (aliceOwnSnap.exists) {
    throw new Error("Expected non-master email doc not to exist");
  }

  // Root Master adds newMasterEmail as an active Master Admin
  await assertSucceeds(
    rootMasterDb.collection("master_admins").doc(newMasterEmail).set({
      email: newMasterEmail,
      displayName: "Assistant Sub-Div Admin",
      active: true,
      isPrimary: true,
      addedByEmail: "mithunbasak56@gmail.com",
      createdAt: past,
      updatedAt: past,
    })
  );

  // New Master Admin can now list field_responses, mr_accounts, and master_admins
  await assertSucceeds(newMasterDb.collection("field_responses").get());
  await assertSucceeds(newMasterDb.collection("mr_accounts").get());
  await assertSucceeds(newMasterDb.collection("master_admins").get());

  // New Master Admin deactivates previous Master email (switchover)
  await assertSucceeds(
    newMasterDb.collection("master_admins").doc("mithunbasak56@gmail.com").set({
      email: "mithunbasak56@gmail.com",
      displayName: "Previous Master Admin",
      active: false,
      isPrimary: false,
      addedByEmail: newMasterEmail,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Deactivated root email no longer has Master Admin list permissions
  await assertFails(rootMasterDb.collection("field_responses").get());
  await assertFails(rootMasterDb.collection("master_admins").get());

  // Active new Master Admin retains full Master permissions
  await assertSucceeds(newMasterDb.collection("field_responses").get());
});


