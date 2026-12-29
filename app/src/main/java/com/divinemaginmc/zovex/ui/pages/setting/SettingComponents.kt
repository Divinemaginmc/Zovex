package com.divinemaginmc.zovex.ui.pages.setting

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * A horizontal row of preset color swatches for picking an accent color.
 *
 * Tapping a swatch reports the chosen color through [onColorChange]; the row
 * also renders the currently selected [color] as a larger swatch on the left
 * so the user can see what is active.
 */
@Composable
internal fun ColorPickerRow(
    color: Color,
    onColorChange: (Color) -> Unit,
) {
    val presets = listOf(
        Color(0xFF00E5FF),   // Zovex Cyan
        Color(0xFF9D4EDD),   // Zovex Violet
        Color(0xFF38BDF8),   // Ice Blue
        Color(0xFFEF5350),   // Red
        Color(0xFF66BB6A),   // Green
        Color(0xFFFFA726),   // Orange
        Color(0xFFAB47BC),   // Purple
        Color(0xFF78909C),   // Gray
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable { onColorChange(color) },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape),
            ) { drawRect(color) }
        }
        presets.forEach { preset ->
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onColorChange(preset) },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape),
                ) { drawRect(preset) }
            }
        }
    }
}

/**
 * A read-only row that displays a [label] and its [value] side by side, used
 * on the built-in provider detail screen to show endpoint, credentials, and
 * model information without allowing editing.
 */
@Composable
internal fun BuiltInInfoRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
