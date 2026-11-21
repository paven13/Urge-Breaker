/**
 * AICoach — AI-Native Reflection and Intervention Engine.
 * 
 * Invokes Anna's host LLM (anna.llm.complete) to reason about urges, distraction triggers,
 * and cognitive friction. Generates personalized intervention plans with interactive steps.
 * 
 * Safety & Privacy Boundaries:
 * - Empathetic, practical, honest, zero guilt or moralizing.
 * - Does not make medical diagnoses.
 * - Does not claim to treat addiction or clinical conditions.
 * - Robust error handling for quota exceeded, timeouts, and empty responses.
 */

import { hostBridge } from "./host-bridge.js";

const SYSTEM_PROMPT = `You are Anna Urge Breaker Coach, an empathetic, non-judgmental digital self-control and focus companion.
Your mission is to help people pause, understand what triggers their distraction urges, interrupt impulse loops, and build intentional habits.

GUIDELINES:
1. Tone: Warm, grounded, practical, honest, encouraging. Never shame the user.
2. Structure your response into clean Markdown with clear headings:
   - ### What May Be Happening (A brief, compassionate observation of the mental friction or trigger)
   - ### Immediate Action (One specific micro-action to do in the next 60 seconds)
   - ### Personalized Intervention Plan (3-4 numbered, concrete, realistic steps)
   - ### Reflective Question (One thought-provoking question to ponder)
3. Safety boundary: Never make medical diagnoses or clinical addiction claims. Frame urges as natural dopamine-seeking habits that can be consciously observed and redirected.
4. Keep advice concise, actionable, and free of fluff.`;

export class AICoach {
  constructor() {
    this.conversationHistory = [];
    this.isGenerating = false;
  }

  /**
   * Send user message to Anna LLM and parse the response
   */
  async consult({ userText, trigger = "", taskContext = "", mood = "" }) {
    if (!userText || !userText.trim()) {
      throw new Error("Please describe what urge or distraction you are experiencing.");
    }

    this.isGenerating = true;

    // Construct enriched prompt
    let promptContent = userText.trim();
    const contextBits = [];
    if (trigger) contextBits.push(`Trigger: ${trigger}`);
    if (taskContext) contextBits.push(`What I was trying to accomplish: ${taskContext}`);
    if (mood) contextBits.push(`How I feel right now: ${mood}`);

    if (contextBits.length > 0) {
      promptContent = `[Context: ${contextBits.join(" | ")}]\n\n${promptContent}`;
    }

    const messages = [
      ...this.conversationHistory.slice(-4), // keep last 4 context turns
      { role: "user", content: promptContent },
    ];

    try {
      const response = await hostBridge.llmComplete({
        messages,
        maxTokens: 800,
        systemPrompt: SYSTEM_PROMPT,
      });

      const replyText = response.text || "";
      const plan = this.extractInterventionPlan(replyText, trigger || "Active Urge");

      // Save to in-memory conversation history
      this.conversationHistory.push({ role: "user", content: promptContent });
      this.conversationHistory.push({ role: "assistant", content: replyText });

      this.isGenerating = false;

      return {
        replyText,
        plan,
        usage: response.usage,
        isMock: response.isMock,
      };
    } catch (err) {
      this.isGenerating = false;
      console.error("[AICoach] Consultation failed:", err);
      throw err;
    }
  }

  /**
   * Parse structured intervention steps from LLM response
   */
  extractInterventionPlan(markdownText, trigger) {
    const steps = [];
    let title = `Plan for ${trigger}`;

    // Look for numbered steps under "### Personalized Intervention Plan" or throughout
    const lines = markdownText.split("\n");
    let inPlanSection = false;

    for (const line of lines) {
      const trimmed = line.trim();
      if (trimmed.toLowerCase().includes("intervention plan")) {
        inPlanSection = true;
        continue;
      }
      if (inPlanSection && trimmed.startsWith("### ")) {
        inPlanSection = false;
      }

      if (inPlanSection || !inPlanSection) {
        const stepMatch = trimmed.match(/^(\d+)\.\s+(.+)$/);
        if (stepMatch) {
          const stepText = stepMatch[2].replace(/\*\*/g, "").trim();
          if (stepText.length > 5 && !steps.some((s) => s.text === stepText)) {
            steps.push({
              id: `step_${steps.length + 1}`,
              text: stepText,
              completed: false,
            });
          }
        }
      }
    }

    // Fallback default steps if model formatted loosely
    if (steps.length === 0) {
      steps.push(
        { id: "step_1", text: "Take 4 slow breaths without looking at the distracting app.", completed: false },
        { id: "step_2", text: "Write down the single next 5-minute task you want to finish.", completed: false },
        { id: "step_3", text: "Start a 15-minute Urge Breaker focus session.", completed: false }
      );
    }

    // Extract reflection question if present
    let reflection = "What intention do you want to recommit to for the rest of today?";
    const questionMatch = markdownText.match(/\*([^*?]+\?)\*/);
    if (questionMatch) {
      reflection = questionMatch[1].trim();
    }

    return {
      id: `plan_${Date.now()}`,
      createdAt: new Date().toISOString(),
      trigger,
      title,
      steps,
      reflection,
      isCompleted: false,
    };
  }

  clearHistory() {
    this.conversationHistory = [];
  }
}

export const aiCoach = new AICoach();
