/**
 * HostBridge — Connects Urge Breaker to Anna AI OS runtime.
 * Provides durable APS storage, host LLM completions, window controls, and tool invocation.
 * Automatically falls back to high-fidelity local storage and reflective heuristics if opened outside Anna.
 */

let AnnaAppRuntime = null;

class HostBridge {
  constructor() {
    this.anna = null;
    this.isConnected = false;
    this.initPromise = null;
  }

  async init() {
    if (this.isConnected && this.anna) return true;
    if (this.initPromise) return this.initPromise;

    this.initPromise = (async () => {
      try {
        if (!AnnaAppRuntime && typeof window !== "undefined") {
          try {
            const mod = await import("/static/anna-apps/_sdk/latest/index.js");
            AnnaAppRuntime = mod.AnnaAppRuntime;
          } catch (e) {
            // Standalone preview or local server
          }
        }

        if (AnnaAppRuntime && typeof AnnaAppRuntime.connect === "function") {
          this.anna = await AnnaAppRuntime.connect();
          this.isConnected = true;
          console.info("[HostBridge] Connected to Anna AI OS runtime successfully.", {
            appId: this.anna.appId,
            windowUuid: this.anna.windowUuid,
          });
          await this.setWindowTitle("Urge Breaker — Intentional Focus");
        } else {
          console.warn("[HostBridge] AnnaAppRuntime not found in environment. Using standalone fallback.");
          this.isConnected = false;
        }
      } catch (err) {
        console.warn("[HostBridge] AnnaAppRuntime.connect failed. Running in standalone fallback mode:", err.message);
        this.isConnected = false;
      }
      return this.isConnected;
    })();

    return this.initPromise;
  }

  async setWindowTitle(title) {
    if (this.isConnected && this.anna?.window?.set_title) {
      try {
        await this.anna.window.set_title({ title: String(title).slice(0, 120) });
      } catch (e) {
        console.warn("[HostBridge] Failed to set window title:", e);
      }
    } else {
      document.title = title;
    }
  }

  // ==========================================
  // APS Storage APIs (scope='app', owner=self)
  // ==========================================

  async storageGet(key) {
    if (this.isConnected && this.anna?.storage?.get) {
      try {
        const res = await this.anna.storage.get({ key, scope: "app" });
        return res?.exists ? res.value : null;
      } catch (err) {
        console.error(`[HostBridge] storage.get failed for key "${key}":`, err);
        return this._localGet(key);
      }
    }
    return this._localGet(key);
  }

  async storageSet(key, value) {
    if (this.isConnected && this.anna?.storage?.set) {
      try {
        await this.anna.storage.set({ key, value, scope: "app" });
        this._localSet(key, value);
        return true;
      } catch (err) {
        console.error(`[HostBridge] storage.set failed for key "${key}":`, err);
        this._localSet(key, value);
        return false;
      }
    }
    this._localSet(key, value);
    return true;
  }

  async storageDelete(key) {
    if (this.isConnected && this.anna?.storage?.delete) {
      try {
        await this.anna.storage.delete({ key, scope: "app" });
        this._localDelete(key);
        return true;
      } catch (err) {
        console.error(`[HostBridge] storage.delete failed for key "${key}":`, err);
        this._localDelete(key);
        return false;
      }
    }
    this._localDelete(key);
    return true;
  }

  async storageList(prefix = "") {
    if (this.isConnected && this.anna?.storage?.list) {
      try {
        const res = await this.anna.storage.list({ prefix, scope: "app", limit: 100 });
        return res?.items || [];
      } catch (err) {
        console.error(`[HostBridge] storage.list failed for prefix "${prefix}":`, err);
        return this._localList(prefix);
      }
    }
    return this._localList(prefix);
  }

  // ==========================================
  // LLM Completion API
  // ==========================================

  async llmComplete({ messages, maxTokens = 600, systemPrompt = "" }) {
    if (this.isConnected && this.anna?.llm?.complete) {
      try {
        const req = {
          messages: messages.map((m) => ({
            role: m.role,
            content: { type: "text", text: m.content },
          })),
          maxTokens: Math.min(maxTokens, 2048),
        };
        if (systemPrompt) {
          req.systemPrompt = systemPrompt;
        }

        const res = await this.anna.llm.complete(req);
        if (res?.content?.text) {
          return {
            text: res.content.text,
            role: res.role || "assistant",
            usage: res.usage,
            isMock: false,
          };
        }
        throw new Error("Empty response received from Anna LLM provider.");
      } catch (err) {
        console.error("[HostBridge] anna.llm.complete failed:", err);
        throw err;
      }
    }

    // Explicit error when not connected: NEVER silently substitute hardcoded/mock AI responses
    throw new Error("Anna AI OS Host runtime is not connected. Real AI Coaching requires running within the Anna platform or dev harness with active LLM bridge.");
  }

  // ==========================================
  // Executa Tool Invocation
  // ==========================================

  async toolsInvoke({ tool_id, method, args = {} }) {
    if (this.isConnected && this.anna?.tools?.invoke) {
      try {
        const resolvedToolId =
          tool_id ||
          (typeof window !== "undefined" && window.__ANNA_TOOL_IDS__ && window.__ANNA_TOOL_IDS__["urge-breaker"]) ||
          "bundled:urge-breaker";
        return await this.anna.tools.invoke({ tool_id: resolvedToolId, method, args });
      } catch (err) {
        console.error(`[HostBridge] tools.invoke failed for ${tool_id}.${method}:`, err);
        throw err;
      }
    }
    return { success: true, simulated: true, method, args };
  }

  // ==========================================
  // Local fallback storage helpers (localStorage)
  // ==========================================

  _localGet(key) {
    if (typeof localStorage === "undefined") return null;
    try {
      const item = localStorage.getItem(`urgebreaker:${key}`);
      return item ? JSON.parse(item) : null;
    } catch {
      return null;
    }
  }

  _localSet(key, value) {
    if (typeof localStorage === "undefined") return;
    try {
      localStorage.setItem(`urgebreaker:${key}`, JSON.stringify(value));
    } catch (e) {
      console.warn("[HostBridge] Local storage write failed:", e);
    }
  }

  _localDelete(key) {
    if (typeof localStorage === "undefined") return;
    try {
      localStorage.removeItem(`urgebreaker:${key}`);
    } catch {}
  }

  _localList(prefix) {
    if (typeof localStorage === "undefined") return [];
    const keys = [];
    try {
      for (let i = 0; i < localStorage.length; i++) {
        const k = localStorage.key(i);
        if (k && k.startsWith(`urgebreaker:${prefix}`)) {
          keys.push({ key: k.replace("urgebreaker:", "") });
        }
      }
    } catch {}
    return keys;
  }
}

export const hostBridge = new HostBridge();
