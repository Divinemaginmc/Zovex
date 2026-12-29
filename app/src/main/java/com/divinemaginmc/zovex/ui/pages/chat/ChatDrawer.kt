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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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

    // 昵称编辑状态
    val nicknameEditState = useEditState<String> { newNickname ->
        vm.updateSettings(
            settings.copy(
                displaySetting = settings.displaySetting.copy(
                    userNickname = newNickname
                )
            )
        )
    }

    // 移动对话状态
    var conversationToMove by remember { mutableStateOf<Conversation?>(null) }
    val bottomSheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)

    // 文件夹相关状态
    var showMoveToFolderSheet by remember { mutableStateOf(false) }
    var conversationToMoveFolder by remember { mutableStateOf<Conversation?>(null) }
    val folderSheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    // 多选：长按菜单进入；底部栏批量移动到已有文件夹，或新建文件夹后直接移入。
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
    // 大屏永久抽屉没有外层「关闭抽屉」返回键，这里直接退出多选。
    // 手机上 ChatPage 的返回键注册更晚，会改走 drawerVm.requestExitMultiSelect()。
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
    // 与顶部标题点击共享，见 ChatDrawerVM.conversationToRename
    val conversationToRename by drawerVm.conversationToRename.collectAsStateWithLifecycle()

    var bottomBarHeightPx by remember { mutableStateOf(0) }
    val bottomBarHeight = with(LocalDensity.current) { bottomBarHeightPx.toDp() }
    // 上方功能区固定悬浮在顶部，对话列表从其下方滚过；用实测高度给列表留出顶部空间。
    var topAreaHeightPx by remember { mutableStateOf(0) }
    val topAreaHeight = with(LocalDensity.current) { topAreaHeightPx.toDp() }

    // 整块抽屉做成磨砂：面板半透明，背后的聊天页被均匀虚化；上下的通透玻璃卡片与它拉开层次。
    val drawerShape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
    // 聊天页显示照片壁纸时（API 31+），抽屉里的卡片改成磨砂：模糊背后的页面再叠一层半透明色，
    // 不再是不透明白块。没有壁纸或系统不支持模糊时保持原样。
    val drawerAssistant = settings.getCurrentAssistant()
    // 叠色比全局磨砂更淡（见 DrawerFrost.kt），卡片与面板融为一体，靠细描边区分。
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

    // 顶部：应用名大字 + 四个常用入口；下面一列 ChatGPT 式图标行。
    val drawerChrome: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Zovex",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { navController.navigate(Screen.MessageSearch) }) {
                    Icon(HugeIcons.Search01, stringResource(R.string.chat_page_search_chats))
                }
                IconButton(onClick = { navController.navigate(Screen.Favorite) }) {
                    Icon(HugeIcons.InLove, stringResource(R.string.favorite_page_title))
                }
                IconButton(onClick = { navController.navigate(Screen.Stats) }) {
                    Icon(HugeIcons.ChartColumn, stringResource(R.string.chat_drawer_statistics))
                }
                IconButton(onClick = { navController.navigate(Screen.History) }) {
                    Icon(HugeIcons.TransactionHistory, stringResource(R.string.chat_page_history))
                }
            }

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

    // 上方功能区：固定悬浮在抽屉顶部；对话列表从其下方滚过并渐隐。
    val drawerTopArea: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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
        // 列表铺满整块，从上下玻璃卡片下方滚过；上方功能区固定悬浮，底部功能区浮在列表之上。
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

            // 上方功能区：固定悬浮在抽屉顶部，对话列表从其下方滚过时被玻璃折射虚化。
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .onSizeChanged { topAreaHeightPx = it.height },
            ) {
                drawerTopArea()
            }

            // 底部功能区：固定悬浮，边距与顶部对称，并避让系统手势导航条。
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
                    // 底部：新聊天胶囊 + 用户胶囊（头像可换，点名字改名，整块进设置）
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

    // 昵称编辑对话框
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

    // 移动到文件夹 Bottom Sheet（单条或批量）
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

                // 移出文件夹（未归类）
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

    // 新建文件夹对话框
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

    // 重命名会话对话框（顶部标题点击与本抽屉的 Rename 菜单项共享同一个目标状态）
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

    // 批量删除确认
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
                // 胶囊路径下没有外层卡片，多选栏自己带一层底板，免得按钮直接压在壁纸上。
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
            // 三个动作等宽排一行，字号降到 labelMedium，窄抽屉里也能放下完整文案。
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
 * 抽屉控件胶囊。
 *
 * 抽屉的功能区不再是一张盖住列表的卡片：身份、入口、文件夹、底部动作都是这种小胶囊，
 * 直接落在磨砂面板上。形状只在这里定义一次，两种路径之外的控件都从这里取。
 */
private val DrawerCapsuleShape = RoundedCornerShape(percent = 50)

/** 胶囊底色。比面板亮一档，但不加描边和阴影——它不该再读成一张卡。 */
@Composable
private fun drawerCapsuleColor(): Color = MaterialTheme.colorScheme.surfaceContainerHighest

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
                .padding(horizontal = 10.dp, vertical = 10.dp),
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


/**
 * 让列表在顶部/底部控件所在的那一段淡出。
 *
 * 卡片被拿掉以后，滚过去的文字会直接穿过胶囊之间的缝隙。这里用 DstIn 只擦列表自己的像素，
 * 所以不需要知道背后是纯色面板还是照片壁纸；换成一层渐变色盖上去，浅色主题下又会变成
 * 之前在聊天页顶部见过的那种白雾。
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
