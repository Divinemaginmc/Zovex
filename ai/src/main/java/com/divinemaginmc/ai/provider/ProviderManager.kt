package com.divinemaginmc.ai.provider

import android.content.Context
import com.divinemaginmc.ai.provider.providers.AICoreProvider
import com.divinemaginmc.ai.provider.providers.claude.ClaudeProvider
import com.divinemaginmc.ai.provider.providers.google.GoogleProvider
import com.divinemaginmc.ai.provider.providers.openai.OpenAIProvider
import okhttp3.OkHttpClient

/**
 * Provider manager: registers and looks up provider instances
 */
class ProviderManager(client: OkHttpClient, context: Context) {
    // Registered provider instances
    private val providers = mutableMapOf<String, Provider<*>>()

    init {
        // Register the default providers
        registerProvider("openai", OpenAIProvider(client, context))
        registerProvider("google", GoogleProvider(client, context))
        registerProvider("claude", ClaudeProvider(client, context))
        registerProvider("aicore", AICoreProvider(context))
    }

    /**
     * Register a provider instance
     *
     * @param name Provider name
     * @param provider Provider instance
     */
    fun registerProvider(name: String, provider: Provider<*>) {
        providers[name] = provider
    }

    /**
     * Look up a provider instance
     *
     * @param name Provider name
     * @return The provider instance, or null if not registered
     */
    /**
     * Optional decorator applied to every provider this manager hands out.
     *
     * The app installs one to attach its usage ledger (P2-11c2). It hangs off the raw
     * accessor rather than [getProviderByType] so that both entry points are covered exactly
     * once, and it defaults to null, which returns the registered instances untouched: code
     * that installs nothing keeps the pre-existing behaviour byte for byte.
     */
    var providerDecorator: ((Provider<*>) -> Provider<*>)? = null

    fun getProvider(name: String): Provider<*> {
        val provider = providers[name] ?: throw IllegalArgumentException("Provider not found: $name")
        return providerDecorator?.invoke(provider) ?: provider
    }

    /**
     * Resolve the provider instance matching the given [ProviderSetting]
     *
     * @param setting Provider settings
     * @return The provider instance, or null if not registered
     */
    fun <T : ProviderSetting> getProviderByType(setting: T): Provider<T> {
        @Suppress("UNCHECKED_CAST")
        return when (setting) {
            is ProviderSetting.OpenAI -> getProvider("openai")
            is ProviderSetting.Google -> getProvider("google")
            is ProviderSetting.Claude -> getProvider("claude")
            is ProviderSetting.AICore -> getProvider("aicore")
            is ProviderSetting.LiteRtLocal -> getProvider("local_litert")
            is ProviderSetting.LlamaCppLocal -> getProvider("local_llamacpp")
            is ProviderSetting.Codex -> getProvider("codex")
            is ProviderSetting.Grok -> getProvider("grok")
            is ProviderSetting.GeminiOAuth -> getProvider("gemini_oauth")
        } as Provider<T>
    }
}
