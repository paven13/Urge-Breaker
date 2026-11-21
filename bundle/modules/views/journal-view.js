/**
 * JournalView — Reflection journal with full CRUD, filtering, search, and mindful self-inquiry.
 */

import { storageStore } from "../storage-store.js";

export class JournalView {
  constructor({ onNewSessionWithIntention }) {
    this.onNewSessionWithIntention = onNewSessionWithIntention;
    this.filterChoice = "all";
    this.searchQuery = "";
    this.showCreateModal = false;
    this.editingEntry = null;
    this.deletingEntryId = null;
  }

  render(container) {
    this.container = container;
    const entries = storageStore.getJournalEntries(this.searchQuery, "");
    const filteredEntries =
      this.filterChoice === "all" ? entries : entries.filter((e) => e.choice === this.filterChoice);

    container.innerHTML = `
      <div class="view-content journal-view">
        <header class="view-header">
          <div class="view-header-row">
            <div>
              <span class="badge-pill">Mindful Records</span>
              <h1 class="view-title">Reflection Journal</h1>
              <p class="view-subtitle">Track your triggers, record what interventions worked, and build self-knowledge without guilt.</p>
            </div>
            <button class="btn btn-primary" id="btn-journal-new">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
              Log New Reflection
            </button>
          </div>
        </header>

        <!-- Filters & Search Toolbar -->
        <div class="journal-toolbar">
          <div class="search-box">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#8b949e" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
            <input type="text" id="journal-search-input" class="search-input" placeholder="Search by trigger, note, or activity…" value="${this.searchQuery}" />
          </div>

          <div class="filter-pills" id="journal-filter-pills">
            <button type="button" class="btn-pill-sm ${this.filterChoice === "all" ? "active" : ""}" data-choice="all">All (${entries.length})</button>
            <button type="button" class="btn-pill-sm ${this.filterChoice === "resisted" ? "active" : ""}" data-choice="resisted">Resisted (${entries.filter((e) => e.choice === "resisted").length})</button>
            <button type="button" class="btn-pill-sm ${this.filterChoice === "redirected" ? "active" : ""}" data-choice="redirected">Redirected (${entries.filter((e) => e.choice === "redirected").length})</button>
            <button type="button" class="btn-pill-sm ${this.filterChoice === "gave_in" ? "active" : ""}" data-choice="gave_in">Gave In (${entries.filter((e) => e.choice === "gave_in").length})</button>
          </div>
        </div>

        <!-- Journal Entries List -->
        <div class="journal-entries-container">
          ${
            filteredEntries.length === 0
              ? `
              <div class="card journal-empty-card">
                <div class="empty-icon-large">
                  <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="#8b949e" stroke-width="1.5"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>
                </div>
                <h3>${this.searchQuery || this.filterChoice !== "all" ? "No matching reflections found" : "Your Journal is Empty"}</h3>
                <p class="text-muted">${this.searchQuery || this.filterChoice !== "all" ? "Try clearing the search query or changing the filter." : "Whenever you notice an urge, log it here. Reflecting on what happened helps you interrupt the cycle next time."}</p>
                <button class="btn btn-secondary" id="btn-empty-journal-create">Create First Entry</button>
              </div>
            `
              : `
              <div class="journal-cards-grid">
                ${filteredEntries
                  .map((entry) => {
                    const choiceMeta = {
                      resisted: { label: "Resisted Urge", class: "badge-success", icon: "✓" },
                      redirected: { label: "Redirected Focus", class: "badge-warning", icon: "↻" },
                      gave_in: { label: "Mindfully Noted", class: "badge-neutral", icon: "•" },
                    }[entry.choice] || { label: entry.choice, class: "badge-neutral", icon: "•" };

                    const dateStr = new Date(entry.timestamp).toLocaleDateString(undefined, {
                      month: "short",
                      day: "numeric",
                      hour: "2-digit",
                      minute: "2-digit",
                    });

                    return `
                      <div class="card journal-entry-card" data-id="${entry.id}">
                        <div class="journal-card-top">
                          <div class="journal-badge-group">
                            <span class="badge ${choiceMeta.class}">
                              ${choiceMeta.icon} ${choiceMeta.label}
                            </span>
                            <span class="journal-trigger-tag">${entry.trigger}</span>
                          </div>
                          <span class="journal-date">${dateStr}</span>
                        </div>

                        <div class="journal-card-body">
                          ${entry.activity ? `<p class="journal-activity"><strong>Was attempting:</strong> ${entry.activity}</p>` : ""}
                          ${entry.intention ? `<p class="journal-intention"><strong>Intention:</strong> ${entry.intention}</p>` : ""}
                          ${entry.interventionApplied ? `<p class="journal-intervention"><strong>Pause used:</strong> ${entry.interventionApplied}</p>` : ""}
                          ${entry.notes ? `<p class="journal-notes">"${entry.notes}"</p>` : ""}
                        </div>

                        <div class="journal-card-footer">
                          <div class="difficulty-rating" title="Urge difficulty: ${entry.difficulty}/5">
                            <span class="diff-label">Friction:</span>
                            <div class="diff-bars">
                              ${[1, 2, 3, 4, 5]
                                .map((lvl) => `<span class="diff-dot ${lvl <= (entry.difficulty || 3) ? "filled" : ""}"></span>`)
                                .join("")}
                            </div>
                          </div>
                          <div class="entry-actions">
                            <button class="btn-icon btn-entry-edit" data-id="${entry.id}" title="Edit reflection">
                              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                            </button>
                            <button class="btn-icon btn-entry-delete" data-id="${entry.id}" title="Delete entry">
                              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                            </button>
                          </div>
                        </div>
                      </div>
                    `;
                  })
                  .join("")}
              </div>
            `
          }
        </div>

        <!-- Create / Edit Modal -->
        ${this.showCreateModal ? this.renderEntryModal() : ""}

        <!-- Delete Confirmation Modal -->
        ${this.deletingEntryId ? this.renderDeleteModal() : ""}
      </div>
    `;

    this.bindEvents(container);
  }

  renderEntryModal() {
    const isEdit = Boolean(this.editingEntry);
    const data = this.editingEntry || {
      trigger: "",
      activity: "",
      intention: "",
      choice: "resisted",
      interventionApplied: "2-Min Mindful Pause",
      notes: "",
      difficulty: 3,
    };

    return `
      <div class="modal-backdrop" id="entry-modal-backdrop">
        <div class="modal-card">
          <div class="modal-header">
            <h2 class="modal-title">${isEdit ? "Edit Reflection" : "Record an Urge & Decision"}</h2>
            <button class="btn-close" id="btn-close-entry-modal">&times;</button>
          </div>
          <div class="modal-body">
            <div class="form-group">
              <label for="entry-trigger">What distraction or urge appeared? *</label>
              <input type="text" id="entry-trigger" class="input" placeholder="e.g. YouTube shorts, Reddit, Discord, Twitter" value="${data.trigger || ""}" required />
            </div>

            <div class="form-group">
              <label for="entry-activity">What were you trying to focus on?</label>
              <input type="text" id="entry-activity" class="input" placeholder="e.g. Writing summary, Studying module 4" value="${data.activity || ""}" />
            </div>

            <div class="form-group">
              <label>What choice did you make?</label>
              <div class="choice-selector" id="modal-choice-selector">
                <button type="button" class="btn-choice ${data.choice === "resisted" ? "active" : ""}" data-choice="resisted">
                  <span class="choice-icon">🛡️</span>
                  <span class="choice-title">Resisted</span>
                  <span class="choice-sub">Created space, did not open</span>
                </button>
                <button type="button" class="btn-choice ${data.choice === "redirected" ? "active" : ""}" data-choice="redirected">
                  <span class="choice-icon">⚡</span>
                  <span class="choice-title">Redirected</span>
                  <span class="choice-sub">Shifted to another task</span>
                </button>
                <button type="button" class="btn-choice ${data.choice === "gave_in" ? "active" : ""}" data-choice="gave_in">
                  <span class="choice-icon">🌱</span>
                  <span class="choice-title">Gave In</span>
                  <span class="choice-sub">Noted without judgment</span>
                </button>
              </div>
            </div>

            <div class="form-group">
              <label for="entry-intervention">Intervention or pause technique used:</label>
              <input type="text" id="entry-intervention" class="input" placeholder="e.g. 4-4-4-4 Box Breathing, Walked away for 2 mins, AI Coach Plan" value="${data.interventionApplied || ""}" />
            </div>

            <div class="form-group">
              <label for="entry-notes">Reflection Notes:</label>
              <textarea id="entry-notes" class="textarea" rows="3" placeholder="What was happening right before the urge? What did you learn?">${data.notes || ""}</textarea>
            </div>

            <div class="form-group">
              <label>How difficult did it feel to pause? (1 = very easy, 5 = extreme craving)</label>
              <div class="difficulty-picker" id="modal-difficulty-picker">
                ${[1, 2, 3, 4, 5]
                  .map(
                    (val) => `
                  <button type="button" class="btn-diff-num ${Number(data.difficulty) === val ? "active" : ""}" data-val="${val}">${val}</button>
                `
                  )
                  .join("")}
              </div>
            </div>
          </div>
          <div class="modal-footer">
            <button class="btn btn-ghost" id="btn-cancel-entry-modal">Cancel</button>
            <button class="btn btn-primary" id="btn-save-entry-modal">${isEdit ? "Update Reflection" : "Save to Journal"}</button>
          </div>
        </div>
      </div>
    `;
  }

  renderDeleteModal() {
    return `
      <div class="modal-backdrop" id="delete-modal-backdrop">
        <div class="modal-card modal-confirm">
          <div class="modal-header">
            <h2 class="modal-title">Delete Reflection?</h2>
          </div>
          <div class="modal-body">
            <p>Are you sure you want to delete this journal entry? This action cannot be undone.</p>
          </div>
          <div class="modal-footer">
            <button class="btn btn-ghost" id="btn-cancel-delete">Keep Entry</button>
            <button class="btn btn-danger" id="btn-confirm-delete">Delete Permanently</button>
          </div>
        </div>
      </div>
    `;
  }

  bindEvents(container) {
    // Toolbar search
    const searchInput = container.querySelector("#journal-search-input");
    if (searchInput) {
      searchInput.addEventListener("input", (e) => {
        this.searchQuery = e.target.value;
        this.render(this.container);
      });
    }

    // Filter pills
    const filterPills = container.querySelectorAll("#journal-filter-pills .btn-pill-sm");
    filterPills.forEach((pill) => {
      pill.addEventListener("click", () => {
        this.filterChoice = pill.dataset.choice;
        this.render(this.container);
      });
    });

    // New Entry buttons
    const newBtn = container.querySelector("#btn-journal-new");
    if (newBtn) {
      newBtn.addEventListener("click", () => {
        this.editingEntry = null;
        this.showCreateModal = true;
        this.render(this.container);
      });
    }

    const emptyCreateBtn = container.querySelector("#btn-empty-journal-create");
    if (emptyCreateBtn) {
      emptyCreateBtn.addEventListener("click", () => {
        this.editingEntry = null;
        this.showCreateModal = true;
        this.render(this.container);
      });
    }

    // Modal Events
    if (this.showCreateModal) {
      let chosenChoice = this.editingEntry?.choice || "resisted";
      let chosenDiff = this.editingEntry?.difficulty || 3;

      const choiceBtns = container.querySelectorAll("#modal-choice-selector .btn-choice");
      choiceBtns.forEach((b) => {
        b.addEventListener("click", () => {
          choiceBtns.forEach((btn) => btn.classList.remove("active"));
          b.classList.add("active");
          chosenChoice = b.dataset.choice;
        });
      });

      const diffBtns = container.querySelectorAll("#modal-difficulty-picker .btn-diff-num");
      diffBtns.forEach((b) => {
        b.addEventListener("click", () => {
          diffBtns.forEach((btn) => btn.classList.remove("active"));
          b.classList.add("active");
          chosenDiff = Number(b.dataset.val);
        });
      });

      const closeBtn = container.querySelector("#btn-close-entry-modal");
      const cancelBtn = container.querySelector("#btn-cancel-entry-modal");
      [closeBtn, cancelBtn].forEach((btn) => {
        if (btn) {
          btn.addEventListener("click", () => {
            this.showCreateModal = false;
            this.editingEntry = null;
            this.render(this.container);
          });
        }
      });

      const saveBtn = container.querySelector("#btn-save-entry-modal");
      if (saveBtn) {
        saveBtn.addEventListener("click", async () => {
          const trigger = container.querySelector("#entry-trigger")?.value.trim();
          if (!trigger) {
            alert("Please specify the distraction or trigger.");
            return;
          }
          const activity = container.querySelector("#entry-activity")?.value.trim() || "";
          const intervention = container.querySelector("#entry-intervention")?.value.trim() || "";
          const notes = container.querySelector("#entry-notes")?.value.trim() || "";

          if (this.editingEntry) {
            await storageStore.updateJournalEntry(this.editingEntry.id, {
              trigger,
              activity,
              choice: chosenChoice,
              interventionApplied: intervention,
              notes,
              difficulty: chosenDiff,
            });
          } else {
            await storageStore.addJournalEntry({
              trigger,
              activity,
              intention: activity,
              choice: chosenChoice,
              interventionApplied: intervention,
              notes,
              difficulty: chosenDiff,
            });
          }

          this.showCreateModal = false;
          this.editingEntry = null;
          this.render(this.container);
        });
      }
    }

    // Edit and Delete Buttons on Cards
    container.querySelectorAll(".btn-entry-edit").forEach((btn) => {
      btn.addEventListener("click", () => {
        const id = btn.dataset.id;
        const entry = storageStore.journal.find((e) => e.id === id);
        if (entry) {
          this.editingEntry = { ...entry };
          this.showCreateModal = true;
          this.render(this.container);
        }
      });
    });

    container.querySelectorAll(".btn-entry-delete").forEach((btn) => {
      btn.addEventListener("click", () => {
        this.deletingEntryId = btn.dataset.id;
        this.render(this.container);
      });
    });

    if (this.deletingEntryId) {
      const cancelDeleteBtn = container.querySelector("#btn-cancel-delete");
      if (cancelDeleteBtn) {
        cancelDeleteBtn.addEventListener("click", () => {
          this.deletingEntryId = null;
          this.render(this.container);
        });
      }

      const confirmDeleteBtn = container.querySelector("#btn-confirm-delete");
      if (confirmDeleteBtn) {
        confirmDeleteBtn.addEventListener("click", async () => {
          await storageStore.deleteJournalEntry(this.deletingEntryId);
          this.deletingEntryId = null;
          this.render(this.container);
        });
      }
    }
  }

  openWithPrefill({ trigger = "", notes = "" }) {
    this.editingEntry = {
      trigger,
      notes,
      activity: "",
      choice: "resisted",
      interventionApplied: "AI Coach Plan",
      difficulty: 3,
    };
    this.showCreateModal = true;
    if (this.container) this.render(this.container);
  }
}
