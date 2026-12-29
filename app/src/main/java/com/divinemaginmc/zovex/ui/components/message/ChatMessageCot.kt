package com.divinemaginmc.zovex.ui.components.message

import androidx.compose.ui.util.fastForEachIndexed
import com.divinemaginmc.ai.ui.UIMessagePart

/**
 * Thinking-step kinds, for grouping Reasoning, client Tools, ServerTools and (optionally) narration Text.
 */
sealed interface ThinkingStep {
    data class ReasoningStep(
        val reasoning: UIMessagePart.Reasoning,
    ) : ThinkingStep

    data class ToolStep(
        val tool: UIMessagePart.Tool,
    ) : ThinkingStep

    data class ServerToolStep(
        val tool: UIMessagePart.ServerTool,
    ) : ThinkingStep

    /**
     * Process narration trapped between tool/thinking turns.
     *
     * Produced only when [groupMessageParts] enables [foldProcessNarration]: ordinary Text that is still followed by
     * Reasoning/Tool/ServerTool no longer becomes its own body bubble — it folds into the same thinking chain,
     * avoiding "show N more steps" cards interleaving with narration body text.
     *
     * [index] is the Text's index in the original parts, used as the Compose key.
     */
    data class NarrationStep(
        val text: UIMessagePart.Text,
        val index: Int,
    ) : ThinkingStep
}

/**
 * Message-part block kinds, preserving render order
 */
sealed interface MessagePartBlock {
    data class ThinkingBlock(val steps: List<ThinkingStep>) : MessagePartBlock
    data class ContentBlock(val part: UIMessagePart, val index: Int) : MessagePartBlock
}

/**
 * Groups parts into ThinkingBlock and ContentBlock.
 *
 * Consecutive Reasoning, client Tool and ServerTool parts group into one ThinkingBlock;
 * blank Text is skipped and never splits a step group.
 *
 * @param foldProcessNarration when true, a non-blank Text still followed by thinking/tool parts
 * folds into [ThinkingStep.NarrationStep] inside the current chain instead of flushing as body text.
 * Text after the last thinking/tool round (the real answer) stays ContentBlock. Text tagged `zovex.webview`
 * is always a body card, never folded into the chain.
 */
fun List<UIMessagePart>.groupMessageParts(
    foldProcessNarration: Boolean = false,
): List<MessagePartBlock> {
    val result = mutableListOf<MessagePartBlock>()
    var currentThinkingSteps = mutableListOf<ThinkingStep>()

    fun flushThinkingSteps() {
        if (currentThinkingSteps.isNotEmpty()) {
            result.add(MessagePartBlock.ThinkingBlock(currentThinkingSteps.toList()))
            currentThinkingSteps = mutableListOf()
        }
    }

    // With narration folding on, pre-find the index of the last thinking/tool part:
    // plain Text before it is narration; Text after it is the actual answer.
    val lastThinkingIndex = if (foldProcessNarration) {
        indices.lastOrNull { idx ->
            when (this[idx]) {
                is UIMessagePart.Reasoning,
                is UIMessagePart.Tool,
                is UIMessagePart.ServerTool -> true
                else -> false
            }
        } ?: -1
    } else {
        -1
    }

    this.fastForEachIndexed { index, part ->
        when (part) {
            is UIMessagePart.Reasoning -> {
                currentThinkingSteps.add(ThinkingStep.ReasoningStep(part))
            }

            is UIMessagePart.Tool -> {
                currentThinkingSteps.add(ThinkingStep.ToolStep(part))
            }

            is UIMessagePart.ServerTool -> {
                currentThinkingSteps.add(ThinkingStep.ServerToolStep(part))
            }

            else -> {
                // Blank Text renders nothing and never interrupts the current step group (see isVisuallyBlank)
                if (part is UIMessagePart.Text && part.isVisuallyBlank()) return@fastForEachIndexed

                val foldAsNarration = foldProcessNarration &&
                    part is UIMessagePart.Text &&
                    index < lastThinkingIndex &&
                    part.metadata?.containsKey("zovex.webview") != true &&
                    // Steer cards (the tagged Text the merged renderer produces) must stay standalone blocks,
                    // or they would fold into the second half's thinking chain and disappear.
                    part.metadata?.containsKey("zovex.interjection") != true

                if (foldAsNarration) {
                    currentThinkingSteps.add(
                        ThinkingStep.NarrationStep(text = part, index = index),
                    )
                } else {
                    flushThinkingSteps()
                    result.add(MessagePartBlock.ContentBlock(part, index))
                }
            }
        }
    }
    flushThinkingSteps()
    return result
}

/**
 * Whether workspace_shell's inline output should collapse.
 *
 * Stay expanded while this call is the message's last step, so the output's growth remains visible.
 * Collapse once a reasoning or body part follows it (the next thinking or answer has started).
 * A following tool alone keeps it open. Non-shell tools are always false.
 */
fun shellInlineOutputShouldCollapse(parts: List<UIMessagePart>, tool: UIMessagePart.Tool): Boolean {
    if (tool.toolName != "workspace_shell") return false
    val index = if (tool.toolCallId.isNotBlank()) {
        parts.indexOfFirst { it is UIMessagePart.Tool && it.toolCallId == tool.toolCallId }
    } else {
        parts.indexOfFirst { it === tool }
    }
    if (index < 0) return false
    return parts.drop(index + 1).any { part ->
        part is UIMessagePart.Reasoning || part is UIMessagePart.Text
    }
}
