/**
 * InsightsView — Productivity analytics, trigger distribution, and habit trends derived from actual APS records.
 */

import { storageStore } from "../storage-store.js";

export class InsightsView {
  constructor({ onNavigate }) {
    this.onNavigate = onNavigate;
  }

  render(container) {
    const sessions = storageStore.getSessions();
    const journal = storageStore.journal;
    const totalMinutes = storageStore.getTotalFocusMinutes();
    const totalSessions = sessions.length;
    const totalCheckins = storageStore.getTotalCheckinsCount();
    const streak = storageStore.getStreakDays();
    const avgDuration = totalSessions > 0 ? Math.round(totalMinutes / totalSessions) : 0;
    const triggerDistribution = storageStore.getTriggerDistribution();

    // Calculate choices distribution from journal
    const resistedCount = journal.filter((j) => j.choice === "resisted").length;
    const redirectedCount = journal.filter((j) => j.choice === "redirected").length;
    const gaveInCount = journal.filter((j) => j.choice === "gave_in").length;
    const totalJournalCount = journal.length;
    const resistanceRate = totalJournalCount > 0 ? Math.round(((resistedCount + redirectedCount) / totalJournalCount) * 100) : 0;

    container.innerHTML = `
      <div class="view-content insights-view">
        <header class="view-header">
          <div>
            <span class="badge-pill">Analytics & Trends</span>
            <h1 class="view-title">Insights & Habit Growth</h1>
            <p class="view-subtitle">Objective measurements of your focus endurance, urge interruptions, and digital intentionality.</p>
          </div>
        </header>

        <!-- Metric Cards Grid -->
        <div class="insights-metric-grid">
          <div class="metric-card">
            <span class="metric-label">Total Time Focused</span>
            <div class="metric-value">${totalMinutes} <span class="metric-unit">min</span></div>
            <span class="metric-sub">${(totalMinutes / 60).toFixed(1)} hours of deep work</span>
          </div>

          <div class="metric-card">
            <span class="metric-label">Average Session</span>
            <div class="metric-value">${avgDuration} <span class="metric-unit">min</span></div>
            <span class="metric-sub">Across ${totalSessions} completed session(s)</span>
          </div>

          <div class="metric-card">
            <span class="metric-label">Urge Pause Success Rate</span>
            <div class="metric-value">${resistanceRate}<span class="metric-unit">%</span></div>
            <span class="metric-sub">${resistedCount + redirectedCount} of ${totalJournalCount} urges redirected</span>
          </div>

          <div class="metric-card">
            <span class="metric-label">Mindful Check-ins</span>
            <div class="metric-value">${totalCheckins}</div>
            <span class="metric-sub">Self-reflection thresholds met</span>
          </div>
        </div>

        <div class="insights-columns">
          <!-- Left: Trigger Breakdown -->
          <div class="card insights-card">
            <div class="card-header">
              <h2 class="card-title">Recurring Distraction Triggers</h2>
            </div>
            <div class="card-body">
              ${
                triggerDistribution.length === 0
                  ? `
                  <div class="empty-state">
                    <p class="empty-desc">No urge triggers recorded yet. Use the Reflection Journal or AI Coach to record what pulls your attention.</p>
                  </div>
                `
                  : `
                  <div class="trigger-bars-list">
                    ${triggerDistribution
                      .slice(0, 6)
                      .map((t) => {
                        const maxCount = triggerDistribution[0].count || 1;
                        const pct = Math.round((t.count / maxCount) * 100);
                        return `
                        <div class="trigger-bar-item">
                          <div class="trigger-bar-labels">
                            <span class="trigger-name">${t.name}</span>
                            <span class="trigger-count">${t.count} incident${t.count > 1 ? "s" : ""}</span>
                          </div>
                          <div class="trigger-track">
                            <div class="trigger-fill" style="width: ${pct}%;"></div>
                          </div>
                        </div>
                      `;
                      })
                      .join("")}
                  </div>
                `
              }
            </div>
          </div>

          <!-- Right: Habit Streaks & Recent Sessions -->
          <div class="card insights-card">
            <div class="card-header">
              <h2 class="card-title">Recent Session Log</h2>
            </div>
            <div class="card-body">
              ${
                sessions.length === 0
                  ? `
                  <div class="empty-state">
                    <p class="empty-desc">Completed sessions will appear here with duration and intention records.</p>
                  </div>
                `
                  : `
                  <div class="sessions-history-table-wrapper">
                    <table class="sessions-table">
                      <thead>
                        <tr>
                          <th>Intention</th>
                          <th>Duration</th>
                          <th>Check-ins</th>
                          <th>Completed At</th>
                        </tr>
                      </thead>
                      <tbody>
                        ${sessions
                          .slice(0, 8)
                          .map(
                            (s) => `
                          <tr>
                            <td class="table-intention">${s.intention}</td>
                            <td><span class="pill-sm">${s.actualDurationMinutes}m</span></td>
                            <td>${s.checkinsCount}</td>
                            <td class="table-date">${new Date(s.endedAt).toLocaleDateString(undefined, { month: "short", day: "numeric", hour: "2-digit", minute: "2-digit" })}</td>
                          </tr>
                        `
                          )
                          .join("")}
                      </tbody>
                    </table>
                  </div>
                `
              }
            </div>
          </div>
        </div>
      </div>
    `;
  }
}
