package com.divinemaginmc.tts.provider.providers

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import com.divinemaginmc.common.http.SseEvent
import com.divinemaginmc.common.http.sseFlow
import com.divinemaginmc.tts.model.AudioChunk
import com.divinemaginmc.tts.model.AudioFormat
import com.divinemaginmc.tts.model.TTSRequest
import com.divinemaginmc.tts.provider.TTSProvider
import com.divinemaginmc.tts.provider.TTSProviderException
import com.divinemaginmc.tts.provider.TTSProviderSetting
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64
import java.util.concurrent.TimeUnit

// MiMo streaming audio uses 24kHz PCM16LE per the docs' example
private const val MIMO_SAMPLE_RATE = 24000
private val JSON_MEDIA_TYPE = "application/json".toMediaType()
// Only delta.audio.data matters; every other field is ignored
private val mimoJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class MiMoChunk(
    val choices: List<MiMoChoice> = emptyList()
)

@Serializable
private data class MiMoChoice(
    val delta: MiMoDelta? = null
)

@Serializable
private data class MiMoDelta(
    val audio: MiMoAudio? = null
)

@Serializable
private data class MiMoAudio(
    val data: String? = null
)

internal fun decodeMiMoAudioData(data: String): ByteArray? {
    val payload = data.trim()
    // [DONE] marks the end of the stream; no audio emitted
    if (payload == "[DONE]") return null
    // Any non-[DONE] data is a JSON fragment; parse failures propagate
    val chunk = mimoJson.decodeFromString<MiMoChunk>(payload)
    val encoded = chunk.choices.firstOrNull()?.delta?.audio?.data ?: return null
    // An empty string counts as no audio chunk
    if (encoded.isBlank()) return null
    return Base64.getDecoder().decode(encoded)
}

internal class MiMoSseProcessor(
    private val model: String,
    private val voice: String
) {
    private var hasAudio = false
    // The metadata is built once and reused across the whole stream
    private val metadata = mapOf(
        "provider" to "mimo",
        "model" to model,
        "voice" to voice
    )

    fun process(event: SseEvent): AudioChunk? {
        return when (event) {
            is SseEvent.Open -> null
            is SseEvent.Event -> {
                // Handle only delta events carrying audio.data; ignore the rest
                val pcmData = decodeMiMoAudioData(event.data) ?: return null
                hasAudio = true
                AudioChunk(
                    data = pcmData,
                    format = AudioFormat.PCM,
                    sampleRate = MIMO_SAMPLE_RATE,
                    metadata = metadata
                )
            }

            is SseEvent.Closed -> {
                // If the whole stream carried no audio chunks, fail outright
                if (!hasAudio) {
                    throw IllegalStateException("MiMo TTS returned no audio chunks")
                }
                // When the stream closes, append a final chunk so the player can wrap up
                AudioChunk(
                    data = byteArrayOf(),
                    format = AudioFormat.PCM,
                    sampleRate = MIMO_SAMPLE_RATE,
                    isLast = true,
                    metadata = metadata
                )
            }

            is SseEvent.Failure -> {
                val statusCode = event.response?.code
                if (statusCode != null) {
                    throw TTSProviderException(
                        message = "MiMo TTS streaming failed: HTTP $statusCode",
                        statusCode = statusCode,
                        cause = event.throwable
                    )
                }
                throw event.throwable ?: Exception("MiMo TTS streaming failed")
            }
        }
    }
}

class MiMoTTSProvider : TTSProvider<TTSProviderSetting.MiMo> {
    private val httpClient = OkHttpClient.Builder()
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    // MiMo supports style/audio tags embedded in the spoken text to steer tone and emotion
    // Official docs: https://xiaomimimo.com (audio tag control)
    override val promptGuidance: String = """
        The active text-to-speech engine (MiMo) supports emotion and style control via embedded tags.
        When you call the text_to_speech tool, you MAY enrich the "text" argument with these tags to make the speech more expressive.
        Put tags ONLY inside the tool's text argument — never in your visible reply to the user.

        Two kinds of tags:
        1. Overall style tag — place ONE at the very beginning of the text: (style) . Combine multiple styles with spaces inside the same brackets, e.g. (happy magnetic) . Brackets may be () , （） or [] .
           Common styles: happy/sad/angry/fearful/surprised/excited/aggrieved/calm/aloof/wistful/comforted/resigned/relieved/gentle/cool/cheerful/serious/lazy/playful/deep/magnetic/mellow/crystal-clear/ethereal/sweet/hoarse/mature-female/young-boy/middle-aged-male/Taiwanese-accent/Northeastern-accent/Sichuanese-accent/Henan-accent/Cantonese . Custom styles are also allowed.
           For singing, the text MUST start with (singing) followed by lyrics.
        2. Inline audio tags — insert [tag] anywhere to fine-tune delivery, e.g. [inhale] [deep breath] [sigh] [laugh] [chuckle] [loud laugh] [sneer] [sob] [choke up] [tremble] [breathy] [coy] [exhausted] [shocked] .

        IMPORTANT constraints (required by this app's text pipeline):
        - Do NOT put any punctuation INSIDE a tag's brackets. Separate multiple styles with spaces only, e.g. write (nervous deep breath) NOT (nervous, deep breath).
        - Keep inline audio tags standalone like [laugh]; do not immediately follow a [tag] with a (…) group.
        - Do not use markdown emphasis (*, _) — it will be stripped.
        - Use tags naturally and sparingly; don't over-annotate.

        Example text argument: (magnetic)The night is deep already[sigh]the city is still breathing. I am the one keeping you company tonight.
    """.trimIndent()

    override fun generateSpeech(
        context: Context,
        providerSetting: TTSProviderSetting.MiMo,
        request: TTSRequest
    ): Flow<AudioChunk> = flow {
        // OpenAI-compatible chat/completions SSE streaming; audio deltas arrive in delta.audio.data
        val requestBody = buildJsonObject {
            put("model", providerSetting.model)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "assistant")
                    put("content", request.text)
                })
            })
            put("audio", buildJsonObject {
                put("format", "pcm16")
                put("voice", providerSetting.voice)
            })
            put("stream", true)
        }

        // The baseUrl is user-editable on the settings page; append the path directly
        val httpRequest = Request.Builder()
            .url("${providerSetting.baseUrl}/chat/completions")
            // MiMo passes the token via the api-key header
            .addHeader("api-key", providerSetting.apiKey)
            .addHeader("Content-Type", "application/json")
            // JsonObject's toString emits the JSON string
            .post(requestBody.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val processor = MiMoSseProcessor(
            model = providerSetting.model,
            voice = providerSetting.voice
        )

        httpClient.sseFlow(httpRequest).collect { event ->
            processor.process(event)?.let { emit(it) }
        }
    }
}
