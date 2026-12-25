const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const HOST_UID = "host_user_001";
const GUEST_UID = "guest_user_002";
const OUTSIDER_UID = "outsider_003";
const OWNER_UID = "owner_admin_001";
const OWNER_EMAIL = "fxrnxntelles@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validDuelPayload(overrides = {}) {
  const past = new Date(Date.now() - 2000);
  return {
    hostId: HOST_UID,
    hostName: "Vortex",
    guestId: "",
    guestName: "",
    memberUids: [HOST_UID],
    code: "CYB901",
    status: "waiting",
    roundNumber: 1,
    maxRounds: 3,
    hostScore: 0,
    guestScore: 0,
    roundEndsAtMs: 0,
    winnerId: "",
    arenaTheme: "NEON_GRID",
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validPlayerPayload(uid, memberUids, overrides = {}) {
  return {
    userId: uid,
    memberUids,
    displayName: uid === HOST_UID ? "Vortex" : "Spectre",
    posX: 0.0,
    posZ: uid === HOST_UID ? 10.0 : -10.0,
    yawDeg: uid === HOST_UID ? 0.0 : 180.0,
    hp: 100,
    shield: 50,
    ammo: 12,
    seq: 1,
    lastShotAtMs: 0,
    lastHitAtMs: 0,
    lastDamage: 0,
    shotsFired: 0,
    shotsHit: 0,
    updatedAt: new Date(Date.now() - 1000),
    ...overrides,
  };
}

function validProfilePayload(uid, overrides = {}) {
  return {
    userId: uid,
    displayName: "CyberAgent",
    coins: 3500,
    diamonds: 280,
    level: 1,
    passTier: 1,
    badges: [],
    banned: false,
    botDifficulty: "FACIL",
    aimAssistStrength: 0.45,
    aimSensitivity: 0.30,
    updatedAt: new Date(Date.now() - 1000),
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write duels, players, profiles, or stats", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("duels").get());
  await assertFails(unauth.collection("duels").doc("duel_1").set(validDuelPayload()));
  await assertFails(unauth.collection("users").doc(HOST_UID).collection("stats").get());
  await assertFails(unauth.collection("user_profiles").doc(HOST_UID).get());
  await assertFails(unauth.collection("redeem_codes").get());
});

test("Host creates waiting duel + initial player state in atomic batch; unfiltered list fails", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const duelRef = hostDb.collection("duels").doc("duel_alpha");
  const playerRef = duelRef.collection("players").doc(HOST_UID);

  const batch = hostDb.batch();
  batch.set(duelRef, validDuelPayload());
  batch.set(playerRef, validPlayerPayload(HOST_UID, [HOST_UID]));
  await assertSucceeds(batch.commit());

  await assertSucceeds(
    hostDb.collection("duels").where("memberUids", "array-contains", HOST_UID).get()
  );
  await assertSucceeds(
    hostDb.collection("duels").where("status", "==", "waiting").where("guestId", "==", "").get()
  );
  await assertSucceeds(
    duelRef.collection("players").where("memberUids", "array-contains", HOST_UID).get()
  );

  await assertFails(hostDb.collection("duels").get());
  await assertFails(duelRef.collection("players").get());
});

test("Extra @DocumentId 'id' key or tampered future timestamp is rejected", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  await assertFails(
    hostDb.collection("duels").doc("duel_bad_id").set({
      id: "duel_bad_id",
      ...validDuelPayload(),
    })
  );
  await assertFails(
    hostDb.collection("duels").doc("duel_future").set(
      validDuelPayload({ updatedAt: new Date(Date.now() + 60000) })
    )
  );
});

test("Guest joins waiting duel atomically; outsider cannot read or overwrite players", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const duelRefHost = hostDb.collection("duels").doc("duel_join");
  const setupBatch = hostDb.batch();
  setupBatch.set(duelRefHost, validDuelPayload());
  setupBatch.set(
    duelRefHost.collection("players").doc(HOST_UID),
    validPlayerPayload(HOST_UID, [HOST_UID])
  );
  await assertSucceeds(setupBatch.commit());

  const guestDb = testEnv.authenticatedContext(GUEST_UID).firestore();
  const duelRefGuest = guestDb.collection("duels").doc("duel_join");
  const nowPast = new Date(Date.now() - 500);

  const joinBatch = guestDb.batch();
  joinBatch.update(duelRefGuest, {
    guestId: GUEST_UID,
    guestName: "Spectre",
    memberUids: [HOST_UID, GUEST_UID],
    status: "playing",
    roundEndsAtMs: Date.now() + 90000,
    updatedAt: nowPast,
  });
  joinBatch.set(
    duelRefGuest.collection("players").doc(GUEST_UID),
    validPlayerPayload(GUEST_UID, [HOST_UID, GUEST_UID])
  );
  joinBatch.update(duelRefGuest.collection("players").doc(HOST_UID), {
    memberUids: [HOST_UID, GUEST_UID],
    updatedAt: nowPast,
  });
  await assertSucceeds(joinBatch.commit());

  await assertSucceeds(
    duelRefGuest.collection("players").doc(GUEST_UID).update({
      posX: 3.5,
      seq: 2,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertFails(
    duelRefGuest.collection("players").doc(GUEST_UID).update({
      posX: 1.0,
      seq: 1,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  await assertFails(outsiderDb.collection("duels").doc("duel_join").get());
  await assertFails(
    outsiderDb.collection("duels").doc("duel_join").collection("players").doc(HOST_UID).get()
  );

  await assertSucceeds(
    duelRefHost.update({
      status: "finished",
      winnerId: HOST_UID,
      hostScore: 2,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    duelRefHost.update({
      status: "playing",
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("User stats are strictly isolated to owner", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const guestDb = testEnv.authenticatedContext(GUEST_UID).firestore();
  const past = new Date(Date.now() - 1000);

  await assertSucceeds(
    hostDb.collection("users").doc(HOST_UID).collection("stats").doc("summary").set({
      userId: HOST_UID,
      wins: 1,
      losses: 0,
      draws: 0,
      totalHits: 8,
      totalShots: 14,
      currentStreak: 1,
      bestStreak: 1,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    guestDb.collection("users").doc(HOST_UID).collection("stats").doc("summary").get()
  );
  await assertFails(
    hostDb.collection("users").doc(HOST_UID).collection("stats").doc("summary").update({
      createdAt: new Date(Date.now() - 200),
      wins: 2,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("PlayerProfile blocks self-awarded badges/bans and cross-user reads; verified Owner manages everything", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID, { email: "player@example.com", email_verified: true }).firestore();
  const fakeOwnerDb = testEnv.authenticatedContext("fake_owner", { email: OWNER_EMAIL, email_verified: false }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const guestDb = testEnv.authenticatedContext(GUEST_UID).firestore();

  // Normal player creates profile without badges/ban
  await assertSucceeds(hostDb.collection("user_profiles").doc(HOST_UID).set(validProfilePayload(HOST_UID)));

  // Normal player cannot self-assign CREADOR badge or list all profiles
  await assertFails(hostDb.collection("user_profiles").doc(HOST_UID).update({
    badges: ["CREADOR"],
    updatedAt: new Date(Date.now() - 200),
  }));
  await assertFails(hostDb.collection("user_profiles").get());

  // Unverified email spoofing Owner is rejected
  await assertFails(fakeOwnerDb.collection("user_profiles").get());
  await assertFails(fakeOwnerDb.collection("user_profiles").doc(HOST_UID).update({ banned: true }));

  // Another regular player cannot read host profile
  await assertFails(guestDb.collection("user_profiles").doc(HOST_UID).get());

  // Verified Owner can list profiles, grant badges, gift currencies, and moderate
  await assertSucceeds(ownerDb.collection("user_profiles").get());
  await assertSucceeds(ownerDb.collection("user_profiles").doc(HOST_UID).update({
    badges: ["CREADOR", "VERIFICADO"],
    diamonds: 1280,
    passTier: 10,
    updatedAt: new Date(Date.now() - 100),
  }));
});

test("Mail, redeem codes, events, and shop price overrides enforce Owner admin writes", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID, { email: "player@example.com", email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const past = new Date(Date.now() - 1000);

  // Regular user cannot send mail, create redeem codes, events, or price overrides
  await assertFails(hostDb.collection("users").doc(HOST_UID).collection("mail").doc("m1").set({
    title: "Hack",
    body: "Free",
    coins: 999999,
    diamonds: 999999,
    claimed: false,
    createdAt: past,
  }));
  await assertFails(hostDb.collection("redeem_codes").doc("HACK1").set({
    code: "HACK1", coins: 5000, diamonds: 500, maxUses: 10, usedCount: 0, active: true,
  }));
  await assertFails(hostDb.collection("events").doc("ev1").set({
    title: "Fake", description: "Nope", active: true,
  }));
  await assertFails(hostDb.collection("shop_overrides").doc("shadow_x").set({
    itemId: "shadow_x", coinPrice: 1, diamondPrice: 1, updatedAt: past,
  }));

  // Verified Owner creates all four
  await assertSucceeds(ownerDb.collection("users").doc(HOST_UID).collection("mail").doc("m1").set({
    title: "Regalo Owner",
    body: "Disfruta tus diamantes",
    coins: 1500,
    diamonds: 200,
    claimed: false,
    createdAt: past,
  }));
  await assertSucceeds(ownerDb.collection("redeem_codes").doc("CYBER99").set({
    code: "CYBER99", coins: 1000, diamonds: 100, maxUses: 5, usedCount: 0, active: true,
  }));
  await assertSucceeds(ownerDb.collection("events").doc("ev1").set({
    title: "Evento Neón", description: "Bono semanal", active: true,
  }));
  await assertSucceeds(ownerDb.collection("shop_overrides").doc("shadow_x").set({
    itemId: "shadow_x", coinPrice: 9000, diamondPrice: 600, updatedAt: past,
  }));

  // Player can claim own mail (only 'claimed' field) and redeem code (+1 usedCount)
  await assertSucceeds(hostDb.collection("users").doc(HOST_UID).collection("mail").doc("m1").update({
    claimed: true,
  }));
  await assertFails(hostDb.collection("users").doc(HOST_UID).collection("mail").doc("m1").update({
    diamonds: 999999,
  }));
  await assertSucceeds(hostDb.collection("redeem_codes").doc("CYBER99").update({
    usedCount: 1,
  }));
  await assertFails(hostDb.collection("redeem_codes").doc("CYBER99").update({
    usedCount: 5,
  }));
});

test("Protected Owner itachigdx@gmail.com and delegated Owners have admin access and cannot be stripped or banned", async () => {
  const coOwnerDb = testEnv.authenticatedContext("co_owner_uid", {
    email: "itachigdx@gmail.com",
    email_verified: true,
  }).firestore();
  const primaryOwnerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  const friendUid = "friend_owner_uid";
  const friendEmail = "amigo.owner@gmail.com";
  const friendDb = testEnv.authenticatedContext(friendUid, {
    email: friendEmail,
    email_verified: true,
  }).firestore();
  const regularDb = testEnv.authenticatedContext(HOST_UID, {
    email: "player@example.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 1000);

  // Regular player creates own profile and cannot list allowlist or grant owner
  await assertSucceeds(friendDb.collection("user_profiles").doc(friendUid).set(
    validProfilePayload(friendUid, { email: friendEmail })
  ));
  await assertFails(regularDb.collection("owner_allowlist").get());
  await assertFails(regularDb.collection("owner_allowlist").doc("hack@gmail.com").set({
    email: "hack@gmail.com",
    addedBy: HOST_UID,
    active: true,
    createdAt: past,
  }));

  // itachigdx@gmail.com is a permanent protected Owner and can grant Owner by email and UID
  await assertSucceeds(coOwnerDb.collection("owner_allowlist").doc(friendEmail).set({
    email: friendEmail,
    addedBy: "co_owner_uid",
    active: true,
    createdAt: past,
  }));
  await assertSucceeds(coOwnerDb.collection("user_profiles").doc(friendUid).update({
    badges: ["OWNER", "CREADOR", "VERIFICADO"],
    banned: false,
    updatedAt: new Date(Date.now() - 300),
  }));

  // Delegated friend now has full Owner access (can list profiles and send rewards)
  await assertSucceeds(friendDb.collection("user_profiles").get());

  // Nobody — not even primaryOwner or coOwner — can strip OWNER or ban an OWNER account!
  await assertFails(primaryOwnerDb.collection("user_profiles").doc(friendUid).update({
    badges: ["CREADOR"],
    updatedAt: new Date(Date.now() - 200),
  }));
  await assertFails(friendDb.collection("user_profiles").doc(friendUid).update({
    banned: true,
    updatedAt: new Date(Date.now() - 200),
  }));

  // Delegated friend cannot remove another email from owner_allowlist; protected emails can never be deleted
  await assertFails(friendDb.collection("owner_allowlist").doc(friendEmail).delete());
  await assertFails(primaryOwnerDb.collection("owner_allowlist").doc("itachigdx@gmail.com").delete());
  await assertFails(primaryOwnerDb.collection("owner_allowlist").doc(OWNER_EMAIL).delete());
  await assertSucceeds(coOwnerDb.collection("owner_allowlist").doc(friendEmail).delete());
});

test("Mythic combat caps (HP 125, Shield 70) and audience redeem codes validate properly", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID, { email: "player@example.com", email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const past = new Date(Date.now() - 1000);

  await assertSucceeds(hostDb.collection("duels").doc("mythic_duel").set({
    hostId: HOST_UID,
    hostName: "MythicHost",
    guestId: "",
    guestName: "",
    memberUids: [HOST_UID],
    code: "MYTH99",
    status: "waiting",
    roundNumber: 1,
    maxRounds: 3,
    hostScore: 0,
    guestScore: 0,
    roundEndsAtMs: 0,
    winnerId: "",
    arenaTheme: "NEON_GRID",
    createdAt: past,
    updatedAt: past,
  }));

  await assertSucceeds(hostDb.collection("duels").doc("mythic_duel").collection("players").doc(HOST_UID).set({
    userId: HOST_UID,
    memberUids: [HOST_UID],
    displayName: "KingChaos",
    posX: 0,
    posZ: 10,
    yawDeg: 0,
    hp: 125,
    shield: 70,
    ammo: 12,
    seq: 1,
    lastShotAtMs: 0,
    lastHitAtMs: 0,
    lastDamage: 0,
    shotsFired: 0,
    shotsHit: 0,
    updatedAt: past,
  }));

  await assertSucceeds(ownerDb.collection("redeem_codes").doc("MOD-TEST").set({
    code: "MOD-TEST", coins: 800, diamonds: 60, skinId: "", audience: "MOD", maxUses: 10, usedCount: 0, active: true,
  }));
  await assertFails(ownerDb.collection("redeem_codes").doc("BAD-AUD").set({
    code: "BAD-AUD", coins: 800, diamonds: 60, skinId: "", audience: "HACKER", maxUses: 10, usedCount: 0, active: true,
  }));
});


