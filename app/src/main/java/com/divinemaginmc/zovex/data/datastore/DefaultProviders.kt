package com.divinemaginmc.zovex.data.datastore

import androidx.compose.material3.Text
import com.divinemaginmc.ai.provider.Modality
import com.divinemaginmc.ai.provider.Model
import com.divinemaginmc.ai.provider.ModelAbility
import com.divinemaginmc.ai.provider.ProviderSetting
import kotlin.uuid.Uuid

/**
 * The three providers this build talks to, and nothing else.
 *
 * This is a personal build: the provider list is closed. [DEFAULT_PROVIDERS] is re-applied on
 * every settings load through [pinnedProviders], so a BYOK row, a hand-edited endpoint or an
 * extra model stored by an older install is replaced by the list below.
 *
 * The one thing that *does* survive a reload is credentials — an API key (NVIDIA, Cloudflare) and,
 * for Cloudflare, the account-scoped base URL, because that URL carries the user's account id.
 * See [API_KEY_PROVIDER_IDS] and [CREDENTIAL_BASE_URL_PROVIDER_IDS].
 *
 * Hugging Face Spaces sleep when idle, so the first message after a pause can take ~30s+ to wake.
 */
private const val VEXIA_BASE_URL = "https://jevibe-vexia-api.hf.space/v1"
private const val NVIDIA_BASE_URL = "https://integrate.api.nvidia.com/v1"

/**
 * Cloudflare Workers AI is account-scoped: there is no shared host. `CF_ACCOUNT_ID` is a literal
 * placeholder the user replaces once in the provider screen; the value is preserved across
 * settings reloads because the id lives in [CREDENTIAL_BASE_URL_PROVIDER_IDS].
 */
const val CLOUDFLARE_BASE_URL_TEMPLATE =
    "https://api.cloudflare.com/client/v4/accounts/CF_ACCOUNT_ID/ai/v1"

/** Placeholder credential for the keyless Space: the header just has to be non-empty. */
private const val OPEN_SPACE_KEY = "hf-public"

val DEFAULT_AUTO_MODEL_ID = Uuid.parse("b7055fb4-39f9-4042-a88a-0d80ed76cf08")
val DEFAULT_CODEX_PROVIDER_ID = Uuid.parse("7ce7e322-b995-4b0c-9d48-42e08dcfcdda")
val DEFAULT_GROK_PROVIDER_ID = Uuid.parse("8f3e1d20-4b6a-4c9e-a1f2-9d5c7e0b3a44")
val DEFAULT_GEMINI_OAUTH_PROVIDER_ID = Uuid.parse("2b6c1f84-73ad-4e35-b0c7-1a9e4d5f8c21")

val VEXIA_PROVIDER_ID = Uuid.parse("a8d2d463-e8c0-41f2-b89e-f5eb8e716cce")
val NVIDIA_PROVIDER_ID = Uuid.parse("4b7c2e90-8f13-4a6d-9c58-2e71b0a3f5d4")
val CLOUDFLARE_PROVIDER_ID = Uuid.parse("d1f5a83c-6b04-4e79-8a2d-93c7f10b6e58")

/** Providers that need the user's own key. Everything else ships ready to use. */
val API_KEY_PROVIDER_IDS: Set<Uuid> = setOf(NVIDIA_PROVIDER_ID, CLOUDFLARE_PROVIDER_ID)

/** Providers whose endpoint embeds the user's account, so the URL itself stays editable. */
val CREDENTIAL_BASE_URL_PROVIDER_IDS: Set<Uuid> = setOf(CLOUDFLARE_PROVIDER_ID)

private val VEXIA_MODELS = listOf(
    // Vision-language, and the default: it can read screenshots, which the device tools rely on.
    Model(
        id = DEFAULT_AUTO_MODEL_ID,
        modelId = "qwen3-vl-30b-a3b",
        displayName = "Qwen3 VL 30B A3B",
        inputModalities = listOf(Modality.TEXT, Modality.IMAGE),
        outputModalities = listOf(Modality.TEXT),
        abilities = listOf(ModelAbility.TOOL, ModelAbility.REASONING),
    ),
    Model(
        id = Uuid.parse("3f1c9a52-6d4e-4b8a-9c37-2e5d8b1a4f60"),
        modelId = "gemma-4-26b-a4b",
        displayName = "Gemma 4 26B A4B",
        inputModalities = listOf(Modality.TEXT),
        outputModalities = listOf(Modality.TEXT),
        abilities = listOf(ModelAbility.TOOL),
    ),
    Model(
        id = Uuid.parse("9b47e0c1-2a85-4f39-b6d2-7c0e5a8f13d4"),
        modelId = "gpt-oss-20b",
        displayName = "GPT-OSS 20B",
        inputModalities = listOf(Modality.TEXT),
        outputModalities = listOf(Modality.TEXT),
        abilities = listOf(ModelAbility.TOOL, ModelAbility.REASONING),
    ),
    Model(
        id = Uuid.parse("c62a8d34-7f19-4e05-8b23-1d94f6c07e58"),
        modelId = "deepseek-r1-14b",
        displayName = "DeepSeek R1 14B",
        inputModalities = listOf(Modality.TEXT),
        outputModalities = listOf(Modality.TEXT),
        // R1 is a pure reasoner — it has no tool-calling template, so advertising TOOL here
        // would make the agent's tool calls fail at request validation.
        abilities = listOf(ModelAbility.REASONING),
    ),
)

/**
 * Curated from NVIDIA's own `GET /v1/models` (publicly listable). Only chat/VLM entries are here:
 * the catalog is dominated by embed / rerank / clip / safety-guard endpoints that a chat client
 * cannot use. Tool/reasoning flags follow the `supports_tools` / `supports_thinking` metadata the
 * endpoint advertises for the models that carry it.
 */
private val NVIDIA_MODELS = listOf(
    Model(
        id = Uuid.parse("5d0e8a71-3c42-4f96-b1a8-8e27d5c93b06"),
        modelId = "qwen/qwen4-35b-a3b",
        displayName = "Qwen4 35B A3B",
        inputModalities = listOf(Modality.TEXT, Modality.IMAGE),
        outputModalities = listOf(Modality.TEXT),
        abilities = listOf(ModelAbility.TOOL, ModelAbility.REASONING),
        contextLength = 1_048_576,
    ),
    Model(
        id = Uuid.parse("a71b64d8-0e59-4c23-97f5-46b1c8e0279a"),
        modelId = "moonshotai/kimi-k3.1-pro",
        displayName = "Kimi K3.1 Pro",
        inputModalities = listOf(Modality.TEXT, Modality.IMAGE),
        outputModalities = listOf(Modality.TEXT),
        abilities = listOf(ModelAbility.TOOL, ModelAbility.REASONING),
        contextLength = 1_048_576,
    ),
    Model(
        id = Uuid.parse("8c30f5b2-7d61-4a09-b3e8-5f2a90c14d7b"),
        modelId = "nvidia/nemotron-3-ultra-550b-a55b",
        displayName = "Nemotron 3 Ultra 550B",
        inputModalities = listOf(Modality.TEXT),
        outputModalities = listOf(Modality.TEXT),
        abilities = listOf(ModelAbility.TOOL, ModelAbility.REASONING),
    ),
    Model(
        id = Uuid.parse("2e94a0c3-51bf-4d78-8a6e-0c39f7b25e14"),
        modelId = "nvidia/nemotron-3.5-lightning-30b-a3b",
        displayName = "Nemotron 3.5 Lightning 30B",
        inputModalities = listOf(Modality.TEXT),
        outputModalities = listOf(Modality.TEXT),
        abilities = listOf(ModelAbility.TOOL),
    ),
    Model(
        id = Uuid.parse("6b1d7f45-9a28-4e30-b0c7-d85431ae6f92"),
        modelId = "nvidia/nemotron-3.5-super-vl-120b-a12b",
        displayName = "Nemotron 3.5 Super VL 120B",
        inputModalities = listOf(Modality.TEXT, Modality.IMAGE),
        outputModalities = listOf(Modality.TEXT),
        abilities = listOf(ModelAbility.TOOL),
    ),
    Model(
        id = Uuid.parse("f3a8c2d1-47e0-4b95-96c3-7d01e5a8b2f4"),
        modelId = "google/gemma-3-12b-it",
        displayName = "Gemma 3 12B IT",
        inputModalities = listOf(Modality.TEXT, Modality.IMAGE),
        outputModalities = listOf(Modality.TEXT),
        abilities = listOf(ModelAbility.TOOL),
    ),
)

/**
 * Workers AI model ids are `@cf/...` and the catalog depends on the account's plan, so this list
 * is a conservative default set — check it against your dashboard if one 404s.
 */
private val CLOUDFLARE_MODELS = listOf(
    Model(
        id = Uuid.parse("7f2c91ab-6d34-4e08-9a5b-c1e8f60d27a3"),
        modelId = "@cf/meta/llama-3.3-70b-instruct-fp8-fast",
        displayName = "Llama 3.3 70B FP8 Fast",
        inputModalities = listOf(Modality.TEXT),
        outputModalities = listOf(Modality.TEXT),
        abilities = listOf(ModelAbility.TOOL),
    ),
    Model(
        id = Uuid.parse("b58e0d72-4c19-4a63-87f1-23ae9d60c5b8"),
        modelId = "@cf/openai/gpt-oss-120b",
        displayName = "GPT-OSS 120B",
        inputModalities = listOf(Modality.TEXT),
        outputModalities = listOf(Modality.TEXT),
        abilities = listOf(ModelAbility.TOOL, ModelAbility.REASONING),
    ),
    Model(
        id = Uuid.parse("9a04f6e1-2b87-4d5c-a13e-6f90b7c48d25"),
        modelId = "@cf/qwen/qwen2.5-coder-32b-instruct",
        displayName = "Qwen2.5 Coder 32B",
        inputModalities = listOf(Modality.TEXT),
        outputModalities = listOf(Modality.TEXT),
        abilities = listOf(ModelAbility.TOOL),
    ),
    Model(
        id = Uuid.parse("c41d80f3-5e62-4b17-8d94-0a37e2f5b9c6"),
        modelId = "@cf/deepseek-ai/deepseek-r1-distill-qwen-32b",
        displayName = "DeepSeek R1 Distill Qwen 32B",
        inputModalities = listOf(Modality.TEXT),
        outputModalities = listOf(Modality.TEXT),
        abilities = listOf(ModelAbility.REASONING),
    ),
)

val DEFAULT_PROVIDERS = listOf(
    ProviderSetting.OpenAI(
        id = VEXIA_PROVIDER_ID,
        name = "Vexia API",
        baseUrl = VEXIA_BASE_URL,
        apiKey = OPEN_SPACE_KEY,
        enabled = true,
        builtIn = true,
        description = {
            Text("Your Hugging Face Space (Jevibe/vexia-api), OpenAI-compatible. No key needed.")
        },
        shortDescription = {
            Text("Personal Space — always on")
        },
        models = VEXIA_MODELS,
    ),
    ProviderSetting.OpenAI(
        id = NVIDIA_PROVIDER_ID,
        name = "NVIDIA NIM",
        baseUrl = NVIDIA_BASE_URL,
        apiKey = "",
        enabled = true,
        builtIn = true,
        description = {
            Text("NVIDIA NIM (integrate.api.nvidia.com). Needs your own nvapi- key.")
        },
        shortDescription = {
            Text("Paste your NVIDIA API key")
        },
        models = NVIDIA_MODELS,
    ),
    ProviderSetting.OpenAI(
        id = CLOUDFLARE_PROVIDER_ID,
        name = "Cloudflare Workers AI",
        baseUrl = CLOUDFLARE_BASE_URL_TEMPLATE,
        apiKey = "",
        enabled = true,
        builtIn = true,
        description = {
            Text("Cloudflare Workers AI. Needs your account id in the URL and an API token.")
        },
        shortDescription = {
            Text("Set account id + API token")
        },
        models = CLOUDFLARE_MODELS,
    ),
)

/**
 * Re-applies [DEFAULT_PROVIDERS] on top of whatever was stored, keeping only credentials.
 *
 * Called on every settings load, which is what makes the list closed: a provider the user added,
 * a model they appended, or a base URL they edited (on a provider that does not own its URL) is
 * dropped. Two things are carried over, because there is no other place to keep them:
 *
 *  - `apiKey` for [API_KEY_PROVIDER_IDS] — a key pasted once must not vanish on the next launch.
    A keyed provider with no key also stays disabled, so it cannot offer models that would 401.
 *  - `baseUrl` for [CREDENTIAL_BASE_URL_PROVIDER_IDS] — Cloudflare's endpoint embeds the account id.
 */
fun pinnedProviders(stored: List<ProviderSetting>): List<ProviderSetting> {
    val previous = stored.filterIsInstance<ProviderSetting.OpenAI>().associateBy { it.id }
    return DEFAULT_PROVIDERS.map { default ->
        if (default !is ProviderSetting.OpenAI) return@map default
        val old = previous[default.id]
        val keepsKey = default.id in API_KEY_PROVIDER_IDS
        val apiKey = if (keepsKey) old?.apiKey ?: default.apiKey else default.apiKey
        default.copy(
            apiKey = apiKey,
            // A keyed provider with no key is unusable, so it stays out of the model pickers
            // rather than failing every request with a 401.
            enabled = if (keepsKey) apiKey.isNotBlank() else default.enabled,
            baseUrl = if (default.id in CREDENTIAL_BASE_URL_PROVIDER_IDS) {
                (old?.baseUrl ?: default.baseUrl).ifBlank { default.baseUrl }
            } else {
                default.baseUrl
            },
        )
    }
}

