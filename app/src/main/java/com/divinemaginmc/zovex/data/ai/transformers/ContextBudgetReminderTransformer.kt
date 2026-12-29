package com.divinemaginmc.zovex.data.ai.transformers

import com.divinemaginmc.ai.core.MessageRole
import com.divinemaginmc.ai.ui.UIMessage
import com.divinemaginmc.zovex.data.ai.ContextBudgetPlanner
import com.divinemaginmc.zovex.data.datastore.getEffectiveContextLength

/**
 * Context-budget reminder injection transformer
 *
 * When the request's estimated context usage reaches the assistant's reminder threshold, inject a synthetic
 * `<context_reminder>` before the last user message so the model knows the context is nearly full and can decide
 * whether to call `compact_context` proactively.
 *
 * Injection follows [TimeReminderTransformer] (synthetic user message). Only active when the assistant enables the
 * `compact_context` tool (`Assistant.enableCompactContextTool`) — a reminder is pointless when there is nothing to call.
 *
 * The threshold is per-assistant: `Assistant.contextBudgetReminderPercent` (percentage of the **effective model window**, default
 * 70%). It is deliberately **below** the auto-compaction default (80%): the reminder must arrive before the client's forced compaction
 * so the model can decide on its own; at the same threshold the client would compact first and the reminder would be moot.
 *
 * The window comes from `Settings.getEffectiveContextLength` (the same resolver as auto-compaction and the compaction input budget),
 * the single source of truth for the "model window": provider-reported metadata (OpenRouter `context_length` / Gemini
 * `inputTokenLimit`), the user's explicit token cap, then static `ModelRegistry` entries, in that order. Only when the window
 * is entirely unknown does it skip injecting — guessing a window would fire the reminder at the wrong time.
 */
object ContextBudgetReminderTransformer : InputMessageTransformer {
    override suspend fun transform(
        ctx: TransformerContext,
        messages: List<UIMessage>,
    ): List<UIMessage> {
        if (!ctx.assistant.enableCompactContextTool) return messages
        // The window comes from the same resolver the automatic compactor uses, so the reminder
        // always fires before the client-side compaction that is supposed to be its fallback.
        val contextLength = ctx.settings.getEffectiveContextLength(ctx.model) ?: return messages
        val reminder = buildContextBudgetReminder(
            messages = messages,
            contextLength = contextLength,
            reminderPercent = ctx.assistant.contextBudgetReminderPercent,
        ) ?: return messages
        return injectContextReminder(messages, reminder)
    }
}

/**
 * Pure function: estimate [messages]' context usage; return the reminder text when the threshold is hit, else null.
 * Extracted for unit testing; no Android / Compose dependencies.
 */
internal fun buildContextBudgetReminder(
    messages: List<UIMessage>,
    contextLength: Int,
    reminderPercent: Int,
): String? {
    val plan = ContextBudgetPlanner.plan(
        messages = messages,
        contextLength = contextLength,
        thresholdPercent = reminderPercent,
    )
    if (!plan.shouldCompact) return null
    val percent = (plan.estimatedInputTokens.toLong() * 100L / contextLength).coerceIn(0L, 100L)
    return buildString {
        append("<context_reminder>")
        append("Context budget: ~")
        append(plan.estimatedInputTokens)
        append(" / ")
        append(contextLength)
        append(" tokens (")
        append(percent)
        append("%) used, at or above the configured reminder threshold (~")
        append(plan.triggerTokens)
        append(" tokens). ")
        append("If you no longer need the exact wording of earlier turns, consider calling ")
        append("compact_context to shrink the context; otherwise continue, but keep replies concise.")
        append("</context_reminder>")
    }
}

/**
 * Pure function: insert a synthetic reminder message before the last user message (same injection as [TimeReminderTransformer]).
 * With no user messages at all, append to the end.
 */
internal fun injectContextReminder(messages: List<UIMessage>, reminder: String): List<UIMessage> {
    val reminderMessage = UIMessage.user(reminder).copy(isSynthetic = true)
    val lastUserIndex = messages.indexOfLast { it.role == MessageRole.USER }
    if (lastUserIndex < 0) return messages + reminderMessage
    return messages.toMutableList().apply { add(lastUserIndex, reminderMessage) }
}
