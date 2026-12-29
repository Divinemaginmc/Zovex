package com.divinemaginmc.zovex.ui.pages.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.divinemaginmc.zovex.data.datastore.Settings
import com.divinemaginmc.zovex.data.datastore.SettingsStore
import com.divinemaginmc.zovex.data.model.Assistant
import com.divinemaginmc.zovex.data.repository.MemoryRepository

/**
 * ViewModel behind the single-assistant page. The store pins the assistant list to
 * exactly one entry (see PreferencesStore), so there is no add / clone / delete /
 * reorder surface here any more — only reading settings and per-assistant memory.
 */
class AssistantVM(
    private val settingsStore: SettingsStore,
    private val memoryRepository: MemoryRepository,
) : ViewModel() {
    val settings: StateFlow<Settings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, Settings.dummy())

    fun updateSettings(settings: Settings) {
        viewModelScope.launch {
            settingsStore.update(settings)
        }
    }

    fun getMemories(assistant: Assistant) =
        if (assistant.useGlobalMemory) {
            memoryRepository.getGlobalMemoriesFlow()
        } else {
            memoryRepository.getMemoriesOfAssistantFlow(assistant.id.toString())
        }
}
