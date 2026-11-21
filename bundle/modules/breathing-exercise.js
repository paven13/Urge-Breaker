/**
 * BreathingExercise — Interactive Mindful Breathing Guide
 * 
 * Supports:
 * - Box Breathing (4-4-4-4): Inhale 4s, Hold 4s, Exhale 4s, Hold 4s (Nerve regulation)
 * - Calming 4-7-8 Breathing: Inhale 4s, Hold 7s, Exhale 8s (Deep nervous system calming)
 * - Visual expanding/contracting circle with rhythmic text and cycle counter.
 */

export class BreathingExercise {
  constructor(containerElement, onFinish = () => {}) {
    this.container = containerElement;
    this.onFinish = onFinish;
    this.pattern = "box"; // 'box' or 'relax'
    this.currentCycle = 1;
    this.totalCycles = 4;
    this.isRunning = false;
    this.timerId = null;
    this.stepIndex = 0;
  }

  start({ pattern = "box", totalCycles = 4 } = {}) {
    this.pattern = pattern;
    this.totalCycles = totalCycles;
    this.currentCycle = 1;
    this.isRunning = true;
    this.stepIndex = 0;

    this.render();
    this.runStep();
  }

  stop() {
    this.isRunning = false;
    if (this.timerId) {
      clearTimeout(this.timerId);
      this.timerId = null;
    }
    if (this.container) {
      this.container.innerHTML = "";
      this.container.classList.add("hidden");
    }
  }

  getSteps() {
    if (this.pattern === "relax") {
      return [
        { label: "Breathe In Slowly", duration: 4, action: "expand" },
        { label: "Gently Hold", duration: 7, action: "hold" },
        { label: "Exhale Fully", duration: 8, action: "contract" },
      ];
    }
    // Box Breathing default (4s each)
    return [
      { label: "Inhale Slowly", duration: 4, action: "expand" },
      { label: "Hold Breath", duration: 4, action: "hold" },
      { label: "Exhale Smoothly", duration: 4, action: "contract" },
      { label: "Hold Empty", duration: 4, action: "hold-empty" },
    ];
  }

  runStep() {
    if (!this.isRunning) return;

    const steps = this.getSteps();
    const step = steps[this.stepIndex];

    const circle = this.container.querySelector(".breathing-circle");
    const instruction = this.container.querySelector(".breathing-instruction");
    const timerText = this.container.querySelector(".breathing-countdown");
    const cycleText = this.container.querySelector(".breathing-cycle-label");

    if (instruction) instruction.textContent = step.label;
    if (cycleText) cycleText.textContent = `Cycle ${this.currentCycle} of ${this.totalCycles}`;

    if (circle) {
      circle.className = `breathing-circle ${step.action}`;
      circle.style.animationDuration = `${step.duration}s`;
    }

    let remaining = step.duration;
    if (timerText) timerText.textContent = `${remaining}s`;

    const countdownInterval = setInterval(() => {
      remaining--;
      if (timerText && remaining > 0) {
        timerText.textContent = `${remaining}s`;
      }
      if (remaining <= 0) {
        clearInterval(countdownInterval);
      }
    }, 1000);

    this.timerId = setTimeout(() => {
      clearInterval(countdownInterval);
      if (!this.isRunning) return;

      this.stepIndex++;
      if (this.stepIndex >= steps.length) {
        this.stepIndex = 0;
        this.currentCycle++;
        if (this.currentCycle > this.totalCycles) {
          this.finish();
          return;
        }
      }
      this.runStep();
    }, step.duration * 1000);
  }

  finish() {
    this.stop();
    this.onFinish({ completedCycles: this.totalCycles });
  }

  render() {
    if (!this.container) return;
    this.container.classList.remove("hidden");
    this.container.innerHTML = `
      <div class="breathing-overlay-card">
        <div class="breathing-header">
          <span class="breathing-badge">${this.pattern === "relax" ? "4-7-8 Deep Relaxation" : "Box Breathing (4x4)"}</span>
          <button class="btn-close-breathing" id="btn-close-breathing" title="Dismiss">&times;</button>
        </div>

        <div class="breathing-circle-wrapper">
          <div class="breathing-circle expand"></div>
          <div class="breathing-center-info">
            <div class="breathing-instruction">Get Ready…</div>
            <div class="breathing-countdown"></div>
          </div>
        </div>

        <div class="breathing-footer">
          <div class="breathing-cycle-label">Cycle 1 of ${this.totalCycles}</div>
          <p class="breathing-subtext">Ground your body. Feel the breath enter and leave your chest.</p>
        </div>
      </div>
    `;

    const closeBtn = this.container.querySelector("#btn-close-breathing");
    if (closeBtn) {
      closeBtn.addEventListener("click", () => this.stop());
    }
  }
}
