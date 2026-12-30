package com.divinemaginmc.zovex.ui.pages.setting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.divinemaginmc.hugeicons.HugeIcons
import com.divinemaginmc.hugeicons.stroke.Alert01
import com.divinemaginmc.hugeicons.stroke.ArrowRight01
import com.divinemaginmc.hugeicons.stroke.AiMagic
import com.divinemaginmc.hugeicons.stroke.Connect
import com.divinemaginmc.hugeicons.stroke.Database02
import com.divinemaginmc.hugeicons.stroke.Developer
import com.divinemaginmc.hugeicons.stroke.LookTop
import com.divinemaginmc.hugeicons.stroke.SmartPhone01
import com.divinemaginmc.hugeicons.stroke.Search01
import com.divinemaginmc.hugeicons.stroke.Sun01
import com.divinemaginmc.hugeicons.stroke.Wrench01
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.Screen
import com.divinemaginmc.zovex.data.datastore.isNotConfigured
import com.divinemaginmc.zovex.ui.components.nav.BackButton
import com.divinemaginmc.zovex.ui.components.ui.CardGroup
import com.divinemaginmc.zovex.ui.context.LocalNavController
import com.divinemaginmc.zovex.ui.context.Navigator
import com.divinemaginmc.zovex.ui.theme.CustomColors
import com.divinemaginmc.zovex.utils.plus
import org.koin.androidx.compose.koinViewModel

/**
 * The settings home, ChatGPT-style: a short list of categories, each drilling into a
 * [SettingCategoryPage] that holds the actual rows. Grouping and routes come from
 * [settingsHubSections]; the search index derives from the same catalog.
 */
@Composable
fun SettingPage(vm: SettingVM = koinViewModel()) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val navController = LocalNavController.current
    val settings by vm.settings.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(text = stringResource(R.string.settings))
                },
                navigationIcon = {
                    BackButton()
                },
                actions = {
                    // Clean circular container matching the back button, so the search glyph sits
                    // in one consistent tinted disc instead of floating (and reading as overlapping
                    // the badge behind it).
                    FilledTonalIconButton(
                        onClick = {
                            navController.navigate(Screen.SettingsSearch)
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = CustomColors.listItemColors.containerColor,
                        ),
                    ) {
                        // Clean single magnifier glyph; GlobalSearch layered a globe behind it and
                        // rendered as two overlapping icons in the disc.
                        Icon(HugeIcons.Search01, stringResource(R.string.accessibility_search))
                    }
                    if (settings.developerMode) {
                        FilledTonalIconButton(
                            onClick = {
                                navController.navigate(Screen.Developer)
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = CustomColors.listItemColors.containerColor,
                            ),
                        ) {
                            Icon(HugeIcons.Developer, stringResource(R.string.accessibility_developer_options))
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = CustomColors.topBarColors
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        val sections = remember { settingsHubSections() }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = innerPadding + PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (settings.isNotConfigured()) {
                item {
                    ProviderConfigWarningCard(navController)
                }
            }

            item("categories") {
                CardGroup(
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    sections.forEach { section ->
                        item(
                            onClick = {
                                navController.navigate(
                                    Screen.SettingCategory(sectionId = section.id.name)
                                )
                            },
                            leadingContent = { Icon(categoryIcon(section.id), null) },
                            supportingContent = {
                                Text(stringResource(categoryDescription(section.id)))
                            },
                            trailingContent = {
                                Icon(HugeIcons.ArrowRight01, null)
                            },
                            headlineContent = { Text(stringResource(section.titleRes)) },
                        )
                    }
                }
            }
        }
    }
}

private fun categoryIcon(id: SettingsHubSectionId): ImageVector = when (id) {
    SettingsHubSectionId.APPEARANCE -> HugeIcons.Sun01
    SettingsHubSectionId.MODELS -> HugeIcons.AiMagic
    SettingsHubSectionId.ASSISTANT -> HugeIcons.LookTop
    SettingsHubSectionId.DEVICE -> HugeIcons.SmartPhone01
    SettingsHubSectionId.CONNECTIONS -> HugeIcons.Connect
    SettingsHubSectionId.DATA -> HugeIcons.Database02
    SettingsHubSectionId.ABOUT -> HugeIcons.Wrench01
}

private fun categoryDescription(id: SettingsHubSectionId): Int = when (id) {
    SettingsHubSectionId.APPEARANCE -> R.string.setting_page_cat_appearance_desc
    SettingsHubSectionId.MODELS -> R.string.setting_page_cat_models_desc
    SettingsHubSectionId.ASSISTANT -> R.string.setting_page_cat_assistant_desc
    SettingsHubSectionId.DEVICE -> R.string.setting_page_cat_device_desc
    SettingsHubSectionId.CONNECTIONS -> R.string.setting_page_cat_connections_desc
    SettingsHubSectionId.DATA -> R.string.setting_page_cat_data_desc
    SettingsHubSectionId.ABOUT -> R.string.setting_page_cat_about_desc
}

@Composable
private fun ProviderConfigWarningCard(navController: Navigator) {
    Card(
        modifier = Modifier.padding(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            ListItem(
                supportingContent = {
                    Text(stringResource(R.string.setting_page_config_api_desc))
                },
                leadingContent = {
                    Icon(HugeIcons.Alert01, null)
                },
                colors = ListItemDefaults.colors(
                    containerColor = Color.Transparent
                )
            ) {
                Text(stringResource(R.string.setting_page_config_api_title))
            }

            TextButton(
                onClick = {
                    navController.navigate(Screen.SettingProvider)
                }
            ) {
                Text(stringResource(R.string.setting_page_config))
            }
        }
    }
}
