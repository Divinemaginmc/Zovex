package com.divinemaginmc.zovex.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.divinemaginmc.zovex.R

/**
 * An appearance: the accent Liquid Glass is lit with, and nothing else.
 *
 * The old theme system carried seven pastel palettes and an M3 dynamic-colour editor, and each of
 * them recoloured every surface in the app. Under Liquid Glass that is backwards: the material is
 * the look, and the only thing worth choosing is the light inside it. So an appearance is one
 * accent, the rest of the scheme is derived (containers, ink on the accent, container ink), and the
 * obsidian/frost surfaces stay put.
 *
 * Ids are what `Settings.themeId` stores, so an id is a promise: renaming one resets whoever had it
 * selected to the default.
 */
data class ZovexAppearance(
    val id: String,
    val labelRes: Int,
    /** Accent in the dark appearance. */
    val accent: Color,
    /** The same accent, darkened for the light appearance (a neon cyan is unreadable on white). */
    val accentLight: Color,
)

val ZovexAppearances: List<ZovexAppearance> = listOf(
    ZovexAppearance("obsidian", R.string.appearance_obsidian, Color(0xFF00E5FF), Color(0xFF008394)),
    ZovexAppearance("violet", R.string.appearance_violet, Color(0xFF9D4EDD), Color(0xFF7B2CBF)),
    ZovexAppearance("emerald", R.string.appearance_emerald, Color(0xFF34D399), Color(0xFF047857)),
    ZovexAppearance("ember", R.string.appearance_ember, Color(0xFFFF8A5B), Color(0xFFB4441F)),
    ZovexAppearance("frost", R.string.appearance_frost, Color(0xFF7DD3FC), Color(0xFF0369A1)),
)

/** The appearance a fresh install and any unknown id fall back to. */
val DefaultAppearanceId: String = ZovexAppearances.first().id

fun findAppearance(id: String): ZovexAppearance =
    ZovexAppearances.firstOrNull { it.id == id } ?: ZovexAppearances.first()

/**
 * The Material scheme for an appearance: the obsidian or frost base, re-lit with the accent.
 *
 * [accentOverride] is the dynamic-colour path: on Android 12+ the wallpaper's primary colour is
 * handed in, and it is run through exactly this derivation instead of replacing the whole scheme
 * with Material You's greys — so "Dynamic colour" now changes the light, not the material.
 */
fun appearanceColorScheme(
    id: String,
    dark: Boolean,
    accentOverride: Color? = null,
): ColorScheme {
    val appearance = findAppearance(id)
    val accent = accentOverride ?: if (dark) appearance.accent else appearance.accentLight
    val base = if (dark) ZovexDarkColorScheme else ZovexLightColorScheme
    return base.copy(
        primary = accent,
        onPrimary = accent.contentOn(),
        // Containers are the accent folded into the surface: enough to read as "this appearance"
        // behind a chip, never enough to fight the glass above it.
        primaryContainer = accent.mix(base.surface, if (dark) 0.22f else 0.16f),
        onPrimaryContainer = if (dark) accent.mix(Color.White, 0.72f) else accent.mix(Color.Black, 0.72f),
        secondary = if (dark) accent.mix(Color(0xFF9D4EDD), 0.25f) else accent.mix(Color(0xFF7B2CBF), 0.25f),
        secondaryContainer = accent.mix(base.surface, if (dark) 0.16f else 0.12f),
        onSecondaryContainer = if (dark) accent.mix(Color.White, 0.72f) else accent.mix(Color.Black, 0.72f),
        tertiary = if (dark) accent.mix(Color(0xFF38BDF8), 0.35f) else accent.mix(Color(0xFF0369A1), 0.35f),
    )
}

/** Black or white, whichever survives on [this]. */
internal fun Color.contentOn(): Color = if (luminance() > 0.55f) Color(0xFF07131A) else Color.White

/** [this] laid over [other] at [fraction] (0 = other, 1 = this), per channel. */
internal fun Color.mix(other: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = red * f + other.red * (1f - f),
        green = green * f + other.green * (1f - f),
        blue = blue * f + other.blue * (1f - f),
        alpha = 1f,
    )
}
