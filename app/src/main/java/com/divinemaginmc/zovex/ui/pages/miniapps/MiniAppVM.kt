package com.divinemaginmc.zovex.ui.pages.miniapps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.divinemaginmc.ai.ui.UIMessagePart
import com.divinemaginmc.zovex.data.datastore.Settings
import com.divinemaginmc.zovex.data.datastore.SettingsStore
import com.divinemaginmc.zovex.data.model.MiniApp
import com.divinemaginmc.zovex.data.model.MiniAppAction
import com.divinemaginmc.zovex.data.model.MiniAppRun
import com.divinemaginmc.zovex.data.model.miniAppActionLog
import com.divinemaginmc.zovex.data.repository.ConversationRepository
import com.divinemaginmc.zovex.service.ChatService
import kotlin.uuid.Uuid

/**
 * Runs Mini Apps through the normal chat pipeline: a run is a fresh conversation whose
 * first user message is the saved instruction. Generation, tools, approvals and cost
 * guards behave exactly as in an ordinary chat — the run record only links the mini app
 * to the transcript and carries the post-run 1..10 rating.
 */
class MiniAppVM(
    private val settingsStore: SettingsStore,
    private val chatService: ChatService,
    private val conversationRepo: ConversationRepository,
) : ViewModel() {
    val settings: StateFlow<Settings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, Settings.dummy())

    /** The run this page should watch live, if the user started one from the detail page. */
    private val _activeRun = MutableStateFlow<MiniAppRun?>(null)
    val activeRun: StateFlow<MiniAppRun?> = _activeRun.asStateFlow()

    fun saveMiniApp(app: MiniApp) {
        viewModelScope.launch {
            settingsStore.update { current ->
                val stamped = app.copy(updatedAtMs = System.currentTimeMillis())
                current.copy(
                    miniApps = if (current.miniApps.any { it.id == app.id }) {
                        current.miniApps.map { if (it.id == app.id) stamped else it }
                    } else {
                        current.miniApps + stamped
                    }
                )
            }
        }
    }

    fun deleteMiniApp(id: Uuid) {
        viewModelScope.launch {
            settingsStore.update { current ->
                current.copy(
                    miniApps = current.miniApps.filter { it.id != id },
                    miniAppRuns = current.miniAppRuns.filter { it.miniAppId != id },
                )
            }
            if (_activeRun.value?.miniAppId == id) _activeRun.value = null
        }
    }

    /**
     * Start a run: fresh conversation, seeded user message, run record. Generation
     * continues out-of-page via the chat foreground service, so leaving the page never
     * kills an in-flight mini app.
     */
    fun startRun(app: MiniApp) {
        val instruction = app.instruction.trim()
        if (instruction.isEmpty()) return
        viewModelScope.launch {
            val conversationId = Uuid.random()
            chatService.initializeConversation(conversationId)
            val run = MiniAppRun(
                miniAppId = app.id,
                conversationId = conversationId,
            )
            settingsStore.update { current ->
                // Newest 200 runs overall is far past anything a single user accumulates;
                // the trim lives here so Settings blobs stay bounded without a migration.
                current.copy(
                    miniAppRuns = (current.miniAppRuns + run)
                        .sortedByDescending { it.startedAtMs }
                        .take(200),
                )
            }
            _activeRun.value = run
            chatService.sendMessage(conversationId, listOf(UIMessagePart.Text(instruction)))
        }
    }

    fun rateRun(runId: Uuid, rating: Int) {
        val clamped = rating.coerceIn(1, 10)
        viewModelScope.launch {
            settingsStore.update { current ->
                current.copy(
                    miniAppRuns = current.miniAppRuns.map { run ->
                        if (run.id == runId) run.copy(rating = clamped) else run
                    }
                )
            }
        }
    }

    fun markRunFinished(runId: Uuid) {
        viewModelScope.launch {
            settingsStore.update { current ->
                current.copy(
                    miniAppRuns = current.miniAppRuns.map { run ->
                        if (run.id == runId && run.finishedAtMs == null) {
                            run.copy(finishedAtMs = System.currentTimeMillis())
                        } else {
                            run
                        }
                    }
                )
            }
        }
    }

    suspend fun loadActionLog(conversationId: Uuid): List<MiniAppAction> {
        val conversation = conversationRepo.getConversationById(conversationId) ?: return emptyList()
        return miniAppActionLog(conversation.currentMessages)
    }
}
