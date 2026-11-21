## anna-app CLI commands

*CLI · anna-app*

The developer CLI — `anna-app`, published as `@anna-ai/cli`. It is the **supported, best-practice path** for everything a third-party developer does: scaffold projects, validate manifests, run an App or a single Executa **in isolation**, publish / version / release to any Anna Nexus host, and manage dev-mode auth. The CLI wraps the developer REST surface — drive your workflow through these commands, not the raw endpoints.

**Identity & namespacing.** Apps publish under your developer `@handle` as `@handle/slug` — set it once with `anna-app account set-handle`. The CLI caches server identity in `.anna/app.json` (apps) and `.anna/executa.json` (standalone executas) so re-publishes are idempotent.

**Working-draft vs version model.** `apps push` upserts a single mutable *working draft* (safe to run on every commit — no SemVer assigned, executa deps not frozen); `apps cut <version>` snapshots that draft into an immutable version; `apps release <version>` publishes a version live. `apps publish` is the one-shot 'mint a new immutable version' path. The bare `anna-app publish` auto-detects app vs executa from the cwd.

**Exit codes:** `0` success · `1` runtime error (e.g. an invoke returned an error envelope, or a missing PAT scope) · `2` launch / config problem (bad flags, no saved PAT). Most commands accept `--json` for machine-readable output and `--account <host>` to select a saved account.

### App workflow

- **anna-app init <dir>** — Scaffold a new Anna App project. `--slug` defaults to the dir basename; `--template minimal` (default) ships a working UI+manifest; `--force` overwrites a non-empty target.  `scaffold`

- **anna-app validate** — Run schema + UI static checks on `manifest.json` (and the matching `--bundle <dir>`); retired schema ≤ 3 fields produce warnings. `--strict` greps the bundle for `anna.<ns>.<method>` calls the Host API does not implement. Same validators the upload path runs server-side.  `ci-safe`

- **anna-app dev** — Run the App against an in-process harness (dispatcher + iframe + SSE relay). Auto-discovers executas under `<manifest-dir>/executas/`. Common flags: `--port` (5180), `--user-id` (1), `--bundle`, `--view`, `--matrix-nexus-root` (or `$ANNA_NEXUS_ROOT`), `--no-watch`, `--no-llm`, `--mock-llm <fixture>`, `--llm-account <host>`, `--llm-app-slug`, `--storage legacy|aps` (default `legacy` = in-memory `runtime_state`; `aps` = real nexus APS via `/api/v1/storage/*`, needs `anna-app login`). Repeatable `--executa 'dir=...,type=...'` overrides discovery.  `local harness`

- **anna-app fixture verify <file>** — Schema + invariant checks on a harness JSONL recording. `--json` emits machine-readable output.

- **anna-app fixture summarize <file>** — Human-readable digest of a harness recording (event counts, durations, sampling/storage calls).

- **anna-app fixture replay <file>** — Dry-run replay against the current manifest (Phase 6 MVP). `--manifest <path>` overrides the default `manifest.json`.

### `anna-app dev` — bundled executas

- **Discovery order under `<manifest-dir>/executas/<name>/`** — First match wins, stop: 1. `executa.json` (explicit; `tool_id` + `type` required — missing either skips the executa with only a startup warning) → 2. `pyproject.toml` (`type=python`, tool_id = first key of `[project.scripts]`) → 3. `package.json` (`type=node`, tool_id = `executa.tool_id` → first key of `bin` → `name`) → 4. `go.mod` **alone** errors out — `go.mod` has no script-name field, you must add `executa.json` → 5. `bin/<dirname>` executable (`type=binary`, tool_id = the subdirectory name). No match = silently skipped (so `executas/<skill>/SKILL.md`-only folders coexist with launchable plugins).

- **`executa.json` schema** — Required: `tool_id` (must match every reference in `manifest.json`/`bundle/`), `type` (`python`|`node`|`go`|`binary`). Optional: `command` (argv array; fully overrides type default, cwd = this subdirectory), `enabled` (default `true`; set `false` to exclude from auto-discovery), `_comment` (free-form annotation, ignored by CLI).

- **Per-`type` default `command`** — `python` → `["uv","run","--project",<dir>,<tool_id>]` (needs `uv` 0.1+; `<tool_id>` must be a `[project.scripts]` key). `node` → `["node", <entry>]` where entry = `bin[tool_id]` → `bin` (string) → `main` → `module` (needs Node 18+; harness does NOT run `npm install`). `go` → `["go","run","."]` (needs Go 1.21+; first launch compiles + caches). `binary` → `[<dir>/bin/<tool_id>]` if present, otherwise you MUST set `command`.

- **Duplicate `tool_id` dedup** — When two subdirectories declare the same `tool_id`, only the first registration is kept; the rest are skipped with `⚠ skipping executa <name>: tool_id "..." already provided by <other>`. This is the mechanism behind shipping multiple language flavours of the same plugin and toggling the active one via the `enabled` field in each `executa.json`.

- **`--executa dir=…,…` (App harness flag)** — Repeatable. Mix-and-match registrations for executas living **outside** `executas/`, or override the auto-detected `command` for one run. Spec syntax: comma-separated `key=value` (all keys lowercase). Keys: `dir=` (always required). With **only** `dir=`, the launcher auto-discovers the executa exactly like the `executas/` rules above. The moment you pass `type=` **or** `command=`, you must **also** pass `tool_id=` — the parser otherwise fails with `--executa spec missing tool_id=`. `command=` accepts a shell-split string or a JSON array (use the JSON form when args contain spaces). When `--executa` is used **at all**, it fully replaces auto-discovery for the run. `--executa dir=…` **bypasses `enabled: false`** — the explicit flag wins over the auto-discovery dedup gate.

- **End-to-end wiring** — CLI walks `executas/`, sends `{tool_id, project_dir, command}` triples to the Python bridge via JSON-RPC `executas.register`. Bridge (`anna_app_runtime_local.executa.ExecutaPool`) records each spec in `_specs[tool_id]` but does NOT spawn yet. On the first `anna.tools.invoke({tool_id, …})` from the bundle, the bridge lazy-spawns the subprocess (cwd = `project_dir`), opens stdio JSON-RPC, and forwards the call. Subsequent invocations reuse the same process; pool cleans up on harness shutdown.

### Standalone Executa workflow

- **anna-app executa init <dir>** — Scaffold a standalone Executa plugin. `--template python|node|go` (default: `python`). `--slug` defaults to the dir basename; `--tool-id` overrides the default `tool-dev-<slug>`. `--force` overwrites a non-empty target.  `python/node/go`

- **anna-app executa register** — Register a **harness** AnnaApp (`kind=executa`) so `executa dev`'s real-mode reverse RPCs (storage / agent / sampling / image / upload) can mint tokens for a local executa subprocess. `--tool-id` is required; `--slug` defaults to `executa-<tool_id>`; `--name` defaults to `<tool_id>`. Idempotent. Usually optional — real-mode `executa dev` auto-registers on first mint. Does **not** publish the executa itself (use `executa publish`).  `idempotent`

- **anna-app executa install** — Install a local-dev shim for an Executa under its minted `tool_id` so the Agent can pick it up via 'Rediscover Local' (for `distribution_type: local`). Resolves the id from `.anna/executa.json` unless `--tool-id` is given. Flags: `--dir`, `--bin-dir` (default `~/.anna/executa/bin`), `--force`, `--json`.  `local shim`

- **anna-app executa dev** — Run **one** Executa plugin in isolation — REPL (default), or one-shot via `--describe` / `--health` / `--invoke <tool> [--args <json>]`. Performs the full `initialize` + `describe` handshake and proxies every reverse-RPC family the protocol defines (sampling / agent / storage / image / upload); no Nexus host, no dashboard, no app bundle required.  `no host required`

### `executa dev` — reverse-RPC harness

- **Spec discovery — auto-detection & `--spec`** — When `--spec` is omitted, the runner inspects `--dir` (default: CWD) with the **same** parser `anna-app dev` uses for `<manifest-dir>/executas/`: 1. `executa.json` (explicit; `tool_id` + `type` required) → 2. `pyproject.toml` (Python; `uv run --project <dir> <tool_id>`, tool_id = first `[project.scripts]` key) → 3. `package.json` (Node; `node <entry>` where entry = `bin[tool_id]` → first `bin` → `main` → `module` — `npm run start` is **never** auto-run) → 4. `go.mod` **alone errors out** — a Go executa requires an explicit `executa.json` with `tool_id` and `type: "go"` (go.mod has no script-name field) → 5. `bin/<name>` (pre-built binary).

Force the launcher instead with `--spec 'tool_id=my-tool,type=node,command="node dist/server.js"'` — keys: `dir=`, `tool_id=`, `type=python|node|go|binary`, `command=` (shell-split string or JSON array).

- **Sampling — `sampling/createMessage`** — **off** · `--no-sampling` — hard-disable; plugin sees `sampling_disabled` (`-32008`) on every reverse call. This is **not** the implicit default: with no sampling flag at all the runner enters **real** mode whenever a saved account (PAT) is on disk (auto-registering a dev AnnaApp for the slug), and only falls back to disabled when there is no `--mock-sampling`, no `--app-slug`, and no usable account.

**mock** · `--mock-sampling <fixture.jsonl>` — canned replies from a JSONL fixture; offline-safe, no network, no nexus.

**real** · `--app-slug <slug>` — forward to nexus on behalf of a dev AnnaApp (requires prior `anna-app login`); `--sampling-account <host>` picks a non-default saved account.

**test** · `--sampling-unsupported-format` — simulate a model without `json_schema` support to exercise the `responseFormat` `onUnsupported` branches (`-32010` / downgrade) offline.  `off · mock · real`

- **Agent — `agent/session.*` + `agent/complete`** — **off** · `--no-agent` — hard-disable; plugin sees `agent_not_granted` (`-32041`). Same implicit-default rule as sampling: no agent flag + a saved PAT ⇒ **real** mode (auto-registers a dev AnnaApp); disabled only when there is no `--mock-agent`, no `--app-slug`, and no usable account.

**mock** · `--mock-agent <fixture.jsonl>` — canned `agent/*` replies; offline-safe.

**real** · `--app-slug <slug>` without `--no-agent` / `--mock-agent` — the runner mints `kind=agent` / `kind=complete` tokens via `POST /api/v1/anna-apps/dev/session/mint`, then forwards to `/copilot/app/agent` (SSE) and `/copilot/app/complete`; `--agent-account <host>` picks the saved account (falls back to `--sampling-account`, then current).

**Buffered SSE**: each `agent/*` SSE response is accumulated into the JSON-RPC `result` envelope; production cap is 4 096 frames — exceeding it raises `-32047 agent_run_too_large`.  `off · mock · real`

- **Storage — `storage/*` + `files/*`** — Four modes via one flag: **`--storage off`** — every call returns `storage_not_granted` (`-32021`). **`--storage memory`** (default) — in-process KV with full `if_match` + `ttl_seconds` semantics; `files/*` is unsupported and returns a 'use mock or real' error. **`--storage mock --mock-storage <fixture.jsonl>`** — canned `storage/*` + `files/*` replies. **`--storage real`** — mint a `storage_token` via `POST /api/v1/anna-apps/dev/storage/mint` and forward to `/api/v1/storage/*`; auto-registers the executa on first call (override slug with `--app-slug`).

Real-mode auth: `--storage-account <host>` picks a saved account (falls back to `--sampling-account`, then current); `--storage-scopes user,app,tool` (default all three) controls which scopes the minted token may write.  `off · memory · mock · real`

- **Image — `image/generate` + `image/edit`** — **off** · `--no-image` (default) — plugin sees `image_not_granted` (`-32101`).

**mock** · `--mock-image <fixture.jsonl>` — canned `image/generate` + `image/edit` replies; offline-safe.

**real** · `--app-slug <slug>` without `--no-image` / `--mock-image` — forward image calls to nexus on behalf of the dev AnnaApp; `--image-account <host>` picks the saved account (falls back to `--sampling-account`, then current).  `off · mock · real`

- **Upload — `host/uploadFile`** — **off** · `--no-upload` (default) — plugin sees `upload_not_granted` (`-32201`).

**mock** · `--mock-upload <fixture.jsonl>` — canned `host/uploadFile` replies; offline-safe.

**real** · `--app-slug <slug>` — forward `host/uploadFile` to nexus on behalf of the dev AnnaApp; `--upload-account <host>` picks the saved account (falls back to `--sampling-account`, then current).  `off · mock · real`

- **Execution modes — REPL & one-shot** — **Interactive REPL** (default, no one-shot flag) — prompt with `describe` / `health` / `invoke <tool> <json-args?>` / `quit`; each command prints the raw JSON-RPC `result`, plugin stderr is interleaved without garbling the prompt.

**One-shot** · `--describe` / `--health` — print the MANIFEST or health probe and exit; suited to CI smoke tests. · `--invoke <tool> --args <json>` — invoke a single tool, print the result envelope, exit; add `--json` for compact, banner-free machine-readable output.

### Auth & accounts

- **anna-app login** — Device-code flow against a nexus host. Saves a PAT to `~/.config/anna/credentials.json`. `--host <url>` is required; `--no-browser` skips the auto-open.

- **anna-app logout** — Remove a saved PAT entry. `--host <url>` for one account; `--all` removes every saved account.

- **anna-app whoami** — Show the current account (and any others). `--json` for machine-readable output.

- **anna-app account set-handle <handle>** — Set or rename your developer `@handle` — the namespace your apps publish under (`@handle/slug`). **Required before creating your first app.** `--host`, `--json`.  `namespace`

### App publish lifecycle

- **anna-app apps push** — Upsert the single mutable **working draft** (manifest + bundle). Safe on every commit — no SemVer, executa deps not frozen, idempotent on content hash. Flags: `--bump patch|minor|major`, `--no-write`, `--dry-run`, `--bundle-dir`, `--no-bundle`, `--executa-id <handle=id>` (repeatable), `--skip-executa-publish`, `--no-bundled-executas`, `--no-install-local`, `--if-match <revision>` (optimistic lock), `--profile <name>` (one-call override of the executa.json `distribution.profiles.active` — file on disk never mutated), `--account`, `--json`.  `working draft`

- **anna-app apps cut <version>** — Snapshot the working draft into an **immutable version** (freezes bundled-executa deps). `--changelog <text>`, `--slug`, `--cwd`, `--dry-run`, `--account`, `--json`.  `freeze`

- **anna-app apps release <version>** — Freeze & publish an existing remote version (go live). `--allow-create` runs `apps publish` first if the version isn't on the server yet. `--slug`, `--cwd`, `--dry-run`, `--account`, `--json`.  `go live`

- **anna-app apps publish** — One-shot: mint or update an immutable version directly from `manifest.json` in the cwd (recursively publishes bundled executas). `--bump`, `--no-write`, `--dry-run`, `--executa-id <handle=id>`, `--skip-executa-publish`, `--no-bundled-executas`, `--no-bundle`, `--bundle-dir`, `--profile <name>` (per-call distribution-profile override for bundled executas), `--account`, `--json`.  `mint version`

- **anna-app apps discard** — Drop the mutable working draft (leaves cut versions intact). `--slug`, `--cwd`, `--dry-run`, `--account`, `--json`.

- **anna-app apps submit-review [slug]** — Move an app into review (`DRAFT`/`REJECTED` → `PENDING_REVIEW`). Slug resolves from `.anna/app.json` when omitted. `--cwd`, `--account`, `--json`.

- **anna-app publish** — Auto-detect the cwd (`manifest.json` → app, `executa.json` → executa) and run the matching publish. `--bump`, `--dry-run`, `--publish` (executa: flip to PUBLIC), `--no-bundle`, `--bundle-dir`, `--account`, `--json`.  `auto-detect`

### App management & inspection

- **anna-app apps list** — List the Anna Apps you authored, with lifecycle status. `--account`, `--json`. (Replaces the old `apps:list`.)

- **anna-app apps status <slug>** — Show server-known state for one Anna App. `--account`, `--json`.

- **anna-app apps versions <slug>** — List all server versions of one Anna App. `--account`, `--json`.

- **anna-app apps sync-meta** — Push mutable store metadata (name / tagline / …) from the manifest. `--manifest`, `--cwd`, `--dry-run`, `--account`, `--json`.

- **anna-app apps rename-slug <new-slug>** — Rename an app's public slug — only allowed for `DRAFT`/`REJECTED`, never-published, zero-install apps. Updates local `app.json` + `.anna/app.json` on success. `--cwd`, `--manifest`, `--account`, `--json`.

### App destructive ops

- **anna-app apps unpublish <slug>** — Flip a `PUBLISHED` app back to `APPROVED` (private). Guarded by `--yes` + `--confirm <slug>`.  `destructive`

- **anna-app apps archive <slug>** — Archive an Anna App (hides it from end users; existing installs keep working). `--yes` + `--confirm <slug>`.  `destructive`

- **anna-app apps unarchive <slug>** — Restore an archived Anna App back to `APPROVED`. `--yes`.

- **anna-app apps delete <slug>** — Hard-delete an Anna App. Refused by the server if installs exist. `--yes` + `--confirm <slug>`.  `destructive`

### Executa publish lifecycle

- **anna-app executa publish** — Mint or update an Executa from `executa.json` in the cwd. `--bump`, `--no-write`, `--publish` (flip visibility to PUBLIC after freezing the version), `--dry-run`, `--profile <name>` (select a declared `distribution.profiles` entry for this call — e.g. keep `active: binary` pinned and push once with `--profile local`), `--account`, `--json`.  `mint version`

- **anna-app executa upload-binaries** — Push the local `binary_artifacts` declared in `executa.json` **directly to the platform CDN** — no public source URL needed, works for private repos. Hashes each artifact and validates the plan server-side first (`--dry-run` stops there). Identity from `.anna/executa.json` (minted by `executa publish` / `apps push`) or `--tool-id <id>`. `--oidc` mints the upload token from the **GitHub Actions OIDC id-token** instead of a PAT (zero long-term secrets; needs `permissions: id-token: write` + a registered trusted publisher; `--host <url>` required unless `ANNA_APP_HOST` is set). `--dir`, `--account`, `--json`.  `binary CDN` `--oidc`

- **anna-app executa trusted-publisher add** — Register a `{repository, workflow, environment?}` GitHub Actions identity allowed to publish binaries for this executa via OIDC (PyPI Trusted-Publishers model; pairs with `upload-binaries --oidc`). `--repository <owner/repo>` + `--workflow <file>` required, `--environment <name>` optional gate. `--dir`, `--tool-id`, `--account`, `--json`.  `zero-secret CI`

- **anna-app executa trusted-publisher list** — List the executa's registered trusted publishers. `--dir`, `--tool-id`, `--account`, `--json`.

- **anna-app executa trusted-publisher remove <publisher-id>** — Remove a trusted-publisher registration by id. `--dir`, `--tool-id`, `--account`, `--json`.

- **anna-app executa list** — List Executas owned by the current PAT. `--account`, `--json`.

- **anna-app executa status <ref>** — Show server-known state for one Executa (by slug or tool_id). `--account`, `--json`.

- **anna-app executa versions <ref>** — List immutable version snapshots for one Executa. `--account`, `--json`.

- **anna-app executa unpublish <slug>** — Flip an Executa's visibility back to private. `--yes` + `--confirm <slug>`.  `destructive`

- **anna-app executa yank <ref>** — Hard-delete one Executa version (`<slug>@<version>`). `--yes` + `--confirm <slug>`.  `destructive`

- **anna-app executa delete <slug>** — Hard-delete an Executa. `--yes` + `--confirm <slug>`.  `destructive`

- **anna-app executa cache-clear** — Delete the local `.anna/executa.json` identity cache — use after the server-side Executa was deleted/recreated or when switching host. Next `executa publish` re-mints via the idempotency key. `--cwd`.

### Tokens (PAT) & diagnostics

- **anna-app token list** — List the caller's PATs (most-recent first). `--include-revoked`, `--account`, `--json`.

- **anna-app token revoke <id>** — Revoke one of the caller's PATs by integer id. `--account`, `--json`.

- **anna-app token scopes** — Print the available PAT scope catalogue. `--account`, `--json`.

- **anna-app doctor** — Check the environment `anna-app dev` needs — `uv`, a Nexus checkout for contributor mode (auto-detected or `--matrix-nexus-root <path>` / `$ANNA_NEXUS_ROOT`), dev key. Exit code is non-zero if any required dep is missing.
