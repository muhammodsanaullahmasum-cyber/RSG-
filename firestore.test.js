const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_masum_uid";
const BOB_UID = "member_bob_uid";
const ATTACKER_UID = "attacker_eve_uid";
const GROUP_ID = "rsg_rising_star";
const JOIN_CODE = "RSG-2026";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validSharedSettings() {
  return {
    noticeMarqueeEnabled: true,
    currencySymbol: "৳",
    loginProtectionEnabled: true,
    maxLoginAttempts: 5,
    sessionLockEnabled: true,
    highGlowMode: true,
    memberAdminModulesCsv: "HOME,GROUP,INVESTMENT,RECEIPT,DOCUMENT,NOTICE,PROFILE",
    financeAdminModulesCsv:
      "HOME,FUND,INVESTMENT,RECEIPT,DOCUMENT,CASH,EXPENSE,TRANSACTION,REPORTS,NOTICE,PROFILE",
    memberModulesCsv: "HOME,GROUP,INVESTMENT,RECEIPT,DOCUMENT,NOTICE,PROFILE",
    memberAdminCanManageMembers: true,
    memberAdminCanManageFinance: false,
    memberAdminCanManageNotices: true,
    financeAdminCanManageMembers: false,
    financeAdminCanManageFinance: true,
    financeAdminCanManageNotices: true,
    memberCanManageMembers: false,
    memberCanManageFinance: false,
    memberCanManageNotices: false,
  };
}

function adminContext(uid = ADMIN_UID) {
  return testEnv.authenticatedContext(uid, {
    email: "muhammodsanaullahmasum@gmail.com",
    email_verified: true,
  });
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

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(BOB_UID).get());
  await assertFails(unauthDb.collection("groups").doc(GROUP_ID).get());
  await assertFails(
    unauthDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("funds").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Unauth",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("User profiles: owner read/write succeeds; cross-user PII read & shadow update fail", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const eveDb = testEnv.authenticatedContext(ATTACKER_UID, { email: "eve@example.com", email_verified: true }).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob Member",
      email: "bob@example.com",
      linkedMemberId: "RSG-003",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).update({
      displayName: "Bob Updated",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Eve cannot read Bob's profile (PII isolation)
  await assertFails(eveDb.collection("users").doc(BOB_UID).get());
  // Non-admin cannot list users
  await assertFails(eveDb.collection("users").get());
  // Shadow update with ghost field fails
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      displayName: "Bob",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Tampered future timestamp fails
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      displayName: "Bob",
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Email spoofing test: unverified admin email is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: "muhammodsanaullahmasum@gmail.com",
    email_verified: false,
  }).firestore();

  await assertFails(spoofDb.collection("users").get());
  await assertFails(spoofDb.collection("groups").get());
});

test("Admin creates workspace & sync_state; Member joins with joinCode and sees real-time updates; Member cannot mutate admin state or escalate role", async () => {
  const adminDb = adminContext().firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const eveDb = testEnv.authenticatedContext(ATTACKER_UID, { email: "eve@example.com", email_verified: true }).firestore();
  const past = new Date(Date.now() - 5000);

  // 1. Admin initializes /groups/rsg_rising_star
  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).set({
      ownerId: ADMIN_UID,
      groupName: "Rising Star Group",
      joinCode: JOIN_CODE,
      syncTimestamp: 1000,
      updatedByUid: ADMIN_UID,
      sharedSettings: validSharedSettings(),
      createdAt: past,
      updatedAt: past,
    })
  );

  // 2. Admin initializes sync_state/funds and doc_files/RSG-DOC-001
  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("funds").set({
      groupId: GROUP_ID,
      domainType: "funds",
      records: {
        rec_1: {
          id: 1,
          memberId: "RSG-000",
          memberName: "Rafiqul Islam",
          amount: 25000,
          date: "2026-01-10",
          description: "Q1 Share",
          addedBy: "Rafiqul Islam (Super Admin)",
          status: "VERIFIED",
          timestamp: 1000,
        },
      },
      syncTimestamp: 1000,
      updatedByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).collection("doc_files").doc("RSG-DOC-001").set({
      groupId: GROUP_ID,
      documentCode: "RSG-DOC-001",
      pdfBase64: "JVBERi0xLjQK",
      updatedByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // 3. Non-member Eve cannot read group or sync_state
  await assertFails(eveDb.collection("groups").doc(GROUP_ID).get());
  await assertFails(
    eveDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("funds").get()
  );

  // 4. Member Bob cannot self-assign ADMIN role when joining
  await assertFails(
    bobDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(BOB_UID).set({
      userId: BOB_UID,
      groupId: GROUP_ID,
      joinCode: JOIN_CODE,
      role: "ADMIN",
      displayName: "Bob",
      email: "bob@example.com",
      linkedMemberId: "RSG-003",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Wrong joinCode is rejected
  await assertFails(
    bobDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(BOB_UID).set({
      userId: BOB_UID,
      groupId: GROUP_ID,
      joinCode: "WRONG-CODE",
      role: "MEMBER",
      displayName: "Bob",
      createdAt: past,
      updatedAt: past,
    })
  );

  // 5. Member Bob joins legitimately with role: MEMBER & valid joinCode
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(BOB_UID).set({
      userId: BOB_UID,
      groupId: GROUP_ID,
      joinCode: JOIN_CODE,
      role: "MEMBER",
      displayName: "Bob Member",
      email: "bob@example.com",
      linkedMemberId: "RSG-003",
      createdAt: past,
      updatedAt: past,
    })
  );

  // 6. Now Bob can read workspace, funds sync_state, and PDF doc_files in real time
  await assertSucceeds(bobDb.collection("groups").doc(GROUP_ID).get());
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("funds").get()
  );
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("doc_files").doc("RSG-DOC-001").get()
  );

  // But list queries on sync_state and doc_files remain disabled
  await assertFails(
    bobDb.collection("groups").doc(GROUP_ID).collection("sync_state").get()
  );
  await assertFails(
    bobDb.collection("groups").doc(GROUP_ID).collection("doc_files").get()
  );

  // 7. Bob cannot escalate own role or modify sync_state/funds
  await assertFails(
    bobDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(BOB_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("funds").update({
      syncTimestamp: 2000,
      updatedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 8. Admin updates funds incrementally via dot-notation partial update; immutable createdAt cannot be mutated
  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("funds").update({
      "records.rec_2": {
        id: 2,
        memberId: "RSG-003",
        memberName: "Kamrul Hasan",
        amount: 10000,
        date: "2026-04-10",
        description: "New Fund",
        addedBy: "Rafiqul Islam (Super Admin)",
        status: "VERIFIED",
        timestamp: 2000,
      },
      syncTimestamp: 2000,
      updatedByUid: ADMIN_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    adminDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("funds").update({
      createdAt: new Date(Date.now() - 100),
      updatedByUid: ADMIN_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Member can update own linked profile photo in sync_state/members but cannot escalate role or edit other members", async () => {
  const adminDb = adminContext().firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).set({
      ownerId: ADMIN_UID,
      groupName: "Rising Star Group",
      joinCode: JOIN_CODE,
      syncTimestamp: 1000,
      updatedByUid: ADMIN_UID,
      sharedSettings: validSharedSettings(),
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("members").set({
      groupId: GROUP_ID,
      domainType: "members",
      records: {
        "RSG-000": {
          recordId: 1,
          memberId: "RSG-000",
          name: "Rafiqul Islam",
          role: "SUPER_ADMIN",
          status: "ACTIVE",
          photoPath: "",
        },
        "RSG-003": {
          recordId: 4,
          memberId: "RSG-003",
          name: "Kamrul Hasan",
          role: "MEMBER",
          status: "ACTIVE",
          photoPath: "",
        },
      },
      syncTimestamp: 1000,
      updatedByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(BOB_UID).set({
      userId: BOB_UID,
      groupId: GROUP_ID,
      joinCode: JOIN_CODE,
      role: "MEMBER",
      displayName: "Kamrul Hasan",
      email: "bob@example.com",
      linkedMemberId: "RSG-003",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Member updates own photoPath -> allowed!
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("members").update({
      "records.RSG-003": {
        recordId: 4,
        memberId: "RSG-003",
        name: "Kamrul Hasan",
        role: "MEMBER",
        status: "ACTIVE",
        photoPath: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
      },
      syncTimestamp: 2000,
      updatedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Member cannot escalate own role in sync_state/members
  await assertFails(
    bobDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("members").update({
      "records.RSG-003": {
        recordId: 4,
        memberId: "RSG-003",
        name: "Kamrul Hasan",
        role: "SUPER_ADMIN",
        status: "ACTIVE",
        photoPath: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
      },
      syncTimestamp: 2500,
      updatedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Member cannot modify another member's photo or record
  await assertFails(
    bobDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("members").update({
      "records.RSG-000": {
        recordId: 1,
        memberId: "RSG-000",
        name: "Hijacked",
        role: "SUPER_ADMIN",
        status: "ACTIVE",
        photoPath: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
      },
      syncTimestamp: 3000,
      updatedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Member cannot change own email to spoof an admin email in sync_state/members
  await assertFails(
    bobDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("members").update({
      "records.RSG-003": {
        recordId: 4,
        memberId: "RSG-003",
        name: "Kamrul Hasan",
        email: "finance.admin@gmail.com",
        role: "MEMBER",
        status: "ACTIVE",
        photoPath: "",
      },
      syncTimestamp: 3100,
      updatedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Secondary Admins (Finance/Member Admin) sync live via email-link or Cloud Admin grant while spoofing is rejected", async () => {
  const adminDb = adminContext().firestore();
  const financeUid = "finance_tanvir_uid";
  const financeDb = testEnv.authenticatedContext(financeUid, {
    email: "Tanvir.Finance@Gmail.com",
    email_verified: true,
  }).firestore();
  const eveDb = testEnv.authenticatedContext(ATTACKER_UID, {
    email: "eve@example.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).set({
      ownerId: ADMIN_UID,
      groupName: "Rising Star Group",
      joinCode: JOIN_CODE,
      syncTimestamp: 1000,
      updatedByUid: ADMIN_UID,
      sharedSettings: validSharedSettings(),
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("members").set({
      groupId: GROUP_ID,
      domainType: "members",
      records: {
        "RSG-002": {
          recordId: 3,
          memberId: "RSG-002",
          name: "Tanvir Ahmed",
          email: "tanvir.finance@gmail.com",
          role: "FINANCE_ADMIN",
          status: "ACTIVE",
        },
        "RSG-005": {
          recordId: 6,
          memberId: "RSG-005",
          name: "Inactive Admin",
          email: "eve@example.com",
          role: "MEMBER_ADMIN",
          status: "INACTIVE",
        },
      },
      syncTimestamp: 1000,
      updatedByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("funds").set({
      groupId: GROUP_ID,
      domainType: "funds",
      records: {},
      syncTimestamp: 1000,
      updatedByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Finance Admin connects Google Cloud with linkedMemberId RSG-002 and verified matching email
  await assertSucceeds(
    financeDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(financeUid).set({
      userId: financeUid,
      groupId: GROUP_ID,
      joinCode: JOIN_CODE,
      role: "MEMBER",
      displayName: "Tanvir Ahmed",
      email: "Tanvir.Finance@Gmail.com",
      linkedMemberId: "RSG-002",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Finance Admin can immediately write funds in real time (no manual toggle needed when email matches)
  await assertSucceeds(
    financeDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("funds").update({
      "records.fnd_10": {
        recordId: 10,
        memberId: "RSG-002",
        memberName: "Tanvir Ahmed",
        amount: 5000,
        date: "2026-04-12",
        description: "Monthly Share",
        addedBy: "Tanvir Ahmed (Finance Admin)",
        status: "VERIFIED",
        timestamp: 2000,
      },
      syncTimestamp: 2000,
      updatedByUid: financeUid,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Attacker Eve links RSG-002 (impersonation attempt with wrong Gmail) -> REJECTED!
  await assertSucceeds(
    eveDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(ATTACKER_UID).set({
      userId: ATTACKER_UID,
      groupId: GROUP_ID,
      joinCode: JOIN_CODE,
      role: "MEMBER",
      displayName: "Eve",
      email: "eve@example.com",
      linkedMemberId: "RSG-002",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    eveDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("funds").update({
      "records.fnd_hack": { id: 99, amount: 1 },
      syncTimestamp: 3000,
      updatedByUid: ATTACKER_UID,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Inactive admin Eve linking RSG-005 -> ALSO REJECTED!
  await assertSucceeds(
    eveDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(ATTACKER_UID).update({
      linkedMemberId: "RSG-005",
      updatedAt: new Date(Date.now() - 350),
    })
  );
  await assertFails(
    eveDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("funds").update({
      "records.fnd_hack2": { id: 100, amount: 1 },
      syncTimestamp: 3100,
      updatedByUid: ATTACKER_UID,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Promoted/email-linked admin can list memberships
  await assertSucceeds(
    financeDb.collection("groups").doc(GROUP_ID).collection("memberships").get()
  );
});

test("Finance Admin can self-link verified Gmail from placeholder email and immediately sync fund writes", async () => {
  const adminDb = adminContext().firestore();
  const financeUid = "finance-self-link-uid";
  const financeDb = testEnv.authenticatedContext(financeUid, {
    email: "tanvir.personal@gmail.com",
    email_verified: true,
  }).firestore();
  const eveDb = testEnv.authenticatedContext(ATTACKER_UID, {
    email: "eve@example.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).set({
      ownerId: ADMIN_UID,
      groupName: "Rising Star Group",
      joinCode: JOIN_CODE,
      syncTimestamp: 1000,
      updatedByUid: ADMIN_UID,
      sharedSettings: validSharedSettings(),
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("members").set({
      groupId: GROUP_ID,
      domainType: "members",
      records: {
        "RSG-000": {
          recordId: 1,
          memberId: "RSG-000",
          name: "Rafiqul Islam",
          email: "chairman@risingstargroup.org",
          role: "SUPER_ADMIN",
          status: "ACTIVE",
        },
        "RSG-002": {
          recordId: 3,
          memberId: "RSG-002",
          name: "Tanvir Ahmed",
          email: "finance@risingstargroup.org",
          role: "FINANCE_ADMIN",
          status: "ACTIVE",
        },
      },
      syncTimestamp: 1000,
      updatedByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("funds").set({
      groupId: GROUP_ID,
      domainType: "funds",
      records: {},
      syncTimestamp: 1000,
      updatedByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    financeDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(financeUid).set({
      userId: financeUid,
      groupId: GROUP_ID,
      joinCode: JOIN_CODE,
      role: "MEMBER",
      displayName: "Tanvir Ahmed",
      email: "tanvir.personal@gmail.com",
      linkedMemberId: "RSG-002",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Finance Admin saves their verified Google email on their own RSG-002 profile
  await assertSucceeds(
    financeDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("members").update({
      "records.RSG-002": {
        recordId: 3,
        memberId: "RSG-002",
        name: "Tanvir Ahmed",
        email: "tanvir.personal@gmail.com",
        role: "FINANCE_ADMIN",
        status: "ACTIVE",
      },
      syncTimestamp: 1500,
      updatedByUid: financeUid,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immediately after linking Gmail, Finance Admin can write funds live to all devices
  await assertSucceeds(
    financeDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("funds").update({
      "records.fnd_20": {
        recordId: 20,
        memberId: "RSG-002",
        memberName: "Tanvir Ahmed",
        amount: 7500,
        date: "2026-04-14",
        description: "Verified Finance Deposit",
        addedBy: "Tanvir Ahmed (Finance Admin)",
        status: "VERIFIED",
        timestamp: 2000,
      },
      syncTimestamp: 2000,
      updatedByUid: financeUid,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Attacker Eve cannot hijack RSG-002 after Finance Admin has claimed their Gmail
  await assertSucceeds(
    eveDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(ATTACKER_UID).set({
      userId: ATTACKER_UID,
      groupId: GROUP_ID,
      joinCode: JOIN_CODE,
      role: "MEMBER",
      displayName: "Eve",
      email: "eve@example.com",
      linkedMemberId: "RSG-002",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    eveDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("members").update({
      "records.RSG-002": {
        recordId: 3,
        memberId: "RSG-002",
        name: "Tanvir Ahmed",
        email: "eve@example.com",
        role: "FINANCE_ADMIN",
        status: "ACTIVE",
      },
      syncTimestamp: 2500,
      updatedByUid: ATTACKER_UID,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Attacker Eve also cannot claim Super Admin RSG-000 placeholder email
  await assertSucceeds(
    eveDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(ATTACKER_UID).update({
      linkedMemberId: "RSG-000",
      updatedAt: new Date(Date.now() - 250),
    })
  );
  await assertFails(
    eveDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("members").update({
      "records.RSG-000": {
        recordId: 1,
        memberId: "RSG-000",
        name: "Rafiqul Islam",
        email: "eve@example.com",
        role: "SUPER_ADMIN",
        status: "ACTIVE",
      },
      syncTimestamp: 2600,
      updatedByUid: ATTACKER_UID,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Livestock sync_state domains (lv_*) allow verified group access and reject unknown domains or non-members", async () => {
  const adminDb = adminContext().firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const eveDb = testEnv.authenticatedContext(ATTACKER_UID, { email: "eve@example.com", email_verified: true }).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).set({
      ownerId: ADMIN_UID,
      groupName: "Rising Star Group",
      joinCode: JOIN_CODE,
      syncTimestamp: 1000,
      updatedByUid: ADMIN_UID,
      sharedSettings: validSharedSettings(),
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(BOB_UID).set({
      userId: BOB_UID,
      groupId: GROUP_ID,
      joinCode: JOIN_CODE,
      role: "MEMBER",
      displayName: "Bob Member",
      email: "bob@example.com",
      linkedMemberId: "RSG-003",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("lv_animals").set({
      groupId: GROUP_ID,
      domainType: "lv_animals",
      records: {
        "RSG-LV-001": {
          animalCode: "RSG-LV-001",
          category: "Cow",
          purchasePrice: 85000,
          purchaseApprovalStatus: "APPROVED",
          isDeleted: false,
        },
      },
      syncTimestamp: 1000,
      updatedByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("lv_distributions").set({
      groupId: GROUP_ID,
      domainType: "lv_distributions",
      records: {},
      syncTimestamp: 1000,
      updatedByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Member Bob can read livestock domain; outsider Eve cannot
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("lv_animals").get()
  );
  await assertFails(
    eveDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("lv_animals").get()
  );

  // Unknown domain type is strictly denied by allowlist
  await assertFails(
    adminDb.collection("groups").doc(GROUP_ID).collection("sync_state").doc("lv_unknown_fake").set({
      groupId: GROUP_ID,
      domainType: "lv_unknown_fake",
      records: {},
      syncTimestamp: 1000,
      updatedByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Communication: presence directory, private 1-on-1 chat, delivery/seen receipts, and non-participant privacy isolation", async () => {
  const adminDb = adminContext().firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const charlieUid = "member_charlie_uid";
  const charlieDb = testEnv.authenticatedContext(charlieUid, { email: "charlie@example.com", email_verified: true }).firestore();
  const eveDb = testEnv.authenticatedContext(ATTACKER_UID, { email: "eve@example.com", email_verified: true }).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).set({
      ownerId: ADMIN_UID,
      groupName: "Rising Star Group",
      joinCode: JOIN_CODE,
      syncTimestamp: 1000,
      updatedByUid: ADMIN_UID,
      sharedSettings: validSharedSettings(),
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob and Charlie join group cleanly as verified MEMBERs
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(BOB_UID).set({
      userId: BOB_UID, groupId: GROUP_ID, joinCode: JOIN_CODE, role: "MEMBER",
      displayName: "Bob", email: "bob@example.com", linkedMemberId: "RSG-003", createdAt: past, updatedAt: past,
    })
  );
  await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(charlieUid).set({
      userId: charlieUid, groupId: GROUP_ID, joinCode: JOIN_CODE, role: "MEMBER",
      displayName: "Charlie", email: "charlie@example.com", linkedMemberId: "RSG-004", createdAt: past, updatedAt: past,
    })
  );

  // Presence: Bob publishes RSG-003 online; Charlie reads presence list; Bob cannot spoof RSG-004
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("presence").doc("RSG-003").set({
      memberId: "RSG-003", firebaseUid: BOB_UID, memberName: "Bob", role: "MEMBER",
      isOnline: true, lastSeenMillis: 1000, typingInConversationId: "", activeCallId: "",
      createdAt: past, updatedAt: past,
    })
  );
  await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("presence").doc("RSG-004").set({
      memberId: "RSG-004", firebaseUid: charlieUid, memberName: "Charlie", role: "MEMBER",
      isOnline: true, lastSeenMillis: 1000, typingInConversationId: "", activeCallId: "",
      createdAt: past, updatedAt: past,
    })
  );
  await assertSucceeds(charlieDb.collection("groups").doc(GROUP_ID).collection("presence").get());
  await assertFails(
    bobDb.collection("groups").doc(GROUP_ID).collection("presence").doc("RSG-004").set({
      memberId: "RSG-004", firebaseUid: BOB_UID, memberName: "Spoof", role: "MEMBER",
      isOnline: true, lastSeenMillis: 1000, typingInConversationId: "", activeCallId: "",
      createdAt: past, updatedAt: past,
    })
  );

  // Eve (non-group member) cannot read presence
  await assertFails(eveDb.collection("groups").doc(GROUP_ID).collection("presence").get());

  // Bob creates DM conversation with Charlie and sends a message
  const convId = "CONV_DM_RSG-003__RSG-004";
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("conversations").doc(convId).set({
      conversationId: convId, title: "Bob & Charlie", isGroup: false,
      participantMemberIds: ["RSG-003", "RSG-004"],
      participantUids: [BOB_UID, charlieUid],
      adminMemberId: "RSG-003", createdByUid: BOB_UID,
      lastMessageText: "Hello Charlie", lastMessageTime: 1500, isDeleted: false,
      createdAt: past, updatedAt: past,
    })
  );

  const msgRef = bobDb.collection("groups").doc(GROUP_ID).collection("conversations").doc(convId).collection("messages").doc("MSG-1");
  await assertSucceeds(
    msgRef.set({
      messageId: "MSG-1", conversationId: convId,
      participantUids: [BOB_UID, charlieUid],
      participantMemberIds: ["RSG-003", "RSG-004"],
      senderId: "RSG-003", senderUid: BOB_UID, senderName: "Bob",
      text: "Hello Charlie!", attachmentType: "NONE", attachmentName: "", attachmentUri: "",
      replyToMessageId: "", replyToText: "", forwardedFrom: "",
      deliveredToMemberIds: [], seenByMemberIds: [],
      isEdited: false, isDeleted: false, clientTimestamp: 1500,
      createdAt: past, updatedAt: past,
    })
  );

  // Charlie lists conversations & messages via where(array-contains) and marks delivered/seen
  await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("conversations")
      .where("participantUids", "array-contains", charlieUid).get()
  );
  await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("conversations").doc(convId).collection("messages")
      .where("participantUids", "array-contains", charlieUid).get()
  );
  await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("conversations").doc(convId).collection("messages").doc("MSG-1").update({
      deliveredToMemberIds: ["RSG-004"],
      seenByMemberIds: ["RSG-004"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Charlie cannot edit Bob's message text; Bob can edit own text
  await assertFails(
    charlieDb.collection("groups").doc(GROUP_ID).collection("conversations").doc(convId).collection("messages").doc("MSG-1").update({
      text: "Tampered text",
      isEdited: true,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    msgRef.update({
      text: "Hello Charlie (edited)",
      isEdited: true,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // 3rd group member (Admin) cannot list Bob & Charlie's private messages without being in participantUids
  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(ADMIN_UID).set({
      userId: ADMIN_UID, groupId: GROUP_ID, joinCode: JOIN_CODE, role: "ADMIN",
      displayName: "Admin", email: "muhammodsanaullahmasum@gmail.com", linkedMemberId: "RSG-000", createdAt: past, updatedAt: past,
    })
  );
  const filteredSnap = await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).collection("conversations").doc(convId).collection("messages")
      .where("participantUids", "array-contains", ADMIN_UID).get()
  );
  if (!filteredSnap.empty) throw new Error("Non-participant should see 0 docs");
  await assertFails(
    adminDb.collection("groups").doc(GROUP_ID).collection("conversations").doc(convId).collection("messages").get()
  );
  await assertFails(
    adminDb.collection("groups").doc(GROUP_ID).collection("conversations").doc(convId).collection("messages").doc("MSG-1").get()
  );
});

test("Communication: WebRTC 1-on-1 Call signaling, ICE candidates, Group Meetings moderation & Notifications", async () => {
  const adminDb = adminContext().firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const charlieUid = "member_charlie_uid";
  const charlieDb = testEnv.authenticatedContext(charlieUid, { email: "charlie@example.com", email_verified: true }).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).set({
      ownerId: ADMIN_UID, groupName: "Rising Star Group", joinCode: JOIN_CODE,
      syncTimestamp: 1000, updatedByUid: ADMIN_UID, sharedSettings: validSharedSettings(), createdAt: past, updatedAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(BOB_UID).set({
      userId: BOB_UID, groupId: GROUP_ID, joinCode: JOIN_CODE, role: "MEMBER",
      displayName: "Bob", email: "bob@example.com", linkedMemberId: "RSG-003", createdAt: past, updatedAt: past,
    })
  );
  await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(charlieUid).set({
      userId: charlieUid, groupId: GROUP_ID, joinCode: JOIN_CODE, role: "MEMBER",
      displayName: "Charlie", email: "charlie@example.com", linkedMemberId: "RSG-004", createdAt: past, updatedAt: past,
    })
  );

  // Bob calls Charlie (VIDEO)
  const callId = "CALL-1001";
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("calls").doc(callId).set({
      callId, callerMemberId: "RSG-003", callerUid: BOB_UID, callerName: "Bob",
      receiverMemberId: "RSG-004", receiverUid: charlieUid, receiverName: "Charlie",
      participantUids: [BOB_UID, charlieUid],
      callType: "VIDEO", state: "CALLING",
      sdpOffer: "v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n", sdpAnswer: "",
      startedAtMillis: 1000, connectedAtMillis: 0, endedAtMillis: 0, durationSeconds: 0,
      createdAt: past, updatedAt: past,
    })
  );

  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("calls").doc(callId).collection("offerCandidates").doc("ICE-1").set({
      candidate: "candidate:1 1 UDP 2122252543 192.168.1.2 50000 typ host",
      sdpMid: "0", sdpMLineIndex: 0, senderUid: BOB_UID, participantUids: [BOB_UID, charlieUid], createdAt: past,
    })
  );

  // Charlie listens via participantUids, answers call, and posts answerCandidate
  await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("calls")
      .where("participantUids", "array-contains", charlieUid).get()
  );
  await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("calls").doc(callId).update({
      state: "ACCEPTED",
      sdpAnswer: "v=0\r\no=- 456 2 IN IP4 127.0.0.1\r\n",
      connectedAtMillis: 2500,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("calls").doc(callId).collection("answerCandidates").doc("ICE-A1").set({
      candidate: "candidate:2 1 UDP 2122252543 192.168.1.3 50001 typ host",
      sdpMid: "0", sdpMLineIndex: 0, senderUid: charlieUid, participantUids: [BOB_UID, charlieUid], createdAt: past,
    })
  );

  // Uninvolved 3rd member (Admin) cannot read private call or ICE candidates
  await assertFails(adminDb.collection("groups").doc(GROUP_ID).collection("calls").doc(callId).get());
  await assertFails(
    adminDb.collection("groups").doc(GROUP_ID).collection("calls").doc(callId).collection("offerCandidates").doc("ICE-1").get()
  );

  // Group Meeting creation, participant join, host mute moderation & signal relay
  const mtgId = "RSG-MTG-101";
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("meetings").doc(mtgId).set({
      meetingId: mtgId, title: "Q4 Operations Sync", agenda: "Budget & Ops",
      organizerId: "RSG-003", organizerUid: BOB_UID, organizerName: "Bob",
      password: "999", isInstant: true, scheduledStartTime: 2000, durationMinutes: 45,
      status: "ONGOING", coHostMemberIds: [], createdAt: past, updatedAt: past,
    })
  );
  await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("meetings").doc(mtgId).collection("participants").doc("RSG-004").set({
      memberId: "RSG-004", uid: charlieUid, memberName: "Charlie", role: "PARTICIPANT",
      audioMuted: false, videoEnabled: true, mutedByHost: false, cameraDisabledByHost: false,
      isActiveInRoom: true, joinedAtMillis: 2100, createdAt: past, updatedAt: past,
    })
  );

  // Non-host Charlie cannot self-clear mutedByHost, whereas Host Bob CAN mute Charlie
  await assertFails(
    charlieDb.collection("groups").doc(GROUP_ID).collection("meetings").doc(mtgId).collection("participants").doc("RSG-004").update({
      mutedByHost: true, updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("meetings").doc(mtgId).collection("participants").doc("RSG-004").update({
      mutedByHost: true, audioMuted: true, updatedAt: new Date(Date.now() - 250),
    })
  );

  // Signals & Attendance
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("meetings").doc(mtgId).collection("signals").doc("SIG-1").set({
      fromUid: BOB_UID, fromMemberId: "RSG-003", toUid: charlieUid, toMemberId: "RSG-004",
      signalType: "OFFER", sdpOrCandidate: "v=0...", sdpMid: "", sdpMLineIndex: 0, createdAt: past,
    })
  );
  await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("meetings").doc(mtgId).collection("signals")
      .where("toUid", "==", charlieUid).get()
  );

  // Notifications
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("notifications").doc("NTF-1").set({
      notificationId: "NTF-1", recipientMemberId: "RSG-004", recipientUid: charlieUid,
      senderMemberId: "RSG-003", senderUid: BOB_UID,
      title: "Missed Video Call", message: "Bob called you",
      type: "CALL", referenceId: callId, isRead: false, clientTimestamp: 3000, createdAt: past, updatedAt: past,
    })
  );
  await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("notifications").doc("NTF-1").update({
      isRead: true, updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Communication: non-existent doc get() succeeds for members, participantMemberIds discovery & voice notes work, and 3rd-party isolation holds", async () => {
  const adminDb = adminContext().firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const charlieUid = "member_charlie_uid";
  const charlieDb = testEnv.authenticatedContext(charlieUid, { email: "charlie@example.com", email_verified: true }).firestore();
  const daveUid = "member_dave_uid";
  const daveDb = testEnv.authenticatedContext(daveUid, { email: "dave@example.com", email_verified: true }).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    adminDb.collection("groups").doc(GROUP_ID).set({
      ownerId: ADMIN_UID, groupName: "Rising Star Group", joinCode: JOIN_CODE,
      syncTimestamp: 1000, updatedByUid: ADMIN_UID, sharedSettings: validSharedSettings(), createdAt: past, updatedAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(BOB_UID).set({
      userId: BOB_UID, groupId: GROUP_ID, joinCode: JOIN_CODE, role: "MEMBER",
      displayName: "Bob", email: "bob@example.com", linkedMemberId: "RSG-003", createdAt: past, updatedAt: past,
    })
  );
  await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(charlieUid).set({
      userId: charlieUid, groupId: GROUP_ID, joinCode: JOIN_CODE, role: "MEMBER",
      displayName: "Charlie", email: "charlie@example.com", linkedMemberId: "RSG-004", createdAt: past, updatedAt: past,
    })
  );
  await assertSucceeds(
    daveDb.collection("groups").doc(GROUP_ID).collection("memberships").doc(daveUid).set({
      userId: daveUid, groupId: GROUP_ID, joinCode: JOIN_CODE, role: "MEMBER",
      displayName: "Dave", email: "dave@example.com", linkedMemberId: "RSG-005", createdAt: past, updatedAt: past,
    })
  );

  // Non-existent conversation, message, and call .get() must NOT return PERMISSION_DENIED for non-admin members
  const convId = "CONV_DM_RSG-003__RSG-004";
  const missingConv = await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("conversations").doc(convId).get()
  );
  if (missingConv.exists) throw new Error("Expected conversation not to exist yet");
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("conversations").doc(convId).collection("messages").doc("MSG-MISSING").get()
  );
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("calls").doc("CALL-MISSING").get()
  );

  // Bob creates DM conversation even before Charlie's UID is known (participantUids=[BOB_UID], participantMemberIds=["RSG-003","RSG-004"])
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("conversations").doc(convId).set({
      conversationId: convId, title: "Bob & Charlie", isGroup: false,
      participantMemberIds: ["RSG-003", "RSG-004"],
      participantUids: [BOB_UID],
      adminMemberId: "RSG-003", createdByUid: BOB_UID,
      lastMessageText: "", lastMessageTime: 1000, isDeleted: false,
      createdAt: past, updatedAt: past,
    })
  );

  // Bob sends VOICE message before Charlie UID backfill
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("conversations").doc(convId).collection("messages").doc("MSG-VOICE-1").set({
      messageId: "MSG-VOICE-1", conversationId: convId,
      participantUids: [BOB_UID],
      participantMemberIds: ["RSG-003", "RSG-004"],
      senderId: "RSG-003", senderUid: BOB_UID, senderName: "Bob",
      text: "Voice Message", attachmentType: "VOICE",
      attachmentName: "rsg_voice_1.m4a",
      attachmentUri: "data:audio/mp4;base64,AAAAIGZ0eXBtcDQy",
      replyToMessageId: "", replyToText: "", forwardedFrom: "",
      deliveredToMemberIds: ["RSG-003"], seenByMemberIds: ["RSG-003"],
      isEdited: false, isDeleted: false, clientTimestamp: 1600,
      createdAt: past, updatedAt: past,
    })
  );

  // Charlie discovers both conversation and voice message via participantMemberIds
  const charlieConvs = await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("conversations")
      .where("participantMemberIds", "array-contains", "RSG-004").get()
  );
  if (charlieConvs.size !== 1) throw new Error("Charlie should discover conversation via participantMemberIds");

  const charlieMsgs = await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("conversations").doc(convId).collection("messages")
      .where("participantMemberIds", "array-contains", "RSG-004").get()
  );
  if (charlieMsgs.size !== 1) throw new Error("Charlie should receive voice message via participantMemberIds");

  // Call created with participantMemberIds allows receiver query + update via linkedMemberId even if caller used same/other UID
  const callId = "CALL-MEM-2001";
  await assertSucceeds(
    bobDb.collection("groups").doc(GROUP_ID).collection("calls").doc(callId).set({
      callId, callerMemberId: "RSG-003", callerUid: BOB_UID, callerName: "Bob",
      receiverMemberId: "RSG-004", receiverUid: BOB_UID, receiverName: "Charlie",
      participantUids: [BOB_UID, BOB_UID],
      participantMemberIds: ["RSG-003", "RSG-004"],
      callType: "VIDEO", state: "CALLING",
      sdpOffer: "v=0\r\n", sdpAnswer: "",
      startedAtMillis: 2000, connectedAtMillis: 0, endedAtMillis: 0, durationSeconds: 0,
      createdAt: past, updatedAt: past,
    })
  );
  const charlieCalls = await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("calls")
      .where("participantMemberIds", "array-contains", "RSG-004").get()
  );
  if (charlieCalls.size !== 1) throw new Error("Charlie should receive call via participantMemberIds");
  await assertSucceeds(
    charlieDb.collection("groups").doc(GROUP_ID).collection("calls").doc(callId).update({
      state: "RINGING",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Uninvolved 3rd member Dave MUST still be denied get() on existing private docs
  await assertFails(daveDb.collection("groups").doc(GROUP_ID).collection("conversations").doc(convId).get());
  await assertFails(daveDb.collection("groups").doc(GROUP_ID).collection("conversations").doc(convId).collection("messages").doc("MSG-VOICE-1").get());
  await assertFails(daveDb.collection("groups").doc(GROUP_ID).collection("calls").doc(callId).get());
});





