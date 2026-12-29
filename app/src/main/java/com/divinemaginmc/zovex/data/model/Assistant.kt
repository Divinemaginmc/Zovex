package com.divinemaginmc.zovex.data.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import com.divinemaginmc.ai.core.MessageRole
import com.divinemaginmc.ai.provider.CustomBody
import com.divinemaginmc.ai.provider.CustomHeader
import com.divinemaginmc.ai.ui.UIMessage
import com.divinemaginmc.ai.core.ReasoningLevel
import com.divinemaginmc.zovex.data.ai.tools.LenientLocalToolListSerializer
import com.divinemaginmc.zovex.data.ai.tools.LocalToolOption
import com.divinemaginmc.zovex.data.ai.tools.ToolSurfaceMode
import com.divinemaginmc.zovex.utils.SimpleCache
import java.util.concurrent.TimeUnit
import kotlin.uuid.Uuid

@Serializable
data class Assistant(
    val id: Uuid = Uuid.random(),
    val chatModelId: Uuid? = null, // null = use the global default model
    val name: String = "",
    val avatar: Avatar = Avatar.Dummy,
    val useAssistantAvatar: Boolean = false, // Use the assistant avatar instead of the model avatar
    val tags: List<Uuid> = emptyList(),
    val systemPrompt: String = "",
    val temperature: Float? = null,
    val topP: Float? = null,
    // Context message cap; beyond it messages truncate stepwise. 0 = unlimited
    val contextMessageLimit: Int = 0,
    val streamOutput: Boolean = true,
    val enableMemory: Boolean = false,
    val useGlobalMemory: Boolean = false, // Use global shared memory instead of assistant-isolated memory
    val enableRecentChatsReference: Boolean = false,
    val messageTemplate: String = "{{ message }}",
    val presetMessages: List<UIMessage> = emptyList(),
    val quickMessageIds: Set<Uuid> = emptySet(),
    val regexes: List<AssistantRegex> = emptyList(),
    val reasoningLevel: ReasoningLevel = ReasoningLevel.AUTO,
    val maxTokens: Int? = null,
    val customHeaders: List<CustomHeader> = emptyList(),
    val customBodies: List<CustomBody> = emptyList(),
    val mcpServers: Set<Uuid> = emptySet(),
    @Serializable(with = LenientLocalToolListSerializer::class)
    val localTools: List<LocalToolOption> = listOf(LocalToolOption.TimeInfo),
    val enableWebSearch: Boolean = false, // Web search toggle (per assistant)
    val workspaceId: Uuid? = null,
    val background: String? = null, // Chat background image (local file URI or URL); null = no background
    val backgroundOpacity: Float = 1.0f, // Background opacity (0..1)
    val useGradientBackground: Boolean = false, // When on, the chat page uses a dynamic gradient background
    // Per-theme wallpapers. Null falls back to [background], so an assistant that
    // never touched these is byte-identical in the store.
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val darkBackground: String? = null, // Dark-theme wallpaper; null falls back to background
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val lightBackground: String? = null, // Light-theme wallpaper; null falls back to background
    // Which slot wins. AUTO is the original rule (per-theme slot, else [background]).
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val backgroundMode: AssistantBackgroundMode = AssistantBackgroundMode.AUTO,
    val modeInjectionIds: Set<Uuid> = emptySet(),      // Associated mode-injection ids
    val lorebookIds: Set<Uuid> = emptySet(),            // Associated Lorebook ids
    val enabledSkills: Set<String> = emptySet(),        // Enabled skill names
    val enableTimeReminder: Boolean = false,            // Time-gap reminder injection
    val timeReminderIntervalMinutes: Int = 60,          // Time-reminder interval (minutes, at least 1)
    // Phase 11 — Sub-agents settings. Defaults to "inherit from main" (null model id +
    // empty system prompt → built-in focused-sub-agent prompt). Each assistant has its
    // own concurrency cap; we hard-cap globally at 16 across all assistants in the engine.
    val subAgentModelId: Uuid? = null,
    val subAgentSystemPrompt: String = "",
    val maxConcurrentSubAgents: Int = 3,
    // Phase 15 — Per-task token budget. Both null = no budget enforcement. The LLM
    // checks via `check_token_usage`; auto-stop integration into GenerationHandler is
    // Phase 15.5 follow-up.
    val tokenBudgetSoftCap: Int? = null,
    val tokenBudgetHardCap: Int? = null,
    // Phase 16 — Fast-path router. Off by default per spec. When ON, ChatService runs
    // FastPathRouter.route() on the user's message before firing the LLM; matched intents
    // execute the matching tool directly and skip the LLM. Conservative matching — falls
    // through to the LLM whenever in doubt. Per-tool HARDLINE / approval still apply at
    // the dispatch level; v1 only matches read-only tools so approval is a non-issue.
    val fastPathRouterEnabled: Boolean = false,
    val allowConversationSystemPrompt: Boolean = false, // Allow the conversation to override the system prompt
    val allowConversationPromptInjection: Boolean = false, // Allow the conversation to bind its own prompt injections
    // Phase 17 (⑥) — Optional per-tool-result token budget. null = upstream behaviour unchanged
    // (the fixed 32 KB character gate in GenerationLoop.maybeTruncateToolOutput). When set,
    // oversized tool results are trimmed to roughly this many tokens keeping head + tail, and
    // the full text is still spilled to /tool_outputs/ for on-demand re-reading.
    // Appended last on purpose: a new field may never shift the position of an existing one.
    val toolResultMaxTokens: Int? = null,
    // Phase 17 (②) — Model-initiated context compaction. Off by default. When ON, this
    // assistant gets a `compact_context` tool that runs the SAME summariser as the manual
    // "compress context" action (ChatService.compressConversation → ContextCompactionPlanner),
    // so the compaction logic itself lives in exactly one place. The shortened context applies
    // from the next turn; the turn that triggered it keeps its raw history.
    // Appended last on purpose: a new field may never shift the position of an existing one.
    val enableCompactContextTool: Boolean = false,
    // Phase 17 (①) — Progressive tool exposure. DIRECT (default) keeps the historical behaviour:
    // every enabled MCP tool's schema is injected on every request. PROGRESSIVE_CATALOG replaces
    // the MCP portion of the tool list with the small `tool_search` / `tool_open` pair, and only
    // activated schemas get injected (from the following turn onwards). Local tools are never
    // catalogued — only MCP tools — so the blast radius of this phase stays small.
    // Appended last on purpose: a new field may never shift the position of an existing one.
    val toolSurfaceMode: ToolSurfaceMode = ToolSurfaceMode.DIRECT,
    // T-04 / (4) - let `subagent_dispatch` carry a slice of THIS conversation to the
    // sub-agent. Off by default, and the flag gates the tool SCHEMA as well as the
    // behaviour: with it off, the subagent_dispatch definition is byte-identical to the
    // pre-T-04 one (prompt-cache safe), and the model has no parameter to fill in.
    val enableSubAgentContextRefs: Boolean = false,
    // T-09 / (8) — freeze the tool surface of sub-agents this assistant dispatches. Off by
    // default. When ON, every sub-agent conversation is filtered down to the headless-safe
    // surface (no `subagent_*` handles, no per-call-approval tools such as eval_javascript /
    // mcp_add / keystore_*, no device-UI-bound tools), and `subagent_dispatch`'s `tools`
    // parameter finally does something: it narrows that surface further. This matters because a
    // headless run auto-approves every tool it is handed, so an unfrozen child could run a tool
    // that is documented to require a per-call user confirmation.
    // With the flag off no freeze record is ever written and ChatService hands every
    // conversation the exact same List<Tool> it built before T-09 (identity filter).
    // Appended last on purpose: a new field may never shift the position of an existing one.
    val enableSubAgentToolSurface: Boolean = false,
    // T-05 / (3) - retry a transient failure of an idempotent READ-ONLY tool at the execution
    // layer (socket timeout, IO error, retryable HTTP status, or a `{"error":"timeout"}`
    // result envelope) with a short exponential backoff, instead of handing the failure back
    // to the model for a whole extra round-trip. Only tools whose every call is a pure read
    // are eligible, so a retry can never duplicate a side effect. Off by default: while it is
    // off the tool-execution path is byte-identical to before - one attempt, no delay.
    // Appended last on purpose: a new field may never shift the position of an existing one.
    val enableToolExecutionRetry: Boolean = false,
    // T-06 / (7) - cold memory: a Markdown knowledge base on disk that the model searches and
    // reads on demand (memory_index / memory_read / memory_write), instead of the always-injected
    // short records kept by `memory_tool`. Off by default; the two tools are only registered when
    // this is on AND workspaceId is bound AND coldMemoryDir is a usable directory inside it.
    // Appended last on purpose: a new field may never shift the position of an existing one.
    val coldMemoryEnabled: Boolean = false,
    // T-06 / (7) - the cold-memory directory INSIDE the bound workspace, in the same form the
    // working-directory picker writes: "/workspace/notes/memory". Null means "not configured",
    // which registers no tools at all.
    // Appended last on purpose: a new field may never shift the position of an existing one.
    val coldMemoryDir: String? = null,
    // P2-02 - per-tool opt-out. `localTools` toggles a whole LocalToolOption group; this set
    // removes individual tools (matched on their exact `Tool.name`) from an otherwise-enabled
    // group, at the single assembly point (`LocalTools.getTools`). Empty (the default) is a
    // strict no-op: the assembled surface AND the persisted JSON stay exactly as they were,
    // which is why the field is `@EncodeDefault(NEVER)` under the store's `encodeDefaults`.
    // Appended last on purpose: a new field may never shift the position of an existing one.
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val disabledLocalTools: Set<String> = emptySet(),
    // P2-07 — per-orchestration token budget for THIS assistant's dispatch trees.
    // One "orchestration" is a parent turn plus every sub-agent run it fans out; the ledger
    // sums all of them by `usage_records.parent_run_id` and P2-13 refuses a further dispatch
    // once the total reaches this ceiling. Null (the default) = unlimited (D8); an expert
    // overrides it for its own run via `AgentDefinition.tokenBudget`. @EncodeDefault(NEVER)
    // keeps an assistant that never touched this setting byte-identical in the store.
    // Appended last on purpose: a new field may never shift the position of an existing one.
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val orchestrationTokenBudget: Long? = null,
    // Context-budget reminder threshold: percentage of the **effective model window** (resolution: Settings.getEffectiveContextLength).
    // When this assistant enables the compact_context tool, reaching the ratio injects <context_reminder> into the request
    // so the model can decide to compact before auto-compaction. Default 70% — deliberately below auto-compaction's default 80%,
    // otherwise the client would force-compact first and the reminder would be moot (@EncodeDefault(NEVER) keeps assistants
    // that never touched this setting byte-identical in the store).
    // Appended last on purpose: a new field may never shift the position of an existing one.
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val contextBudgetReminderPercent: Int = 70,
)

@Serializable
data class QuickMessage(
    val id: Uuid = Uuid.random(),
    val title: String = "",
    val content: String = "",
)

@Serializable
data class AssistantMemory(
    val id: Int,
    val content: String = "",
)

/**
 * How the chat wallpaper is picked from [Assistant.background] and the per-theme
 * [Assistant.darkBackground] / [Assistant.lightBackground].
 */
@Serializable
enum class AssistantBackgroundMode {
    /** Per-theme wallpaper when set, else the common one (the original behaviour). */
    AUTO,

    /** Always the common wallpaper; the per-theme slots are kept but ignored. */
    GENERAL,
}

@Serializable
enum class AssistantAffectScope {
    USER,
    ASSISTANT,
}

@Serializable
data class AssistantRegex(
    val id: Uuid,
    val name: String = "",
    val enabled: Boolean = true,
    val findRegex: String = "", // regex pattern
    val replaceString: String = "", // replacement string
    val affectingScope: Set<AssistantAffectScope> = setOf(),
    val visualOnly: Boolean = false, // Whether it only affects the visual layer
)

// Streaming calls replaceRegexes on every chunk, so compiled regexes must be cached;
// otherwise a long reply recompiles thousands of times; cache failures too, so exceptions are not rebuilt repeatedly
private val regexCache = SimpleCache.builder<String, Result<Regex>>()
    .expireAfterWrite(10, TimeUnit.MINUTES)
    .build()

private fun compileRegexCached(pattern: String): Regex? {
    regexCache.getIfPresent(pattern)?.let { return it.getOrNull() }
    val result = runCatching { Regex(pattern) }.onFailure { it.printStackTrace() }
    regexCache.put(pattern, result)
    return result.getOrNull()
}

fun String.replaceRegexes(
    assistant: Assistant?,
    scope: AssistantAffectScope,
    visual: Boolean = false
): String {
    if (assistant == null) return this
    if (assistant.regexes.isEmpty()) return this
    return assistant.regexes.fold(this) { acc, regex ->
        if (regex.enabled && regex.visualOnly == visual && regex.affectingScope.contains(scope)) {
            val compiled = compileRegexCached(regex.findRegex) ?: return@fold acc
            try {
                acc.replace(
                    regex = compiled,
                    replacement = regex.replaceString,
                )
            } catch (e: Exception) {
                e.printStackTrace()
                // The replacement may reference a missing group; on failure return the original string
                acc
            }
        } else {
            acc
        }
    }
}

/**
 * Injection position
 */
@Serializable
enum class InjectionPosition {
    @SerialName("before_system_prompt")
    BEFORE_SYSTEM_PROMPT,   // before the system prompt

    @SerialName("after_system_prompt")
    AFTER_SYSTEM_PROMPT,    // after the system prompt (most common)

    @SerialName("top_of_chat")
    TOP_OF_CHAT,            // top of the chat (before the first user message)

    @SerialName("bottom_of_chat")
    BOTTOM_OF_CHAT,         // before the newest message (before the current user input)

    @SerialName("at_depth")
    AT_DEPTH,               // insert at a given depth (counted back from the newest message)
}

/**
 * Prompt injections
 *
 * - ModeInjection: injection driven by mode toggles (e.g. study mode)
 * - RegexInjection: injection driven by regex matching (Lorebook)
 */
@Serializable
sealed class PromptInjection {
    abstract val id: Uuid
    abstract val name: String
    abstract val enabled: Boolean
    abstract val priority: Int
    abstract val position: InjectionPosition
    abstract val content: String
    abstract val injectDepth: Int  // used when position is AT_DEPTH: the position counted back from the newest message
    abstract val role: MessageRole  // injection role: USER or ASSISTANT

    /**
     * Mode injection — triggered by toggle state
     */
    @Serializable
    @SerialName("mode")
    data class ModeInjection(
        override val id: Uuid = Uuid.random(),
        override val name: String = "",
        override val enabled: Boolean = true,
        override val priority: Int = 0,
        override val position: InjectionPosition = InjectionPosition.AFTER_SYSTEM_PROMPT,
        override val content: String = "",
        override val injectDepth: Int = 4,
        override val role: MessageRole = MessageRole.USER,
    ) : PromptInjection()

    /**
     * Regex injection — triggered by content matching (Lorebook)
     */
    @Serializable
    @SerialName("regex")
    data class RegexInjection(
        override val id: Uuid = Uuid.random(),
        override val name: String = "",
        override val enabled: Boolean = true,
        override val priority: Int = 0,
        override val position: InjectionPosition = InjectionPosition.AFTER_SYSTEM_PROMPT,
        override val content: String = "",
        override val injectDepth: Int = 4,
        override val role: MessageRole = MessageRole.USER,
        val keywords: List<String> = emptyList(),  // trigger keywords
        val useRegex: Boolean = false,             // whether to match with regex
        val caseSensitive: Boolean = false,        // case-sensitive
        val scanDepth: Int = 4,                    // scan the last N messages
        val constantActive: Boolean = false,       // always active (no matching needed)
    ) : PromptInjection()
}

/**
 * Lorebook — organizes multiple RegexInjection entries
 */
@Serializable
data class Lorebook(
    val id: Uuid = Uuid.random(),
    val name: String = "",
    val description: String = "",
    val enabled: Boolean = true,
    val entries: List<PromptInjection.RegexInjection> = emptyList(),
)

/**
 * Whether a RegexInjection is triggered
 *
 * @param context the context text to scan
 * @return whether it triggered
 */
fun PromptInjection.RegexInjection.isTriggered(context: String): Boolean {
    if (!enabled) return false
    if (constantActive) return true
    if (keywords.isEmpty()) return false

    return keywords.any { keyword ->
        if (useRegex) {
            try {
                val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
                Regex(keyword, options).containsMatchIn(context)
            } catch (e: Exception) {
                false
            }
        } else {
            if (caseSensitive) {
                context.contains(keyword)
            } else {
                context.contains(keyword, ignoreCase = true)
            }
        }
    }
}

/**
 * Extract the context text for matching from a message list
 *
 * @param messages the message list
 * @param scanDepth scan depth (last N messages)
 * @return the concatenated text
 */
fun extractContextForMatching(
    messages: List<UIMessage>,
    scanDepth: Int
): String {
    return messages
        .takeLast(scanDepth)
        .joinToString("\n") { it.toText() }
}

/**
 * Collect all triggered injections, sorted by priority
 *
 * @param injections all injection rules
 * @param context the context text
 * @return the triggered injections, descending by priority
 */
fun getTriggeredInjections(
    injections: List<PromptInjection.RegexInjection>,
    context: String
): List<PromptInjection.RegexInjection> {
    return injections
        .filter { it.isTriggered(context) }
        .sortedByDescending { it.priority }
}
