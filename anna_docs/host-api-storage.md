## storage.* — per-App key-value state (APS)

*Host API · storage.**

Durable JSON key-value store backed by Anna Persistent Storage (APS) — Postgres rows under a per-(user, App) bucket with quotas, optimistic concurrency, TTLs, and metadata / tag annotations. Your bundle ships zero DB credentials and zero schema migrations.

**Auth chain.** Bundle calls `anna.storage.{get,set,delete,list}(...)` → postMessage → `POST /api/v1/anna-apps/runtime/rpc` with `X-Anna-App-Token` → `_h_aps_storage_*` handler in `src/services/anna_app_rpc_handlers/storage.py` → `StorageService.kv_*` → Postgres (`aps_entries`, row-locked with `SELECT FOR UPDATE`) + Redis Lua quota reserve. At startup `main.py` calls `anna_app_rpc_handlers.install()` which monkey-patches `_DISPATCH` so the APS handlers shadow the legacy `runtime_state` ones for `storage.get` / `storage.set` / `storage.delete` / `storage.list`.

**Two backends, one surface.** (a) **APS-backed (production)** is the canonical path — per-row etag (`W/"<gen>-<digest>"`), per-user byte / entry quota, `if_match` optimistic concurrency, `ttl_seconds`, `metadata` / `tags`, and the rich `StorageErrorCode` enum (`not_found`, `precondition_failed`, `invalid_path`, `value_too_large`, `quota_exceeded`, `forbidden_scope`, `not_granted`, `pending_upload`, `rate_limited`, `internal_error`). (b) **Legacy `runtime_state` (fallback)** lives in `anna-app-core/dispatcher.py` and keeps the whole bucket in `AnnaAppWindowSession.runtime_state` (single JSON column, hard cap **256 KiB** = `MAX_RUNTIME_STATE_BYTES`); it emits a `runtime_state_synced` event on every `set` / `delete` for cross-tab sync but does NOT support `if_match`, `metadata`, `tags`, or `ttl_seconds`. Apps that only ran against the legacy backend will silently lose live cross-window sync on the APS path — fall back to polling `storage.get` on focus.

**Access.** The methods themselves need no declaration. The default `scope=app, owner=self` bucket is always reachable; any other scope (`user`, `tool`, another owner's `app`) must be declared in the top-level manifest `storage.scopes` (`{scope: "r" | "w" | "rw"}` — legacy `aps.scope.<scope>.<read|write>` strings normalize to it). The gate `_check_storage_scope` rejects with `permission_denied` *before* the handler runs; cross-owner `scope=app` and `scope=tool` raise `not_implemented` today regardless of declaration.

**Key & value rules.** `key`: ≤ **1024 chars**, ≤ **128 chars per `/`-segment**, no leading `/`, no empty / `.` / `..` segments, no ASCII control / `\` / zero-width / bidi chars, no leading-or-trailing whitespace per segment — enforced by `validate_kv_key` in `storage_service.py`. `value`: any JSON-serialisable type (functions / BigInts / cycles rejected at `postMessage`); `null` is legal and round-trips — **always branch on `cur.exists`**, not `cur.value`, when distinguishing absent from stored-null. `etag` is opaque; treat as a black-box token.

- **storage.get** — Read a value by key. Returns `{value, etag, generation, exists: true}` on hit, `{value: null, exists: false}` on miss / expired / soft-deleted. `etag` feeds back into `set` / `delete` as `if_match` for optimistic concurrency.  `etag`

- **storage.set** — Upsert a JSON value. Supports `if_match` (optimistic concurrency), `metadata` / `tags` (round-trip on `list`), `ttl_seconds` (auto-expire 1 s..365 d). Returns `{etag, generation, size_bytes}`. Charges per-user byte / entry quota; legacy backend caps the whole bucket at 256 KiB and broadcasts `runtime_state_synced`.  `if_match` `ttl_seconds`

- **storage.list** — Page through keys under `prefix`. Returns metadata-only rows (`{key, etag, size_bytes, metadata, tags, updated_at}`) — no `value`. `limit` 1..1000 (default 100); `cursor` is opaque, not persistable across deploys.  `paginated`

- **storage.delete** — Soft-delete a key; quota bytes are reclaimed immediately. Accepts `if_match` (APS only). APS raises `not_found` on a missing key; the legacy backend silently no-ops.

---

## Detailed reference

### storage.get

*Host API method · iframe surface*

Read a per-(user, App, key) JSON value from Anna Persistent Storage (APS). Returns the stored value plus an `etag` / `generation` for optimistic-concurrency writes, or `{value: null, exists: false}` if the key is absent. Soft-deleted and TTL-expired rows look the same as missing.

**Signature**

```ts
anna.storage.get(args: {key: string, scope?: 'app'|'user'|'tool', owner?: string}, opts?: {timeoutMs?: number}) => Promise<{value: any, etag?: string, generation?: number, exists: boolean}>
```

**Direction:** Bundle (iframe) → Host RPC → APS (Postgres + R2)

**Parameters**

- `key` (string, required) — Path-style key under the resolved `(scope, owner)` bucket. Must pass APS path validation (≤ 1024 chars total, ≤ 128 chars per `/`-separated segment, no leading `/`, no `.` / `..` segments, no control / bidi / zero-width chars).
    - `HostRpcError("invalid_arg", "key required")` if missing / empty / non-string.
    - APS-backed handler additionally raises `invalid_path` from `validate_kv_key` when the key shape is illegal.
    - Keys are case-sensitive and not normalised — `foo/bar` and `Foo/bar` are different rows.
    - Use a stable prefix scheme (`notes/<id>`, `settings/preferences`) so `storage.list({prefix})` can page over related rows.
- `scope` ('user' | 'app' | 'tool', optional) — Visibility scope. `app` (default) reads the calling App's per-user bucket; `user` reads the user's cross-App bucket; `tool` is reserved (not yet exposed to iframes).
    - `invalid_arg` if not one of `user` / `app` / `tool`.
    - `storage.*` itself needs no declaration — every installed App may call it.
    - The default `(scope=app, owner=self)` bucket needs NO declaration. Only NON-default scopes/owners require the matching entry in the top-level manifest `storage.scopes` (`{user | app | tool: "r" | "w" | "rw"}`; legacy `aps.scope.<scope>.<read|write>` strings normalize to it).
    - Any non-default scope (e.g. `scope=user`) requires the manifest to declare `aps.scope.user.read` (or `aps.scope.admin`); the gate is enforced by `_check_storage_scope` *before* the handler runs.
    - `scope=tool` raises `not_implemented` today.
- `owner` (string | undefined, optional) — When `scope=app`, target a *different* App's bucket by slug. Defaults to `self` (calling App).
    - Cross-owner reads (`scope=app` + `owner != self`) require `aps.scope.app.read` *with* cross-owner support; the host implementation currently raises `not_implemented` for cross-app reads.
    - Ignored for `scope=user` (the user bucket is owner-less by design).

### storage.set

*Host API method · iframe surface*

Write a JSON value under the resolved `(scope, owner, key)`. Idempotent in shape — upserts an existing row or creates a new one — but charges per-user `bytes_used` and `entry_count` quota on every call. Supports If-Match optimistic concurrency, metadata / tag annotations, and TTL-based auto-expiry.

**Signature**

```ts
anna.storage.set(args: {key: string, value: any, scope?: 'app'|'user'|'tool', owner?: string, if_match?: string, metadata?: object, tags?: string[], ttl_seconds?: number}, opts?: {timeoutMs?: number}) => Promise<{etag: string, generation: number, size_bytes: number}>
```

**Direction:** Bundle (iframe) → Host RPC → APS (Postgres) → quota reserve

**Parameters**

- `key` (string, required) — Same shape as `storage.get` — see the validation rules there.
    - `invalid_arg` if missing / empty.
    - `invalid_path` from APS validator if illegal.
- `value` (any (JSON-serialisable), required) — Arbitrary JSON. Serialised via `json.dumps(default=str)` server-side so `datetime` / `Decimal` stringify automatically.
    - There is no bundle-side size validator: the SDK does NOT pre-check `value`. Oversize payloads surface as `value_too_large` (APS per-row cap) or `state_too_large` (legacy backend 256 KiB) on the return path.
    - Functions, BigInts, and cyclic references are rejected at `postMessage` (V8 structured clone) — you never see them server-side.
    - Storing `null` is legal and round-trips correctly; consumers must branch on `cur.exists` to distinguish stored-null from absent.
- `if_match` (string | undefined, optional) — Optimistic-concurrency token from a prior `get` / `set` / `list` row. Pass to guarantee the row hasn't been touched by someone else since you observed it.
    - `precondition_failed` if the token does not match the live row's `etag`, *including* when the row no longer exists (mirrors GCS / S3 If-Match semantics).
    - Concurrent first-insert races are also surfaced as `precondition_failed` — retry the read-modify-write loop and the second pass will hit the update branch.
    - Opaque; treat it as a black-box string. Format is `W/"<gen>-<digest>"` for the legacy backend and a payload hash for APS.
- `metadata` (object | undefined, optional) — Free-form annotation map. Not used for indexing; round-trips on `list`.
    - Stored as JSON in `aps_entries.entry_metadata`.
    - Ignored by the legacy runtime_state backend.
- `tags` (string[] | undefined, optional) — Up to 32 free-form labels. Round-trips on `list` for client-side filtering; APS does not index by tag.
    - Validated server-side by `KVSetRequest` (Pydantic) when used over the HTTP APS API; the iframe path forwards them verbatim.
    - Ignored by the legacy runtime_state backend.
- `ttl_seconds` (int | undefined, optional) — Auto-expire the row after N seconds (range 1..365 days). Expired rows look like 404 to `get` but bytes are reclaimed lazily by the GC sweep.
    - Use for short-lived caches (session id, oauth state) rather than re-implementing TTL with timestamps in `value`.
    - Bound is server-side: `KVSetRequest.ttl_seconds` is `ge=1, le=60*60*24*365`.
    - Ignored by the legacy runtime_state backend.
- `scope` ('user' | 'app' | 'tool', optional) — Same as `storage.get`. Non-default scopes need `aps.scope.<scope>.write` in the manifest.
    - Write action gate; `_check_storage_scope(manifest, 'set', args)` maps to `aps.scope.<scope>.write`.
    - Cross-owner writes (`scope=app`, `owner != self`) raise `not_implemented` today.
- `owner` (string | undefined, optional) — App slug to target (cross-app writes only). Defaults to the calling App.

### storage.delete

*Host API method · iframe surface*

Remove a key from the resolved `(scope, owner)` bucket. The row is soft-deleted (kept for forensic / restore tooling) but immediately disappears from `get` / `list` and its bytes are returned to the per-user quota.

**Signature**

```ts
anna.storage.delete(args: {key: string, scope?: 'app'|'user'|'tool', owner?: string, if_match?: string}, opts?: {timeoutMs?: number}) => Promise<{deleted: true}>
```

**Direction:** Bundle (iframe) → Host RPC → APS (soft-delete + quota release)

**Parameters**

- `key` (string, required) — Same validation as `storage.get`.
- `if_match` (string | undefined, optional) — Optimistic-concurrency token. Pass to guarantee you delete the exact row you observed (e.g. avoid clobbering a re-created entry under the same key).
    - `precondition_failed` if the etag does not match the live row.
    - Ignored by the legacy backend (which has no per-row etag).
- `scope` ('user' | 'app' | 'tool', optional) — Same gating as `storage.set` (`action='write'` → needs `aps.scope.<scope>.write`).
- `owner` (string | undefined, optional) — Cross-app delete target slug. Defaults to self.

### storage.list

*Host API method · iframe surface*

Enumerate keys in the resolved `(scope, owner)` bucket whose path starts with `prefix`. Returns metadata-only rows (no `value` — call `storage.get(key)` per item if you need the payload). Paginated by an opaque `cursor`.

**Signature**

```ts
anna.storage.list(args?: {prefix?: string, cursor?: string, limit?: number, scope?: 'app'|'user'|'tool', owner?: string}, opts?: {timeoutMs?: number}) => Promise<{items: Array<{key: string, etag: string, size_bytes: number, metadata: object|null, tags: string[]|null, updated_at: string|null}>, next_cursor: string|null}>
```

**Direction:** Bundle (iframe) → Host RPC → APS (prefix scan)

**Parameters**

- `prefix` (string, optional) — Path-prefix filter. Empty string lists the whole bucket.
    - May end with `/` (matches a directory-style prefix) and may include empty trailing segments (`a/` is legal).
    - Otherwise follows the same validation as `key` — `..` segments, control chars, and absolute paths are rejected with `invalid_path`.
    - Match is plain `startswith` — there is no glob, no regex, no SQL `LIKE` wildcard escaping required from the caller (the service does it internally).
- `cursor` (string | undefined, optional) — Opaque pagination cursor returned by a prior `list` call as `next_cursor`.
    - Encodes the last seen key (base64-ish); not stable across schema changes. Always re-paginate from the start when retrying.
    - Passing a stale cursor returns rows that sort after it — may legitimately yield zero items if the bucket was drained.
    - Legacy backend uses the raw key as the cursor (no encoding); APS encodes it.
- `limit` (int, optional) — Page size, 1..1000. Default 100.
    - `invalid_arg` if non-int.
    - Values ≤ 0 or > 1000 raise `invalid_arg` on the legacy backend; the APS backend clamps silently via `max(1, min(limit, LIST_MAX_LIMIT))`.
- `scope` ('user' | 'app' | 'tool', optional) — Non-default scopes need `aps.scope.<scope>.read`.
- `owner` (string | undefined, optional) — Cross-app listing target. Defaults to self.
