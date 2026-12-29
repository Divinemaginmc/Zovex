package com.divinemaginmc.zovex.ui.components.ui

/**
 * A Liquid Glass plate over a photo wallpaper.
 *
 * The material itself (refraction, blur, rim light) comes from the library, so the spec no longer
 * carries a blur radius — the only thing left for the app to decide is how much of the theme's
 * own surface colour rides on top. Liquid Glass already frosts what is behind it, so the tint is
 * much lighter than the 0.70 the old Haze recipe needed: at that strength the plate read as a
 * solid slab and hid the refraction it was there to show.
 *
 * Pure (no Compose / Android types) so the values are unit-tested.
 */
internal data class GlassPlateSpec(val tintAlpha: Float)

/** Tint over the glass. Light enough to keep the refraction visible. */
internal const val GLASS_PLATE_TINT_ALPHA = 0.30f

/**
 * The plate when a photo wallpaper is shown, otherwise null: the caller keeps its flat look.
 *
 * There is no API-level gate any more. Haze needed RenderEffect (API 31) to blur for real; Liquid
 * Glass draws its own fallback surface below Android 13 instead of a scrim, so the plate is worth
 * asking for on every device.
 */
internal fun glassPlateSpec(photoShown: Boolean): GlassPlateSpec? =
    if (photoShown) GlassPlateSpec(tintAlpha = GLASS_PLATE_TINT_ALPHA) else null
