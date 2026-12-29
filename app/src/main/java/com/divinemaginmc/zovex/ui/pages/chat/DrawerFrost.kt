package com.divinemaginmc.zovex.ui.pages.chat

import com.divinemaginmc.zovex.ui.components.ui.GlassPlateSpec
import com.divinemaginmc.zovex.ui.components.ui.glassPlateSpec

/*
 * The drawer's glass cards (top identity/search card, bottom assistant card, backup reminder).
 *
 * The drawer panel is now one Liquid Glass surface, and these cards are glass inside it. The tint
 * stays lighter than the global plate (see [glassPlateSpec]) so a card does not read as a solid
 * block sitting on the panel: the material does the separating, the hairline outline finishes it.
 * The global constant is untouched, so the title pill and the usage lines keep their own value.
 */

/** Drawer-card tint alpha in dark theme. */
internal const val DRAWER_GLASS_TINT_ALPHA_DARK = 0.18f

/** Drawer-card tint alpha in light theme. */
internal const val DRAWER_GLASS_TINT_ALPHA_LIGHT = 0.22f

/** The drawer panel itself: one chrome-glass sheet behind the cards. */
internal const val DRAWER_PANEL_TINT_ALPHA = 0.22f

/** Alpha of the glass cards' outlineVariant stroke. */
internal const val DRAWER_GLASS_OUTLINE_ALPHA = 0.5f

/** Drawer-card glass params: same rule as [glassPlateSpec] with a lighter tint; null when no glass. */
internal fun drawerGlassPlateSpec(photoShown: Boolean, darkTheme: Boolean): GlassPlateSpec? =
    glassPlateSpec(photoShown = photoShown)?.copy(
        tintAlpha = if (darkTheme) DRAWER_GLASS_TINT_ALPHA_DARK else DRAWER_GLASS_TINT_ALPHA_LIGHT,
    )
