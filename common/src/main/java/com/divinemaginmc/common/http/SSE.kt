package com.divinemaginmc.common.http

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources

/**
 * The various events on an SSE connection
 */
sealed class SseEvent {
    /**
     * The connection opened successfully
     */
    data object Open : SseEvent()

    /**
     * A concrete event was received
     * @param id event id
     * @param type event type
     * @param data event data
     */
    data class Event(val id: String?, val type: String?, val data: String) : SseEvent()

    /**
     * The connection was closed
     */
    data object Closed : SseEvent()

    /**
     * An error occurred
     * @param throwable the throwable
     * @param response the response at error time (may be null)
     */
    data class Failure(val throwable: Throwable?, val response: Response?) : SseEvent()
}


/**
 * OkHttpClient extension creating an SSE (Server-Sent Events) connection
 * 
 * Wraps OkHttp's EventSource into a Kotlin Flow of reactive SSE events
 * 
 * @param request the HTTP request used to establish the SSE connection
 * @return Flow<SseEvent> the reactive stream of SSE events
 */
fun OkHttpClient.sseFlow(request: Request): Flow<SseEvent> {
    return callbackFlow {
        // 1. Create the EventSourceListener
        // Listen to the connection's events and translate them into Flow events
        val listener = object : EventSourceListener() {
            override fun onOpen(eventSource: EventSource, response: Response) {
                // Send events into the Flow from the callbacks (trySend)
                // Fired when the connection is established
                trySend(SseEvent.Open)
            }

            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                // Fired when a server data event arrives
                // Wrap the event data and send it into the Flow
                trySend(SseEvent.Event(id, type, data))
            }

            override fun onClosed(eventSource: EventSource) {
                // Fired when the connection closes normally
                trySend(SseEvent.Closed)
                channel.close() // close the Flow channel
            }

            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                // Fired when the connection errors
                trySend(SseEvent.Failure(t, response))
                channel.close(t) // close the Flow channel with the throwable
            }
        }

        // 2. Create the EventSource
        // Build an EventSource factory from the current OkHttpClient
        val factory = EventSources.createFactory(this@sseFlow)
        val eventSource = factory.newEventSource(request, listener)

        // 3. awaitClose runs cleanup when the Flow is cancelled
        // This block runs when the collecting coroutine is cancelled
        awaitClose {
            // Close the SSE connection and release resources
            eventSource.cancel()
        }
    }
}
