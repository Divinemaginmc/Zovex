package com.divinemaginmc.zovex.data.ai.mcp

sealed class McpStatus {
    data object Idle : McpStatus()
    data object Connecting : McpStatus()
    data object Connected : McpStatus()
    data class Reconnecting(val attempt: Int, val maxAttempts: Int) : McpStatus()

    /**
     * Connection/sync failed.
     *
     * @param message short summary shown inline in the list
     * @param detail full error (cause chain and stack) for expand-and-copy; null when there is no throwable
     */
    data class Error(val message: String, val detail: String? = null) : McpStatus() {
        companion object {
            fun from(throwable: Throwable, fallbackMessage: String? = null): Error {
                val summary = throwable.message?.takeIf { it.isNotBlank() }
                    ?: fallbackMessage
                    ?: throwable.javaClass.simpleName
                return Error(message = summary, detail = throwable.stackTraceToString())
            }
        }
    }

    /** The server returned 401; the user must complete OAuth authorization. */
    data object NeedsAuthorization : McpStatus()

    /** An OAuth authorization flow is in progress (waiting for the browser callback / token exchange). */
    data object Authorizing : McpStatus()
}
