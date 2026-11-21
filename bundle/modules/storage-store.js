/**
 * StorageStore — Data persistence and analytics manager using Anna Persistent Storage (APS).
 * 
 * Persists:
 * - settings: daily focus goal, checkin preferences, background timer behavior, time multiplier.
 * - active_session: current session state for reload and restart resilience.
 * - sessions: history of completed focus sessions.
 * - journal: personal urge reflection journal entries.
 * - plans: active and archived AI intervention action plans.
 */

import { hostBridge } from "./host-bridge.js";

const DEFAULT_SETTINGS = {
  dailyGoalMinutes: 90,
  checkinIntervalMinutes: 10,
  countBackgroundTime: true, // Closed window time counts up to target duration
  timeMultiplier: 1, // Accelerated test clock (1x normal, 10x, 60x for testing)
  breathingPattern: "box", // 'box' or 'relax'
  soundEnabled: false,
};

export class StorageStore {
  constructor() {
    this.settings = { ...DEFAULT_SETTINGS };
    this.sessions = [];
    this.journal = [];
    this.plans = [];
    this.activeSessionSnapshot = null;
    this.isLoaded = false;
  }

  /**
   * Load all core collections from APS storage
   */
  async loadAll() {
    await hostBridge.init();

    try {
      const [storedSettings, storedActive, storedSessions, storedJournal, storedPlans] = await Promise.all([
        hostBridge.storageGet("settings"),
        hostBridge.storageGet("active_session"),
        hostBridge.storageGet("sessions"),
        hostBridge.storageGet("journal"),
        hostBridge.storageGet("plans"),
      ]);

      if (storedSettings && typeof storedSettings === "object") {
        this.settings = { ...DEFAULT_SETTINGS, ...storedSettings };
      }
      this.activeSessionSnapshot = storedActive || null;
      this.sessions = Array.isArray(storedSessions) ? storedSessions : [];
      this.journal = Array.isArray(storedJournal) ? storedJournal : [];
      this.plans = Array.isArray(storedPlans) ? storedPlans : [];

      this.isLoaded = true;
      return true;
    } catch (err) {
      console.error("[StorageStore] Failed to load collections from APS:", err);
      this.isLoaded = true;
      return false;
    }
  }

  // ==========================================
  // Settings Management
  // ==========================================

  async updateSettings(partial) {
    this.settings = { ...this.settings, ...partial };
    await hostBridge.storageSet("settings", this.settings);
    return this.settings;
  }

  getSettings() {
    return { ...this.settings };
  }

  // ==========================================
  // Active Session Persistence
  // ==========================================

  async saveActiveSession(snapshot) {
    if (!snapshot || snapshot.state === "idle" || snapshot.state === "completed") {
      this.activeSessionSnapshot = null;
      await hostBridge.storageDelete("active_session");
      return;
    }
    this.activeSessionSnapshot = snapshot;
    await hostBridge.storageSet("active_session", snapshot);
  }

  getActiveSession() {
    return this.activeSessionSnapshot;
  }

  // ==========================================
  // Completed Sessions History
  // ==========================================

  async recordCompletedSession(sessionData) {
    const entry = {
      id: sessionData.id || `sess_${Date.now()}`,
      startedAt: sessionData.startedAtWall ? new Date(sessionData.startedAtWall).toISOString() : new Date().toISOString(),
      endedAt: new Date().toISOString(),
      intention: sessionData.intention || "Deep Focus",
      targetMinutes: sessionData.targetMinutes || 25,
      actualDurationMinutes: Math.max(1, Math.round((sessionData.accumulatedElapsedMs || 0) / 60000)),
      accumulatedElapsedMs: sessionData.accumulatedElapsedMs || 0,
      accumulatedPausedMs: sessionData.accumulatedPausedMs || 0,
      checkinsCount: (sessionData.acknowledgedThresholds || []).length,
      checkinEvents: sessionData.checkinEvents || [],
      status: "completed",
    };

    this.sessions.unshift(entry);
    // Keep last 300 sessions
    if (this.sessions.length > 300) this.sessions.length = 300;

    await hostBridge.storageSet("sessions", this.sessions);
    await this.saveActiveSession(null); // Clear active session
    return entry;
  }

  getSessions() {
    return [...this.sessions];
  }

  // ==========================================
  // Reflection Journal (CRUD)
  // ==========================================

  async addJournalEntry({ trigger, activity, intention, choice, interventionApplied = "", notes = "", difficulty = 3 }) {
    const entry = {
      id: `journal_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
      timestamp: new Date().toISOString(),
      trigger: trigger.trim(),
      activity: activity.trim(),
      intention: intention.trim(),
      choice, // 'resisted' | 'redirected' | 'gave_in'
      interventionApplied: interventionApplied.trim(),
      notes: notes.trim(),
      difficulty: Number(difficulty) || 3, // 1 to 5 scale
    };

    this.journal.unshift(entry);
    await hostBridge.storageSet("journal", this.journal);
    return entry;
  }

  async updateJournalEntry(id, updates) {
    const idx = this.journal.findIndex((e) => e.id === id);
    if (idx === -1) return null;

    this.journal[idx] = { ...this.journal[idx], ...updates, updatedAt: new Date().toISOString() };
    await hostBridge.storageSet("journal", this.journal);
    return this.journal[idx];
  }

  async deleteJournalEntry(id) {
    const initialLen = this.journal.length;
    this.journal = this.journal.filter((e) => e.id !== id);
    if (this.journal.length !== initialLen) {
      await hostBridge.storageSet("journal", this.journal);
      return true;
    }
    return false;
  }

  getJournalEntries(filterQuery = "", triggerFilter = "") {
    let entries = [...this.journal];
    if (triggerFilter) {
      entries = entries.filter((e) => e.trigger.toLowerCase() === triggerFilter.toLowerCase());
    }
    if (filterQuery) {
      const q = filterQuery.toLowerCase();
      entries = entries.filter(
        (e) =>
          e.trigger.toLowerCase().includes(q) ||
          e.activity.toLowerCase().includes(q) ||
          e.intention.toLowerCase().includes(q) ||
          e.notes.toLowerCase().includes(q)
      );
    }
    return entries;
  }

  // ==========================================
  // Intervention Action Plans
  // ==========================================

  async savePlan(plan) {
    const idx = this.plans.findIndex((p) => p.id === plan.id);
    if (idx !== -1) {
      this.plans[idx] = plan;
    } else {
      this.plans.unshift(plan);
    }
    await hostBridge.storageSet("plans", this.plans);
    return plan;
  }

  async togglePlanStep(planId, stepId) {
    const plan = this.plans.find((p) => p.id === planId);
    if (!plan) return null;

    const step = plan.steps.find((s) => s.id === stepId);
    if (step) {
      step.completed = !step.completed;
      plan.isCompleted = plan.steps.every((s) => s.completed);
      await hostBridge.storageSet("plans", this.plans);
    }
    return plan;
  }

  getPlans() {
    return [...this.plans];
  }

  // ==========================================
  // Analytics & Insights Calculations
  // ==========================================

  getTodayFocusMinutes() {
    const todayStr = new Date().toISOString().slice(0, 10);
    return this.sessions
      .filter((s) => s.startedAt && s.startedAt.slice(0, 10) === todayStr)
      .reduce((sum, s) => sum + (s.actualDurationMinutes || 0), 0);
  }

  getTodaySessionsCount() {
    const todayStr = new Date().toISOString().slice(0, 10);
    return this.sessions.filter((s) => s.startedAt && s.startedAt.slice(0, 10) === todayStr).length;
  }

  getTotalFocusMinutes() {
    return this.sessions.reduce((sum, s) => sum + (s.actualDurationMinutes || 0), 0);
  }

  getTotalCheckinsCount() {
    return this.sessions.reduce((sum, s) => sum + (s.checkinsCount || 0), 0);
  }

  getStreakDays() {
    if (this.sessions.length === 0) return 0;

    const dates = [
      ...new Set(
        this.sessions
          .map((s) => s.startedAt && s.startedAt.slice(0, 10))
          .filter(Boolean)
      ),
    ].sort().reverse();

    if (dates.length === 0) return 0;

    const todayStr = new Date().toISOString().slice(0, 10);
    const yesterdayStr = new Date(Date.now() - 86400000).toISOString().slice(0, 10);

    // Active streak requires activity today or yesterday
    if (dates[0] !== todayStr && dates[0] !== yesterdayStr) {
      return 0;
    }

    let streak = 1;
    for (let i = 0; i < dates.length - 1; i++) {
      const current = new Date(dates[i]);
      const prev = new Date(dates[i + 1]);
      const diffDays = Math.round((current - prev) / (1000 * 60 * 60 * 24));
      if (diffDays === 1) {
        streak++;
      } else {
        break;
      }
    }
    return streak;
  }

  getTriggerDistribution() {
    const counts = {};
    for (const j of this.journal) {
      const trig = j.trigger || "Other";
      counts[trig] = (counts[trig] || 0) + 1;
    }
    return Object.entries(counts)
      .map(([name, count]) => ({ name, count }))
      .sort((a, b) => b.count - a.count);
  }

  // ==========================================
  // Data Export & Reset
  // ==========================================

  exportAllDataJson() {
    return JSON.stringify(
      {
        exportedAt: new Date().toISOString(),
        version: "1.0",
        settings: this.settings,
        sessions: this.sessions,
        journal: this.journal,
        plans: this.plans,
      },
      null,
      2
    );
  }

  async clearAllData() {
    this.settings = { ...DEFAULT_SETTINGS };
    this.sessions = [];
    this.journal = [];
    this.plans = [];
    this.activeSessionSnapshot = null;

    await Promise.all([
      hostBridge.storageDelete("settings"),
      hostBridge.storageDelete("active_session"),
      hostBridge.storageDelete("sessions"),
      hostBridge.storageDelete("journal"),
      hostBridge.storageDelete("plans"),
    ]);

    return true;
  }
}

export const storageStore = new StorageStore();
