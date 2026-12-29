package com.divinemaginmc.zovex.data.ai.transformers

import com.divinemaginmc.ai.core.MessageRole
import com.divinemaginmc.ai.ui.UIMessage
import com.divinemaginmc.ai.ui.UIMessagePart
import com.divinemaginmc.zovex.data.model.Assistant
import com.divinemaginmc.zovex.data.model.InjectionPosition
import com.divinemaginmc.zovex.data.model.PromptInjection
import com.divinemaginmc.zovex.data.model.Lorebook
import com.divinemaginmc.zovex.data.model.extractContextForMatching
import com.divinemaginmc.zovex.data.model.isTriggered
import kotlin.uuid.Uuid

/**
 * Prompt injection transformer
 *
 * Injects prompts based on the Assistant's associated ModeInjection and Lorebook
 */
object PromptInjectionTransformer : InputMessageTransformer {
    override suspend fun transform(
        ctx: TransformerContext,
        messages: List<UIMessage>,
    ): List<UIMessage> {
        return transformMessages(
            messages = messages,
            assistant = ctx.assistant,
            modeInjections = ctx.settings.modeInjections,
            lorebooks = ctx.settings.lorebooks,
            conversationModeInjectionIds = ctx.conversationModeInjectionIds,
            conversationLorebookIds = ctx.conversationLorebookIds,
        )
    }
}

/**
 * Core injection logic (testable pure functions)
 */
internal fun transformMessages(
    messages: List<UIMessage>,
    assistant: Assistant,
    modeInjections: List<PromptInjection.ModeInjection>,
    lorebooks: List<Lorebook>,
    conversationModeInjectionIds: Set<Uuid> = emptySet(),
    conversationLorebookIds: Set<Uuid> = emptySet(),
): List<UIMessage> {
    // Collect everything to inject
    val injections = collectInjections(
        messages = messages,
        assistant = assistant,
        modeInjections = modeInjections,
        lorebooks = lorebooks,
        conversationModeInjectionIds = conversationModeInjectionIds,
        conversationLorebookIds = conversationLorebookIds,
    )

    if (injections.isEmpty()) {
        return messages
    }

    // Group by position and priority
    val byPosition = injections
        .sortedByDescending { it.priority }
        .groupBy { it.position }

    // Apply the injections
    return applyInjections(messages, byPosition)
}

/**
 * Collect the content to inject
 */
internal fun collectInjections(
    messages: List<UIMessage>,
    assistant: Assistant,
    modeInjections: List<PromptInjection.ModeInjection>,
    lorebooks: List<Lorebook>,
    conversationModeInjectionIds: Set<Uuid> = emptySet(),
    conversationLorebookIds: Set<Uuid> = emptySet(),
): List<PromptInjection> {
    val injections = mutableListOf<PromptInjection>()
    val effectiveModeInjectionIds = if (assistant.allowConversationPromptInjection) {
        conversationModeInjectionIds
    } else {
        assistant.modeInjectionIds
    }
    val effectiveLorebookIds = if (assistant.allowConversationPromptInjection) {
        conversationLorebookIds
    } else {
        assistant.lorebookIds
    }

    // 1. Collect the associated ModeInjection
    modeInjections
        .filter { it.enabled && effectiveModeInjectionIds.contains(it.id) }
        .forEach { injections.add(it) }

    // 2. Collect triggered RegexInjection entries from the associated Lorebook
    val enabledLorebooks = lorebooks.filter {
        it.enabled && effectiveLorebookIds.contains(it.id)
    }
    if (enabledLorebooks.isNotEmpty()) {
        // Extract context for matching (non-SYSTEM messages only)
        val nonSystemMessages = messages.filter { it.role != MessageRole.SYSTEM }

        enabledLorebooks.forEach { lorebook ->
            lorebook.entries
                .filter { entry ->
                    val context = extractContextForMatching(nonSystemMessages, entry.scanDepth)
                    entry.isTriggered(context)
                }
                .forEach { injections.add(it) }
        }
    }

    return injections
}

/**
 * Apply injections to the message list
 */
internal fun applyInjections(
    messages: List<UIMessage>,
    byPosition: Map<InjectionPosition, List<PromptInjection>>
): List<UIMessage> {
    val result = messages.toMutableList()

    // Find the system message's index (usually the first)
    val systemIndex = result.indexOfFirst { it.role == MessageRole.SYSTEM }

    // Handle BEFORE_SYSTEM_PROMPT and AFTER_SYSTEM_PROMPT
    if (systemIndex >= 0) {
        val beforeContent = byPosition[InjectionPosition.BEFORE_SYSTEM_PROMPT]
            ?.joinToString("\n") { it.content } ?: ""
        val afterContent = byPosition[InjectionPosition.AFTER_SYSTEM_PROMPT]
            ?.joinToString("\n") { it.content } ?: ""

        if (beforeContent.isNotEmpty() || afterContent.isNotEmpty()) {
            val systemMessage = result[systemIndex]
            // Preserve the system message's multi-part structure. The assistant builds it as
            // [stable, volatile] Text parts so OpenRouter prompt caching can anchor a
            // cache_control breakpoint on the stable block; collapsing everything into one
            // part (the old behaviour) busted that cache whenever any injection fired.
            // Prepend BEFORE content to the first text part, append AFTER content to the last.
            val parts = systemMessage.parts.toMutableList()
            val firstText = parts.indexOfFirst { it is UIMessagePart.Text }
            val lastText = parts.indexOfLast { it is UIMessagePart.Text }

            if (firstText < 0) {
                val combined = buildString {
                    if (beforeContent.isNotEmpty()) append(beforeContent)
                    if (afterContent.isNotEmpty()) {
                        if (isNotEmpty()) appendLine()
                        append(afterContent)
                    }
                }
                parts.add(0, UIMessagePart.Text(combined))
            } else {
                if (beforeContent.isNotEmpty()) {
                    val part = parts[firstText] as UIMessagePart.Text
                    parts[firstText] = part.copy(text = beforeContent + "\n" + part.text)
                }
                if (afterContent.isNotEmpty()) {
                    val part = parts[lastText] as UIMessagePart.Text
                    parts[lastText] = part.copy(text = part.text + "\n" + afterContent)
                }
            }

            result[systemIndex] = systemMessage.copy(parts = parts, isSynthetic = true)
        }
    } else {
        // With no system message, create one
        val beforeContent = byPosition[InjectionPosition.BEFORE_SYSTEM_PROMPT]
            ?.joinToString("\n") { it.content } ?: ""
        val afterContent = byPosition[InjectionPosition.AFTER_SYSTEM_PROMPT]
            ?.joinToString("\n") { it.content } ?: ""

        val combinedContent = buildString {
            if (beforeContent.isNotEmpty()) {
                append(beforeContent)
            }
            if (afterContent.isNotEmpty()) {
                if (isNotEmpty()) appendLine()
                append(afterContent)
            }
        }

        if (combinedContent.isNotEmpty()) {
            result.add(0, UIMessage.system(combinedContent).copy(isSynthetic = true))
        }
    }

    // Handle TOP_OF_CHAT: insert before the first user message
    val topInjections = byPosition[InjectionPosition.TOP_OF_CHAT]
    if (!topInjections.isNullOrEmpty()) {
        // Recompute indexes (a system message may have been inserted)
        var insertIndex = result.indexOfFirst { it.role == MessageRole.USER }
            .takeIf { it >= 0 } ?: result.size
        insertIndex = findSafeInsertIndex(result, insertIndex)
        createMergedInjectionMessages(topInjections).forEach { message ->
            result.add(insertIndex, message)
            insertIndex++
        }
    }

    // Handle BOTTOM_OF_CHAT: insert before the last message
    val bottomInjections = byPosition[InjectionPosition.BOTTOM_OF_CHAT]
    if (!bottomInjections.isNullOrEmpty()) {
        var insertIndex = (result.size - 1).coerceAtLeast(0)
        insertIndex = findSafeInsertIndex(result, insertIndex)
        createMergedInjectionMessages(bottomInjections).forEach { message ->
            result.add(insertIndex, message)
            insertIndex++
        }
    }

    // Handle AT_DEPTH: insert at the given depth (counted back from the newest message)
    // Group by injectDepth, merge same-depth entries, process deepest first (avoids index-shift problems)
    val atDepthInjections = byPosition[InjectionPosition.AT_DEPTH]
    if (!atDepthInjections.isNullOrEmpty()) {
        val byDepth = atDepthInjections.groupBy { it.injectDepth }
        byDepth.keys.sortedDescending().forEach { depth ->
            val injections = byDepth[depth] ?: return@forEach
            // Insert position: result.size - depth, clamped to the valid range
            // depth=1 means before the last message, depth=2 before the second-to-last, ...
            var insertIndex = (result.size - depth.coerceAtLeast(1)).coerceIn(0, result.size)
            insertIndex = findSafeInsertIndex(result, insertIndex)
            createMergedInjectionMessages(injections).forEach { message ->
                result.add(insertIndex, message)
                insertIndex++
            }
        }
    }

    return result
}

/**
 * Merge same-role injections into a message list
 * Group by role, merge the content, return the merged list
 */
private fun createMergedInjectionMessages(injections: List<PromptInjection>): List<UIMessage> {
    return injections
        .groupBy { it.role }
        .map { (role, grouped) ->
            val mergedContent = grouped.joinToString("\n") { it.content }
            when (role) {
                MessageRole.ASSISTANT -> UIMessage.assistant(mergedContent)
                else -> UIMessage.user(mergedContent)
            }.copy(
                isSynthetic = true,
            )
        }
}

/**
 * Find a safe insertion position; never inject between USER and ASSISTANT(-with-Tools)
 *
 * Some providers (e.g. DeepSeek) require a tool-carrying ASSISTANT to immediately follow USER,
 * and an insertion between them errors out or breaks reasoning continuity.
 */
internal fun findSafeInsertIndex(messages: List<UIMessage>, targetIndex: Int): Int {
    var index = targetIndex.coerceIn(0, messages.size)

    // Walk backwards until a safe position is found
    while (index > 0) {
        val prevMessage = messages.getOrNull(index - 1)
        val currentMessage = messages.getOrNull(index)

        // Never insert between USER and ASSISTANT(-with-Tools)
        val isPrevUser = prevMessage?.role == MessageRole.USER
        val isCurrentAssistantWithTools = currentMessage?.role == MessageRole.ASSISTANT
            && currentMessage.getTools().isNotEmpty()

        if (isPrevUser && isCurrentAssistantWithTools) {
            index--
        } else {
            break
        }
    }

    return index
}
