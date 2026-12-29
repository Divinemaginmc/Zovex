package com.divinemaginmc.zovex.ui.pages.chat

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import com.divinemaginmc.ai.core.MessageRole
import com.divinemaginmc.ai.ui.UIMessage
import com.divinemaginmc.ai.ui.UIMessagePart
import com.divinemaginmc.zovex.data.ai.ContextCompactionPresentation
import com.divinemaginmc.zovex.data.model.MessageNode
import kotlin.uuid.Uuid

/**
 * A display-only grouping of assistant nodes separated by automatic context compression,
 * and of interjection sandwiches (assistant half + user interjection + assistant half).
 *
 * Generation still retains every node independently, which keeps tool replay and provider
 * history correct. The UI renders the cards and continuation text as one assistant message.
 */
internal data class AutoCompactionMessageGroup(
    val nodes: List<MessageNode>,
) {
    init {
        require(nodes.isNotEmpty())
    }

    val id: Uuid = nodes.first().id
    val terminalNode: MessageNode = nodes.last()

    val displayMessage: UIMessage = terminalNode.currentMessage.copy(
        parts = nodes.flatMap { node ->
            val message = node.currentMessage
            if (message.role == MessageRole.USER) {
                // Steer: becomes a Text part tagged `zovex.interjection`;
                // the render layer (ChatMessage) draws it as an inline card so the assistant segments
                // before and after visually stay one continuous message.
                listOf(interjectionPart(message))
            } else {
                message.parts
            }
        },
        annotations = nodes.flatMap { it.currentMessage.annotations },
        createdAt = nodes.first().currentMessage.createdAt,
    )
}

/** Flatten the steer into one text; non-text attachments degrade to placeholders so the card at least shows what the user said. */
private fun interjectionPart(message: UIMessage): UIMessagePart.Text {
    val text = message.parts.mapNotNull { part ->
        when (part) {
            is UIMessagePart.Text -> part.text
            is UIMessagePart.Image -> "[image]"
            is UIMessagePart.Video -> "[video]"
            is UIMessagePart.Audio -> "[audio]"
            is UIMessagePart.Document -> "[file] ${part.fileName}"
            else -> null
        }
    }.filter { it.isNotBlank() }.joinToString("\n").ifBlank { "…" }
    return UIMessagePart.Text(
        text = text,
        metadata = JsonObject(mapOf("zovex.interjection" to JsonPrimitive(true))),
    )
}

internal fun List<MessageNode>.groupAutomaticCompactionMessages(): List<AutoCompactionMessageGroup> {
    if (isEmpty()) return emptyList()

    val groups = mutableListOf<AutoCompactionMessageGroup>()
    var index = 0
    while (index < size) {
        val groupedNodes = mutableListOf(this[index])
        while (true) {
            val last = groupedNodes.last().currentMessage
            val next = getOrNull(index + 1)?.currentMessage
            val nextNext = getOrNull(index + 2)?.currentMessage
            when {
                // Auto-compaction continuation: assistant(compaction tool) + assistant
                last.role == MessageRole.ASSISTANT &&
                    ContextCompactionPresentation.hasDisplayTool(last) &&
                    next?.role == MessageRole.ASSISTANT -> {
                    index++
                    groupedNodes += this[index]
                }

                // Steer sandwich: assistant(not finalized) + user + assistant.
                // finishedAt == null on the first half marks a steer interrupt (GenerationLoop only sets it when
                // the whole turn truly ends); the three parts group into one continuous message.
                // Stopped/failed messages get finalized, so they never merge by mistake.
                last.role == MessageRole.ASSISTANT &&
                    last.finishedAt == null &&
                    next?.role == MessageRole.USER &&
                    nextNext?.role == MessageRole.ASSISTANT -> {
                    groupedNodes += this[index + 1]
                    groupedNodes += this[index + 2]
                    index += 2
                }

                else -> break
            }
        }
        groups += AutoCompactionMessageGroup(groupedNodes)
        index++
    }
    return groups
}
