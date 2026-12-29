package com.divinemaginmc.zovex.ui.components.ai

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.divinemaginmc.hugeicons.HugeIcons
import com.divinemaginmc.hugeicons.stroke.LookTop
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.data.datastore.Settings
import com.divinemaginmc.zovex.data.datastore.getCurrentAssistant
import com.divinemaginmc.zovex.ui.components.ui.AssistantAvatar

/**
 * Drawer row for the assistant. There is exactly one assistant in this build, so the
 * row is not a picker — it shows Zovex and tapping it (or the avatar) opens the
 * assistant detail page.
 */
@Composable
fun AssistantPicker(
    settings: Settings,
    modifier: Modifier = Modifier,
    onClickSetting: () -> Unit,
) {
    val defaultAssistantName = stringResource(R.string.assistant_page_default_assistant)
    val currentAssistant = settings.getCurrentAssistant()

    NavigationDrawerItem(
        icon = {
            Icon(HugeIcons.LookTop, contentDescription = null)
        },
        label = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = currentAssistant.name.ifEmpty { defaultAssistantName },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.weight(1f))

                AssistantAvatar(
                    assistant = currentAssistant,
                    name = currentAssistant.name.ifEmpty { defaultAssistantName },
                    onClick = onClickSetting
                )
            }
        },
        onClick = onClickSetting,
        modifier = modifier,
        selected = false,
    )
}
