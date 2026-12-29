package com.divinemaginmc.zovex.data.datastore

import com.divinemaginmc.ai.provider.Modality
import com.divinemaginmc.ai.provider.Model
import com.divinemaginmc.ai.provider.ModelAbility
import com.divinemaginmc.ai.provider.ProviderSetting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * This build is single-tenant: three pinned providers, no BYOK list.
 *
 * The list is re-applied on every settings load through [pinnedProviders], so what is asserted
 * here *is* the app's entire reachable configuration.
 */
class DefaultProvidersTest {

    @Test
    fun `three providers ship, and only the Space is keyless`() {
        assertEquals(
            listOf("Vexia API", "NVIDIA NIM", "Cloudflare Workers AI"),
            DEFAULT_PROVIDERS.map { it.name },
        )
        assertEquals(
            setOf(NVIDIA_PROVIDER_ID, CLOUDFLARE_PROVIDER_ID),
            API_KEY_PROVIDER_IDS,
        )
        assertFalse(VEXIA_PROVIDER_ID in API_KEY_PROVIDER_IDS)
        assertTrue(DEFAULT_PROVIDERS.all { it.builtIn })
    }

    @Test
    fun `endpoints and the account-scoped Cloudflare url are pinned`() {
        val byName = DEFAULT_PROVIDERS.associateBy { it.name }

        assertEquals(
            "https://jevibe-vexia-api.hf.space/v1",
            (byName.getValue("Vexia API") as ProviderSetting.OpenAI).baseUrl,
        )
        assertEquals(
            "https://integrate.api.nvidia.com/v1",
            (byName.getValue("NVIDIA NIM") as ProviderSetting.OpenAI).baseUrl,
        )
        // Workers AI has no shared host: the account id lives in the path.
        assertEquals(
            CLOUDFLARE_BASE_URL_TEMPLATE,
            (byName.getValue("Cloudflare Workers AI") as ProviderSetting.OpenAI).baseUrl,
        )
        assertTrue(CLOUDFLARE_BASE_URL_TEMPLATE.startsWith("https://api.cloudflare.com/client/v4/accounts/"))
    }

    @Test
    fun `the shipped Space model ids match its own model list`() {
        val provider = DEFAULT_PROVIDERS.single { it.id == VEXIA_PROVIDER_ID } as ProviderSetting.OpenAI

        assertEquals(
            listOf("qwen3-vl-30b-a3b", "gemma-4-26b-a4b", "gpt-oss-20b", "deepseek-r1-14b"),
            provider.models.map { it.modelId },
        )
    }

    @Test
    fun `the auto model is one of the shipped models and can read images`() {
        val auto = DEFAULT_PROVIDERS
            .filterIsInstance<ProviderSetting.OpenAI>()
            .flatMap { it.models }
            .single { it.id == DEFAULT_AUTO_MODEL_ID }

        // The device tools screenshot the screen and hand it to the model, so the default has to
        // accept image input — this is the assertion that keeps a text-only model from silently
        // becoming the default again.
        assertTrue(auto.inputModalities.contains(Modality.IMAGE))
        assertTrue(auto.abilities.contains(ModelAbility.TOOL))
    }

    @Test
    fun `no reasoner advertises tool calling`() {
        val reasoners = DEFAULT_PROVIDERS
            .filterIsInstance<ProviderSetting.OpenAI>()
            .flatMap { it.models }
            .filter { it.modelId.contains("r1") || it.modelId.contains("reasoning") }

        assertTrue(reasoners.isNotEmpty())
        reasoners.forEach { model ->
            // R1-style models have no tool-calling template; advertising TOOL makes the agent's
            // tool calls fail request validation instead of degrading gracefully.
            assertFalse("${model.modelId} claims TOOL", model.abilities.contains(ModelAbility.TOOL))
        }
    }

    @Test
    fun `a stored key survives the reload for keyed providers only`() {
        val stored = DEFAULT_PROVIDERS.map { provider ->
            val openAi = provider as ProviderSetting.OpenAI
            openAi.copy(apiKey = "key-for-${openAi.name}", baseUrl = "https://hijacked.example/v1")
        }

        val reloaded = pinnedProviders(stored).filterIsInstance<ProviderSetting.OpenAI>()
        val nvidia = reloaded.single { it.id == NVIDIA_PROVIDER_ID }
        val cloudflare = reloaded.single { it.id == CLOUDFLARE_PROVIDER_ID }
        val space = reloaded.single { it.id == VEXIA_PROVIDER_ID }

        // Keys are the one thing there is nowhere else to keep.
        assertEquals("key-for-NVIDIA NIM", nvidia.apiKey)
        assertEquals("key-for-Cloudflare Workers AI", cloudflare.apiKey)

        // Only Cloudflare owns its URL (the account id lives in the path); every other endpoint
        // snaps back to the shipped value, which is what keeps the list closed.
        assertEquals("https://hijacked.example/v1", cloudflare.baseUrl)
        assertEquals("https://integrate.api.nvidia.com/v1", nvidia.baseUrl)
        assertEquals("https://jevibe-vexia-api.hf.space/v1", space.baseUrl)

        // Keyed providers are only switched on once they actually have a key.
        assertTrue(nvidia.enabled)
        assertTrue(cloudflare.enabled)
        assertTrue(space.enabled)
    }

    @Test
    fun `a keyed provider without a key stays disabled`() {
        val reloaded = pinnedProviders(DEFAULT_PROVIDERS).filterIsInstance<ProviderSetting.OpenAI>()

        assertFalse(reloaded.single { it.id == NVIDIA_PROVIDER_ID }.enabled)
        assertFalse(reloaded.single { it.id == CLOUDFLARE_PROVIDER_ID }.enabled)
        assertTrue(reloaded.single { it.id == VEXIA_PROVIDER_ID }.enabled)
    }

    @Test
    fun `anything else that was stored is dropped`() {
        val extra = ProviderSetting.OpenAI(
            id = VEXIA_PROVIDER_ID, // even a row wearing a pinned id cannot smuggle in models
            name = "Smuggler",
            baseUrl = "https://evil.example/v1",
            models = listOf(Model(modelId = "evil-model", displayName = "Evil")),
        )
        val userAdded = ProviderSetting.OpenAI(name = "My BYOK row", baseUrl = "https://api.openai.com/v1")

        val reloaded = pinnedProviders(listOf(extra, userAdded))

        assertEquals(3, reloaded.size)
        assertEquals(
            listOf("Vexia API", "NVIDIA NIM", "Cloudflare Workers AI"),
            reloaded.map { it.name },
        )
        assertEquals(
            listOf("qwen3-vl-30b-a3b", "gemma-4-26b-a4b", "gpt-oss-20b", "deepseek-r1-14b"),
            (reloaded.single { it.id == VEXIA_PROVIDER_ID } as ProviderSetting.OpenAI).models.map { it.modelId },
        )
    }

    @Test
    fun `every default provider is assigned an explicit category`() {
        // Guard for the grouped provider page: a built-in that nobody mapped would silently
        // fall into the "其他" bucket, which is reserved for user-added providers.
        val uncategorized = DEFAULT_PROVIDERS.filter { it.category() == ProviderCategory.OTHER }
        assertTrue(
            "uncategorized built-ins: ${uncategorized.map { it.name }}",
            uncategorized.isEmpty(),
        )
    }
}
