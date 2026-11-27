const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_mom_101";
const BOB_UID = "bob_other_202";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated users cannot read or write any MomCare collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("medicineSchedules").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Intruder",
      email: "x@y.com",
      phoneNumber: "01700000000",
      preferredLanguage: "bn",
      notificationsEnabled: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("UserProfile: owner create, partial update, ghost-field reject, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Rahima Khatun",
      email: "rahima@example.com",
      phoneNumber: "01711223344",
      preferredLanguage: "bn",
      notificationsEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update succeeds while preserving createdAt & userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Rahima Begum",
      emergencyContact: "01811223344",
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field / @DocumentId id field
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      fullName: "Bob",
      email: "b@b.com",
      phoneNumber: "019",
      preferredLanguage: "en",
      notificationsEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot read or modify Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ fullName: "Hacked", updatedAt: pastDate() }));
});

test("MedicineSchedules: enforces strictly 3 ESP32 slots (slot_1..slot_3), bounds, and owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("medicineSchedules").doc("slot_1").set({
      userId: ALICE_UID,
      slotNumber: 1,
      medicineName: "Iron & Folic Acid",
      hour: 8,
      minute: 0,
      instructions: "After breakfast",
      active: true,
      syncStatus: "PENDING_SYNC",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial toggle active & syncStatus succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("medicineSchedules").doc("slot_1").update({
      active: false,
      syncStatus: "SYNCED",
      updatedAt: pastDate(1000),
    })
  );

  // Slot 4 must be rejected (ESP32 supports only 3 schedules)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("medicineSchedules").doc("slot_4").set({
      userId: ALICE_UID,
      slotNumber: 4,
      medicineName: "Extra",
      hour: 10,
      minute: 0,
      instructions: "",
      active: true,
      syncStatus: "PENDING_SYNC",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Mismatched slotNumber vs docId fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("medicineSchedules").doc("slot_2").set({
      userId: ALICE_UID,
      slotNumber: 1,
      medicineName: "Calcium",
      hour: 14,
      minute: 0,
      instructions: "",
      active: true,
      syncStatus: "PENDING_SYNC",
      createdAt: now,
      updatedAt: now,
    })
  );

  // List query succeeds for owner, fails for Bob
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("medicineSchedules").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("medicineSchedules").get());
});

test("AncProfile, MedicineHistory, Devices, Notifications, and SyncLogs parity & bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  // ANC Profile (valid 2026..2060 matching ESP32)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ancProfiles").doc("primary").set({
      userId: ALICE_UID,
      lmpTimestampMs: 1775000000000,
      eddTimestampMs: 1799192000000,
      ancDay: 1,
      ancMonth: 12,
      ancYear: 2026,
      reminderHour: 9,
      reminderMinute: 0,
      notes: "Regular checkup",
      syncStatus: "PENDING_SYNC",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid year < 2026 rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("ancProfiles").doc("bad").set({
      userId: ALICE_UID,
      lmpTimestampMs: 0,
      eddTimestampMs: 0,
      ancDay: 1,
      ancMonth: 12,
      ancYear: 2024,
      reminderHour: 9,
      reminderMinute: 0,
      notes: "",
      syncStatus: "PENDING_SYNC",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Medicine History
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("medicineHistory").doc("slot_1_2026-11-27").set({
      userId: ALICE_UID,
      scheduleId: "slot_1",
      slotNumber: 1,
      medicineName: "Iron & Folic Acid",
      scheduledDateKey: "2026-11-27",
      scheduledHour: 8,
      scheduledMinute: 0,
      status: "TAKEN",
      confirmationSource: "MOBILE_APP",
      completedAtMs: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // ESP32 Device
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("esp32_main").set({
      userId: ALICE_UID,
      deviceName: "MomCare Box",
      hardwareId: "ESP32-MOMCARE-01",
      localIpAddress: "192.168.1.50",
      pairingCode: "1234",
      connectionStatus: "DISCONNECTED",
      rtcStatus: "UNKNOWN",
      deviceTimeText: "",
      syncStatus: "PENDING",
      lastEventText: "Device paired",
      lastSeenMs: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Notification + read update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").set({
      userId: ALICE_UID,
      category: "MEDICINE_REMINDER",
      title: "ওষুধের সময় হয়েছে",
      body: "Iron & Folic Acid (08:00)",
      eventKey: "med_1_2026-11-27",
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").update({
      read: true,
      updatedAt: pastDate(500),
    })
  );

  // SyncLog (create allowed, update denied)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("syncLogs").doc("log_1").set({
      userId: ALICE_UID,
      deviceId: "esp32_main",
      direction: "APP_TO_FIREBASE",
      status: "SUCCESS",
      summary: "Schedules saved to cloud",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("syncLogs").doc("log_1").update({
      status: "FAILED",
      updatedAt: pastDate(200),
    })
  );

  // Cross-user isolation checks
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("medicineHistory").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("ancProfiles").get());

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("syncLogs").doc("log_future").set({
      userId: ALICE_UID,
      deviceId: "esp32_main",
      direction: "APP_TO_FIREBASE",
      status: "SUCCESS",
      summary: "Future tamper",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
