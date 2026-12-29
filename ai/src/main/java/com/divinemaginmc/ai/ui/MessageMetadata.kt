package com.divinemaginmc.ai.ui

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import com.divinemaginmc.ai.util.json

/**
 * Type-safe schema for [UIMessagePart.metadata]
 *
 * metadata stays a [JsonObject] at the serialization layer; this only adds compile-time types for reading and writing:
 * - read: `part.metadataAs<ClaudeReasoningMetadata>()?.signature`
 * - write: `part.metadata = ClaudeReasoningMetadata(signature = ...).toMetadata()`
 *
 * Every field must be nullable and every key must match historical data (use [SerialName] where needed),
 * otherwise metadata persisted in old conversations fails to decode
 */
sealed interface PartMetadata

/**
 * Metadata of a Claude thinking block; the signature must be sent back on follow-up requests
 */
@Serializable
data class ClaudeReasoningMetadata(
    val signature: String? = null,
) : PartMetadata

/**
 * Metadata of an OpenAI Responses API reasoning item; id and encrypted_content must be sent back
 */
@Serializable
data class OpenAIReasoningMetadata(
    @SerialName("reasoning_id")
    val reasoningId: String? = null,
    @SerialName("encrypted_content")
    val encryptedContent: String? = null,
) : PartMetadata

/**
 * Wire protocol the raw server-tool block belongs to, independent of the provider brand.
 */
@Serializable
enum class ServerToolProtocol {
    @SerialName("openai_responses")
    OPENAI_RESPONSES,

    @SerialName("anthropic_messages")
    ANTHROPIC_MESSAGES,

    @SerialName("google_generate_content")
    GOOGLE_GENERATE_CONTENT,
}

/**
 * Raw protocol block of a provider server tool.
 *
 * Common fields live on [UIMessagePart.ServerTool] itself; this additionally keeps the provider's raw call/result so multi-turn
 * requests can send it back verbatim. OpenAI Responses API uses [call] only; Claude uses [call] and [result] separately.
 */
@Serializable
data class ServerToolMetadata(
    @SerialName("server_tool_protocol")
    val protocol: ServerToolProtocol? = null,
    @SerialName("server_tool_call")
    val call: JsonObject? = null,
    @SerialName("server_tool_call_index")
    val callIndex: Int? = null,
    @SerialName("server_tool_result")
    val result: JsonObject? = null,
    @SerialName("server_tool_result_index")
    val resultIndex: Int? = null,
) : PartMetadata

/**
 * OpenRouter Chat Completions structured reasoning_details, sent back verbatim when continuing with tool calls.
 */
@Serializable
data class OpenRouterReasoningMetadata(
    @SerialName("openrouter_reasoning_details")
    val reasoningDetails: JsonArray? = null,
) : PartMetadata

/**
 * thoughtSignature of a Google Gemini part, sent back on follow-up requests
 */
@Serializable
data class GoogleThoughtMetadata(
    val thoughtSignature: String? = null,
) : PartMetadata

/**
 * Metadata of file-edit tool output parts (e.g. workspace_edit_file),
 * carrying unified diff text for the UI diff view; never sent to the API
 */
@Serializable
data class DiffMetadata(
    val diff: String? = null,
) : PartMetadata

/**
 * Parse metadata into a typed [PartMetadata]; returns null on failure or when metadata is null
 *
 * With ignoreUnknownKeys configured, different providers' metadata do not interfere
 * (e.g. after switching providers, OpenAI-written reasoning metadata does not break Claude parsing)
 */
inline fun <reified T : PartMetadata> UIMessagePart.metadataAs(): T? = metadata?.let {
    runCatching { json.decodeFromJsonElement<T>(it) }.getOrNull()
}

/**
 * Encode a typed [PartMetadata] into a metadata [JsonObject]
 *
 * With explicitNulls = false configured, null-valued fields are not written
 */
inline fun <reified T : PartMetadata> T.toMetadata(): JsonObject =
    json.encodeToJsonElement(this).jsonObject
