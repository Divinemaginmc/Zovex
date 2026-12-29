package com.divinemaginmc.ai.provider.providers.openai

import kotlinx.coroutines.flow.Flow
import com.divinemaginmc.ai.provider.ProviderSetting
import com.divinemaginmc.ai.provider.TextGenerationResult
import com.divinemaginmc.ai.provider.TextGenerationParams
import com.divinemaginmc.ai.ui.StreamChunk
import com.divinemaginmc.ai.ui.UIMessage

interface OpenAIImpl {
    suspend fun generateText(
        providerSetting: ProviderSetting.OpenAI,
        messages: List<UIMessage>,
        params: TextGenerationParams,
    ): TextGenerationResult

    suspend fun streamText(
        providerSetting: ProviderSetting.OpenAI,
        messages: List<UIMessage>,
        params: TextGenerationParams,
    ): Flow<StreamChunk>
}
