package com.divinemaginmc.zovex.service

import java.util.concurrent.ConcurrentHashMap
import com.divinemaginmc.ai.ui.UIMessage
import kotlin.uuid.Uuid

/**
 * Staging queue for steers submitted mid-generation (per conversation).
 *
 * Difference from [com.divinemaginmc.zovex.data.ai.tools.ConversationInjections]: those notifications are
 * request-only (not rendered, not persisted), while a steer is a **real user message**: GenerationLoop
 * merges it into messages and emits before the next model request, so it enters the request context and is persisted
 * as an ordinary user bubble.
 *
 * Why a queue instead of writing the conversation directly: while generating, ChatService aligns the message list with
 * `updateCurrentMessages(chunk.messages)`, so external writes would be overwritten by the next
 * chunk. GenerationLoop merging the messages itself makes the ordering deterministic.
 *
 * Lifetime: in-process. Unconsumed entries become ordinary queued messages at turn end via ChatService,
 * so nothing is lost.
 */
object ConversationSteers {

    /** Max staged steers per conversation; the oldest drops when exceeded so abandoned conversations cannot accumulate forever. */
    private const val MAX_PENDING = 8

    private val byConv = ConcurrentHashMap<Uuid, ArrayDeque<UIMessage>>()

    /** Stage a user message pending merge into the current turn. */
    fun push(conversationId: Uuid, message: UIMessage) {
        val deque = byConv.computeIfAbsent(conversationId) { ArrayDeque() }
        synchronized(deque) {
            deque.addLast(message)
            while (deque.size > MAX_PENDING) deque.removeFirst()
        }
    }

    /** How many steers are pending consumption (0 = none). */
    fun pendingCount(conversationId: Uuid): Int {
        val deque = byConv[conversationId] ?: return 0
        return synchronized(deque) { deque.size }
    }

    /** Atomically take all pending steers (in enqueue order) and clear the conversation's queue. */
    fun drain(conversationId: Uuid): List<UIMessage> {
        val deque = byConv[conversationId] ?: return emptyList()
        synchronized(deque) {
            if (deque.isEmpty()) return emptyList()
            val out = deque.toList()
            deque.clear()
            // Do not remove the key: in a race with a concurrent push's computeIfAbsent, deleting it would send the new message
            // into a deque that was already removed and lose it forever. Empty deques are reclaimed by clear().
            return out
        }
    }

    /** Drop all unconsumed steers for the conversation (called when the user stops generation). */
    fun clear(conversationId: Uuid) {
        byConv.remove(conversationId)
    }
}
