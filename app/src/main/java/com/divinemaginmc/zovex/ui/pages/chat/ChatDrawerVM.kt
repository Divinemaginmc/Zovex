package com.divinemaginmc.zovex.ui.pages.chat

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.insertSeparators
import androidx.paging.map
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.data.datastore.SettingsStore
import com.divinemaginmc.zovex.data.model.Conversation
import com.divinemaginmc.zovex.data.model.Folder
import com.divinemaginmc.zovex.data.repository.ConversationRepository
import com.divinemaginmc.zovex.data.repository.FolderRepository
import com.divinemaginmc.zovex.subagent.SubAgentArchiveRules
import com.divinemaginmc.zovex.service.ChatService
import com.divinemaginmc.zovex.utils.toLocalString
import java.time.LocalDate
import java.time.ZoneId
import kotlin.uuid.Uuid

/** P2-23 (D7) — why a folder delete did or did not happen, so the UI can explain itself. */
enum class FolderDeleteOutcome { Deleted, Generating, Protected }

class ChatDrawerVM(
    private val context: Application,
    private val settingsStore: SettingsStore,
    private val conversationRepo: ConversationRepository,
    private val folderRepo: FolderRepository,
    private val chatService: ChatService,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val assistantIdFlow = settingsStore.settingsFlow
        .map { it.assistantId }
        .distinctUntilChanged()

    // Currently selected folder filter; null = the "unassigned" view
    private val _selectedFolderId = MutableStateFlow<Uuid?>(null)
    val selectedFolderId: StateFlow<Uuid?> = _selectedFolderId.asStateFlow()

    // The rename dialog's target conversation, shared by both drawer entries (menu item + top-title tap),
     // so both open the same dialog through the same submit path
    private val _conversationToRename = MutableStateFlow<Conversation?>(null)
    val conversationToRename: StateFlow<Conversation?> = _conversationToRename.asStateFlow()

    // The current assistant's folders (Room Flow; auto-refreshes on any change)
    val folders: StateFlow<List<Folder>> = assistantIdFlow
        .flatMapLatest { folderRepo.getFoldersOfAssistant(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversations: Flow<PagingData<ConversationListItem>> =
        combine(assistantIdFlow, _selectedFolderId) { assistantId, folderId ->
            assistantId to folderId
        }
            .flatMapLatest { (assistantId, folderId) ->
                if (folderId == null) {
                    conversationRepo.getUnfiledConversationsOfAssistantPaging(assistantId)
                } else {
                    conversationRepo.getConversationsOfFolderPaging(folderId)
                }
            }
            .map { pagingData ->
                pagingData
                    .map { ConversationListItem.Item(it) }
                    .insertSeparators<ConversationListItem.Item, ConversationListItem> { before, after ->
                        when {
                            before == null && after is ConversationListItem.Item -> {
                                if (after.conversation.isPinned) {
                                    ConversationListItem.PinnedHeader
                                } else {
                                    val afterDate = after.conversation.updateAt
                                        .atZone(ZoneId.systemDefault())
                                        .toLocalDate()
                                    ConversationListItem.DateHeader(
                                        date = afterDate,
                                        label = getDateLabel(afterDate)
                                    )
                                }
                            }

                            before is ConversationListItem.Item && after is ConversationListItem.Item -> {
                                if (before.conversation.isPinned && !after.conversation.isPinned) {
                                    val afterDate = after.conversation.updateAt
                                        .atZone(ZoneId.systemDefault())
                                        .toLocalDate()
                                    ConversationListItem.DateHeader(
                                        date = afterDate,
                                        label = getDateLabel(afterDate)
                                    )
                                } else if (!after.conversation.isPinned) {
                                    val beforeDate = before.conversation.updateAt
                                        .atZone(ZoneId.systemDefault())
                                        .toLocalDate()
                                    val afterDate = after.conversation.updateAt
                                        .atZone(ZoneId.systemDefault())
                                        .toLocalDate()

                                    if (beforeDate != afterDate) {
                                        ConversationListItem.DateHeader(
                                            date = afterDate,
                                            label = getDateLabel(afterDate)
                                        )
                                    } else {
                                        null
                                    }
                                } else {
                                    null
                                }
                            }

                            else -> null
                        }
                    }
            }
            .cachedIn(viewModelScope)

    val scrollIndex: Int get() = savedStateHandle["scrollIndex"] ?: 0
    val scrollOffset: Int get() = savedStateHandle["scrollOffset"] ?: 0

    init {
        // On assistant switch, reset the folder filter back to the "chats" view,
         // so conversations from the previous assistant's folders stop showing (folders are per-assistant)
        viewModelScope.launch {
            assistantIdFlow.collect {
                _selectedFolderId.value = null
            }
        }
    }

    fun saveScrollPosition(index: Int, offset: Int) {
        savedStateHandle["scrollIndex"] = index
        savedStateHandle["scrollOffset"] = offset
    }

    fun selectFolder(folderId: Uuid?) {
        _selectedFolderId.value = folderId
    }

    /**
     * P2-23 (D7) — create a folder, optionally marking it as this assistant's sub-agent archive.
     * Marking writes the same single slot the assistant settings screen writes.
     */
    fun createFolder(name: String, archive: Boolean = false) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val assistantId = assistantIdFlow.first()
            val folder = folderRepo.createFolder(assistantId, trimmed)
            if (archive) setArchiveFolder(assistantId, folder.id)
        }
    }

    fun renameFolder(folderId: Uuid, name: String, archive: Boolean = false) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            folderRepo.renameFolder(folderId, trimmed)
            val assistantId = assistantIdFlow.first()
            val current = settingsStore.settingsFlow.value.subAgentArchiveFolders[assistantId.toString()]
            // Only touch the archive slot when this choice concerns it: turning it on sets the
            // slot; turning it off clears it ONLY if this folder owned it, so toggling an
            // unrelated folder's switch cannot silently unset the real one.
            when {
                archive -> setArchiveFolder(assistantId, folderId)
                current == folderId.toString() -> setArchiveFolder(assistantId, null)
            }
        }
    }

    /** Write (or clear, with a null [folderId]) the assistant's archive-folder slot. */
    private suspend fun setArchiveFolder(assistantId: Uuid, folderId: Uuid?) {
        settingsStore.update { s ->
            val key = assistantId.toString()
            val next = s.subAgentArchiveFolders.toMutableMap()
            if (folderId == null) next.remove(key) else next[key] = folderId.toString()
            s.copy(subAgentArchiveFolders = next)
        }
    }

    /** The assistant's archive folder, or null. Pre-fills the create/rename dialogs. */
    val archiveFolderId: StateFlow<Uuid?> =
        combine(settingsStore.settingsFlow, assistantIdFlow) { s, a ->
            SubAgentArchiveRules.targetFolderId(s.subAgentArchiveFolders, a.toString())
                ?.let { Uuid.parse(it) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * The archive folder once it holds a conversation — the one folder the UI must not let the
     * user delete. Null when nothing is marked, or the marked one is empty (an empty mistake is
     * still removable).
     */
    val protectedFolderId: StateFlow<Uuid?> = archiveFolderId
        .flatMapLatest { id ->
            if (id == null) flowOf(null)
            else conversationRepo.countInFolderFlow(id).map { count -> if (count > 0) id else null }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * Delete a folder.
     *
     * P2-23 (D7): if the folder is the current assistant's sub-agent archive target **and contains conversations**, refuse deletion
     * ([FolderDeleteOutcome.Protected]) — an empty archive folder is unprotected and deletable. A folder with a conversation
     * currently generating is also refused ([FolderDeleteOutcome.Generating]). Both return a reason for the UI to surface.
     */
    suspend fun deleteFolder(folderId: Uuid): FolderDeleteOutcome {
        if (chatService.hasGeneratingConversationInFolder(folderId)) {
            return FolderDeleteOutcome.Generating
        }
        val assistantId = assistantIdFlow.first()
        val isTarget =
            settingsStore.settingsFlow.value.subAgentArchiveFolders[assistantId.toString()] == folderId.toString()
        if (SubAgentArchiveRules.isProtected(isTarget, folderRepo.countConversations(folderId))) {
            return FolderDeleteOutcome.Protected
        }
        // When the archive target is deleted (empty folders may be), clear the setting too so the next dispatch cannot write a dangling folder_id
        if (isTarget) setArchiveFolder(assistantId, null)
        // Delete via ChatService: it also clears active sessions' in-memory folderId, so whole-object saves cannot resurrect the deleted folder
        chatService.deleteFolder(folderId)
        if (_selectedFolderId.value == folderId) {
            _selectedFolderId.value = null
        }
        return FolderDeleteOutcome.Deleted
    }

    fun moveConversationToFolder(conversationId: Uuid, folderId: Uuid?) {
        viewModelScope.launch {
            // Move via ChatService: active conversations sync memory first, so later whole-object saves cannot overwrite folder_id
            chatService.moveConversationToFolder(conversationId, folderId)
        }
    }

    fun moveConversationsToFolder(conversationIds: Collection<Uuid>, folderId: Uuid?) {
        if (conversationIds.isEmpty()) return
        viewModelScope.launch {
            chatService.moveConversationsToFolder(conversationIds, folderId)
        }
    }

    /** Batch delete. Returns a Job so the confirmation can exit multi-select and refresh when done. */
    fun deleteConversations(conversationIds: Collection<Uuid>): kotlinx.coroutines.Job {
        val ids = conversationIds.distinct()
        return viewModelScope.launch {
            if (ids.isEmpty()) return@launch
            chatService.deleteConversations(ids)
        }
    }

    /**
     * Whether drawer multi-select is active. ChatPage's back handler registers later than the drawer's content and must read this flag,
     * otherwise back would close the drawer instead of exiting multi-select.
     */
    private val _multiSelectActive = MutableStateFlow(false)
    val multiSelectActive: StateFlow<Boolean> = _multiSelectActive.asStateFlow()

    private val _exitMultiSelectTick = MutableStateFlow(0)
    val exitMultiSelectTick: StateFlow<Int> = _exitMultiSelectTick.asStateFlow()

    fun setMultiSelectActive(active: Boolean) {
        _multiSelectActive.value = active
    }

    /** Called by the outer back handler; the drawer collects [exitMultiSelectTick] and clears its local selection. */
    fun requestExitMultiSelect() {
        _exitMultiSelectTick.value = _exitMultiSelectTick.value + 1
    }

    /**
     * Create a folder, move the selection into it, and switch to it so the result is easy to verify.
     * Returns a [kotlinx.coroutines.Job] so the UI can refresh / exit multi-select on completion.
     */
    fun createFolderAndMoveConversations(
        name: String,
        conversationIds: Collection<Uuid>,
        archive: Boolean = false,
    ): kotlinx.coroutines.Job {
        val trimmed = name.trim()
        val ids = conversationIds.distinct()
        return viewModelScope.launch {
            if (trimmed.isEmpty() || ids.isEmpty()) return@launch
            val assistantId = assistantIdFlow.first()
            val folder = folderRepo.createFolder(assistantId, trimmed)
            if (archive) setArchiveFolder(assistantId, folder.id)
            chatService.moveConversationsToFolder(ids, folder.id)
            selectFolder(folder.id)
        }
    }

    fun requestRenameConversation(conversation: Conversation) {
        _conversationToRename.value = conversation
    }

    fun dismissRenameConversation() {
        _conversationToRename.value = null
    }

    fun renameConversation(conversationId: Uuid, title: String) {
        val trimmed = title.trim()
        _conversationToRename.value = null
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            // Rename via ChatService: active conversations sync memory first, so later whole-object saves cannot overwrite the title
            chatService.renameConversation(conversationId, trimmed)
        }
    }

    private fun getDateLabel(date: LocalDate): String {
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        return when (date) {
            today -> context.getString(R.string.chat_page_today)
            yesterday -> context.getString(R.string.chat_page_yesterday)
            else -> date.toLocalString(date.year != today.year)
        }
    }
}
