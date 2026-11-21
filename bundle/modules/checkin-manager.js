/**
 * CheckinManager — Progressive Mindfulness Check-ins
 * 
 * Rules:
 * 1. 10m, 20m, 30m, 40m, 50m, 60m+ progressive threshold checkpoints.
 * 2. Each threshold triggers exactly once per session.
 * 3. Prompts become progressively thought-provoking without becoming judgmental.
 * 4. Pausing the session does not count paused time toward thresholds.
 * 5. Dismissing or continuing does not reset elapsed focus time.
 * 6. Ending the session resets threshold state for subsequent sessions.
 */

export const CHECKIN_PROMPTS = {
  10: {
    threshold: 10,
    title: "10-Minute Check-in",
    question: "Are you here because you chose to be, or because you drifted here?",
    hint: "Notice if your attention is still aligned with the intention you set.",
    actions: ["Continue Intentionally", "Mindful Pause (2 min)", "Wrap Up Session"],
  },
  20: {
    threshold: 20,
    title: "20-Minute Check-in",
    question: "Has this time given you what you came looking for?",
    hint: "Check in with your focus. Is your progress real, or are you skimming surfaces?",
    actions: ["Continue Intentionally", "Mindful Pause (2 min)", "Wrap Up Session"],
  },
  30: {
    threshold: 30,
    title: "30-Minute Check-in",
    question: "If you stopped now, what would you rather spend the next 10 minutes doing?",
    hint: "30 minutes is a substantial block. Decide whether continuing is deliberate or inertia.",
    actions: ["Continue Intentionally", "Mindful Pause (2 min)", "Wrap Up Session"],
  },
  40: {
    threshold: 40,
    title: "40-Minute Check-in",
    question: "Is this still serving your intention?",
    hint: "Notice any fatigue or subtle urge to switch to low-effort entertainment.",
    actions: ["Continue Intentionally", "Mindful Pause (2 min)", "Wrap Up Session"],
  },
  50: {
    threshold: 50,
    title: "50-Minute Check-in",
    question: "What are you postponing while you stay here?",
    hint: "Notice whether your focus is deep or if you are cycling through comfortable tasks.",
    actions: ["Continue Intentionally", "Mindful Pause (2 min)", "Wrap Up Session"],
  },
  60: {
    threshold: 60,
    title: "60-Minute Check-in",
    question: "One hour has passed. Is this how you wanted to spend it?",
    hint: "Consider taking a physical break before starting another sustained focus block.",
    actions: ["Continue Intentionally", "Mindful Pause (2 min)", "Wrap Up Session"],
  },
  default: (threshold) => ({
    threshold,
    title: `${threshold}-Minute Check-in`,
    question: `You have focused for ${threshold} minutes. Is continuing still a conscious choice?`,
    hint: "Remember to rest your eyes, relax your shoulders, and hydrate.",
    actions: ["Continue Intentionally", "Mindful Pause (2 min)", "Wrap Up Session"],
  }),
};

export class CheckinManager {
  static getPrompt(thresholdMinutes) {
    return CHECKIN_PROMPTS[thresholdMinutes] || CHECKIN_PROMPTS.default(thresholdMinutes);
  }

  static renderModalHtml(promptData, intention = "Deep Focus") {
    return `
      <div class="checkin-modal-backdrop" id="checkin-modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="checkin-title">
        <div class="checkin-modal-card">
          <div class="checkin-badge">Progressive Check-in • ${promptData.threshold}m</div>
          <h2 class="checkin-title" id="checkin-title">${promptData.question}</h2>
          <p class="checkin-hint">${promptData.hint}</p>
          <div class="checkin-intention-reminder">
            <span class="label">Session Intention:</span>
            <span class="value">"${intention}"</span>
          </div>

          <div class="checkin-actions">
            <button class="btn btn-primary" id="checkin-btn-continue" data-choice="continue">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M5 12l5 5L20 7"/></svg>
              Continue Intentionally
            </button>
            <button class="btn btn-secondary" id="checkin-btn-pause" data-choice="pause">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M10 15V9M14 15V9"/></svg>
              Mindful 2-Min Pause
            </button>
            <button class="btn btn-ghost" id="checkin-btn-end" data-choice="end">
              Wrap Up Session
            </button>
          </div>
        </div>
      </div>
    `;
  }
}
