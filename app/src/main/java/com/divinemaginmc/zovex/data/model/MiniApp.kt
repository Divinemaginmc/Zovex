package com.divinemaginmc.zovex.data.model

import com.divinemaginmc.ai.ui.UIMessage
import com.divinemaginmc.ai.ui.UIMessagePart
import com.divinemaginmc.ai.ui.ToolApprovalState
import kotlinx.serialization.Serializable
import kotlin.uuid.Uuid

/**
 * Mini Apps — saved configurations for agentic actions.
 *
 * A mini app is one reusable instruction ("Open the Play Store and search for
 * Minecraft"). Running it starts a real conversation through the normal chat
 * pipeline, so the agent's tools (screen automation included), approvals and cost
 * guards all apply unchanged. Every tool call the run performs is derived from that
 * conversation's transcript — [miniAppActionLog] — and shown as the run's log. When
 * the run finishes the user rates it 1..10; the average feeds back as the mini app's
 * quality score, and the instruction is editable so a low rating can be improved.
 *
 * Stored in Settings JSON (DataStore), not Room: the volume is tiny and the single
 * user only ever accumulates a few hundred run records, which the VM trims on write.
 */
@Serializable
data class MiniApp(
    val id: Uuid = Uuid.random(),
    val name: String = "",
    val instruction: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

/**
 * One execution of a [MiniApp]. [conversationId] is the transcript that carries the
 * actions; [rating] stays null until the user rates the run (1..10, 10 = perfect).
 */
@Serializable
data class MiniAppRun(
    val id: Uuid = Uuid.random(),
    val miniAppId: Uuid,
    val conversationId: Uuid,
    val startedAtMs: Long = System.currentTimeMillis(),
    val finishedAtMs: Long? = null,
    val rating: Int? = null,
)

/** One line of a run's action log. */
data class MiniAppAction(
    val toolName: String,
    /** Short argument summary, trimmed for display. */
    val summary: String,
    /** done / pending / denied / interrupted — UI maps to localized text. */
    val status: String,
)

private const val SUMMARY_MAX = 120

/**
 * Derive the ordered action log of a mini-app run from its conversation transcript.
 * Tool parts carry everything the modern pipeline records; deprecated ToolCall parts
 * are used only when no Tool part covers the same call (older transcripts).
 */
fun miniAppActionLog(messages: List<UIMessage>): List<MiniAppAction> {
    val loggedToolIds = mutableSetOf<String>()
    // Legacy ToolCall fragments (deprecated streaming path) may share a toolCallId with the
    // executed Tool part that supersedes them; remember where their placeholder landed so the
    // Tool can upgrade that entry in place instead of duplicating the action.
    val fragmentIndexes = mutableMapOf<String, Int>()
    val actions = mutableListOf<MiniAppAction>()

    fun summarize(raw: String): String {
        val firstLine = raw.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: ""
        return if (firstLine.length > SUMMARY_MAX) {
            firstLine.take(SUMMARY_MAX) + "…"
        } else {
            firstLine
        }
    }

    messages.forEach { message ->
        message.parts.forEach { part ->
            when (part) {
                is UIMessagePart.Tool -> {
                    val action = MiniAppAction(
                        toolName = part.toolName,
                        summary = summarize(part.input),
                        status = when {
                            part.approvalState is ToolApprovalState.Denied -> "denied"
                            part.output.isEmpty() && part.executionStartedAt != null -> "interrupted"
                            part.output.isEmpty() -> "pending"
                            else -> "done"
                        },
                    )
                    // Tool is the authoritative record: upgrade a streamed legacy ToolCall
                    // fragment in place (keeps its transcript position, replaces the pending
                    // status), or log it once — never twice.
                    val fragmentIndex = fragmentIndexes.remove(part.toolCallId)
                    if (fragmentIndex != null) {
                        actions[fragmentIndex] = action
                    } else if (loggedToolIds.add(part.toolCallId)) {
                        actions += action
                    }
                }

                is UIMessagePart.ToolCall -> {
                    if (part.toolCallId !in loggedToolIds && part.toolCallId !in fragmentIndexes) {
                        actions += MiniAppAction(
                            toolName = part.toolName,
                            summary = summarize(part.arguments),
                            status = if (part.approvalState is ToolApprovalState.Denied) {
                                "denied"
                            } else {
                                "pending"
                            },
                        )
                        fragmentIndexes[part.toolCallId] = actions.lastIndex
                    }
                }

                else -> Unit
            }
        }
    }
    return actions
}
