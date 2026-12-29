package com.divinemaginmc.zovex.ui.pages.miniapps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import com.divinemaginmc.hugeicons.stroke.Cancel01
import com.divinemaginmc.hugeicons.stroke.Clock02
import com.divinemaginmc.hugeicons.stroke.Delete01
import com.divinemaginmc.hugeicons.stroke.Tick01
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.data.model.Conversation
import com.divinemaginmc.zovex.data.model.MiniApp
import com.divinemaginmc.zovex.data.model.MiniAppAction
import com.divinemaginmc.zovex.data.model.MiniAppRun
import com.divinemaginmc.zovex.data.model.miniAppActionLog
import com.divinemaginmc.zovex.service.ChatService
import com.divinemaginmc.zovex.ui.components.nav.BackButton
import com.divinemaginmc.zovex.ui.context.LocalNavController
import com.divinemaginmc.zovex.ui.theme.CustomColors
import com.divinemaginmc.zovex.utils.navigateToChatPage
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.uuid.Uuid

private val RUN_TIME_FORMAT = DateTimeFormatter.ofPattern("MMM d, HH:mm")

private fun formatRunTime(startedAtMs: Long): String =
    RUN_TIME_FORMAT.format(Instant.ofEpochMilli(startedAtMs).atZone(ZoneId.systemDefault()))

/**
 * One mini app's cockpit: edit the saved configuration, run it, watch the action log
 * stream in, then rate the run 1..10. The id parameter is "new" when creating.
 */
@Composable
fun MiniAppDetailPage(id: String, vm: MiniAppVM = koinViewModel()) {
    val navController = LocalNavController.current
    val chatService: ChatService = koinInject()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val settings by vm.settings.collectAsStateWithLifecycle()

    val parsedId = id.takeIf { it != "new" }?.let {
        runCatching { Uuid.parse(it) }.getOrNull()
    }
    val app = parsedId?.let { parsed -> settings.miniApps.firstOrNull { it.id == parsed } }
    val isNew = app == null

    var name by remember(app?.id) { mutableStateOf(app?.name ?: "") }
    var instruction by remember(app?.id) { mutableStateOf(app?.instruction ?: "") }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val runs = settings.miniAppRuns
        .filter { it.miniAppId == app?.id }
        .sortedByDescending { it.startedAtMs }
    val activeRun by vm.activeRun.collectAsStateWithLifecycle()
    val runForThisApp = activeRun?.takeIf { it.miniAppId == app?.id }

    // Live observation of the active run: conversation stream (for the action log) and
    // processing status (for "running" + the finish edge that triggers the rating sheet).
    val runConversationId = runForThisApp?.conversationId
    val liveConversation: Conversation? by produceState<Conversation?>(
        initialValue = null,
        key1 = runConversationId,
    ) {
        val convId = runConversationId ?: return@produceState
        chatService.getConversationFlow(convId).collect { value = it }
    }
    val processingStatus: String? by produceState<String?>(
        initialValue = null,
        key1 = runConversationId,
    ) {
        val convId = runConversationId ?: return@produceState
        chatService.getProcessingStatusFlow(convId).collect { value = it }
    }

    var rateForRun by remember { mutableStateOf<MiniAppRun?>(null) }
    var previousStatus by remember { mutableStateOf<String?>(null) }

    // Finish edge: status goes non-null -> null while a run is active. Fire the rating
    // sheet once and stamp the run finished.
    LaunchedEffect(processingStatus, runForThisApp?.id) {
        val run = runForThisApp
        if (run != null && previousStatus != null && processingStatus == null) {
            vm.markRunFinished(run.id)
            rateForRun = run
        }
        previousStatus = processingStatus
    }

    val actionLog: List<MiniAppAction> = remember(liveConversation) {
        liveConversation?.let { miniAppActionLog(it.currentMessages) } ?: emptyList()
    }
    val isRunning = runForThisApp != null && processingStatus != null

    var openRun by remember { mutableStateOf<MiniAppRun?>(null) }

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = app?.name?.ifBlank { stringResource(R.string.mini_apps_new) }
                            ?: stringResource(R.string.mini_apps_new)
                    )
                },
                navigationIcon = {
                    BackButton()
                },
                actions = {
                    if (!isNew) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(HugeIcons.Delete01, stringResource(R.string.chat_page_delete))
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = CustomColors.topBarColors,
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = CustomColors.topBarColors.containerColor,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
                start = 16.dp,
                end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // -- Configuration ------------------------------------------------------
            item("config") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.mini_app_name)) },
                    )
                    OutlinedTextField(
                        value = instruction,
                        onValueChange = { instruction = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        label = { Text(stringResource(R.string.mini_app_instruction)) },
                        placeholder = { Text(stringResource(R.string.mini_app_instruction_hint)) },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) {
                        TextButton(
                            onClick = {
                                val toSave = (app ?: MiniApp()).copy(
                                    name = name.trim(),
                                    instruction = instruction.trim(),
                                )
                                vm.saveMiniApp(toSave)
                                if (isNew) {
                                    navController.navigate(
                                        com.divinemaginmc.zovex.Screen.MiniAppDetail(id = toSave.id.toString())
                                    )
                                }
                            },
                            enabled = name.isNotBlank() && instruction.isNotBlank(),
                        ) { Text(stringResource(R.string.chat_page_save)) }
                    }
                }
            }

            if (!isNew) {
                // -- Run ------------------------------------------------------------
                item("run") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { app?.let(vm::startRun) },
                            enabled = !isRunning,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            if (isRunning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.size(8.dp))
                                Text(stringResource(R.string.mini_app_running))
                            } else {
                                Text(stringResource(R.string.mini_app_run))
                            }
                        }

                        if (actionLog.isNotEmpty()) {
                            RunLogCard(
                                title = stringResource(R.string.mini_app_actions),
                                actions = actionLog,
                            )
                        }
                    }
                }

                // -- Run history ----------------------------------------------------
                item("runs-header") {
                    Text(
                        text = stringResource(R.string.mini_app_runs),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (runs.isEmpty()) {
                    item("runs-empty") {
                        Text(
                            text = stringResource(R.string.mini_app_no_runs),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(runs.size, key = { runs[it].id.toString() }) { index ->
                        val run = runs[index]
                        Surface(
                            onClick = { openRun = run },
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = formatRunTime(run.startedAtMs),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }
                                Text(
                                    text = run.rating?.let { stringResource(R.string.mini_app_rating, it) }
                                        ?: stringResource(R.string.mini_app_rate),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (run.rating != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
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

    // -- Rating sheet after a run -------------------------------------------------
    rateForRun?.let { run ->
        RatingDialog(
            onDismiss = { rateForRun = null },
            onRate = { rating ->
                vm.rateRun(run.id, rating)
                rateForRun = null
            },
        )
    }

    // -- Run detail: saved log + rate + transcript --------------------------------
    openRun?.let { run ->
        RunDetailDialog(
            run = run,
            vm = vm,
            onDismiss = { openRun = null },
            onOpenTranscript = {
                openRun = null
                navigateToChatPage(navController, run.conversationId)
            },
        )
    }

    // -- Delete -------------------------------------------------------------------
    if (showDeleteDialog && app != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.mini_app_delete_title)) },
            text = { Text(stringResource(R.string.mini_app_delete_confirm, app.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteMiniApp(app.id)
                        showDeleteDialog = false
                        navController.popBackStack()
                    }
                ) { Text(stringResource(R.string.chat_page_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.chat_page_cancel))
                }
            },
        )
    }
}

@Composable
private fun RunLogCard(title: String, actions: List<MiniAppAction>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            actions.takeLast(12).forEach { action ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = when (action.status) {
                            "done" -> HugeIcons.Tick01
                            "denied" -> HugeIcons.Cancel01
                            "interrupted" -> HugeIcons.Cancel01
                            else -> HugeIcons.Clock02
                        },
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = when (action.status) {
                            "done" -> MaterialTheme.colorScheme.primary
                            "denied", "interrupted" -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = action.toolName,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = action.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RatingDialog(
    onDismiss: () -> Unit,
    onRate: (Int) -> Unit,
) {
    var rating by remember { mutableIntStateOf(8) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.mini_app_rate_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = rating.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Slider(
                    value = rating.toFloat(),
                    onValueChange = { rating = it.toInt().coerceIn(1, 10) },
                    valueRange = 1f..10f,
                    steps = 8,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.mini_app_rate_low),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.mini_app_rate_high),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onRate(rating) }) {
                Text(stringResource(R.string.chat_page_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.chat_page_cancel))
            }
        },
    )
}

@Composable
private fun RunDetailDialog(
    run: MiniAppRun,
    vm: MiniAppVM,
    onDismiss: () -> Unit,
    onOpenTranscript: () -> Unit,
) {
    val actions by produceState<List<MiniAppAction>>(emptyList(), run.conversationId) {
        value = vm.loadActionLog(run.conversationId)
    }
    var rating by remember(run.id) { mutableIntStateOf(run.rating ?: 8) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(formatRunTime(run.startedAtMs))
                run.rating?.let {
                    Text(
                        text = stringResource(R.string.mini_app_rating, it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (actions.isEmpty()) {
                    Text(
                        text = stringResource(R.string.mini_app_actions_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        actions.take(20).forEach { action ->
                            Text(
                                text = action.toolName + "  ·  " + action.summary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (actions.size > 20) {
                            Text(
                                text = stringResource(R.string.mini_app_actions_more, actions.size - 20),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (run.rating == null) {
                    Slider(
                        value = rating.toFloat(),
                        onValueChange = { rating = it.toInt().coerceIn(1, 10) },
                        valueRange = 1f..10f,
                        steps = 8,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.mini_app_rate_low),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.mini_app_rate_high),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (run.rating == null) {
                TextButton(
                    onClick = {
                        vm.rateRun(run.id, rating)
                        onDismiss()
                    }
                ) { Text(stringResource(R.string.mini_app_rate)) }
            } else {
                TextButton(onClick = onOpenTranscript) {
                    Text(stringResource(R.string.mini_app_open_transcript))
                }
            }
        },
        dismissButton = {
            if (run.rating != null) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.chat_page_cancel))
                }
            }
        },
    )
}
