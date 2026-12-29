package com.divinemaginmc.zovex.ui.components.message

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.divinemaginmc.hugeicons.HugeIcons
import com.divinemaginmc.hugeicons.stroke.AiMagic
import com.divinemaginmc.hugeicons.stroke.Calendar03
import com.divinemaginmc.hugeicons.stroke.CalendarAdd01
import com.divinemaginmc.hugeicons.stroke.Clipboard
import com.divinemaginmc.hugeicons.stroke.ComputerTerminal01
import com.divinemaginmc.hugeicons.stroke.Eraser
import com.divinemaginmc.hugeicons.stroke.FileAdd
import com.divinemaginmc.hugeicons.stroke.FileEdit
import com.divinemaginmc.hugeicons.stroke.FileView
import com.divinemaginmc.hugeicons.stroke.GlobalSearch
import com.divinemaginmc.hugeicons.stroke.Internet
import com.divinemaginmc.hugeicons.stroke.Message02
import com.divinemaginmc.hugeicons.stroke.Pin
import com.divinemaginmc.hugeicons.stroke.Rocket01
import com.divinemaginmc.hugeicons.stroke.Settings03
import com.divinemaginmc.hugeicons.stroke.SmartPhone01
import com.divinemaginmc.hugeicons.stroke.Time02
import com.divinemaginmc.hugeicons.stroke.VolumeHigh
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.data.datastore.CapsuleToolKind
import com.divinemaginmc.zovex.data.datastore.ToolCallStyle
import com.divinemaginmc.zovex.data.datastore.capsuleArgumentLabel
import com.divinemaginmc.zovex.data.datastore.capsuleToolKind

/** Capsule step glyph size (classic timeline stays 16.dp). */
val CapsuleToolIconSize = 22.dp

/**
 * Full capsule icon pack. Every known tool gets a modern glyph; unknown tools
 * fall back to [HugeIcons.Rocket01] so the chip never reuses the old wrench look.
 */
fun capsuleToolIcon(toolName: String): ImageVector = when (toolName) {
    // S1 Search — GlobalSearch (earth + loupe)
    "search_web",
    "conversation_search",
    -> HugeIcons.GlobalSearch

    // S2 Web
    "scrape_web",
    "web_extract",
    "web_fetch",
    -> HugeIcons.Internet

    // S3 Files
    "workspace_read_file" -> HugeIcons.FileView
    "workspace_edit_file" -> HugeIcons.FileEdit
    "workspace_write_file" -> HugeIcons.FileAdd

    // S4 Shell
    "workspace_shell" -> HugeIcons.ComputerTerminal01

    // S5 Skill / magic
    "use_skill",
    "run_js",
    "context_compaction",
    -> HugeIcons.AiMagic

    // S6 Memory
    "memory_tool" -> HugeIcons.Eraser

    // S7 Time / calendar
    "get_time_info" -> HugeIcons.Time02
    "calendar_query" -> HugeIcons.Calendar03
    "calendar_create",
    "create_calendar_event",
    -> HugeIcons.CalendarAdd01

    // S8 Device / comms
    "get_screen_time",
    "create_contact",
    "send_sms_intent",
    -> HugeIcons.SmartPhone01

    "recent_chats",
    "send_email_intent",
    -> HugeIcons.Message02

    "clipboard_tool" -> HugeIcons.Clipboard
    "text_to_speech" -> HugeIcons.VolumeHigh

    // S9 System / place
    "open_wifi_settings" -> HugeIcons.Settings03
    "show_location_on_map" -> HugeIcons.Pin

    // S10 Fallback (server tools, MCP, unregistered, …)
    else -> HugeIcons.Rocket01
}

/**
 * Capsule title, or null so the caller keeps the classic string.
 * Search uses the query; page tools use the host when the argument is a URL.
 */
@Composable
fun capsuleToolTitle(toolName: String, query: String?, url: String?): String? {
    val kind = capsuleToolKind(toolName) ?: return null
    return when (kind) {
        CapsuleToolKind.SEARCH -> {
            val label = capsuleArgumentLabel(query, preferHost = false)
            if (label == null) {
                stringResource(R.string.chat_message_tool_search_capsule_empty)
            } else {
                stringResource(R.string.chat_message_tool_search_capsule, label)
            }
        }

        CapsuleToolKind.READ -> {
            val label = capsuleArgumentLabel(url, preferHost = true)
            if (label == null) {
                stringResource(R.string.chat_message_tool_read_page_capsule_empty)
            } else {
                stringResource(R.string.chat_message_tool_read_page_capsule, label)
            }
        }

        CapsuleToolKind.FETCH -> {
            val label = capsuleArgumentLabel(url, preferHost = true)
            if (label == null) {
                stringResource(R.string.chat_message_tool_fetch_page_capsule_empty)
            } else {
                stringResource(R.string.chat_message_tool_fetch_page_capsule, label)
            }
        }
    }
}

fun ToolCallStyle.stepIcon(toolName: String, classic: ImageVector): ImageVector =
    if (this == ToolCallStyle.CAPSULE) capsuleToolIcon(toolName) else classic

@Composable
fun ToolCallStyle.stepTitle(
    toolName: String,
    classicTitle: String,
    query: String?,
    url: String?,
): String = if (this == ToolCallStyle.CAPSULE) {
    capsuleToolTitle(toolName, query, url) ?: classicTitle
} else {
    classicTitle
}
