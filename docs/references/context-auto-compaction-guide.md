# Context Auto-Compaction Redesign Guide

Review date: 2026-08-01  
Scope: records the pre-rework baseline, reference implementations, and the follow-up design.
"Current implementation" below refers to the pre-rework code.

> 2026-08-01 implementation update: manual compaction now writes a standalone summary and a
> message boundary; the original `message_node` rows are no longer deleted. Model requests read
> "summary + raw messages after the boundary". The settings page gained an auto-compaction switch
> and a trigger percentage, and models with a known `Model.contextLength` get a budget check
> before the request. Streaming generation results are merged back into the full conversation by
> message ID; the summary prefix is never written into or selected from any original message node.

## 1. Confirmed symptoms

### 1.1 Pre-rework: manual compaction made old messages vanish from the current conversation

Confirmed directly from the code:

- `CompressContextDialog.kt`'s warning text said explicitly that "compressing the context will reset all messages in the current conversation".
- `ChatService.compressConversation()` split old messages into a "to-compact part" and recent messages, called the compaction model, built new `messageNodes`, and finally overwrote the conversation with `conversation.copy(messageNodes = newMessageNodes)`.
- `ConversationRepository.updateConversation()` ran `messageNodeDAO.deleteByConversation()` before writing the new nodes, then inserted the new ones.
- The `message_node` table had no archived copy, and the full-text index was rebuilt against the new conversation too. So old nodes were not merely hidden from the UI — under the then-current implementation there really was no recoverable historical copy.

Key locations:

```text
app/src/main/java/com/divinemaginmc/zovex/service/ChatService.kt:1252-1341
app/src/main/java/com/divinemaginmc/zovex/data/repository/ConversationRepository.kt:296-306
app/src/main/java/com/divinemaginmc/zovex/data/db/dao/MessageNodeDAO.kt:37-38
app/src/main/res/values/strings.xml:273
```

### 1.2 Pre-rework: no general auto-compaction or overflow recovery

`compressConversation()`'s only call chain was the manual entry on the chat page:

```text
FilesPicker -> ChatPage -> ChatVM.handleCompressContext -> ChatService.compressConversation
```

The generation pipeline passed `conversation.currentMessages` straight to `GenerationHandler`.
On send failure, `ChatService.handleMessageComplete()` only saved state and called `addError()`;
it did not detect context overflow, call the compaction model, rebuild the request, or retry
automatically. So when a provider rejected an over-long context, the "stopped halfway" the user
saw was a reasonable outcome of the then-current design.

Additional limitations:

- `Assistant.contextMessageSize` defaulted to `0`, meaning unlimited message count.
- `limitContext()` only truncated by message count, keeping full tool-call dependencies; no
  summarization and no token budget.
- `AICoreProvider` specially kept the last 6 messages for Gemini Nano — a provider-specific
  truncation, not general auto-compaction.
- `Model.contextLength` already existed but was not wired into the request budget.
- Mid-way stops could also come from network errors, the tool wall-clock budget, or the max step
  count; later work should distinguish these by the error type in logs rather than attributing
  every stop to context overflow.

Key locations:

```text
app/src/main/java/com/divinemaginmc/zovex/service/ChatService.kt:858-864, 1018-1036
app/src/main/java/com/divinemaginmc/zovex/data/ai/GenerationHandler.kt:990
ai/src/main/java/com/divinemaginmc/ai/ui/Message.kt:272-315
app/src/main/java/com/divinemaginmc/zovex/data/model/Assistant.kt:27
ai/src/main/java/com/divinemaginmc/ai/provider/Model.kt:21
```

### 1.3 Pre-rework: no auto-compaction switch or threshold on the settings page

The settings already had a compaction model and compaction prompt:

```text
compressModelId
compressPrompt
```

They only chose the model and prompt for manual compaction. `Settings` had no auto-compaction
config — no `enabled`, trigger ratio, retained budget, or failure retry — and the settings page
had no corresponding controls. Symptom confirmed.

## 2. Reference implementations

The following projects were shallow-cloned to `D:\Temp`:

- OpenCode: `D:\Temp\opencode`, commit `19231fce4b70aa5f7894a0a0eb20ff29bd417db5`
- Aider: `D:\Temp\aider`, commit `5dc9490bb35f9729ef2c95d00a19ccd30c26339c`

### What OpenCode does well

Reference files:

```text
D:\Temp\opencode\packages\opencode\src\session\compaction.ts
D:\Temp\opencode\packages\opencode\src\session\overflow.ts
D:\Temp\opencode\packages\opencode\src\session\processor.ts
D:\Temp\opencode\packages\core\src\session\compaction.ts
D:\Temp\opencode\packages\core\src\session\history.ts
```

Core approach:

1. Take the model's context limit minus the output budget and a safety buffer to get the usable input budget.
2. Trigger auto-compaction on a token estimate before the request, and run a recovery path again when the provider reports overflow.
3. Keep the tail by full user turns; tool calls and tool results are never split. The tail is chosen by token budget rather than a fixed message count.
4. The compaction summary is a persisted event with boundary markers. Old messages stay in the database; loading for the model starts from the latest compaction boundary.
5. On summary failure the original conversation is kept and the error reported; on success a synthetic continuation lets the original request auto-continue at most once.
6. Old tool output gets separate truncation or marking so one tool result cannot fill the whole compaction request.
7. Each compaction carries metadata (`auto`, `overflow`, tail start, etc.) for UI display, rollback, and diagnostics.

### What Aider does well

Reference files:

```text
D:\Temp\aider\aider\history.py
```

Core approach:

1. Count each message's tokens with the model's tokenizer and decide "too big" against the total budget.
2. Keep roughly the tail half of the budget first; send the head to the summarization model.
3. If summary + tail still exceeds the limit, compact recursively with a depth cap to avoid a compaction loop.
4. Reserve safety headroom for summary requests and support retrying across several models in order.
5. The summary result carries an explicit summary prefix and becomes part of the following context.

This project should adopt OpenCode's "persisted boundary + auto-continue" structure first, then
absorb Aider's tokenizer use, recursive compaction, and multi-model failure fallback.

## 3. Recommended target design

### 3.1 Data layer: compaction only changes the model view, never deletes the originals

Add a standalone `conversation_compaction` table instead of continuing to overwrite `message_node`:

- `id`
- `conversation_id`
- `sequence`
- `source_end_node_id` or a stably locatable source range
- `tail_start_node_id`
- `summary`
- `summary_model_id`
- `auto`, `overflow`, `status`
- `created_at`, `completed_at`, error message

On successful compaction, write one compaction record plus the active boundary in the same Room
transaction. The original `message_node` rows are kept and the chat history page can still show
the full record; the request builder reads only "the latest summary + the raw tail after the
boundary".

Manual and auto compaction must share one service. Manual compaction no longer calls
`updateConversation()` to delete nodes; it only creates a manual compaction record. Users can
then diff before/after and keep using the original context when compaction fails.

### 3.2 Configuration layer: explainable auto-compaction settings

Add to `Settings`:

- `autoCompactionEnabled`
- `autoCompactionTriggerRatio`, default about `0.80`
- `compactionReservedOutputTokens`
- `compactionPreserveRecentTokens` or a retained-turn count
- `compactionMaxRetriesPerTurn`, fixed at 1, to prevent loops
- Keep reusing the existing `compressModelId` and `compressPrompt`

The settings page should show the current model's context length, the estimated trigger point,
and the note that "compaction never deletes original history". Migration defaults for existing
users need to be explicit: recommended is off-by-default for upgraded users with a one-time
notice, while new installs can default on — avoiding sudden extra summary requests and costs
after an upgrade.

### 3.3 Request layer: a unified `ContextBudgetPlanner`

Do not guess by message count inside `ChatService`. Call the planner in `GenerationHandler`
after the system prompt, history, tool descriptions, and input transforms are assembled:

1. Read `Model.contextLength`; when unknown, rely only on provider overflow recovery and never truncate aggressively.
2. Estimate the full request's tokens and subtract the output cap and safety buffer.
3. When past the trigger ratio, choose complete history turns as the compaction head.
4. Keep the current user turn and any unfinished tool call with its result; never compact half a call while approval is pending.
5. Generate or update the anchored summary, merging the previous summary in and dropping facts that are now stale.
6. Return the "summary + raw tail" model view of the messages and persist the compaction event.

Prefer calibrating the estimate with each provider's real usage feedback; without a tokenizer use
a conservative estimate and always reserve room for output and tool schemas. Do not treat
`contextMessageSize` as a token limit — it stays a legacy option for users to cap history by hand.

### 3.4 Automatic flow and failure semantics

Every user turn and every tool step goes through the same budget check:

```text
assemble request
  -> under threshold: send normally
  -> near threshold: compact first, then send
  -> provider returns context overflow: compact and retry once
  -> summary succeeded: rebuild the request from the compaction boundary and auto-continue once
  -> summary failed / overflow again: keep the original messages, show a clear error, delete nothing
```

Implementation needs:

- One compaction mutex per session so a user clicking manual compaction and auto-compaction cannot write concurrently.
- A compaction epoch or retry counter to stop an infinite "still over the limit after compaction" loop.
- Auto-continuation messages marked as synthetic, never shown as real user input.
- Interrupted compaction, network failure, unconfigured model, or a disabled provider must all leave the original conversation usable.
- Background jobs, Telegram, and sub-agents must reuse the same service — not just the chat page.
- Log start, success, failure, overflow, retained tokens, and the summary model, so "stopped halfway" can be explained truthfully.

### 3.5 UI handling

- Add the auto-compaction switch, trigger ratio, retained turns/tokens, and compaction model picker to model or assistant settings.
- The conversation page shows a "compacting context" state and blocks duplicate triggers.
- Compaction records display as timeline markers, with entry points to view the summary, view the pre-compaction history, and roll back the active boundary.
- The manual compaction confirmation copy becomes "generates a summary for the model request; original messages are kept" so it stops implying messages get reset.

## 4. Implementation order

1. Add the Room entity, migration, DAO, and the `ConversationCompaction` domain object, plus tests asserting "compaction failure deletes no nodes".
2. Build the token budget planner, full-turn selection, tool-output truncation, and the anchored summary prompt.
3. Switch manual compaction to writing a compaction record, and wire the unified planner into `GenerationHandler` before requests.
4. Hook one auto-compaction + auto-continue into the provider overflow error path.
5. Add the settings page, conversation state, history view/rollback, and log metrics.
6. Add tests for OpenAI, Claude, Google, OpenRouter, AICore, tool calls, image attachments, concurrent compaction, and migration, then verify on a real device.

## 5. Acceptance criteria

- After manual or auto compaction, the original `message_node` count never decreases, and the summary and boundary are queryable.
- The next request sends only the summary and the tail, with tool calls/results intact.
- Models with a known context length auto-compact before the threshold; provider overflow past the threshold auto-recovers at most once.
- When the summary model fails, the network fails, or the compaction request itself overflows, the original conversation stays usable and the user sees the concrete reason.
- Repeated compaction does not accumulate old summaries; the new summary merges and replaces the previous active one.
- Auto-compaction can be turned off in settings, and with it off an overflow never silently deletes or rewrites history.
- Logs can distinguish context overflow, network errors, the tool wall-clock budget, the max step count, and user-initiated stops.

This implementation passed Kotlin compilation, context-compaction unit tests, and a full Debug
APK build using the local Android Studio JBR and Android SDK.
