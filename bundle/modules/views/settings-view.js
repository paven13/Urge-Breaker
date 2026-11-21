/**
 * SettingsView — User preferences, background timing options, test clock, and data management.
 */

import { storageStore } from "../storage-store.js";

export class SettingsView {
  constructor({ onSettingsChanged, onClockMultiplierChanged }) {
    this.onSettingsChanged = onSettingsChanged;
    this.onClockMultiplierChanged = onClockMultiplierChanged;
    this.showClearConfirm = false;
  }

  render(container) {
    this.container = container;
    const settings = storageStore.getSettings();

    container.innerHTML = `
      <div class="view-content settings-view">
        <header class="view-header">
          <div>
            <span class="badge-pill">Configuration & Data</span>
            <h1 class="view-title">Settings & Preferences</h1>
            <p class="view-subtitle">Tailor your focus thresholds, timer behavior, mindful exercises, and test options.</p>
          </div>
        </header>

        <div class="settings-grid">
          <!-- Focus & Check-in Preferences -->
          <div class="card settings-card">
            <div class="card-header">
              <h2 class="card-title">Focus & Mindful Check-ins</h2>
            </div>
            <div class="card-body">
              <div class="form-group">
                <label for="setting-daily-goal">Daily Focus Goal (Minutes)</label>
                <input type="number" id="setting-daily-goal" class="input" min="15" max="480" step="15" value="${settings.dailyGoalMinutes || 90}" />
                <span class="form-hint">Used to calculate your daily goal completion progress.</span>
              </div>

              <div class="form-group">
                <label for="setting-checkin-interval">Progressive Check-in Threshold (Minutes)</label>
                <select id="setting-checkin-interval" class="select">
                  <option value="10" ${settings.checkinIntervalMinutes === 10 ? "selected" : ""}>Every 10 Minutes (Standard Urge Breaker)</option>
                  <option value="15" ${settings.checkinIntervalMinutes === 15 ? "selected" : ""}>Every 15 Minutes</option>
                  <option value="20" ${settings.checkinIntervalMinutes === 20 ? "selected" : ""}>Every 20 Minutes</option>
                </select>
                <span class="form-hint">Progressive self-reflection prompts appear at each interval during active focus.</span>
              </div>

              <div class="form-group checkbox-row">
                <input type="checkbox" id="setting-count-bg" class="checkbox" ${settings.countBackgroundTime ? "checked" : ""} />
                <label for="setting-count-bg">
                  <strong>Count time while window is closed (up to target)</strong>
                  <span class="form-hint">If enabled, a session left running while the app window is closed continues counting until target duration. If disabled, closing the window pauses the session.</span>
                </label>
              </div>

              <div class="form-group">
                <label>Default Breathing Pattern:</label>
                <div class="breathing-radio-group">
                  <label class="radio-label">
                    <input type="radio" name="breathing-pattern" value="box" ${settings.breathingPattern === "box" ? "checked" : ""} />
                    <span>Box Breathing (4-4-4-4) — Mental clarity & nervous system grounding</span>
                  </label>
                  <label class="radio-label">
                    <input type="radio" name="breathing-pattern" value="relax" ${settings.breathingPattern === "relax" ? "checked" : ""} />
                    <span>4-7-8 Breathing — Deep relaxation & high-craving calming</span>
                  </label>
                </div>
              </div>
            </div>
          </div>

          <!-- Developer & Testing Clock -->
          <div class="card settings-card">
            <div class="card-header">
              <h2 class="card-title">Accelerated Test Clock</h2>
              <span class="badge-pill">Testing Tool</span>
            </div>
            <div class="card-body">
              <p class="text-secondary">
                To test progressive check-in thresholds (10m, 20m, 30m) and timer state restoration without waiting 10 real minutes, select an accelerated speed:
              </p>
              <div class="clock-speed-selector" id="clock-speed-selector">
                <button type="button" class="btn-speed ${settings.timeMultiplier === 1 ? "active" : ""}" data-mult="1">
                  <span class="speed-title">1x Real Time</span>
                  <span class="speed-sub">Normal Production Mode</span>
                </button>
                <button type="button" class="btn-speed ${settings.timeMultiplier === 10 ? "active" : ""}" data-mult="10">
                  <span class="speed-title">10x Speed</span>
                  <span class="speed-sub">10m check-in triggers in 60s</span>
                </button>
                <button type="button" class="btn-speed ${settings.timeMultiplier === 60 ? "active" : ""}" data-mult="60">
                  <span class="speed-title">60x Speed</span>
                  <span class="speed-sub">10m check-in triggers in 10s</span>
                </button>
              </div>
              <p class="form-hint" style="margin-top: 12px;">The accelerated clock only scales test timers and does not alter production data integrity.</p>
            </div>
          </div>

          <!-- Data Management & Privacy -->
          <div class="card settings-card">
            <div class="card-header">
              <h2 class="card-title">Data Storage & Privacy</h2>
            </div>
            <div class="card-body">
              <p class="text-secondary">
                All records, sessions, and journal reflections are stored securely in your scoped Anna Persistent Storage (APS) bucket. No private journal content is transmitted to external servers without explicit action.
              </p>
              <div class="data-actions-row">
                <button class="btn btn-secondary" id="btn-export-data">
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                  Export Data (JSON)
                </button>
                <button class="btn btn-danger" id="btn-clear-all-data">
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                  Clear All Data
                </button>
              </div>
            </div>
          </div>
        </div>

        <!-- Clear Confirmation Modal -->
        ${
          this.showClearConfirm
            ? `
          <div class="modal-backdrop">
            <div class="modal-card modal-confirm">
              <div class="modal-header">
                <h2 class="modal-title">Reset All Urge Breaker Data?</h2>
              </div>
              <div class="modal-body">
                <p>This will erase all recorded focus sessions, reflection journals, intervention plans, and saved settings from Anna Persistent Storage. This cannot be undone.</p>
              </div>
              <div class="modal-footer">
                <button class="btn btn-ghost" id="btn-cancel-clear">Cancel</button>
                <button class="btn btn-danger" id="btn-confirm-clear">Erase Everything</button>
              </div>
            </div>
          </div>
        `
            : ""
        }
      </div>
    `;

    this.bindEvents(container);
  }

  bindEvents(container) {
    const goalInput = container.querySelector("#setting-daily-goal");
    if (goalInput) {
      goalInput.addEventListener("change", async () => {
        const val = Math.max(15, Number(goalInput.value) || 90);
        await storageStore.updateSettings({ dailyGoalMinutes: val });
        this.onSettingsChanged(storageStore.getSettings());
      });
    }

    const intervalSelect = container.querySelector("#setting-checkin-interval");
    if (intervalSelect) {
      intervalSelect.addEventListener("change", async () => {
        const val = Number(intervalSelect.value) || 10;
        await storageStore.updateSettings({ checkinIntervalMinutes: val });
        this.onSettingsChanged(storageStore.getSettings());
      });
    }

    const bgCheckbox = container.querySelector("#setting-count-bg");
    if (bgCheckbox) {
      bgCheckbox.addEventListener("change", async () => {
        await storageStore.updateSettings({ countBackgroundTime: bgCheckbox.checked });
        this.onSettingsChanged(storageStore.getSettings());
      });
    }

    const patternRadios = container.querySelectorAll("input[name='breathing-pattern']");
    patternRadios.forEach((r) => {
      r.addEventListener("change", async () => {
        if (r.checked) {
          await storageStore.updateSettings({ breathingPattern: r.value });
          this.onSettingsChanged(storageStore.getSettings());
        }
      });
    });

    // Accelerated clock buttons
    const speedBtns = container.querySelectorAll("#clock-speed-selector .btn-speed");
    speedBtns.forEach((btn) => {
      btn.addEventListener("click", async () => {
        const mult = Number(btn.dataset.mult) || 1;
        speedBtns.forEach((b) => b.classList.remove("active"));
        btn.classList.add("active");
        await storageStore.updateSettings({ timeMultiplier: mult });
        this.onClockMultiplierChanged(mult);
      });
    });

    // Export Data
    const exportBtn = container.querySelector("#btn-export-data");
    if (exportBtn) {
      exportBtn.addEventListener("click", () => {
        const jsonStr = storageStore.exportAllDataJson();
        const blob = new Blob([jsonStr], { type: "application/json" });
        const url = URL.createObjectURL(blob);
        const a = document.createElement("a");
        a.href = url;
        a.download = `urge-breaker-data-${new Date().toISOString().slice(0, 10)}.json`;
        a.click();
        URL.revokeObjectURL(url);
      });
    }

    // Clear Data
    const clearBtn = container.querySelector("#btn-clear-all-data");
    if (clearBtn) {
      clearBtn.addEventListener("click", () => {
        this.showClearConfirm = true;
        this.render(this.container);
      });
    }

    const cancelClearBtn = container.querySelector("#btn-cancel-clear");
    if (cancelClearBtn) {
      cancelClearBtn.addEventListener("click", () => {
        this.showClearConfirm = false;
        this.render(this.container);
      });
    }

    const confirmClearBtn = container.querySelector("#btn-confirm-clear");
    if (confirmClearBtn) {
      confirmClearBtn.addEventListener("click", async () => {
        await storageStore.clearAllData();
        this.showClearConfirm = false;
        this.render(this.container);
      });
    }
  }
}
