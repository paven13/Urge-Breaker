/**
 * CoachView — AI Coach consultation screen and personalized intervention generator.
 */

import { aiCoach } from "../ai-coach.js";
import { storageStore } from "../storage-store.js";

export class CoachView {
  constructor({ onSaveToJournal }) {
    this.onSaveToJournal = onSaveToJournal;
    this.currentConsultation = null;
    this.isLoading = false;
    this.errorMessage = null;
  }

  render(container) {
    this.container = container;
    const plans = storageStore.getPlans();
    const activePlan = plans.find((p) => !p.isCompleted) || plans[0] || null;

    container.innerHTML = `
      <div class="view-content coach-view">
        <header class="view-header">
          <div>
            <span class="badge-pill">Anna AI Native Core</span>
            <h1 class="view-title">Mindful AI Coach</h1>
            <p class="view-subtitle">Deconstruct recurring urges, break compulsive loops, and generate tailored micro-intervention plans without guilt or judgment.</p>
          </div>
        </header>

        <div class="coach-layout-grid">
          <!-- Left Column: Urge Consultation Form -->
          <div class="card coach-form-card">
            <div class="card-header">
              <h2 class="card-title">Describe What You Are Experiencing</h2>
            </div>
            <div class="card-body">
              <div class="form-group">
                <label for="coach-trigger-select">What is pulling your attention?</label>
                <div class="trigger-quick-tags" id="trigger-quick-tags">
                  <button type="button" class="btn-tag" data-val="YouTube / Video Shorts">YouTube / Shorts</button>
                  <button type="button" class="btn-tag" data-val="Social Media (X / IG / Reddit)">Social Feeds</button>
                  <button type="button" class="btn-tag" data-val="News & Headlines">News / Headlines</button>
                  <button type="button" class="btn-tag" data-val="Messaging & Slack">Slack / Chat</button>
                  <button type="button" class="btn-tag" data-val="Aimless Web Browsing">Aimless Browsing</button>
                </div>
                <input type="text" id="coach-trigger-input" class="input" placeholder="Or enter specific distraction (e.g. Instagram Reels, Gaming)" />
              </div>

              <div class="form-group">
                <label for="coach-task-context">What were you trying to accomplish?</label>
                <input type="text" id="coach-task-context" class="input" placeholder="e.g. Studying physics, Preparing project proposal" />
              </div>

              <div class="form-group">
                <label>What internal feeling triggered this urge?</label>
                <div class="mood-selector" id="mood-selector">
                  <button type="button" class="btn-pill-sm active" data-mood="Boredom">Boredom</button>
                  <button type="button" class="btn-pill-sm" data-mood="Cognitive Friction / Stuck">Task Stuck</button>
                  <button type="button" class="btn-pill-sm" data-mood="Mental Fatigue">Fatigue</button>
                  <button type="button" class="btn-pill-sm" data-mood="Anxiety / Avoidance">Anxiety</button>
                  <button type="button" class="btn-pill-sm" data-mood="Automatic Habit">Pure Habit</button>
                </div>
              </div>

              <div class="form-group">
                <label for="coach-notes-input">Additional context or thoughts (optional):</label>
                <textarea id="coach-notes-input" class="textarea" rows="3" placeholder="I opened my laptop to start studying, but within 2 minutes I reflexively clicked a browser tab..."></textarea>
              </div>

              <button class="btn btn-primary btn-block btn-lg" id="btn-coach-consult" ${this.isLoading ? "disabled" : ""}>
                ${
                  this.isLoading
                    ? `
                  <span class="spinner-sm"></span>
                  Consulting Anna LLM…
                `
                    : `
                  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
                  Get AI Coach Guidance & Plan
                `
                }
              </button>
            </div>
          </div>

          <!-- Right Column: AI Output & Actionable Plan -->
          <div class="coach-results-column">
            ${
              this.errorMessage
                ? `
                <div class="alert alert-danger">
                  <div class="alert-icon">⚠️</div>
                  <div class="alert-body">
                    <strong>Coaching request could not complete:</strong>
                    <p>${this.errorMessage}</p>
                    <button class="btn btn-sm btn-secondary" id="btn-coach-retry">Retry Request</button>
                  </div>
                </div>
              `
                : ""
            }

            ${
              this.isLoading
                ? `
                <div class="card coach-loading-card">
                  <div class="pulse-ring-loader"></div>
                  <h3>Anna AI Coach is reasoning…</h3>
                  <p class="text-muted">Analyzing cognitive triggers and building a personalized intervention plan.</p>
                </div>
              `
                : this.currentConsultation
                ? `
                <div class="card coach-response-card">
                  <div class="card-header">
                    <span class="badge-pill">AI Guidance Received</span>
                    <button class="btn-link" id="btn-coach-clear">New Consultation</button>
                  </div>
                  <div class="card-body">
                    <div class="coach-rendered-markdown">
                      ${this.formatMarkdown(this.currentConsultation.replyText)}
                    </div>

                    ${
                      this.currentConsultation.plan
                        ? `
                      <div class="interactive-plan-box">
                        <div class="plan-header">
                          <h3 class="plan-title">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#a3e635" stroke-width="2.5"><polyline points="9 11 12 14 22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
                            Personalized Action Plan
                          </h3>
                          <span class="plan-status">${this.currentConsultation.plan.steps.filter((s) => s.completed).length}/${this.currentConsultation.plan.steps.length} Steps Done</span>
                        </div>
                        <ul class="plan-step-list">
                          ${this.currentConsultation.plan.steps
                            .map(
                              (s) => `
                            <li class="plan-step-item ${s.completed ? "completed" : ""}" data-step-id="${s.id}">
                              <input type="checkbox" class="step-checkbox" id="chk-${s.id}" ${s.completed ? "checked" : ""} />
                              <label for="chk-${s.id}" class="step-label">${s.text}</label>
                            </li>
                          `
                            )
                            .join("")}
                        </ul>
                        <div class="plan-actions">
                          <button class="btn btn-secondary btn-sm" id="btn-plan-save-journal">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z"/></svg>
                            Log Urge to Journal
                          </button>
                        </div>
                      </div>
                    `
                        : ""
                    }
                  </div>
                </div>
              `
                : activePlan
                ? `
                <div class="card active-saved-plan-card">
                  <div class="card-header">
                    <span class="badge-pill">Current Intervention Plan</span>
                    <span class="card-meta">Saved Strategy</span>
                  </div>
                  <div class="card-body">
                    <h3 class="plan-title">${activePlan.title}</h3>
                    <p class="plan-reflection"><em>"${activePlan.reflection}"</em></p>
                    <ul class="plan-step-list">
                      ${activePlan.steps
                        .map(
                          (s) => `
                        <li class="plan-step-item ${s.completed ? "completed" : ""}" data-plan-id="${activePlan.id}" data-step-id="${s.id}">
                          <input type="checkbox" class="step-checkbox" id="saved-chk-${s.id}" ${s.completed ? "checked" : ""} />
                          <label for="saved-chk-${s.id}" class="step-label">${s.text}</label>
                        </li>
                      `
                        )
                        .join("")}
                    </ul>
                  </div>
                </div>
              `
                : `
                <div class="card coach-empty-card">
                  <div class="empty-icon-large">
                    <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="#5b6e66" stroke-width="1.5"><path d="M12 2a10 10 0 1 0 10 10A10 10 0 0 0 12 2zm1 14h-2v-2h2zm0-4h-2V7h2z"/></svg>
                  </div>
                  <h3>Ready for Guidance</h3>
                  <p class="text-muted">Describe what app or distraction pulled you away on the left to receive customized psychological insights and practical micro-commitments.</p>
                </div>
              `
            }
          </div>
        </div>
      </div>
    `;

    this.bindEvents(container);
  }

  bindEvents(container) {
    let selectedMood = "Boredom";
    const moodBtns = container.querySelectorAll(".mood-selector .btn-pill-sm");
    moodBtns.forEach((btn) => {
      btn.addEventListener("click", () => {
        moodBtns.forEach((b) => b.classList.remove("active"));
        btn.classList.add("active");
        selectedMood = btn.dataset.mood;
      });
    });

    const triggerInput = container.querySelector("#coach-trigger-input");
    const tagBtns = container.querySelectorAll(".trigger-quick-tags .btn-tag");
    tagBtns.forEach((btn) => {
      btn.addEventListener("click", () => {
        tagBtns.forEach((b) => b.classList.remove("active"));
        btn.classList.add("active");
        if (triggerInput) triggerInput.value = btn.dataset.val;
      });
    });

    const consultBtn = container.querySelector("#btn-coach-consult");
    if (consultBtn) {
      consultBtn.addEventListener("click", () => this.handleConsult(selectedMood));
    }

    const retryBtn = container.querySelector("#btn-coach-retry");
    if (retryBtn) {
      retryBtn.addEventListener("click", () => this.handleConsult(selectedMood));
    }

    const clearBtn = container.querySelector("#btn-coach-clear");
    if (clearBtn) {
      clearBtn.addEventListener("click", () => {
        this.currentConsultation = null;
        this.errorMessage = null;
        this.render(this.container);
      });
    }

    // Interactive step toggles
    const stepItems = container.querySelectorAll(".plan-step-item");
    stepItems.forEach((item) => {
      const checkbox = item.querySelector(".step-checkbox");
      if (checkbox) {
        checkbox.addEventListener("change", async () => {
          const stepId = item.dataset.stepId;
          const planId = item.dataset.planId;
          if (this.currentConsultation?.plan) {
            const step = this.currentConsultation.plan.steps.find((s) => s.id === stepId);
            if (step) {
              step.completed = checkbox.checked;
              await storageStore.savePlan(this.currentConsultation.plan);
              this.render(this.container);
            }
          } else if (planId) {
            await storageStore.togglePlanStep(planId, stepId);
            this.render(this.container);
          }
        });
      }
    });

    const saveJournalBtn = container.querySelector("#btn-plan-save-journal");
    if (saveJournalBtn && this.currentConsultation?.plan) {
      saveJournalBtn.addEventListener("click", () => {
        this.onSaveToJournal({
          trigger: this.currentConsultation.plan.trigger,
          notes: `AI Plan: ${this.currentConsultation.plan.steps.map((s) => s.text).join("; ")}`,
        });
      });
    }
  }

  async handleConsult(selectedMood) {
    if (!this.container) return;
    const trigger = this.container.querySelector("#coach-trigger-input")?.value.trim() || "Unspecified App";
    const taskContext = this.container.querySelector("#coach-task-context")?.value.trim() || "";
    const notes = this.container.querySelector("#coach-notes-input")?.value.trim() || "";

    const userQuery = notes || `I am struggling with an urge to open ${trigger} while trying to ${taskContext || "focus"}.`;

    this.isLoading = true;
    this.errorMessage = null;
    this.render(this.container);

    try {
      const result = await aiCoach.consult({
        userText: userQuery,
        trigger,
        taskContext,
        mood: selectedMood,
      });

      this.currentConsultation = result;
      if (result.plan) {
        await storageStore.savePlan(result.plan);
      }
    } catch (err) {
      this.errorMessage = err.message || "Failed to reach Anna LLM provider. Please check connection and quota.";
    } finally {
      this.isLoading = false;
      this.render(this.container);
    }
  }

  formatMarkdown(md) {
    if (!md) return "";
    return md
      .replace(/### (.*?)\n/g, '<h4 class="md-heading">$1</h4>')
      .replace(/\*\*(.*?)\*\*/g, "<strong>$1</strong>")
      .replace(/\*(.*?)\*/g, "<em>$1</em>")
      .replace(/\n\n/g, "<br/><br/>");
  }
}
