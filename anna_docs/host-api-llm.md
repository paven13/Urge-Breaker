## llm.* — host LLM access

*Host API · llm.**

Borrow the host's **user-configured** LLM provider for stateless single-shot completions. Your bundle never sees an API key, never hard-codes a model name, and the request is billed against the user's existing quota — `modelPreferences` only nudges the selector between providers the user *actually enabled*.

**Path:** Bundle (postMessage) → `POST /api/v1/anna-apps/runtime/rpc` → `_h_llm_complete` (dispatcher) → `SqlAlchemyWindowStore.llm_complete` → `_decode_or_mint_complete` lazy-mints an `AnnaAppSession` (kind=`complete`) cached by `complete:{window_uuid}` → `app_llm_facade.complete` → `LLMProviderService.select_model_by_preferences` → LangChain `ChatOpenAI`.

**Access.** Available to every installed, enabled App — nothing to declare; `APP_NOT_GRANTED` only means not installed / disabled / no subscription.

**MCP-shaped.** Both request (`messages`, `maxTokens`, `temperature`, `modelPreferences`, `systemPrompt`, `stopSequences`) and response (`role`, `content:{type:'text', text}`, `model`, `stopReason`, `usage`, `_meta`) mirror MCP `sampling/createMessage` so the same payload works against MCP samplers too.

**Quota model.**
• Per-call cap `quota_caps.max_tokens_per_call` (default **4096**) — `maxTokens > cap` is **silently clamped down**; read back `usage.outputTokens` to detect.
• Pre-flight `check_quota_available` + post-call `check_and_consume_quota_with_redis` both raise `APP_QUOTA_EXCEEDED` (the latter raises *after* the model returns, dropping the response — never double-charges).
• `_meta.quotaConsumed` reports the actual debited amount (provider cost × `cost_multiplier`).

**Stateless.** No conversation state between calls. The lazy-minted `app_session_uuid` is reused server-side only for token caching, NOT for prompt history — callers MUST resend full `messages` every call. For multi-turn / tool-using workflows use `agent.*` instead.

**Non-streaming.** The `complete` response arrives in a single chunk after the provider finishes. For token-by-token UI use `llm.stream` (same request shape, async-iterable `RpcStream`; SDK ≥ 0.10.0 / dispatcher ≥ 0.12.0) or `agent.session.run` (LangGraph streaming over `rpc.stream`). SDK per-namespace timeout default is **180 000 ms**.

- **llm.complete** — MCP-shaped single-shot completion. `messages` required (array, non-empty). Effective output cap = `min(maxTokens ∥ model output cap, model output cap, 8192 sync ceiling)` — echoed in `_meta.maxTokens` (`{requested, effective, limitedBy}`); long outputs belong on `llm.stream` (SDK ≥ 0.17.0 auto-routes `maxTokens > 8192` over the streaming channel). Provider + model resolved server-side from `modelPreferences` and the user's preferences. Returns `{role, content:{type:'text', text}, model, stopReason:'endTurn'|'maxTokens'|'contentFilter'|'toolUse', usage:{inputTokens, outputTokens, totalTokens}, _meta:{provider, latencyMs, quotaConsumed, appSessionUuid, maxTokens}}`. Errors: `APP_NOT_GRANTED` (App not installed / disabled / no subscription), `APP_INVALID_REQUEST`, `APP_QUOTA_EXCEEDED` (worst-case precheck; data carries `requiredCu`/`remainingCu`/`requestedMaxTokens`), `APP_PROVIDER_ERROR`.  `MCP-shaped` `stateless` `non-streaming` `sync cap 8192`

- **llm.stream** — Streaming L1 completion (SDK ≥ 0.10.0 / dispatcher ≥ 0.12.0). Same request shape as `llm.complete` but returns an async-iterable stream: `{event:'model_token', text}` frames followed by a terminal `{event:'complete', role, content, model, stopReason, usage, _meta}` over the shared `rpc.stream` topic. Output ceiling 65 536 tokens (vs 8 192 sync); omitted `maxTokens` defaults to the model's own output cap (host ≥ 1.1.0-beta.200 — the worst-case precheck follows, so low-balance users should pass a smaller `maxTokens`); terminal frames with > ~48 KB accumulated text omit `content.text` (`_meta.textOmitted` + `_meta.textLength`) — accumulate the token frames. Nothing to declare; same quota model as `complete`. Old hosts return `-32601` — feature-detect and fall back to `llm.complete`.  `MCP-shaped` `streaming` `cap 65536`

- **llm.catalog** — Capability discovery: `{serviceType?: 'video_gen'|'image_gen'|'image_edit'|'tts'|'stt'}` → `{models:[{modelName, displayName, serviceTypes, isUserPreferred, capabilities, pricing}], quota:{remainingCU}}`. A service type with no routable model yields an empty list, never an error, so you can feature-detect and degrade. Prices are in CU; TTS entries carry `voices`/`defaultVoice`/`options`/`maxCharsPerCall`, video entries carry `duration`/`resolutions`/`aspectRatios`/`imageToVideo`/`audio`.

---

## Detailed reference

### llm.complete

*Host API method · iframe surface*

Stateless single-shot chat completion against the **user's chosen** LLM provider / model — your bundle never sees an API key, never hard-codes a model name, and the request is billed against the user's existing quota and provider routing. MCP-shaped: the request mirrors `sampling/createMessage` (`messages`, `maxTokens`, `temperature`, `modelPreferences`, `systemPrompt`, `stopSequences`, `thinking`) and the response mirrors the MCP result (`role`, `content: {type:'text', text}`, `model`, `stopReason`, `usage`).

**Signature**

```ts
anna.llm.complete(args: {messages: Array<{role:'user'|'assistant'|'system', content: string|object}>, maxTokens?: number, temperature?: number, modelPreferences?: {hints?: object, costPriority?: number, speedPriority?: number, intelligencePriority?: number}, systemPrompt?: string, stopSequences?: string[], metadata?: object, thinking?: boolean | {enabled?: boolean, effort?: string, budgetTokens?: number, includeReasoning?: boolean}}, opts?: {timeoutMs?: number}) => Promise<{role:'assistant', content:{type:'text', text:string}, model:string, stopReason:string, usage:{inputTokens:number, outputTokens:number, totalTokens:number, reasoningTokens?:number}, _meta?:{provider:string|null, latencyMs:number, quotaConsumed:number, appSessionUuid:string, thinking?: {requested: boolean|object|null, effective: {enabled: boolean, effort?: string, budgetTokens?: number}, applied: boolean, reason: string, warning?: string, reasoning?: string, reasoningTruncated?: boolean}}}>
```

**Direction:** Bundle (iframe) → Host RPC → app_llm_facade.complete → LangChain ChatOpenAI → provider

**Parameters**

- `messages` (Array<{role, content}>, required) — Ordered chat transcript to complete. `role` is `user` / `assistant` / `system`. `content` is a string, an MCP-shaped block, or an array of blocks. Supported blocks: `{type:'text', text}` and `{type:'image', data:'<raw base64 or data: URI>', mimeType:'image/png'}` (or `{type:'image', url:'https://...'}`). Text-only content is flattened into a LangChain `HumanMessage` / `AIMessage` / `SystemMessage` by `_assemble_lc_messages`; image blocks become OpenAI-style `image_url` content parts sent to the provider.
    - `APP_INVALID_REQUEST` if missing, non-array, or empty.
    - Order is preserved verbatim — caller is responsible for trimming context to the model's window.
    - **Image blocks**: `data` accepts raw base64 (with `mimeType`, default `image/png`) or a full `data:` URI; `url` accepts HTTP(S) and is SSRF-validated server-side. Max 20 MB per image; MIME must be one of `image/jpeg|png|gif|webp|bmp|svg+xml`.
    - Text and images may be mixed in one content array, or placed in separate consecutive `user` messages — both are supported.
    - Image blocks are only allowed in `user` messages; in `system` / `assistant` messages they raise `APP_INVALID_REQUEST`.
    - If the resolved model is not multimodal the call fails fast with `APP_MODEL_NOT_VISION_CAPABLE` (`-32019`) — pick a vision model via `modelPreferences.hints`. Images are never silently dropped.
    - Unknown block types (`{type:'audio'}` etc.) raise `APP_INVALID_REQUEST` — they are not silently ignored.
- `maxTokens` (number (int), optional) — Hard cap on output tokens. The effective cap is resolved per call as `min(maxTokens ∥ model output cap, model output cap, path ceiling)` — path ceiling is **8 192** for `llm.complete` (held-HTTP sync channel) and **65 536** for `llm.stream`. There is no per-app setting — caps are platform constants ∩ model capability.
    - `APP_INVALID_REQUEST` if `≤ 0`.
    - Clamping is visible: the response `_meta.maxTokens` echoes `{requested, effective, limitedBy: 'request'|'model'|'transport'}` (hosts < 1.1.0-beta.200 may also return `'default'`).
    - For outputs beyond 8 192 tokens use `llm.stream` (ceiling 65 536). With `@anna-ai/app-runtime` ≥ 0.17.0, `llm.complete` with `maxTokens > 8192` is automatically delivered over the streaming channel and resolves with the identical single-result shape.
    - Pre-flight quota check is worst-case: a call may be rejected with `APP_QUOTA_EXCEEDED` (429) when the balance cannot cover the *effective* cap — the error `data` carries `{requiredCu, remainingCu, requestedMaxTokens}` so the app can lower `maxTokens` and retry.
- `temperature` (number, optional) — Sampling temperature passed through to the provider. Default `0.7` when omitted.
- `modelPreferences` ({hints?, costPriority?, speedPriority?, intelligencePriority?}, optional) — Soft routing hints consumed by `LLMProviderService.select_model_by_preferences`. The user's own model preferences ALWAYS override — hints only break ties between providers the user actually enabled.
    - `hints` is an arbitrary dict (e.g. `{family: 'claude'}`); the selector pattern-matches against `LLMModel.metadata`.
    - Priorities are floats in `[0, 1]`; higher means "more important".
    - If no eligible model is available for the user, the call raises `APP_PROVIDER_ERROR` (`no eligible model available`).
- `systemPrompt` (string, optional) — Optional system prompt prepended as a `SystemMessage` before `messages`. Use this for app-specific persona / format instructions instead of injecting into `messages[0]`.
- `stopSequences` (string[], optional) — Forwarded as the provider's `stop` parameter. Caller must trim — the host does not validate length / count limits.
- `metadata` (object, optional) — Free-form caller-side tagging. NOT forwarded to the provider; reserved for future telemetry.
- `thinking` (boolean | {enabled?: boolean, effort?: 'minimal'|'low'|'medium'|'high'|'xhigh'|'max', budgetTokens?: number (int ≥ 1), includeReasoning?: boolean}, optional) — Thinking / reasoning control for reasoning-capable models (Qwen3, DeepSeek-R1, GPT-5.x, Claude extended thinking, Gemini 2.5+) — `@anna-ai/app-schema` ≥ 0.32.0, forum #454. `true` enables reasoning at the model's default level, `false` disables it (when the model allows), or pass an object: `enabled` (defaults to `true` when `effort` / `budgetTokens` is present), `effort` (mapped to the provider's native levels or, on DashScope, to a `thinking_budget`), `budgetTokens` (reasoning-token cap; wins over `effort` on providers where the two are mutually exclusive), `includeReasoning` (return the reasoning text). **Default when omitted is OFF** (when the model can disable it): programmatic callers pass small caps and want text / JSON, and reasoning tokens are invisible to them but billed and counted against `maxTokens`. The applied control is echoed in `_meta.thinking`.
    - `APP_INVALID_REQUEST` (400) if not a boolean / object, `effort` outside the six levels, `budgetTokens` not a positive integer, or unknown keys (messages: `thinking must be a boolean or an object`, `thinking.effort must be one of minimal, low, medium, high, xhigh, max`, `thinking.budgetTokens must be a positive integer`, `thinking has unsupported keys: …`).
    - **Reasoning tokens count inside `maxTokens`** on DashScope / Qwen — a small cap with thinking on can return an empty `content.text` with `stopReason: 'maxTokens'` after 40–50 s. Check `usage.reasoningTokens` and `_meta.thinking.warning`.
    - Models with **mandatory** reasoning cannot be disabled: the host leaves them untouched and reports `effective.enabled: true, reason: 'mandatory'`.
    - Older hosts ignore the field (dispatcher `additionalProperties: true`); feature-detect via `_meta.thinking` presence.

### llm.stream

*Host API method · iframe surface · streaming*

Streaming variant of `llm.complete` — same request shape, but the SDK returns an async-iterable `RpcStream`: `for await` yields `{event:'model_token', text}` incremental frames, and the final `{event:'complete', role, content, model, usage, _meta}` frame mirrors the `llm.complete` response exactly. Generation runs on the worker fleet (same single-producer dispatch as `agent.session.run`); frames arrive via the window's `rpc.stream` event channel and are reassembled by the SDK — your bundle just iterates.

**Signature**

```ts
anna.llm.stream(args: {messages: Array<{role, content}>, maxTokens?: number, temperature?: number, modelPreferences?: object, systemPrompt?: string, stopSequences?: string[], metadata?: object, thinking?: boolean | {enabled?: boolean, effort?: string, budgetTokens?: number, includeReasoning?: boolean}}, opts?: {timeoutMs?: number}) => RpcStream<{event:'model_token', text:string} | {event:'reasoning_token', text:string} | {event:'complete', role:'assistant', content:{type:'text',text:string}, model:string, usage:object, _meta?:object}>
```

**Direction:** Bundle (iframe) → Host RPC → worker-dispatched app_llm_facade.stream_completion → frames pushed back over `rpc.stream` events

**Parameters**

- `(all)` (—, optional) — Identical to `llm.complete`: `messages` (required; same text + image block support and vision gating), `maxTokens` (effective cap = `min(maxTokens ∥ 8192, model output cap, 65 536 stream ceiling)` — echoed in the terminal frame's `_meta.maxTokens`), `temperature`, `modelPreferences`, `systemPrompt`, `stopSequences`, `metadata`, `thinking` (same shape and same **off-by-default** policy; echoed in the terminal frame's `_meta.thinking`; `thinking.includeReasoning: true` additionally emits `reasoning_token` frames). See the `llm.complete` entry for full per-param semantics — the request travels the same validation path.
