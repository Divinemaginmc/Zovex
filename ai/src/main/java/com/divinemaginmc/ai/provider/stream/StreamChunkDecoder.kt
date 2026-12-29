package com.divinemaginmc.ai.provider.stream

import com.divinemaginmc.ai.ui.StreamChunk

/**
 * A stateful, transport-agnostic decoder for one provider response stream.
 * Each response stream must create its own instance.
 */
interface StreamChunkDecoder {
    /** Convert a single raw SSE event into a generic stream event. Throws on parse failure. */
    fun accept(event: SseEvent): DecodeResult

    /** Finalize on normal SSE close. Implementations must keep this and the explicit-termination Finish idempotent. */
    fun onClosed(): List<StreamChunk>
}

data class DecodeResult(
    val chunks: List<StreamChunk> = emptyList(),
    /** The provider protocol has clearly ended; the transport may close the connection. */
    val completed: Boolean = false,
)
