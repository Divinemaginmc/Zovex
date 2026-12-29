package com.divinemaginmc.zovex.ui.theme

import android.content.Context
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.divinemaginmc.zovex.data.datastore.ChatFontFamily
import com.divinemaginmc.zovex.data.datastore.DisplaySetting
import java.io.File

/**
 * The app's default geometric sans. The system [FontFamily.Default] varies by device and
 * renders as a handwritten/cursive face on some ROMs; the bundled Google Sans Flex keeps body
 * text, stats and message bubbles on one clean, consistent sans across every device. The
 * display weights stay available for the Zovex wordmark branding.
 */
val DefaultSansFamily: FontFamily = GoogleSansFlex.Body.Normal.Medium

val LocalChatFontFamily = staticCompositionLocalOf<FontFamily?> { null }

@Composable
fun ChatFontProvider(
    displaySetting: DisplaySetting,
    content: @Composable () -> Unit,
) {
    val chatFontFamily = rememberChatFontFamily(displaySetting)
    CompositionLocalProvider(LocalChatFontFamily provides chatFontFamily) {
        content()
    }
}

@Composable
fun rememberChatFontFamily(displaySetting: DisplaySetting): FontFamily {
    val context = LocalContext.current
    return remember(
        displaySetting.chatFontFamily,
        displaySetting.chatCustomFontPath,
    ) {
        displaySetting.resolveChatFontFamily(context)
    }
}

fun DisplaySetting.resolveChatFontFamily(context: Context): FontFamily =
    resolveFontFamily(context, chatFontFamily, chatCustomFontPath)

/** The app-wide UI font ([DisplaySetting.uiFontFamily]); same rules as the chat font. */
fun DisplaySetting.resolveUiFontFamily(context: Context): FontFamily =
    resolveFontFamily(context, uiFontFamily, uiCustomFontPath)

private fun resolveFontFamily(context: Context, family: ChatFontFamily, customFontPath: String): FontFamily =
    when (family) {
        ChatFontFamily.DEFAULT -> DefaultSansFamily
        ChatFontFamily.SERIF -> FontFamily.Serif
        ChatFontFamily.MONOSPACE -> FontFamily.Monospace
        ChatFontFamily.CUSTOM -> loadCustomFontFamily(context, customFontPath) ?: DefaultSansFamily
    }

private fun loadCustomFontFamily(context: Context, relativePath: String): FontFamily? {
    val file = resolveFilesDirFile(context, relativePath) ?: return null
    if (!file.isFile) return null
    return runCatching {
        Typeface.createFromFile(file)
        FontFamily(Font(file))
    }.getOrNull()
}

private fun resolveFilesDirFile(context: Context, relativePath: String): File? {
    if (relativePath.isBlank()) return null
    val filesDir = runCatching { context.filesDir.canonicalFile }.getOrNull() ?: return null
    val file = runCatching { File(filesDir, relativePath).canonicalFile }.getOrNull() ?: return null
    return file.takeIf { it.path.startsWith("${filesDir.path}${File.separator}") }
}
