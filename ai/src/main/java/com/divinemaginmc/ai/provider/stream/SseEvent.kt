package com.divinemaginmc.ai.provider.stream

import kotlinx.serialization.Serializable

/**
 * Transport-agnostic Server-Sent Event.
 *
 * [event] maps to the SSE `event` field; the provider JSON's `type` stays inside [data].
 * Trace tests record this layer, so it can be reused across OkHttp, Ktor or other transports.
 */
@Serializable
data class SseEvent(
    val id: String? = null,
    val event: String? = null,
    val data: String,
    val retryMillis: Long? = null,
)
