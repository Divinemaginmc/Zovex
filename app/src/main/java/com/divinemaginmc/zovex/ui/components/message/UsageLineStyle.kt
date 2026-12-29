package com.divinemaginmc.zovex.ui.components.message

import com.divinemaginmc.zovex.ui.pages.chat.PHOTO_TITLE_PLATE_ALPHA

/*
 * Styling of the per-turn usage line under an assistant reply. Pure (no Compose / Android types)
 * so every branch is unit-tested.
 *
 * The frosted look is now Liquid Glass: the wallpaper behind the line is refracted by the library
 * and the theme's surface rides on top at [USAGE_FROST_TINT_ALPHA]. The old recipe (Haze blur at
 * 20dp, API 31+, a 0.70 tint) is gone with the material it described — Liquid Glass draws its own
 * optics and falls back to a plain surface below Android 13, so there is no blur radius to carry
 * and no API gate to take.
 */

/** Which theme colour the usage line is drawn in. */
internal enum class UsageLineInk { SECONDARY, ON_SURFACE }

/** A glass pill: the wallpaper under it is refracted, then tinted at [tintAlpha]. */
internal data class UsageFrostSpec(val tintAlpha: Float)

/** Tint over the glass. Same value as the shared plate. */
internal const val USAGE_FROST_TINT_ALPHA = 0.30f

/** The glass spec when a photo is shown, otherwise null and the caller uses the flat plate. */
internal fun usageFrostSpec(photoShown: Boolean): UsageFrostSpec? =
    if (photoShown) UsageFrostSpec(tintAlpha = USAGE_FROST_TINT_ALPHA) else null

/**
 * [plateAlpha] is the flat `surface` plate behind the line (null for none); [frost] replaces it
 * with a glass pill when non-null. At most one of the two is set.
 */
internal data class UsageLineStyle(
    val ink: UsageLineInk,
    val inkAlpha: Float,
    val plateAlpha: Float? = null,
    val frost: UsageFrostSpec? = null,
)

/**
 * Off a photo the line stays the quiet `secondary@0.5`. On a photo it uses neutral onSurface text
 * (a tinted `secondary` clashes with sky / sea / flower photos), in both themes:
 *
 *  - photo: a glass pill. The refraction removes the texture that made the text hard to read, so
 *    a light `surface@0.30` tint is enough, with stronger ink.
 *  - The flat `surface@0.86` plate is kept for the one case glass cannot serve: a caller that has
 *    no `LiquidGlassTheme` above it. It is unreachable from the chat page now, but the branch — and
 *    [PHOTO_TITLE_PLATE_ALPHA] — stays because the title pill uses the same alpha.
 */
internal fun usageLineStyle(photoShown: Boolean): UsageLineStyle {
    if (!photoShown) return UsageLineStyle(UsageLineInk.SECONDARY, inkAlpha = 0.5f)
    val frost = usageFrostSpec(photoShown = true)
    return if (frost != null) {
        UsageLineStyle(UsageLineInk.ON_SURFACE, inkAlpha = 0.85f, frost = frost)
    } else {
        UsageLineStyle(UsageLineInk.ON_SURFACE, inkAlpha = 0.72f, plateAlpha = PHOTO_TITLE_PLATE_ALPHA)
    }
}
