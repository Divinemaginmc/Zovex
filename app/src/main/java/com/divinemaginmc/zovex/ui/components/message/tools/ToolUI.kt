package com.divinemaginmc.zovex.ui.components.message.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEach
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import com.divinemaginmc.ai.ui.UIMessagePart
import com.divinemaginmc.common.http.jsonObjectOrNull
import com.divinemaginmc.hugeicons.HugeIcons
import com.divinemaginmc.hugeicons.stroke.Tools
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.ui.components.richtext.HighlightCodeBlock
import com.divinemaginmc.zovex.ui.components.ui.FormItem
import com.divinemaginmc.zovex.utils.JsonInstant
import com.divinemaginmc.zovex.utils.JsonInstantPretty
import com.divinemaginmc.zovex.utils.jsonPrimitiveOrNull

/**
 * Render context for a tool call, with input and output pre-parsed so renderers never re-parse
 */
data class ToolUIContext(
    val tool: UIMessagePart.Tool,
    /** Tool input (the parsed JSON of [UIMessagePart.Tool.input]) */
    val arguments: JsonElement,
    /** JSON parsed from the output text parts; null when the tool never executed */
    val content: JsonElement?,
    /** Whether this tool call is part of an in-flight generation */
    val loading: Boolean,
)

/**
 * UI renderer for a single tool
 *
 * Register with [ToolUIRegistry] and matching tool calls in chat render through it;
 * unregistered tools fall back to the interface's defaults (generic title/icon + JSON detail)
 */
interface ToolUIRenderer {
    /** The tool name this renderer handles */
    val toolName: String

    /** Icon of the collapsed step */
    fun icon(context: ToolUIContext): ImageVector = HugeIcons.Tools

    /** Title of the collapsed step */
    @Composable
    fun title(context: ToolUIContext): String =
        stringResource(R.string.chat_message_tool_call_generic, context.tool.toolName)

    /** Whether an inline summary shows when the step expands */
    fun hasSummary(context: ToolUIContext): Boolean = false

    /** Inline summary shown when the step expands */
    @Composable
    fun Summary(context: ToolUIContext) {
    }

    /** Detail shown in a BottomSheet when the step is tapped */
    @Composable
    fun Preview(context: ToolUIContext, onDismissRequest: () -> Unit) {
        DefaultToolPreview(context = context)
    }
}

/** Default renderer for unregistered tools; every behavior comes from [ToolUIRenderer]'s defaults */
private object DefaultToolUIRenderer : ToolUIRenderer {
    override val toolName: String get() = ""
}

/**
 * Registry of tool UI renderers; register in [renderers] to customize a new tool
 */
object ToolUIRegistry {
    private val renderers: Map<String, ToolUIRenderer> = listOf(
        ContextCompactionToolUI,
        MemoryToolUI,
        SearchWebToolUI,
        ScrapeWebToolUI,
        GetTimeInfoToolUI,
        ClipboardToolUI,
        TextToSpeechToolUI,
        GetScreenTimeToolUI,
        CalendarQueryToolUI,
        CalendarCreateToolUI,
        UseSkillToolUI,
        RecentChatsToolUI,
        ConversationSearchToolUI,
        EditFileToolUI,
        ReadFileToolUI,
        WriteFileToolUI,
        ShellToolUI,
        RunJsToolUI,
        CreateCalendarEventToolUI,
        CreateContactToolUI,
        SendSmsIntentToolUI,
        SendEmailIntentToolUI,
        OpenWifiSettingsToolUI,
        ShowLocationOnMapToolUI,
    ).associateBy { it.toolName }

    /** Find the renderer for a tool; returns the default when unregistered */
    fun resolve(toolName: String): ToolUIRenderer = renderers[toolName] ?: DefaultToolUIRenderer
}

internal fun JsonElement?.getStringContent(key: String): String? =
    this?.jsonObjectOrNull?.get(key)?.jsonPrimitiveOrNull?.contentOrNull

/**
 * Default tool detail: highlighted JSON of input and output
 *
 * @param headerActions extra action area on the header's right
 */
@Composable
fun DefaultToolPreview(
    context: ToolUIContext,
    headerActions: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxHeight(0.8f)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.chat_message_tool_call_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            headerActions?.invoke()
        }
        FormItem(
            label = {
                Text(stringResource(R.string.chat_message_tool_call_label, context.tool.toolName))
            }
        ) {
            HighlightCodeBlock(
                code = JsonInstantPretty.encodeToString(context.arguments),
                language = "json",
                style = TextStyle(fontSize = 10.sp, lineHeight = 12.sp)
            )
        }
        if (context.tool.output.isNotEmpty()) {
            FormItem(
                label = {
                    Text(stringResource(R.string.chat_message_tool_call_result))
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    context.tool.output.fastForEach { part ->
                        when (part) {
                            is UIMessagePart.Text -> HighlightCodeBlock(
                                code = runCatching {
                                    JsonInstantPretty.encodeToString(
                                        JsonInstant.parseToJsonElement(part.text)
                                    )
                                }.getOrElse { part.text },
                                language = "json",
                                style = TextStyle(fontSize = 10.sp, lineHeight = 12.sp)
                            )

                            is UIMessagePart.Image -> ToolResultImage(
                                url = part.url,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            else -> {}
                        }
                    }
                }
            }
        }
    }
}
