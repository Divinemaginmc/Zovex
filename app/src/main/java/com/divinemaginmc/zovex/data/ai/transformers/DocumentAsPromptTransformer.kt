package com.divinemaginmc.zovex.data.ai.transformers

import androidx.core.net.toFile
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.divinemaginmc.ai.ui.UIMessage
import com.divinemaginmc.ai.ui.UIMessagePart
import com.divinemaginmc.document.DocxParser
import com.divinemaginmc.document.EpubParser
import com.divinemaginmc.document.PdfParser
import com.divinemaginmc.document.PptxParser
import com.divinemaginmc.zovex.utils.isAllowedFileType
import java.io.File

object DocumentAsPromptTransformer : InputMessageTransformer {
    override suspend fun transform(
        ctx: TransformerContext,
        messages: List<UIMessage>,
    ): List<UIMessage> {
        return withContext(Dispatchers.IO) {
            messages.map { message ->
                message.copy(
                    parts = message.parts.toMutableList().apply {
                        val documents = filterIsInstance<UIMessagePart.Document>()
                        if (documents.isNotEmpty()) {
                            documents.forEach { document ->
                                val content = readDocumentContent(document)
                                val path = resolveWorkspacePath(document.url)
                                val pathAttr = path?.let { " path=\"$it\"" } ?: ""
                                val prompt = """
                                  <UploadFile name="${document.fileName}"$pathAttr>
                                  ```
                                  $content
                                  ```
                                  </UploadFile>
                                  """.trimMargin()
                                add(0, UIMessagePart.Text(prompt))
                            }
                        }
                        val images = filterIsInstance<UIMessagePart.Image>()
                        images.forEach { image ->
                            val path = resolveWorkspacePath(image.url) ?: return@forEach
                            val prompt = """
                              <UploadFile name="${File(path).name}" path="$path" />
                              """.trimMargin()
                            add(0, UIMessagePart.Text(prompt))
                        }
                    }
                )
            }
        }
    }

    private fun parsePdfAsText(file: File): String {
        return PdfParser.parserPdf(file)
    }

    private fun parseDocxAsText(file: File): String {
        return DocxParser.parse(file)
    }

    private fun parsePptxAsText(file: File): String {
        return PptxParser.parse(file)
    }

    private fun parseEpubAsText(file: File): String {
        return EpubParser.parse(file)
    }

    // Uploaded files live under filesDir/upload, mounted via proot into the workspace's /upload
    // Return the file's absolute path inside the workspace so the AI can read the original file with workspace tools
    private fun resolveWorkspacePath(url: String): String? {
        val file = runCatching { url.toUri().toFile() }.getOrNull() ?: return null
        return resolveWorkspacePathForFile(file)
    }

    // Pure function, no android.net.Uri dependency, so unit tests can cover the upload-dir gateway check
    internal fun resolveWorkspacePathForFile(file: File): String? {
        if (file.parentFile?.name != "upload") return null
        return "/upload/${file.name}"
    }

    private fun readDocumentContent(document: UIMessagePart.Document): String {
        val file = runCatching { document.url.toUri().toFile() }.getOrNull()
            ?: return "[ERROR, invalid file uri: ${document.fileName}]"
        if (!file.exists() || !file.isFile) {
            return "[ERROR, file not found: ${document.fileName}]"
        }
        return runCatching {
            when (document.mime) {
                "application/pdf" -> parsePdfAsText(file)
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> parseDocxAsText(file)
                "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> parsePptxAsText(file)
                "application/epub+zip" -> parseEpubAsText(file)
                else -> {
                    // Binary uploads (apk/zip/bin/…) stay on disk under /upload; do not dump
                    // mojibake into the prompt. Text-like types are still inlined.
                    if (isAllowedFileType(document.fileName, document.mime)) {
                        file.readText()
                    } else {
                        val size = file.length()
                        "[binary file, $size bytes — content not inlined; use workspace tools on the path above]"
                    }
                }
            }
        }.getOrElse {
            "[ERROR, failed to read file: ${document.fileName}]"
        }
    }
}
