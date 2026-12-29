package com.divinemaginmc.workspace

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit

interface WorkspaceShellRunner {
    fun execute(context: WorkspaceShellContext): WorkspaceCommandResult

    /**
     * Launch [context.command] as a live process for background use. The returned
     * Process is NOT waited on and NOT timed out; the caller owns draining and
     * lifecycle. [context.timeoutMillis] and [context.stdin] are ignored.
     * Throws IllegalStateException on setup failure (rootfs / proot / loader missing).
     */
    fun start(context: WorkspaceShellContext): Process
}

data class WorkspaceShellContext(
    val root: String,
    val command: String,
    val cwd: String,
    val filesDir: File,
    val linuxDir: File,
    val tempDir: File,
    val workingDir: File,
    val timeoutMillis: Long,
    val stdin: ByteArray? = null,
    val bindMounts: List<WorkspaceBindMount> = emptyList(),
    val shellCompatibilityMode: Boolean = false,
)

class HostShellRunner : WorkspaceShellRunner {
    override fun execute(context: WorkspaceShellContext): WorkspaceCommandResult {
        val process = newProcessBuilder(context).start()
        return process.readResult(context.timeoutMillis, context.stdin)
    }

    override fun start(context: WorkspaceShellContext): Process =
        newProcessBuilder(context).start()

    private fun newProcessBuilder(context: WorkspaceShellContext): ProcessBuilder =
        ProcessBuilder(defaultShell(), "-c", context.command)
            .directory(context.workingDir)
            .redirectErrorStream(false)

    private fun defaultShell(): String =
        if (File("/system/bin/sh").exists()) "/system/bin/sh" else "/bin/sh"
}

// Max characters kept per stream so a command's torrent of output cannot OOM or blow the LLM context
const val MAX_OUTPUT_CHARS = 128 * 1024

fun Process.readResult(timeoutMillis: Long, stdin: ByteArray? = null): WorkspaceCommandResult {
    val stdout = StreamCollector(inputStream)
    val stderr = StreamCollector(errorStream)
    val stdinWriter = stdin?.let { bytes -> StreamWriter(outputStream, bytes) }
    if (stdinWriter == null) {
        // With no stdin input, close the pipe immediately so the child reads EOF;
        // otherwise isatty-aware tools (cat/gh/kubectl) treat the never-written pipe as pending input and block forever
        try {
            outputStream.close()
        } catch (_: IOException) {
            // The child exited early and closed the pipe; ignore
        }
    }
    try {
        val finished = waitFor(timeoutMillis, TimeUnit.MILLISECONDS)
        if (!finished) {
            destroyForcibly()
        }
        stdinWriter?.join(1_000)
        stdout.join(1_000)
        stderr.join(1_000)
        return WorkspaceCommandResult(
            exitCode = if (finished) exitValue() else -1,
            stdout = stdout.text(),
            stderr = stderr.text(),
            timedOut = !finished,
            truncated = stdout.truncated || stderr.truncated,
        )
    } catch (e: InterruptedException) {
        // The caller thread was interrupted (e.g. runInterruptible on coroutine cancel); kill the process to stop the command
        destroyForcibly()
        // stdout/stderr close once the process dies; join the two collector threads so each cancel leaks no thread pair
        stdinWriter?.join(1_000)
        stdout.join(1_000)
        stderr.join(1_000)
        throw e
    }
}

private class StreamWriter(
    private val stream: java.io.OutputStream,
    private val bytes: ByteArray,
) {
    private val thread = Thread {
        try {
            stream.use { output ->
                output.write(bytes)
                output.flush()
            }
        } catch (_: IOException) {
            // stdin may already be closed when the child exited early or was killed; ignore it, the exit status comes from the process
        }
    }.apply {
        isDaemon = true
        start()
    }

    fun join(millis: Long) = thread.join(millis)
}

private class StreamCollector(
    stream: InputStream,
    private val maxChars: Int = MAX_OUTPUT_CHARS,
) {
    private val builder = StringBuilder()

    @Volatile
    var truncated = false
        private set

    private val thread = Thread {
        try {
            stream.bufferedReader().use { reader ->
                val buffer = CharArray(4096)
                while (true) {
                    val read = reader.read(buffer)
                    if (read < 0) break
                    // Past the cap keep reading to EOF and discard, otherwise a full pipe blocks the child from exiting
                    synchronized(builder) {
                        val remaining = maxChars - builder.length
                        if (remaining > 0) {
                            builder.append(buffer, 0, minOf(read, remaining))
                        }
                        if (read > remaining) {
                            truncated = true
                        }
                    }
                }
            }
        } catch (_: IOException) {
            // When the process is killed (timeout/cancel) the streams close and blocked reads throw InterruptedIOException etc.
            // Keep what was already read; the exception must not escape, or the thread's default handler crashes the app
        }
    }.apply {
        // daemon: even if a proot grandchild's leaked fd leaves read() blocked forever, the JVM can still exit
        isDaemon = true
        start()
    }

    fun join(millis: Long) = thread.join(millis)

    fun text(): String = synchronized(builder) { builder.toString() }
}
