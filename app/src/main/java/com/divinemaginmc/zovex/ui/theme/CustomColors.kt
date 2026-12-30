package com.divinemaginmc.zovex.ui.theme

import androidx.compose.material3.CardColors
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.TopAppBarColors
import androidx.compose.ui.graphics.Color

/**
 * Static Material3 color schemes for the app's signature surfaces.
 *
 * These are fixed (not composable) so they cannot adapt to the runtime
 * light/dark scheme; they carry the dark Zovex palette, which is the app's
 * primary identity. Individual composables that need theme-aware colors
 * should read from [androidx.compose.material3.MaterialTheme.colorScheme]
 * instead; this object only backs the glass surfaces (list rows, top bars,
 * cards) that are styled consistently across both schemes.
 *
 * The Material3 `Defaults.*Colors()` factory functions are `@Composable` in
 * the pinned material3 version, so the schemes are built directly through the
 * public data-class constructors instead.
 */
object CustomColors {

    val listItemColors: ListItemColors = ListItemColors(
        containerColor = ZovexDarkColorScheme.surfaceContainer,
        contentColor = ZovexDarkColorScheme.onSurface,
        leadingContentColor = ZovexDarkColorScheme.onSurfaceVariant,
        trailingContentColor = ZovexDarkColorScheme.onSurfaceVariant,
        overlineContentColor = ZovexDarkColorScheme.onSurfaceVariant,
        supportingContentColor = ZovexDarkColorScheme.onSurfaceVariant,
        disabledContainerColor = ZovexDarkColorScheme.surfaceContainer,
        disabledContentColor = ZovexDarkColorScheme.onSurfaceVariant,
        disabledLeadingContentColor = ZovexDarkColorScheme.onSurfaceVariant,
        disabledTrailingContentColor = ZovexDarkColorScheme.onSurfaceVariant,
        disabledOverlineContentColor = ZovexDarkColorScheme.onSurfaceVariant,
        disabledSupportingContentColor = ZovexDarkColorScheme.onSurfaceVariant,
        selectedContainerColor = ZovexDarkColorScheme.primaryContainer,
        selectedContentColor = ZovexDarkColorScheme.onPrimaryContainer,
        selectedLeadingContentColor = ZovexDarkColorScheme.onPrimaryContainer,
        selectedTrailingContentColor = ZovexDarkColorScheme.onPrimaryContainer,
        selectedOverlineContentColor = ZovexDarkColorScheme.onPrimaryContainer,
        selectedSupportingContentColor = ZovexDarkColorScheme.onPrimaryContainer,
        draggedContainerColor = ZovexDarkColorScheme.surfaceContainerHigh,
        draggedContentColor = ZovexDarkColorScheme.onSurfaceVariant,
        draggedLeadingContentColor = ZovexDarkColorScheme.onSurfaceVariant,
        draggedTrailingContentColor = ZovexDarkColorScheme.onSurfaceVariant,
        draggedOverlineContentColor = ZovexDarkColorScheme.onSurfaceVariant,
        draggedSupportingContentColor = ZovexDarkColorScheme.onSurfaceVariant,
    )

    val topBarColors: TopAppBarColors = TopAppBarColors(
        // Pure OLED black top bar: no tonal elevation tint, so the header and the scrolling list
        // share one seamless #000000 canvas instead of a lighter navy strip.
        containerColor = Color(0xFF000000),
        scrolledContainerColor = Color(0xFF000000),
        navigationIconContentColor = ZovexDarkColorScheme.onSurface,
        titleContentColor = ZovexDarkColorScheme.onSurface,
        actionIconContentColor = ZovexDarkColorScheme.onSurface,
        subtitleContentColor = ZovexDarkColorScheme.onSurfaceVariant,
    )

    val cardColorsOnSurfaceContainer: CardColors = CardColors(
        containerColor = ZovexDarkColorScheme.surfaceContainer,
        contentColor = ZovexDarkColorScheme.onSurface,
        disabledContainerColor = ZovexDarkColorScheme.surfaceContainerHigh,
        disabledContentColor = ZovexDarkColorScheme.onSurfaceVariant,
    )
}
