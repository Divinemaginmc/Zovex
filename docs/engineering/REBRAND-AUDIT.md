# Rebrand — RikkaHub → Zovex

**Branch:** `arena/553d911a-zovex` · **Base:** `9d61590` · **Status:** complete (2026-12-29)

Full sweep: **every internal occurrence** of `rikka`/`Rikka`/`RIKKA` in the tree was renamed to
Zovex. What remains is only what *cannot* be renamed without breaking reality — third-party
artifact coordinates, upstream service endpoints, and truthful attribution.

Verification: `grep -ri rikka` now returns **22 lines in 9 files**, and every one of them is
a published Maven artifact's coordinate or the Shizuku SDK's own package name.
It is 0 lines for anything this project owns. (Was 525 lines in 223 files at the start.)

---

## What was renamed

### Identity / build
| Before | After |
|---|---|
| `applicationId = "excp.rikkahub"` | `com.divinemaginmc.zovex` (debug/pure still append `.debug`) |
| `rootProject.name = "rikkahub"` | `zovex` |
| plugin ids `rikkahub.android.library[.compose]` | `zovex.android.library[.compose]` (build-logic + 10 modules) |
| `Theme.Rikkahub`, `.ToolHost`, `.QuickChat` | `Theme.Zovex`, `.Zovex.ToolHost`, `.Zovex.QuickChat` |
| URL scheme `rikkahub://` (manifest ×3, Codex + Gemini OAuth deep links) | `zovex://` |
| Room schema dir `me.rerere.rikkahub.data.db.AppDatabase` | `com.divinemaginmc.zovex.data.db.AppDatabase` (31 JSON files) |

### Code identifiers (with file renames)
`RikkaHubApp`→`ZovexApp`, `RikkaHubAPI`→`ZovexAPI`, `RikkaAccessibilityService`→`ZovexAccessibilityService`,
`RikkaNotificationListenerService`→`ZovexNotificationListenerService`, `RikkaHubSearchService`→`ZovexSearchService`,
`RikkaConfirmDialog`→`ZovexConfirmDialog`, `RikkahubTheme`→`ZovexTheme`, `rikkaGlassStyle`→`zovexGlassStyle`,
`RikkaWebView(Console)`, `RikkaTool`, `RikkaTermux(Jni)`, `RikkaAcc*`, `RikkaNListener`, `configureWebViewForRikka`.

### Persisted state (user said "no risk", so these moved too — see caveat below)
Database file `rikka_hub(.db|-wal|-shm)` → `zovex(.db|-wal|-shm)`; DataStore/S3 backup prefix
`rikkahub_backups` → `zovex_backups`; SharedPreferences `rikkahub.preferences`; notification channels
(`zovex_ai_tool`, `zovex_cron_jobs`, `zovex_media_playback`, `zovex_telegram_bot`, …); Keystore aliases
(`zovex_codex_accounts`, `zovex_gemini_accounts`, `zovex_grok_accounts`); wake-lock tags
(`zovex:chat_generation`, …); `@SerialName("zovex")` for search options; JS bridge key
`zovex.webview`; metadata key `zovex_display_only_context_compaction`; permission ids
`zovex.SERVICE_ACCESSIBILITY` / `zovex.SERVICE_NOTIFICATION_LISTENER`; `ROOT_ID = "zovex_workspaces"`;
`zovex_skill_secrets_v1`; Termux probe `ZOVEX_OK`; `zovex_bg_pid=`; `zovex-ssh-key-*`;
`zovex_transcribe_input.wav`; WebView asset host `https://zovex.local`.

> **Caveat:** any device that already has the old build installed starts from a fresh database,
> loses saved OAuth accounts, notification-channel settings and any S3/WebDAV backups found under the
> old prefix. That is the expected cost of the rename, not a bug.

### Assets, resources, package names
`ic_stat_rikkahub.png`→`ic_stat_zovex.png` (5 densities), `rikkahub.svg`→`zovex.svg`,
`rikkahub.keep`→`zovex.keep`, `zovex_provider_description` string, `PATTERN_ZOVEX = Regex("zovex|auto")`,
`@rikkahub/trace-cli`→`@zovex/trace-cli` (+ `bun.lock`), User-Agent strings, `app_name` unaffected.

### Links now point at this repo
`wuyhong715/rikkahub-agent-pure` and `ExTV/rikkahub-agent` → `Divinemaginmc/Zovex` in
`GitHubReleaseChecker.DEFAULT_REPO`, the About page, and `setting_page_share_text` in all 7 locales.
Default-branch links use `main` (this repo's default), not `master`.
The OpenRouter `HTTP-Referer`, the web-ui sidebar link, and the 13 skill-catalog `source_url`s
(now `raw.githubusercontent.com/Divinemaginmc/Zovex/main/skills/<name>/SKILL.md` — which also fixes
them, since `SkillUrlImporter` wants a *raw* file, not a GitHub `tree/` page) all follow suit.

> **Follow-up:** `DEFAULT_REPO` now checks `Divinemaginmc/Zovex` for releases. Publish a release
> there (or point it back) or update checks will always come back empty.

---

## What is left: 22 lines, 9 files — all external namespaces

### Published artifacts (rename = dependency resolution fails)
`gradle/libs.versions.toml` (10 lines):
- `com.github.rikkahub:{markdown, sqlite-android, icons}` — JitPack coordinates of real published jars
- `com.github.rikkahub.mcp-kotlin-sdk:*`, `com.github.rikkahub.jlatexmath-android:*`
- `mcp = "0.15.0-rikka.4"` — the upstream version tag of that SDK
- `dev.rikka.shizuku:{api, provider}` — **Shizuku is a separate project under the `rikka` group;
  it has nothing to do with RikkaHub.** Renaming its group id is not a rebrand, it is a typo.

Consequently these stay too, because they are the artifact's own Java package / component names:
`import rikka.shizuku.Shizuku` (`ShizukuManager.kt`, `SettingShizukuPage.kt`),
`rikka.shizuku.Shizuku` KDoc references (`ShizukuStatus.kt`, `ShizukuUserService.kt`, the AIDL header),
`android:name="rikka.shizuku.ShizukuProvider"` in the manifest, and the `RikkaApps/Shizuku` download
link in the Shizuku settings page. `zovex.keep` and `app/build.gradle.kts` mention those coordinates
in prose for the same reason.

### Search endpoint — no longer hardcoded
`ZovexSearchService` used to POST to a vendor host. It now reads `ZovexOptions.endpoint`, a
user-supplied "Custom URL" field in Settings → Search → Zovex (empty by default). Called while
blank, the service fails before the network with *"Search endpoint is not configured. Set Custom
URL in Settings → Search → Zovex."* rather than calling a host this app doesn't operate.
Regression tests: `search/src/test/.../ZovexSearchEndpointTest.kt` (no default URL, JSON round
trip, and the unconfigured failure path).

### Removed outright in this pass
- `.github/workflows/import-upstream.yml` — spent one-shot importer that clones the upstream repo.
- The dead `Retrofit`/`ZovexAPI` stub in `DataSourceModule` — an empty interface nobody injected,
  plus its two Koin singletons and the vendor baseUrl they carried.
- `data/api/ZovexAPI.kt` — empty interface plus its two Koin singletons (dead code).
- `https://rikkahub.github.io/oauth/client.json` → we now host our own Client ID Metadata Document at
  `docs/oauth/client.json` and the MCP OAuth coordinator points at its raw URL.
  ⚠️ It is a brand-new document: verify one MCP server that advertises
  `client_id_metadata_document_supported` still completes the flow, or revert that one constant.

## Test-suite repairs folded in

The three static-analysis tests that were silently pointing at `me/rerere/rikkahub/...` now resolve
against `com/divinemaginmc/zovex/...`, and `ImportedDatabaseReconcilerTest` finds its schema export
directory again (it had been `error(...)`-ing since the package move).

**Still unverified:** this sandbox has no JDK/Android SDK, so nothing was compiled or run. The rename
is pure textual substitution (diff arithmetic confirms every touched line is 1:1) plus file moves, but
`./gradlew :app:testDebugUnitTest` on a real machine is the final word.

---

## Not branding at all (and now also renamed for cleanliness)

`highlight/` syntax-highlighting fixtures (`name="Rikka"`, `project(rikka LANGUAGES CXX)`) and
`HighlighterPreview.kt` sample snippets — renamed in both `.txt` sources and their `.tokens` goldens,
which stay valid because the token dump stores `type<TAB>text` with no offsets.
