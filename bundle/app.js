/**
 * Urge Breaker — Anna AI OS Main Application Entry
 * 
 * Coordinates views, monotonic timer, progressive check-in reflections,
 * guided breathing, APS persistence, and host LLM interactions.
 */

import { hostBridge } from "./modules/host-bridge.js";
import { TimerEngine } from "./modules/timer-engine.js";
import { CheckinManager } from "./modules/checkin-manager.js";
import { BreathingExercise } from "./modules/breathing-exercise.js";
import { storageStore } from "./modules/storage-store.js";

import { HomeView } from "./modules/views/home-view.js";
import { FocusView } from "./modules/views/focus-view.js";
import { CoachView } from "./modules/views/coach-view.js";
import { JournalView } from "./modules/views/journal-view.js";
import { InsightsView } from "./modules/views/insights-view.js";
import { SettingsView } from "./modules/views/settings-view.js";

class UrgeBreakerApp {
  constructor() {
    this.currentView = "home";
    this.views = {};
    this.timerEngine = null;
    this.breathingExercise = null;
  }

  async init() {
    console.info("[Urge Breaker] Initializing application...");

    // 1. Initialize Host Bridge & APS Storage
    await storageStore.loadAll();
    const settings = storageStore.getSettings();

    // 2. Initialize Monotonic Timer Engine
    this.timerEngine = new TimerEngine({
      onTick: (snap) => this.handleTimerTick(snap),
      onStateChange: (snap) => this.handleTimerStateChange(snap),
      onCheckinNeeded: (checkinData) => this.handleCheckinNeeded(checkinData),
      onCompleted: (snap, reason) => this.handleSessionCompleted(snap, reason),
    });

    this.timerEngine.timeMultiplier = settings.timeMultiplier || 1;
    this.timerEngine.countBackgroundTime = settings.countBackgroundTime !== false;

    // Restore any active session that was saved across window closures or reloads
    const savedSession = storageStore.getActiveSession();
    if (savedSession) {
      const restored = this.timerEngine.restoreFromSnapshot(savedSession);
      if (restored) {
        console.info("[Urge Breaker] Active session restored successfully from APS.");
        this.showToast("Resumed your active focus session", "info");
      }
    }

    // 3. Initialize Breathing Exercise Guide
    const breathingContainer = document.getElementById("global-breathing-container");
    this.breathingExercise = new BreathingExercise(breathingContainer, ({ completedCycles }) => {
      this.showToast(`Completed ${completedCycles} mindful breathing cycles. Your nervous system thanks you.`, "success");
    });

    // 4. Initialize Views
    this.views.home = new HomeView({
      onNavigate: (view) => this.navigateTo(view),
      onStartSession: ({ intention, targetMinutes }) => {
        this.timerEngine.startSession({
          intention,
          targetMinutes,
          countBackgroundTime: this.timerEngine.countBackgroundTime,
          timeMultiplier: this.timerEngine.timeMultiplier,
        });
        this.navigateTo("focus");
      },
      onOpenBreathing: () => this.openBreathing(),
    });

    this.views.focus = new FocusView({
      timerEngine: this.timerEngine,
      onStart: ({ intention, targetMinutes }) => {
        this.timerEngine.startSession({
          intention,
          targetMinutes,
          countBackgroundTime: this.timerEngine.countBackgroundTime,
          timeMultiplier: this.timerEngine.timeMultiplier,
        });
        this.views.focus.updateView();
      },
      onPause: () => {
        this.timerEngine.pauseSession();
        this.views.focus.updateView();
      },
      onResume: () => {
        this.timerEngine.resumeSession();
        this.views.focus.updateView();
      },
      onEnd: () => {
        this.timerEngine.endSession({ reason: "user_ended" });
        this.views.focus.updateView();
      },
      onOpenBreathing: () => this.openBreathing(),
    });

    this.views.coach = new CoachView({
      onSaveToJournal: ({ trigger, notes }) => {
        this.views.journal.openWithPrefill({ trigger, notes });
        this.navigateTo("journal");
      },
    });

    this.views.journal = new JournalView({
      onNewSessionWithIntention: (intention) => {
        this.timerEngine.startSession({ intention });
        this.navigateTo("focus");
      },
    });

    this.views.insights = new InsightsView({
      onNavigate: (view) => this.navigateTo(view),
    });

    this.views.settings = new SettingsView({
      onSettingsChanged: (updated) => {
        this.timerEngine.countBackgroundTime = updated.countBackgroundTime !== false;
        this.timerEngine.timeMultiplier = updated.timeMultiplier || 1;
        this.updateNavIndicator();
      },
      onClockMultiplierChanged: (mult) => {
        this.timerEngine.timeMultiplier = mult;
        this.showToast(`Clock speed set to ${mult}x for testing`, "info");
        this.updateNavIndicator();
      },
    });

    // 5. Setup Navigation
    this.setupNavigation();

    // 6. Beforeunload safety persistence
    window.addEventListener("beforeunload", () => {
      const snap = this.timerEngine.getSnapshot();
      if (snap.state === "running" || snap.state === "paused") {
        storageStore.saveActiveSession(snap);
      }
    });

    // 7. Render initial view
    this.navigateTo(this.timerEngine.state === "running" || this.timerEngine.state === "paused" ? "focus" : "home");
  }

  setupNavigation() {
    const navItems = document.querySelectorAll(".nav-item");
    navItems.forEach((item) => {
      item.addEventListener("click", () => {
        const view = item.dataset.view;
        if (view) this.navigateTo(view);
      });
    });
  }

  navigateTo(viewName) {
    if (!this.views[viewName]) return;
    this.currentView = viewName;

    // Update nav active states
    document.querySelectorAll(".nav-item").forEach((item) => {
      item.classList.toggle("active", item.dataset.view === viewName);
    });

    // Render container
    const mainContainer = document.getElementById("main-content-view");
    if (mainContainer) {
      mainContainer.innerHTML = "";
      this.views[viewName].render(mainContainer);
    }

    this.updateNavIndicator();
  }

  handleTimerTick(snap) {
    if (this.currentView === "focus" && this.views.focus) {
      this.views.focus.updateTickDigits(snap);
    }
    this.updateHeaderActiveBadge(snap);
  }

  async handleTimerStateChange(snap) {
    await storageStore.saveActiveSession(snap);
    if (this.currentView === "focus" && this.views.focus) {
      this.views.focus.updateView();
    }
    this.updateHeaderActiveBadge(snap);
  }

  handleCheckinNeeded({ thresholdMinutes, elapsedMinutes, intention }) {
    console.info(`[Urge Breaker] Progressive check-in threshold reached: ${thresholdMinutes}m`);
    const promptData = CheckinManager.getPrompt(thresholdMinutes);
    const modalContainer = document.getElementById("global-checkin-container");
    if (!modalContainer) return;

    modalContainer.innerHTML = CheckinManager.renderModalHtml(promptData, intention);
    modalContainer.classList.remove("hidden");

    // Bind choices
    const continueBtn = modalContainer.querySelector("#checkin-btn-continue");
    if (continueBtn) {
      continueBtn.addEventListener("click", () => {
        this.timerEngine.acknowledgeCheckin(thresholdMinutes, "continue");
        modalContainer.classList.add("hidden");
        modalContainer.innerHTML = "";
        this.showToast("Intention confirmed. Focus session continuing.", "success");
      });
    }

    const pauseBtn = modalContainer.querySelector("#checkin-btn-pause");
    if (pauseBtn) {
      pauseBtn.addEventListener("click", () => {
        this.timerEngine.acknowledgeCheckin(thresholdMinutes, "pause");
        this.timerEngine.pauseSession();
        modalContainer.classList.add("hidden");
        modalContainer.innerHTML = "";
        this.openBreathing();
      });
    }

    const endBtn = modalContainer.querySelector("#checkin-btn-end");
    if (endBtn) {
      endBtn.addEventListener("click", () => {
        this.timerEngine.acknowledgeCheckin(thresholdMinutes, "end");
        modalContainer.classList.add("hidden");
        modalContainer.innerHTML = "";
        this.timerEngine.endSession({ reason: "checkin_wrap_up" });
        this.navigateTo("home");
      });
    }
  }

  async handleSessionCompleted(snap, reason) {
    const record = await storageStore.recordCompletedSession(snap);
    console.info("[Urge Breaker] Session completed and persisted to APS:", record);
    this.showToast(`Completed ${record.actualDurationMinutes}m focus session: "${record.intention}"`, "success");
    if (this.currentView === "focus") {
      this.views.focus.updateView();
    }
  }

  openBreathing() {
    const settings = storageStore.getSettings();
    this.breathingExercise.start({
      pattern: settings.breathingPattern || "box",
      totalCycles: 4,
    });
  }

  updateHeaderActiveBadge(snap) {
    const headerPill = document.getElementById("header-session-pill");
    if (!headerPill) return;

    if (snap.state === "running" || snap.state === "paused") {
      headerPill.classList.remove("hidden");
      headerPill.innerHTML = `
        <span class="pill-dot ${snap.state === "paused" ? "paused" : "running"}"></span>
        <span class="pill-timer">${snap.elapsedFormatted}</span>
        <span class="pill-intention">"${snap.intention}"</span>
      `;
      headerPill.onclick = () => this.navigateTo("focus");
    } else {
      headerPill.classList.add("hidden");
    }
  }

  updateNavIndicator() {
    const clockBadge = document.getElementById("nav-clock-speed-badge");
    if (clockBadge) {
      if (this.timerEngine.timeMultiplier > 1) {
        clockBadge.textContent = `${this.timerEngine.timeMultiplier}x`;
        clockBadge.classList.remove("hidden");
      } else {
        clockBadge.classList.add("hidden");
      }
    }
  }

  showToast(message, type = "info") {
    const container = document.getElementById("global-toast-container");
    if (!container) return;

    const toast = document.createElement("div");
    toast.className = `toast toast-${type}`;
    toast.innerHTML = `
      <span class="toast-icon">${type === "success" ? "✓" : type === "danger" ? "⚠️" : "ℹ"}</span>
      <span class="toast-msg">${message}</span>
    `;

    container.appendChild(toast);
    setTimeout(() => {
      toast.classList.add("fade-out");
      setTimeout(() => toast.remove(), 300);
    }, 3500);
  }
}

// Auto-boot on load
window.addEventListener("DOMContentLoaded", () => {
  const app = new UrgeBreakerApp();
  app.init().catch((err) => {
    console.error("[Urge Breaker] Failed to boot app:", err);
  });
});
