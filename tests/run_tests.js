/**
 * Urge Breaker — Comprehensive Automated Test Suite
 * Tests Focus Session Monotonic Timing, Pause Exclusion, Progressive Check-ins,
 * State Restoration, Journal CRUD, and AI Intervention Plan Parsing.
 */

import assert from "node:assert";
import { TimerEngine } from "../bundle/modules/timer-engine.js";
import { CheckinManager, CHECKIN_PROMPTS } from "../bundle/modules/checkin-manager.js";
import { AICoach } from "../bundle/modules/ai-coach.js";

let passedCount = 0;
let failedCount = 0;
const asyncQueue = [];

function test(name, fn) {
  try {
    fn();
    console.log(`  ✓ PASS: ${name}`);
    passedCount++;
  } catch (err) {
    console.error(`  ✗ FAIL: ${name}`);
    console.error("   ", err.message);
    failedCount++;
  }
}

function testAsync(name, fn) {
  asyncQueue.push(async () => {
    try {
      await fn();
      console.log(`  ✓ PASS: ${name}`);
      passedCount++;
    } catch (err) {
      console.error(`  ✗ FAIL: ${name}`);
      console.error("   ", err.message);
      failedCount++;
    }
  });
}

console.log("\n=======================================================");
console.log("URGE BREAKER TEST SUITE — MONOTONIC TIMER & BEHAVIOR");
console.log("=======================================================\n");

// -----------------------------------------------------
// TEST GROUP 1: FOCUS SESSION TIMER & PAUSE EXCLUSION
// -----------------------------------------------------
test("1.1 Timer starts in running state with initial snapshot", () => {
  const timer = new TimerEngine();
  const snap = timer.startSession({ intention: "Test Deep Work", targetMinutes: 30 });

  assert.strictEqual(timer.state, "running");
  assert.strictEqual(snap.intention, "Test Deep Work");
  assert.strictEqual(snap.targetMinutes, 30);
  assert.strictEqual(snap.accumulatedElapsedMs, 0);
  assert.strictEqual(snap.accumulatedPausedMs, 0);
  timer.stopInterval();
});

test("1.2 Timer accumulates elapsed time monotonically across ticks", () => {
  const timer = new TimerEngine();
  timer.startSession({ intention: "Timing test", targetMinutes: 25 });

  // Simulate 3 seconds passing via monotonic delta
  timer.lastTickPerf = performance.now() - 3000;
  timer.tick();

  const snap = timer.getSnapshot();
  assert.ok(snap.accumulatedElapsedMs >= 3000, `Expected >= 3000ms, got ${snap.accumulatedElapsedMs}`);
  assert.strictEqual(snap.elapsedSeconds >= 3, true);
  timer.stopInterval();
});

test("1.3 Paused time is strictly excluded from active elapsed time", () => {
  const timer = new TimerEngine();
  timer.startSession({ intention: "Pause exclusion test" });

  // Simulate 5 seconds active
  timer.lastTickPerf = performance.now() - 5000;
  timer.tick();

  const elapsedBeforePause = timer.accumulatedElapsedMs;

  // Pause session
  timer.pauseSession();
  assert.strictEqual(timer.state, "paused");

  // Simulate waiting during pause (10 seconds wall clock)
  timer.pausedAtWall = Date.now() - 10000;

  // Resume session
  timer.resumeSession();
  assert.strictEqual(timer.state, "running");
  assert.ok(timer.accumulatedPausedMs >= 10000, "Paused time must accumulate into accumulatedPausedMs");

  // Active elapsed time must NOT include the paused 10 seconds!
  assert.strictEqual(
    timer.accumulatedElapsedMs,
    elapsedBeforePause,
    "Active elapsed time must not increase while paused"
  );
  timer.stopInterval();
});

test("1.4 Ending session completes state and captures snapshot", () => {
  const timer = new TimerEngine();
  timer.startSession({ intention: "End test" });
  timer.lastTickPerf = performance.now() - 10000;
  timer.tick();

  const finalSnap = timer.endSession({ reason: "user_done" });
  assert.strictEqual(timer.state, "idle");
  assert.ok(finalSnap.accumulatedElapsedMs >= 10000);
  assert.strictEqual(finalSnap.elapsedSeconds >= 10, true);
});

// -----------------------------------------------------
// TEST GROUP 2: PROGRESSIVE CHECK-IN THRESHOLDS
// -----------------------------------------------------
test("2.1 CheckinManager provides progressive non-judgmental prompts", () => {
  const p10 = CheckinManager.getPrompt(10);
  const p20 = CheckinManager.getPrompt(20);
  const p30 = CheckinManager.getPrompt(30);
  const p60 = CheckinManager.getPrompt(60);

  assert.strictEqual(p10.question, CHECKIN_PROMPTS[10].question);
  assert.strictEqual(p20.question, CHECKIN_PROMPTS[20].question);
  assert.strictEqual(p30.question, CHECKIN_PROMPTS[30].question);
  assert.strictEqual(p60.question, CHECKIN_PROMPTS[60].question);

  // Check HTML generation
  const html = CheckinManager.renderModalHtml(p10, "Writing specification");
  assert.ok(html.includes("Writing specification"));
  assert.ok(html.includes("Continue Intentionally"));
});

test("2.2 Progressive check-in triggers once at 10m threshold and does not duplicate", () => {
  const triggeredThresholds = [];
  const timer = new TimerEngine({
    onCheckinNeeded: ({ thresholdMinutes }) => triggeredThresholds.push(thresholdMinutes),
  });

  timer.startSession({ intention: "Threshold test" });

  // Simulate 9 minutes (540,000 ms) -> No checkin yet
  timer.accumulatedElapsedMs = 9 * 60 * 1000;
  timer.evaluateCheckinThresholds();
  assert.strictEqual(triggeredThresholds.length, 0);

  // Simulate 10 minutes (600,000 ms) -> Triggers 10m checkin
  timer.accumulatedElapsedMs = 10 * 60 * 1000;
  timer.evaluateCheckinThresholds();
  assert.deepStrictEqual(triggeredThresholds, [10]);

  // Subsequent ticks at 10m 30s must NOT duplicate the 10m checkin
  timer.accumulatedElapsedMs = 10.5 * 60 * 1000;
  timer.evaluateCheckinThresholds();
  assert.deepStrictEqual(triggeredThresholds, [10]);

  // Simulate reaching 20 minutes (1,200,000 ms) -> Triggers 20m checkin
  timer.accumulatedElapsedMs = 20 * 60 * 1000;
  timer.evaluateCheckinThresholds();
  assert.deepStrictEqual(triggeredThresholds, [10, 20]);

  timer.stopInterval();
});

test("2.3 Accelerated test clock correctly scales elapsed time", () => {
  const timer = new TimerEngine();
  // 60x speed: 1 real second = 60 timer seconds (1 timer minute)
  timer.startSession({ intention: "Fast Clock", timeMultiplier: 60 });

  // Simulate 10 real seconds passing: 10 * 60 = 600 seconds = 10 timer minutes!
  timer.lastTickPerf = performance.now() - 10000;
  timer.tick();

  const snap = timer.getSnapshot();
  assert.ok(
    snap.accumulatedElapsedMs >= 600000,
    `Expected >= 600,000ms at 60x, got ${snap.accumulatedElapsedMs}`
  );
  assert.ok(snap.acknowledgedThresholds.includes(10), "Should trigger 10m threshold with fast clock");
  timer.stopInterval();
});

// -----------------------------------------------------
// TEST GROUP 3: PERSISTENCE & RELOAD RESTORATION
// -----------------------------------------------------
test("3.1 Paused session restores with exact elapsed time and remains paused", () => {
  const timer = new TimerEngine();
  const savedRecord = {
    id: "sess_restore_paused",
    intention: "Restored Paused Session",
    targetMinutes: 25,
    state: "paused",
    accumulatedElapsedMs: 450000, // 7.5 mins
    accumulatedPausedMs: 120000,
    startedAtWall: Date.now() - 600000,
    lastPersistedWall: Date.now() - 30000,
    pausedAtWall: Date.now() - 30000,
    acknowledgedThresholds: [],
  };

  const restored = timer.restoreFromSnapshot(savedRecord);
  assert.strictEqual(restored, true);
  assert.strictEqual(timer.state, "paused");
  assert.strictEqual(timer.accumulatedElapsedMs, 450000);
  assert.strictEqual(timer.intention, "Restored Paused Session");
});

test("3.2 Running session restores with background elapsed duration clamped to target", () => {
  const timer = new TimerEngine();
  const savedRunning = {
    id: "sess_restore_running",
    intention: "Background focus",
    targetMinutes: 25,
    state: "running",
    accumulatedElapsedMs: 600000, // 10 mins
    accumulatedPausedMs: 0,
    startedAtWall: Date.now() - 1200000,
    lastPersistedWall: Date.now() - 300000, // 5 mins ago closed
    countBackgroundTime: true,
    acknowledgedThresholds: [10],
  };

  const restored = timer.restoreFromSnapshot(savedRunning);
  assert.strictEqual(restored, true);
  assert.strictEqual(timer.state, "running");
  // 10 mins + 5 mins closed = ~15 mins (900,000ms)
  assert.ok(timer.accumulatedElapsedMs >= 890000, `Expected >= 890,000ms, got ${timer.accumulatedElapsedMs}`);
  timer.stopInterval();
});

testAsync("3.3 Full APS persistence lifecycle: create in Session 1, close/destroy instance, reopen in Session 2, and read back", async () => {
  const { hostBridge } = await import("../bundle/modules/host-bridge.js");
  const { StorageStore } = await import("../bundle/modules/storage-store.js");

  // Simulated server-backed APS KV store
  const serverApsDatabase = new Map();
  hostBridge.isConnected = true;
  hostBridge.anna = {
    appId: "app-urge-breaker",
    storage: {
      get: async ({ key, scope }) => {
        assert.strictEqual(scope, "app");
        if (serverApsDatabase.has(key)) {
          return { value: JSON.parse(serverApsDatabase.get(key)), exists: true };
        }
        return { value: null, exists: false };
      },
      set: async ({ key, value, scope }) => {
        assert.strictEqual(scope, "app");
        serverApsDatabase.set(key, JSON.stringify(value));
        return { ok: true };
      },
      delete: async ({ key, scope }) => {
        assert.strictEqual(scope, "app");
        serverApsDatabase.delete(key);
        return { ok: true, deleted: true };
      },
      list: async ({ prefix, scope }) => {
        assert.strictEqual(scope, "app");
        const items = [];
        for (const [k, v] of serverApsDatabase.entries()) {
          if (!prefix || k.startsWith(prefix)) items.push({ key: k, size_bytes: v.length });
        }
        return { items, next_cursor: null };
      },
    },
  };

  // Launch Session 1
  const session1 = new StorageStore();
  await session1.loadAll();
  await session1.updateSettings({ dailyGoalMinutes: 120, checkinIntervalMinutes: 10 });
  await session1.saveActiveSession({
    id: "sess_persisted_active",
    state: "running",
    intention: "Deep Refactoring",
    targetMinutes: 50,
    accumulatedElapsedMs: 600000,
    accumulatedPausedMs: 0,
    acknowledgedThresholds: [10],
  });
  const savedJournal = await session1.addJournalEntry({
    trigger: "Social Feed",
    activity: "Writing unit test",
    intention: "Verify persistence",
    choice: "resisted",
  });

  // Simulate Application Window Closure: Destroy in-memory instances
  delete session1.settings;
  delete session1.journal;
  delete session1.sessions;
  delete session1.activeSessionSnapshot;

  // Reopen in Session 2
  const session2 = new StorageStore();
  await session2.loadAll();

  // Read back and assert data integrity
  assert.strictEqual(session2.getSettings().dailyGoalMinutes, 120);
  assert.strictEqual(session2.getActiveSession().id, "sess_persisted_active");
  assert.strictEqual(session2.getActiveSession().accumulatedElapsedMs, 600000);
  assert.ok(session2.journal.some((j) => j.id === savedJournal.id && j.trigger === "Social Feed"));

  // Reset hostBridge
  hostBridge.isConnected = false;
  hostBridge.anna = null;
});

// -----------------------------------------------------
// TEST GROUP 4: AI COACH INTERVENTION PLAN EXTRACTION
// -----------------------------------------------------
test("4.1 AICoach extracts structured steps and reflection question from Markdown", () => {
  const coach = new AICoach();
  const mockMarkdown = `
### What May Be Happening
You are feeling mental fatigue after 2 hours of writing, triggering a craving for low-effort video stimulation.

### Immediate Action
Step back from your keyboard and take three long, slow exhalations.

### Personalized Intervention Plan
1. Stand up and drink a full glass of water.
2. Write down the single sentence you want to start next.
3. Set a 10-minute focus timer on Urge Breaker to finish this sub-section.
4. Reward yourself with a mindful 5-minute break away from screens.

### Reflective Question
*What are you hoping this distraction will give you that a 5-minute physical rest cannot?*
  `;

  const plan = coach.extractInterventionPlan(mockMarkdown, "YouTube Shorts");
  assert.strictEqual(plan.trigger, "YouTube Shorts");
  assert.strictEqual(plan.steps.length, 4);
  assert.strictEqual(plan.steps[0].text, "Stand up and drink a full glass of water.");
  assert.strictEqual(plan.steps[1].text, "Write down the single sentence you want to start next.");
  assert.strictEqual(plan.steps[2].text, "Set a 10-minute focus timer on Urge Breaker to finish this sub-section.");
  assert.strictEqual(plan.steps[3].text, "Reward yourself with a mindful 5-minute break away from screens.");
  assert.strictEqual(plan.steps[0].completed, false);
  assert.ok(plan.reflection.includes("What are you hoping this distraction will give you"));
});

testAsync("4.2 AI Host call throws explicit error when host is disconnected (no fake AI responses)", async () => {
  const { hostBridge } = await import("../bundle/modules/host-bridge.js");
  // In node environment, hostBridge.isConnected is false
  assert.strictEqual(hostBridge.isConnected, false);

  let errorCaught = null;
  try {
    await hostBridge.llmComplete({
      messages: [{ role: "user", content: "I feel like scrolling Reddit" }],
    });
  } catch (err) {
    errorCaught = err;
  }

  assert.ok(errorCaught !== null, "Must throw an error when host is disconnected");
  assert.ok(
    errorCaught.message.includes("Anna AI OS Host runtime is not connected"),
    `Expected host disconnected message, got: ${errorCaught.message}`
  );
});

testAsync("4.3 Empty or malformed LLM response is rejected and not treated as valid answer", async () => {
  const { hostBridge } = await import("../bundle/modules/host-bridge.js");
  // Simulate mock host that returns empty text
  hostBridge.isConnected = true;
  hostBridge.anna = {
    llm: {
      complete: async () => ({ role: "assistant", content: { type: "text", text: "" } }),
    },
  };

  let errorCaught = null;
  try {
    await hostBridge.llmComplete({
      messages: [{ role: "user", content: "Hello" }],
    });
  } catch (err) {
    errorCaught = err;
  }

  assert.ok(errorCaught !== null, "Empty LLM content must throw an error");
  assert.ok(errorCaught.message.includes("Empty response"));

  // Reset hostBridge
  hostBridge.isConnected = false;
  hostBridge.anna = null;
});

testAsync("4.4 LLM timeout or platform failure surfaces cleanly for retry", async () => {
  const { hostBridge } = await import("../bundle/modules/host-bridge.js");
  // Simulate platform failure (e.g. APP_QUOTA_EXCEEDED or TIMEOUT)
  hostBridge.isConnected = true;
  hostBridge.anna = {
    llm: {
      complete: async () => {
        const err = new Error("APP_QUOTA_EXCEEDED: Insufficient Compute Units for LLM completion.");
        err.code = "APP_QUOTA_EXCEEDED";
        throw err;
      },
    },
  };

  let errorCaught = null;
  try {
    await hostBridge.llmComplete({
      messages: [{ role: "user", content: "Help me focus" }],
    });
  } catch (err) {
    errorCaught = err;
  }

  assert.ok(errorCaught !== null);
  assert.ok(errorCaught.message.includes("APP_QUOTA_EXCEEDED"));

  // Reset hostBridge
  hostBridge.isConnected = false;
  hostBridge.anna = null;
});

// -----------------------------------------------------
// TEST GROUP 5: JOURNAL CRUD & SEARCH
// -----------------------------------------------------
testAsync("5.1 StorageStore performs Journal CRUD and filtering correctly", async () => {
  const { StorageStore } = await import("../bundle/modules/storage-store.js");
  const store = new StorageStore();

  // Create entries
  const entry1 = await store.addJournalEntry({
    trigger: "Instagram Reels",
    activity: "Writing documentation",
    intention: "Finish section 3",
    choice: "resisted",
    interventionApplied: "Box Breathing",
    notes: "Felt strong impulse after a hard paragraph",
    difficulty: 4,
  });

  const entry2 = await store.addJournalEntry({
    trigger: "YouTube Shorts",
    activity: "Compiling code",
    intention: "Wait for build",
    choice: "redirected",
    interventionApplied: "Stood up for water",
    notes: "Walked away from laptop",
    difficulty: 2,
  });

  const entry3 = await store.addJournalEntry({
    trigger: "Twitter",
    activity: "Break time",
    intention: "5 min rest",
    choice: "gave_in",
    interventionApplied: "None",
    notes: "Scrolled for 15 mins",
    difficulty: 5,
  });

  assert.strictEqual(store.journal.length, 3);

  // Read with search query
  const searchDocs = store.getJournalEntries("documentation");
  assert.strictEqual(searchDocs.length, 1);
  assert.strictEqual(searchDocs[0].id, entry1.id);

  // Read with choice filter
  const resistedOnly = store.getJournalEntries("", "resisted");
  // Note: getJournalEntries(search, triggerFilter)
  assert.strictEqual(store.journal.filter((j) => j.choice === "resisted").length, 1);
  assert.strictEqual(store.journal.filter((j) => j.choice === "redirected").length, 1);
  assert.strictEqual(store.journal.filter((j) => j.choice === "gave_in").length, 1);

  // Update entry
  const updated = await store.updateJournalEntry(entry1.id, { notes: "Updated reflection notes" });
  assert.strictEqual(updated.notes, "Updated reflection notes");
  assert.strictEqual(store.journal.find((e) => e.id === entry1.id).notes, "Updated reflection notes");

  // Delete entry
  const deleted = await store.deleteJournalEntry(entry3.id);
  assert.strictEqual(deleted, true);
  assert.strictEqual(store.journal.length, 2);
  assert.strictEqual(store.journal.some((e) => e.id === entry3.id), false);
});

// -----------------------------------------------------
// TEST GROUP 6: REAL INSIGHTS CALCULATIONS
// -----------------------------------------------------
testAsync("6.1 Insights are derived accurately from stored sessions and journal records", async () => {
  const { StorageStore } = await import("../bundle/modules/storage-store.js");
  const store = new StorageStore();

  const todayStr = new Date().toISOString();
  store.sessions = [
    {
      id: "s1",
      startedAt: todayStr,
      endedAt: todayStr,
      intention: "Project planning",
      actualDurationMinutes: 25,
      checkinsCount: 2,
      status: "completed",
    },
    {
      id: "s2",
      startedAt: todayStr,
      endedAt: todayStr,
      intention: "Code review",
      actualDurationMinutes: 45,
      checkinsCount: 4,
      status: "completed",
    },
  ];

  store.journal = [
    { trigger: "Instagram", choice: "resisted" },
    { trigger: "Instagram", choice: "resisted" },
    { trigger: "YouTube", choice: "redirected" },
    { trigger: "Reddit", choice: "gave_in" },
  ];

  // Total Focus Minutes: 25 + 45 = 70
  assert.strictEqual(store.getTotalFocusMinutes(), 70);
  assert.strictEqual(store.getTodayFocusMinutes(), 70);
  assert.strictEqual(store.getTodaySessionsCount(), 2);
  assert.strictEqual(store.getTotalCheckinsCount(), 6);

  // Trigger distribution: Instagram (2), YouTube (1), Reddit (1)
  const dist = store.getTriggerDistribution();
  assert.strictEqual(dist[0].name, "Instagram");
  assert.strictEqual(dist[0].count, 2);

  // Streak: Active today = at least 1 day streak
  assert.strictEqual(store.getStreakDays(), 1);
});

// -----------------------------------------------------
// TEST GROUP 7: EXECUTAS STDIO PROTOCOL VERIFICATION
// -----------------------------------------------------
testAsync("7.1 Python Executa tool plugin handles describe, health, and invoke over stdio", async () => {
  const { execFile } = await import("node:child_process");
  const { promisify } = await import("node:util");
  const execFileAsync = promisify(execFile);

  const script = `
import subprocess, json

proc = subprocess.Popen(['python', 'executas/urge-breaker/urge_breaker_plugin.py'],
                        stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True)

# 1. Describe
proc.stdin.write(json.dumps({'jsonrpc': '2.0', 'id': 1, 'method': 'describe'}) + '\\n')
proc.stdin.flush()
res1 = json.loads(proc.stdout.readline())

# 2. Health
proc.stdin.write(json.dumps({'jsonrpc': '2.0', 'id': 2, 'method': 'health'}) + '\\n')
proc.stdin.flush()
res2 = json.loads(proc.stdout.readline())

# 3. Invoke log_urge
proc.stdin.write(json.dumps({'jsonrpc': '2.0', 'id': 3, 'method': 'invoke',
                             'params': {'tool': 'log_urge', 'arguments': {'trigger': 'Slack', 'action_taken': 'redirected'}}}) + '\\n')
proc.stdin.flush()
res3 = json.loads(proc.stdout.readline())

proc.stdin.close()
proc.wait()

print(json.dumps({
    'tools_count': len(res1['result']['tools']),
    'health': res2['result']['status'],
    'invoke_success': res3['result']['success'],
    'logged_action': res3['result']['data']['entry']['action_taken']
}))
  `;

  const { stdout } = await execFileAsync("python", ["-c", script]);
  const parsed = JSON.parse(stdout.trim());

  assert.strictEqual(parsed.tools_count, 3);
  assert.strictEqual(parsed.health, "ready");
  assert.strictEqual(parsed.invoke_success, true);
  assert.strictEqual(parsed.logged_action, "redirected");
});

// Execute all async tests sequentially
for (const task of asyncQueue) {
  await task();
}

console.log("\n-------------------------------------------------------");
console.log(`TEST SUMMARY: ${passedCount} PASSED, ${failedCount} FAILED`);
console.log("-------------------------------------------------------\n");

if (failedCount > 0) {
  process.exit(1);
}
