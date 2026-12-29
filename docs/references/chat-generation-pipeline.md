# Message Generation Pipeline

This document describes the complete data flow from a user sending a message to the AI reply
finishing, along with the core classes and processing stages involved.

## Core class overview

| Class                      | Responsibility                                                          |
|----------------------------|-------------------------------------------------------------------------|
| `ChatService`              | Entry point and orchestration layer; manages all sessions and exposes the public operations |
| `ConversationSession`      | State container for a single session (reference counting, generation Job, processing state) |
| `GenerationHandler`        | Core generation logic; drives the Step loop and tool calls               |
| `InputMessageTransformer`  | Pipeline transforming the message list before it is sent to the API      |
| `OutputMessageTransformer` | Pipeline transforming the message list after streaming chunks arrive     |

---

## The complete generation pipeline

```
User sends a message
    │
    ▼
ChatService.sendMessage()
    ├── Cancels the previous Job (cancel + join)
    ├── finishInterruptedPendingTools()  // completes Tool outputs left interrupted last time
    ├── preprocessUserInputParts()       // runs assistant regex replacements on the user text
    ├── Appends UIMessage(USER) to Conversation.messageNodes
    └── handleMessageComplete()
            │
            ▼
        GenerationHandler.generateText()   ← Flow<GenerationChunk>
            │  (loop of at most maxSteps=256 rounds)
            │
            ├─ [no pending Tool] generateInternal()
            │       ├── builds internalMessages
            │       │       ├── System message (system prompt + memory + tool.systemPrompt)
            │       │       ├── limitContext() trims history in tiers by contextMessageLimit
            │       │       └── InputTransformers pipeline
            │       ├── builds TextGenerationParams
            │       └── calls the Provider
            │               ├── stream=true → providerImpl.streamText() emits chunk by chunk
            │               └── stream=false → providerImpl.generateText() returns once
            │
            ├─ Every chunk received → OutputTransformers.transforms() (real time)
            │                  → OutputTransformers.visualTransforms() → emit GenerationChunk
            │
            ├─ Generation finished → OutputTransformers.visualTransforms()
            │           → OutputTransformers.onGenerationFinish()
            │           → sets message.finishedAt
            │
            ├─ Checks the latest message for unexecuted Tools
            │       ├── no Tool → break (generation ends)
            │       ├── Tool needing approval → set ToolApprovalState.Pending
            │       │                        → emit → break (waiting for user approval)
            │       └── approved Tool → execute the tool (see below)
            │
            ├─ Tool execution
            │       ├── Denied → output {"error": "denied by user"}
            │       ├── Answered → use the user-provided answer directly
            │       └── Auto / Approved → toolDef.execute(args)
            │               ├── output over 32KB with shell permission → truncate and write to a file
            │               └── CancellationException must propagate upward (never swallow it)
            │
            └─ Writes the execution result back into messages → emit → next Step
                    (Tool results are inlined in the ASSISTANT message's parts; no TOOL-role message is created)

    ▼
onCompletion (Flow ends or is cancelled)
    ├── cancelLiveUpdateNotification()
    ├── finishReasoning() on all messages (safety net)
    └── if the app is not in the foreground → sendGenerationDoneNotification()

    ▼
onSuccess
    ├── saveConversation()
    ├── generateTitle()    (async, uses titleModel)
    └── generateSuggestion() (async, uses suggestionModel)
```

---

## Stage 1: user message preprocessing

**Entry point**: `ChatService.preprocessUserInputParts()`

Runs `Assistant.replaceRegexes(scope=USER)` on the user's `UIMessagePart.Text` — the regex
replacement rules with `AffectScope.USER` configured on the assistant — to normalize or
redact input text. Non-text parts (images, documents, etc.) are not touched.

---

## Stage 2: the InputMessage transformer pipeline

**Timing**: called in `generateInternal()` after `internalMessages` is built, before sending to the API.

Transformers run in order (`fold`); each receives the previous one's output:

| # | Transformer                   | Description                                                        |
|----|-------------------------------|--------------------------------------------------------------------|
| 1  | `TimeReminderTransformer`     | Injects the current time/date into the system message              |
| 2  | `PromptInjectionTransformer`  | Injects prompts from ModeInjection and Lorebooks                   |
| 3  | `PlaceholderTransformer`      | Replaces `{{placeholder}}` tokens in messages                      |
| 4  | `DocumentAsPromptTransformer` | Converts document attachments into injected text content           |
| 5  | `OcrTransformer`              | OCRs image parts and appends the recognized text                   |
| 6  | `TemplateTransformer`         | Renders messages with the Pebble template engine (time/date/role vars) |
| 7  | `WorkspaceReminderTransformer`| Injects a workspace path reminder when the conversation has a Workspace |

`PromptInjectionTransformer` supports four injection positions:

- `BEFORE_SYSTEM_PROMPT` / `AFTER_SYSTEM_PROMPT` — before/after the system message
- `TOP_OF_CHAT` — before the first user message
- `BOTTOM_OF_CHAT` — before the last message
- `AT_DEPTH` — N messages back from the newest

---

## Stage 3: the OutputMessage transformer pipeline

Invoked at three points:

| Timing                        | Method                 | Description                                                |
|-------------------------------|------------------------|------------------------------------------------------------|
| Streaming chunk arrives (real time) | `transforms()`         | Real transform, used for internal message storage          |
| Streaming chunk arrives (UI display) | `visualTransforms()`   | Visual transform only; does not affect storage (e.g. streaming think-tag conversion) |
| Generation fully finished     | `onGenerationFinish()` | Final post-processing, e.g. flushing base64 images to disk |

Current output transformers:

| Transformer                          | transforms             | visualTransform                    | onGenerationFinish         |
|--------------------------------------|------------------------|------------------------------------|----------------------------|
| `ThinkTagTransformer`                | —                      | ✓ (`<think>` → Reasoning part)     | ✓ (final extraction)       |
| `Base64ImageToLocalFileTransformer`  | —                      | —                                  | ✓ (base64 → local file)    |
| `RegexOutputTransformer`             | ✓ (assistant regex OUTPUT replacements) | —                  | —                          |

---

## Stage 4: the tool system

### Tool registration order

`handleMessageComplete()` builds the tool list in this order:

1. **Search Tools** (`createSearchTools`) — when `settings.enableWebSearch = true`
2. **Local Tools** (`localTools.getTools(assistant.localTools)`) — enabled per assistant config:
  - `JavascriptEngine`: runs JS snippets
  - `TimeInfo`: current time
  - `Clipboard`: read/write the clipboard
  - `Tts`: text to speech
  - `AskUser`: ask the user a question (needs approval)
  - `ScreenTime`: screen usage time
3. **Conversation Tools** (`createConversationTools`) — when `enableRecentChatsReference = true`, query past conversations
4. **Workspace Tools** (`createWorkspaceToolsIfReady`) — injected when the Workspace Shell is ready, including `workspace_shell`
5. **Skill Tools** (`createSkillTools`) — the assistant's enabled skill list
6. **MCP Tools** — tools of every connected MCP server, named `mcp__{serverName}__{toolName}`
7. **Memory Tools** (`buildMemoryTools`, built into GenerationHandler) — when `enableMemory = true`, supports creating/updating/deleting memories

### Tool approval state machine

```
Auto (default)
    │ toolDef.needsApproval() == true
    ▼
Pending ──── user action ────► Approved → execute the tool
                       ──► Denied   → return the denial error
                       ──► Answered → use the user-provided text as the result
```

Approval flows through `ChatService.handleToolApproval()`, which updates the state and calls
`handleMessageComplete()` again; `GenerationHandler` sees the Tool's `canResumeExecution`,
skips generation this round, and goes straight to tool execution.

### Tool output truncation

When the Workspace Shell tool is available and tool output exceeds **32KB**, it is truncated:

- The first 4KB stays in the message
- The full output is written to `filesDir/tool_outputs/{toolCallId}.txt`
- The message includes a hint with the shell command to read it

---

## Stage 5: session lifecycle management

`ConversationSession` manages its memory lifecycle with **atomic reference counting**:

- `acquire()` / `release()` — called when UI pages open/close
- `refCount == 0 && !isGenerating` — after a 5-second idle timeout, `ChatService.removeSession()` cleans the session up
- `setJob()` — stores the generation Job; on completion it nulls itself and triggers the idle check

---

## Stage 6: background notifications

| Notification           | Trigger                              | Channel                                    |
|------------------------|--------------------------------------|--------------------------------------------|
| Live Update (ongoing)  | generating while the app is backgrounded | `CHAT_LIVE_UPDATE_NOTIFICATION_CHANNEL_ID` |
| Generation completed   | generation finished while backgrounded | `CHAT_COMPLETED_NOTIFICATION_CHANNEL_ID`   |

The Live Update notification refreshes with the current generation state:

- Tool executing → shows the tool name and an input preview
- Reasoning → shows a snippet of the reasoning content
- Writing the reply → shows a snippet of the text content

---

## Key file paths

```
app/src/main/java/com/divinemaginmc/zovex/
├── service/
│   ├── ChatService.kt              # orchestration entry point
│   └── ConversationSession.kt      # per-session state container
└── data/ai/
    ├── GenerationHandler.kt        # core generation logic
    ├── transformers/
    │   ├── Transformer.kt                  # interface definitions and extension functions
    │   ├── PromptInjectionTransformer.kt
    │   ├── TemplateTransformer.kt
    │   ├── TimeReminderTransformer.kt
    │   ├── ThinkTagTransformer.kt
    │   ├── RegexOutputTransformer.kt
    │   ├── DocumentAsPromptTransformer.kt
    │   ├── OcrTransformer.kt
    │   ├── Base64ImageToLocalFileTransformer.kt
    │   ├── PlaceholderTransformer.kt
    │   └── WorkspaceReminderTransformer.kt
    └── tools/
        ├── SearchTools.kt
        ├── ConversationTools.kt
        ├── WorkspaceTools.kt
        ├── SkillsTools.kt
        ├── MemoryTools.kt
        └── local/
            └── LocalTools.kt       # local tool registry
```
