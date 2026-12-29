package com.divinemaginmc.zovex.ui.pages.assistant.detail

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.data.files.FilesManager
import com.divinemaginmc.zovex.data.model.AssistantBackgroundMode
import com.divinemaginmc.zovex.ui.components.ui.FormItem
import com.divinemaginmc.zovex.ui.components.ui.Select
import com.divinemaginmc.zovex.ui.theme.CustomColors
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.glassEffect
import org.koin.compose.koinInject

/** Which wallpaper slot the user is editing. */
enum class BackgroundSlot {
    COMMON, DARK, LIGHT
}

/**
 * Whether the AUTO / GENERAL wallpaper-mode selector is shown: whenever any wallpaper slot is
 * set. Tying it to the theme slots alone would hide a stored GENERAL with no way back once both
 * theme wallpapers are cleared (the mode outlives them).
 */
internal fun showsBackgroundModeSelector(
    background: String?,
    darkBackground: String?,
    lightBackground: String?,
): Boolean = background != null || darkBackground != null || lightBackground != null

/**
 * The background picker, rebuilt as glass.
 *
 * Three things changed with the material:
 *
 *  - the slot selector is a row of glass pills rather than a segmented button row, so the control
 *    that decides *which* wallpaper you are editing is itself the material it picks;
 *  - the preview sits inside a glass frame, and the frame keeps its shape while the wallpaper
 *    behind it is scaled and faded by the opacity slider — you are looking at the wallpaper the
 *    way the chat sees it, through a panel;
 *  - the pickers are still dialogs. A dialog is its own window, and Liquid Glass records the
 *    window it is drawn in, so glass inside one would fall back to a flat surface; keeping the
 *    platform dialog is the honest choice rather than faking a panel.
 */
@Composable
fun BackgroundPicker(
    modifier: Modifier = Modifier,
    background: String?,
    darkBackground: String?,
    lightBackground: String?,
    backgroundOpacity: Float = 1.0f,
    onUpdate: (slot: BackgroundSlot, value: String?) -> Unit
) {
    val filesManager: FilesManager = koinInject()
    var selectedSlot by remember { mutableStateOf(BackgroundSlot.COMMON) }
    var showPickOption by remember { mutableStateOf(false) }
    var showUrlInput by remember { mutableStateOf(false) }
    var urlInput by remember { mutableStateOf("") }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            val localUris = filesManager.createChatFilesByContents(listOf(it))
            localUris.firstOrNull()?.let { localUri ->
                onUpdate(selectedSlot, localUri.toString())
            }
        }
    }

    val previewOpacity = backgroundOpacity.coerceIn(0f, 1f)

    val currentValue = when (selectedSlot) {
        BackgroundSlot.COMMON -> background
        BackgroundSlot.DARK -> darkBackground
        BackgroundSlot.LIGHT -> lightBackground
    }

    FormItem(
        modifier = modifier,
        label = { Text(stringResource(R.string.assistant_page_chat_background)) },
        description = { Text(stringResource(R.string.assistant_page_chat_background_desc)) }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BackgroundSlot.entries.forEach { slot ->
                GlassSlotPill(
                    label = stringResource(
                        when (slot) {
                            BackgroundSlot.COMMON -> R.string.assistant_page_background_slot_common
                            BackgroundSlot.DARK -> R.string.assistant_page_background_slot_dark
                            BackgroundSlot.LIGHT -> R.string.assistant_page_background_slot_light
                        }
                    ),
                    selected = selectedSlot == slot,
                    onClick = { selectedSlot = slot },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        GlassActionButton(
            label = if (currentValue != null) {
                stringResource(R.string.assistant_page_change_background)
            } else {
                stringResource(R.string.assistant_page_select_background)
            },
            onClick = { showPickOption = true },
            modifier = Modifier.fillMaxWidth(),
        )

        if (currentValue != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.assistant_page_background_set),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { onUpdate(selectedSlot, null) }) {
                    Text(stringResource(R.string.assistant_page_remove))
                }
            }

            // The wallpaper seen through a pane: the frame is glass, the image inside is what the
            // chat page will actually refract once this is set.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 220.dp)
                    .glassEffect(
                        Glass.Regular.interactive(),
                        RoundedCornerShape(24.dp),
                    )
                    .padding(6.dp),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = currentValue,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .alpha(previewOpacity),
                )
            }
        } else if (selectedSlot != BackgroundSlot.COMMON && background != null) {
            Text(
                text = stringResource(R.string.assistant_page_background_fallback_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showPickOption) {
        AlertDialog(
            onDismissRequest = { showPickOption = false },
            title = { Text(stringResource(R.string.assistant_page_select_background)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            showPickOption = false
                            imagePickerLauncher.launch("image/*")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.assistant_page_select_from_gallery))
                    }
                    TextButton(
                        onClick = {
                            showPickOption = false
                            urlInput = ""
                            showUrlInput = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.assistant_page_enter_image_url))
                    }
                    if (currentValue != null) {
                        TextButton(
                            onClick = {
                                showPickOption = false
                                onUpdate(selectedSlot, null)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.assistant_page_remove_background))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPickOption = false }) {
                    Text(stringResource(R.string.assistant_page_cancel))
                }
            }
        )
    }

    if (showUrlInput) {
        AlertDialog(
            onDismissRequest = { showUrlInput = false },
            title = { Text(stringResource(R.string.assistant_page_enter_image_url)) },
            text = {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text(stringResource(R.string.assistant_page_image_url)) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("https://example.com/image.jpg") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (urlInput.isNotBlank()) {
                            onUpdate(selectedSlot, urlInput.trim())
                            showUrlInput = false
                        }
                    }
                ) {
                    Text(stringResource(R.string.assistant_page_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showUrlInput = false }) {
                    Text(stringResource(R.string.assistant_page_cancel))
                }
            }
        )
    }
}

/** A slot chip drawn as glass; the chosen slot takes the accent tint. */
@Composable
private fun GlassSlotPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    Box(
        modifier = modifier
            .glassEffect(
                Glass.Regular
                    .tint(if (selected) tint.copy(alpha = 0.35f) else null)
                    .interactive(),
                RoundedCornerShape(percent = 50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A full-width action drawn as glass, with the accent for its label. */
@Composable
private fun GlassActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .glassEffect(
                Glass.Regular
                    .tint(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                    .interactive(),
                RoundedCornerShape(percent = 50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * Which wallpaper the chat uses once per-theme ones exist: follow the theme (per-theme
 * slot, else common — the default), or always the common one.
 */
@Composable
fun BackgroundModeSelector(
    modifier: Modifier = Modifier,
    mode: AssistantBackgroundMode,
    onModeChange: (AssistantBackgroundMode) -> Unit,
) {
    FormItem(
        modifier = modifier,
        label = { Text(stringResource(R.string.assistant_page_background_mode)) },
        description = {
            Text(
                stringResource(
                    when (mode) {
                        AssistantBackgroundMode.AUTO -> R.string.assistant_page_background_mode_auto_desc
                        AssistantBackgroundMode.GENERAL -> R.string.assistant_page_background_mode_general_desc
                    }
                )
            )
        },
        tail = {
            Select(
                options = AssistantBackgroundMode.entries,
                selectedOption = mode,
                onOptionSelected = onModeChange,
                optionToString = {
                    stringResource(
                        when (it) {
                            AssistantBackgroundMode.AUTO -> R.string.assistant_page_background_mode_auto
                            AssistantBackgroundMode.GENERAL -> R.string.assistant_page_background_mode_general
                        }
                    )
                },
                containerColor = CustomColors.cardColorsOnSurfaceContainer.containerColor,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.width(150.dp),
            )
        },
    )
}
