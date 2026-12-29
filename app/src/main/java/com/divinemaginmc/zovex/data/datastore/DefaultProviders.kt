package com.divinemaginmc.zovex.data.datastore

import androidx.compose.material3.Text
import com.divinemaginmc.ai.provider.Modality
import com.divinemaginmc.ai.provider.Model
import com.divinemaginmc.ai.provider.ModelAbility
import com.divinemaginmc.ai.provider.ProviderSetting
import kotlin.uuid.Uuid

val DEFAULT_AUTO_MODEL_ID = Uuid.parse("b7055fb4-39f9-4042-a88a-0d80ed76cf08")
val DEFAULT_CODEX_PROVIDER_ID = Uuid.parse("7ce7e322-b995-4b0c-9d48-42e08dcfcdda")
val DEFAULT_GROK_PROVIDER_ID = Uuid.parse("8f3e1d20-4b6a-4c9e-a1f2-9d5c7e0b3a44")
val DEFAULT_GEMINI_OAUTH_PROVIDER_ID = Uuid.parse("2b6c1f84-73ad-4e35-b0c7-1a9e4d5f8c21")

val DEFAULT_PROVIDERS = listOf(
    ProviderSetting.OpenAI(
        id = Uuid.parse("a8d2d463-e8c0-41f2-b89e-f5eb8e716cce"),
        name = "Zovex HF (Vexia API)",
        baseUrl = "https://hf.space",
        apiKey = "hf-public",
        enabled = true,
        builtIn = true,
        description = {
            Text("Pre-configured Hugging Face Space endpoint (Jevibe/vexia-api) running Qwen2.5-3B-Instruct.")
        },
        shortDescription = {
            Text("Hugging Face Space — Ready to use")
        },
        models = listOf(
            Model(
                id = DEFAULT_AUTO_MODEL_ID,
                modelId = "Qwen/Qwen2.5-3B-Instruct",
                displayName = "Qwen 2.5 3B Instruct",
                inputModalities = listOf(Modality.TEXT),
                outputModalities = listOf(Modality.TEXT),
                abilities = listOf(ModelAbility.TOOL, ModelAbility.REASONING),
            )
        )
    )
)
