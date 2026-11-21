# Urge Breaker — Anna AI OS Edition

> Take back your time. One intentional moment at a time.

Urge Breaker for Anna AI OS is an AI-powered digital self-control companion that helps people understand recurring urges, interrupt mindless distraction patterns, and build intentional focus habits.

Built platform-natively for Anna AI OS, Urge Breaker conforms to **Manifest Schema 4**, uses the **Anna App SDK** (`AnnaAppRuntime`), provides drift-free monotonic session timing, progressive mindfulness reflections, real Anna LLM coaching, and durable per-user persistence via **Anna Persistent Storage (APS)**.

---

## Features

- **Drift-Free Monotonic Focus Sessions:** Uses `performance.now()` in active foreground runtime to ensure clock skews, NTP synchronization, and timezone shifts do not corrupt session duration.
- **Progressive Mindful Check-ins:** Prompts appear at 10m, 20m, 30m, 40m, 50m, 60m+ thresholds. Prompts are non-judgmental, progressively thought-provoking, trigger only once per threshold, and never count paused time.
- **AI Coach Core (`anna.llm.complete`):** Powered by the user's configured Anna LLM model. Analyzes triggers (boredom, fatigue, avoidance), generates actionable micro-commitments, creates interactive intervention action plans, and asks deep reflective questions.
- **Guided Mindful Breathing:** Built-in Box Breathing (4-4-4-4) and Calming 4-7-8 breathing guides with visual animated cadence.
- **Reflection Journal:** Full CRUD journal to track urges, triggers, and decisions (Resisted / Redirected / Gave In). Privacy-safe: zero automated transmission of journal content without user action.
- **Data-Driven Insights:** True statistics calculated directly from stored APS session history: focus time, average session length, urge resistance rate, and top distraction triggers.
- **Bundled Executa Tool:** Bundles `tool-urgebreaker-core` (Python via `uv`) allowing the Anna Assistant in chat to log urges and check focus status via `#urge-breaker`.
- **Accelerated Test Clock:** Includes 10x and 60x speed toggles in Settings so developers and reviewers can verify progressive check-in thresholds (10m in 10s at 60x) without altering production data integrity.

---

## Project Structure

```
├── app.json                      # Store listing metadata (slug, name, tagline, category)
├── manifest.json                 # Manifest schema 4 (UI views, bundled Executas, dev config)
├── bundle/                       # Sandboxed SPA frontend
│   ├── index.html                # Main application window
│   ├── app.js                    # Application coordinator & router
│   ├── style.css                 # Dark-mode design system (Charcoal & Chartreuse)
│   ├── assets/
│   │   └── icon.svg              # SVG branding icon
│   └── modules/
│       ├── host-bridge.js        # Anna SDK host adapter (storage, llm, tools, window)
│       ├── timer-engine.js       # Monotonic performance.now() focus timer
│       ├── checkin-manager.js    # Progressive reflection threshold engine
│       ├── breathing-exercise.js # Interactive breathing guide (Box & 4-7-8)
│       ├── ai-coach.js           # Anna LLM consultation & action plan parser
│       ├── storage-store.js      # APS persistence & analytics engine
│       └── views/
│           ├── home-view.js      # Dashboard & quick start
│           ├── focus-view.js     # Focus timer & active session interface
│           ├── coach-view.js     # AI coach conversation & interactive plan
│           ├── journal-view.js   # Reflection journal with search & filters
│           ├── insights-view.js  # Habit analytics & trigger distribution
│           └── settings-view.js  # Focus goals, background time toggle, test clock
├── executas/
│   └── urge-breaker/             # Python stdio Executa tool
│       ├── executa.json          # Executa registration ({ tool_id, type: "python" })
│       ├── pyproject.toml        # Astral uv configuration
│       └── urge_breaker_plugin.py# JSON-RPC 2.0 stdio plugin
├── tests/
│   └── run_tests.js              # Automated unit and timing verification test suite
└── ANNA_APP_GUIDE.md             # This guide
```

---

## Development & Verification Commands

### 1. Run Automated Test Suite
```bash
node tests/run_tests.js
```

### 2. Validate Manifest & Bundle (Strict Mode)
```bash
anna-app validate --strict
```

### 3. Run Local Development Harness
```bash
anna-app dev --slug urge-breaker --port 5180
```
Open `http://localhost:5180/` in your browser. The mock dashboard shell mounts the app inside an iframe, binds the local Executa plugin, and exposes the in-process dispatcher.

---

## Publishing to the Anna App Store

When ready to publish for Anna App Review:

1. **Verify Developer Authentication:**
   ```bash
   anna-app whoami
   ```
2. **Push Mutable Working Draft:**
   ```bash
   anna-app apps push
   ```
3. **Cut Immutable Version:**
   ```bash
   anna-app apps cut 1.0.0
   ```
4. **Submit for Review:**
   ```bash
   anna-app apps submit-review urge-breaker
   ```
5. **Release upon Admin Approval:**
   ```bash
   anna-app apps release 1.0.0
   ```
