package com.divinemaginmc.zovex.ui.pages.miniapps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.divinemaginmc.hugeicons.HugeIcons
import com.divinemaginmc.hugeicons.stroke.Add01
import com.divinemaginmc.hugeicons.stroke.Delete01
import com.divinemaginmc.hugeicons.stroke.MoreVertical
import com.divinemaginmc.hugeicons.stroke.PencilEdit01
import com.divinemaginmc.hugeicons.stroke.Robot01
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.Screen
import com.divinemaginmc.zovex.data.model.MiniApp
import com.divinemaginmc.zovex.data.model.MiniAppRun
import com.divinemaginmc.zovex.ui.components.nav.BackButton
import com.divinemaginmc.zovex.ui.components.ui.AppDropdownMenu
import com.divinemaginmc.zovex.ui.components.ui.AppMenuEntry
import com.divinemaginmc.zovex.ui.context.LocalNavController
import com.divinemaginmc.zovex.ui.theme.CustomColors
import org.koin.androidx.compose.koinViewModel

/**
 * Mini Apps — saved configurations for agentic actions. One card per mini app: name,
 * instruction preview, average rating and run count. Tap to open the cockpit (edit,
 * run, live log, rating); overflow to edit or delete from here.
 */
@Composable
fun MiniAppsPage(vm: MiniAppVM = koinViewModel()) {
    val navController = LocalNavController.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val settings by vm.settings.collectAsStateWithLifecycle()

    var pendingDelete by remember { mutableStateOf<MiniApp?>(null) }

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(stringResource(R.string.mini_apps_page_title))
                },
                navigationIcon = {
                    BackButton()
                },
                actions = {
                    IconButton(
                        onClick = { navController.navigate(Screen.MiniAppDetail(id = "new")) }
                    ) {
                        Icon(HugeIcons.Add01, stringResource(R.string.mini_apps_new))
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = CustomColors.topBarColors,
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = CustomColors.topBarColors.containerColor,
    ) { innerPadding ->
        if (settings.miniApps.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.weight(1f))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Icon(
                        HugeIcons.Robot01,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(16.dp)
                            .size(28.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.mini_apps_empty_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(R.string.mini_apps_empty_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 32.dp),
                )
                Button(
                    onClick = { navController.navigate(Screen.MiniAppDetail(id = "new")) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onPrimary,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Text(stringResource(R.string.mini_apps_new))
                }
                Spacer(modifier = Modifier.weight(1.4f))
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 16.dp,
                    start = 16.dp,
                    end = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(settings.miniApps.size, key = { settings.miniApps[it].id.toString() }) { index ->
                    val app = settings.miniApps[index]
                    MiniAppCard(
                        app = app,
                        runs = settings.miniAppRuns.filter { it.miniAppId == app.id },
                        onClick = { navController.navigate(Screen.MiniAppDetail(id = app.id.toString())) },
                        onEdit = { navController.navigate(Screen.MiniAppDetail(id = app.id.toString())) },
                        onDelete = { pendingDelete = app },
                    )
                }
            }
        }
    }

    pendingDelete?.let { app ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.mini_app_delete_title)) },
            text = { Text(stringResource(R.string.mini_app_delete_confirm, app.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteMiniApp(app.id)
                        pendingDelete = null
                    }
                ) { Text(stringResource(R.string.chat_page_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.chat_page_cancel))
                }
            },
        )
    }
}

@Composable
private fun MiniAppCard(
    app: MiniApp,
    runs: List<MiniAppRun>,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(HugeIcons.Robot01, contentDescription = null)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.name.ifBlank { stringResource(R.string.mini_apps_new) },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = app.instruction,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = ratingSummary(runs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            var menuExpanded by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(HugeIcons.MoreVertical, null)
                }
                AppDropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    items = listOf(
                        AppMenuEntry(
                            text = stringResource(R.string.accessibility_edit_assistant),
                            icon = HugeIcons.PencilEdit01,
                            onClick = onEdit,
                        ),
                        AppMenuEntry(
                            text = stringResource(R.string.chat_page_delete),
                            icon = HugeIcons.Delete01,
                            onClick = onDelete,
                        ),
                    ),
                )
            }
        }
    }
}

@Composable
private fun ratingSummary(runs: List<com.divinemaginmc.zovex.data.model.MiniAppRun>): String {
    val ratings = runs.mapNotNull { it.rating }
    return if (runs.isEmpty()) {
        stringResource(R.string.mini_app_no_runs)
    } else if (ratings.isEmpty()) {
        stringResource(R.string.mini_app_run_count, runs.size) + " · " +
            stringResource(R.string.mini_app_unrated)
    } else {
        val avg = ratings.average()
        stringResource(R.string.mini_app_run_count, runs.size) + " · " +
            stringResource(R.string.mini_app_avg, avg)
    }
}
