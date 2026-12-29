package com.divinemaginmc.zovex.ui.pages.setting

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.divinemaginmc.hugeicons.HugeIcons
import com.divinemaginmc.hugeicons.stroke.Tick02
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.ui.components.nav.BackButton
import com.divinemaginmc.zovex.ui.components.ui.CardGroup
import com.divinemaginmc.zovex.ui.theme.LocalDarkMode
import com.divinemaginmc.zovex.ui.theme.ZovexAppearances
import com.divinemaginmc.zovex.ui.theme.ZovexAppearance
import com.divinemaginmc.zovex.ui.theme.CustomColors
import com.divinemaginmc.zovex.utils.plus
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.glassEffect
import org.koin.androidx.compose.koinViewModel

/**
 * Appearance, rebuilt around the material.
 *
 * The old page was a grid of seven pastel palettes plus an editor that generated a Material You
 * scheme from a colour picker — two ways to repaint every surface in the app, which under Liquid
 * Glass is exactly the wrong lever. What is left is the one thing the material actually reacts to:
 * the accent it is lit with. Each row previews its accent *as glass*, the same `Glass.Regular.tint`
 * the bars and plates use, so the swatch is the real thing rather than a colour chip.
 */
@Composable
fun SettingThemePage(vm: SettingVM = koinViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.setting_appearance_title)) },
                navigationIcon = { BackButton() },
                scrollBehavior = scrollBehavior,
                colors = CustomColors.topBarColors,
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = CustomColors.topBarColors.containerColor,
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding + PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                CardGroup(modifier = Modifier.padding(horizontal = 8.dp)) {
                    ZovexAppearances.forEach { appearance ->
                        item(
                            onClick = {
                                if (settings.themeId != appearance.id) {
                                    vm.updateSettings(settings.copy(themeId = appearance.id))
                                }
                            },
                            headlineContent = { Text(stringResource(appearance.labelRes)) },
                            supportingContent = {
                                Text(
                                    if (settings.themeId == appearance.id) {
                                        stringResource(R.string.setting_appearance_selected)
                                    } else {
                                        stringResource(R.string.setting_appearance_tap_to_use)
                                    }
                                )
                            },
                            leadingContent = { AccentSwatch(appearance) },
                            trailingContent = if (settings.themeId == appearance.id) {
                                {
                                    Icon(
                                        imageVector = HugeIcons.Tick02,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
            item {
                CardGroup(modifier = Modifier.padding(horizontal = 8.dp)) {
                    item(
                        headlineContent = { Text(stringResource(R.string.setting_appearance_glass_title)) },
                        supportingContent = {
                            Text(
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    stringResource(R.string.setting_appearance_glass_desc)
                                } else {
                                    // Below 13 the library draws a flat tinted surface in the
                                    // shape instead of refracting. Say so rather than implying
                                    // the phone is broken.
                                    stringResource(R.string.setting_appearance_glass_unsupported)
                                }
                            )
                        },
                    )
                }
            }
        }
    }
}

/** The accent, drawn as the material: a small glass disc lit by it. */
@Composable
private fun AccentSwatch(appearance: ZovexAppearance) {
    val accent = if (LocalDarkMode.current) appearance.accent else appearance.accentLight
    Box(
        modifier = Modifier
            .size(32.dp)
            .glassEffect(Glass.Regular.tint(accent.copy(alpha = 0.85f)), CircleShape),
        contentAlignment = Alignment.Center,
    ) { }
}
