package com.divinemaginmc.zovex.data.ai.transformers

import android.util.Log
import kotlinx.coroutines.CancellationException
import com.divinemaginmc.ai.core.MessageRole
import com.divinemaginmc.ai.ui.UIMessage
import com.divinemaginmc.ai.ui.UIMessagePart
import com.divinemaginmc.zovex.data.db.entity.WorkspaceEntity
import com.divinemaginmc.zovex.data.repository.WorkspaceRepository
import com.divinemaginmc.workspace.WorkspaceShellStatus
import java.io.ByteArrayOutputStream
import java.nio.file.Paths

/**
 * Workspace system-prompt injection transformer
 *
 * Injects different content into the system prompt depending on workspace state, so the model "knows" about the workspace and can guide the user:
 * - Bound and shell ready: inject the full <workspace> briefing (workspace_* tools available) and read
 *   AGENTS.md from ~/.agents, /workspace and the session's cwd as workspace instructions.
 * - Bound but shell not ready: inject <workspace-setup> telling the model how to guide the user to ready the shell.
 * - Unbound but at least one workspace exists: inject <workspace-setup> telling the model how to guide the user to bind one.
 * - No workspace at all: inject nothing.
 *
 * The briefing includes the Rootfs's actual shell and distro so the model does not default to bash / apt commands.
 *
 * Whether the tools are actually served stays with ChatService.createWorkspaceToolsIfReady (only when READY);
 * this transformer only extends the model's awareness and never changes tool availability.
 */
class WorkspaceReminderTransformer(
    private val workspaceRepository: WorkspaceRepository,
) : InputMessageTransformer {
    override suspend fun transform(
        ctx: TransformerContext,
        messages: List<UIMessage>,
    ): List<UIMessage> {
        val workspaceId = ctx.assistant.workspaceId?.toString()
        val workspace = workspaceId?.let { workspaceRepository.getById(it) }
        // Only query for other workspaces when no bound workspace resolved (short-circuit to avoid extra queries)
        val hasAnyWorkspace = workspace != null || workspaceRepository.getAll().isNotEmpty()

        val readyWorkspace = workspace?.takeIf { it.shellStatus == WorkspaceShellStatus.READY.name }
        var prompt = buildWorkspaceReminder(
            workspace = workspace,
            hasAnyWorkspace = hasAnyWorkspace,
            cwd = ctx.workspaceCwd,
            shell = readyWorkspace?.let { workspaceRepository.rootfsShell(it.id) },
            distro = readyWorkspace?.let { readDistroName(it.id) },
        ) ?: return messages

        // Keep in sync with ChatToolFactory.createWorkspaceToolsIfReady: read AGENTS.md as workspace instructions only when the shell is ready
        if (readyWorkspace != null) {
            prompt += buildAgentsPrompt(readyWorkspace.id, ctx.workspaceCwd)
        }

        // Append to the first system message; insert one if none exists
        val systemIndex = messages.indexOfFirst { it.role == MessageRole.SYSTEM }
        return if (systemIndex >= 0) {
            messages.toMutableList().apply {
                this[systemIndex] = this[systemIndex]
                    .appendText("\n\n$prompt")
                    .copy(isSynthetic = true)
            }
        } else {
            listOf(UIMessage.system(prompt).copy(isSynthetic = true)) + messages
        }
    }

    private suspend fun buildAgentsPrompt(workspaceId: String, cwd: String?): String {
        // ProotShellRunner pins HOME to /root; relative PWDs resolve against /workspace.
        val workingDirectory = Paths.get("/workspace")
            .resolve(cwd?.takeIf { it.isNotBlank() } ?: ".")
            .normalize()
        val paths = linkedSetOf(
            "/root/.agents/AGENTS.md",
            "/workspace/AGENTS.md",
            workingDirectory.resolve("AGENTS.md").toString(),
        )
        val instructions = paths.mapNotNull { path ->
            readRootfsText(workspaceId, path, MAX_AGENTS_BYTES)?.let { path to it }
        }
        if (instructions.isEmpty()) return ""
        return buildString {
            appendLine()
            appendLine()
            appendLine("<workspace_instructions>")
            appendLine("Follow the AGENTS.md instructions below.")
            instructions.forEach { (path, content) ->
                appendLine()
                appendLine("AGENTS.md source: $path")
                appendLine(content)
            }
            append("</workspace_instructions>")
        }
    }

    private suspend fun readDistroName(workspaceId: String): String? =
        OS_RELEASE_PATHS.firstNotNullOfOrNull { path ->
            readRootfsText(workspaceId, path, MAX_OS_RELEASE_BYTES)?.let(::parseOsReleaseName)
        }

    // Returns null when the file is missing, too large or unreadable; the rest of the prompt is unaffected
    private suspend fun readRootfsText(workspaceId: String, path: String, maxBytes: Long): String? =
        try {
            val size = workspaceRepository.rootfsFileSize(workspaceId, path)
            require(size <= maxBytes) { "$path exceeds $maxBytes bytes" }
            val content = ByteArrayOutputStream().use { output ->
                workspaceRepository.exportRootfsFile(workspaceId, path, output)
                output.toString(Charsets.UTF_8.name())
            }
            content.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d("WorkspaceReminder", "Skipping workspace file: $path", e)
            null
        }

    private companion object {
        const val MAX_AGENTS_BYTES = 64L * 1024
        const val MAX_OS_RELEASE_BYTES = 16L * 1024
        val OS_RELEASE_PATHS = listOf("/etc/os-release", "/usr/lib/os-release")
    }
}

/**
 * Pure function: pick the system-prompt text to inject from workspace state; null means inject nothing.
 * Extracted for unit testing; no Android / Repository dependencies.
 *
 * - Workspace ready (READY): full tool briefing.
 * - Bound but not ready: guide the user through installing/repairing the rootfs.
 * - Unbound but a workspace exists: guide the user to bind it.
 * - Otherwise (no workspace): null.
 */
internal fun buildWorkspaceReminder(
    workspace: WorkspaceEntity?,
    hasAnyWorkspace: Boolean,
    cwd: String? = null,
    shell: String? = null,
    distro: String? = null,
): String? = when {
    workspace != null && workspace.shellStatus == WorkspaceShellStatus.READY.name ->
        buildWorkspacePrompt(workspace, shell ?: "/bin/bash", distro, cwd)

    workspace != null -> buildWorkspaceNotReadyPrompt(workspace)

    hasAnyWorkspace -> buildWorkspaceUnboundPrompt()

    else -> null
}


private const val MAX_DISTRO_NAME_LENGTH = 80

/** Extract the distro name from os-release content: PRETTY_NAME first, then NAME + VERSION_ID */
internal fun parseOsReleaseName(content: String): String? {
    val values = content.lineSequence()
        .map { it.trim() }
        .filter { !it.startsWith("#") && it.indexOf('=') > 0 }
        .associate { line ->
            line.substringBefore('=') to line.substringAfter('=').trim().removeSurrounding("\"").removeSurrounding("'")
        }
    val name = values["PRETTY_NAME"]?.takeIf { it.isNotBlank() }
        ?: listOfNotNull(values["NAME"], values["VERSION_ID"]).joinToString(" ")
    // Content comes from Rootfs files: strip control characters and cap length before splicing into the prompt
    return name.filterNot { it.isISOControl() }.trim().take(MAX_DISTRO_NAME_LENGTH).ifBlank { null }
}

private fun buildWorkspacePrompt(
    workspace: WorkspaceEntity,
    shell: String,
    distro: String?,
    cwd: String? = null,
): String = buildString {
    appendLine("<workspace>")
    appendLine("You have access to a persistent Linux workspace named \"${workspace.name}\", running in a sandboxed proot rootfs environment.")
    appendLine("- The workspace files area is mounted at `/workspace`. Use it as your working directory; files written there persist across turns of this conversation.")
    appendLine("- All paths passed to workspace tools must be absolute and inside the Rootfs (for example `/workspace/notes.md`).")
    if (distro != null) {
        appendLine("- The Rootfs distribution is $distro. Use its native package manager when you need to install missing tools.")
    }
    if (shell == "/bin/bash") {
        appendLine("- `workspace_shell` runs commands with `/bin/bash`.")
    } else {
        appendLine("- `workspace_shell` runs commands with `$shell`, a POSIX shell. Bash is not installed, so avoid bash-only syntax such as arrays, here-strings (`<<<`) and brace expansion.")
    }
    appendLine("- Available tools:")
    appendLine("  - `workspace_read_file`: read file contents.")
    appendLine("  - `workspace_write_file` / `workspace_edit_file`: create files, or make precise edits to existing files.")
    appendLine("  - `workspace_create_folder`: create a directory (and missing parents).")
    appendLine("  - `workspace_read_folder`: recursively list a directory as an indented tree.")
    appendLine("  - `workspace_shell`: run shell commands (the files area is mounted at /workspace).")
    appendLine("  - `workspace_run_background`: start a long-running command that persists across tool calls and survives after the call returns (dev servers, long installs, file watchers, batch jobs); returns a task id. The command runs in the FOREGROUND of its own persistent process, so do NOT append `&`.")
    appendLine("  - `workspace_background_status`: check status and recent output of background tasks (all, or one by task id).")
    appendLine("  - `workspace_background_kill`: stop a background task by task id.")
    appendLine("- Prefer `workspace_shell` for tasks that standard Unix tools handle well, and prefer `workspace_edit_file` for targeted edits over rewriting whole files.")
    appendLine("- To preview web files in the browser, start a static server with `workspace_run_background` (for example `python3 -m http.server 8000`) and then open it, since file:// breaks ES modules and fetch.")
    appendLine("- The skills directory is mounted at `/skills`. Each skill is a subdirectory `/skills/<skill-name>/` containing a `SKILL.md` (with `name` and `description` frontmatter) plus any supporting files. Read a skill's `SKILL.md` before using it, and follow its instructions.")
    appendLine("- Files the user uploaded are mounted at `/upload`. Treat `/upload` as READ-ONLY: read uploaded files from `/upload/<file-name>`, but never modify, overwrite, or delete anything there. If you need to change an uploaded file, copy it into `/workspace` first and edit the copy.")
    if (!cwd.isNullOrBlank()) {
        appendLine("- Current working directory: `$cwd`. Use this as the default context for file operations and shell commands.")
    }
    append("</workspace>")
}

/**
 * Workspace bound but shell not ready (DISABLED / INSTALLING / BROKEN): tools unavailable; guide the user to ready it.
 */
private fun buildWorkspaceNotReadyPrompt(workspace: WorkspaceEntity): String = buildString {
    appendLine("<workspace-setup>")
    appendLine("A workspace named \"${workspace.name}\" is bound to this assistant, but its Linux shell is not ready (status: ${workspace.shellStatus}), so the workspace tools (workspace_read_file, workspace_write_file, workspace_edit_file, workspace_create_folder, workspace_read_folder, workspace_shell, workspace_run_background, workspace_background_status, workspace_background_kill) are NOT available right now.")
    val howto = when (workspace.shellStatus) {
        WorkspaceShellStatus.INSTALLING.name ->
            "the rootfs is currently installing; ask them to wait for the install to finish, then send a new message."
        WorkspaceShellStatus.BROKEN.name ->
            "the rootfs is broken; ask them to open Extensions > Workspace, open this workspace, and reinstall/repair its rootfs until the shell status shows Ready."
        else ->
            "ask them to open Extensions > Workspace, open this workspace, and install its rootfs until the shell status shows Ready."
    }
    appendLine("If the user wants to use the workspace, explain in the user's language how to make it ready: $howto")
    appendLine("Do not claim to have workspace tools or attempt to call them until the shell status is Ready.")
    append("</workspace-setup>")
}

/**
 * A workspace exists but is not bound to this assistant: tools unavailable; guide the user to bind it.
 */
private fun buildWorkspaceUnboundPrompt(): String = buildString {
    appendLine("<workspace-setup>")
    appendLine("The user has a workspace, but none is bound to this assistant, so the workspace tools (workspace_read_file, workspace_write_file, workspace_edit_file, workspace_create_folder, workspace_read_folder, workspace_shell, workspace_run_background, workspace_background_status, workspace_background_kill) are NOT available.")
    appendLine("If the user asks to save files or run shell / Linux commands in a workspace, explain in the user's language how to enable it:")
    appendLine("1. Tap the + button in the chat input bar and select a workspace to bind it to this assistant.")
    appendLine("2. If that workspace's shell is not Ready yet, open Extensions > Workspace, open the workspace, and install its rootfs until the shell status shows Ready.")
    appendLine("Do not claim to have workspace tools or attempt to call them until a workspace is bound and its shell is Ready.")
    append("</workspace-setup>")
}

private fun UIMessage.appendText(extra: String): UIMessage {
    val updatedParts = parts.toMutableList()
    val firstTextIndex = updatedParts.indexOfFirst { it is UIMessagePart.Text }
    if (firstTextIndex >= 0) {
        val text = updatedParts[firstTextIndex] as UIMessagePart.Text
        updatedParts[firstTextIndex] = text.copy(text = text.text + extra)
    } else {
        updatedParts.add(UIMessagePart.Text(extra))
    }
    return copy(parts = updatedParts)
}
