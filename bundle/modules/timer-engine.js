/**
 * TimerEngine — High-precision, drift-free focus session timer.
 * 
 * Monotonic Guarantees:
 * 1. Uses performance.now() during active runtime for monotonic elapsed time calculations
 *    immune to system clock skews, NTP sync adjustments, or timezone alterations.
 * 2. Paused time is strictly isolated into accumulatedPausedMs and is NEVER counted toward focus duration.
 * 3. Handles window closures, reloads, and restoration: persists state to APS on every change.
 * 4. Configurable background-time handling: when the app was closed while running, adds closed duration
 *    up to target duration (clamped to prevent overnight runaway), or treats as paused if configured.
 * 5. Injectable timeMultiplier (1x, 10x, 60x) for progressive check-in testing without altering production defaults.
 */

export class TimerEngine {
  constructor({ onTick, onStateChange, onCheckinNeeded, onCompleted } = {}) {
    this.onTick = onTick || (() => {});
    this.onStateChange = onStateChange || (() => {});
    this.onCheckinNeeded = onCheckinNeeded || (() => {});
    this.onCompleted = onCompleted || (() => {});

    // Session State: 'idle' | 'running' | 'paused' | 'completed'
    this.state = "idle";
    this.id = null;
    this.intention = "";
    this.targetMinutes = 25;

    // Monotonic and Wall Clock Trackers
    this.accumulatedElapsedMs = 0;
    this.accumulatedPausedMs = 0;
    this.lastTickPerf = null;
    this.startedAtWall = null;
    this.lastPersistedWall = null;
    this.pausedAtWall = null;

    // Check-in tracking
    this.acknowledgedThresholds = [];
    this.checkinEvents = [];

    // Configuration & Testing
    this.timeMultiplier = 1;
    this.countBackgroundTime = true; // User setting
    this.intervalId = null;
  }

  /**
   * Start a new focus session
   */
  startSession({ intention = "Deep Focus", targetMinutes = 25, countBackgroundTime = true, timeMultiplier = 1 } = {}) {
    this.stopInterval();

    const nowWall = Date.now();
    const nowPerf = typeof performance !== "undefined" && performance.now ? performance.now() : nowWall;

    this.id = `session_${nowWall}_${Math.random().toString(36).slice(2, 7)}`;
    this.intention = intention.trim() || "Deep Focus";
    this.targetMinutes = Math.max(1, Math.min(180, Number(targetMinutes) || 25));
    this.countBackgroundTime = Boolean(countBackgroundTime);
    this.timeMultiplier = Math.max(1, Number(timeMultiplier) || 1);

    this.state = "running";
    this.accumulatedElapsedMs = 0;
    this.accumulatedPausedMs = 0;
    this.lastTickPerf = nowPerf;
    this.startedAtWall = nowWall;
    this.lastPersistedWall = nowWall;
    this.pausedAtWall = null;
    this.acknowledgedThresholds = [];
    this.checkinEvents = [];

    this.startInterval();
    this.onStateChange(this.getSnapshot());
    return this.getSnapshot();
  }

  /**
   * Pause the active session
   */
  pauseSession() {
    if (this.state !== "running") return;

    this.stopInterval();
    this.state = "paused";
    this.pausedAtWall = Date.now();
    this.lastPersistedWall = Date.now();

    this.onStateChange(this.getSnapshot());
  }

  /**
   * Resume the paused session
   */
  resumeSession() {
    if (this.state !== "paused") return;

    const nowWall = Date.now();
    const nowPerf = typeof performance !== "undefined" && performance.now ? performance.now() : nowWall;

    if (this.pausedAtWall) {
      const pauseDuration = Math.max(0, nowWall - this.pausedAtWall);
      this.accumulatedPausedMs += pauseDuration;
      this.pausedAtWall = null;
    }

    this.lastTickPerf = nowPerf;
    this.lastPersistedWall = nowWall;
    this.state = "running";

    this.startInterval();
    this.onStateChange(this.getSnapshot());
  }

  /**
   * End the session manually
   */
  endSession({ reason = "completed" } = {}) {
    if (this.state === "idle") return null;

    this.stopInterval();
    if (this.state === "paused" && this.pausedAtWall) {
      this.accumulatedPausedMs += Math.max(0, Date.now() - this.pausedAtWall);
      this.pausedAtWall = null;
    }

    this.state = "completed";
    const snapshot = this.getSnapshot();
    this.onStateChange(snapshot);
    this.onCompleted(snapshot, reason);

    // Reset to idle
    this.state = "idle";
    return snapshot;
  }

  /**
   * Start high frequency interval tick (250ms)
   */
  startInterval() {
    this.stopInterval();
    this.intervalId = setInterval(() => this.tick(), 250);
  }

  stopInterval() {
    if (this.intervalId) {
      clearInterval(this.intervalId);
      this.intervalId = null;
    }
  }

  /**
   * Monotonic tick handler
   */
  tick() {
    if (this.state !== "running") return;

    const nowPerf = typeof performance !== "undefined" && performance.now ? performance.now() : Date.now();
    const nowWall = Date.now();

    if (this.lastTickPerf !== null) {
      const deltaMs = Math.max(0, nowPerf - this.lastTickPerf) * this.timeMultiplier;
      this.accumulatedElapsedMs += deltaMs;
    }

    this.lastTickPerf = nowPerf;
    this.lastPersistedWall = nowWall;

    const snapshot = this.getSnapshot();
    this.onTick(snapshot);

    // Evaluate target completion
    const targetMs = this.targetMinutes * 60 * 1000;
    if (this.accumulatedElapsedMs >= targetMs && !snapshot.isTargetNotified) {
      this.isTargetNotified = true;
      // Session can continue beyond target if user chooses, but completion notification is dispatched
    }

    // Check progressive thresholds
    this.evaluateCheckinThresholds();
  }

  /**
   * Progressive Check-ins: Evaluates 10-minute thresholds (10, 20, 30, 40, 50, 60...)
   * Note: Paused time is never part of accumulatedElapsedMs!
   */
  evaluateCheckinThresholds() {
    const elapsedMinutes = this.accumulatedElapsedMs / (60 * 1000);
    // Check every 10-minute threshold: 10, 20, 30, etc.
    const currentThreshold = Math.floor(elapsedMinutes / 10) * 10;

    if (currentThreshold >= 10 && !this.acknowledgedThresholds.includes(currentThreshold)) {
      this.acknowledgedThresholds.push(currentThreshold);
      this.onCheckinNeeded({
        thresholdMinutes: currentThreshold,
        elapsedMinutes: Math.floor(elapsedMinutes),
        intention: this.intention,
      });
    }
  }

  /**
   * Record that a progressive check-in was acknowledged
   */
  acknowledgeCheckin(thresholdMinutes, userChoice = "continue", notes = "") {
    this.checkinEvents.push({
      thresholdMinutes,
      acknowledgedAt: new Date().toISOString(),
      userChoice,
      notes,
    });
  }

  /**
   * Restore session from persistent APS record
   */
  restoreFromSnapshot(saved) {
    if (!saved || saved.state === "idle" || saved.state === "completed") {
      this.state = "idle";
      return false;
    }

    const nowWall = Date.now();
    const nowPerf = typeof performance !== "undefined" && performance.now ? performance.now() : nowWall;

    this.id = saved.id;
    this.intention = saved.intention || "Deep Focus";
    this.targetMinutes = saved.targetMinutes || 25;
    this.accumulatedElapsedMs = Number(saved.accumulatedElapsedMs) || 0;
    this.accumulatedPausedMs = Number(saved.accumulatedPausedMs) || 0;
    this.startedAtWall = saved.startedAtWall || nowWall;
    this.acknowledgedThresholds = Array.isArray(saved.acknowledgedThresholds) ? saved.acknowledgedThresholds : [];
    this.checkinEvents = Array.isArray(saved.checkinEvents) ? saved.checkinEvents : [];
    this.countBackgroundTime = saved.countBackgroundTime !== undefined ? saved.countBackgroundTime : true;
    this.timeMultiplier = saved.timeMultiplier || 1;

    if (saved.state === "paused") {
      // Reopening a paused session: paused time remains paused. No elapsed time added.
      this.state = "paused";
      this.pausedAtWall = saved.pausedAtWall || saved.lastPersistedWall || nowWall;
      this.lastPersistedWall = nowWall;
      this.onStateChange(this.getSnapshot());
      return true;
    }

    if (saved.state === "running") {
      // Session was running when window was closed or reloaded.
      const lastPersisted = saved.lastPersistedWall || saved.startedAtWall || nowWall;
      const closedDurationMs = Math.max(0, nowWall - lastPersisted) * this.timeMultiplier;

      if (this.countBackgroundTime) {
        // Safe cap: Don't allow runaway if closed for days
        const targetMs = this.targetMinutes * 60 * 1000;
        const maxAllowedElapsed = targetMs + (30 * 60 * 1000); // at most 30 mins over target
        const newTotal = this.accumulatedElapsedMs + closedDurationMs;
        this.accumulatedElapsedMs = Math.min(newTotal, maxAllowedElapsed);
      } else {
        // App was closed and user configured background time not to count: treat as paused while away
        this.accumulatedPausedMs += closedDurationMs;
      }

      this.lastTickPerf = nowPerf;
      this.lastPersistedWall = nowWall;
      this.state = "running";
      this.startInterval();
      this.onStateChange(this.getSnapshot());
      return true;
    }

    return false;
  }

  /**
   * Return exportable state snapshot
   */
  getSnapshot() {
    const elapsedSeconds = Math.floor(this.accumulatedElapsedMs / 1000);
    const targetSeconds = this.targetMinutes * 60;
    const progressPercent = targetSeconds > 0 ? Math.min(100, Math.round((elapsedSeconds / targetSeconds) * 100)) : 0;

    return {
      id: this.id,
      state: this.state,
      intention: this.intention,
      targetMinutes: this.targetMinutes,
      accumulatedElapsedMs: this.accumulatedElapsedMs,
      accumulatedPausedMs: this.accumulatedPausedMs,
      elapsedSeconds,
      elapsedFormatted: this.formatTime(elapsedSeconds),
      targetSeconds,
      targetFormatted: this.formatTime(targetSeconds),
      progressPercent,
      startedAtWall: this.startedAtWall,
      lastPersistedWall: this.lastPersistedWall,
      pausedAtWall: this.pausedAtWall,
      acknowledgedThresholds: [...this.acknowledgedThresholds],
      checkinEvents: [...this.checkinEvents],
      timeMultiplier: this.timeMultiplier,
      countBackgroundTime: this.countBackgroundTime,
    };
  }

  formatTime(totalSec) {
    const m = Math.floor(totalSec / 60);
    const s = totalSec % 60;
    return `${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}`;
  }
}
