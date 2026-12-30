package com.divinemaginmc.zovex.ui.pages.gettingstarted

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.divinemaginmc.hugeicons.HugeIcons
import com.divinemaginmc.hugeicons.stroke.ArrowRight01
import com.divinemaginmc.hugeicons.stroke.Cancel01
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.Screen
import com.divinemaginmc.zovex.data.ai.tools.LocalToolOption
import com.divinemaginmc.zovex.data.datastore.Settings
import com.divinemaginmc.zovex.data.datastore.getCurrentAssistant
import com.divinemaginmc.zovex.data.permissions.PermissionInventory
import com.divinemaginmc.zovex.ui.context.LocalNavController
import com.divinemaginmc.zovex.ui.hooks.readBooleanPreference
import com.divinemaginmc.zovex.ui.hooks.writeBooleanPreference

/** Preference key: once this card has been dismissed (or everything is done), never show it again. */
const val GETTING_STARTED_SEEN_KEY = "getting_started_seen"

enum class GettingStartedStep { Model, Tools, Permissions, Workspace }

/**
 * A model is "configured" when at least one enabled provider carries at least one model.
 * That is exactly what the user sees after pasting an API key: the provider light flips on
 * and its model list stops being empty.
 */
fun Settings.hasConfiguredModel(): Boolean =
    providers.any { it.enabled && it.models.isNotEmpty() }

/**
 * Pure Kotlin so it can be unit-tested on the JVM — the caller supplies [deniedPermissions]
 * from [PermissionInventory] (which needs a Context). False means "still to do".
 */
fun evaluateGettingStartedSteps(settings: Settings, deniedPermissions: Int): Map<GettingStartedStep, Boolean> =
    mapOf(
        GettingStartedStep.Model to settings.hasConfiguredModel(),
        GettingStartedStep.Tools to settings.assistants.any { a ->
            a.localTools.any { it != LocalToolOption.TimeInfo }
        },
        GettingStartedStep.Permissions to (deniedPermissions == 0),
        GettingStartedStep.Workspace to settings.assistants.any { it.workspaceId != null },
    )

/**
 * Setup leftovers, as one glass card inside the conversation instead of a page in front of it.
 *
 * The old first-run guide was a full screen of four numbered steps that appeared *before* the app
 * did anything, gated on "no model configured" — which, with Vexia shipping keyless, was never
 * true. Whatever is left after the welcome now shows up here: it sits over the top of the
 * conversation, lists only the steps that are actually unfinished, and leaves rather than nagging
 * the moment they are done or the user taps it away.
 *
 * Rows are the same four the checklist used, so [evaluateGettingStartedSteps] — and its tests —
 * still describe the whole thing.
 */
@Composable
fun SetupCard(
    settings: Settings,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
) {
    val nav = LocalNavController.current
    val context = LocalContext.current
    var dismissed by remember(settings) {
        mutableStateOf(
            runCatching { context.readBooleanPreference(GETTING_STARTED_SEEN_KEY, false) }
                .getOrDefault(false)
        )
    }

    val pendingServicePermissions = remember(settings, context) {
        runCatching {
            PermissionInventory.build(context).count { row ->
                row.group == PermissionInventory.Group.ServicesAndIntegrations &&
                    row.status == PermissionInventory.Status.DENIED
            }
        }.getOrDefault(0)
    }

    val steps = evaluateGettingStartedSteps(settings, pendingServicePermissions)
    val remaining = steps.filterValues { done -> !done }.keys.toList()
    val visible = !dismissed && remaining.isNotEmpty()

    fun dismiss() {
        dismissed = true
        runCatching { context.writeBooleanPreference(GETTING_STARTED_SEEN_KEY, true) }
        // Let the caller (a modal overlay) unmount alongside the card's own exit animation.
        onDismiss?.invoke()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        // A solid elevated dark surface (not frosted glass) so the modal matches the app-wide card
        // spec: #121620 fill with a subtle 1.dp #1F2636 hairline, instead of a flat grey disc.
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.setup_card_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.setup_card_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = HugeIcons.Cancel01,
                    contentDescription = stringResource(R.string.setup_card_dismiss),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(onClick = ::dismiss),
                )
            }

            Spacer(Modifier.height(6.dp))

            remaining.forEach { step ->
                SetupRow(
                    title = stringResource(
                        when (step) {
                            GettingStartedStep.Model -> R.string.getting_started_step_model_title
                            GettingStartedStep.Tools -> R.string.getting_started_step_tools_title
                            GettingStartedStep.Permissions -> R.string.getting_started_step_permissions_title
                            GettingStartedStep.Workspace -> R.string.getting_started_step_workspace_title
                        }
                    ),
                    desc = stringResource(
                        when (step) {
                            GettingStartedStep.Model -> R.string.getting_started_step_model_desc
                            GettingStartedStep.Tools -> R.string.getting_started_step_tools_desc
                            GettingStartedStep.Permissions -> R.string.getting_started_step_permissions_desc
                            GettingStartedStep.Workspace -> R.string.getting_started_step_workspace_desc
                        }
                    ),
                    onClick = {
                        when (step) {
                            GettingStartedStep.Model -> nav.navigate(Screen.SettingProvider)
                            GettingStartedStep.Tools ->
                                nav.navigate(Screen.AssistantLocalTool(settings.getCurrentAssistant().id.toString()))
                            GettingStartedStep.Permissions -> nav.navigate(Screen.SettingPermissions)
                            GettingStartedStep.Workspace ->
                                nav.navigate(Screen.AssistantBasic(settings.getCurrentAssistant().id.toString()))
                        }
                    },
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clickable(onClick = ::dismiss)
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = stringResource(R.string.setup_card_later),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        }
    }
}

/** One unfinished step: a plain row, because the card already carries the surface. */
@Composable
private fun SetupRow(
    title: String,
    desc: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // A hollow dot: the step is not done, and a tick here is how the old checklist made
        // people think setup was finished.
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(MaterialTheme.colorScheme.outline, CircleShape)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = HugeIcons.ArrowRight01,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
    }
}
