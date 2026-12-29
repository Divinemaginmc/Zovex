package com.divinemaginmc.asr

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.uuid.Uuid

@Serializable
sealed class ASRProviderSetting {
    abstract val id: Uuid
    abstract val name: String

    // Describes our adapter, not every API offered by this vendor.
    val supportsServerVadVoiceMode: Boolean
        get() = this is OpenAIRealtime || this is DashScope || this is Volcengine

    abstract fun copyProvider(
        id: Uuid = this.id,
        name: String = this.name,
    ): ASRProviderSetting

    @Serializable
    @SerialName("openai_realtime")
    data class OpenAIRealtime(
        override val id: Uuid = Uuid.random(),
        override val name: String = "OpenAI Realtime ASR",
        val apiKey: String = "",
        val websocketUrl: String = "wss://api.openai.com/v1/realtime?intent=transcription",
        val model: String = "gpt-4o-transcribe",
        val language: String = "",
        val prompt: String = "",
        val sampleRate: Int = 24000,
        val vadThreshold: Float = 0.5f,
        val prefixPaddingMs: Int = 300,
        val silenceDurationMs: Int = 500,
    ) : ASRProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): ASRProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    @Serializable
    @SerialName("dashscope")
    data class DashScope(
        override val id: Uuid = Uuid.random(),
        override val name: String = "DashScope ASR",
        val apiKey: String = "",
        val websocketUrl: String = "wss://dashscope.aliyuncs.com/api-ws/v1/realtime",
        val model: String = "qwen3-asr-flash-realtime",
        val language: String = "",
        val sampleRate: Int = 16000,
        val vadThreshold: Float = 0.0f,
        val silenceDurationMs: Int = 400,
    ) : ASRProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): ASRProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    /**
     * Alibaba Cloud Bailian "real-time speech recognition" WebSocket protocol
     * (Qwen-Audio-3.x-ASR-Flash-Streaming).
     *
     * Unlike [DashScope], which is based on the OpenAI-Realtime-compatible protocol, this adapter
     * uses Bailian's custom protocol: JSON commands (run-task / continue-task / finish-task) +
     * raw PCM binary audio frames, with the endpoint fixed at `.../api-ws/v1/inference`.
     * Targets qwen-audio-3.1-asr-flash-streaming.
     *
     * Docs: https://help.aliyun.com/zh/model-studio/fun-asr-realtime-websocket-api
     */
    @Serializable
    @SerialName("dashscope_streaming")
    data class DashScopeStreaming(
        override val id: Uuid = Uuid.random(),
        override val name: String = "DashScope Streaming ASR",
        val apiKey: String = "",
        val websocketUrl: String = "wss://dashscope.aliyuncs.com/api-ws/v1/inference",
        val model: String = "qwen-audio-3.1-asr-flash-streaming",
        // zh / en / ... ; when blank, language_hints is not sent and the server auto-detects
        val language: String = "",
        val sampleRate: Int = 16000,
        // Only qwen-audio-3.1-asr-flash-streaming supports this: true keeps dialects, false transcribes to Mandarin
        val keepDialect: Boolean = false,
    ) : ASRProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): ASRProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    @Serializable
    @SerialName("volcengine")
    data class Volcengine(
        override val id: Uuid = Uuid.random(),
        override val name: String = "Volcengine ASR",
        val apiKey: String = "",
        val websocketUrl: String = VOLCENGINE_ASR_WEBSOCKET_URL,
        val resourceId: String = "volc.seedasr.sauc.duration",
        val language: String = "",
        val silenceDurationMs: Int = 800,
    ) : ASRProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): ASRProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    /**
     * Xiaomi MiMo ASR (mimo-v2.5-asr).
     *
     * Unlike OpenAIRealtime / DashScope / Volcengine, MiMo ASR is a one-shot HTTP recognition
     * endpoint built on the OpenAI-compatible chat/completions API, not a WebSocket streaming one.
     * While recording, the client splits the audio into [segmentDurationSec] segments, converts
     * each PCM segment to WAV, base64-embeds it in messages[].content[].input_audio.data, POSTs
     * to {baseUrl}/chat/completions, and reads the result from choices[0].message.content.
     *
     * Official docs: https://platform.xiaomimimo.com/docs/zh-CN/api/audio/Speech-Recognition
     */
    @Serializable
    @SerialName("mimo")
    data class MiMo(
        override val id: Uuid = Uuid.random(),
        override val name: String = "MiMo ASR",
        val apiKey: String = "",
        val baseUrl: String = "https://api.xiaomimimo.com/v1",
        val model: String = "mimo-v2.5-asr",
        // auto | zh | en; when blank, asr_options is not sent and the server defaults to auto
        val language: String = "auto",
        val sampleRate: Int = 16000,
        // How often (seconds) to auto-flush the current buffer (upload for recognition). 0 disables
        // auto-segmentation, uploading everything only when the user explicitly stop()s
        // (note MiMo's raw payload cap is ~7.5MB per request,
        // about 234 seconds at 16kHz/16bit/mono).
        val segmentDurationSec: Int = 30,
    ) : ASRProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): ASRProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    /**
     * StepFun Step ASR (stepaudio-2.5-asr).
     *
     * Like MiMo it is a one-shot HTTP submission with segmented upload, with these differences:
     * 1) Auth uses the standard `Authorization: Bearer` header instead of `api-key`
     * 2) The server streams the response as SSE (text/event-stream); event types include
     *    transcript.text.delta / transcript.text.done / error
     * 3) It accepts PCM base64 directly, no WAV header wrapping needed
     *
     * The client splits by [segmentDurationSec], base64-encodes each PCM segment and POSTs to
     * {baseUrl}/v1/audio/asr/sse, appends streamed deltas to the partial transcript, and on done
     * appends the completed segment text to completedTranscripts.
     *
     * Official docs: https://platform.stepfun.com/docs/zh/api-reference/audio/asr-sse
     */
    @Serializable
    @SerialName("step")
    data class Step(
        override val id: Uuid = Uuid.random(),
        override val name: String = "Step ASR",
        val apiKey: String = "",
        val baseUrl: String = "https://api.stepfun.com",
        val model: String = "stepaudio-2.5-asr",
        // auto | zh | en; when blank, the language field is not sent and the server defaults to auto
        val language: String = "auto",
        val sampleRate: Int = 16000,
        // How often (seconds) to auto-flush (upload for recognition). 0 = upload everything only on stop()
        val segmentDurationSec: Int = 30,
        // Inverse Text Normalization: converts spoken numerals into digits ("three hundred" -> "300")
        val enableItn: Boolean = true,
        // Whether to return word-level timestamps (zovex does not consume timestamps yet; default off to save tokens)
        val enableTimestamp: Boolean = false,
        // Hotword list; improves recognition accuracy for proper nouns / domain terms
        val hotwords: List<String> = emptyList(),
    ) : ASRProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): ASRProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    companion object {
        val Types by lazy {
            listOf(
                OpenAIRealtime::class,
                DashScope::class,
                DashScopeStreaming::class,
                Volcengine::class,
                MiMo::class,
                Step::class,
            )
        }
    }
}

const val VOLCENGINE_ASR_WEBSOCKET_URL = "wss://openspeech.bytedance.com/api/v3/sauc/bigmodel_async"
