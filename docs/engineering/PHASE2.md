# Zovex Agent Pure Edition · Phase 2 Engineering (PHASE2)

> Started: 2026-10-02 ｜ Repo: `Divinemaginmc/Zovex` (public, AGPL-3.0)
> Phase 1 (T-01~T-12) fully complete and squash-merged; the only leftover = **T-03's stale prefix-cache conclusion retracted, pending fake-proxy retest**.

---

## 0. 30-second overview

- **Goal**: extend from "one all-in-one agent" to three execution strengths — "**All-in-one / Hybrid / One-parent-many-children**" — with a token ledger **accurate enough to enforce budgets**.
- **Not doing**: a mutually-exclusive mode enum (rejected); forcing the parent onto a thin tool surface (rejected); relaxing the recursion guard (**decision frozen** as D11, see §6 / P2-10 — awaiting a real chained requirement).
- **Approach**: **orthogonal knobs + three presets**; the foundation cards first collapse "tool-surface assembly" and "assistant resolution" into **single points**, everything else layers on top.
- **Cards**: Phase 2's 12 items + 1 closing sweep (P2-14) + 1 candidate closer (P2-15) + the acceptance-fix batch (P2-16~P2-22) + later cards (P2-23~P2-29); **all closed except the frozen P2-10** (see §4 / §6).
- **Order**: `P2-11 → P2-01 → P2-02 → P2-04 → P2-06 → P2-05 → P2-07 → P2-08 → P2-12 → P2-13 → P2-14 (closing sweep ✅ `f518a65d`) → P2-15 (§9.2 #7 envelope ✅ `e394e221`) → P2-16~P2-22 (ACCEPT-FIX ✅) → P2-23~P2-25 (D7/D10 ✅) → P2-26 (D6 remainder ✅) → P2-27 (D3 ✅) → P2-28 (D4 grouping half ✅) → P2-29 (D5 residue ✅) → (optional · frozen) P2-10`
  (doing P2-11 first had a bonus: it closed out Phase-1 T-03's fake-proxy retest tail along the way.)
- ★ **Status (2026-10-04 · after P2-29)**: **Phase 2 fully closed** — the twelve items + ACCEPT-FIX's 7 cards + D7/D10/D6/D3 + **D4 (grouping half) / D5 (the `mcp_update` residue)** all merged, CI green; **master = `695778a3`, 50 PRs all merged, 0 open PRs / 0 open issues**. Remaining = the **product pool** (D2 workspace / D13 backup-migration / D6 realtime stats / whether D4 gets a further "dedicated page") + the "**35 conversations vs the Statistics page's total of 1**" question; P2-10 stays **frozen** until triggered.

---

## 1. Red lines (Phase 1's, plus Phase 2 additions)

1. New features **default off**; with the switch off, behavior is **byte-identical** (default path = today's SOLO/All-in-one path).
2. **Prefer new files**; touch `ChatService.kt` / `GenerationLoop.kt` as little as possible.
3. Never invent APIs: `grep` the real signatures before changing anything.
4. One branch, one PR per card; done only when **CI is fully green + unit tests pass**.
5. AGPL-3.0 open source.
6. ★ New: **the ledger stores metadata only** (tokens / cost / ids), **never message content**.
7. ★ New: **unknown ≠ 0** (fields the provider did not report stay `null`; never counted as 0 in statistics).
8. ★ New: a budget overrun returns a **structured envelope** (model-readable), never a silent failure.

---

## 2. Settled decisions (DECISIONS)

| # | Decision | Source |
|---|---|---|
| D1 | No mutually-exclusive mode enum; use **orthogonal knobs + three presets** | user rejected P2-03 |
| D2 | Knobs: parent tool surface / whether to dispatch at all / child source (roster · dynamic creation) / orchestration budget / keep-alive | design |
| D3 | Three presets = all-in-one end-to-end / partial dispatch / one-parent-many-children concurrent, **mixable** | user |
| D4 | Experts **persist and are reusable** + **their own namespace** (workspace/memory) | user |
| D5 | The two "expert" concepts **merge**: `SubAgentProfile` (DataStore) migrates into the Room expert library | this round |
| D6 | Experts use a **new entity `AgentDefinition`** (an assistant subset) + a "definition → synthesized Assistant" adapter | this round |
| D7 | Permissions: `subagent_create/update/delete` **need approval**; **using** an existing expert is **approval-free** | this round |
| D8 | Budget: per-orchestration token ceiling **default empty = unlimited**; preset concurrency 3 / children ≤8; each child's `max_trips`·`timeout` unchanged | this round |
| D9 | Namespace: `/workspace/agents/<slug>/`; expert cold memory = `memory/` under that directory (reusing T-06's `coldMemoryDir` field) | this round |
| D10 | Parent writes to the expert library go into `agent_runs` (`kind=agent_def_write`) + a UI change history | this round |
| D11 | Recursion guard **untouched** (one level, all orchestration brokered through the parent); P2-10 waits for a real chained requirement | this round |
| D12 | Price table: `Settings → Model providers → Price table` (per model, with peak/off-peak) + an **agent injection entry** (ALWAYS_ASK + audit + whole-table versioned replacement) | this round |
| D13 | Cost is **frozen at write time** into `UsageRecord` (stores `priceVersionId` + `costMicro`) + a "recalculate at current prices" button | this round |
| D14 | Export: metadata CSV detail + JSON summary, written to `/workspace/exports/`, with `since` deltas | this round |
| D15 | Daily cap **deferred**, not in this phase | user |

---

## 3. Current-state verification (the basis for starting work)

### 3.1 The six tool-surface assembly points (P2-01's collapse list)

| # | Location | Path |
|---|---|---|
| 1 | `WorkflowEngine.kt:224` | workflow action path |
| 2 | `CronJobWorker.kt:368` | cron path |
| 3 | `ChatService.kt:1065` | fast-path router |
| 4 | `ChatService.kt:1562` | rerun |
| 5 | `ChatService.kt:1854` | regular conversation |
| 6 | `ChatToolFactory.kt:63` | tool factory |

⇒ Any tool-surface semantic change meant touching 6 places, or **path drift**. P2-01 collapses them into **one `resolveToolSurface(...)`**.

### 3.2 Existing single sources of truth (reusable; do not rebuild)

- `LocalTools.getTools()`'s **single closing point at the end**: `tools.map { if (ToolApprovalDefaults.requiresApproval(it.name)) it.copy(needsApproval = { true }) else it }` — **the natural hook for per-tool filtering, effective in one place** (where P2-02 lands).
- `ToolApprovalDefaults`: a flat tool-name registry, `ALWAYS_ASK` with 132 entries, **per-tool keys are the tool names directly**.
- `LocalToolOption`: 52 groups (`@SerialName` string keys, 55 `options.contains` branches), already with `LenientLocalToolListSerializer` (the backup-compat precedent).
- MCP is already per-assistant: `Assistant.mcpServers: Set<Uuid>` (`McpPicker.kt`); assistants default to `localTools = listOf(LocalToolOption.TimeInfo)`.
- `"Can dispatch children" is already a standalone switch`: gated at `LocalTools.kt:946` by `LocalToolOption.SubAgents`; UI at `AssistantLocalToolPage.kt:905`.
  ⇒ **"Full tool surface + dispatch" (the Hybrid preset) was available with zero code even then.**

### 3.3 Sub-agent status quo

- `SubAgentEngine.kt:426`: `Conversation.ofId(id = Uuid.random(), assistantId = parentAsstUuid, …)`
  ⇒ the sub-session **reuses the parent assistant**, inheriting the parent's **full tool surface** + memory/compaction policy.
- `SubAgentProfile` (`SubAgentRun.kt:199`): at the time **only model + system prompt** (the prompt is prepended to the task text).
- Sub-run usage fields: `SubAgentRun.kt:34/35` `tokensIn` / `tokensOut` (default 0).
- **Recursion guard**: `SubAgentEngine.dispatch` comment says verbatim "…**v1 does not allow nested sub-agents.**"
- Concurrency: a global cap + `Assistant.maxConcurrentSubAgents` (default 3, `coerceIn` at `:361`); `run_in_background=true` can genuinely fan out in parallel.
- ★ **G1: the expert roster is a real gap**: the `agent` parameter description at `SubAgentTools.kt:103` is a **hardcoded static string** that **does not list profiles** ⇒ the parent only learns the legal names when a **dispatch fails**.

### 3.4 The unified run ledger (Phase 24, already exists)

- Package `data/agentrun/`: `AgentRun.kt` (`id` / `kind` / `domainId` / `parentRunId: String?` / `status`), `AgentRunRepository`, `AgentRunDao`, `AgentRunBootRecovery`.
- `AgentRunBootRecovery`: cross-pillar startup sweep (covering the five autonomous paths), flipping rows not updated within `AgentRunDefaults.STRANDED_THRESHOLD_MS` to `AgentRunStatus.process_lost`, sending **one aggregated notification**, best-effort, never throwing.
- ⇒ **Process killed = long tasks lost, recorded but not resumed** (the motivation for P2-08 keep-alive).

### 3.5 ★ Token status quo (where P2-11 lands, newly verified this round)

- **The AI core lives in the separate `ai/` module** (not the app module).
- `ai/src/main/java/com/divinemaginmc/ai/core/Usage.kt` →
  ```kotlin
  data class TokenUsage(promptTokens=0, completionTokens=0, cachedTokens=0, totalTokens=0, cost: Double? = null)
  fun TokenUsage?.merge(other: TokenUsage): TokenUsage   // ★ semantics have traps, see below
  ```
- **Capture/aggregation points**:
  - provider stream decoders emit `StreamChunk.Usage` (`ChatCompletionsStreamDecoder.kt:80` parses `payload["usage"]`; `GoogleStreamDecoder.kt:50`)
  - **turn aggregation point** = `ai/src/main/java/com/divinemaginmc/ai/ui/StreamChunkHandler.kt:338` → `usage = last().usage.merge(result.usage ?: TokenUsage())`
- **Existing unit tests**: `ai/src/test/.../ChatCompletionsUsageParsingTest.kt`, `ai/src/test/.../UsageTest.kt` ⇒ **P2-11 has ready-made test landing spots**.
- Persistence: `ui/.../message/ChatMessageNerdLine.kt:73-78` renders the footer; `MessageNodeDAO.kt:59` `cachedTokens: Long = 0`.
- The Statistics page **already exists**: `ui/pages/stats/StatsPage.kt` / `StatsVM.kt` (with `totalCachedTokens`, `stats_page_cache_hit_rate`).
- Estimation side: `ContextBudgetPlanner` (prefers the last real usage, estimates only when missing — good design); `CompactionTools.kt:18`'s comment says outright that `compact_context`'s numbers are **not provider-reported usage**.

### 3.6 ★ The four located accuracy defects (what P2-11 fixes)

| # | Defect | Evidence |
|---|---|---|
| A1 | **`merge()` semantics**: `totalTokens = prompt + completion` (ignores the provider-reported total); `cachedTokens` **overwrites** rather than accumulates; only `>0` is adopted ⇒ "not reported" and "0" are indistinguishable | `ai/core/Usage.kt` |
| A2 | **`cachedTokens = 0` is ambiguous**: not-reported = 0 = a real miss ⇒ pollutes the hit-rate average | `Usage.kt` + `MessageNodeDAO.kt:59` |
| A3 | **Attribution granularity = one assistant message = the last API call** | `ChatMessageNerdLine.kt:78` |
| A4 | **No purpose classification**: main turn / tool continuation / compaction / title / suggestion / memory extraction / sub-agent / cron / workflow all mixed (and auxiliary calls are **probably not recorded at all**) | `StreamChunkHandler` has no purpose parameter |

---

## 4. Cards

> Format: **Goal / Status / Landing spots / Red lines / Acceptance / Unit tests**

### P2-11 Ledger capture layer (★ the first card)

- **Goal**: one API round trip → one `UsageRecord`; every path covered; unknown ≠ 0; cost frozen.
- **Status**: §3.5 / §3.6.
- **Landing spots**:
  1. `ai/core/Usage.kt`: `cachedTokens: Int?`, new `missTokens`/`reasoningTokens`; **fix `merge()`** (provider semantics; prefer the provider's total).
  2. `ai/ui/StreamChunkHandler.kt`: a new optional `purpose` parameter (**default keeps old paths unchanged**), reported at a **single point** beside the aggregation point.
  3. New `app/.../data/usage/`: `UsageRecord.kt` / `UsageRecordDao.kt` / `UsageRecordRepository.kt` (new Room table, indexes on `ts` / `parentRunId` / `assistantId`).
  4. Price table: `Settings → Model providers → Price table` (DataStore, per model + peak/off-peak), `priceVersionId` + `costMicro` frozen; the **agent injection tool** goes into `ALWAYS_ASK` + audit + whole-table replacement.
  5. Export: `/workspace/exports/token-ledger-<date>.csv|json`.
- **Red lines**: metadata only; unreported fields `null`; default path unchanged (new parameters have defaults).
- **Acceptance**: run one real conversation → N rows appear (N = the actual round-trip count); `compact_context`'s estimate is **never treated as real usage**; the export file is readable.
- **Unit tests**: extend `UsageTest.kt` (merge semantics + null semantics); new `UsageRecordDaoTest`.
- ★ **Bonus**: this ledger doubles as the **T-03 fake-proxy retest**'s evidence source (one retest, two uses).

### P2-01 Two single points (pure refactor, zero behavior change)

- **Goal**: ① tool-surface assembly 6 → 1; ② assistant resolution many → 1.
- **Status**: §3.1 (six points); assistant resolution scattered across `settings.getAssistantById(cid)` call sites.
- **Landing spots**: new `data/ai/ToolSurfaceResolver.kt` (the only assembly) + `data/ai/AssistantResolver.kt` (the only resolution, ready for "expert definition → synthesized Assistant").
- **Red lines**: **zero behavior change** (refactor first, capability later); run unit tests after each change.
- **Acceptance**: `grep` proves all 6 call sites go through the single point; the whole test suite is green.
- **Unit tests**: new `ToolSurfaceResolverTest` (equivalence across the six call scenarios).
- ★ **The assistant-resolution single point is the prerequisite for P2-04/P2-06** (expert definitions must be resolvable into an "Assistant" for the engine).

### P2-02 Per-tool switches

- **Goal**: `Assistant.disabledLocalTools: Set<String>` (**default empty = today's behavior**).
- **Landing spots**: the **single closing point at the end of `LocalTools.getTools()`** (§3.2) → filter `disabledLocalTools`; UI toggles per tool inside `AssistantLocalToolPage`.
- **Red line**: with an empty set, byte-identical.
- **Acceptance**: turn a tool off → the model can no longer see it (`tool_not_found`); re-enable to restore.
- **Unit tests**: `LocalToolsFilterTest`.

### P2-04 Sub-agent independent tool library + T-09 semantics upgrade

- **Goal**: `SubAgentProfile`/`AgentDefinition` carries **its own tool surface** (possibly including local tools and MCP the parent has off) ⇒ upgrade from "child ⊆ parent" to a "**headless safety floor**".
- **Status**: `SubAgentEngine.kt:426` — the sub-session = the parent assistant ⇒ surface = parent surface (fixed in one place in `ChatService.kt`).
- **Landing spots**: `SubAgentEngine` resolves "the assistant/definition the child should use" rather than the parent assistant; the freeze logic becomes a **per-tool floor judgment** (per-call-confirm + privacy + UI-bound tools = nothing may run unattended).
- **Red line**: with no independent surface configured, **behavior = today**.
- **Acceptance**: the sub-agent can use tools the parent has off; frozen-class tools are always refused (readable envelope).
- **Unit tests**: `SubAgentSurfaceTest`.

### P2-06 Expert definitions (Room + tools + UI)

- **Goal**: `AgentDefinition` (name/description/system prompt/model/tool surface/MCP/skills/namespace/budget) persisted + `subagent_create/update/list/delete` + an expert library UI.
- **Landing spots**: new table + DAO; tools into `ALWAYS_ASK` (writes leave an audit trail, D10); namespace `D9`; migrate `SubAgentProfile` (D5).
- **Red lines**: zero impact while no expert is used; **never write content into the ledger**.
- **Acceptance**: the parent creates an expert → visible in the list → dispatch succeeds; it survives a restart.
- **Unit tests**: `AgentDefinitionDaoTest` + migration tests.

### P2-05 Tool palette (reviving the T-03 mechanism)

- **Goal**: wire up `ToolCatalogSource.LOCAL` (unused in production until now) so experts can be configured by searching/browsing tools.
- **Landing spots**: `ToolCatalog.kt` LOCAL source + the `ChatService.kt:1924` bypass; expert config UI.
- **Red line**: **do not change** the default conversation path's catalog behavior.
- **Acceptance**: the palette lists the local tool directory with `source=LOCAL`.

### P2-07 Budget settings

- **Goal**: a per-orchestration token ceiling (**default empty = unlimited**) + concurrency/children (3/≤8).
- **Landing spots**: assistant-level settings + expert-level override; reads = `UsageRecord` summed by `parentRunId`.
- **Acceptance**: settings persist; P2-13 can read the over-limit.

### P2-08 Keep-alive (FGS during orchestration)

- **Goal**: run a foreground service while a child run is active; withdraw it when the orchestration ends.
- **Status**: `AgentRunBootRecovery` can only "record, not resume" (§3.4).
- **Red line**: **no service when there is no active run** (it must not become resident).
- **Acceptance**: screen lock/backgrounding during the orchestration does not interrupt; the notification disappears at the end.

### P2-12 Ledger attribution and display

- **Goal**: a turn view (**this turn's N calls / input X / cache hits Y, expandable per call**) + an orchestration tree (parent→child) + StatsPage extended by assistant/day/purpose/model; **estimates vs real values explicitly labeled**.
- **Landing spots**: `ChatMessageNerdLine.kt` (footer upgrade), `StatsPage/StatsVM` (extensions), a new orchestration-tree page.
- **Acceptance**: one turn with tools displays every call; `compact_context`'s estimate is labeled as an estimate.
- ★ **Recon found F1 (blocking) ⇒ split into 4 sub-cards** (semantics all A, 2026-10-03):
  - **P2-12a capture completion** (✅ merged): streaming calls previously **never entered the ledger at all** (the decorator only overrode `generateText`, while the main turn defaults to `streamOutput=true` and goes through `streamText`) ⇒ without the fix the turn view is permanently empty for real conversations. See the completion record below.
  - **P2-12b turn view** (✅ merged): footer upgrade + expandable per-call + estimate vs real labeling. See below.
  - **P2-12c StatsPage extension** (by assistant/day/purpose/model) (✅ merged). See below.
  - **P2-12d orchestration-tree page** (parent→child; entry hangs off the **Statistics page**) (✅ merged).
  - **Attribution key semantics = a time window (revised after 12b's recon)**: the window = `[this node's currentMessage.createdAt, next node's currentMessage.createdAt)` (the last node's window is open-ended), excluding purposes `TITLE` / `SUGGESTION`. ★ The original semantics — "`[createdAt, finishedAt]` naturally falls in-window" — do **not** hold for streaming: a streaming record lands in the DB **after** the `Finish` block stamps `finishedAt` (a window closed there would miss the entire default streaming path), and the title/suggestion `launchAuxJob`s fired by `ChatService` after the turn also land in that span. Hence the window closes at the next node + purpose filtering. Zero schema / zero UIMessage changes.

### P2-13 Budget enforcement and usage feedback

- **Goal**: check the sum before dispatch → refuse dispatch when over (**structured envelope**); when the child finishes, feed a **usage summary back into the parent's tool result**.
- **Landing spots**: `SubAgentTools` / `SubAgentEngine`.
- **Red line**: zero impact with no budget configured.
- **Acceptance**: set a small ceiling → the second dispatch is refused and the model can understand why.
- ✅ **Merged** (2026-10-03, PR **#34** / squash `217df6b7`). Semantics (user ask_user, all A):
  ① used = conversation-level accumulation (`usage_records.parent_run_id = the parent conversation id`, reusing `tokensForParentRun`, **zero DAO changes**);
  ② the envelope reuses `error` + `detail` (`budget_exceeded`, same shape as the existing rate-limit envelopes);
  ③ feedback fields = `tokens_in` / `tokens_out` (backfilling the dead fields) + `calls`;
  ④ background runs' wake-up messages also carry a one-line usage summary. See the completion record at the end.

### P2-14 Leftover-list sweep (code items)

- **Goal**: clear the four §9 items that can be closed **on the code side** (the rest are device tests, counted separately).
- **Landing spots**: `SubAgentEngine` (14a cancel-race fallback / 14c gate explicitness), `SubAgentTools` + a new `SubAgentRunEncoder` (14b), `OrchestrationTree` + `StatsVM` / `StatsPage` (14d).
- **Red lines**: zero impact with no budget configured; no DAO changes (ledger test doubles untouched); `OrchestrationBudget` itself untouched.
- **Acceptance**: cancel races no longer leave non-terminal registry entries; `subagent_list` and `subagent_get` usage fields agree; dispatches with a ceiling but no conversation root leave a warn; the Statistics page's orchestration tree shows "used / budget / remaining".
- ✅ **Merged** (2026-10-03, PR **#35** / squash `f518a65d`). See the completion record at the end.

### P2-15 §9.2 #7 second half — remaining budget in the dispatch envelope (candidate closer)

- **Goal**: let the **parent model** read the orchestration budget's **remaining headroom** in every dispatch envelope, so it can self-throttle early (previously it could only learn from the refusal after hitting the wall).
- **Landing spots**: `SubAgentEngine` (`checkOrchestrationBudget` returns `BudgetGate(refusal, remaining)`; `DispatchResult.Ok` gains `budgetRemaining`), `SubAgentTools` (hands headroom to the encoder), `SubAgentRunEncoder` (`encodeRun` gains an optional parameter + conditional key).
- **Semantics**: `remaining = ceiling − spent at dispatch time`, **this run not yet counted** (consistent with the gate's pre-flight contract D8); **no ceiling ⇒ no key** (byte-identical); `0` is still reported.
- **Not closed**: the refusal envelope (remaining is always 0 there), `subagent_get` / `subagent_list` (the registry has no ceiling).
- **Acceptance**: with no budget configured the dispatch envelope is byte-identical to P2-14's; with a ceiling, the dispatch response body contains `budget_remaining` equal to "ceiling − spent".
- ✅ **Merged** (2026-10-03, PR **#36** / squash `e394e221`). See the completion record at the end.

### P2-10 (optional, **decision frozen**) relaxing the recursion guard

- A depth cap + per-level budget, only if "experts chaining handoffs" is needed. **Not this phase** (D11).
- ★ **2026-10-03 re-review conclusion: no current need ⇒ frozen as a "trigger-ready item"** (not a leftover defect; not in the closing list).
  - Basis: all three presets (All-in-one / Hybrid / One-parent-many-children) are **one-level structures**; §3.2 verified "full tool surface + dispatch" works with zero code, and the parent **dispatching twice serially** substitutes for nesting.
  - The cost was underestimated: it is not just a `depth` parameter — it would force redoing **budget attribution** (P2-13's conversation-level accumulation), **cancel propagation** (`executionJob` carries one level), **concurrency caps** (flat counting), and **ledger attribution** (`parentRunId` chain→tree), precisely on top of §9.2's known limitations.
  - **Trigger conditions** (open a card only when one holds): ① device tests all pass and real usage repeatedly demands "the parent must subcontract what it cannot do itself"; ② P2-13's budget gate and ledger attribution are device-verified stable.

---

## 5. Dependency graph

```
P2-11(ledger) ─┬─────────────→ P2-12(display) ──→ P2-13(enforcement)
               └→ (bonus) T-03 fake-proxy retest
P2-01(two single points) ─┬→ P2-02(per-tool switches)
               ├→ P2-04(independent child surface)  ← needs P2-01's "assistant-resolution single point"
               └→ P2-06(expert definitions)  ← needs P2-01's "assistant-resolution single point"
P2-06 → P2-07(budget) → P2-08(keep-alive)
P2-05(palette) serves P2-06's UI
```

---

## 6. Open items (deferred, not this phase)

> ★ The complete leftover list after Phase-2 closure (device acceptance / known limitations / code-review questions) is **§9**.

1. Daily cap (D15, deferred).
2. Recursion-guard relaxation / expert chaining — ★ **frozen (D11, re-reviewed 2026-10-03)**, awaiting its trigger; see §4's P2-10 section.
3. "Per-conversation temporary preset override" (not doing).
4. T-02 failure-path tests.
5. skill-tester / external-automation path tests (accounted by "same choke point").

---

## 7. Key paths quick reference

- Repo: `Divinemaginmc/Zovex`; master = `f518a65deabb0666d35412127cee1e9ef8b418c3` (after P2-14 merged)
- Container working copy: `/tmp/pure-t01` (`/workspace/vps.sh 'cd /tmp/pure-t01 && …'`)
- Modules: `app/` (UI · services · data) + **`ai/` (the AI core: providers / StreamingChunk / Usage)**
- Phase-1 docs: `/workspace/zovex-pure/` (HANDOFF.md / PLAN.md / PROJECT.md / TASKS.md / TASK_PLAN.md)
- This phase's document = `PHASE2.md`

---

## 8. Progress

| Card | Status | Evidence |
|---|---|---|
| **P2-11a** TokenUsage semantics fix + provider backfill | ✅ **merged** | PR **#13**, squash `d11fb4a1`, CI green (assembleDebug + unit tests) |
| **P2-11b** All-provider source-field backfill (8 producers) | ✅ **merged** | PR **#14**, squash `2ff65d11`, CI green |
| **P2-11c** Usage ledger storage layer (new Room table + retention sweep) | ✅ **merged** | PR **#15**, squash `9445f178` (★ separate DB file `usage_ledger.db`, not merged into AppDatabase) |
| **P2-11c2** Capture single-point wiring (provider resolution point + purpose context) | ✅ **merged** | PR **#16**, squash `147195f9` |
| **P2-11d-1** Cost computation + **frozen at write** (price model + peak/off-peak windows) | ✅ **merged** | PR **#17**, squash `b1a87761` |
| **P2-11d-2** Ledger export CSV/JSON (`usage_export` tool group, off by default) | ✅ **merged** | PR **#18**, squash `31aa2fd0` |
| **P2-11d-3** Price-table injection entry (`usage_get_prices` / `usage_set_prices` whole-table replacement + audit) | ✅ **merged** | PR **#19**, squash `f8145014` |
| **P2-11d-4** Settings-page price UI (4th tab "Price" in the model form) | ✅ **merged** | PR **#20**, squash `51f56908` |
| **P2-01** Tool surface 6→1 + assistant-resolution single point | ✅ **merged** | PR **#21**, squash `7a76c2c8`, **CI green on the first run** (1996 tests / 0 failures, incl. 17 new unit tests) |
| **P2-02** Per-tool switches (`Assistant.disabledLocalTools`) | ✅ **merged** | PR **#22**, squash `4e68d9b6`, **CI green on the first run** (2004 tests / 0 failures, incl. 8 new unit tests) |
| **P2-04** Sub-agent independent tool surface + headless floor (T-09 semantics upgrade) | ✅ **merged** | PR **#23**, squash `0526e975`, **CI green on the first run** (2018 tests / 0 failures, incl. `SubAgentSurfaceTest` 26 cases) |
| **P2-06a** Expert definition data layer (`AgentDefinition` library + resolver + synthesizer) | ✅ **merged** | PR **#24**, squash `b0fc4972`, **CI green on the first run** (2055 tests / 0 failures, incl. 37 new unit tests) |
| **P2-06b** Truth-source switch (deprecating `Settings.subAgents`) + expert write tools (`subagent_create/update/delete`) | ✅ **merged** | PR **#25**, squash `81b8ad8c`, **CI both runs green on the first round** (**2060 tests / 0 failures / 0 skipped**, 2055 → +5; local harness `OK (45 tests)`) |
| **P2-06c** Expert library UI completion (tool surface / MCP / skills / namespace selectors + D9 UI wiring) | ✅ **merged** | PR **#26**, squash `7b723fca`, **CI both runs green on the first round** (**2088 tests / 0 failures / 0 skipped**, 2060 → +28; local harness `OK (28 tests)`) |
| **P2-05** Tool palette (wiring `ToolCatalogSource.LOCAL`) | ✅ **merged** | PR **#27**, squash `c4d69b74`, **CI both runs green on the first round** (**2103 tests / 0 failures / 0 skipped**, 2088 → +15; local harness `OK (40 tests)`, incl. the `ToolCatalogTest` regression) |
| **P2-07** Budget settings (assistant-level per-orchestration ceiling + expert override + concurrency UI) | ✅ **merged** | PR **#28**, squash `e2aacb1e`, **CI both runs green** (**2118 tests / 0 failures / 0 skipped**, 2103 → +15; local harness `OK (15 tests)`) |
| **P2-08** Orchestration keep-alive (child runs hold the FGS throughout) | ✅ **merged** | PR **#29**, squash `6cb3559b`, **CI three runs green** (push `37091194979` + PR `37091205626` + master `37091872218`; **2124 tests / 0 failures / 0 skipped**, 2118 → +6; local harness `OK (8 tests)`) |
| **P2-12a** Streaming capture completion (F1: `streamText` into the ledger + streaming context) | ✅ **merged** | PR **#30**, squash `10cd571f`, **CI three runs green** (push `37093470273` + PR `37093477515` + master `37094247629`; **2129 tests / 0 failures / 0 skipped**, 2124 → +5; local harness `OK (5 tests)`; selfcheck 18/18) |
| **P2-12b** Turn view (footer upgrade + expandable per-call + estimate vs real labeling) | ✅ **merged** | PR **#31**, squash `e2a14cef`, **CI both runs green** (push `37098569754` + PR `37098572227`; **2142 tests / 0 failures / 0 skipped**, 2129 → +13; local harness `OK (13 tests)`; selfcheck 55/55) |
| **P2-12c** Statistics page extension (by assistant / day / purpose / model) | ✅ **merged** | PR **#32**, squash `4c06a69a`, **CI both runs green** (push `37102306888` + PR `37102309515`; **2164 tests / 0 failures / 0 skipped**, 2142 → +22; local harness `OK (22 tests)`; selfcheck 122/122) |
| **P2-12d** Orchestration tree page (parent→child; entry on the Statistics page) + **sub-run attribution writes** | ✅ **merged** | PR **#33**, squash `395ac707`, **CI both runs green** (push `37104995022` + PR `37105001462`; **2190 tests / 0 failures / 0 skipped**, 2164 → +26; local harness `OK (26 tests)`; selfcheck 149/149) |
| **P2-13** Budget enforcement and usage feedback (sum before dispatch → refuse over-limit; usage summary fed back) | ✅ **merged** | PR **#34**, squash `217df6b7`, **CI three runs green** (push `37107283538` + PR `37107291788` + master `37108064782`; **2206 tests / 0 failures / 0 skipped**, 2190 → +16; local harness `OK (16 tests)`; selfcheck 67/67) |
| **P2-14** Leftover-list sweep (cancel fallback / list usage / gate explicitness / budget footer) | ✅ **merged** | PR **#35**, squash `f518a65d`, **CI three runs green** (push `37110355416` + PR `37110360533` + master `37111117701`; **2217 tests / 0 failures / 0 skipped**, 2206 → +11; local harness `OK (33 tests)`; selfcheck 67/67) |
| **P2-15** §9.2 #7 second half (remaining budget in the dispatch envelope) | ✅ **merged** | PR **#36**, squash `e394e221`, **CI both runs green** (push `37113278363` + PR `37113286116`; **2223 tests / 0 failures / 0 skipped**, 2217 → +6; local harness `OK (15 tests)`; selfcheck 43/43) |
| **P2-26** D6 (remainder) tok/s on the Statistics page's four dimension cards | ✅ **merged** | PR **#47**, squash `e45e383c`, **CI both runs green** (push `37144065910` + PR `37144070287`; **2245 tests / 0 failures / 0 skipped**; local harness `OK (35 tests)`; selfcheck 12/12) |
| **P2-27** D3 audio/video input (entry + transport + sub-agent) | ✅ **merged** | PR **#48**, squash `100f226e`, **CI both runs green** (push `37145532436` + PR `37145539595`; **2260 tests / 0 failures / 0 skipped**; local harness `OK (10 tests)`; selfcheck 20/20) |
| **P2-28** D4 (grouping half) the four protocol-level switches into an "Advanced / Experimental" card | ✅ **merged** | PR **#49**, squash `664bba35`, **CI both runs green** (push `37147889428` + PR `37147894187`); selfcheck 13/13 (no new unit tests; pure UI move + 2 strings × three languages) |
| **P2-29** D5 (residue) `mcp_update` keeps the current state when `enabled` is omitted | ✅ **merged** | PR **#50**, squash `695778a3`, **CI both runs green** (push `37148688416` + PR `37148690107`); selfcheck 8/8 (no new unit tests; tool description + default fixes) |

> ★ **The 2026-10-03~04 acceptance-fix batch (ACCEPT-FIX) + later cards** (canonical text = `ACCEPT-FIX.md`; only numbers and shas registered here): P2-16 `13d518c0` · P2-17 `7a09b759` · P2-18 `b3436497` · P2-19 `bafddbe2` · P2-20 `44a5db0b` · P2-21 `1dec9d2d` · P2-22 `9ff6821c` · P2-23 `84e2a288` · P2-24 `8ef376bb` · P2-25 `5a591ed2` · P2-26 `e45e383c` · P2-27 `100f226e` — corresponding to D11 · D8/D9 · D6 · D1 · D12 · D4 · D5 · D7 · D10 · D6 (remainder) · D3, **all closed**.
> ★ **The two 2026-10-04 closing cards**: P2-28 `664bba35` (D4 grouping half) + P2-29 `695778a3` (D5's `mcp_update` residue) — **D4 / D5 now fully closed** (i18n by P2-20, install-type allowlist by P2-22).
> **master is now `695778a3`: 50 PRs all merged, 0 open PRs / 0 open issues.**

**P2-11a deliverables**:
- `ai/core/Usage.kt` gained `cachedTokensReported` / `cacheMissTokens` / `reasoningTokens` (all default = **not reported**); `cachedTokens` keeps its old semantics (persisted messages + the SQL statistics projection `$.usage.cachedTokens` stay compatible).
- `merge()` keeps the **provider-reported total** and only falls back to the sum when missing — **verified a no-op against all 10 recorded streams** (`total == prompt + completion`, mismatches 0).
- `ChatCompletionsAPI.parseTokenUsage` fills source fields for OpenAI-compatible dialects (OpenAI nested / Moonshot top-level / DeepSeek `prompt_cache_hit_tokens` + `prompt_cache_miss_tokens`).
- Tests: `UsageTest` +6, `ChatCompletionsUsageParsingTest` +1.
- Default path: **zero behavior change** (outside the OpenAI-compatible parser, no production code fills the new fields).

**P2-11b deliverables**: all 8 producers gained source fields (Google streaming+non-streaming / ChatCompletions streaming / Responses streaming+non-streaming / Claude streaming+Provider); `TokenUsage` gained `cacheWriteTokens` (Anthropic cache writes, previously parsed then dropped); `ClaudeProvider.sum()` no longer drops fields or cost; Claude's stream decoder no longer throws on explicit `null`s; 3 new test files.

**Next = P2-11c**: ① the capture-layer single point (`ai/ui/StreamChunkHandler.kt:338`) + `purpose` classification; ② the `UsageRecord` table (Room + migration). Then **P2-11d**: export and the price table.

### P2-11c Usage ledger storage layer ✅ merged (2026-10-02, PR #15 / squash `9445f178`)

Deliverables: five new files under `app/src/main/java/com/divinemaginmc/zovex/data/usage/` + one unit test (+396 lines, **zero changes to existing files**).

- `UsagePurpose` (12 kinds: MAIN/TOOL_LOOP/COMPACTION/TITLE/SUGGESTION/MEMORY_EXTRACT/SUBAGENT/CRON/WORKFLOW/SKILL_TEST/TRANSLATION/UNKNOWN, stored by enum name).
- `UsageRecordEntity` (`usage_records`: **one row per model round trip**, metadata only, never message content; carries P2-11a's provenance columns — `cached_tokens_reported=false` is what separates "never reported" from "reported 0"; cost columns left empty and frozen at write, awaiting P2-11d's price table).
- `UsageRecordDao` (insert / latest / since / count / tokens summed per orchestration root = P2-13's budget-gate input / retention-period delete).
- `UsageLedger` (writes + at most one 90-day sweep per day; `UsageRecordMapper` is pure mapping + retention arithmetic, unit-testable without Room).
- Unit test `UsageRecordMappingTest`, 4 cases (column-by-column mapping incl. nullable provenance / unreported cache stays unreported / purpose round trip / the 90-day boundary).

★ **Architecture decision: a separate DB file `usage_ledger.db`, not merged into `AppDatabase`**. Reason: `ImportedDatabaseReconciler` hard-binds the DB version / Room **identity hash** / fork-only table DDL together, and `ImportedDatabaseReconcilerTest` compares directly against `app/schemas/com.divinemaginmc.zovex.data.db.AppDatabase/NN.json` (version, identityHash, file name, AppDatabase declaration — four places); the identity hash **can only be produced by the Room compiler**, which cannot run locally without the Android SDK ⇒ merging into the main DB would burn two CI rounds for sure, and that path has the issue-#105 crash history. A separate DB: telemetry never touches the main DB's migration chain; the retention sweep cannot reach user messages; the ledger has no foreign keys to join, reads by id; the version stays at 1, and a shape change drops and rebuilds the whole file. The cost = no cross-DB SQL joins; statistics/export join in memory. **If merging back ever becomes wanted**: two CI rounds for the hash + hand-write the new table DDL into the reconciler's table list.

Local verification: added `room-common-jvm-2.8.4.jar` to the VPS kotlinc toolchain (★ **DAO annotations `@Dao/@Query/@Insert` live in the `-jvm` variant; entity annotations `@Entity/@ColumnInfo/@Index/@PrimaryKey` live in `room-common`** — not the same thing) → really compiled + `OK (4 tests)`; also fixed a `ktest.sh` defect (it used to keep running JUnit after a compile failure, reporting "class not found" instead of the real cause; now it first checks whether classes were produced). CI green on the first run.

**P2-11c2 (capture wiring) to-do**: ★ verified that `providerManager.getProviderByType(...)` is **the app's only provider resolution point** — all five text-generation call sites (`GenerationLoop.kt:509`, `ChatService.kt:2353/2403/2896`, `TranslationHandler.kt:37`) go through it ⇒ wrapping a `Provider` decorator there (Kotlin interface delegation) **covers main turn / title / suggestion / compaction / translation in one stroke** without touching any call site; `purpose` is injected from ambient context (`stepIndex>0` inside a main turn = TOOL_LOOP).

### P2-11c2 Capture single-point wiring ✅ merged (2026-10-02, PR #16 / squash `147195f9`)

**Where it hooks**: the app's text-generation call sites number exactly five, all through `providerManager.getProviderByType(...)` (`GenerationLoop:509` main turn / `ChatService:2353,2403,2896` title·suggestion·compaction / `TranslationHandler:37` translation) ⇒ the decorator hangs at the **provider resolution point**, zero call-site changes.

- `ai/ProviderManager`: a new optional `providerDecorator: ((Provider<*>) -> Provider<*>)? = null`, hung at the **lowest-level `getProvider`** (so `getProvider` and `getProviderByType` each wrap once, never double-wrapping); default null returns as-is ⇒ paths without a decorator are byte-identical.
- `app/.../data/usage/UsageRecordingProvider.kt`: Kotlin interface delegation wrapping the provider, overriding only `generateText`; **pass-through** (the delegate's result returns as-is); DB write failures are swallowed and logged — a chat turn must never fail because telemetry did.
- `UsageCallContext.kt`: carried in the **coroutine context** (`AbstractCoroutineContextElement`) rather than the Provider interface — because only the call site knows the "purpose", and a turn **shares one provider instance** with its tool continuations. Unspecified = `UNKNOWN`, **never defaulted to MAIN** (unwired paths must stay visible).
- `UsageCallRecorder.kt`: the decision table as one testable point — with usage, write a row / **no usage at all → write nothing** (writing a zero row lies and pollutes averages) / a DB exception → `Failed` without affecting the call / `CancellationException` rethrown as-is (telemetry may not swallow cancellation) / no context → `UNKNOWN`.
- Purpose labels: `GenerationLoop` main turn `MAIN`, tool continuation `TOOL_LOOP` (`generateInternal` gained a `stepIndex: Int = 0` parameter + the single call site passes it); `ChatService` → `TITLE`/`SUGGESTION`/`COMPACTION`; `TranslationHandler` → `TRANSLATION`.
- Unit test `UsageCallRecorderTest`, 4 cases (a fake DAO). **Really ran locally: `OK (4 tests)`**; CI green on the first run.

★ Technique: multi-line call wrapping was edited with **bracket-pair scanning** (skipping brackets inside strings) rather than string matching; after each edit `git diff -U2` was read back (including bracket balance for the nested `withTimeout` call).

**P2-11 remainder: 11d** — export CSV/JSON + the price table (per provider per model + peak/off-peak; the agent injection entry needs ALWAYS_ASK + audit + whole-table versioned replacement), with cost **frozen at write** as `priceVersionId`/`costMicros` (columns already in the table, awaiting values).

### P2-11d-1 Cost computation + frozen at write ✅ merged (2026-10-02, PR #17 / squash `b1a87761`)

**No price numbers are built in** (a hardcoded price table goes stale; a wrong number is worse than none) ⇒ a three-level source chain: `Model.pricing` (new, editable on the settings page) → `Model.pricePromptPerToken/priceCompletionPerToken` (provider-published per-token metadata, e.g. OpenRouter's `/models`, works out of the box) → **if neither exists, record null, never 0**.

**Peak/off-peak modeling** (per M09's verified DeepSeek semantics: Beijing time Mon–Fri 09:00-12:00 and 14:00-18:00 are peak, everything else half price ⇒ **two windows**):
- `PeakWindow(startMinute, endMinute, zoneOffsetMinutes, daysOfWeek)` — **stores a UTC offset, not an IANA zone id** ⇒ the parser is pure integer arithmetic with no calendar dependency; supports windows crossing midnight; ISO weeks start Monday (1970-01-01 was a Thursday ⇒ a +3 shift).
- A partially filled off-peak row **inherits** the peak numbers for fields it does not cover.

**★ The billing invariant (error-prone)**: cache hits and cache writes are **both inside `promptTokens`** (normalized by P2-11a/b: Claude = input + cacheRead + cacheWrite; OpenAI/DeepSeek embed the detail) ⇒ `billable input = prompt − cached − cacheWrite`, avoiding double billing; when cache read/write prices are unset they **fall back to the input price** (never to free).

**Frozen at write**: `UsageRecordingProvider` computes `costMicros` + `priceVersionId` right after the call returns and writes them into the row (editing prices cannot rewrite history). **The version id derives from the rate content** (the first 12 hex chars of the SHA-1 of `branch|four prices`) — it changes only when prices change, no manual bumping, with whole-table-version semantics built in.

**Verification**: locally `OK (18 tests)` (`UsagePriceResolverTest` 13 cases: inside/outside windows, **exclusive boundaries**, weekend filtering and Monday recovery, crossing midnight, partial off-peak inheritance, no price → null, metadata fallback, cache reads not double-billed, cache writes counted once, unset cache price fallback, version-id stability and sensitivity; `UsageCallRecorderTest` +1 case that frozen cost lands in the row). CI green (~13 min this round).

**11d remainder**: ① export CSV/JSON to `/workspace/exports/`; ② the settings-page UI (per-model prices on the provider page + peak windows + validation); ③ the agent injection entry (ALWAYS_ASK + audit + whole-table versioned replacement).

---

## P2-11d-2 / d-3 / d-4 completion records (2026-10-02)

### 11d-2 Export — PR #18, CI green on the first run
- The new tool `usage_export` + pure logic `UsageExport.kt` (8 unit tests): RFC 4180 escaping, column order and headers from one source, null→empty cell, deterministic file names (`usage-ledger-20261002T133000Z.csv`), JSON round trips still distinguishing `cachedTokensReported=false`.
- Lands in `~/exports/` (`AgentWorkspace.expand` ⇒ `<filesDir>/workspace/exports/`).
- The new tool group `LocalToolOption.UsageLedger` (`@SerialName("usage_ledger")`) is **off by default** — no schema tokens stuffed into every conversation; the settings page's assistant local tools gained a toggle (en+zh).
- Envelope: files / rows / truncated_at_limit / window / totals (incl. `costed_rows`, `unpriced_rows` — unpriced ≠ 0).
- **Deliberately not in ALWAYS_ASK**: it reads only the local ledger and writes only into the agent's own workspace.

### 11d-3 Price injection entry — PR #19
- Two tools: `usage_get_prices` (read-only, approval-free: the whole table + the content-derived version + the unpriced-model list), `usage_set_prices` (whole-table replacement).
- Write path: the `replace_all_prices=true` interlock (a model misunderstanding the semantics gets `confirmation_required`, not a silent wipe) → `UsagePriceTable.validate` → **first** open the `agent_runs` audit (new kind `price_table`) → if any entries were refused, an audited `failed` with zero writes → on success `succeeded`.
- Pure logic `UsagePriceTable.kt` (11 unit tests): no rates at all / negative / non-finite / duplicate keys / out-of-range windows each with a definite reason; payload↔`ModelPricing` mapping; content-derived whole-table version (the same 12 hex chars as per-call).
- Replacement locates by **provider/model UUID**, so same-named providers cannot cross-contaminate prices; models absent from the table keep `pricing=null` (unpriced), not 0.
- ★ **CI red on the first run**: `UsageTools.kt:434 Unresolved reference 'copy'` — `ProviderSetting` is sealed; `copy(models=…)` does not exist on the parent type. Switched to the project's existing `ProviderSetting.editModel(model)` (replacing by model.id). Fixed and re-run.
- ★ Lesson: sealed parents cannot be generically copied; changing a provider's models always goes through `addModel / editModel / delModel / copyProvider`.

### 11d-4 Settings-page price UI — PR #20
- The model form's 4th tab "Price": 8 rates (input/output/cache-read/cache-write, plus the same four for off-peak, behind a toggle) + a one-line peak-window text.
- Numbers **save as text and parse**: a half-typed `2.` never overwrites a stored rate; only a successful parse writes; empty = null, never 0.
- The peak-window text grammar (pure logic `UsagePeakWindowText.kt`, 10 unit tests): `1-5 09:00-12:00, 14:00-18:00 @+08:00`; crossing weeks (`5-1`), crossing midnight (`22:00-02:00`), `±HH:MM` offsets parsed and range-checked, whole-week/compressed runs, format↔parse round trip.
- The validation message is the same one `usage_set_prices` uses (both go through `UsagePriceTable.validate`) — what the form rejects is exactly what the ledger would reject.
- ★ Lesson: `kotlinx.serialization.json.Json` gets falsely matched by "substring contains" checks (`...json.Json` ⊂ `...json.JsonObject`) ⇒ import additions must match whole lines.
- ★ Lesson: CI triggers only on `push: master|feat/**` and **PRs targeting master** ⇒ stacked PRs must rebase onto master and set base=master, or they never trigger.

### Technique retrospective
- The local kotlinc harness caught 3 real errors this round (two wrong expectations of mine + one pure-logic dependency omitted so no class was produced); **CI's first round** caught 1 real error (the sealed copy) + 1 self-inflicted one (a resource string written in only one language).
- All three cards kept the discipline "pure logic tested locally first; Compose/Android via CI": 29 new unit tests on the pure-logic side (8 + 11 + 10).

### Closure (2026-10-02 16:30 Beijing / 08:30 UTC)

All three cards merged into master: **11d-2 #18 → `31aa2fd0`**, **11d-3 #19 → `f8145014`**, **11d-4 #20 → `51f56908`**. **master = `51f56908`**; P2-11 is now fully closed (a / b / c1 / c2 / d-1 / d-2 / d-3 / d-4 all landed).

None of the three cards' CI went green on the very first push: 11d-2 first round green; 11d-3 first round red (the sealed `copy`) → green after the fix; 11d-4 first round red (a resource string missing in one language, my fault) → second round red (`PeakWindow` vs `PriceWindowSpec` type mismatch) → third round green. **Next card: P2-01** (tool-surface assembly 6→1 + the assistant-resolution single point; pure refactor, zero behavior change).

---

## P2-01 completion record (2026-10-02, PR #21 / squash `7a76c2c8`, **CI green on the first run**)

Pure refactor, zero behavior change. Two single points, used by P2-02 / P2-04 / P2-06.

### ① Tool-surface assembly 6 → 1

The original six `localTools.getTools(assistant.localTools, …)` call sites (WorkflowEngine / CronJobWorker / ChatService fast path / ChatService rerun / ChatService regular turn / ChatToolFactory) each **hand-wrote** their `ToolInvocationContext`. The T-04, T-09, and `show_image` modality fixes each had to touch 4-5 literals; missing one meant drift.

- ✨ `data/ai/ToolSurfaceResolver.kt`: `resolve()` is **the app's only** caller of `LocalTools.getTools`; `chatContext` / `fastPathContext` / `headlessContext` / `contextless` are the only entry points real call sites use to build contexts.
- ✨ `data/ai/tools/ToolInvocationContexts.kt`: the only source of the context **field values**; **it consumes primitives only** (no `Assistant`/`Model` dependency), so it unit-tests on a bare JVM.

**grep evidence**: `grep -rn "localTools.getTools(" app` → exactly 1 hit, inside the resolver. The three context shapes were **replicated field by field** (including the fast path's `isHeadless=false`, the default `modelCanSeeImages=true`, and the "model can't see the schema" path carrying no model-derived flags).

### ② Assistant resolution many → 1

✨ `data/ai/AssistantResolver.kt`: `byId` / `current` / `forConversation` / `forWorkflow`; `forWorkflow` absorbs the workflow engine's "persistent authoringId → scan for the first assistant with Workflows" fallback and returns a `Source` (so the "fallback must log loudly" condition is preserved exactly).

- `Settings.getCurrentAssistant` / `getAssistantById` / `findAssistantById` — three extensions **converted to delegates** → that alone pulled ~40 UI call sites into one implementation.
- Engine-side rerouting one by one: ChatService ×5, ChatList, SubAgentEngine ×2, CronJobWorker, WorkflowEngine, ConversationRoutes ×2, AssistantDetailVM ×2, DoctorChecks.
- ★ The semantic difference made explicit: `getAssistantById` is nullable, while `getAssistantById(id) ?: getCurrentAssistant()` would **silently swap in a different assistant**; that difference now lives in the API (`byId` vs `forConversation().assistant`) instead of being an accident of each call site.

### Verification (hard evidence)

- **CI runs `36987557848` (push) / `36987647048` (PR), both green, all 14 steps success**.
- Unit-test report pulled and verified (artifact `unit-test-report`): repo-wide **1996 tests / 0 failures / 0 skipped**; the three new classes counted individually — `ToolSurfaceResolverTest` 5, `AssistantResolverTest` 6, `ToolInvocationContextsTest` 6 (17 total).
- ★ **The local kotlinc harness** (a new technique): with **faithful stubs** (Tool/Model/Assistant/Settings/LocalTools, signatures copied from the real sources) it compiled the two real resolver files + three real test files, plus a **harness-only `SmokeCalls.kt` replicating the call shapes of the real call sites line by line** (the Android-coupled ones that cannot compile locally) — named arguments, overloads, every one. Result: **17/17 green, the smoke file compiles** ⇒ every parameter name/overload the call sites use really exists.
- ★ The harness caught 1 real error: in `AssistantResolverTest` I had written `current(assistants, unknown-id)`'s expectation as the second assistant; it is actually the **first** (fallback semantics).

### Deliberately not covered (written into the PR)

The **wide chat surface** `ChatService` layers above the local surface (workspace / cold-memory / skill / MCP / compaction) still had **two** assembly points. Unifying them would mean parameterizing four real behavioral differences (search gating, invalid MCP names, the progressive catalog, compaction) — no longer a zero-risk refactor; left for later cards.

### Technique retrospective

- **The stub + smoke compile technique**: Android-coupled files (ChatService etc.) cannot compile locally, but substituting faithful stubs for the **new files'** real dependencies and adding one smoke file that replicates the call shapes lets "import / overload / named-argument" errors be swept in one local pass instead of burning CI rounds.
- **Patcher discipline**: editing existing files with a python script `(file, old, new, count)` + **count asserts**, reading the full file before and writing only after — one mismatch aborts the whole batch, preventing half-finished refactors.
- ★ `git push` on the VPS: the `http.extraHeader` approach **does not work** (it reports `could not read Username`); you must embed the token in the URL `https://x-access-token:$TOKEN@github.com/...` (TOKEN read from `/opt/mcp-gw/env`, never printed).
- ★ Heredocs through `vps.sh` are treacherous: a locally single-quoted whole string cannot contain another `<<'EOF'` quote; multi-line text like commit messages should **first be written to a local file, base64-uploaded to /tmp, then `git commit -F`**.

---

## P2-02 completion record (2026-10-02, PR #22 / squash `4e68d9b6`, **CI green on the first run**)

**Goal**: `Assistant.disabledLocalTools: Set<String>` (default empty = today's behavior); landing at the single closing point at the end of `LocalTools.getTools()`; UI toggles per tool in `AssistantLocalToolPage`. **Red line**: with an empty set, byte-identical.

### Deliverables
- **Data model**: `Assistant.disabledLocalTools: Set<String> = emptySet()`, **appended last** (the project's "new fields must not move existing field positions" convention).
  - Annotated `@EncodeDefault(EncodeDefault.Mode.NEVER)`: although `JsonInstant` is `encodeDefaults = true`, the field is not written when it holds its default → existing assistants' persisted JSON stays **byte-identical**. **Probe-tested**: empty default `{"a":1}` (the field does not appear) / non-default appears / missing decodes to the default.
- **The closing point**: `LocalTools.getTools(options, invocationContext, disabledToolNames = emptySet())`, with `LocalToolFilter.removeDisabled(tools, disabledToolNames)` applied before the `needsApproval` mapping.
  - **Empty set = completely untouched** (no mutation; the original list is returned) ⇒ the tool surface is byte-identical.
  - **Deletion in place** (not a new list): because `workflow_create` captures **the same list** via the `knownToolNamesProvider = { tools.map { it.name } }` closure within the same method, it must also see the filtered set (otherwise disabled tool names would count as "known tools").
- **Pure logic**: `LocalToolFilter` (no Android dependency, bare-JVM testable); `ToolSurfaceResolver.resolve()` passes `assistant.disabledLocalTools` through.
- **UI**: `AssistantLocalToolPage` gained an "Individual tools" section at the end, one Switch per tool; tool names are **enumerated live from `LocalTools.getTools(assistant.localTools)`** (no hardcoded table) ⇒ drift against the surface actually dispatched to the model is **impossible**. 2 new strings (`values/` + `values-zh/`; other languages fall back to English; per-language counts were already uneven, with no consistency check).
- **Unit tests**: `LocalToolsFilterTest` (6, pure JVM: empty set returns the same instance / removal / order preserved / unknown names ignored / delete-all empties / survivor identity); `AssistantDisabledToolsSerializationTest` (2: default writes no key; non-default round-trips). +8 total.

### Verification, hard evidence
- CI both runs green: push `36990371044` + PR `36990406189`.
- artifact `unit-test-report`: repo-wide **2004 tests / 0 failures / 0 skipped** (P2-01's 1996 +8); `LocalToolsFilterTest` 6/0/0, `AssistantDisabledToolsSerializationTest` 2/0/0.
- Local stub + smoke harness: the real `LocalToolFilter.kt` / `ToolSurfaceResolver.kt` + the real tests compile, **6/6 green**; the named arguments `options=/invocationContext=/disabledToolNames=` match the signatures.

### Known trade-offs
- The switch covers **local tools only** (the `getTools` exit); the wider chat surface (MCP / workspace / cold-memory / skill / compaction) is out of scope for this card (same reason as P2-01's "2 unified assembly points").
- The UI enumerates with `getTools(assistant.localTools)` (an empty deny-list) to get the **complete** tool list; a disabled tool must still be displayed so it can be re-enabled.

**Next card = P2-04** (the sub-agent independent tool library + T-09 semantics upgrade; depends on P2-01's assistant-resolution single point).

---

## P2-04 completion record (2026-10-02, PR #23 / squash `0526e975`, **CI green on the first run**)

**Goal**: `SubAgentProfile` carries **its own tool surface** (possibly including local tools and MCP the parent has off), upgrading the sub-agent's constraint semantics from "child ⊆ parent" to a "**headless safety floor**" — only per-call-confirm / privacy / UI-bound tools may never run unattended; the parent-child relation is no longer the ceiling.

### The three semantics decided this round (user-confirmed)

| Question | Decision |
|---|---|
| Where the floor applies | **Hold the red line**: apply the floor only when "the parent assistant enables `enableSubAgentToolSurface`" **or** "the profile configures its own tool surface"; when neither holds, no filtering (byte-identical) |
| Profile field scope | Only `localTools` + `disabledLocalTools` + `mcpServers` (skills / workspace / memory / namespace left for P2-06's `AgentDefinition`) |
| UI ownership | This card is **pure engine + data + unit tests, no UI**; the config UI comes with P2-06's expert library; deep device testing happens together at the end |

### Deliverables

- **Data model**: `SubAgentProfile` gained 3 **nullable** fields (at the end, per "new fields must not move existing field positions"), `null` = inherit the parent (= today):
  ```kotlin
  @EncodeDefault(EncodeDefault.Mode.NEVER)
  @Serializable(with = LenientLocalToolListSerializer::class)
  val localTools: List<LocalToolOption>? = null,
  @EncodeDefault(EncodeDefault.Mode.NEVER)
  val disabledLocalTools: Set<String>? = null,
  @EncodeDefault(EncodeDefault.Mode.NEVER)
  val mcpServers: Set<Uuid>? = null,
  ```
  `@EncodeDefault(NEVER)` ⇒ existing profiles' persisted JSON is byte-identical (`JsonInstant` is `encodeDefaults = true`). **Probe-tested**: a nullable property + a custom `KSerializer` compiles and works; the key is omitted at the default, written when non-default, and a missing key decodes to the default.
- **✨ `subagent/SubAgentSurface.kt` (new)**: `resolveChildAssistant(parent, profile)` — all three fields null / no profile / no parent assistant ⇒ returns `null` (= inherit the parent as-is); otherwise it synthesizes a child assistant (**the id and all non-tool fields come from the parent**; only the three tool-surface fields are overridden). The freeze registry moved here from `SubAgentToolSurface` and grew an `assistant` slot: `FrozenSurface(assistant?, requested?)` + `freeze / release / frozenFor / assistantFor / apply / clearAll`. `apply` runs the floor per tool.
- **`SubAgentToolSurface.kt` rewritten as pure policy**: only `UI_BOUND_TOOL_NAMES` / `PRIVACY_SENSITIVE_TOOL_NAMES` / `INTERNAL_TOOL_PREFIX` / `ASK_USER_TOOL_NAME` / `denialReason` / `isDenied` / `safeNames` remain. The hit order is unchanged: the `subagent_` prefix → `ask_user` → UI-bound → `NO_ALWAYS_ALLOW` → privacy.
- **`SubAgentEngine.executeRun`**: computes `parentAssistant` once, then `childAssistant = SubAgentSurface.resolveChildAssistant(parentAssistant, profile)`; the freeze condition becomes `freezeToolSurface || childAssistant != null`; `requested` is **still gated only by** `enableSubAgentToolSurface` (that parameter's schema is described to the model only when the switch is on); `finally` becomes `SubAgentSurface.release(conv.id)` (release is unconditional; a no-op when nothing was recorded).
- **`ChatService`'s two assembly points** (rerun / regular turn): each introduces `val surfaceAssistant = SubAgentSurface.assistantFor(conversationId) ?: assistant`, and local tools / workspace / skills / coldMemory / compaction / `toolSurfaceMode` all read `surfaceAssistant`; MCP gets **conditional overriding** (inheriting children keep the global current-assistant semantics; only explicitly surfaced children resolve by their own `mcpServers`); the end calls `SubAgentSurface.apply`.
- **`McpManager`**: extracted `private fun availableToolsFor(assistant)` and added a `getAllAvailableTools(assistant: Assistant)` overload; **the no-arg overload is byte-identical** (still `settings.getCurrentAssistant()`). This is the targeted fix for the "MCP filtered by the global current assistant" quirk that survived P2-01, without touching existing callers.
- **Unit tests**: `SubAgentSurfaceTest` **26 cases** (child-surface synthesis 9 + the freeze registry 14 + persistence 3); `SubAgentToolSurfaceTest` trimmed from 19 to **7 pure-policy cases** (the registry tests moved wholesale into `SubAgentSurfaceTest`). Net +14.

### Verification, hard evidence

- **CI both runs green**: push `36994667922` + PR `36994695964`, both `BUILD SUCCESSFUL`, `:app:testDebugUnitTest` among them.
- artifact `unit-test-report` pulled and verified: repo-wide **2018 tests / 0 failures / 0 skipped** (P2-02's 2004 **+14**). Per class: `SubAgentSurfaceTest` 26/0/0, `SubAgentToolSurfaceTest` 7/0/0 (was 19).
- **The local kotlinc harness** (`p204/harness.py`): faithful stubs + the real `SubAgentRun.kt` / `SubAgentToolSurface.kt` / `SubAgentSurface.kt` / `ToolApprovalDefaults.kt` / `Json.kt` + the two real test files ⇒ **`OK (33 tests)`** (26 + 7), exit code 0.

### Leftover-reference check

- Repo-wide `grep`: `SubAgentToolSurface.apply/freeze/release/frozenFor/clearAll/FrozenSurface` have **0 hits**; policy calls remain only at `SubAgentTools.kt:212/217` (`isDenied` / `denialReason`) and in `SubAgentEngine.kt` (`safeNames`).

### Technique retrospective

- The combination **`@EncodeDefault(NEVER)` + nullable + custom serializer** was proven with a one-off probe on the VPS before touching production (saves a CI round).
- **Patcher anchors must guard against "substring collateral"**: `addAll(createWorkspaceToolsIfReady(...))` appears at both 8-space and 20-space indents; naive substring matching hits 2 ⇒ anchors carry the leading `\n` and exact indentation. The count assert saved the day again (`expected 1, found 2` → the whole batch aborted).
- **The harness's three traps**: ① one file cannot contain two `package`s; ② compiling the real `ai/core/Tool.kt` triggers a kotlinx.serialization **compiler-plugin internal error** (its `execute` touches `UIMessagePart`); the fix was stubbing it too; ③ references missing a stub surface as "unresolved reference" — just stub them one by one.
- ★ The stacked-PR trap (inherited from P2-11d-4's lesson): this card went straight to master, no stacking, so CI fired on the first round.

**Next card = P2-06** (expert definitions: the `AgentDefinition` Room entity + `subagent_*` management tools + the expert library UI; depends on P2-01's assistant-resolution single point, and folds P2-04's three fields into the expert definition).

---

## P2-06 Expert definitions — card split and rulings (decided 2026-10-02)

**Three rulings (user-confirmed)**
1. **Library location**: a separate Room DB file `agent_definitions.db` (mirroring P2-11c's `usage_ledger.db`). Zero `AppDatabase` migration risk (the identity hash can only be produced by the Room compiler ⇒ merging into the main DB would burn CI rounds); the cost = it does not join the chat backup import/restore chain. **Note the difference from the ledger: definitions are user data** — a shape change needs a real migration, not drop-and-rebuild.
2. **Split into 3 PRs**:
   - **P2-06a** (merged): the data layer + the "definition → Assistant" synthesizer + the name resolver — **purely additive**
   - **P2-06b** the truth-source switch (**deprecating** the DataStore `subAgents`) + `subagent_create/update/delete` + `ALWAYS_ASK` + `agent_runs` audit (`kind=agent_def_write`)
   - **P2-06c** the expert library UI completion (tool surface / MCP / skills / namespace selectors) + D9 namespace wiring
3. **Old profiles**: **deprecate outright** — the DataStore `subAgents` key is dropped; only the new library counts (old ones must be rebuilt by hand).

## P2-06a completion record (2026-10-02, PR #24 / squash `b0fc4972`, **CI green on the first run**)

**Purely additive**: 8 new files + `DataSourceModule.kt` **+11 lines** (3 `single`s). `SubAgentProfile` / `Settings.subAgents` untouched this card.

### Deliverables
| File | Lines | Purpose |
|---|---|---|
| `data/agentdef/AgentDefinition.kt` | 117 | `@Entity("agent_definitions")`; `localTools`/`disabledLocalTools`/`mcpServers` keep P2-04's **null = inherit the parent**, extended to `skills` and D9's `slug`; ids stored as **strings** (no experimental uuid type, no serializer lock-in) |
| `data/agentdef/AgentNamespace.kt` | 96 | D9 slug / path pure functions |
| `data/agentdef/AgentDefinitionConverters.kt` | 39 | `@TypeConverter`s: `List<LocalToolOption>?` / `Set<String>?` ↔ TEXT |
| `data/agentdef/AgentDefinitionDao.kt` | 50 | CRUD; names `COLLATE NOCASE` (the resolver shares the same "same-name" definition). ★ DAO methods **cannot take Kotlin default arguments** (Room generates overrides; the interface's `$default` synthetics are never reached) |
| `data/agentdef/AgentDefinitionDatabase.kt` | 50 | The separate `agent_definitions.db`, version 1, `@TypeConverters` |
| `data/agentdef/AgentDefinitionRepository.kt` | 148 | One cache serving two consumers: the UI wants a `StateFlow`, but `LocalTools.getTools` **is not suspend** ⇒ `snapshotBlocking()` (the precedent = `BrowserPreferences.snapshotBlocking()`). Warmed on `AppScope`; startup failures leave the cache empty and **never swallow CancellationException** |
| `data/agentdef/AgentDefinitionResolver.kt` | 63 | Ported from `SubAgentProfileResolver`, contract and failure copy unchanged |
| `data/agentdef/AgentDefinitionSynthesis.kt` | 53 | `toAssistant(parent)` |

### Key decisions
- **Serialization reuses `LenientLocalToolListSerializer`** (the same one as `Assistant.localTools`) ⇒ the two encodings cannot drift; unknown tool subclasses are **dropped element-wise** instead of failing the whole row; `null` (inherit) never round-trips into "empty".
- **The synthesizer deliberately does not override** `id` / `systemPrompt` / `chatModelId`: ① `id` — the derived assistant is never persisted; keeping the parent's id means any accidental lookup still hits a real assistant (otherwise it silently falls back to the global current assistant); ② `systemPrompt` — the engine already prepends the expert's prompt to the task (from #36 on); setting it again would double-deliver; ③ `chatModelId` — precedence belongs to `resolveSubAgentModel` (explicit `model_id` > expert > parent); rewriting it would create a second place to get it wrong.
- **The slug is a path**: no dots allowed (`..` cannot be assembled), no separators, length-capped; **hyphens in input are separators, not literals** (otherwise `Deep -- Research` and `Deep - Research` would become two namespaces). A Chinese-only name slugifies to empty ⇒ return `""` and let the caller ask the user — never invent one (two experts silently sharing a namespace would pollute each other's memory files).
- `coldMemoryDir = agents/<slug>/memory`, **inside the parent's workspace** (workspaceId inherited), and fully lazy when the parent has cold memory off.

### Verification, hard evidence
- **CI both runs green**: push `36998859171` + PR `36998874929`, **green on the first run** (KSP accepted the entity/DAO/DB; the DI wiring holds).
- artifact `unit-test-report`: repo-wide **2055 tests / 0 failures / 0 skipped** (P2-04's 2018 **+37**). Per class: `AgentDefinitionResolverTest` 9, `AgentNamespaceTest` 10, `AgentDefinitionSynthesisTest` 11, `AgentDefinitionConvertersTest` 7.
- **The local kotlinc harness** (`p206/harness.py`): the real 7 main files + `utils/Json.kt` + 4 real tests ⇒ **`OK (37 tests)`**. `AgentDefinitionDatabase.kt` is outside the harness (it needs `androidx.room.Room`/`RoomDatabase`/`Context`/`SQLiteConfiguration`); its 12-line wiring went to CI.

### Pitfalls fixed along the way
- `LocalToolOption.TimeInfo`'s real `@SerialName` is **`time_info`** (the old probe's `time` was a probe-invented stub) ⇒ the encoding assert was wrong at first; the harness caught it.
- Backtick function names **cannot contain `.`** (`` `.. cannot be spelled` `` fails to compile outright).
- `slugify` v1 treated input `-` as a literal, turning `"Deep -- Research"` into `deep----research`; changed to "a hyphen is a separator", +3 asserts.
- `room-common.jar` (/opt/kt/lib) **already contains** every needed annotation (`Entity/Dao/Query/ColumnInfo/Index/PrimaryKey/Insert/OnConflictStrategy/TypeConverter/Database`); but it does **not** contain `RoomDatabase`/`Room`, so `AgentDefinitionDatabase.kt` cannot compile locally.

**Next card = P2-06b** (the truth-source switch + `subagent_create/update/delete` + `ALWAYS_ASK` + the `agent_runs` audit `kind=agent_def_write`).

---

## P2-06b completion record (2026-10-02, PR #25 / squash `81b8ad8c`, **CI both runs green on the first round**)

**Rulings (user ask_user, all A)**: ① the roster = **extend the existing `subagent_list` with a `kind`** (`runs` default / `experts` / `all`), **no new tool**; ② the expert's "own surface" = `localTools`/`disabledLocalTools`/`mcpServers` **+ `skills` + D9's `slug`** (the namespace takes effect in 06b); ③ headless always refuses the write tools.

**Change surface**: 23 files / **+1547 −630**; 8 whole-file replacements + 27 surgical patches by `patch.py` + 2 block excisions + 1 deletion. `p206b/{patch,harness}.py|commit.txt|pr_body.md|mkpr.py`.

### A. The truth-source switch
- `SubAgentEngine` injects `AgentDefinitionRepository`; `executeRun` uses `resolveByName` (**refresh first, then resolve**, avoiding write races); `SubAgentProfileResolver` **deleted**.
- **`SubAgentModelResolver` + `resolveSubAgentModel` extracted from the engine into their own file** (105 lines, logic unchanged). ★ Motivation = letting the **pure-JVM harness compile the resolver and precedence function** without dragging in `ChatService` / Koin / `android.util.Log` / the whole engine class. `resolveSubAgentModel`'s parameter changed from `SubAgentProfile?` to `AgentDefinition?`, whose `modelId` is a canonical Uuid **string** ⇒ `Uuid.parse` here (a parse failure degrades to "inherit" rather than failing the dispatch).
- `SubAgentSurface.resolveChildAssistant/hasOwnSurface` now take `AgentDefinition?`, with **overlay delegated to 06a's `toAssistant`** (the displayed surface and a dispatch of the same definition cannot drift); `hasOwnSurface` includes `skills` and a **usable** slug (`normalizeSlug != null`).
- `SubAgentTools`: the dispatch tool lists enabled experts; `subagent_list` gains `kind`. ★ **`kind` is OFFERed only when at least one expert exists** ⇒ an installation with no experts sends a schema byte-identical to pre-06b; `kind=runs` output is also byte-identical.
- `PreferencesStore` scrubbed in 5 places (key/field/import/read/write); `Settings.subAgents` is gone (the `Settings` definition lives in that file). `DoctorChecks` gained a **nullable** `agentDefinitionRepository` (old test paths still compile), `subAgentProfileStatus(List<AgentDefinition>, providers)`. `SettingSubAgentsPage` mechanically switched sources (`definitions` StateFlow + suspend writes; String↔Uuid converted at ModelSelector). `AppModule` gained `get()` in three places.

### B. Expert write tools (new file `subagent/AgentDefinitionTools.kt`, 568 lines)
- `subagent_create/update/delete`: `needsApproval = { true }` + into `ALWAYS_ASK` (a persisted expert becomes dispatchable, and deleting changes the resolution of every later `agent` name ⇒ human review required).
- **Every write opens an `agent_runs` row (`AgentRunKind.AgentDefWrite`)**, `markTerminal` on success and failure; **metadata only** (op / id / changed field names); the ledger never stores prompt text.
- Duplicate names (case-insensitive) are refused at create/update; `update`/`delete` accept an id **or** a name; `update` goes through `repository.update` (a missing row → `unknown_expert`; a stale id cannot resurrect a deleted row).
- `encodeDefinition`: ★ **omission is semantics** — fields left at "inherit the parent" are **omitted rather than sent as null**, otherwise a model reading the object back and writing it would turn "inherit" into "clear". Collection members are **sorted** (byte-stable for the same expert).

### C. Policy surface
- `AgentRunKind.AgentDefWrite("agent_def_write")`.
- `HeadlessToolApprovalPolicy` gained a 4th group `EXPERT_WRITE_TOOL_NAMES` + the `REFUSED_TOOL_NAMES` union of four groups + a `refusalDetail` branch (independent wording); the write tools are **self-guarding at entry** (`callerContext.isHeadless` → the same structured envelope), so a caller bypassing the gate is refused too.

### D. Tests
- `SubAgentSurfaceTest` rewritten to the `AgentDefinition` version; new `SubAgentModelPrecedenceTest` (6); new `AgentDefinitionToolsTest` (11: `encodeDefinition` omission/sorting/empty arrays/one vocabulary with `Assistant.localTools` + `findNameClash`); `SubAgentToolSurfaceTest` explicitly lists the 3 new write tool names; `HeadlessToolApprovalPolicyTest` three groups→four; `DoctorChecksRefreshTest` / `PreferencesStoreTest` retired along; `SubAgentProfileResolverTest` **deleted**.
- ★ **The write tools' `execute` lambdas get no unit test** (they need a real `SettingsStore` + Room, and this module has no Robolectric) — same as the MCP control tools (see the `McpDispatchVisibilityTest` KDoc); only the extracted pure functions are tested.

### Verification, hard evidence
- **The local harness `p206b/harness.py`**: real `kotlinc` + JUnit4, **11 stubs** (signatures copied from real sources) + **20 real source files** + 3 real tests ⇒ **`OK (45 tests)`** (= 28 + 6 + 11). `AgentDefinitionDatabase.kt` / `SubAgentEngine.kt` are outside the harness (they need `androidx.room.Room` / ChatService/Koin/Log) and went to CI.
- **CI both runs green on the first round**: push `37006679989` + PR `37006691568`; post-merge master push `37008006217`. artifact `unit-test-report` verified **2060 tests / 0 failures / 0 skipped** (2055 → **+5**); per class confirmed `SubAgentProfileResolverTest` is gone from the report.
- **A real defect the harness caught**: in `AgentDefinitionToolsTest`'s "an expert keeps its own name through an update", the 2nd `assertNull` contradicted the 3rd `assertEquals` (`findNameClash`'s semantics were right; the test was a typo) ⇒ rewritten as 4 self-consistent asserts. **Saved a 13-minute CI round.**

### New pitfalls / techniques
- ★ **`grep`/`cut` pipelines embedding `vps.sh` (= ssh) eat stdin**: inside a `find | while read` loop the first ssh swallows the remaining input, uploading only 1 file ⇒ add ` < /dev/null`.
- Kotlin's `Tool(...)` `execute` must be the **last parameter** (trailing-lambda syntax; tests' `tool(name)` relies on it).
- A test file's `Assistant` stub fields must cover **the union the tests actually use**: `enableSubAgentToolSurface` / `workspaceId` / `coldMemoryDir` / `enabledSkills` etc.

**Next card = P2-06c** (the expert library UI completion: tool surface / MCP / skills / namespace selectors + D9's namespace UI wiring).

---

## P2-06c completion record (2026-10-02, PR #26 / squash `7b723fca`, **CI both runs green on the first round**)

**Rulings (user ask_user, all A)**: ① tool surface = **group-level switches** (56 `LocalToolOption` groups, reusing the assistant page's title strings) + a per-tool disable list (candidate names from that expert's own tool groups; when inheriting the parent, the candidate pool is the full catalog); ② namespace = **a switch + an editable text box**, auto-suggesting `slugify(name)` when enabled, live-previewing `agents/<slug>/memory`, invalid/duplicate shown in red and blocking save; ③ **D9 surfaces only in the expert library** (card badge + editor preview); the assistant memory page untouched.

**Change surface**: 6 files / **+1219 −46**. 2 new files + 1 whole-file replacement + 3 surgical `strings.xml` insertions (en/zh/zh-rTW, +23 each).

### A. Pure logic (new file `data/agentdef/AgentDefinitionDraft.kt`, 349 lines)
- **The three states made explicit** (this card's reason to exist): the four surface fields and the namespace are `null = inherit the parent assistant` in the DB, but switches/text boxes cannot express "unset". `ownsLocalTools` etc. + `ownX()` / `inheritX()` are the only two conversions, and **an owned empty set never collapses to null** (`null` inherits the parent vs `empty` gives nothing — different things).
- `toggleLocalTool` persists in `LocalToolGroups.all` order (**independent of tapping order** — `encodeDefinition` makes the definition JSON user-visible; it should not drift with taps); the other three `Set<String>` surfaces use `toSortedSet()`.
- Namespace: `suggestedNamespace()` / `namespaceSlug()` / `namespacePreview()` / `namespaceProblem(others)` (`EMPTY` / `DUPLICATE`) / `nameClash` / `canSave` / `withNamespace(seed)` / `clearNamespace()`. **Raw input and the normalized slug are stored separately**: the box echoes what the user typed (including not-yet-valid text); the DB stores the slug.
- `toDefinition()` (trim + slug normalization; **without** `createdAtMs`/`updatedAtMs` — those are the repository's business; carrying them only adds a second wrong source).
- `SurfaceSummary` + `AgentDefinition.surfaceSummary()`: the sole semantics for the card's "has an own surface / how many groups" (**an owned empty surface still counts as owned**).
- Fully pure: no Room, no Android, no `R`, no `Assistant`.

### B. The catalog (`LocalToolGroups`, same file)
- 56 tool groups, ordered as the assistant local-tools page reads; `order()` dedupes and sorts by catalog order (unknowns last; hand-edited data must not crash the editor).
- **A new guardrail test**: reflectively enumerates `LocalToolOption`'s nested classes (`declaredClasses` + `isAssignableFrom`) and compares against the hand-written catalog ⇒ **forgetting to register a new tool group turns the test red**, instead of silently losing a row in the expert editor.

### C. UI (`SettingSubAgentsPage.kt` whole-file replacement, 831 lines)
- `useEditState<AgentDefinitionDraft>`; saving goes `draft.toDefinition()` → repository `create`/`update` (the branch criterion as before); the list reads `AgentDefinitionDraft.of(definition)`.
- `SurfaceGroup` = the header "inherit parent ⇄ custom" + selectors rendered **only when custom** — exactly where the three states are visible (an empty selector and "unconfigured" would otherwise look identical). `PickerRow` is a compact row (label + switch).
- Four sections + the namespace section: local tool groups (56 rows) / per-tool disable / MCP servers (filtered by `commonOptions.enable`) / skills (`SkillManager.listSkills()` loaded once, IO off the main thread) / namespace (switch + text box + preview + red text + suggestion seeding).
- Tool-group labels map through an **exhaustive `when` (no `else`)** onto the assistant page's existing `assistant_page_local_tools_*_title`: a new tool group **fails compilation here** instead of rendering a blank row; copy is single-sourced with the assistant page, so both screens name a group identically.
- The per-tool disable candidates come from `LocalTools.getTools(...)` (**the live factory** ⇒ mismatch with the surface actually dispatched is impossible), with a `runCatching` fallback of "no tools to list".
- Cards gained an own-surface summary row (`Tools n · MCP n · Skills n · agents/<slug>`), assembled with `listOfNotNull` (avoiding composable calls inside an inline builder).

### Verification, hard evidence
- **CI both runs green on the first round**: push `37018254760` + PR `37018297063`; post-merge master push `37020031989`.
- artifact `unit-test-report` verified: repo-wide **2088 tests / 0 failures / 0 skipped** (2060 → **+28**, exactly the new test count); per class confirmed `AgentDefinitionDraftTest` **28/0/0**.
- **The local harness `p206c/harness.py`**: real `kotlinc` + JUnit4 ⇒ **`OK (28 tests)`**. ★ The `LocalToolOption` stub was **generated by parsing the real `LocalTools.kt`** (56 groups; aborts if fewer than 40 parse) — so the exhaustiveness/serialization asserts ran against **this build's real tool set**, not a hand copy. `SettingSubAgentsPage.kt` (Compose) not compiled; went to CI.
- Static self-checks: all **99 `R.string` names** referenced by the new page exist; the triple `strings.xml` key names have no duplicates (2591 / 2284 / 2210).

### New pitfalls / techniques
- ★★ **Idempotence of insertion patches**: running `patch.py` a second time, the anchor (the `..._confirm` line) is **still unique**, so the whole 23-line block gets **inserted again** ⇒ duplicate resources; AAPT must fail. Lesson: **a unique anchor ≠ not yet patched**; insertion patches must additionally assert "the content to insert does not yet exist" and refuse the whole batch on a hit. Rolled back and re-applied (`git checkout -- strings.xml`, then run once), and the guardrail went into `patch.py`.
  - Also noted: GitHub's `unit-test-report` artifact is **HTML** (`build/reports/tests/`), not XML — counting requires scraping the summary/class rows from `testDebugUnitTest/index.html`.
- Group-level tool copy need not be written fresh: the assistant page's `assistant_page_local_tools_*_title` already covers all 56 groups; an exhaustive `when` suffices (`Shizuku` was not among the regex-captured 55 — its title line sits >700 chars from `LocalToolOption.Shizuku`, so the capture window had to widen).

**Next card = P2-05** (the tool palette: wiring `ToolCatalogSource.LOCAL` for searching/browsing tools when configuring experts; serves P2-06's UI without changing the default conversation path's catalog behavior).

---

## P2-05 completion record (2026-10-02, PR #27 / squash `c4d69b74`, **CI both runs green on the first round**)

**Rulings (user ask_user, all A)**: ① **do not touch `ChatService` at all** — the LOCAL source hooks only the "palette" side; chat's DIRECT / PROGRESSIVE_CATALOG / rerun assembly paths stay byte-identical; ② the palette = a search box + result rows "tool name · group · summary · LOCAL badge", with the row's switch = that tool's **per-tool disable** (reusing P2-06c's `toggleDisabledTool`); when the group is off, an inline note + an "enable the group" quick action; ③ only the **expert editor page** (`SettingSubAgentsPage`).

**Recon conclusion (this card's basis)**: `ToolCatalogSource.LOCAL` had **zero producers repo-wide** (only `ChatService` builds the MCP half of the catalog); the local catalog = 56 groups / **~182 tool slots** (SSH 8 / Telegram 14 / Files 14 / ScreenAutomation 11 / Keyboard 8 / Termux 8…), while the expert editor had only **a flat list of ~150 tool names** (no search, no group, no summary). The card text's "`ChatService.kt:1924` bypass" was a Phase-1 line number; today that span is the MCP catalog block ⇒ per ruling A, untouched.

**Change surface**: 7 files / **+561 −5** (2 new files = `LocalToolPalette.kt` 152 lines + `LocalToolPaletteTest.kt` 213 lines; `ToolCatalog.kt` 1 spot; `SettingSubAgentsPage.kt` 4 spots +164; 3 `strings.xml` +8 each).

### A. Pure logic (new file `data/ai/tools/LocalToolPalette.kt`, 152 lines)
- **Input**: `List<LocalToolInventory>` (one `LocalToolOption → List<Tool>` per group; the UI takes each group from the live factory). **Grouping is the caller's job** (only a caller can build the factory); **ordering is not**.
- **Ordering is not rewritten**: `search()` / `matchAll()` delegate straight to the same scorer `ToolCatalog` uses for `tool_search` ⇒ the palette's hits and "the hits given to the model" cannot disagree on **ordering, tie-breaking, or source**.
- **The only write point of `ToolCatalogSource.LOCAL`** (the very reason for this card); `LocalToolPaletteHit.source` reads from the **catalog entry**, and the UI displays that (`LOCAL`) — not a label the UI invented.
- Edges: same-named tools belong to the **first** group encountered (a row must point at one concrete group; order = the group list's reading order); empty names dropped (the model cannot address them anyway); the group list dedupes by first occurrence.
- The summary = the description's **first non-blank line + whitespace collapsed** (tool descriptions are `trimIndent()` blocks written for the model); **no truncation** — the 180-char cap belongs to the model-facing `ToolSearchOutcome`; the UI ellipsizes.
- Fully pure: no Android, no `Context`, no `R`, no coroutines.

### B. The catalog (`ToolCatalog.kt`, 1 spot, 13 lines)
- `matchAll`: `private` → `internal`, **the function body unchanged**. The 8-hit cap is the **response budget** for the model, not the bound for a human scrolling a list; the palette uses it for ordering and caps itself (`TOOL_PALETTE_MAX_HITS = 30`). `search`'s 8-hit cap / scoring / tie-breaking all as they were.

### C. UI (`SettingSubAgentsPage.kt`)
- A **palette section** under the surface section's title: title + note + search box; with an **empty query** it shows the catalog's size (`%1$d groups · %2$d tools`); with a query it lists hit rows (cap 30).
- Row = `name` + the `LOCAL` badge (`Tag(INFO)`, copy from `hit.source.name`) + a second line `group title · summary` (2-line ellipsize); the row switch = **the same** per-tool disable (the palette is a second road to the existing state, not a third state).
- Group off: grey note + "Enable this group" (`ownLocalTools().toggleLocalTool(group, true)` — the user asked for exactly this group; no guessing of a starting set).
- The catalog is taken **group by group** from the live factory (56 calls, pure object construction, once per sheet opening), and a `runCatching` failure hides the whole section (the sheet must not die with it); the inherit state shares the disable-candidate pool's convention below (`localToolGroups ?: all` ⇒ treat as all on).
- The new private `ToolPaletteRow` (`PickerRow` is "switch + two lines of text" — it fits neither the badge nor the group-enable hint); the existing `localToolFactory` declaration **moved up** to avoid a duplicate declaration in the same scope.

### Verification, hard evidence
- **CI both runs green on the first round**: push `37023857675` + PR `37023872694`; post-merge master push `37026065794` **success**.
- artifact `unit-test-report` verified: repo-wide **2103 tests / 0 failures / 0 skipped** (2088 → **+15**, exactly the new test count); per class confirmed `LocalToolPaletteTest` **15/0/0**.
- **The local harness `p205/harness.py`**: real `kotlinc` + JUnit4 ⇒ **`OK (40 tests)`** = the existing `ToolCatalogTest` 25 (regression) + the new 15. ★ The `LocalToolOption` stub was still **generated by parsing the real `LocalTools.kt`** (56 groups); this card added three minimal stubs (`Tool` / `InputSchema` / `UIMessagePart`), each annotated in the file header with why it is a stub (the real `Tool.kt`'s `systemPrompt` drags in `provider.Model` + `ui.UIMessage`). `SettingSubAgentsPage.kt` (Compose) not compiled; went to CI.
- Static self-checks: the triple `strings.xml` key counts **2599 / 2292 / 2218** (P2-06c was 2591 / 2284 / 2210, +8 each ✓), zero duplicate key names across the three files, the 8 palette keys **set-identical** in all three languages, and all **107 `R.string` references** on the editor page resolvable.
- `git diff` verified: **`ChatService.kt` is not in the change list** (red line).

### New pitfalls / techniques
- ★ **`artifact.py`'s download target must be named per artifact**: v1 wrote every artifact to the same `/tmp/p205/art.zip`, and the loop's last round was the 337 MB `apk-debug` ⇒ the stats script opened an APK and **silently printed nothing** (not a failure — querying the wrong file). Lesson: filter artifacts with `--name` first; never reuse one path on disk.
- ★ **`vps.sh` + heredoc still eats stdin**: inside `sh vps.sh "python3 - <<'EOF' …"`, `\` escapes get eaten by the outer shell too (this time reporting `unexpected character after line continuation character`). All multi-line python is **written to disk first, then base64-uploaded and run** (`selfcheck.py` / `count.py` did exactly this).
- A palette that must "search the whole local directory" cannot dodge `ToolCatalog.search`'s 8-hit cap; the fix was **promoting `matchAll` from `private` to `internal`** (one line + a comment) rather than reimplementing the scoring in the UI — **"ordering has exactly one home"** is a discipline worth more than "touch one fewer file".

## P2-07 completion record (2026-10-02, PR #28 / squash `e2aacb1e`, **CI both runs green**)

**Rulings (user ask_user, all A)**: ① assistant-level `Assistant.orchestrationTokenBudget: Long? = null` (default unlimited); concurrency reuses the existing `maxConcurrentSubAgents` (default 3 / cap 8; this card adds the UI), **without** a separate children-count field; ② the expert's `AgentDefinition.tokenBudget` **overrides** the parent assistant's budget, null = inherit; ③ UI location = the assistant's "Basic settings" page; ④ the expert editor gains a `tokenBudget` field.

**Change surface**: 8 files / **+339 −1** (2 new files = `OrchestrationBudget.kt` + `OrchestrationBudgetTest.kt`; `Assistant.kt` +9; `AssistantBasicPage.kt` +122; `SettingSubAgentsPage.kt` +23; 3 `strings.xml` +10 each).

### A. Data (`Assistant.kt`)
- At the end, `orchestrationTokenBudget: Long? = null`, annotated `@EncodeDefault(NEVER)` ⇒ assistants that never touch the setting stay **byte-identical** in the DB; the default is exactly P2-07's pre-behavior.

### B. Pure logic (new file `data/usage/OrchestrationBudget.kt`)
- `effectiveBudget(assistant, expert)`: the expert's value when set, else the assistant's; both null = unlimited (D8).
- `exceeded(used, budget)`: `used >= budget` (**at the cap = refuse dispatch**, used by P2-13); a null budget never exceeds.
- `remaining(used, budget)`: the remainder clamped to 0; **null ≠ 0** ("unlimited" and "spent out" must not share a shape).
- Fully pure: no Room / coroutines / Android. **Reading still belongs to** `UsageLedger.tokensForOrchestration` + `UsageRecordDao.tokensForParentRun` (existing since P2-11; untouched here).

### C. UI
- `AssistantBasicPage` gained a card: `per-orchestration token ceiling` (empty = unlimited) + `concurrent sub-agent count` (committed on focus loss, clamped 1..8). ★ The concurrency field had been persisted since Phase 11 but **never surfaced**; this card adds it.
- `SettingSubAgentsPage`: the `tokenBudget` field (empty = null = inherit the parent). ★ The column had been reserved since P2-06a with draft / write tools / repository wired end to end — **only the control was missing**.

### Verification, hard evidence
- **CI both runs green**: push `37031657556` + PR `37031663179`; post-merge master push `37033442195` **success**.
- artifact `unit-test-report` verified: repo-wide **2118 tests / 0 failures / 0 skipped** (2103 → **+15**, exactly the new test count); per class confirmed `OrchestrationBudgetTest` **15/0/0**.
- **The local harness `p207/harness.py`**: real kotlinc + JUnit4 ⇒ **`OK (15 tests)`**. ★ This card is pure files, **zero stubs** (vs P2-05's 3).
- Static self-checks: the triple `strings.xml` key counts **2609 / 2302 / 2228** (P2-05 was 2599 / 2292 / 2218, +10 each ✓), zero duplicate key names, the 10 new keys **set-identical** in three languages, and both pages' `R.string` references fully resolve (AssistantBasicPage 57 / SettingSubAgentsPage 109, 0 missing).
- `git diff` verified: **`ChatService.kt` / `GenerationLoop.kt` not in the change list** (red line).

### New pitfalls / techniques
- ★★ **Multiple edits to one file must "accumulate"**: the patcher v1 did `pending[path] = body.replace(old, new, 1)` recomputing from the **original** body each time ⇒ a later edit to the same file **overwrote** an earlier one (BasicPage's `SubAgentDefaults` import and the Sheet's two Compose imports were lost) while every anchor / guard check **passed** (each edit alone was legal). Fixed with `originals` (guards use the original) + `pending` (serial accumulation). **Lesson: a unique anchor ≠ correct state.**
- ★ **Apostrophes in en strings must be escaped `\'`**: `expert's` / `assistant's` were unescaped ⇒ `mergeDebugResources` failed outright (AAPT2's "Invalid unicode escape sequence in string", reporting the **misaligned** line 2153, not the real one) — a wasted CI round. Existing strings in the same file all use `\'`. **Scan for `'` before touching strings.**
- `assistant_page_orchestration_budget_limit` uses `%1$s` + `budget.toString()` (not `%d` with a Long, dodging lint's format-type check).

**Next card = P2-08** (keep-alive: the FGS during orchestration — a foreground service while a child run is active, withdrawn at the end; red line = **no service without an active run**, never resident).

## P2-08 completion record (2026-10-03, PR #29 / squash `6cb3559b`, **CI three runs green**)

**Rulings (user ask_user, all A)**: ① keep-alive **covers only sub-agent runs** (held throughout `SubAgentEngine.executeRun`); the cron / workflow / Telegram paths untouched; ② the notification **adds no new copy**, reusing the existing live-update notification (zero string surface).

**Change surface**: 4 files / **+235 −4** (★ **no new files** — upstream already had `ForegroundWorkTrackerTest.kt`; this card **extends** rather than overwrites: the 2 existing cases kept verbatim + 6 new cases).

### A. The gap (recon, evidenced)

The keep-alive mechanism **already existed** (`ForegroundWorkTracker` reference counting + `ChatGenerationForegroundService`), but **only ChatService's generation jobs held it** (4 acquires, all user-session generation). Sub-runs run on `appScope` and hold no FGS reference at all ⇒ a `run_in_background=true` sub-run, after the parent turn ends, is kept alive by ChatService's generation side effects only during **the seconds it calls the LLM**; tool execution / waiting for a concurrency slot / the up-to-5-minute wait before notifying the parent have **no keep-alive in those gaps** — exactly the windows where the platform may freeze or reclaim the process (`AgentRunBootRecovery` can only record a `process_lost` after the fact).

### B. Wiring

- `SubAgentEngine.executeRun` split into "take the claim → `try { runSubAgentBody(...) } finally { release() }`", **the original body untouched** ⇒ success / failure / cancellation / timeout / the three early returns are **all** covered.
- `ChatService.retainForegroundForActiveRun(): () -> Unit` = one acquire of **the same tracker**. **No new service, no Manifest change, `ChatGenerationForegroundService` untouched**.
- `ForegroundWorkTracker`: the private counter `activeCount` → `holders`, plus a read-only `val activeCount`, KDoc added. **The counting semantics unchanged**.

### C. The red line is guaranteed by the reference count itself

The service's start/stop is decided by **the same counter**: the first claim starts it, the last claim stops it ⇒ ① ending an orchestration **cannot** stop the service while something still generates; ② the count reaching zero **cannot** leave the service resident (with no active run the service always withdraws).

### Verification, hard evidence

- **CI three runs green**: push `37091194979` + PR `37091205626`; post-merge master push `37091872218` **success**.
- artifact `unit-test-report` verified: repo-wide **2124 tests / 0 failures / 0 skipped** (2118 → **+6**, exactly the new cases); per class confirmed `ForegroundWorkTrackerTest` **8/0/0** (2 existing + 6 new).
- **The local harness `p208/harness.py`**: real kotlinc + JUnit4 ⇒ **`OK (8 tests)`** (`ForegroundWorkTracker` depends only on `java.util.concurrent.atomic`: zero stubs, zero Android, zero coroutines).
- **`p208/selfcheck.py` 14/14 PASS**: the claim's single acquisition point, the `finally` single release point, the body split without touching run logic (early returns / `SubAgentSurface.release` still present), the tracker rename with no leftovers, and no third FGS start point in `ChatService`.

### New pitfalls / techniques

- ★★ **`ls` the target path before writing a "new file"**: this card planned to create `ForegroundWorkTrackerTest.kt`; the patch ABORTed outright (`refusing to overwrite existing …`) — upstream **already had** the file (2 cases). Changed to **extending** the existing file (originals kept + 6 appended): a smaller diff, and nobody else's tests get eaten. The guard script's "refuse overwrite" really did prevent an incident this time.
- ★ **An artifact's `archive_download_url` must not carry `Authorization` after redirect** (Azure blob 401s directly): `urllib` carries headers through to the 302 target; switch to `curl -sSL` (curl strips Authorization across hosts), or do two steps via `.../artifacts/{id}/zip`.
- ★ `jq` parsing `actions/runs` can hit `parse error` when one run's fields contain control characters (the watch script went mute) ⇒ status queries moved to stdlib `json` (`p208/check_ci.py`).
- This card had **zero UI, zero strings, zero Manifest**: the acceptance (screen lock/backgrounding during orchestration does not interrupt; the notification disappears) can only be device-tested; the documented hard evidence is "counting semantics + CI green".

**Next card = P2-12a** (ledger attribution and display · sub-card 1: streaming capture completion).

## P2-12a completion record (2026-10-03, PR #30 / squash `10cd571f`, **CI three runs green**)

**Rulings (user ask_user, all A)**: ① fix F1 first in this card; ② the attribution key = a time window; ③ split into 4 sub-cards; ④ the orchestration tree's entry = the Statistics page.

### The gap (recon, language-level proof)

P2-11's capture decorator `UsageRecordingProvider` is `Provider<T> by delegate` and **overrides only `generateText`**; `streamText` passes straight through. But the main turn **defaults to streaming** (`Assistant.streamOutput = true` → `GenerationLoop` uses `providerImpl.streamText`), and `UsageCallContext` wrapped only the non-streaming branch ⇒ **ordinary chat (including tool turns) had not a single row in `usage_records`**; only TITLE/SUGGESTION/COMPACTION/TRANSLATION and assistants with `streamOutput=false` had records. P2-11's documented premise ("all paths eventually call generateText") **does not hold for streaming**.
★ Additional fact: `ChatCompletionsAPI` already requests `stream_options.include_usage=true` and the decoder emits `StreamChunk.Usage` ⇒ fix it and the data appears.

### Change surface (4 files, +229 −11; 2 new files)

- `data/usage/UsageRecordingProvider.kt`: a new `streamText` override → wrapping the flow with `recordUsageOnce`; `UsageCallContext` is read **eagerly** (the flow may be collected later/retried); `generateText`/`streamText` converge onto the same `recordCall`; the non-streaming path `streaming=false`, behavior byte-identical.
- `data/usage/UsageStreamRecorder.kt` ✨ (pure): `Flow<T>.recordUsageOnce(select, record)` — elements pass through as-is; merged under the same rules as `TokenUsage.merge`; exactly one row written on normal completion; no usage / failure / cancellation ⇒ nothing written; repeated collection never double-writes; `record` exceptions are swallowed, `CancellationException` rethrown.
- `data/ai/GenerationLoop.kt`: the streaming call site wrapped in a `UsageCallContext` shaped like the non-streaming one (`stepIndex>0` ⇒ TOOL_LOOP else MAIN; with conversationId/assistantId).
- `test/.../data/usage/UsageStreamRecorderTest.kt` ✨: 5 cases.

### Verification, hard evidence

- **CI three runs green**: push `37093470273` + PR `37093477515`; post-merge master push `37094247629` **success**.
- artifact `unit-test-report` verified: repo-wide **2129 tests / 0 failures / 0 skipped** (2124 → **+5**); per class confirmed `UsageStreamRecorderTest` **5/0/0**.
- **The local harness `p212/harness.py`**: real kotlinc + JUnit4 ⇒ **`OK (5 tests)`** (zero stubs; `Usage.kt` depends only on kotlinx.serialization).
- **`p212/selfcheck.py` 18/18 PASS**.

### New pitfalls / techniques

- ★ **`merge` is a top-level extension of `ai.core`; cross-package use needs an explicit `import com.divinemaginmc.ai.core.merge`** (`TokenUsage?.merge`) — the harness's first round failed to compile on exactly this (`unresolved reference 'merge'`); everything else was right. Lesson: when reusing an extension from elsewhere, move the import along with it.
- ★ A side **behavior spillover** (acceptable): the connection test `ProviderConnectionTester` also goes through `providerManager.getProviderByType` ⇒ its streaming half now records a row too (purpose=UNKNOWN). Since the non-streaming half already recorded, this is consistency, not a regression; UNKNOWN is exactly the "unwired paths must be visible" design.

**Next card = P2-12b** (the turn view: footer upgrade + expandable per-call + estimate vs real labeling; attribution key = the time window).

## P2-12b completion record (2026-10-03, PR #31 / squash `e2a14cef`, **CI both runs green**)

**Rulings (user ask_user, all A + one verified revision)**: ① prefer the ledger; fall back to the existing `message.usage` when the window has no records (behavior unchanged); ② inline expansion (`AnimatedVisibility`); ③ explicit parameter threading; ④ provider-reported cost = real, price-table-derived = estimated (`~` prefix); ⑤ all records in the window count, distinguished by purpose label; ★⑥ **the window = `[this node's createdAt, next node's createdAt)` (open-ended on the last node) + exclude purposes `TITLE`/`SUGGESTION`**.

### The gap (recon, evidenced)
The footer read only `message.usage`, which comes from `StreamChunkHandler`'s **overwriting** `TokenUsage.merge` ⇒ a turn containing tool calls displayed only the **last** call's numbers (P2-11 defect A3). The ledger has one row per round trip; only summing the turn's window reveals the whole turn.

### A. Why the window semantics had to be revised (two hard facts)
- ★**Streaming records land after `finishedAt`**: the provider sends the `Finish` block first → `StreamChunkHandler` immediately stamps `message.finishedAt`; the stream flow ends and only then does `recordUsageOnce` write ⇒ a strict `[createdAt, finishedAt]` would **miss every streaming record** (the default path). Hence the window closes at the **next node's** `createdAt` (naturally absorbing the tail latency, without leaking into the next turn).
- ★**Title/suggestion bleed-in**: after a turn, `ChatService` immediately `launchAuxJob(SUGGESTION)` (every turn) / `TITLE` (first turn); both carry `conversationId` and land in the same span ⇒ a time window cannot separate them; they must be excluded by purpose, or every turn overcounts by one.
- ★**Refresh timing**: ledger rows land after `finishedAt` is persisted ⇒ besides re-querying by node timestamps, `turnUsages` must **query again** when `conversationJob` goes idle (`combine(conversation, conversationJob)`), or a just-finished turn sticks in the fallback state until the next message.

### B. Change surface (15 files, +676 −2; 3 new files)
- `data/usage/UsageTurnView.kt` ✨ (pure): `UsageTurnWindow` / `UsageCallView` / `TurnUsageView` (with `estimatedCostOnly`) + `UsageTurnViewFactory` (`windowsFor` window slicing / `isTurnCall` filtering / `aggregate` summing / `map`). Cache hits sum **only over rows that reported the cache fields** (`cachedTokensReported`); a missing price is always `null`, never 0.
- `UsageRecordDao.forConversation` + `UsageLedger.recordsForConversation`: bounded per-conversation reads (`QUERY_LIMIT`).
- `ChatVM.turnUsages` ✨: `messageId -> TurnUsageView`; `combine(node timestamps, is conversationJob busy)` → `distinctUntilChanged` → `flatMapLatest` DB query → `stateIn(WhileSubscribed(5_000L))`; read failure ⇒ an empty map (fallback).
- `ui/.../message/ChatMessageTurnUsageLine.kt` ✨: collapsed `N calls` + input (with hit rate)/output/cost + an expand arrow; expanded, it lists each call (purpose · input→output · cache · cost · duration). Cost: provider-reported as-is; price-table-derived with `~`.
- `ChatMessageNerdLine` gained an optional `turnUsage`: with ledger rows → the turn view; without → **the old single-call footer byte-identical** (the old branch runs only when `turnUsage == null && usage != null`).
- Threading: `ChatPage` (`vm.turnUsages.collectAsStateWithLifecycle()`) → `ChatList` (two signatures + forwarding) → `ChatMessage` → `ChatMessageNerdLine` (each gains an optional parameter; other call sites unaffected).
- `ViewModelModule` injects `usageLedger`; 13 strings × three languages.
- ★**Existing tests, knock-on**: `UsageRecordDao` gained a method ⇒ the `UsageCallRecorderTest.FakeDao` double must implement `forConversation` (or CI's `compileDebugUnitTestKotlin` fails).

### C. Verification, hard evidence
- **CI both runs green**: push `37098569754` + PR `37098572227`; post-merge master push `37099344046` **success**.
- artifact `unit-test-report` verified: repo-wide **2142 tests / 0 failures / 0 skipped** (2129 → **+13**); per class confirmed `UsageTurnViewTest` **13/0/0**.
- **The local harness `p212b/harness.py`**: real kotlinc + JUnit4 ⇒ **`OK (13 tests)`** (zero stubs; `UsageTurnView` depends only on `UsageRecordEntity`(room-common) + `UsagePurpose`).
- **`p212b/selfcheck.py` 55/55 PASS**: red-line files untouched, anchors unique, trilingual key counts and sets, all `R.string` references resolve, and **`data.usage` imports must resolve to real declarations**.

### New pitfalls / techniques
- ★★**File name ≠ class name**: the new file is `UsageTurnView.kt` but the class is `TurnUsageView` ⇒ writing `import ...UsageTurnView` in ChatVM fails to compile (`ChatVM.kt:39 Unresolved reference`). The local harness compiles only pure files and **cannot catch this** ⇒ a new self-check "a `data.usage` import must resolve to a real declaration in that package" (it caught this one immediately). Lesson: **local-harness blind spots must be covered by structured self-checks**.
- ★★**Changing an interface requires updating the test doubles**: after adding a method to `UsageRecordDao`, `UsageCallRecorderTest.FakeDao` did not implement it ⇒ `:app:compileDebugUnitTestKotlin FAILED` (the first CI round compiles only main sources; the second compiles test sources — so **one CI run exposed the problem in two halves**). Before changing a DAO/interface, `grep ": XxxDao"` for doubles.
- ★ **amend + force-push to fix the same card's commit**: `git add -A && git commit --amend --no-edit && git push --force <token-url> <branch>` (one commit per card; the standing practice before squash merge).
- ★ Artifact retrieval and counting as in 12a (`curl -sSL` strips Authorization, stdlib json, filter by name).

## P2-12c completion record (2026-10-03, PR #32 / squash `4c06a69a`, **CI both runs green**)

**Rulings (user ask_user, all A)**: ① add a "Usage ledger" section, **existing cards untouched** (two sources, different windows, never summed); ② the assistant dimension: the row carries `assistantId` → if not, resolve the conversation's assistant via `conversationId` → else "unknown"; ③ the purpose dimension **lists everything** (including `TITLE`/`SUGGESTION` — 12b's exclusion applies only to "turn attribution"); ④ one card per dimension: Top-N rows + share bars + tokens + cost, expandable to all; ⑤ the window is fixed at **90 days** (= the ledger's retention window); ⑥ cost as in 12b (provider-reported raw; price-table-derived with `~`).

### The gap (recon, evidenced)
The Statistics page previously **read only `message.usage`** (`MessageNodeDAO.getTokenStats` doing `json_extract` from the `message_node.messages` JSON), with **zero ledger integration** ⇒ it could count tokens but could not answer "who / which day / what purpose / which model spent them".

### A. Three hard facts that fixed the semantics
- ★**`assistantId` is filled only for main turns**: a repo-wide `grep UsageCallContext(` shows only `GenerationLoop.kt:1468` (MAIN / TOOL_LOOP) carries `assistantId`; `ChatService`'s TITLE / SUGGESTION / COMPACTION carry only `conversationId`, and `TranslationHandler` carries neither ⇒ auxiliary rows always have a null `assistant_id`. The ledger and `ConversationEntity` live in two DB files that cannot SQL join ⇒ the assistant fallback resolves on the Kotlin side.
- ★**The ledger ≠ the message tables**: it keeps only 90 days, and before P2-12a streaming had zero records ⇒ replacing the existing cards would make the numbers go backwards. So: **additive only**.
- ★**Bounded reads are mandatory**: `QUERY_LIMIT=1000` is too small ⇒ a new `STATS_QUERY_LIMIT=20000`, reusing the existing `UsageRecordDao.since` (**no DAO change ⇒ the `UsageCallRecorderTest.FakeDao` double untouched**).

### B. Change surface (8 files, +899; 2 new files)
- `data/usage/UsageStatsView.kt` ✨ (pure): `UsageStatBucket` (with `totalTokens` / `cacheHitRate` / `estimatedCostOnly`) + `LedgerStatsView` (four dimensions + `total` + `shareOfTokens`) + `UsageStatsFactory.build(records, zone, assistantOfConversation)` (grouping four ways; unknown keys `"unknown"`; a null cost never becomes 0; cache sums only over `cachedTokensReported` rows).
- New test `data/usage/UsageStatsViewTest.kt`, **22 cases**.
- `UsageLedgerDefaults.STATS_QUERY_LIMIT` + `UsageLedger.recordsSince(sinceMs, limit)` (reusing `dao.since`).
- `StatsVM`: injects `usageLedger`; new `ledgerStats` (null = not loaded / read failed ⇒ the section does not render) + `assistantNames` (id → name); `loadLedger()` reads 90 days + `conversationDAO.getAll().first()` to build the conversation → assistant map (best effort).
- `StatsPage`: a new `LedgerStatsSection` + `LedgerBucketCard` + `LedgerBucketRow` (share bars) + `ledgerCostText` + `purposeLabelRes`; `formatCost` reused cross-package (same-module `internal`).
- 13 strings × three languages (including 12b's missing `chat_message_usage_purpose_title` / `_suggestion`).

### C. Verification, hard evidence
- **CI both runs green**: push `37102306888` + PR `37102309515` (sha `736c6072`); post-merge master `4c06a69a`.
- artifact `unit-test-report` verified: repo-wide **2164 tests / 0 failures / 0 skipped** (2142 → **+22**); per class confirmed `UsageStatsViewTest` **22/0/0**.
- **The local harness `p212c/harness.py`**: real kotlinc + JUnit4 ⇒ **`OK (22 tests)`** (zero stubs).
- **`p212c/selfcheck.py` 122/122 PASS**: red lines untouched, anchors unique, all `R.string` resolve, **no duplicate keys within one file**, and **`data.usage` imports resolve to real declarations**.

### New pitfalls / techniques
- ★★**Do not repeat existing lines inside a string anchor's new text**: inserting the new `title` / `suggestion` before `purpose_unknown`, the new text re-wrote the **already existing** `purpose_translation` ⇒ resource merge `Found item String/... more than one time`, `:app:packageDebugResources` failed on the first round. **Self-check added**: "no duplicate keys within one file".
- ★★**After editing a stage file you must re-run put.sh**: the fixed version was pushed alone via base64 and ran the harness, but `/tmp/p212c/files` was not synced ⇒ the later "reset + replay patch" re-applied the old stage, and **the second CI round** exposed it at `:app:compileDebugUnitTestKotlin`. **The stage is the single source of truth; edit it and re-upload.**
- ★ `assertEquals(Float, Float, Double)` has no such JUnit overload: the delta must be `1e-6f`. Local kotlinc and CI reported the same error (the harness could have caught it; it leaked to CI only because the stage was out of sync).
- ★ Reused: `curl -sSL` strips Authorization, stdlib json (jq parse errors), artifacts filtered by name.

## P2-12d completion record (2026-10-03, PR #33 / squash `395ac707`, **CI both runs green**)

**Rulings (user ask_user, all A)**: ① this card adds the sub-run attribution writes (fixing P2-13's input along the way); ② the tree skeleton = `agent_runs` (`kind=subagent`), tokens/cost summed by `run_id`; ③ the entry = a Statistics-page "Orchestration tree" card (grouped by parent conversation, expandable); ④ scope = the last 50 runs.

### The gap (recon, evidenced)
`usage_records.run_id` / `parent_run_id` existed since P2-11, read by both the orchestration tree and P2-13, **but not one of the repo's 6 `UsageCallContext(...)` sites filled them** (GenerationLoop carried only conversationId/assistantId; ChatService's three sites only conversationId; TranslationHandler neither) ⇒ sub-agent calls persisted with both fields null: the "parent→child" tree had zero data source, and `tokensForParentRun()` stayed 0 (the P2-07 ceiling was decorative).

### A. Why the injection point is a registry
A sub-agent enters the chat pipeline via `chatService.sendMessage(child conversation)`, and **the generation job runs on `appScope.launch`** ⇒ the dispatcher's `withContext` cannot reach that job. So, mirroring `HeadlessConversations`: a new `UsageRunContexts` (process-level `conversationId → Attribution(runId, parentRunId, purpose)`), read by `GenerationLoop` when building the ambient context.
★ Boundary: `ChatService`'s TITLE/SUGGESTION/COMPACTION and `TranslationHandler` are **untouched** (red line) ⇒ those auxiliary rows keep a null `run_id` and stay out of orchestration accounting (the budget counts only sub-runs inside the orchestration — an acceptable semantic).

### B. Change surface (11 files, +968 −2; 4 new files)
- `data/usage/UsageRunContexts.kt` ✨ (pure): `Attribution` + `mark/get/unmarkRun/unmarkConversation/clear`; default `purpose = SUBAGENT`; **overwrites clear both directions** of the mapping.
- `data/usage/OrchestrationTree.kt` ✨ (pure): `OrchestrationNode` / `OrchestrationTree` (`childCount`/`totalTokens`/`providerCostUsd`/`costMicros`/`latestAtMs`/`hasRunningChild`) + `OrchestrationTreeFactory.build(runs, records, maxTrees=20)`; only `subagent` rows become nodes, grouped by `parentRunId`; **runs without ledger rows still appear** (0 calls); **missing prices never become 0**; the label parses from `metadata_json`, falling back to `domainId.take(8)`.
- New tests `UsageRunContextsTest.kt` **8 cases** + `OrchestrationTreeTest.kt` **18 cases**.
- `SubAgentEngine.kt`: beside `HeadlessConversations.mark`, a `UsageRunContexts.mark(conv.id, runId, parentChatId)`; `executeRun`'s `finally` calls `unmarkRun(runId)`.
- `GenerationLoop.kt` (**deliberately changed**): both the streaming and non-streaming sites do `val usageAttribution = conversationId?.let { UsageRunContexts.get(...) }`, written into `UsageCallContext` (purpose honors `usageAttribution?.purpose`; runId/parentRunId carried along). Interactive conversations resolve null ⇒ the context is byte-identical.
- `StatsVM.kt`: injects `AgentRunRepository`; `orchestrationTrees` (null = not loaded) + `conversationTitles`; `loadOrchestration()` reads the last 50 runs + `recordsSince(min(createdAtMs))` (reusing 12c; **no DAO change ⇒ the double untouched**).
- `StatsPage.kt`: `OrchestrationSection` / `OrchestrationTreeCard` / `OrchestrationChildRow` (status dot + label + status + call count + tokens + cost, expandable).
- 9 strings × three languages (`stats_page_orchestration_*`).

### C. Verification, hard evidence
- **CI both runs green**: push `37104995022` + PR `37105001462` (sha `708c99e4`); post-merge master `395ac707`.
- artifact `unit-test-report` verified: repo-wide **2190 tests / 0 failures / 0 skipped** (2164 → **+26**); per class confirmed `OrchestrationTreeTest` **18/0/0** and `UsageRunContextsTest` **8/0/0**.
- **The local harness `p212d/harness.py`**: real kotlinc + JUnit4 (zero stubs; compiling `UsageRunContexts` + `OrchestrationTree` + `UsagePurpose` + `UsageRecordEntity` + `AgentRun`) ⇒ **`OK (26 tests)`**.
- **`p212d/selfcheck.py` 149/149 PASS**: red lines untouched, **deliberate-change asserts** (GenerationLoop/SubAgentEngine must be in touched), anchors unique, trilingual key sets and no duplicates, all `R.string` resolve, and **`data.usage` imports resolve to real declarations**.

### New pitfalls / techniques
- ★★**Bidirectional mappings must be cleared on both sides**: `UsageRunContexts.mark` initially cleared only "the new run's old conversation" side, missing "this conversation's old run's reverse mapping" ⇒ after an overwrite, `unmarkRun(oldRun)` would **wrongly delete the new entry**. The local harness caught it in the first round (26 cases, 1 failure). Lesson: **replacing a one-to-many mapping means maintaining both directions**.
- ★ Reused: **the stage is the single source of truth** (after editing `UsageRunContexts.kt`, re-`put.sh` over the REPO before the harness); `curl -sSL` strips Authorization; stdlib json (jq parse errors); artifacts filtered by name.
- ★ This card **deliberately breaks** the "touch GenerationLoop sparingly" red line: the ambient `UsageCallContext` is built only at the model call sites, which live in GenerationLoop — without the change there is no run attribution.

## P2-13 completion record (2026-10-03, PR #34 / squash `217df6b7`, **CI three runs green**)

**Rulings (user ask_user, all A)**: ① used = **conversation-level accumulation** (the in+out sum of `usage_records.parent_run_id = the parent conversation id`, reusing `tokensForParentRun` ⇒ **zero DAO changes**); ② the refusal envelope **reuses `error` + `detail`** (`budget_exceeded`, same shape as the existing `global_cap_reached` / `assistant_cap_reached`, with detail carrying used / budget / overage); ③ feedback fields = `tokens_in` / `tokens_out` (backfilling the fields nobody had ever written since Phase 11) + `calls` (model round trips, distinct from the tool rounds' `trip_count`); ④ **background runs' wake-up messages also carry a one-line usage summary**.

**Change surface**: 8 files / **+390 −0** (4 new files = `OrchestrationGate.kt` 68 + `RunUsageSummary.kt` 59 + two tests 68/92; `SubAgentEngine.kt` +97; `SubAgentRun.kt` / `SubAgentTools.kt` / `AppModule.kt` +2 each).

### A. The gap (recon, evidenced)
- `OrchestrationBudget` (P2-07, with 15 unit tests of its own) had **zero production call sites** since landing — `dispatch` only did the recursion guard / request validation / concurrency cap and never read the ledger ⇒ the ceiling was decoration.
- `SubAgentRun.tokensIn/tokensOut` existed since Phase 11 and `encodeRun` always encoded them, but **nothing in the repo ever wrote them** ⇒ the dispatch tool always returned `0 / 0` to the parent.
- Only after P2-12d actually filled `usage_records.run_id / parent_run_id` did both spots become **fixable**.

### B. Where the gate lands, and why
`SubAgentEngine.dispatch` is the only choke point (tools / workflows / external automation / future callers all go through it), and the `DispatchResult.Reject → errEnv` envelope channel already exists. Position = **after request validation, before the concurrency cap** (over-budget is refused by policy, not by capacity).
- The ceiling: `OrchestrationBudget.effectiveBudget(parentAssistant.orchestrationTokenBudget, expert.tokenBudget)` (the expert overrides the parent, D8).
- **Short circuit**: no assistant ceiling and no named expert ⇒ **return immediately; not even the settings/expert reads happen** ⇒ devices without budgets configured are byte-identical to today.
- `parentChatId == null` (cron / workflow / external automation) ⇒ no orchestration root, **no gate**.
- All reads in `runCatching`: ledger/settings jitter ⇒ **degrade to "don't refuse"** (telemetry must not create new failure modes).
- Refusal considers only **already spent**, never predicting this call's cost — so "the call that pushes the tree over the line" is always **the next** one refused (the D8 contract verbatim). At the cap = refuse: `used >= budget`.

### C. Feedback: why it must be written before the terminal state
`SubAgentRun` freezes once terminal, and the wake-up message reads the same entry ⇒ `attachRunUsage` runs **before** the terminal state is written (one call on each of the timed-out / succeeded / thrown terminal paths).
- The read = `usageLedger.recordsForConversation(child conv.id)` **filtered by `runId`** (rather than a new DAO query on `run_id`) ⇒ **zero DAO changes ⇒ the `UsageCallRecorderTest.FakeDao` double untouched**.
- Filtering by `runId` is mandatory: the child conversation also contains rows it did not pay for (title generation has no run id — a boundary 12d deliberately left); without filtering, every run would be inflated.
- The entity's `input_tokens` / `output_tokens` are **Int**; the sum explicitly widens with `.toLong()` (one test each guards this).

### D. Verification, hard evidence
- **CI three runs green**: push `37107283538` + PR `37107291788` (sha `e036b2da`); post-merge master push `37108064782` → `217df6b7`.
- artifact `unit-test-report` verified: repo-wide **2206 tests / 0 failures / 0 skipped** (2190 → **+16**); per class confirmed `OrchestrationGateTest` **9/0/0** and `RunUsageSummaryTest` **7/0/0**.
- **The local harness `p213/harness.py`**: real kotlinc + JUnit4 (zero stubs; compiling `OrchestrationGate` + `RunUsageSummary` + `OrchestrationBudget` + `UsageRecordEntity` + `UsagePurpose`) ⇒ **`OK (16 tests)`**.
- **`p213/selfcheck.py` 67/67 PASS**: red lines untouched (`ChatService.kt` / `GenerationLoop.kt` / `UsageRecordDao.kt` / `UsageRecordingProvider.kt` / `UsageCallRecorder.kt` / `OrchestrationBudget.kt` / `strings.xml` all absent from touched), deliberate-change asserts (engine / dispatch tools / run / Koin), anchors unique, `data.usage` imports resolve, and no DAO changes ⇒ the double untouched.
- This card had **no UI and no strings** (`strings.xml` untouched).

### E. New pitfalls / techniques
- ★★ **The patcher's "already patched" guard can hit the text it just inserted**: after the TIMED_OUT site inserts `attachRunUsage(runId, conv.id.toString())`, the SUCCEEDED site's `already_marker="attachRunUsage"` **immediately becomes true** ⇒ that edit ABORTs. Lesson: **a guard marker must be a span only a replay would produce**, or rely solely on "the anchor is unique and appears only in the unpatched state". This time: drop that marker.
- ★ **A half-applied state must be cleaned before replaying**: before replay, `git checkout -- . && git clean -fdq` back to clean master (`git clean -fd` without `-x` never touches the build directory).
- ★ Reused: **the stage is the single source of truth** (after editing `patch.py`, re-`put.sh` before replaying); `curl -sSL` strips Authorization; stdlib json.
- The standard replay, six steps: ① edit the stage locally → ② `put.sh` → ③ on the VPS `git checkout -- . && git clean -fdq` → ④ `patch.py` → ⑤ harness + selfcheck → ⑥ push / PR / CI / squash.

**All ten PHASE2 cards (P2-11 split into 4 sub-cards + P2-01/02/04/05/06 into 3 sub-cards + P2-07/08/12 into 4 sub-cards + P2-13) are closed.** Leftovers are only P2-10 (optional, recursion-guard relaxation) and Phase-1's T-03 fake-proxy retest tail (awaiting a real chained requirement).

---

## P2-14 completion record (2026-10-03, PR #35 / squash `f518a65d`, **CI three runs green**)

Sweeping §9's **four code-side items**; the device-test items (§9.1) and Phase-1's T-03 fake-proxy retest are not in this card.

### A. The four sub-cards

| Sub-card | Item | Change |
|---|---|---|
| **14a** | §9.3 #10 | `SubAgentEngine.dispatch` wires `executionJob.invokeOnCompletion` as the fallback; `markTerminal` split into a non-suspending `markTerminalInRegistry` + `SubAgentStatus.toLedgerStatus()` |
| **14b** | §9.4 #8 | The two encoders move into the new pure file `subagent/SubAgentRunEncoder.kt`; `encodeRuns(List<SubAgentRun>)` gains `tokens_in` / `tokens_out` / `calls`; `SubAgentTools` drops the encoders and the now-unused `addJsonObject` import |
| **14c** | §9.2 #9 | `checkOrchestrationBudget` moves the `parentChatId == null` early return **after** budget resolution, logging `Log.w` and allowing on a hit |
| **14d** | §9.4 #11 | `OrchestrationTree` gains `budget` (the assistant-level ceiling; factory input `budgetOfConversation`) + `hasBudget` / `remaining` / `budgetExceeded`; `StatsVM` supplies the ceiling; `StatsPage`'s orchestration-tree card renders the footer; a new 3-language string `stats_page_orchestration_budget` |

### B. Change surface (11 files, +426 −55)

- New: `subagent/SubAgentRunEncoder.kt` (71), `test/.../SubAgentRunEncoderListTest.kt` (87, 5 cases), `test/.../OrchestrationTreeBudgetTest.kt` (121, 6 cases)
- Changed: `SubAgentEngine.kt` (+89), `SubAgentTools.kt` (−39), `OrchestrationTree.kt` (+31), `StatsPage.kt` (+20), `StatsVM.kt` (+20), the three `strings.xml` (+1 each)
- **Untouched**: `OrchestrationBudget.kt` (called, not changed), `SubAgentRegistry.kt`, `SubAgentRun.kt`, `AppModule.kt`, and every ledger / DAO red-line file.

### C. Three semantic decisions

1. **14a lands in `invokeOnCompletion`, not `executeRun`'s finally**: §9.3's original suggestion was a fallback on `executeRun`, but when "the coroutine is cancelled before it even starts", `executeRun`'s body never runs and neither does its finally — only the completion callback covers that cell, and it also covers suspension points before the try.
2. **14a writes only when non-terminal**: `markTerminal` overwrites unconditionally; a success / failure / timeout already written must not be downgraded by the fallback ⇒ read `registry.get(runId)?.status` first, then decide. The registry flip is synchronized (`StateFlow.update`); only the ledger mirror needs `appScope.launch`.
3. **14c chooses "log" over "refuse"**: no conversation root ⇒ nothing to sum against; refusing would turn "missing anchor" into a brand-new failure mode for that path; allow + warn keeps zero impact and leaves a trace. Today `dispatch`'s only caller is `subagent_dispatch` (which always has a chat id), so the practical impact is still zero.

### D. Verification, hard evidence

- push `37110355416` / PR `37110360533` / master `37111117701`, **three runs green**.
- Artifact verified: **2217 tests / 0 failures / 0 skipped** (2206 → +11).
- Local harness: `OK (33 tests)` (including the existing `OrchestrationTreeTest` 18 cases + the `SubAgentToolsEncodeRunTest` 4-case regression).
- `selfcheck.py` 67/67.

### E. New pitfalls / techniques

1. ★ **The patcher's `already_marker` detonates on "deletion-type" edits**: using the text to be deleted as the already_marker hits itself on the first run (the mirror image of P2-13's trap). Deletion-type edits fall back to **anchor counting** (after the edit the anchor count is 0 ⇒ a replay aborts naturally); only "adding text" gets an already_marker.
2. ★ **"Insert after an existing line" edits must carry an already_marker**: when the anchor survives the insertion (strings like these), an unguarded edit replays into two lines.
3. **Compiling `SubAgentRun.kt` in the harness requires T-04's `SubAgentContextDigest`**: that file drags in `com.divinemaginmc.ai.ui` (Compose), irrelevant to the card ⇒ a 5-line sentinel object (like `MAX_TURNS = 10`) keeps the pure logic testable; the card's only stub.

---

## P2-15 completion record (2026-10-03, PR #36 / squash `e394e221`, **CI both runs green**)

**Nature** = closing §9.2 #7 (second half), not a feature card. **Change surface 4 files / +121 −15** (1 new file). CI: push `37113278363` + PR `37113286116`, both runs green; **2223 tests / 0 failures / 0 skipped** (2217 → +6); local harness **OK (15 tests)**; selfcheck **43/43**. **master is now `e394e221`**.

### A. The gap and the semantics
The parent could see **spent** (P2-13's `tokens_in` / `tokens_out` / `calls`) and the **ceiling** (P2-14d's Statistics page), but not the **remaining** ⇒ it could only hit the wall and read the refusal, never self-throttle early.

Semantics: `remaining = ceiling − spent at dispatch time` (`OrchestrationBudget.remaining`, clamped to 0); **this run is not yet counted** (it has not run; its cost is unknown) — consistent with the gate's pre-flight contract (D8), so "the number the model reads" = "the number the next judgment uses".

### B. Why the gate's read is carried out instead of read again
`checkOrchestrationBudget` already read "ceiling + spent" to decide. The return type `Reject?` → `BudgetGate(refusal, remaining)`, **the decision unchanged** (the same `OrchestrationGate.decide` / the same refusal envelope / the same no-root warn / the same short circuit). `DispatchResult.Ok` gains `budgetRemaining: Long? = null` (default null ⇒ existing constructor sites keep their semantics); `encodeRun` gains the same-named optional parameter, emitting `put("budget_remaining", …)` **only when a ceiling exists**.

### C. Deliberately not done
① The refusal envelope gains nothing (remaining is always 0 there; the detail already says the overage); ② `subagent_get` / `subagent_list` gain nothing (the registry has no ceiling; there is no remaining to report).

### D. Verification, hard evidence
- Local harness: the new `SubAgentRunEncoderBudgetTest`, 6 cases ("no ceiling ⇒ the key does not exist" red-line assert / "0 is still reported" / "does not disturb the run's own counts" / "`encodeRuns` never carries it").
- selfcheck 43/43: the decision statements unchanged + both Ok sites carry remaining + the three allow-and-forget returns return an empty gate + `subagent_get` still calls the no-arg encoder + the ten red-line files untouched.
- CI artifact: `testDebugUnitTest` **2223 / 0 / 0**, the new class 6/0/0.

### E. New pitfalls / techniques
1. **A unique anchor ≠ not yet patched** (a recurrence of P2-06c's old trap): the `BudgetGate` comment block is inserted before `sealed class DispatchResult {`, an anchor that survives replay ⇒ it must carry `already_marker='private data class BudgetGate('`; "replacement-type" edits (signatures, `return null` → `return BudgetGate(null, null)`) are naturally guarded by "the anchor disappears".
2. **The two `Ok(...)` constructor sites are shaped alike** (background / foreground) ⇒ anchors must carry context (the former a comment line, the latter `}\n    }`) to be unique individually.

---

## P2-26 completion record (2026-10-04, PR #47 / squash `e45e383c`, **CI both runs green**)

**Nature** = closing D6's remainder (no SQL / DAO changes). **Change surface 8 files / +121 −8**. CI: push `37144065910` + PR `37144070287`, both runs green; **2245 tests / 0 failures / 0 skipped**; local harness **OK (35 tests)**; selfcheck **12/12**.

### A. The gap
`ACCEPT-FIX.md` records it plainly: P2-19 added tok/s only to the **message-page footer**; the Statistics page's four dimension cards (by day / purpose / model / assistant) were skipped because `UsageStatBucket` did not aggregate latency. The ledger's `usage_records.latency_ms` was already persisted ⇒ only aggregation was missing.

### B. Deliverables
`UsageStatBucket` gains `measuredOutputTokens` / `generationMs` (**no default values**, making the compiler name every constructor site) + a computed `tokensPerSecond: Double?`; `UsageStatsFactory.Acc` accumulates both only over rows that **reported latency**; `UsagePurposeGroups.sum` sums each separately when merging groups (a group's rate = its total output / its total duration, not the average of per-row rates); `LedgerStatsView.EMPTY` fills 0s; `StatsPage.LedgerBucketRow` displays + `formatRate` (one decimal); the trilingual `stats_page_ledger_tok_per_sec`.

### C. Semantics (same as P2-19)
Numerator = the `output_tokens` sum over rows that reported latency; denominator = the same rows' `latency_ms` sum ⇒ calls that did not report join **neither** numerator nor denominator (neither inflated nor diluted); nobody reports ⇒ `null` (not shown), reported but summing to 0 ⇒ also `null` (division-by-zero guard). **Never fabricate a 0**.

### D. New pitfalls / techniques
1. **A no-default field as a "compiler checklist"**: adding a **no-default** `val` to a data class makes Kotlin report every constructor site (4 here), more reliable than grep.
2. ★ **The script `put.sh` uploads greps the VPS-side `/opt/mcp-gw/env`** — running `python3 p226/check_ci.py` directly in the **local** workspace hits `KeyError: workflow_runs` for the empty token; CI scripts always run on the VPS via `/workspace/vps.sh`.

---

## P2-27 completion record (2026-10-04, PR #48 / squash `100f226e`, **CI both runs green**)

**Nature** = closing D3 (user decision: scope **B** = entry+transport+sub-agent; gating **A** = extend `Modality`, no boolean fields). **Change surface 18 files / +514 −8** (2 new files). CI: push `37145532436` + PR `37145539595`, both runs green; **2260 tests / 0 failures / 0 skipped**; local harness **OK (10 tests)**; selfcheck **20/20**.

### A. Root causes (two layers; both required)
1. `FilesPicker` hard-gated the audio/video buttons on `provider is ProviderSetting.Google` ⇒ DeepSeek/DashScope users never saw the buttons.
2. The OpenAI-compatible channel's `ChatCompletionsAPI.addNonAssistantMessage` `when(part)` handled only Text/Image with `else -> {}` **silently dropping the rest**; `isOnlyTextPart()` counted only Text+Image as "parts to send" ⇒ `[Audio, Text]` collapsed to pure text. **Only `GoogleProvider` serialized Video/Audio.**

### B. Deliverables
- **Enum**: `Modality` gains `AUDIO` / `VIDEO` (exhaustive `when`s in only 4 spots across 2 files, all updated).
- **Entry**: the picker gate = `provider is Google || Modality.X in currentModel.inputModalities`; `FilesManager.getFileSize` + the picker's over-limit toast (video 100MB / audio 20MB, **engineering rules of thumb, not server limits**, noted in comments).
- **Transport**: the new pure file `ai/.../openai/OpenAIMultimodalParts.kt` (`input_audio{data,format}` / `video_url{url}` + placeholder constants); byte encoding stays in `FileEncoder`, injected as `encode: () -> String?` ⇒ **when the model does not support it, not a single disk read happens**, and the block shapes are unit-testable without a device.
- **Sub-agent**: `SubAgentRequest.attachParentMedia` ← `subagent_dispatch`'s `attach_media`; `SubAgentContextDigest.mediaPartsFrom()` takes Audio/Video from the **latest user message**; `SubAgentEngine.withParentMedia` resolves best-effort (failure degrades to empty, never failing the dispatch); the first message = `mediaParts + Text`; `encodeRun` emits `media_parts` only when `>0`.
- **Tests**: `OpenAIMultimodalPartsTest` 10 cases (CI) + `SubAgentContextDigestTest` +5.

### C. Deliberately not done
- **Images never enter sub-agents** (`turnsFrom`'s only-text-by-construction unchanged).
- **The OpenAI Responses API** (`ResponseAPI.kt`) gains no audio/video — the user's dashscope goes through ChatCompletions (known gap: ResponseAPI's `addUserItems` filters Text|Image only, so a user message carrying only audio/video is dropped; recorded in the PR description).
- **Claude / Google untouched**; `ModelRegistry`'s `input()/output()` still produce only TEXT/IMAGE (new modalities are hand-checked in the editor).

### D. New pitfalls / techniques
1. ★ **Character-identical `when` branches must be disambiguated by "the function's tail"**: `addAssistantMessageJson` and `addNonAssistantMessage` each carry a **verbatim-identical** Image branch (indentation included). The anchor must extend to `})\n    }` (the former is followed by `// tool_calls`) to be unique — anchoring on `else -> {}` alone hits both.
2. ★ **"A file-read action" needs an assert proving it did not happen**: the placeholder path must **check the modality before calling `encode`**; the test uses a `var read = false` lambda to assert "an unsupported model never reads the disk".
3. **grep the exhaustive `when` list before adding an enum value**: `grep -rn "Modality" --include=*.kt . | grep -v "/build/"` lists everything at once (here exactly 2 files / 4 spots, all in the app module).
4. **The `--check` dry-run mode**: `patch.py` now "verifies every anchor is unique first, then cuts", letting all 33 anchors pass in one go and avoiding half-applied `git checkout` ping-pong.

---

## P2-28 completion record (2026-10-04, PR #49 / squash `664bba35`, **CI both runs green**)

**Nature** = closing D4's **grouping half** (the i18n half was done by P2-20). **Change surface 4 files / +97 −69** (no new files, no new unit tests). CI: push `37147889428` + PR `37147894187`, both runs green; selfcheck **13/13**.

### A. The gap
`ACCEPT-FIX.md` records it plainly: P2-20 only added the four capability switches' zh / zh-rTW strings; **"move them into an Advanced / Experimental group" was undone** — `AssistantBasicPage.kt` is a **flat `FormItem` list with no group headers**, and the four protocol-level switches (model self-compaction / progressive MCP catalog / sub-agent context references / frozen sub-agent tool surface) sat in the same big card as temperature and tool-result budgets.

### B. Deliverables (user decision A: a standalone card on the page)
The four switches (and their 3 internal `HorizontalDivider`s) moved **verbatim** out of the big card into a new one headed **"Advanced / Experimental"** + the subtitle "Protocol-level / experimental switches, all off by default…" (risk note + off-by-default labeling), positioned right after the big card (before the background card). The switches themselves unchanged. 2 new strings × three languages: `assistant_page_advanced_section` / `_desc`.

### C. Techniques / pitfalls
1. ★ **"Delete + re-insert in place" reuses one Python variable for the whole span**: the switch text `SWITCH_BLOCK` is written once; Edit1 (remove from the big card) = `old=SWITCH_BLOCK, new=""`, Edit2 (insert into the new card) = new card = title + `SWITCH_BLOCK` — the indentation matches exactly (12 spaces inside a card in both), character for character.
2. ★ **`already_marker` is mandatory for "move" scenarios**: after delete-then-reinsert, `SWITCH_BLOCK` still counts 1, so **a re-run would wrongly delete the copy now inside the new card** — both edits carry the `P2-28 (D4)` marker, aborting on a re-run.
3. ★ **The "swallowed closing `}`" lesson**: Edit2's `old` began at the big card's closing `}` (`GRADIENT_HEAD`); if `new` does not start with `}`, the new card **nests inside the big card** — brackets still balance but the semantics are wrong (a nested card). `--check` cannot catch it (the anchor is unique); **the diff must be eyeballed**. Fix: `ADVANCED_CARD`'s first line restores `        }`.

---

## P2-29 completion record (2026-10-04, PR #50 / squash `695778a3`, **CI both runs green**)

**Nature** = closing D5's **residue**. **Change surface 1 file / +21 −4** (no new files, no new unit tests). CI: push `37148688416` + PR `37148690107`, both runs green; selfcheck **8/8**.

### A. The gap
P2-22 (#43) changed install-type tools to "allow + installs default disabled" (`mcp_add` defaults `enabled=false`, `skill_install_*` no longer auto-enable), with the PR recording the residue: **`mcp_update` still defaulted `enabled=true` when omitted** — editing a disabled server would **silently re-enable it**, exactly the "make installs live without user consent" D5 set out to remove.

### B. Deliverables (user decision A: keep the current state)
"Update ≠ install": `mcp_update`'s `enabled` **now parses after reading `old`**, defaulting to **`old.commonOptions.enable`** when omitted (keeping the current state); explicit values still win. It also fixes P2-22's missed docs: `mcp_add`'s prose and schema still said *default true* → changed to *default false*; `mcp_update`'s `enabled` parameter **had no description at all** → added "omitted = keep the current state".

### C. Techniques / pitfalls
1. ★ **When a default must read an already-fetched entity, evaluation order must move down**: the original `enabled` was computed before `old`; before switching to `?: old.commonOptions.enable` the code must first do `val old = all.firstOrNull{…} ?: return errEnv(...)`. The anchor replaces the whole span (`rawName…rawUrl…enabled…headers…timeout…all…old`) to guarantee uniqueness.
2. **The field is `enable`, not `enabled`**: `McpCommonOptions.enable` (`buildConfig(enabled=…)` lands as `enable=enabled`) — do not infer field names from parameter names.
3. **Doc debt is debt too**: P2-22 changed behavior without changing the "Defaults to true" copy, so the tool description the model reads contradicted reality ⇒ fixed in the same batch (prose + schema, two spots).

---

## 9. Leftover list (the Phase-2 closure re-review, 2026-10-03)

> Method: the GitHub API verified **all 36 PRs `merged`** (0 open PRs / 0 open issues) + master **`e394e221`** (post-P2-15) CI both runs green + §8's table aligned with each card's completion record. The verified gaps follow.
>
> ★ **2026-10-04 addition**: **D4 (grouping half, P2-28 `664bba35`) and D5 (the `mcp_update` residue, P2-29 `695778a3`) are closed** ⇒ of the 13 device-acceptance findings, **all 8 within Phase 2 (D1/D5/D6/D7/D8/D9/D10/D11) are cleared**; outside Phase 2 **only D2 (workspace) / D13 (backup migration) remain in the product pool** (D3 closed by P2-27, D12 by P2-17, D4 this round). master = `695778a3`, **50 PRs all merged**.
>
> ★ **2026-10-03 P2-14 sweep**: the four code-side items (#8 / #9 / #10 / #11) are closed (PR #35 / `f518a65d`). §9.3 / §9.4 are emptied (archived).
>
> ★ **2026-10-03 P2-15 closure**: §9.2's **#7 second half** is closed (PR #36 / `e394e221`) — the dispatch envelope now carries `budget_remaining`. **Remaining = the three device-test groups** (§9.1's 1 / 2 / 3 — **already folded into P2-14's own 4 acceptance items + P2-15's 1**) **and §9.2's three surviving semantics declarations (#4~#6)**.

### 9.1 Must-do (clear acceptance criteria, not yet device-verified)

> ★ **The item-by-item checklist**: `/workspace/zovex-pure/QA-PHASE2.md` (A = Phase-2's 15 items / B = Phase-1 T-03 fake-proxy retest's 3 / C = §6 open items 4/5; with preparation, evidence commands, and the results table).
1. ✅ **The Phase-2 overall device test = completed 2026-10-03 (passed)** — the user's verdict: "**Phase-2 features basically implemented, no serious bugs apparent**" (group A's 15 items count as passed). The run surfaced **13 findings**, all recorded in `QA-PHASE2.md` **§D**: **the 8 within Phase 2 are all non-serious** (the only confirmed code defect = **D11**, `OrchestrationTree.build` querying `usageByRun` with `run.id` when the key should be `run.domainId`; a 1-line fix; blast radius limited to orchestration-tree display); **the 5 outside Phase 2** stay in the product-improvement pool. ★ **Not run**: group B (Phase-1 T-03's fake-proxy retest), group C (§6 open items 4/5). The original per-item acceptance list (archived):
   - **P2-02**: turn a tool off → the model receives `tool_not_found`; re-enabling restores it.
   - **P2-04**: the sub-agent can use local tools the parent **has off**; frozen-class tools (device UI / per-call confirm / `subagent_*`) are always refused with a readable envelope.
   - **P2-05**: the palette in the expert editor lists the local tool directory with `source=LOCAL` badges.
   - **P2-06**: the parent creates an expert → visible in the list → dispatch succeeds; **it survives a process kill and restart** (including the `SubAgentProfile` migration).
   - **P2-07**: ceiling / concurrency settings persist; concurrency clamped to 1..8.
   - **P2-08**: screen lock / backgrounding during the orchestration does not interrupt; the notification disappears at the end (★ and **no** service without an active run).
   - **P2-12a**: run one **streaming** conversation turn with tools → `usage_records` gains N rows (N = the actual round-trip count).
   - **P2-12b/c**: the footer's "N calls" matches the ledger; the Statistics page's "Usage ledger" dimension cards have data.
   - **P2-12d**: the Statistics page's "Orchestration tree" shows parent→child nodes, tokens summed per run (no longer 0).
   - **P2-13**: **set a small ceiling → the first dispatch passes, the second is refused, and the model can understand the `budget_exceeded` reason**.
   - **P2-14a** (★ added later): `/stop` or `subagent_cancel` interrupting a just-dispatched, still-PENDING sub run → `subagent_get` **no longer sticks at RUNNING**, the concurrency slot frees (no non-terminal registry residue).
   - **P2-14b** (★ added later): every `subagent_list` entry carries `tokens_in` / `tokens_out` / `calls`, same names and values as `subagent_get`.
   - **P2-14c** (★ added later): with an assistant-level ceiling but a dispatch without a conversation root → the warn is visible in logcat, behavior unchanged (still allowed).
   - **P2-14d** (★ added later): the orchestration tree's footer shows "used / budget / remaining" matching the ledger (all three languages fine).
   - **P2-15** (★ added later): **without a budget** the dispatch response body is byte-identical to P2-14's (no `budget_remaining` key); **with a small ceiling** a successful dispatch body carries `budget_remaining` equal to ceiling − spent by this orchestration.
2. **Phase-1 T-03 fake-proxy retest** (prefix caching: point the provider base URL at a self-hosted proxy to capture full request bodies and localize the 2%-hit mechanism). The device conclusion (severe loss) landed 2026-10-02; the mechanism localization is missing. ★ P2-11's ledger can now double as the same retest's evidence source (one retest, two uses).
3. §6 open item 4: **T-02 failure-path tests**; item 5: **the skill-tester / external-automation path tests** (accounted by "same choke point").

### 9.2 Known semantics declarations (design decisions, not defects, must be stated; #4~#6 surviving, #7 closed by P2-15)
4. **The budget counts only "dispatched sub-agents"**, not the parent's own turns (Q1=A) — a 100k-token parent turn does not affect the budget at all.
5. **used is conversation-level and never resets** (bounded by the ledger's 90-day retention) ⇒ long-lived conversations naturally reach the cap and can only be raised by hand. A "reset per turn" would need a new time anchor.
6. **Concurrent fan-out has a race**: N near-simultaneous dispatches read the same `used` ⇒ they can all pass the gate and collectively overshoot (worst case ≈ concurrent dispatches × single-call cost). This is the necessary consequence of "refusal looks only at what is already spent, never predicting this call"; the ceiling is the assistant's concurrency cap (3..8). Closing it needs "reserved headroom".
7. **The parent cannot see the remaining budget** (semantics A returned only `tokens_in` / `tokens_out` / `calls`, not `remaining`) ⇒ the model could not self-throttle early, only read the refusal after hitting the wall.
   → ⚠ **P2-14d solved only half**: the Statistics page solved it **for humans**; "the parent model cannot see the remaining budget" stood (that is the tool-result envelope's semantics, not that card's scope).
   → ✅ **P2-15 closed it** (2026-10-03, PR #36 / `e394e221`): the dispatch envelope now carries `budget_remaining` (= ceiling − spent at dispatch; no key without a ceiling). It touches only `SubAgentEngine`'s gate return + `SubAgentTools`' envelope + `SubAgentRunEncoder`, **without changing the DAO / the gate decision / `OrchestrationBudget` / `OrchestrationGate`**.
8. `subagent_list`'s `encodeRuns` still carried **no** tokens / calls (only `subagent_get`'s `encodeRun` did).
   → ✅ **P2-14b fixed it**: list entries gained `tokens_in` / `tokens_out` / `calls`, same names and semantics as `subagent_get` (the encoders moved to a pure file, harness-testable).
9. The gate **does not apply** to dispatches with `parentChatId == null`. Today `engine.dispatch`'s only caller is the `subagent_dispatch` tool (grep-verified), so the practical impact is zero; but it is a **future** caller's trap (workflows / external automation constructing `SubAgentRequest` directly).
   → ✅ **P2-14c closed it**: with a ceiling but no conversation root, log a warn and allow (behavior unchanged), no longer silently bypassed.

### 9.3 Code-review questions → ✅ **all closed** (P2-14 / `f518a65d`, archived)
10. ★ **A sub run cancelled before it starts sticks non-terminal**: `executeRun` calls `markTerminal` only inside `runSubAgentBody`'s `try/catch`, and `runSubAgentBody` has a suspension point **before** entering the try (`agentRunRepo.setStatus(running)`). If `requestCancel` (the `subagent_cancel` tool / the user's `/stop` via `cancelAllForParent`) lands before the coroutine really starts or at that suspension point, **nothing in the chain has an `invokeOnCompletion` fallback** (grep-verified: none on the subagent path) ⇒ the registry entry sticks at PENDING/RUNNING: it holds a concurrency slot (`globalActiveCount` counts PENDING as active) and `subagent_get` shows RUNNING forever; `AgentRunBootRecovery` saves only the **ledger rows** (and only after a restart); the registry entry never self-heals.
    - Blast radius: pre-existing since Phase 11, **not introduced by P2-13**; the trigger window is narrow (a race), but both `/stop` and the model's own `subagent_cancel` can hit it.
    - Suggested fix: `executeRun` gains `catch (CancellationException)` / a `finally` fallback, **writing `CANCELLED` only when the run is not yet terminal** (`markTerminal` overwrites unconditionally; read the current status first).
    - → ✅ **P2-14a fixed it** (same intent, landing in `dispatch`'s `executionJob.invokeOnCompletion` — `executeRun`'s `finally` cannot cover "cancelled before the coroutine starts"; only `invokeOnCompletion` covers that cell).

### 9.4 Hygiene items (non-blocking) → ✅ **all closed** (P2-14 / `f518a65d`, archived)
11. `OrchestrationBudget.remaining()` (reserved by P2-07 for "the ledger UI showing the remaining budget") **had no production caller** (grep-verified: only its own unit tests) — P2-12c/12d did not use it, and P2-13 used `overByTokens`/`refusalDetail`. Either wire it into the Statistics page (settling §9.2's item 7, "the parent cannot see the remaining budget") or delete it.
    → ✅ **P2-14d closed it**: wired into the Statistics page's orchestration tree (`OrchestrationTree.remaining`); it now has a production caller.
    → ⚠ §9.2's item 7 was **only half-solved at the time**: the Statistics page served humans; "the parent model cannot see the remaining budget" stood (the tool-result envelope's semantics, not that card's scope). → ✅ **P2-15 supplied the other half** (the dispatch envelope carries `budget_remaining`).
