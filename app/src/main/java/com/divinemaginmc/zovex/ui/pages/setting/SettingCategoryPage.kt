package com.divinemaginmc.zovex.ui.pages.setting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.divinemaginmc.hugeicons.HugeIcons
import com.divinemaginmc.hugeicons.stroke.AiMagic
import com.divinemaginmc.hugeicons.stroke.Bookshelf01
import com.divinemaginmc.hugeicons.stroke.Brain02
import com.divinemaginmc.hugeicons.stroke.Clock02
import com.divinemaginmc.hugeicons.stroke.ComputerTerminal01
import com.divinemaginmc.hugeicons.stroke.Connect
import com.divinemaginmc.hugeicons.stroke.Console
import com.divinemaginmc.hugeicons.stroke.CursorPointer01
import com.divinemaginmc.hugeicons.stroke.Database02
import com.divinemaginmc.hugeicons.stroke.Earth
import com.divinemaginmc.hugeicons.stroke.GlobalSearch
import com.divinemaginmc.hugeicons.stroke.ImageUpload
import com.divinemaginmc.hugeicons.stroke.Internet
import com.divinemaginmc.hugeicons.stroke.Link01
import com.divinemaginmc.hugeicons.stroke.Lock
import com.divinemaginmc.hugeicons.stroke.LookTop
import com.divinemaginmc.hugeicons.stroke.McpServer
import com.divinemaginmc.hugeicons.stroke.Megaphone01
import com.divinemaginmc.hugeicons.stroke.Message01
import com.divinemaginmc.hugeicons.stroke.Notification01
import com.divinemaginmc.hugeicons.stroke.Package
import com.divinemaginmc.hugeicons.stroke.Robot01
import com.divinemaginmc.hugeicons.stroke.ServerStack01
import com.divinemaginmc.hugeicons.stroke.Shield01
import com.divinemaginmc.hugeicons.stroke.SmartPhone01
import com.divinemaginmc.hugeicons.stroke.Sun01
import com.divinemaginmc.hugeicons.stroke.Telegram
import com.divinemaginmc.hugeicons.stroke.Tick01
import com.divinemaginmc.hugeicons.stroke.View
import com.divinemaginmc.hugeicons.stroke.Wrench01
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.data.files.FilesManager
import com.divinemaginmc.zovex.ui.components.nav.BackButton
import com.divinemaginmc.zovex.ui.components.ui.CardGroup
import com.divinemaginmc.zovex.ui.context.LocalNavController
import com.divinemaginmc.zovex.ui.theme.CustomColors
import com.divinemaginmc.zovex.utils.plus
import org.koin.compose.koinInject

/**
 * One settings category: the rows that used to sit under a hub section header, now on
 * their own page behind the hub's category row. Rows and routes come from the same
 * [settingsHubItems] catalog the search index uses, so the two cannot drift.
 */
@Composable
fun SettingCategoryPage(sectionId: SettingsHubSectionId) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val navController = LocalNavController.current
    val section = settingsHubSections().first { it.id == sectionId }
    val filesManager: FilesManager = koinInject()

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(text = stringResource(section.titleRes))
                },
                navigationIcon = {
                    BackButton()
                },
                scrollBehavior = scrollBehavior,
                colors = CustomColors.topBarColors
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = CustomColors.topBarColors.containerColor
    ) { innerPadding ->
        // Files row needs live storage stats; only loaded when this section shows it.
        val needsStorage = section.items.contains(SettingsHubItemId.FILES)
        val storageState by produceState(-1 to 0L, needsStorage) {
            if (needsStorage) {
                value = filesManager.countChatFiles()
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = innerPadding + PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item("rows") {
                CardGroup(
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    section.items.forEach { itemId ->
                        val def = settingsHubItems.getValue(itemId)
                        val copy = def.copy
                        val route = def.route ?: return@forEach
                        val icon = hubItemIcon(itemId)
                        item(
                            onClick = { navController.navigate(route) },
                            leadingContent = { Icon(icon, null) },
                            supportingContent = {
                                when (itemId) {
                                    SettingsHubItemId.FILES -> {
                                        if (storageState.first == -1) {
                                            Text(stringResource(R.string.calculating))
                                        } else {
                                            Text(
                                                stringResource(
                                                    R.string.setting_page_chat_storage_desc,
                                                    storageState.first,
                                                    storageState.second / 1024 / 1024.0
                                                )
                                            )
                                        }
                                    }
                                    else -> copy.descriptionRes?.let { Text(stringResource(it)) }
                                }
                            },
                            headlineContent = { Text(stringResource(copy.titleRes)) },
                        )
                    }
                }
            }
        }
    }
}

private fun hubItemIcon(id: SettingsHubItemId): ImageVector = when (id) {
    SettingsHubItemId.THEME -> HugeIcons.Sun01
    SettingsHubItemId.UI -> HugeIcons.View
    SettingsHubItemId.GENERAL -> HugeIcons.CursorPointer01
    SettingsHubItemId.NOTIF_PREFS -> HugeIcons.Notification01
    SettingsHubItemId.MODELS -> HugeIcons.AiMagic
    SettingsHubItemId.PROVIDERS -> HugeIcons.Brain02
    SettingsHubItemId.SEARCH -> HugeIcons.GlobalSearch
    SettingsHubItemId.SPEECH -> HugeIcons.Megaphone01
    SettingsHubItemId.NETWORK -> HugeIcons.Internet
    SettingsHubItemId.ASSISTANT -> HugeIcons.LookTop
    SettingsHubItemId.EXTENSIONS -> HugeIcons.Package
    SettingsHubItemId.SUB_AGENTS -> HugeIcons.Robot01
    SettingsHubItemId.MCP -> HugeIcons.McpServer
    SettingsHubItemId.WORKFLOWS -> HugeIcons.Connect
    SettingsHubItemId.SCHEDULED -> HugeIcons.Clock02
    SettingsHubItemId.TOOL_APPROVALS -> HugeIcons.Tick01
    SettingsHubItemId.ACCESSIBILITY -> HugeIcons.SmartPhone01
    SettingsHubItemId.FLOATING_BALL -> HugeIcons.Message01
    SettingsHubItemId.NOTIF_ACCESS -> HugeIcons.Notification01
    SettingsHubItemId.PERMISSIONS -> HugeIcons.Shield01
    SettingsHubItemId.SHIZUKU -> HugeIcons.Console
    SettingsHubItemId.TERMUX -> HugeIcons.ComputerTerminal01
    SettingsHubItemId.SSH -> HugeIcons.Link01
    SettingsHubItemId.SECRETS -> HugeIcons.Lock
    SettingsHubItemId.WEB -> HugeIcons.ServerStack01
    SettingsHubItemId.TELEGRAM -> HugeIcons.Telegram
    SettingsHubItemId.BROWSER -> HugeIcons.Earth
    SettingsHubItemId.BACKUP -> HugeIcons.Database02
    SettingsHubItemId.FILES -> HugeIcons.ImageUpload
    SettingsHubItemId.DOCTOR -> HugeIcons.Wrench01
    SettingsHubItemId.LOGS -> HugeIcons.Bookshelf01
    SettingsHubItemId.ABOUT -> HugeIcons.Wrench01
}
