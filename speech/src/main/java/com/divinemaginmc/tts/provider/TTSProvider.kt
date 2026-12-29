package com.divinemaginmc.tts.provider

import android.content.Context
import kotlinx.coroutines.flow.Flow
import com.divinemaginmc.tts.model.AudioChunk
import com.divinemaginmc.tts.model.TTSRequest

interface TTSProvider<T : TTSProviderSetting> {
    fun generateSpeech(
        context: Context,
        providerSetting: T,
        request: TTSRequest
    ): Flow<AudioChunk>

    /**
     * Optional: a prompt teaching the AI how to add this provider's supported tone/emotion markers to spoken text.
     *
     * Empty by default = nothing injected. Providers with inline markers override this in the implementation (hardcoded).
     * Appended to the system prompt whenever the text_to_speech tool is enabled.
     *
     * Constraints when writing the content:
     * 1. Markers must stay inside the text_to_speech tool's text argument, never in the user-visible message body;
     * 2. Markers must survive the cleaning pipeline: avoid `*`/`_` symbols stripMarkdown removes,
     *    and no punctuation TextChunker splits on inside the markers. Prefer square/angle brackets.
     */
    val promptGuidance: String
        get() = ""
}
