package com.divinemaginmc.zovex.ui.pages.projects

import android.widget.Toast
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.divinemaginmc.hugeicons.HugeIcons
import com.divinemaginmc.hugeicons.stroke.Add01
import com.divinemaginmc.hugeicons.stroke.Delete01
import com.divinemaginmc.hugeicons.stroke.Folder01
import com.divinemaginmc.hugeicons.stroke.Message01
import com.divinemaginmc.hugeicons.stroke.MoreVertical
import com.divinemaginmc.hugeicons.stroke.PencilEdit01
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.data.model.Folder
import com.divinemaginmc.zovex.data.repository.FolderRepository
import com.divinemaginmc.zovex.ui.components.nav.BackButton
import com.divinemaginmc.zovex.ui.components.ui.AppDropdownMenu
import com.divinemaginmc.zovex.ui.components.ui.AppMenuEntry
import com.divinemaginmc.zovex.ui.context.LocalNavController
import com.divinemaginmc.zovex.ui.pages.chat.ChatDrawerVM
import com.divinemaginmc.zovex.ui.pages.chat.FolderDeleteOutcome
import com.divinemaginmc.zovex.ui.theme.CustomColors
import com.divinemaginmc.zovex.utils.navigateToChatPage
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/**
 * Projects — the drawer's folder list as its own page, ChatGPT-style. The ChatDrawerVM is
 * activity-scoped (the drawer shares this exact instance), so selecting a project here
 * filters the drawer's history list, and create/rename/delete go through the same paths
 * the drawer used to own.
 */
@Composable
fun ProjectsPage(drawerVm: ChatDrawerVM = koinViewModel()) {
    val navController = LocalNavController.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val folderRepo: FolderRepository = koinInject()

    val folders by drawerVm.folders.collectAsStateWithLifecycle()
    val archiveFolderId by drawerVm.archiveFolderId.collectAsStateWithLifecycle()
    val protectedFolderId by drawerVm.protectedFolderId.collectAsStateWithLifecycle()

    // Per-project chat counts, refreshed whenever the folder list changes.
    val counts = remember { mutableStateMapOf<Folder, Int>() }
    LaunchedEffect(folders) {
        counts.clear()
        folders.forEach { folder ->
            counts[folder] = folderRepo.countConversations(folder.id)
        }
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var folderToRename by remember { mutableStateOf<Folder?>(null) }
    var folderToDelete by remember { mutableStateOf<Folder?>(null) }

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(stringResource(R.string.projects_page_title))
                },
                navigationIcon = {
                    BackButton()
                },
                actions = {
                    IconButton(onClick = { showCreateDialog = true }) {
                        Icon(HugeIcons.Add01, stringResource(R.string.projects_new))
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = CustomColors.topBarColors,
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = CustomColors.topBarColors.containerColor,
    ) { innerPadding ->
        if (folders.isEmpty()) {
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
                        HugeIcons.Folder01,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(16.dp)
                            .size(28.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.projects_empty_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(R.string.projects_empty_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 32.dp),
                )
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onPrimary,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Text(stringResource(R.string.projects_new))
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
                item(key = "all") {
                    ProjectRow(
                        label = stringResource(R.string.chat_page_folder_default),
                        count = null,
                        icon = HugeIcons.Message01,
                        onClick = {
                            drawerVm.selectFolder(null)
                            navigateToChatPage(navController)
                        },
                    )
                }
                items(folders.size, key = { folders[it].id.toString() }) { index ->
                    val folder = folders[index]
                    ProjectRow(
                        label = folder.name,
                        count = counts[folder],
                        icon = HugeIcons.Folder01,
                        onClick = {
                            drawerVm.selectFolder(folder.id)
                            navigateToChatPage(navController)
                        },
                        trailing = {
                            var menuExpanded by remember { mutableStateOf(false) }
                            Box {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(HugeIcons.MoreVertical, null)
                                }
                                AppDropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                    items = buildList {
                                        add(
                                            AppMenuEntry(
                                                text = stringResource(R.string.chat_page_rename),
                                                icon = HugeIcons.PencilEdit01,
                                                onClick = { folderToRename = folder },
                                            )
                                        )
                                        if (folder.id != protectedFolderId) {
                                            add(
                                                AppMenuEntry(
                                                    text = stringResource(R.string.chat_page_delete),
                                                    icon = HugeIcons.Delete01,
                                                    onClick = { folderToDelete = folder },
                                                )
                                            )
                                        }
                                    },
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        FolderNameDialog(
            title = stringResource(R.string.projects_new),
            initialName = "",
            showArchiveSwitch = false,
            archive = false,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, archive ->
                drawerVm.createFolder(name, archive)
                showCreateDialog = false
            },
        )
    }

    folderToRename?.let { folder ->
        FolderNameDialog(
            title = stringResource(R.string.chat_page_rename_folder),
            initialName = folder.name,
            showArchiveSwitch = true,
            archive = archiveFolderId == folder.id,
            onDismiss = { folderToRename = null },
            onConfirm = { name, archive ->
                drawerVm.renameFolder(folder.id, name, archive)
                folderToRename = null
            },
        )
    }

    folderToDelete?.let { folder ->
        AlertDialog(
            onDismissRequest = { folderToDelete = null },
            title = { Text(stringResource(R.string.chat_page_delete_folder)) },
            text = { Text(stringResource(R.string.chat_page_delete_folder_confirm, folder.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            when (drawerVm.deleteFolder(folder.id)) {
                                FolderDeleteOutcome.Deleted -> folderToDelete = null
                                FolderDeleteOutcome.Generating ->
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.chat_page_delete_folder_generating),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                FolderDeleteOutcome.Protected ->
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.chat_page_delete_folder_protected),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                            }
                        }
                    }
                ) { Text(stringResource(R.string.chat_page_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { folderToDelete = null }) {
                    Text(stringResource(R.string.chat_page_cancel))
                }
            },
        )
    }
}

@Composable
private fun ProjectRow(
    label: String,
    count: Int?,
    icon: ImageVector,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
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
            Icon(icon, contentDescription = null)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (count != null) {
                    Text(
                        text = stringResource(R.string.projects_count, count),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            trailing?.invoke()
        }
    }
}

@Composable
private fun FolderNameDialog(
    title: String,
    initialName: String,
    showArchiveSwitch: Boolean,
    archive: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var isArchive by remember { mutableStateOf(archive) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.chat_page_folder_name)) },
                )
                if (showArchiveSwitch) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.chat_page_folder_purpose_sub_agent),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = isArchive, onCheckedChange = { isArchive = it })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim(), isArchive) },
                enabled = name.isNotBlank(),
            ) { Text(stringResource(R.string.chat_page_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.chat_page_cancel))
            }
        },
    )
}
