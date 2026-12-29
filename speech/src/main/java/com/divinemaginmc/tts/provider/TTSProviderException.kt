package com.divinemaginmc.tts.provider

/**
 * An HTTP error from a TTS provider. Keeps the status code so callers can decide whether retrying is worthwhile.
 */
class TTSProviderException(
    message: String,
    val statusCode: Int,
    cause: Throwable? = null
) : Exception(message, cause) {
    val isRetryable: Boolean
        get() = statusCode == 408 || statusCode == 429 || statusCode in 500..599
}
