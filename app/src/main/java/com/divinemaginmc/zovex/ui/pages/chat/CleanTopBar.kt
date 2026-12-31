package com.divinemaginmc.zovex.ui.pages.chat

import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dokar.sonner.ToastType
import kotlinx.coroutines.launch
import com.divinemaginmc.hugeicons.HugeIcons
import com.divinemaginmc.hugeicons.stroke.AiBrain02
import com.divinemaginmc.hugeicons.stroke.Menu03
import com.divinemaginmc.hugeicons.stroke.MessageAdd01
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.data.datastore.Settings
import com.divinemaginmc.zovex.data.datastore.resolveChatModel
import com.divinemaginmc.zovex.data.model.Conversation
import com.divinemaginmc.zovex.data.usage.TurnFooter
import com.divinemaginmc.zovex.ui.components.ui.cleanHeaderShape
import com.divinemaginmc.zovex.ui.components.ui.GlassPlateSpec
import com.divinemaginmc.zovex.ui.components.ui.cleanPanelFill
import com.divinemaginmc.zovex.ui.components.ui.glassChrome
import com.divinemaginmc.zovex.ui.components.ui.cleanPanelOutline
import com.divinemaginmc.zovex.ui.context.LocalToaster
import com.divinemaginmc.zovex.ui.theme.LocalDarkMode
import org.koin.androidx.compose.koinViewModel

/**
 * "Clean layout" top bar (DisplaySetting.cleanLayout, off by default).
 *
 * Flat: no title plate, no glass discs behind the buttons. The conversation title is one line
 * and, like the regular bar, a small grey subtitle under it reads "model / N tokens"
 * (same token aggregation as the regular bar, see [conversationUsedTokens]). Only the
 * model name may ellipsize; the token count is its own text and always shows,
 * compacted per locale ([cleanTopBarTokenText]). Taps do the same as the regular bar: the title
 * renames, the drawer opens, and the two action buttons start a new chat or open the thread
 * memory. The buttons are a size smaller than the regular bar's ([CLEAN_TOP_BAR_BUTTON_DP] touch,
 * [CLEAN_TOP_BAR_ICON_DP] icon), leaving the title more room.
 */
@Composable
internal fun CleanTopBar(
    settings: Settings,
    conversation: Conversation,
    turnFooters: Map<String, TurnFooter>,
    drawerState: DrawerState,
    bigScreen: Boolean,
    onNewChat: () -> Unit,
    onOpenMemory: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val toaster = LocalToaster.current
    // Same rename dialog state as the regular bar and the drawer's Rename item.
    val activity = LocalContext.current as ComponentActivity
    val drawerVm: ChatDrawerVM = koinViewModel(viewModelStoreOwner = activity)
    val editTitleWarning = stringResource(R.string.chat_page_edit_title_warning)

    TopAppBar(
        modifier = Modifier.padding(horizontal = 16.dp),
        // Shorter than the 64dp default so the panel takes less of the photo. The status-bar inset
        // is applied by the bar itself and is not part of this height, so a punch-hole stays clear.
        expandedHeight = settings.displaySetting.cleanLayoutTopHeight.dp,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        navigationIcon = {
            // Same as the regular bar: the drawer toggle fades out while the drawer is open and
            // returns when it closes, paced to the drawer's slide so it never lingers while open.
            if (!bigScreen) {
                AnimatedVisibility(
                    visible = !drawerState.isOpen,
                    enter = fadeIn(tween(DRAWER_TOGGLE_FADE_MS, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(DRAWER_TOGGLE_FADE_MS, easing = FastOutSlowInEasing)),
                ) {
                    CleanTopBarButtonSize {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.size(CLEAN_TOP_BAR_BUTTON_DP.dp),
                        ) {
                            Icon(
                                HugeIcons.Menu03,
                                stringResource(R.string.menu),
                                modifier = Modifier.size(CLEAN_TOP_BAR_ICON_DP.dp),
                            )
                        }
                    }
                }
            }
        },
        title = {
            val model = settings.resolveChatModel(conversation.chatModelId, conversation.assistantId)
            Column(
                modifier = Modifier
                    .clickable {
                        if (conversation.messageNodes.isNotEmpty()) {
                            drawerVm.requestRenameConversation(conversation)
                        } else {
                            toaster.show(editTitleWarning, type = ToastType.Warning)
                        }
                    }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                Text(
                    text = conversation.title.ifBlank { stringResource(R.string.chat_page_new_chat) },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                )
                if (model != null) {
                    val usedTokens = remember(turnFooters, conversation) {
                        conversationUsedTokens(turnFooters, conversation)
                    }
                    val locale = LocalConfiguration.current.locales[0]
                    val style = MaterialTheme.typography.labelSmall
                    val color = MaterialTheme.colorScheme.onSurfaceVariant
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = model.displayName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = style,
                            color = color,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text(
                            text = cleanTopBarTokenText(usedTokens = usedTokens),
                            maxLines = 1,
                            softWrap = false,
                            style = style,
                            color = color,
                        )
                    }
                }
            }
        },
        actions = {
            // The two action buttons fade out while the drawer is open and return on close, paced
            // to the drawer's slide so they never linger while the drawer is open.
            AnimatedVisibility(
                visible = !drawerState.isOpen,
                enter = fadeIn(tween(DRAWER_TOGGLE_FADE_MS, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(DRAWER_TOGGLE_FADE_MS, easing = FastOutSlowInEasing)),
            ) {
                CleanTopBarButtonSize {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = onNewChat, modifier = Modifier.size(CLEAN_TOP_BAR_BUTTON_DP.dp)) {
                            Icon(
                                HugeIcons.MessageAdd01,
                                stringResource(R.string.chat_page_new_message),
                                modifier = Modifier.size(CLEAN_TOP_BAR_ICON_DP.dp),
                            )
                        }
                        IconButton(onClick = onOpenMemory, modifier = Modifier.size(CLEAN_TOP_BAR_BUTTON_DP.dp)) {
                            Icon(
                                HugeIcons.AiBrain02,
                                stringResource(R.string.chat_page_memory),
                                modifier = Modifier.size(CLEAN_TOP_BAR_ICON_DP.dp),
                            )
                        }
                    }
                }
            }
        },
    )
}

/**
 * Panel behind [CleanTopBar] (DisplaySetting.cleanLayout).
 *
 * The clean bar used to float on a full-width fade that had no edge of its own, which read as a
 * white haze laid over the photo. It is a panel now: flush with the screen edges, only the bottom
 * corners rounded, and a fill the user can dial (DisplaySetting.cleanLayoutTopOpacity). Same
 * material as the composer card below — glass when DisplaySetting.cleanLayoutGlass is on (the
 * glass carries its own rim, so no hairline is added), a flat fill with a hairline otherwise — so
 * the two ends of the screen read as one pair. The fade is gone: content scrolling under a panel
 * needs no dissolve, and the dissolve is exactly what looked wrong.
 */
@Composable
internal fun CleanTopBarPanel(
    settings: Settings,
    content: @Composable () -> Unit,
) {
    val darkTheme = LocalDarkMode.current
    val glass = settings.displaySetting.cleanLayoutGlass
    val opacity = settings.displaySetting.cleanLayoutTopOpacity
    val shape = cleanHeaderShape()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (glass) {
                    // The opacity slider now drives the tint; the material's own optics do the
                    // rest. (It used to scale the Haze recipe, which is what made 0% look dead.)
                    Modifier.glassChrome(shape, GlassPlateSpec(tintAlpha = opacity))
                } else {
                    Modifier
                }
            ),
        shape = shape,
        tonalElevation = 0.dp,
        color = if (glass) Color.Transparent else cleanPanelFill(opacity),
        border = if (glass) null else BorderStroke(1.dp, cleanPanelOutline(darkTheme)),
        content = content,
    )
}

/** Touch target and icon size of the clean-layout top bar buttons (regular bar: 48dp / 24dp). */
internal const val CLEAN_TOP_BAR_BUTTON_DP = 40
internal const val CLEAN_TOP_BAR_ICON_DP = 20

/** Lets the clean bar's buttons be [CLEAN_TOP_BAR_BUTTON_DP] instead of the 48dp minimum. */
@Composable
private fun CleanTopBarButtonSize(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalMinimumInteractiveComponentSize provides CLEAN_TOP_BAR_BUTTON_DP.dp,
        content = content,
    )
}
