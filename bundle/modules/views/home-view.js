/**
 * HomeView — Dashboard overview displaying today's progress, focus streaks, quick-start, and recent activity.
 */

import { storageStore } from "../storage-store.js";

export class HomeView {
  constructor({ onNavigate, onStartSession, onOpenBreathing }) {
    this.onNavigate = onNavigate;
    this.onStartSession = onStartSession;
    this.onOpenBreathing = onOpenBreathing;
  }

  render(container) {
    const todayMinutes = storageStore.getTodayFocusMinutes();
    const settings = storageStore.getSettings();
    const goalMinutes = settings.dailyGoalMinutes || 90;
    const progressPercent = Math.min(100, Math.round((todayMinutes / goalMinutes) * 100));
    const todaySessions = storageStore.getTodaySessionsCount();
    const totalCheckins = storageStore.getTotalCheckinsCount();
    const streakDays = storageStore.getStreakDays();
    const recentSessions = storageStore.getSessions().slice(0, 4);

    const quotes = [
      "The pause between impulse and action is where your freedom lives.",
      "You don't have to stop every thought, just don't let every thought direct your hands.",
      "Intentional moments compound into intentional days.",
      "Urges are waves. Surf them without letting them steer your attention.",
    ];
    const dailyQuote = quotes[new Date().getDate() % quotes.length];

    container.innerHTML = `
      <div class="view-content home-view">
        <header class="home-header">
          <div class="welcome-block">
            <span class="date-badge">${new Date().toLocaleDateString(undefined, { weekday: "long", month: "short", day: "numeric" })}</span>
            <h1 class="welcome-title">Take Back Your Time.</h1>
            <p class="reflective-quote">"${dailyQuote}"</p>
          </div>
          <div class="streak-badge-card" title="Consecutive days with at least one focus session">
            <div class="streak-flame">
              <svg width="24" height="24" viewBox="0 0 24 24" fill="#a3e635"><path d="M12 2c-3.5 4-6 6.5-6 11a6 6 0 0012 0c0-4.5-2.5-7-6-11z"/></svg>
            </div>
            <div class="streak-details">
              <div class="streak-count">${streakDays} ${streakDays === 1 ? "Day" : "Days"}</div>
              <div class="streak-label">Active Streak</div>
            </div>
          </div>
        </header>

        <!-- Stats Grid -->
        <div class="stats-grid">
          <div class="stat-card">
            <div class="stat-label">Today's Focus</div>
            <div class="stat-value">${todayMinutes} <span class="stat-unit">min</span></div>
            <div class="goal-progress-bar">
              <div class="goal-fill" style="width: ${progressPercent}%;"></div>
            </div>
            <div class="goal-text">${progressPercent}% of ${goalMinutes}m daily goal</div>
          </div>

          <div class="stat-card">
            <div class="stat-label">Sessions Completed</div>
            <div class="stat-value">${todaySessions}</div>
            <div class="stat-subtext">Intentional focus blocks</div>
          </div>

          <div class="stat-card">
            <div class="stat-label">Check-ins Acknowledged</div>
            <div class="stat-value">${totalCheckins}</div>
            <div class="stat-subtext">Moments of mindful awareness</div>
          </div>
        </div>

        <!-- Action Row -->
        <div class="dashboard-columns">
          <!-- Quick Start Focus Card -->
          <div class="card start-focus-card">
            <div class="card-header">
              <h2 class="card-title">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#a3e635" stroke-width="2.5"><polygon points="5 3 19 12 5 21 5 3"/></svg>
                Start an Intentional Session
              </h2>
            </div>
            <div class="card-body">
              <div class="form-group">
                <label for="home-session-intention">What is your single intention?</label>
                <input type="text" id="home-session-intention" class="input" placeholder="e.g. Write report section 2, Deep code review" />
              </div>

              <div class="form-group">
                <label>Target Duration:</label>
                <div class="duration-selector" id="duration-selector">
                  <button type="button" class="btn-pill" data-min="15">15m</button>
                  <button type="button" class="btn-pill active" data-min="25">25m</button>
                  <button type="button" class="btn-pill" data-min="45">45m</button>
                  <button type="button" class="btn-pill" data-min="60">60m</button>
                </div>
              </div>

              <div class="action-buttons-row">
                <button class="btn btn-primary btn-block" id="home-btn-start">
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor"><polygon points="5 3 19 12 5 21 5 3"/></svg>
                  Begin Focus Session
                </button>
                <button class="btn btn-secondary" id="home-btn-breathe" title="Take a 2-minute breathing pause">
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M12 6v6l4 2"/></svg>
                  Mindful Breath
                </button>
              </div>
            </div>
          </div>

          <!-- Recent Sessions / Activity -->
          <div class="card recent-activity-card">
            <div class="card-header">
              <h2 class="card-title">Recent Focus Activity</h2>
              <button class="btn-link" id="home-view-all-history">View Insights</button>
            </div>
            <div class="card-body">
              ${
                recentSessions.length === 0
                  ? `
                  <div class="empty-state">
                    <div class="empty-icon">
                      <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="#8b949e" stroke-width="1.5"><circle cx="12" cy="12" r="10"/><path d="M12 6v6l4 2"/></svg>
                    </div>
                    <p class="empty-title">No focus sessions recorded yet today.</p>
                    <p class="empty-desc">Set an intention above to begin your first mindful session.</p>
                  </div>
                `
                  : `
                  <ul class="activity-list">
                    ${recentSessions
                      .map(
                        (s) => `
                      <li class="activity-item">
                        <div class="activity-icon-bullet"></div>
                        <div class="activity-details">
                          <span class="activity-intention">${s.intention}</span>
                          <span class="activity-meta">${new Date(s.endedAt).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })} • ${s.actualDurationMinutes} mins • ${s.checkinsCount} check-in(s)</span>
                        </div>
                      </li>
                    `
                      )
                      .join("")}
                  </ul>
                `
              }
            </div>
          </div>
        </div>
      </div>
    `;

    // Event Bindings
    let selectedMinutes = 25;
    const durationPills = container.querySelectorAll(".duration-selector .btn-pill");
    durationPills.forEach((pill) => {
      pill.addEventListener("click", () => {
        durationPills.forEach((p) => p.classList.remove("active"));
        pill.classList.add("active");
        selectedMinutes = Number(pill.dataset.min);
      });
    });

    const startBtn = container.querySelector("#home-btn-start");
    if (startBtn) {
      startBtn.addEventListener("click", () => {
        const intentionInput = container.querySelector("#home-session-intention");
        const intention = intentionInput ? intentionInput.value.trim() : "";
        this.onStartSession({ intention, targetMinutes: selectedMinutes });
      });
    }

    const breatheBtn = container.querySelector("#home-btn-breathe");
    if (breatheBtn) {
      breatheBtn.addEventListener("click", () => this.onOpenBreathing());
    }

    const viewAllBtn = container.querySelector("#home-view-all-history");
    if (viewAllBtn) {
      viewAllBtn.addEventListener("click", () => this.onNavigate("insights"));
    }
  }
}
