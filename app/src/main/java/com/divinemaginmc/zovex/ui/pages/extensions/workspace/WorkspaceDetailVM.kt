package com.divinemaginmc.zovex.ui.pages.extensions.workspace

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import com.divinemaginmc.zovex.data.db.entity.WorkspaceEntity
import com.divinemaginmc.zovex.data.repository.WorkspaceRepository
import com.divinemaginmc.workspace.RootfsInstallProgress
import com.divinemaginmc.workspace.RootfsInstallStage
import com.divinemaginmc.workspace.WorkspaceFileEntry
import com.divinemaginmc.workspace.WorkspaceCommandResult
import com.divinemaginmc.workspace.WorkspaceStorageArea

class WorkspaceDetailVM(
    private val id: String,
    private val repository: WorkspaceRepository,
    private val terminalSessionManager: WorkspaceTerminalSessionManager,
) : ViewModel() {
    private val _state = MutableStateFlow(WorkspaceDetailState())
    val state = _state.asStateFlow()

    private var pendingExport: Pair<WorkspaceStorageArea, List<WorkspaceFileEntry>>? = null

    fun prepareBatchExport(entries: List<WorkspaceFileEntry>): Boolean {
        val files = entries.filterNot { it.isDirectory }
        if (pendingExport != null || state.value.exporting || files.isEmpty()) return false
        pendingExport = state.value.area to files
        return true
    }

    fun dismissExportResult() {
        _state.update { it.copy(exportResult = null) }
    }

    fun exportFilesToDirectory(treeUri: Uri?, resolver: ContentResolver) {
        val (area, entries) = pendingExport.also { pendingExport = null } ?: return
        if (treeUri == null) return
        _state.update { it.copy(exporting = true, exportCompleted = 0, exportTotal = entries.size, exportResult = null) }
        viewModelScope.launch {
            var succeeded = 0
            val failures = mutableListOf<String>()
            try {
                withContext(Dispatchers.IO) {
                    val parent = DocumentsContract.buildDocumentUriUsingTree(
                        treeUri, DocumentsContract.getTreeDocumentId(treeUri)
                    )
                    entries.forEachIndexed { index, entry ->
                        ensureActive()
                        var destination: Uri? = null
                        try {
                            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                                entry.name.substringAfterLast('.', "").lowercase()
                            ) ?: "application/octet-stream"
                            val document = DocumentsContract.createDocument(resolver, parent, mime, entry.name)
                                ?: error("Cannot create the destination file")
                            destination = document
                            val output = resolver.openOutputStream(document) ?: error("Cannot open the destination file")
                            output.use { repository.exportFile(id, area, entry.path, it) }
                            succeeded++
                            destination = null
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            failures += "${entry.name}: ${error.message ?: "export failed"}"
                        } finally {
                            // Only clean up files this run created but never fully wrote.
                            destination?.let { runCatching { DocumentsContract.deleteDocument(resolver, it) } }
                        }
                        _state.update { it.copy(exportCompleted = index + 1) }
                    }
                }
                _state.update {
                    it.copy(exportResult = buildString {
                        append("Exported $succeeded/${entries.size} files")
                        if (failures.isNotEmpty()) append("\n\n" + failures.joinToString("\n"))
                    })
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update { it.copy(exportResult = "Export failed: ${error.message}") }
            } finally {
                _state.update { it.copy(exporting = false) }
            }
        }
    }

    private val _terminalState = MutableStateFlow(WorkspaceTerminalState())
    val terminalState = _terminalState.asStateFlow()

    private val _installProgress = MutableStateFlow<RootfsInstallProgress?>(null)
    val installProgress = _installProgress.asStateFlow()

    private val _installError = MutableStateFlow<String?>(null)
    val installError = _installError.asStateFlow()

    private val _folderExportResult = MutableStateFlow<WorkspaceFolderExportResult?>(null)
    val folderExportResult = _folderExportResult.asStateFlow()

    private val _folderExportProgress = MutableStateFlow<WorkspaceFolderExportProgress?>(null)
    val folderExportProgress = _folderExportProgress.asStateFlow()

    private val _settingsError = MutableStateFlow<String?>(null)
    val settingsError = _settingsError.asStateFlow()

    fun dismissSettingsError() {
        _settingsError.value = null
    }

    init {
        loadWorkspace()
        refresh()
    }

    fun selectArea(area: WorkspaceStorageArea) {
        _state.update {
            it.copy(
                area = area,
                path = "",
                entries = emptyList(),
                error = null,
            )
        }
        refresh()
    }

    fun open(entry: WorkspaceFileEntry) {
        if (!entry.isDirectory) return
        _state.update { it.copy(path = entry.path, entries = emptyList(), error = null) }
        refresh()
    }

    fun goUp() {
        val path = state.value.path
        if (path.isBlank()) return
        _state.update {
            it.copy(
                path = path.substringBeforeLast('/', missingDelimiterValue = ""),
                entries = emptyList(),
                error = null,
            )
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            // When reloading the current directory, expanded-subtree caches may be stale (files added/removed); clear them too
            _state.update { it.copy(loading = true, error = null, expandedPaths = emptySet(), childrenCache = emptyMap()) }
            runCatching {
                repository.listFiles(
                    id = id,
                    area = state.value.area,
                    path = state.value.path,
                )
            }.onSuccess { entries ->
                _state.update { it.copy(entries = entries, loading = false) }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        entries = emptyList(),
                        loading = false,
                        error = error.message ?: "Failed to load workspace files",
                    )
                }
            }
        }
    }

    /** Expand/collapse a directory entry's tree children; expanding loads and caches them once if not cached yet */
    fun toggleExpand(entry: WorkspaceFileEntry) {
        if (!entry.isDirectory) return
        val path = entry.path
        if (path in state.value.expandedPaths) {
            _state.update { it.copy(expandedPaths = it.expandedPaths - path) }
            return
        }
        _state.update { it.copy(expandedPaths = it.expandedPaths + path) }
        if (path in state.value.childrenCache) return
        viewModelScope.launch {
            runCatching {
                repository.listFiles(id = id, area = state.value.area, path = path)
            }.onSuccess { children ->
                _state.update { it.copy(childrenCache = it.childrenCache + (path to children)) }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        expandedPaths = it.expandedPaths - path,
                        error = error.message ?: "Failed to load workspace files",
                    )
                }
            }
        }
    }

    fun delete(entry: WorkspaceFileEntry) {
        viewModelScope.launch {
            runCatching {
                repository.deleteFile(
                    id = id,
                    area = state.value.area,
                    path = entry.path,
                    recursive = entry.isDirectory,
                )
            }.onSuccess {
                refresh()
            }.onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Delete failed") }
            }
        }
    }

    fun importFile(inputStream: InputStream, fileName: String) {
        viewModelScope.launch {
            runCatching {
                repository.importFile(
                    id = id,
                    area = state.value.area,
                    destinationPath = state.value.path,
                    fileName = fileName,
                    inputStream = inputStream,
                )
            }.onSuccess {
                refresh()
            }.onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Import failed") }
            }
        }
    }

    fun exportFile(entry: WorkspaceFileEntry, outputStream: OutputStream) {
        viewModelScope.launch {
            runCatching {
                repository.exportFile(
                    id = id,
                    area = state.value.area,
                    path = entry.path,
                    outputStream = outputStream,
                )
            }.onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Export failed") }
            }
        }
    }

    suspend fun resolveImageFile(
        entry: WorkspaceFileEntry,
        area: WorkspaceStorageArea,
    ): File = repository.resolveFile(id, area, entry.path)

    /**
     * Export the current area's files to a temp file under cacheDir, invoking [onReady] when done.
     * Reused by share / image preview / hand-off to system apps (all need a FileProvider-accessible real File).
     */
    fun exportToCacheFile(entry: WorkspaceFileEntry, cacheDir: File, onReady: (File) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val dir = File(cacheDir, "workspace_share").apply { mkdirs() }
                val file = File(dir, entry.name)
                file.outputStream().use { output ->
                    repository.exportFile(
                        id = id,
                        area = state.value.area,
                        path = entry.path,
                        outputStream = output,
                    )
                }
                file
            }.onSuccess(onReady).onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Export failed") }
            }
        }
    }

    /**
     * Export a directory recursively into the user-chosen [destinationTree] via SAF, preserving the structure.
     * A single file failing counts and continues, never aborting the whole export; [openOutputStream] is caller-provided
     * (usually ContentResolver.openOutputStream), so the VM holds no Context.
     */
    fun exportFolder(
        entry: WorkspaceFileEntry,
        destinationTree: DocumentFile,
        openOutputStream: (Uri) -> OutputStream?,
    ) {
        viewModelScope.launch {
            val area = state.value.area
            runCatching {
                withContext(Dispatchers.IO) {
                    val listing = mutableMapOf<String, List<WorkspaceFileEntry>>()
                    suspend fun collect(path: String) {
                        val children = repository.listFiles(id = id, area = area, path = path, limit = Int.MAX_VALUE)
                        listing[path] = children
                        children.filter { it.isDirectory }.forEach { collect(it.path) }
                    }
                    collect(entry.path)
                    val plan = planWorkspaceFolderExport(entry.path, listing)
                    val showProgress = plan.size > FOLDER_EXPORT_PROGRESS_THRESHOLD

                    try {
                        val dirDocs = mutableMapOf<String, DocumentFile>()
                        dirDocs[entry.path] = destinationTree.createDirectory(entry.name)
                            ?: error("Failed to create destination folder: ${entry.name}")

                        if (showProgress) {
                            _folderExportProgress.value = WorkspaceFolderExportProgress(
                                folderName = entry.name,
                                done = 0,
                                total = plan.size,
                            )
                        }

                        var failures = 0
                        for ((done, item) in plan.withIndex()) {
                            val parentDoc = dirDocs[item.parentPath]
                            if (parentDoc == null) {
                                failures++
                                Log.w(TAG, "Folder export: parent not created, skipping ${item.sourcePath}")
                            } else if (item.isDirectory) {
                                val dirDoc = parentDoc.createDirectory(item.name)
                                if (dirDoc == null) {
                                    failures++
                                    Log.w(TAG, "Folder export: failed to create directory ${item.sourcePath}")
                                } else {
                                    dirDocs[item.sourcePath] = dirDoc
                                }
                            } else {
                                val fileDoc = parentDoc.createFile("application/octet-stream", item.name)
                                if (fileDoc == null) {
                                    failures++
                                    Log.w(TAG, "Folder export: failed to create file ${item.sourcePath}")
                                } else {
                                    runCatching {
                                        val output = openOutputStream(fileDoc.uri) ?: error("Failed to open output stream")
                                        output.use { out ->
                                            repository.exportFile(id = id, area = area, path = item.sourcePath, outputStream = out)
                                        }
                                    }.onFailure { error ->
                                        fileDoc.delete()
                                        if (error is CancellationException) throw error
                                        failures++
                                        Log.w(TAG, "Folder export: failed to export ${item.sourcePath}", error)
                                    }
                                }
                            }
                            if (showProgress) {
                                _folderExportProgress.value = WorkspaceFolderExportProgress(
                                    folderName = entry.name,
                                    done = done + 1,
                                    total = plan.size,
                                )
                            }
                        }
                        failures
                    } finally {
                        _folderExportProgress.value = null
                    }
                }
            }.onSuccess { failures ->
                _folderExportResult.value = WorkspaceFolderExportResult(folderName = entry.name, failures = failures)
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _state.update { it.copy(error = error.message ?: "Folder export failed") }
            }
        }
    }

    fun dismissFolderExportResult() {
        _folderExportResult.value = null
    }

    fun setShellCompatibilityMode(enabled: Boolean) {
        viewModelScope.launch {
            try {
                repository.setShellCompatibilityMode(id, enabled)
                val workspace = repository.getById(id)
                _state.update { it.copy(workspace = workspace) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _settingsError.value = error.message.orEmpty()
            }
        }
    }

    fun setToolApproval(toolName: String, needsApproval: Boolean) {
        viewModelScope.launch {
            val workspace = state.value.workspace ?: return@launch
            repository.setToolApproval(workspace.id, toolName, needsApproval)
            loadWorkspace()
        }
    }

    fun installRootfs(url: String) {
        viewModelScope.launch {
            _installError.value = null
            val workspace = state.value.workspace ?: return@launch
            _installProgress.value = RootfsInstallProgress(stage = RootfsInstallStage.DOWNLOADING)
            try {
                terminalSessionManager.closeWorkspace(workspace.root)
                repository.installRootfs(workspace.id, url) { progress ->
                    _installProgress.value = progress
                }
                loadWorkspace()
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (error: Throwable) {
                _installError.value = error.message ?: "Rootfs install failed"
            } finally {
                _installProgress.value = null
            }
        }
    }

    fun dismissInstallError() {
        _installError.value = null
    }

    fun executeTerminalCommand(command: String) {
        val trimmed = command.trim()
        if (trimmed.isBlank()) return
        // Atomically check `running` and set `running = true`, so two fast submits cannot start two commands
        val previous = _terminalState.getAndUpdate { state ->
            if (state.running) {
                state
            } else {
                state.copy(
                    running = true,
                    input = "",
                    history = state.history + WorkspaceTerminalEntry.Command(trimmed),
                )
            }
        }
        if (previous.running) return
        viewModelScope.launch {
            runCatching {
                repository.executeCommand(id, trimmed)
            }.onSuccess { result ->
                _terminalState.update {
                    it.copy(
                        running = false,
                        history = it.history + WorkspaceTerminalEntry.Result(result),
                    )
                }
            }.onFailure { error ->
                _terminalState.update {
                    it.copy(
                        running = false,
                        history = it.history + WorkspaceTerminalEntry.Error(error.message ?: "Command failed"),
                    )
                }
            }
        }
    }

    fun updateTerminalInput(input: String) {
        _terminalState.update { it.copy(input = input) }
    }

    fun clearTerminal() {
        _terminalState.update { it.copy(history = emptyList()) }
    }

    private fun loadWorkspace() {
        viewModelScope.launch {
            val workspace = repository.getById(id)
            _state.update { it.copy(workspace = workspace) }
        }
    }

    companion object {
        private const val TAG = "WorkspaceDetailVM"
        private const val FOLDER_EXPORT_PROGRESS_THRESHOLD = 50
    }
}

data class WorkspaceDetailState(
    val workspace: WorkspaceEntity? = null,
    val area: WorkspaceStorageArea = WorkspaceStorageArea.FILES,
    val path: String = "",
    val entries: List<WorkspaceFileEntry> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    // Tree view: the expanded-directory set + a loaded-children cache (path -> children list), both keyed
     // on area-relative paths; collapsing keeps the cache, only refresh() clears it (see refresh())
    val expandedPaths: Set<String> = emptySet(),
    val childrenCache: Map<String, List<WorkspaceFileEntry>> = emptyMap(),
    val exporting: Boolean = false,
    val exportCompleted: Int = 0,
    val exportTotal: Int = 0,
    val exportResult: String? = null,
)

data class WorkspaceTerminalState(
    val input: String = "",
    val running: Boolean = false,
    val history: List<WorkspaceTerminalEntry> = emptyList(),
)

sealed interface WorkspaceTerminalEntry {
    data class Command(val command: String) : WorkspaceTerminalEntry
    data class Result(val result: WorkspaceCommandResult) : WorkspaceTerminalEntry
    data class Error(val message: String) : WorkspaceTerminalEntry
}

data class WorkspaceFolderExportResult(
    val folderName: String,
    val failures: Int,
)

data class WorkspaceFolderExportProgress(
    val folderName: String,
    val done: Int,
    val total: Int,
)

/** One tree-view row: the entry + its indent depth relative to the current root list (root = 0) */
data class WorkspaceTreeRow(
    val entry: WorkspaceFileEntry,
    val depth: Int,
)

/**
 * Pure function: flatten (root entries + expanded set + children cache) into the rows the tree view renders.
 * Directories not expanded or whose children are not yet loaded never gain a deeper level.
 */
internal fun flattenWorkspaceTree(
    entries: List<WorkspaceFileEntry>,
    expandedPaths: Set<String>,
    childrenCache: Map<String, List<WorkspaceFileEntry>>,
    depth: Int = 0,
): List<WorkspaceTreeRow> = entries.flatMap { entry ->
    val row = WorkspaceTreeRow(entry, depth)
    if (entry.isDirectory && entry.path in expandedPaths) {
        val children = childrenCache[entry.path].orEmpty()
        listOf(row) + flattenWorkspaceTree(children, expandedPaths, childrenCache, depth + 1)
    } else {
        listOf(row)
    }
}

/** One folder-export plan entry: source info relative to the export root, driving SAF DocumentFile creation */
internal data class WorkspaceExportPlanEntry(
    val sourcePath: String,
    val parentPath: String,
    val name: String,
    val isDirectory: Boolean,
)

/**
 * Pure function: from a (directory path -> direct children) recursive snapshot, enumerate the relative-path plan a folder export needs,
 * with parents always before their children, so directories/files can be created in order inside the SAF target tree.
 */
internal fun planWorkspaceFolderExport(
    rootPath: String,
    listing: Map<String, List<WorkspaceFileEntry>>,
): List<WorkspaceExportPlanEntry> {
    val plan = mutableListOf<WorkspaceExportPlanEntry>()
    fun walk(path: String) {
        val children = listing[path].orEmpty()
        for (child in children) {
            plan += WorkspaceExportPlanEntry(
                sourcePath = child.path,
                parentPath = path,
                name = child.name,
                isDirectory = child.isDirectory,
            )
            if (child.isDirectory) walk(child.path)
        }
    }
    walk(rootPath)
    return plan
}
