/**
 * Test Persistence Lifecycle:
 * Verifies creating, reading, updating, and deleting records,
 * simulating complete application closure, reopening, and reading back previously saved records.
 */

import assert from "node:assert";
import { hostBridge } from "../bundle/modules/host-bridge.js";
import { StorageStore } from "../bundle/modules/storage-store.js";

async function runPersistenceLifecycleTest() {
  console.log("\n--- START PERSISTENCE LIFECYCLE TEST ---");

  // Simulate Anna Host APS backend (Durable Postgres KV store on Anna server)
  const serverApsDatabase = new Map();

  const mockAnnaHostRuntime = {
    appId: "app-urge-breaker",
    windowUuid: "win-test-uuid-1",
    storage: {
      get: async ({ key, scope }) => {
        assert.strictEqual(scope, "app", "Scope must be 'app'");
        if (serverApsDatabase.has(key)) {
          return { value: JSON.parse(serverApsDatabase.get(key)), exists: true, etag: "W/etag-1" };
        }
        return { value: null, exists: false };
      },
      set: async ({ key, value, scope }) => {
        assert.strictEqual(scope, "app", "Scope must be 'app'");
        serverApsDatabase.set(key, JSON.stringify(value));
        return { ok: true, etag: "W/etag-2", size_bytes: JSON.stringify(value).length };
      },
      delete: async ({ key, scope }) => {
        assert.strictEqual(scope, "app", "Scope must be 'app'");
        serverApsDatabase.delete(key);
        return { ok: true, deleted: true };
      },
      list: async ({ prefix, scope }) => {
        assert.strictEqual(scope, "app", "Scope must be 'app'");
        const items = [];
        for (const [k, v] of serverApsDatabase.entries()) {
          if (!prefix || k.startsWith(prefix)) {
            items.push({ key: k, size_bytes: v.length, etag: "W/etag" });
          }
        }
        return { items, next_cursor: null };
      },
    },
  };

  // Bind host bridge to Anna Host APS runtime
  hostBridge.isConnected = true;
  hostBridge.anna = mockAnnaHostRuntime;

  // Step 1: Simulate First App Launch
  const appSession1 = new StorageStore();
  await appSession1.loadAll();

  // Create & Save Settings
  await appSession1.updateSettings({
    dailyGoalMinutes: 120,
    checkinIntervalMinutes: 10,
    countBackgroundTime: true,
    timeMultiplier: 1,
  });

  // 1. Record an earlier completed session
  await appSession1.recordCompletedSession({
    id: "sess_completed_99",
    intention: "Morning Planning",
    targetMinutes: 25,
    accumulatedElapsedMs: 1500000,
    actualDurationMinutes: 25,
    checkinsCount: 2,
    status: "completed",
  });

  // 2. Start and persist an ongoing Active Focus Session
  const activeSessionSnapshot = {
    id: "sess_lifecycle_101",
    state: "running",
    intention: "Verify APS Lifecycle",
    targetMinutes: 45,
    accumulatedElapsedMs: 300000, // 5 minutes elapsed
    accumulatedPausedMs: 0,
    startedAtWall: Date.now() - 300000,
    lastPersistedWall: Date.now(),
    acknowledgedThresholds: [],
    checkinEvents: [],
  };
  await appSession1.saveActiveSession(activeSessionSnapshot);

  // 3. Create a Journal Entry
  const journalEntry = await appSession1.addJournalEntry({
    trigger: "Social Feed",
    activity: "Writing lifecycle test",
    intention: "Complete audit",
    choice: "resisted",
    interventionApplied: "2-Min Mindful Pause",
    notes: "Testing cross-session persistence",
    difficulty: 3,
  });

  console.log("✓ Session 1: Saved settings, active session, journal entry, and completed session to APS.");

  // Step 2: SIMULATE APPLICATION WINDOW CLOSURE
  // Destroy the in-memory store object completely
  delete appSession1.settings;
  delete appSession1.journal;
  delete appSession1.sessions;
  delete appSession1.activeSessionSnapshot;

  console.log("✓ Application closed: In-memory store destroyed.");

  // Step 3: SIMULATE APPLICATION REOPENING IN A NEW WINDOW / INSTANCE
  const appSession2 = new StorageStore();
  await appSession2.loadAll();

  // Step 4: VERIFY RESTORATION OF PREVIOUSLY SAVED RECORDS FROM APS
  const restoredSettings = appSession2.getSettings();
  assert.strictEqual(restoredSettings.dailyGoalMinutes, 120, "Daily goal setting must survive restart");
  assert.strictEqual(restoredSettings.checkinIntervalMinutes, 10, "Checkin interval must survive restart");
  assert.strictEqual(restoredSettings.timeMultiplier, 1, "Time multiplier must default to 1");

  const restoredJournal = appSession2.getJournalEntries();
  assert.ok(restoredJournal.length >= 1, "Journal entries must survive restart");
  const foundEntry = restoredJournal.find((e) => e.id === journalEntry.id);
  assert.ok(foundEntry, "Specific journal entry must be restored");
  assert.strictEqual(foundEntry.trigger, "Social Feed");
  assert.strictEqual(foundEntry.choice, "resisted");

  const restoredSessions = appSession2.getSessions();
  assert.ok(restoredSessions.length >= 1, "Completed sessions must survive restart");
  assert.strictEqual(restoredSessions[0].intention, "Morning Planning");
  assert.strictEqual(restoredSessions[0].actualDurationMinutes, 25);

  const restoredActive = appSession2.getActiveSession();
  assert.ok(restoredActive, "Active session snapshot must survive restart");
  assert.strictEqual(restoredActive.id, "sess_lifecycle_101");
  assert.strictEqual(restoredActive.accumulatedElapsedMs, 300000);

  console.log("✓ Session 2: Successfully read previously saved records on reopening from APS.");

  // Step 5: UPDATE AND DELETE OPERATIONS IN NEW INSTANCE
  await appSession2.updateJournalEntry(journalEntry.id, { notes: "Updated in Session 2" });
  assert.strictEqual(appSession2.journal.find((e) => e.id === journalEntry.id).notes, "Updated in Session 2");

  await appSession2.deleteJournalEntry(journalEntry.id);
  assert.strictEqual(appSession2.journal.some((e) => e.id === journalEntry.id), false);
  console.log("✓ Session 2: Successfully updated and deleted records in APS.");

  // Reset hostBridge
  hostBridge.isConnected = false;
  hostBridge.anna = null;

  console.log("--- PERSISTENCE LIFECYCLE TEST PASSED COMPLETELY ---\n");
}

runPersistenceLifecycleTest().catch((e) => {
  console.error("Persistence Lifecycle Test Failed:", e);
  process.exit(1);
});
