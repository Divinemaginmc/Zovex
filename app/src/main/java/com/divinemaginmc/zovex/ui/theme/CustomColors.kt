package com.divinemaginmc.zovex.ui.theme

import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults

/**
 * Static Material3 color schemes for the app's signature surfaces.
 *
 * These are fixed (not composable) so they cannot adapt to the runtime
 * light/dark scheme; they carry the dark Zovex palette, which is the app's
 * primary identity. Individual composables that need theme-aware colors
 * should read from [androidx.compose.material3.MaterialTheme.colorScheme]
 * instead; this object only backs the glass surfaces (list rows, top bars,
 * cards) that are styled consistently across both schemes.
 */
object CustomColors {

    val listItemColors: ListItemColors = ListItemDefaults.colors(
        containerColor = ZovexDarkColorScheme.surfaceContainer,
        contentColor = ZovexDarkColorScheme.onSurface,
    )

    val topBarColors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = ZovexDarkColorScheme.surfaceContainerHigh,
        titleContentColor = ZovexDarkColorScheme.onSurface,
        navigationIconContentColor = ZovexDarkColorScheme.onSurface,
        actionIconContentColor = ZovexDarkColorScheme.onSurface,
    )

    val cardColorsOnSurfaceContainer: CardColors = CardDefaults.cardColors(
        containerColor = ZovexDarkColorScheme.surfaceContainer,
        contentContainerColor = ZovexDarkColorScheme.surfaceContainer,
        contentColor = ZovexDarkColorScheme.onSurface,
        disabledContainerColor = ZovexDarkColorScheme.surfaceContainerHigh,
        disabledContentColor = ZovexDarkColorScheme.onSurfaceVariant,
    )
}
