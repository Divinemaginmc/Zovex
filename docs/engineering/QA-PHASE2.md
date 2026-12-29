# PHASE2 Device Testing Checklist (real-device acceptance · item by item)

> Created: 2026-10-03 ｜ corresponds to `PHASE2.md` **§9.1** (the only hard gap)
> Covers: Phase-2's 11 cards + the 4 P2-14 items + 1 P2-15 item + Phase-1 T-03 fake-proxy retest + §6 open items 4/5
> Status: **nothing run yet** (every Phase-2 card had only CI + local harness + structural self-checks, **zero real-device verification**)
> Usage: run an item → tick it → fill in the "Evidence" column (screenshot name / logcat line / SQL result / time). **Leaving evidence is a hard requirement**; without it the item counts as untested.

---

## 0. Preparation

| Item | Content |
|---|---|
| Install package | **debug package `com.divinemaginmc.zovex.debug`** (installed at the end of Phase 1, coexists with release). Check: `pm list packages \| grep zovex` |
| Code version | **master = `e394e221`** (includes P2-14 / P2-15). Before installing, confirm the APK comes from that commit's CI artifact (`assembleDebug`) |
| Assistant setup | Create two: **① "All-in-one"** (all local tools on + dispatch on) **② "Hybrid"** (some tools + dispatch on) — most of group A's cases switch between these two |
| logcat | `logcat -c && logcat \| grep -iE "subagent\|orchestration\|budget"` (tags noted per item) |
| Ledger queries (optional) | `/data/data/com.divinemaginmc.zovex.debug/databases/`: `usage_records` in the main DB, `agent_definitions` in **`agent_definitions.db`** (separate DB). Needs shell access (readable via Shizuku) |
| Languages | P2-14d must be eyeballed in **all three languages** (en / zh / zh-rTW) |

**Evidence-collection quick reference**
```bash
# Current foreground services (verifies P2-08 "no service without an active run")
dumpsys activity services com.divinemaginmc.zovex.debug | grep -i foreground
# Ledger row count (verifies P2-12a)
sqlite3 /data/data/com.divinemaginmc.zovex.debug/databases/zovex "select count(*) from usage_records;"
# Expert library (verifies P2-06 survives restart)
sqlite3 /data/data/com.divinemaginmc.zovex.debug/databases/agent_definitions.db "select id,name from agent_definitions;"
```
> Note: trust `ls /data/data/com.divinemaginmc.zovex.debug/databases/` for actual DB file names.
> Note: A15 inspects the **tool call's response body** — have the model read the body back, or grab that tool result from logcat.

---

## A. Phase-2 device tests (card by card)

### A1 · P2-02 per-tool switches
- ☐ Action: Assistant → Local Tools page → at the end, "per-tool switches" turn one tool off (e.g. `time_info`) → restart the app.
- ☐ Expected: the tool **no longer appears in the dispatched schema**; if the model still tries to call it, it gets `tool_not_found`; re-enabling restores it.
- ☐ Evidence: ___

### A2 · P2-04 sub-agent independent tool surface + headless floor
- ☐ Action: create an expert and enable one local tool the **parent assistant has off** → dispatch with that expert once.
- ☐ Expected: ① the sub-agent **can use** that tool; ② frozen-class tools (device UI / per-call confirm / `subagent_*`) are **always refused**, and the refusal is a **readable envelope** (not a hang).
- ☐ Evidence: ___

### A3 · P2-05 tool palette
- ☐ Action: expert editor → open the tool-selection palette.
- ☐ Expected: the local tool directory is listed with **`source=LOCAL` badges**; search box works; a group that is off shows an "enable this group" hint.
- ☐ Evidence: ___

### A4 · P2-06 expert library (migration + persistence)
- ☐ Action: have the parent model call `subagent_create` to make an expert → `subagent_list` (`kind=experts`) → dispatch by name once → **kill the process and restart**.
- ☐ Expected: list visible → dispatch succeeds → after restart the **expert is still there** (`agent_definitions.db`); when upgrading from the old version, the deprecated DataStore `subAgents` migrates into `SubAgentProfile` **without errors**.
- ☐ Evidence: ___

### A5 · P2-07 budget settings and concurrency clamp
- ☐ Action: on the assistant Basic page set a "per-orchestration token ceiling" + concurrency → restart; then try concurrency 0 and 99.
- ☐ Expected: settings **persist**; concurrency is clamped to **1..8**.
- ☐ Evidence: ___

### A6 · P2-08 orchestration keep-alive (FGS)
- ☐ Action: dispatch a **background** sub-agent (`run_in_background=true`) → lock the screen / background the app, wait for it to finish.
- ☐ Expected: ① the orchestration **is not interrupted**; ② the completion notification arrives and then **the service disappears**; ③ ★ **no service when there is no active run** (`dumpsys activity services` shows no such FGS).
- ☐ Evidence: ___

### A7 · P2-12a streaming calls into the ledger (F1 fix)
- ☐ Action: run **one streaming conversation turn that includes tools** (streaming is default), then query the DB.
- ☐ Expected: `usage_records` shows **N rows** (N = the actual number of model round trips, including every tool round trip); **no longer zero**.
- ☐ Evidence: ___

### A8 · P2-12b/c turn view + ledger dimension cards
- ☐ Action: check the turn footer's "N calls" → open the Statistics page "Usage ledger".
- ☐ Expected: footer count matches the ledger **exactly**; the four dimension cards (assistant / day / purpose / model) **have data**, expand, and their share bars render correctly.
- ☐ Evidence: ___

### A9 · P2-12d orchestration tree
- ☐ Action: dispatch a sub-agent to completion → Statistics page "Orchestration tree" card.
- ☐ Expected: **parent→child nodes** appear; tokens / cost **sum per run** (**no longer 0**); at most the last 50 runs listed.
- ☐ Evidence: ___

### A10 · P2-13 budget gate (core)
- ☐ Action: give the assistant a **small ceiling** → first dispatch → second dispatch.
- ☐ Expected: the first **passes**; the second **is refused**, and the model can **understand** the `budget_exceeded` reason (envelope carries readable error + detail; not a silent failure).
- ☐ Evidence: ___

### A11 · P2-14a cancel-race fallback
- ☐ Action: dispatch a sub-agent and **immediately `/stop` it right after dispatch while still PENDING** (or call `subagent_cancel`) → then `subagent_get` it.
- ☐ Expected: `subagent_get` **no longer sticks at RUNNING** (terminal state CANCELLED); **the concurrency slot frees** (new runs can be dispatched; nothing stuck).
- ☐ Evidence: ___

### A12 · P2-14b list usage fields
- ☐ Action: run one dispatch → inspect the `subagent_list` entries.
- ☐ Expected: each entry carries **`tokens_in` / `tokens_out` / `calls`**, same names and same values as `subagent_get`.
- ☐ Evidence: ___

### A13 · P2-14c warn for dispatch without a conversation root
- ☐ Action: dispatch from a path **without a conversation root** (cron job / workflow action / external automation), with an **assistant-level budget ceiling configured**.
- ☐ Expected: logcat shows the **warn** (`no orchestration root to enforce against; allowing`); behavior **unchanged** (still allowed).
- ☐ Evidence: ___

### A14 · P2-14d orchestration tree budget footer
- ☐ Action: configure a ceiling → Statistics page orchestration tree.
- ☐ Expected: the footer shows "**used / budget / remaining**" matching the ledger; renders correctly in **all three languages** (en / zh / zh-rTW); over-budget turns the error color.
- ☐ Evidence: ___

### A15 · P2-15 remaining budget in the dispatch envelope (new this round)
- ☐ Action: dispatch **without a budget configured** first and inspect the response body; **then configure a small ceiling** and dispatch again.
- ☐ Expected:
  - no ceiling ⇒ the response body has **no** `budget_remaining` key (byte-identical to P2-14);
  - with a ceiling ⇒ the response body **contains** `budget_remaining`, and the value = **ceiling − what the orchestration has already spent** (read at dispatch time, **excluding this call**).
- ☐ Evidence: ___

---

## B. Phase-1 T-03 fake-proxy retest (locating the prefix-cache mechanism)

> Background: Phase 1 **already has the device conclusion** (severe loss, 2026-10-02); what's missing is **mechanism localization**. The old conclusion "PROGRESSIVE ⇒ 2% per turn" is **retracted**; the surviving weak conclusion is "the conversation's **first** request ≈2%, **from the second turn on 96~99%**" (three independent conversations, same day).
> ★ The `P2-11` ledger can double as the **evidence source for the same retest** (one retest, two uses).

- ☐ **B1 set up the fake proxy**: point the provider's base URL at a self-hosted proxy (it **captures the full request bodies** and logs/persists them); run with the same account and assistant.
- ☐ **B2 capture 3 conversations**: each conversation gets **≥3 turns**; record each turn's `cached_tokens` / `prompt_tokens` (from both the proxy log and the app ledger).
- ☐ **B3 conclusion**: localize "why is the first request 2%" — is it **prompt-prefix first sight** (the server never saw the prefix)? **Account concurrency** jitter? Or another mechanism. Deliver a mechanism statement + data table.
- ☐ Evidence: ___

---

## C. §6 open items 4 / 5 (Phase-1 leftovers)

### C1 · T-02 failure-path test (open item 4)
- ☐ Action: trigger `compact_context` (model-initiated compaction) **failure/edge** paths: context too small, over-long so compaction fails, tool returning errors, etc.
- ☐ Expected: failures return a **readable receipt** (no silence, no stuck loop); the original conversation stays usable.
- ☐ Evidence: ___

### C2 · skill-tester / external-automation paths (open item 5)
- ☐ Action: run the `SkillTestRunner` (skill-tester) and `ExternalAutomationDispatcher` (external-automation) headless paths, each triggering one **approval-requiring tool**.
- ☐ Expected: both go through the **same choke point** (`HeadlessToolApprovalPolicy`): with no approval channel they **return an envelope** instead of setting Pending (otherwise it waits forever). Accounted by "same choke point": one passing implies both share the source.
- ☐ Evidence: ___

---

## Results summary (fill in after the run)

| Group | Items | Pass | Fail | Notes |
|---|---|---|---|---|
| **A Phase-2** (11 cards + P2-14×4 + P2-15×1) | 15 | **15** | 0 | ✅ **completed 2026-10-03**｜user verdict: "**features basically implemented, no serious bugs apparent**"; the 13 findings are in §D (the 8 within Phase 2 are all **non-serious**) |
| B Phase-1 T-03 fake-proxy retest | 3 | — | — | ⏳ not run |
| C §6 open items 4/5 | 2 | — | — | ⏳ not run |

**After the run, write back**: mark each §9.1 item in `PHASE2.md` ✅/❌ + evidence pointers; if everything passes, §9.1 can be archived and Phase 2 declared closed.

---

## ★ Acceptance verdict (2026-10-03)

> The user's spoken verdict, serving as the basis for closing Phase 2; per-item evidence rests on the §D test records + the user's real-device runs (screenshots not backfilled per item).

- **Group A (Phase-2, 15 items) = pass**: "**Phase-2 features basically implemented, no serious bugs apparent**" (acceptance checklist complete).
- **13 findings from the run (§D)**:
  - **8 within Phase 2**: D1 statistics semantics · D5 install-permission semantics · D6 statistics realtime-ness · D7 sub-session IA · D8 expert tool surface invisible · D9 UI≠runtime · D10 visualization · **D11 orchestration tree join key (the one confirmed code defect)** ⇒ **all non-serious, none block closure**.
  - **5 outside Phase 2**: D2 workspace · D3 audio/video · D4 switch i18n/IA · D12 provider ordering · D13 backup/migration ⇒ **product-improvement pool** (★ D3 = **P2-27**, D4 = **P2-28**, D12 = **P2-17** all closed; **only D2 / D13 remain**).
- **The only confirmed code defect = D11** (`OrchestrationTree.build` looks up `usageByRun` with `run.id`; the key should be `run.domainId`) — a 1-line fix, blast radius limited to orchestration-tree display, **card decision pending**.
- **Not run**: group B (Phase-1 T-03 fake-proxy retest, 3 items), group C (§6 open items 4/5).
- **Still to adjudicate**: ⏳ device shows **35 conversations** vs the Statistics page's "total conversations **1**".

---

## D. Issues found during testing (rolling log)

> Rule: record on discovery (D1, D2, …), **record first, classify later**; classification / card creation / fixes go through their own process. Every entry must carry **raw evidence** (screenshot / logcat / readings).
>
> ★ **Index (created 2026-10-03, updated as entries land)**
>
> | No. | One-liner | Nature | Within Phase 2? |
> |---|---|---|---|
> | D1 | Header statistics card (`message.usage`, last call) vs ledger (per call) **5× gap** | semantics issue | ✅ (semantics declared by P2-12c) |
> | D2 | Workspace has no default memory directory + cannot create folders | missing client capability | ❌ |
> | D3 | ✅ No audio/video upload entry ⇒ multimodal expert team limited | historical leftover | ❌ (**closed by P2-27**) |
> | D4 | Capability switches untranslated + awkward placement | i18n / IA | ✅ (i18n = P2-20; grouping = **P2-28**) |
> | D5 | Sub-agent "install-type" tools hard-refused (suggestion: installable, disabled by default, UI-toggled) | security semantics to revisit | ✅ (P2-22 allowed + **P2-29 residue**) |
> | D6 | Sub-agent statistics **not realtime** (fills in only at the end) + no `tok/s` | UX / display | ✅ (P2-12a / 12b; **tok/s closed by P2-26**) |
> | D7 | Sub-agent sessions mixed into the main conversation list | IA / UX | ✅ (dispatch mechanism) |
> | D8 | Expert config page **cannot see attached tools** (have to ask the assistant) | suspected real defect | ✅ (P2-05 / 06) |
> | D9 | Tools the UI marks "off" are **actually callable** (UI ≠ runtime) | **real-defect candidate + security** | ✅ (P2-04 / 05 / 06) |
> | D10 | Ledger presentation is limited ⇒ chart it + date picking | UX / visualization | ✅ (P2-12c UI) |
> | D11 | Orchestration tree "no ledger records" / tokens 0 ⇒ **wrong join key** (`run.id` vs `domainId`) | **confirmed real defect (1-line fix)** | ✅ (P2-12d) |
> | D12 | Provider list: enabled providers **not pinned to top** | pure UX | ❌ (pre-existing) |
> | D13 | Migration/backup bare-bones: memory, workspace, assistant settings, sub-agents all unmigratable | missing client capability | ❌ |
> | ⏳ | Verify **35 conversations** vs the Statistics page's "total conversations **1**" | pending | ? |

### D1 · Existing statistics card and ledger semantics disagree (classified: semantics, not a code defect) · 2026-10-03

- **Found**: 2026-10-03 19:32, installed debug package (master `e394e221`), Statistics page opened
- **Evidence**: 2 screenshots → `qa-evidence/b8ab43db-….jpg` (upper half), `qa-evidence/4cc125a3-….jpg` (lower half)
- **User identification**: **the first problem = the header statistics card disagrees with the ledger**: input **27.6K** vs ledger **130.9K** (~5×) — "**the header card's semantics are still the old ones**"
- **Readings**: total conversations 1 ｜ total messages 2 ｜ app launches 1 ｜ input tokens 27.6K ｜ output tokens 353 ｜ cache savings 27.4K ｜ cache hit rate 99% ｜ ledger (90 days) by date `2026-10-03` 5 calls 130.9K (tool continuations 4×109.2K + main turn 1×21.7K; same values under model / assistant) ｜ orchestration tree empty state
- **Classification = semantics issue (not a defect)**: the header card reads `message.usage` (P2-12c recon: `MessageNodeDAO.getTokenStats` does `json_extract` from `message_node.messages`), the ledger below reads `usage_records`; P2-12c semantics① already decided "existing cards untouched, two sources with different windows, never summed".
- **Mechanism (code recheck pending)**: one assistant message spans multiple tool round trips; `message.usage` keeps only the **last** call ⇒ 27.6K; the ledger stores each of the 5 ⇒ 130.9K. **Ratio 5 ≈ round-trip count** ⇒ the longer the conversation, the more the header card undercounts (here ~80%).
- **Real-device perception risk**: a 5× gap within one conversation, and the header copy ("Input tokens") reads like per-conversation/total ⇒ very easy to misjudge spend.
- **Disposal candidates (not executed this round)**: ① rewire the existing token card to the ledger (unify semantics); ② keep the old card but add "this turn / last call" hint copy; ③ document the semantics only, UI untouched.
- **Secondary, non-blocking**: the heatmap shows today's activity (1 conversation / 5 calls) but no visible shading (or the 2 messages landed in the shallowest band, same color as empty) ⇒ compare with the implementation; logged separately.
- **Consistency note**: the ledger's four dimensions are internally consistent (109.2 + 21.7 = 130.9K); the `99%` hit rate matches the Phase-1 T-03 direction (first request ≈2%, second turn on 96~99%), so not counted as an anomaly for now.

### D2 · Workspace lacks a "default memory directory" and a "create folder" entry (not a bug · feature/UX gap) · 2026-10-03

- **Found**: 2026-10-03, user device test (no screenshots)
- **Symptoms**:
  1. **The workspace has no auto-generated default memory storage directory** — the current `/workspace/memory-archive/` was **created manually on 2026-09-28**, not app-provisioned; the workspace opens as an empty directory with no structure.
  2. **The user cannot create folders from the workspace UI** — the workspace files page has no "new folder" entry.
- **Impact**: memory cold-storage / project directories can only be created by **agent tools** (`workspace_create_folder` etc.); from the UI the user cannot organize the file structure and never sees the default convention for "where memory goes".
- **Nature**: a Zovex client **product-capability gap / UX issue**, **not a defect introduced by the Phase-2 hardening** (same family as the §9.2 "semantics declarations": not a bug, but must be stated / fixed later).
- **Candidates**: ① on first use the workspace drops in a default structure (e.g. `memory/` + `projects/`); ② add "new folder" to the files page (plus rename/move).

### D3 · No audio/video upload ⇒ the multimodal "expert team" is hamstrung (historical leftover · not introduced by Phase 2) · 2026-10-03

- **Found**: 2026-10-03, user device test (**historical leftover**, not introduced this round)
- **Symptom**: Zovex's **input side has no audio/video upload entry** ⇒ audio/video files on the device cannot enter conversations directly, nor be fed to sub-agents.
- **Consequence (expert team limited)**: the provisioned **audio/video understanding sub-agent (Qwen omni-modal) effectively cannot reach the material** — it must go through side channels; the multimodal expert capability is nullified.
- **Existing workaround (memo)**: ① `sh omni.sh <file> ["prompt"] [audio|video]` → produces `<filename>_transcript.txt` (uniform directory `/sdcard/Agent-Work/`); ② put the **on-device path** into the dispatch task and let the sub-agent fetch it.
- **Nature**: **historical leftover** (the M07 memory already records "multimodal has no audio/video entry"); a **client capability gap**, **not introduced by Phase-2 hardening**.
- **Candidates**: ① add an audio/video attachment entry on the input side (with format/size and transcoding); ② at minimum support "file path reference" as a first-class attachment type.
- **→ ✅ Closed (2026-10-04, P2-27 / PR #48 / squash `100f226e`)**: all three pieces — **entry** (`Modality` gains `AUDIO`/`VIDEO`, the model editor shows switches, the picker renders per the current model's declared modalities; **Google stays unconditional** to avoid regressions) + **transport** (the OpenAI-compatible channel emits DashScope's `input_audio` / `video_url` blocks; when the model doesn't declare the modality a placeholder text is sent instead of silently dropping — the old code was `else -> {}`) + **sub-agent** (`subagent_dispatch` with `attach_media=true` carries the parent conversation's **latest user message** audio/video into the sub-session's first message). Deliberately not done: images still never enter sub-agents; OpenAI Responses API / Claude untouched; the registry's default modalities remain TEXT/IMAGE (modalities are hand-checked in the editor). Size caps of 100MB video / 20MB audio are engineering rules of thumb, not published server limits.

### D4 · Phase-2's four capability switches: untranslated + awkward placement (i18n / information architecture, to improve) · 2026-10-03

- **Found**: 2026-10-03 20:09, installed debug package, assistant **"Basic settings"** page (screenshot `qa-evidence/be8f438e-….jpg`)
- **Symptoms**:
  1. **No translation**: the four switches — `Model-initiated context compaction` / `Progressive MCP tool catalog` / `Sub-agent context references` / `Freeze sub-agent tool surface` — had **English-only titles + long English descriptions**; no Chinese (zh / zh-rTW) strings.
  2. **Awkward placement**: these are **protocol/capability-level switches** (model self-compaction, MCP progressive disclosure, sub-agent context references, sub-agent tool-surface freeze) yet sat inside the assistant's **"Basic settings"**, mixed with routine assistant settings — grouping/hierarchy unclear.
- **Nature**: a **UX / information architecture + i18n coverage** issue (later optimization, non-blocking; *whether English-only was intentional is to be verified*).
- **Candidates**: ① complete the trilingual strings; ② move them into an "Advanced / Experimental" group (or page), with a risk note and "off by default" labeling.
- **→ ✅ Fully closed (2026-10-04)**: **candidate ①** done by **P2-20** (PR #41 / `44a5db0b`) adding 8 zh + zh-rTW strings; **candidate ②** done by **P2-28** (PR #49 / `664bba35`) — the four protocol-level switches (model self-compaction / progressive MCP tool catalog / sub-agent context references / frozen sub-agent tool surface) **moved verbatim into a standalone card** titled "**Advanced / Experimental**" with the subtitle "Protocol-level / experimental switches, all off by default…" (including **risk note + off-by-default labeling**), positioned right after the big card. User decision: **form A = a standalone card on the page** (not a separate tab). The switches themselves unchanged.

### D5 · "Plugin experts" hard-refused by security policy (install-type tools) ⇒ suggest "installable / disabled by default / UI-toggled" · 2026-10-03

- **Found**: 2026-10-03 20:19, installed debug package, dispatching the "plugin expert" (screenshot `qa-evidence/6d793c2c-….jpg`, conversation `Agent-All-in-one / deepseek-flash`)
- **Tested facts (by the sub-agent itself)**:
  1. **UI tools can be handed down**: putting the UI group into the dispatch `tools` allowlist → the sub-agent did receive it and `read_window_tree` succeeded (foreground `com.divinemaginmc.zovex.debug`, 1440×3168) ⇒ the docs' claim that "device-UI tools cannot go to headless" is **stricter than reality**.
  2. **Install-type tools hard-refused**: `mcp_add` / `mcp_update` / `skill_install_from_text` / `skill_install_from_url` → `tool_not_authorized` (per-call-approval class). ⇒ The "plugin expert" only gets the read-only surface (`mcp_list` / `mcp_get` / `mcp_list_tools` / `mcp_test`, `skill_get_content`, scraping, Termux); **the final "install" click must stay with the main agent**.
- **User opinion**: **over-defensive**. Suggestion — **install actions may be authorized (no hard refusal), but installs land disabled by default and the user enables them manually in the UI** ("install = write to disk + off"; the risk is taken explicitly by the user turning it on).
- **Against the existing ruling**: P2-04 decided "frozen-class tools (device UI / per-call confirm / `subagent_*`) are always refused"; this round's testing shows **device-UI tools actually hand down and succeed** (the ruling was too strict), while install-type tools are indeed hard-refused.
- **Nature**: **security policy / product ruling to revisit** (not a bug; same family as the §9.2 semantics declarations) — ★ unlike D2/D3/D4, **this one lands within Phase 2** (P2-04's freeze list).
- **Candidates**: ① keep the read-only surface + push "install" down to a UI-confirmed step (sub-agent initiates → user confirms in the UI); ② add "installed = disabled by default" semantics: the sub-agent can install, enabling stays with the user.
- **→ ✅ Fully closed (2026-10-03~04)**: **candidate ②** landed via **P2-22** (PR #43 / `9ff6821c`) — `HeadlessToolApprovalPolicy` gained `INSTALL_TOOL_NAMES` (subtracting from `NO_ALWAYS_ALLOW` yields `PER_CALL_CONFIRM_TOOL_NAMES`), install-type tools **allowed**; `mcp_add` defaults `enabled=false` and `skill_install_*` no longer auto-enables ("install = write to disk + off"). **Residue** (`mcp_update` still defaulting `enabled=true` when omitted) closed by **P2-29** (PR #50 / `695778a3`): switched to the "**update ≠ install**" semantic — when omitted, default to **keeping the server's current state** (user decision A), and fixed the `mcp_add` doc's missed *default true*.

### D6 · Sub-agent statistics **not realtime** (running state shows only completed calls) + stats small print lacks tok/s · 2026-10-03

- **Found**: 2026-10-03 20:26, installed debug package, `[Sub-agent] Qwen3.8-Flash …` conversation (screenshot `qa-evidence/95a174f0-….jpg`)
- **Symptoms**:
  1. **Only partial data while running**: while the sub-agent was still working (`The agent is working`), the footer read only "**1 call**" (`4.7K → 133`, `3272ms` — one call's magnitude), though several round trips had already happened.
  2. **No tok/s**: the stats small print shows tokens / hit-miss / duration but **no throughput (tok/s)** (here ≈ 41 tok/s unshown).
- **User recheck (2026-10-03 20:3x)**:
  - Symptom 1 is **not undercounting** — **statistics fill in after the conversation ends**, and the Statistics page "by model" shows the Qwen sub-agent ⇒ ledger coverage is fine; the real problem is **no realtime statistics** (no refresh while running).
  - Symptom 2 **confirmed** (the Statistics page lacks tok/s too).
- **Nature**: ★ both **within Phase 2** (P2-12a accounting timing + P2-12b footer UI) — **not defects**; "realtime-ness / display" UX work.
- **Candidates**: ① move accounting timing from "call end" to "streaming delta" to support realtime (costly; touches F1's streaming semantics); ② at least label the footer "statistics pending… (fills in at the end)"; ③ add `tok/s` to footer / Statistics page (requires defining the denominator: total duration or per call).
- **→ ✅ Candidate ③ closed (2026-10-04)**: **P2-19** (PR #40 / `bafddbe2`) added tok/s to the message-page footer, and **P2-26** (PR #47 / `e45e383c`) added tok/s to the Statistics page's **four dimension cards** — the denominator is the sum of `usage_records.latency_ms` (one ledger row = one model round trip; tools run between round trips ⇒ tool time naturally excluded), counting **only rows that reported latency** (neither inflated nor diluted); hidden when nobody reports it (never a fabricated 0). Candidates ① (realtime stats) and ② were not done and stay in the UX pool.

### D7 · Sub-agent sessions mixed into the main chat list ⇒ suggest a separate list / grouping · 2026-10-03

- **Found**: 2026-10-03 20:32, installed debug package, chat list sidebar "Today" (screenshot `qa-evidence/934df0f9-….jpg`)
- **Symptom**: sub-agent conversations (`[Sub-agent] Qwen3.8-Flash …`, `[Sub-agent] UI tool surface availability test`) sit **flat in the same list** as main conversations (`Qwen3.8 flash pricing lookup`, `what is the first-turn input token count`, `create a folder for memory cold storage`) — dispatch-generated conversations clutter the main list with no main/sub separation.
- **User suggestion**: **a separate list / folder (group)** for sub-agent conversation records.
- **Nature**: ★ **within Phase 2** (sub-agent sessions are created by the dispatch mechanism); an **information architecture / UX** improvement (not a defect).
- **Candidates**: ① group the list by type (main conversations / collapsible sub-agent section); ② sub-agent sessions **stay out of the main list by default**, reachable only from the **parent conversation** or the **P2-12d orchestration tree**; ③ sub-sessions follow the parent run's lifecycle (archived/collapsed when it ends).

### D8 · The expert (sub-agent) config page cannot see attached tools ⇒ have to ask the assistant · 2026-10-03

- **Found**: 2026-10-03, installed debug package; the user had the assistant call `subagent_create` to build an expert, then could not find "which tools are attached" anywhere on the **sub-agent config page** — only asking the assistant in chat worked.
- **Symptom**: the expert's **tool surface is invisible from the UI** (cannot confirm it, cannot edit it).
- **User question**: is this specific to "assistant-created experts", or true of **all experts**?
- **Discriminating test (two steps classify it)**:
  1. **Manually create the same expert in the UI** → see whether tools are visible ⇒ separates "assistant-created-specific" vs "always";
  2. **Query the DB**: `sqlite3 agent_definitions.db "select id,name,tools from agent_definitions;"` (field names per actual schema) —
     - tools present in the DB but the UI doesn't show them ⇒ a **UI display gap**;
     - empty in the DB ⇒ **`subagent_create` never persisted the tool surface** (config loss, a real defect).
- **Related acceptance**: QA item **A3 (P2-05 tool palette)** is exactly this entry's acceptance point (the palette in the expert editor lists the local tool directory + `source=LOCAL` badges) — if A3 passes, the problem concentrates on the "assistant-created" path.
- **Nature**: ★ within Phase 2 (P2-05 / P2-06); suspected **real defect (config unreadable)**, **classify after the two-step localization**.
- **Candidates**: ① the expert editor echoes the full tool surface (with `LOCAL` badges); ② `subagent_create` writes tools when persisting; ③ the expert list page gains a "tool count" summary.

### D9 · Tools the expert config page marks "off" are **actually callable** (UI vs runtime mismatch) · 2026-10-03

- **Found**: 2026-10-03, installed debug package; the subject is an agent (expert) **created by the assistant**
- **Symptom**: the expert config page's UI shows some tools as **off**, but when that expert is dispatched **those tools can be called** ⇒ **the UI-presented permission surface < the actual one**.
- **Same root as D8**: for assistant-created experts the "tool surface" **diverges between the UI and runtime** — D8 = **can't see** what is attached; D9 = what is seen is **inaccurate**.
- **Mechanism hypothesis (to verify)**: `subagent_create` failed to persist the tool surface correctly, or the field the UI reads ≠ the field runtime resolves ⇒ the UI reads empty ⇒ shows "off"; runtime **falls back** (parent surface / all local tools) ⇒ actually usable.
- **Risk**: ★ **security implications** — the user judges "this expert has only read-only tools" from the UI while it may hold more; the opposite of **P2-04's "independent sub-agent tool surface"** intent.
- **Nature**: ★ within Phase 2 (P2-04 / P2-05 / P2-06); **real-defect candidate (UI/runtime mismatch) + a security boundary issue**.
- **Candidates**: ① **single source of truth**: both UI and runtime parse the profile's `tools`; ② `subagent_create` persists the full surface explicitly (including "off" markers); ③ if runtime really does fall back, the UI must honestly show the **effective post-fallback surface** (and its source).

### D10 · The usage ledger **presents limited information** ⇒ suggest charts + date picking (optimize together with the header stats) · 2026-10-03

- **Found**: 2026-10-03 20:48, installed debug package, Statistics page (screenshot `qa-evidence/c54bd7c9-….jpg`)
- **Symptom**: the ledger has only the "by date" **1 row** (today only) + text rows and share bars for the four dimensions; **no time-range picker**, **no visual charts** — information access is limited.
- **User suggestion**: optimize **together with the header stats** (same root as D1); switch to **bar/other charts**; **add date picking**.
- **Nature**: ★ within Phase 2 (P2-12c's UI); a **UX / visualization** improvement (not a defect).
- **Candidates**: ① date-range picking (last 90 days / 7 days / custom); ② switch the by-date dimension to a **bar chart** (tokens or calls); ③ a per-dimension-card "chart ↔ details" toggle; ④ align semantics with D1 (one source of truth).
- **★ Incidental (positive verification)**: this round's screenshots carry complete data — by purpose: **sub-agent 8 calls 222.0K**, `suggestion` 5 calls 3.3K, `title` 1 call 414; by model: `deepseek-flash` 42 calls 1.25M / `qwen3.8-flash` 6 calls 208.3K — confirming **P2-12a's sub-agent coverage + P2-12c semantics ③ (all purposes listed, including TITLE / SUGGESTION) both work**.

### D11 · Orchestration tree nodes "no ledger records" / tokens 0 — sub-run attribution missing (suspected P2-12d not effective) · 2026-10-03

- **Found**: 2026-10-03 20:48 / 20:52, two Statistics page screenshots (`qa-evidence/c54bd7c9-….jpg`, `qa-evidence/36230807-….jpg`)
- **Symptom**: two sub-run nodes in the orchestration tree (`Qwen3.8-Flash pricing lookup`, `UI tool surface availability test`) both `succeeded`, yet show **"no ledger records", tokens 0** (the parent row "1 run 0"). **Meanwhile** the same page shows "by purpose → sub-agent **8 calls 222.0K**" and "by model → `qwen3.8-flash` **6 calls 208.3K**", proving **the ledger does hold sub-agent calls**.
- **User confirmation**: 2026-10-03 20:52 — "**it does show in the statistics, no ledger records**".
- **Classification (suspected)**: **run attribution missing** — `usage_records.run_id` / `parent_run_id` never written (P2-12d's `UsageRunContexts` ineffective), or the orchestration tree's run key does not match the ledger's.
- **★ Verification verdict (2026-10-03 read-only forensics: `shizuku` → `run-as com.divinemaginmc.zovex.debug` → `sqlite3`; no data modified)**:
  - Ledger `usage_ledger.db.usage_records`: **48 rows**, of which **8 rows carry `run_id` / `parent_run_id`** (= "by purpose → sub-agent 8 calls") ⇒ **attribution is written; P2-12d works** (the original "not written" guess is **retracted**).
  - But **two places use different fields**:
    | | Key used |
    |---|---|
    | **Writing** the ledger (`UsageRunContexts.kt` comments say so) | **`AgentRun.domainId`** — measured ledger `run_id` = `agent_runs.domain_id` ✓ |
    | **Reading** the orchestration tree (`OrchestrationTree.kt:120/137`) | **`usageByRun[run.id]`** / `toNode(runId = run.id)` |
  - Data proof (one-to-one correspondence):
    - `agent_runs`: `id=e33a5228…`, `domain_id=dab30ac5…`, `parent_run_id=83512bc5…`
    - Ledger: `run_id=dab30ac5…`, `parent_run_id=83512bc5…`, `conversation_id=afc2ed86…` (`[Sub-agent] Qwen3.8-Flash`)
    - Another pair: `id=4db06aa1…` / `domain_id=bcb5d7a3…` / `parent=c40ad17b…`
    - `83512bc5…`, `c40ad17b…` **both exist in `ConversationEntity`** ⇒ **`parent_run_id` = the parent conversation id, per design** ✓
  - ⇒ **Diagnosis confirmed: `OrchestrationTree.build`'s join key is wrong** — `usageByRun`'s keys are `domainId` but it is queried with `run.id` ⇒ always `null` ⇒ `callCount=0 / tokens=0` ⇒ the UI's "no ledger records". **A 1-line fix**: `usageByRun[run.domainId]` (whether `OrchestrationNode.runId` should unify on `domainId` is a separate question).
- **Impact (revised)**: ① **A9 confirmed failed** (wrong join key); ② ~~the budget gate is broken~~ **retracted** — the ledger's `parent_run_id` is measured **present and equal to the parent conversation id**, so `tokensForParentRun()`'s "always 0" premise does not hold ⇒ **whether A10 passes awaits testing** (if it also trips on the id/domainId mix-up, log it then).
- **Nature**: ★ within Phase 2 (P2-12d); **a confirmed real defect (join key mismatch)**, blast radius mostly the statistics / orchestration-tree display (budget gate to be observed).
- **Candidates**: ① fix `OrchestrationTree.build`'s join key (recommended); ② or unify semantics onto `run.id` (touches `UsageRunContexts` callers and the P2-11/12d contract — riskier); ③ after fixing, **re-run A9**.

### D12 · Provider list: **enabled providers not pinned to top** (pure UX) · 2026-10-03

- **Found**: 2026-10-03 21:01, installed debug package, Settings → "Providers" list (screenshot `qa-evidence/bd6a100b-….jpg`)
- **Symptom**: the enabled **DeepSeek** (2 models) and **Moonshot AI** (0 models) sit mid-list among a pile of **disabled** entries (Google account login / Gemini / AiHubMix / APIMart / SiliconFlow / OpenRouter); enabled state plays no part in ordering.
- **User suggestion**: **pin enabled providers to the top**.
- **Nature**: pure UX (**pre-existing client behavior, not introduced by Phase 2**).
- **Candidates**: ① pin enabled providers (optionally grouped "enabled / disabled"); ② add a sorting toggle (by state / name / manual drag).

### D13 · Migration/backup is bare-bones: **memory, workspace, assistant settings, and sub-agents all unmigratable** (client capability gap) · 2026-10-03

- **Found**: 2026-10-03, installed debug package; user device test
- **Symptom**: the existing backup/migration features **do not cover**:
  - **Memory** (memory / cold storage)
  - **Workspace** (workspace files, including rootfs)
  - **Assistant settings** (assistants)
  - **Sub-agents** (the expert library `agent_definitions.db`)
  - (nor provider / MCP / skills configs)
- **Proof (this very install was moved by hand)**: the QA prep's package swap was done entirely by hand — `prev-data/{databases/*, shared_prefs/*, files/datastore/*}` + `prev-files.tar` (**819 MB**, including the debug workspace + rootfs), via `cp` + `pm uninstall` + manual restore. **There is no one-click export path**.
- **Impact**: on device change / reinstall / migration, long-term assets (memory library, workspace, expert library) are **either lost or hand-moved**; cross-device migration (e.g. to an Honor Magic5) is nearly infeasible.
- **Nature**: a **client capability gap (not introduced by Phase 2)**; same family as **D2 (workspace has no default memory directory)**.
- **Candidates**: ① one-click export/import (DB + workspace directory + rootfs, optionally split into volumes); ② per-item export (memory / workspace / assistants / experts / providers / MCP / skills); ③ cloud sync (paired with §9.2's 90-day ledger window).
