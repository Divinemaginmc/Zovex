package com.divinemaginmc.zovex.data.model

import com.divinemaginmc.ai.ui.UIMessage
import com.divinemaginmc.ai.ui.UIMessagePart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import kotlin.uuid.Uuid

/**
 * Streaming hot-path regression: StreamChunkHandler copies only the last message; earlier UIMessage references stay unchanged.
 * updateCurrentMessages must reuse those unchanged nodes, otherwise every token rebuilds the whole history,
 * changing every visible item's parameters and recomposing the whole page (dropped frames on long replies / concurrent multi-chat streaming).
 */
class ConversationUpdateCurrentMessagesTest {

    private fun conversation(vararg messages: UIMessage): Conversation =
        Conversation(
            assistantId = Uuid.random(),
            messageNodes = messages.map { it.toMessageNode() },
        )

    @Test
    fun `identical messages return the same conversation instance`() {
        val user = UIMessage.user("hi")
        val assistant = UIMessage.assistant("hello")
        val conversation = conversation(user, assistant)

        val updated = conversation.updateCurrentMessages(listOf(user, assistant))

        // With no node changes it must return the same instance: StateFlow short-circuits on reference equality, avoiding recomposition.
        assertSame(conversation, updated)
    }

    @Test
    fun `unchanged history nodes keep their identity when only the tail streams`() {
        val user = UIMessage.user("hi")
        val assistant = UIMessage.assistant("hello")
        val conversation = conversation(user, assistant)

        val streamed = assistant.copy(parts = listOf(UIMessagePart.Text("hello world")))
        val updated = conversation.updateCurrentMessages(listOf(user, streamed))

        // Reusing history nodes by reference is the prerequisite for LazyColumn to skip recomposition of earlier items.
        assertSame(conversation.messageNodes[0], updated.messageNodes[0])
        assertSame(streamed, updated.messageNodes[1].currentMessage)
    }

    @Test
    fun `a new message keeps every existing node by reference`() {
        val user = UIMessage.user("hi")
        val assistant = UIMessage.assistant("hello")
        val conversation = conversation(user, assistant)

        val next = UIMessage.assistant("again")
        val updated = conversation.updateCurrentMessages(listOf(user, assistant, next))

        assertEquals(3, updated.messageNodes.size)
        assertSame(conversation.messageNodes[0], updated.messageNodes[0])
        assertSame(conversation.messageNodes[1], updated.messageNodes[1])
        assertSame(next, updated.messageNodes[2].currentMessage)
    }
}