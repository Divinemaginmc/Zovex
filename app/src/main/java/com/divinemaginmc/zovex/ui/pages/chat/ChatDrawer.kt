package com.divinemaginmc.zovex.ui.pages.chat

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.divinemaginmc.hugeicons.HugeIcons
import com.divinemaginmc.hugeicons.stroke.Bookshelf01
import com.divinemaginmc.hugeicons.stroke.ChartColumn
import com.divinemaginmc.hugeicons.stroke.Connect
import com.divinemaginmc.hugeicons.stroke.Delete01
import com.divinemaginmc.hugeicons.stroke.FolderAdd
import com.divinemaginmc.hugeicons.stroke.Folder01
import com.divinemaginmc.hugeicons.stroke.Image02
import com.divinemaginmc.hugeicons.stroke.InLove
import com.divinemaginmc.hugeicons.stroke.LanguageCircle
import com.divinemaginmc.hugeicons.stroke.PencilEdit01
import com.divinemaginmc.hugeicons.stroke.Robot01
import com.divinemaginmc.hugeicons.stroke.Search01
import com.divinemaginmc.hugeicons.stroke.Video01
import com.divinemaginmc.hugeicons.stroke.Settings03
import com.divinemaginmc.hugeicons.stroke.TransactionHistory
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.Screen
import com.divinemaginmc.zovex.data.datastore.Settings
import com.divinemaginmc.zovex.data.datastore.getCurrentAssistant
import com.divinemaginmc.zovex.ui.theme.LocalDarkMode
import com.divinemaginmc.zovex.data.model.Conversation
import com.divinemaginmc.zovex.data.model.Folder
import com.divinemaginmc.zovex.data.repository.ConversationRepository
import com.divinemaginmc.zovex.ui.components.ui.UIAvatar
import com.divinemaginmc.zovex.ui.components.ui.GlassPlateSpec
import com.divinemaginmc.zovex.ui.components.ui.glassChrome
import com.divinemaginmc.zovex.ui.components.ui.glassPlate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import com.divinemaginmc.zovex.ui.context.LocalToaster
import com.divinemaginmc.zovex.ui.context.Navigator
import com.dokar.sonner.ToastType
import com.divinemaginmc.zovex.ui.hooks.EditStateContent
import com.divinemaginmc.zovex.ui.hooks.useEditState
import com.divinemaginmc.zovex.utils.navigateToChatPage
import com.divinemaginmc.zovex.utils.toDp
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import kotlin.uuid.Uuid

@Composable
fun ChatDrawerContent(
    navController: Navigator,
    vm: ChatVM,
    settings: Settings,
    current: Conversation,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val toaster = LocalToaster.current
    val repo = koinInject<ConversationRepository>()

    val activity = context as ComponentActivity
    val drawerVm: ChatDrawerVM = koinViewModel(viewModelStoreOwner = activity)

    val conversations = drawerVm.conversations.collectAsLazyPagingItems()
    val folders by drawerVm.folders.collectAsStateWithLifecycle()
    val conversationListState = rememberLazyListState(
        initialFirstVisibleItemIndex = drawerVm.scrollIndex,
        initialFirstVisibleItemScrollOffset = drawerVm.scrollOffset,
    )

    LaunchedEffect(conversationListState) {
        snapshotFlow {
            conversationListState.firstVisibleItemIndex to
                conversationListState.firstVisibleItemScrollOffset
        }
            .distinctUntilChanged()
            .collectLatest { (index, offset) ->
                drawerVm.saveScrollPosition(index, offset)
            }
    }

    val conversationJobs by vm.conversationJobs.collectAsStateWithLifecycle(
        initialValue = emptyMap(),
    )

    // Nickname editing state
    val nicknameEditState = useEditState<String> { newNickname ->
        vm.updateSettings(
            settings.copy(
                displaySetting = settings.displaySetting.copy(
                    userNickname = newNickname
                )
            )
        )
    }

    // Move-conversation state
    var conversationToMove by remember { mutableStateOf<Conversation?>(null) }
    val bottomSheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)

    // Folder state
    var showMoveToFolderSheet by remember { mutableStateOf(false) }
    var conversationToMoveFolder by remember { mutableStateOf<Conversation?>(null) }
    val folderSheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    // Multi-select: entered from the long-press menu; the bottom bar batch-moves into an existing folder or creates one and moves into it.
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<Uuid>()) }
    var batchMove by remember { mutableStateOf(false) }
    var showDeleteSelectedDialog by remember { mutableStateOf(false) }
    fun exitSelection() {
        selectionMode = false
        selectedIds = emptySet()
        batchMove = false
        showDeleteSelectedDialog = false
        drawerVm.setMultiSelectActive(false)
    }
    fun enterSelection(conversation: Conversation) {
        selectionMode = true
        selectedIds = setOf(conversation.id)
        drawerVm.setMultiSelectActive(true)
    }
    fun toggleSelected(conversation: Conversation) {
        selectedIds = if (conversation.id in selectedIds) {
            selectedIds - conversation.id
        } else {
            selectedIds + conversation.id
        }
    }
    // The large-screen permanent drawer has no outer "close drawer" back handler, so exit multi-select here directly.
    // On phones ChatPage registers a later back handler that routes through drawerVm.requestExitMultiSelect().
    BackHandler(enabled = selectionMode) { exitSelection() }
    val exitMultiSelectTick by drawerVm.exitMultiSelectTick.collectAsStateWithLifecycle()
    LaunchedEffect(exitMultiSelectTick) {
        if (exitMultiSelectTick != 0) exitSelection()
    }
    DisposableEffect(Unit) {
        onDispose { drawerVm.setMultiSelectActive(false) }
    }
    LaunchedEffect(settings.assistantId) {
        if (selectionMode) exitSelection()
    }
    // Shared with the top-title tap; see ChatDrawerVM.conversationToRename
    val conversationToRename by drawerVm.conversationToRename.collectAsStateWithLifecycle()

    var bottomBarHeightPx by remember { mutableStateOf(0) }
    val bottomBarHeight = with(LocalDensity.current) { bottomBarHeightPx.toDp() }
    // The top function zone floats fixed at the top and the conversation list scrolls beneath it; use the measured height to pad the list.
    var topAreaHeightPx by remember { mutableStateOf(0) }
    val topAreaHeight = with(LocalDensity.current) { topAreaHeightPx.toDp() }

    // Frost the whole drawer: the panel is translucent and the chat page behind blurs uniformly; the glass cards above/below separate from it in layers.
    val drawerShape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
    // When the chat page shows a photo wallpaper (API 31+), the drawer cards frost too: blur the page behind and stack a translucent tint,
    // no longer opaque white blocks. Without a wallpaper or blur support, keep them as-is.
    val drawerAssistant = settings.getCurrentAssistant()
    // The tint is lighter than the global frost (see DrawerFrost.kt); cards blend with the panel, distinguished by hairline strokes.
    val drawerFrost = drawerGlassPlateSpec(
        photoShown = chatPhotoShown(
            effectiveBackground(
                darkTheme = LocalDarkMode.current,
                background = drawerAssistant.background,
                darkBackground = drawerAssistant.darkBackground,
                lightBackground = drawerAssistant.lightBackground,
                mode = drawerAssistant.backgroundMode,
            ),
            drawerAssistant.useGradientBackground,
        ),
        darkTheme = LocalDarkMode.current,
    )
    val drawerFrostBorder = if (drawerFrost != null) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = DRAWER_GLASS_OUTLINE_ALPHA))
    } else {
        null
    }
    val topBarShape = RoundedCornerShape(20.dp)

    // Top: large app wordmark + four quick entries; below, a column of ChatGPT-style icon rows.
    val drawerChrome: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Zovex",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    // The only handwritten face left in the app: the Zovex title keeps its
                    // signature look while body text, stats and messages use the clean sans.
                    fontFamily = FontFamily.Cursive,
                    modifier = Modifier.weight(1f),
                )
                DrawerTopIconButton(onClick = { navController.navigate(Screen.MessageSearch) }) {
                    Icon(HugeIcons.Search01, stringResource(R.string.chat_page_search_chats))
                }
                DrawerTopIconButton(onClick = { navController.navigate(Screen.Favorite) }) {
                    Icon(HugeIcons.InLove, stringResource(R.string.favorite_page_title))
                }
                DrawerTopIconButton(onClick = { navController.navigate(Screen.Stats) }) {
                    Icon(HugeIcons.ChartColumn, stringResource(R.string.chat_drawer_statistics))
                }
                DrawerTopIconButton(onClick = { navController.navigate(Screen.History) }) {
                    Icon(HugeIcons.TransactionHistory, stringResource(R.string.chat_page_history))
                }
            }

            DrawerGroupLabel(stringResource(R.string.drawer_group_creation))
            DrawerRow(
                icon = HugeIcons.Folder01,
                label = stringResource(R.string.drawer_projects),
                onClick = { navController.navigate(Screen.Projects) },
            )
            DrawerRow(
                icon = HugeIcons.Robot01,
                label = stringResource(R.string.drawer_mini_apps),
                onClick = { navController.navigate(Screen.MiniApps) },
            )
            DrawerRow(
                icon = HugeIcons.Connect,
                label = stringResource(R.string.drawer_workflows),
                onClick = { navController.navigate(Screen.SettingWorkflows) },
            )
            DrawerDivider()
            DrawerGroupLabel(stringResource(R.string.drawer_group_tools))
            DrawerRow(
                icon = HugeIcons.Bookshelf01,
                label = stringResource(R.string.drawer_library),
                onClick = { navController.navigate(Screen.Library) },
            )
            DrawerRow(
                icon = HugeIcons.Image02,
                label = stringResource(R.string.drawer_images),
                onClick = { navController.navigate(Screen.ImageGen) },
            )
            DrawerRow(
                icon = HugeIcons.Video01,
                label = stringResource(R.string.drawer_video),
                onClick = { navController.navigate(Screen.VideoGen) },
            )
            DrawerRow(
                icon = HugeIcons.LanguageCircle,
                label = stringResource(R.string.drawer_translator),
                onClick = { navController.navigate(Screen.Translator) },
            )
        }
    }

    // Top function zone: floats fixed at the drawer's top; the conversation list scrolls beneath it and fades.
    // Opaque surface: the chat page's "New Chat" title + hamburger sit directly behind the drawer's
    // top-left and bleed through the translucent glass — a solid panel clears that bleed while the
    // conversation-list area below keeps its frost.
    val drawerTopArea: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            drawerChrome()
        }
    }

    ModalDrawerSheet(
        modifier = Modifier
            .width(300.dp)
            .clip(drawerShape)
            .glassChrome(drawerShape, GlassPlateSpec(tintAlpha = DRAWER_PANEL_TINT_ALPHA)),
        drawerShape = drawerShape,
        drawerContainerColor = Color.Transparent,
        drawerContentColor = MaterialTheme.colorScheme.onSurface,
        drawerTonalElevation = 0.dp,
    ) {
        // The list fills the whole block and scrolls beneath the glass cards; the top zone floats fixed, the bottom zone floats over the list.
        Box(modifier = Modifier.fillMaxSize()) {
            ConversationList(
                current = current,
                conversations = conversations,
                conversationJobs = conversationJobs.keys,
                listState = conversationListState,
                contentPadding = PaddingValues(top = topAreaHeight + 12.dp, bottom = bottomBarHeight + 12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .drawerFadeEdges(
                        topFade = topAreaHeight,
                        bottomFade = bottomBarHeight,
                    ),
                onClick = {
                    navigateToChatPage(navController, it.id)
                },
                onRename = {
                    drawerVm.requestRenameConversation(it)
                },
                onDelete = {
                    scope.launch {
                        vm.deleteConversation(it).join()
                        conversations.refresh()
                        if (it.id == current.id) {
                            navigateToChatPage(navController)
                        }
                    }
                },
                onPin = {
                    vm.updatePinnedStatus(it)
                },
                onMoveToFolder = {
                    conversationToMoveFolder = it
                    batchMove = false
                    showMoveToFolderSheet = true
                },
                selectionMode = selectionMode,
                selectedIds = selectedIds,
                onToggleSelect = { toggleSelected(it) },
                onEnterSelection = { enterSelection(it) },
            )

            // Top function zone: floats fixed at the drawer's top; the list scrolling beneath is refracted and softened by the glass.
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .onSizeChanged { topAreaHeightPx = it.height },
            ) {
                drawerTopArea()
            }

            // Bottom function zone: floats fixed with margins mirroring the top, avoiding the system gesture bar.
            val drawerBottomContent: @Composable () -> Unit = {
                if (selectionMode) {
                    SelectionActionBar(
                        capsule = true,
                        count = selectedIds.size,
                        onCancel = { exitSelection() },
                        onDelete = {
                            if (selectedIds.isNotEmpty()) showDeleteSelectedDialog = true
                        },
                        onMove = {
                            if (selectedIds.isNotEmpty()) {
                                batchMove = true
                                conversationToMoveFolder = null
                                showMoveToFolderSheet = true
                            }
                        },
                        onCreateAndMove = {
                            if (selectedIds.isNotEmpty()) {
                                batchMove = true
                                showCreateFolderDialog = true
                            }
                        },
                    )
                } else {
                    // Bottom: new-chat capsule + user capsule (swappable avatar, tap name to rename, whole chip opens Settings)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            onClick = { navigateToChatPage(navController) },
                            modifier = Modifier.weight(1f),
                            shape = DrawerCapsuleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            ) {
                                Icon(HugeIcons.PencilEdit01, null, modifier = Modifier.size(16.dp))
                                Text(
                                    text = stringResource(R.string.drawer_new_chat),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                )
                            }
                        }

                        Surface(
                            onClick = { navController.navigate(Screen.Setting) },
                            shape = DrawerCapsuleShape,
                            color = drawerCapsuleColor(),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 8.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                UIAvatar(
                                    name = settings.displaySetting.userNickname.ifBlank { stringResource(R.string.user_default_name) },
                                    value = settings.displaySetting.userAvatar,
                                    onUpdate = { newAvatar ->
                                        vm.updateSettings(
                                            settings.copy(
                                                displaySetting = settings.displaySetting.copy(
                                                    userAvatar = newAvatar
                                                )
                                            )
                                        )
                                    },
                                    modifier = Modifier.size(32.dp),
                                    showEditBadge = false,
                                )
                                Text(
                                    text = settings.displaySetting.userNickname.ifBlank { stringResource(R.string.user_default_name) },
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable(
                                        onClickLabel = stringResource(R.string.accessibility_edit_nickname),
                                    ) {
                                        nicknameEditState.open(settings.displaySetting.userNickname)
                                    },
                                )
                                Icon(
                                    HugeIcons.Settings03,
                                    contentDescription = stringResource(R.string.settings),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .navigationBarsPadding()
                    .onSizeChanged { bottomBarHeightPx = it.height },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    drawerBottomContent()
                }
            }
        }
    }

    // Nickname edit dialog
    nicknameEditState.EditStateContent { nickname, onUpdate ->
        AlertDialog(
            onDismissRequest = {
                nicknameEditState.dismiss()
            },
            title = {
                Text(stringResource(R.string.chat_page_edit_nickname))
            },
            text = {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = onUpdate,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.chat_page_nickname_placeholder)) }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        nicknameEditState.confirm()
                    }
                ) {
                    Text(stringResource(R.string.chat_page_save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        nicknameEditState.dismiss()
                    }
                ) {
                    Text(stringResource(R.string.chat_page_cancel))
                }
            }
        )
    }

    // Move-to-folder bottom sheet (single or batch)
    if (showMoveToFolderSheet) {
        val doMove: (Uuid?) -> Unit = { folderId ->
            val ids = if (batchMove) selectedIds.toList() else listOfNotNull(conversationToMoveFolder?.id)
            if (ids.isNotEmpty()) {
                if (batchMove) {
                    drawerVm.moveConversationsToFolder(ids, folderId)
                } else {
                    drawerVm.moveConversationToFolder(ids.first(), folderId)
                }
                scope.launch {
                    folderSheetState.hide()
                    showMoveToFolderSheet = false
                    conversationToMoveFolder = null
                    if (batchMove) exitSelection()
                    conversations.refresh()
                }
            }
        }
        ModalBottomSheet(
            onDismissRequest = {
                showMoveToFolderSheet = false
                conversationToMoveFolder = null
                batchMove = false
            },
            sheetState = folderSheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.chat_page_move_to_folder),
                    style = MaterialTheme.typography.titleLarge,
                )
                if (batchMove) {
                    Text(
                        text = stringResource(R.string.chat_page_selected_count, selectedIds.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Remove from folder (unassigned)
                Surface(
                    onClick = { doMove(null) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = if (conversationToMoveFolder?.folderId == null) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(HugeIcons.Folder01, null)
                        Text(
                            text = stringResource(R.string.chat_page_remove_from_folder),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(folders) { folder ->
                        val isCurrent = folder.id == conversationToMoveFolder?.folderId
                        Surface(
                            onClick = { doMove(folder.id) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = if (isCurrent) {
                                MaterialTheme.colorScheme.surfaceVariant
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            tonalElevation = if (isCurrent) 2.dp else 0.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(HugeIcons.Folder01, null)
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // New-folder dialog
    if (showCreateFolderDialog) {
        var name by remember { mutableStateOf("") }
        var archive by remember { mutableStateOf(false) }
        var submitting by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = {
                if (submitting) return@AlertDialog
                showCreateFolderDialog = false
                batchMove = false
            },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.chat_page_create_folder))
                    if (batchMove) {
                        Text(
                            text = stringResource(R.string.chat_page_selected_count, selectedIds.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.chat_page_folder_name)) }
                    )
                    // P2-23 (D7) - mark this folder as the assistant's sub-agent archive.
                    // One folder per assistant; an empty one stays deletable.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.chat_page_folder_purpose_sub_agent),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = archive, onCheckedChange = { archive = it })
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (submitting) return@TextButton
                        if (batchMove && selectedIds.isNotEmpty()) {
                            submitting = true
                            val ids = selectedIds.toList()
                            scope.launch {
                                try {
                                    drawerVm.createFolderAndMoveConversations(name, ids, archive).join()
                                    showCreateFolderDialog = false
                                    exitSelection()
                                    conversations.refresh()
                                } finally {
                                    submitting = false
                                }
                            }
                        } else {
                            drawerVm.createFolder(name, archive)
                            showCreateFolderDialog = false
                        }
                    },
                    enabled = name.isNotBlank() && !submitting
                ) { Text(stringResource(R.string.chat_page_save)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (submitting) return@TextButton
                        showCreateFolderDialog = false
                        batchMove = false
                    },
                    enabled = !submitting,
                ) {
                    Text(stringResource(R.string.chat_page_cancel))
                }
            }
        )
    }

    // Rename-conversation dialog (the top-title tap and this drawer's Rename menu item share one target state)
    conversationToRename?.let { conversation ->
        var title by remember(conversation.id) { mutableStateOf(conversation.title) }
        AlertDialog(
            onDismissRequest = { drawerVm.dismissRenameConversation() },
            title = { Text(stringResource(R.string.chat_page_rename_chat)) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    TextButton(
                        onClick = {
                            vm.generateTitle(conversation, true)
                            drawerVm.dismissRenameConversation()
                        }
                    ) {
                        Text(stringResource(R.string.chat_page_regenerate_title))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        drawerVm.renameConversation(conversation.id, title)
                    },
                    enabled = title.isNotBlank()
                ) { Text(stringResource(R.string.chat_page_save)) }
            },
            dismissButton = {
                TextButton(onClick = { drawerVm.dismissRenameConversation() }) {
                    Text(stringResource(R.string.chat_page_cancel))
                }
            }
        )
    }

    // Batch-delete confirmation
    if (showDeleteSelectedDialog) {
        var submitting by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = {
                if (!submitting) showDeleteSelectedDialog = false
            },
            title = { Text(stringResource(R.string.chat_page_delete_selected_title)) },
            text = {
                Text(stringResource(R.string.chat_page_delete_selected_confirm, selectedIds.size))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (submitting || selectedIds.isEmpty()) return@TextButton
                        submitting = true
                        val ids = selectedIds.toList()
                        val deletingCurrent = current.id in ids
                        scope.launch {
                            try {
                                drawerVm.deleteConversations(ids).join()
                                showDeleteSelectedDialog = false
                                exitSelection()
                                conversations.refresh()
                                if (deletingCurrent) navigateToChatPage(navController)
                            } finally {
                                submitting = false
                            }
                        }
                    },
                    enabled = selectedIds.isNotEmpty() && !submitting,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) { Text(stringResource(R.string.chat_page_delete)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { if (!submitting) showDeleteSelectedDialog = false },
                    enabled = !submitting,
                ) { Text(stringResource(R.string.chat_page_cancel)) }
            },
        )
    }

}

@Composable
private fun SelectionActionBar(
    count: Int,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onMove: () -> Unit,
    onCreateAndMove: () -> Unit,
    capsule: Boolean = false,
) {
    val canAct = count > 0
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                // The capsule path has no outer card, so the multi-select bar carries its own backing plate instead of buttons pressing straight onto the wallpaper.
                if (capsule) {
                    Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(drawerCapsuleColor())
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                } else {
                    Modifier
                }
            ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.chat_page_exit_multi_select))
            }
            Text(
                text = stringResource(R.string.chat_page_selected_count, count),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onDelete,
                enabled = canAct,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Icon(HugeIcons.Delete01, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.chat_page_delete),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Three equal-width actions in one row at labelMedium, so the full wording fits even a narrow drawer.
            TextButton(
                onClick = onMove,
                enabled = canAct,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
            ) {
                Icon(HugeIcons.Folder01, null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.chat_page_move_to_folder),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            TextButton(
                onClick = onCreateAndMove,
                enabled = canAct,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
            ) {
                Icon(HugeIcons.FolderAdd, null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.chat_page_create_folder),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

/**
 * Drawer control capsules.
 *
 * The drawer's function zones are no longer one card covering the list: identity, entries, folders and bottom actions are all small capsules
 * sitting directly on the frosted panel. The shape is defined once here; anything outside the two paths takes it from here.
 */
private val DrawerCapsuleShape = RoundedCornerShape(percent = 50)

/** Capsule base color. One step brighter than the panel, but no stroke or shadow — it must not read as a card. */
@Composable
private fun drawerCapsuleColor(): Color = MaterialTheme.colorScheme.surfaceContainerHighest

/**
 * The drawer's top-row quick-entry icon. A 36.dp circular tinted container (matching the chat bar's
 * action buttons) with a capped touch target, so the four entries in the header stay inside the
 * drawer's width with a uniform 8.dp gap instead of overflowing past the right edge.
 */
@Composable
private fun DrawerTopIconButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 36.dp) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                content()
            }
        }
    }
}

/**
 * ChatGPT-style drawer menu row: icon + label, full-width tap target.
 */
@Composable
private fun DrawerRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = label
            },
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Section caption above a group of drawer rows (Creation / Tools). */
@Composable
private fun DrawerGroupLabel(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp),
    )
}

/** 1dp hairline separating the Creation and Tools groups. */
@Composable
private fun DrawerDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.08f)),
    )
}


/**
 * Fade the list across the spans where the top/bottom controls sit.
 *
 * With the cards gone, scrolling text would pass straight through the gaps between capsules. DstIn erases only the list's own pixels,
 * so it never needs to know whether a solid panel or photo wallpaper sits behind. Covering it with a gradient tint instead would become
 * the white haze seen before atop the chat page in light theme.
 */
private fun Modifier.drawerFadeEdges(topFade: Dp, bottomFade: Dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (size.height <= 0f) return@drawWithContent
        val top = topFade.toPx().coerceIn(0f, size.height)
        val bottom = bottomFade.toPx().coerceIn(0f, size.height)
        if (top <= 0f && bottom <= 0f) return@drawWithContent
        val end = (size.height - bottom).coerceIn(top, size.height)
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                top / size.height to Color.White,
                end / size.height to Color.White,
                1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
    }
