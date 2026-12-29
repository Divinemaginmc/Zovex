package com.divinemaginmc.ai.provider.providers.openai

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import com.divinemaginmc.ai.core.ReasoningLevel
import com.divinemaginmc.ai.provider.Model
import com.divinemaginmc.ai.provider.ModelAbility
import com.divinemaginmc.ai.provider.ProviderSetting
import com.divinemaginmc.ai.provider.TextGenerationParams
import com.divinemaginmc.ai.ui.UIMessage
import com.divinemaginmc.ai.util.KeyRoulette
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for Moonshot (api.moonshot.cn) thinking.keep handling:
 * - K2.6 kept-thinking via thinking.keep = "all" (#1586)
 */
class ChatCompletionsMoonshotRequestTest {

    private lateinit var api: ChatCompletionsAPI

    @Before
    fun setUp() {
        api = ChatCompletionsAPI(OkHttpClient(), KeyRoulette.default())
    }

    // Helper to invoke private buildChatCompletionRequest via reflection
    private fun buildRequest(
        modelId: String,
        reasoningLevel: ReasoningLevel,
    ): JsonObject {
        val method = ChatCompletionsAPI::class.java.getDeclaredMethod(
            "buildChatCompletionRequest",
            List::class.java,
            TextGenerationParams::class.java,
            ProviderSetting.OpenAI::class.java,
            Boolean::class.javaPrimitiveType
        )
        method.isAccessible = true
        val model = Model(
            modelId = modelId,
            abilities = listOf(ModelAbility.REASONING)
        )
        val params = TextGenerationParams(
            model = model,
            reasoningLevel = reasoningLevel,
        )
        val providerSetting = ProviderSetting.OpenAI(baseUrl = "https://api.moonshot.cn/v1")
        return method.invoke(
            api,
            listOf(UIMessage.user("hi")),
            params,
            providerSetting,
            true
        ) as JsonObject
    }

    // #1586: K2.6 sends thinking.keep = "all" when thinking is on (keep-style thinking)
    @Test
    fun `k2_6 sends thinking keep all when reasoning enabled`() {
        val body = buildRequest("kimi-k2.6", ReasoningLevel.HIGH)
        val thinking = body["thinking"]?.jsonObject
        assertEquals("enabled", thinking?.get("type")?.jsonPrimitive?.content)
        assertEquals("all", thinking?.get("keep")?.jsonPrimitive?.content)
    }

    // #1586: K2.6 sends no keep when thinking is off (docs recommend pairing keep with enabled)
    @Test
    fun `k2_6 omits keep when reasoning disabled`() {
        val body = buildRequest("kimi-k2.6", ReasoningLevel.OFF)
        val thinking = body["thinking"]?.jsonObject
        assertEquals("disabled", thinking?.get("type")?.jsonPrimitive?.content)
        assertFalse(thinking?.containsKey("keep") == true)
    }

    // #1586: K2.5 has no keep parameter; it is never sent, even with thinking on
    @Test
    fun `k2_5 never sends keep`() {
        val body = buildRequest("kimi-k2.5", ReasoningLevel.HIGH)
        val thinking = body["thinking"]?.jsonObject
        assertEquals("enabled", thinking?.get("type")?.jsonPrimitive?.content)
        assertFalse(thinking?.containsKey("keep") == true)
    }
}
