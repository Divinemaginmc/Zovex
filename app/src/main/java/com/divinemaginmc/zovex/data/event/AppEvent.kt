package com.divinemaginmc.zovex.data.event

import com.divinemaginmc.ai.ui.UIMessage
import kotlin.uuid.Uuid

sealed class AppEvent {
    data class Speak(val text: String) : AppEvent()

    /** Streaming update during chat generation, consumed by ChatNotificationManager for Live Update notifications. */
    data class ChatGenerationUpdate(
        val conversationId: Uuid,
        val lastMessage: UIMessage,
        val senderName: String,
    ) : AppEvent()

    /**
     * Chat generation ended (finished, failed or cancelled).
     * A null [contentPreview] only cancels the Live Update notification without posting a completion one.
     */
    data class ChatGenerationEnded(
        val conversationId: Uuid,
        val senderName: String,
        val contentPreview: String?,
    ) : AppEvent()
}
