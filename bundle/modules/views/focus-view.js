/**
 * FocusView — Dedicated focus session screen with monotonic timer display,
 * progress ring, pause/resume, breathing guide, and progressive check-in integration.
 */

export class FocusView {
  constructor({ timerEngine, onStart, onPause, onResume, onEnd, onOpenBreathing }) {
    this.timerEngine = timerEngine;
    this.onStart = onStart;
    this.onPause = onPause;
    this.onResume = onResume;
    this.onEnd = onEnd;
    this.onOpenBreathing = onOpenBreathing;
    this.container = null;
  }

  render(container) {
    this.container = container;
    this.updateView();
  }

  updateView() {
    if (!this.container) return;
    const snap = this.timerEngine.getSnapshot();

    if (snap.state === "idle") {
      this.renderIdle(this.container);
    } else {
      this.renderActive(this.container, snap);
    }
  }

  renderIdle(container) {
    container.innerHTML = `
      <div class="view-content focus-idle-view">
        <div class="card focus-config-card">
          <div class="focus-config-header">
            <span class="badge-pill">Intentional Focus Space</span>
            <h1 class="focus-config-title">Create Space for What Matters.</h1>
            <p class="focus-config-subtitle">Urge Breaker keeps your attention anchored through drift-free monotonic timing and progressive mindfulness reflections.</p>
          </div>

          <div class="focus-form">
            <div class="form-group">
              <label for="focus-intention-input">What will you work on during this block?</label>
              <input type="text" id="focus-intention-input" class="input input-lg" placeholder="e.g. Architecture document, Deep coding session, Reading research papers" autofocus />
            </div>

            <div class="form-group">
              <label>Select Target Duration:</label>
              <div class="duration-grid" id="focus-duration-grid">
                <button type="button" class="btn-duration" data-min="15">
                  <span class="dur-val">15</span>
                  <span class="dur-lbl">min • Sprint</span>
                </button>
                <button type="button" class="btn-duration active" data-min="25">
                  <span class="dur-val">25</span>
                  <span class="dur-lbl">min • Classic</span>
                </button>
                <button type="button" class="btn-duration" data-min="45">
                  <span class="dur-val">45</span>
                  <span class="dur-lbl">min • Deep Block</span>
                </button>
                <button type="button" class="btn-duration" data-min="60">
                  <span class="dur-val">60</span>
                  <span class="dur-lbl">min • Flow State</span>
                </button>
              </div>
            </div>

            <div class="focus-actions-row">
              <button class="btn btn-primary btn-lg" id="btn-focus-start">
                <svg width="22" height="22" viewBox="0 0 24 24" fill="currentColor"><polygon points="5 3 19 12 5 21 5 3"/></svg>
                Enter Intentional Focus
              </button>
              <button class="btn btn-secondary btn-lg" id="btn-focus-breathe">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M12 6v6l4 2"/></svg>
                Mindful Breathing
              </button>
            </div>
          </div>
        </div>
      </div>
    `;

    let selectedMinutes = 25;
    const durButtons = container.querySelectorAll(".btn-duration");
    durButtons.forEach((b) => {
      b.addEventListener("click", () => {
        durButtons.forEach((btn) => btn.classList.remove("active"));
        b.classList.add("active");
        selectedMinutes = Number(b.dataset.min);
      });
    });

    const startBtn = container.querySelector("#btn-focus-start");
    if (startBtn) {
      startBtn.addEventListener("click", () => {
        const intentionInput = container.querySelector("#focus-intention-input");
        const intention = intentionInput ? intentionInput.value.trim() : "";
        this.onStart({ intention, targetMinutes: selectedMinutes });
      });
    }

    const breatheBtn = container.querySelector("#btn-focus-breathe");
    if (breatheBtn) {
      breatheBtn.addEventListener("click", () => this.onOpenBreathing());
    }
  }

  renderActive(container, snap) {
    const isPaused = snap.state === "paused";
    const statusText = isPaused ? "Paused" : "Actively Focusing";
    const statusClass = isPaused ? "status-paused" : "status-running";

    container.innerHTML = `
      <div class="view-content focus-active-view">
        <div class="focus-active-card">
          <div class="focus-session-header">
            <div class="session-state-pill ${statusClass}">
              <span class="pulse-indicator"></span>
              ${statusText}
            </div>
            ${snap.timeMultiplier > 1 ? `<span class="accelerated-badge">⏰ Fast Clock ${snap.timeMultiplier}x</span>` : ""}
          </div>

          <div class="focus-intention-display">
            <span class="intention-label">Current Intention</span>
            <h1 class="active-intention-title">"${snap.intention}"</h1>
          </div>

          <!-- Circular / Clean Timer Display -->
          <div class="timer-display-wrapper">
            <div class="timer-digits-container">
              <div class="timer-digits" id="timer-digits">${snap.elapsedFormatted}</div>
              <div class="timer-target-sub">Target: ${snap.targetFormatted} (${snap.targetMinutes}m)</div>
            </div>

            <div class="timer-progress-bar-container">
              <div class="timer-progress-fill" style="width: ${snap.progressPercent}%;"></div>
            </div>
          </div>

          <div class="checkin-summary-pill">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#a3e635" stroke-width="2.5"><path d="M5 12l5 5L20 7"/></svg>
            ${snap.acknowledgedThresholds.length} Progressive Check-in(s) Acknowledged
          </div>

          <!-- Active Controls -->
          <div class="focus-controls-row">
            ${
              isPaused
                ? `
                <button class="btn btn-primary btn-lg" id="btn-timer-resume">
                  <svg width="22" height="22" viewBox="0 0 24 24" fill="currentColor"><polygon points="5 3 19 12 5 21 5 3"/></svg>
                  Resume Focus
                </button>
              `
                : `
                <button class="btn btn-secondary btn-lg" id="btn-timer-pause">
                  <svg width="22" height="22" viewBox="0 0 24 24" fill="currentColor"><rect x="6" y="4" width="4" height="16"/><rect x="14" y="4" width="4" height="16"/></svg>
                  Pause Session
                </button>
              `
            }
            <button class="btn btn-ghost btn-lg" id="btn-timer-breathe" title="Ground with breathing">
              <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M12 6v6l4 2"/></svg>
              Breathe
            </button>
            <button class="btn btn-danger btn-lg" id="btn-timer-end">
              <svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor"><rect x="6" y="6" width="12" height="12" rx="2"/></svg>
              End Session
            </button>
          </div>
        </div>
      </div>
    `;

    // Event Bindings
    const pauseBtn = container.querySelector("#btn-timer-pause");
    if (pauseBtn) pauseBtn.addEventListener("click", () => this.onPause());

    const resumeBtn = container.querySelector("#btn-timer-resume");
    if (resumeBtn) resumeBtn.addEventListener("click", () => this.onResume());

    const endBtn = container.querySelector("#btn-timer-end");
    if (endBtn) endBtn.addEventListener("click", () => this.onEnd());

    const breatheBtn = container.querySelector("#btn-timer-breathe");
    if (breatheBtn) breatheBtn.addEventListener("click", () => this.onOpenBreathing());
  }

  updateTickDigits(snap) {
    if (!this.container) return;
    const digits = this.container.querySelector("#timer-digits");
    if (digits) digits.textContent = snap.elapsedFormatted;

    const fill = this.container.querySelector(".timer-progress-fill");
    if (fill) fill.style.width = `${snap.progressPercent}%`;
  }
}
