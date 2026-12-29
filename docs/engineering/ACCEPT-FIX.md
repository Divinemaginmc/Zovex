# PHASE2 Acceptance-Fix Batch (ACCEPT-FIX) · 2026-10-03

> Source: problems found in `QA-PHASE2.md` §D device acceptance. User directive: "solve them in
> one batch"; scope confirmed with the user. Method reuses the `p2xx/` skeleton: `patch.py`
> (uniqueness asserts + already_marker guard) → `put.sh` to the VPS `/tmp/p2xx` → run the patch on
> the VPS (repo `/tmp/pure-t01`) → `harness.py` (local kotlinc) → `selfcheck.py` → `push.sh` →
> `mkpr.py` → `check_ci.py` → `merge_pr.py`. **CI is the only gate** (assembleDebug + testDebugUnitTest).

## Scope (user-confirmed)

Included: **D11 · D8/D9 · D6 · D1 · D12 · D4 · D5**
Excluded: D7, D10 (mid-sized UI, deferred); D2/D3/D13 (missing client capability, new product cards).

## Card table and status
| Card | Item | Root cause | Status |
|---|---|---|---|
| P2-16 | D11 | `OrchestrationTree.build` join key `run.id` vs the ledger's `domainId` | ✅ PR#37 merged `13d518c0` |
| P2-18 | D1 | Statistics header reads `message.usage` (last call) vs the ledger (per call) | ✅ PR#39 merged `b3436497` |
| P2-17 | D12 | Provider list not pinned by enabled | ✅ PR#38 merged `7a09b759` |
| P2-19 | D6 | footer missing tok/s (denominator = generation duration) | ✅ PR#40 merged `bafddbe2` |
| P2-20 | D4 | Four capability switches missing translations (half-i18n) | ✅ PR#41 merged `44a5db0b` |
| P2-21 | D8/D9 | Expert inheritance UI invisible / easy to misread | ✅ PR#42 merged `1dec9d2d` |
| P2-22 | D5 | Install-type tools hard-refused → install = write to disk + disabled by default | ✅ PR#43 merged `9ff6821c` |

> The numbering order is the actual start order (P2-17 is D12, P2-18 is D1 — the reverse of the
> first estimate table).

## Key decisions and follow-ups
- **D6 denominator**: the sum of `usage_records.latency_ms` (per-call latency) — one ledger row =
  one model round trip, and tools execute *between* round trips ⇒ tool time is naturally excluded.
  The statistics page's dimension-card tok/s was **finished by P2-26** (PR #47 / squash `e45e383c`,
  2026-10-04): `UsageStatBucket` gained `measuredOutputTokens` / `generationMs` and a computed
  `tokensPerSecond`, shown on all four dimension cards (day/purpose/model/assistant); hidden when
  nobody reports latency.
- **D1 semantics**: the top token card now reads the ledger `total` (same source as the ledger
  below); counts (conversations/messages/launches) stay in the message DB; falls back to the old
  values when not loaded.
- **D4 grouping half**: `AssistantBasicPage.kt` is a **flat FormItem list with no group headers**;
  moving the switches into "Advanced/Experimental" would be a whole-page refactor, split into
  another card. This card only adds 8 i18n strings for zh + zh-rTW.
  → ✅ **P2-28 closed it (2026-10-04, PR #49 / `664bba35`)**: the four protocol-level switches
  **moved verbatim** into their own card titled "Advanced / Experimental" with the subtitle
  "Protocol-level / experimental switches, all off by default…" (risk note + off-by-default
  labeling), positioned right after the big card. The switches themselves unchanged; 2 new strings
  × three languages. (User decision A = a separate card on the page, not a separate tab.)
- **D8/D9 evidence**: device inspection of the expert library showed all 4 experts with
  `local_tools=NULL` and only `slug` set ⇒ they inherit the parent assistant's full tool surface;
  runtime was already correct, the fix is UI honesty (badge always shown on cards + editor says
  explicitly "inherited = the parent's full surface").
- **D5 semantics**: install = write to disk + disabled by default. When `mcp_update` omits
  `enabled` it still defaulted to true (old behavior kept; recorded as a PR#43 follow-up).
  → ✅ **P2-29 closed it (2026-10-04, PR #50 / `695778a3`)**: switched to an "update ≠ install"
  semantic — omitting `enabled` now defaults to **keeping the server's current state**
  (`old.commonOptions.enable`); explicit values still win. Also fixed `mcp_add`'s prose/schema
  (the *default true* → *false* missed by P2-22) and `mcp_update`'s missing `enabled` parameter
  description. (User decision A = keep the original state.)

## Batch fully closed (2026-10-04)
7 cards, 7 PRs, **all merged** (PR #37–#43): P2-16 `13d518c0` / P2-17 `7a09b759` / P2-18 `b3436497` /
P2-19 `bafddbe2` / P2-20 `44a5db0b` / P2-21 `1dec9d2d` / P2-22 `9ff6821c`.

## Later cards (acceptance leftovers beyond this batch, all merged)
| Card | Item | Deliverable | Result |
|---|---|---|---|
| P2-23 | D7 (main) | Sub-agent session archives into **protected folders** (`Settings.subAgentArchiveFolders`; protected = is a target and non-empty) | PR#44 `84e2a288` |
| P2-24 | D7 (second entry) | Same source picker on the assistant Basic page for the archive folder | PR#45 `8ef376bb` |
| P2-25 | D10 | Statistics page revamp: dropped the 52-week heatmap, added a 30-day stacked bar chart + call-count line chart | PR#46 `5a591ed2` |
| **P2-26** | **D6 (remainder)** | **tok/s added to the statistics page's four dimension cards** | PR#47 `e45e383c` |
| **P2-27** | **D3** | **Audio/video entry + Chat Completions transport + sub-agent `attach_media`** | PR#48 `100f226e` |
| **P2-28** | **D4 (grouping half)** | **The four protocol-level switches split into an "Advanced / Experimental" card + 2 strings × three languages** | PR#49 `664bba35` |
| **P2-29** | **D5 (residue)** | **`mcp_update` keeps the current state when `enabled` is omitted + doc fixes** | PR#50 `695778a3` |

**master is now `695778a3`: 50 PRs all merged, 0 open PRs / 0 open issues.** ★ With this, D4/D5 are
**fully closed** (i18n by P2-20, install-type allowlist by P2-22).
