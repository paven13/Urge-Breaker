## Anna App manifest fields

*Manifest · top-level*

Top-level keys on the App manifest (stored in `anna_app_versions.manifest`). Unknown keys are rejected.

- **schema** — Manifest schema version. Integer in [1, 4]; `4` is current. Schema 1–3 manifests are accepted at every ingest point and normalized to 4 (`permissions` dropped, `host_capabilities` `aps.scope.*` folded into `storage.scopes`, `ui.host_api` method lists dropped, `audio ∋ "session"` → `browser_permissions += microphone`, stray `host_api.tools` refs → `optional_executas`).  `int`

- **required_executas** — Executas the App needs. Each entry: `{ tool_id, version?, min_version? }`. `version="latest"` auto-freezes at publish time.  `ManifestExecutaRef[]`

- **optional_executas** — Executas the App can use if installed but does not require. Same shape as `required_executas`. Together with `required_executas` this is the only allow-list for `tools.invoke` from the bundle.  `ManifestExecutaRef[]`

- **tags** — Discovery hints; surfaced in App Store search & filters.  `string[]`

- **system_prompt_addendum** — Text injected into the system prompt when the App is active in a turn. Max 4000 chars.  `string`

- **user_message_prefix_template** — Optional template prepended to the user message when the App is #mentioned. Max 500 chars.  `string`

- **ui** — UI bundle section: bundle entry, views, the `credentials` / `agent.tools` capability declarations, `browser_permissions`, CSP overrides. See "UI manifest".  `UiManifestSection`

- **dev** — Local-harness-only config (fixtures, mocks, seed_storage, user_id). Stripped by `anna-app publish`; ignored by production dispatcher.  `AppDevConfig` `dev-only`

- **storage** — Cross-app data declaration: `{ scopes: { user | app | tool: "r" | "w" | "rw" } }`. Your own `scope=app` bucket needs no declaration; listed scopes are enforced by the iframe `storage.*` / `files.*` scope gate (`permission_denied` otherwise). Legacy `aps.scope.*` strings normalize to the same shape; `storage.kv` / `storage.files` (schema 3) are dropped on ingest.  `schema 3` `StorageManifestSection`
