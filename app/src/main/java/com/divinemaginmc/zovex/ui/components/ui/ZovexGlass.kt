package com.divinemaginmc.zovex.ui.components.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.glassEffect

/**
 * The app's glass vocabulary, in one place, on top of [LiquidGlassTheme][com.wexpa.liquidglass.LiquidGlassTheme].
 *
 * Everything that used to reach for Haze now reaches for one of these three:
 *
 *  - [plate]   — panels and plates that sit on a wallpaper or on the conversation (usage lines,
 *                drawer cards, the title pill). The workhorse.
 *  - [chrome]  — floating chrome that has to stay legible over content scrolling under it (top bar,
 *                drawer panel): the toolbar material, a touch more opaque.
 *  - [clear]   — glass that should mostly disappear; only where what is behind it is calm.
 *
 * The tint always comes from the theme, so the material keeps following the app's colour scheme
 * while the optics stay the library's. Refraction needs Android 13; below it the library draws a
 * plain tinted surface in the same shape, which is exactly the flat plate the app used before.
 */
internal object ZovexGlass {

    /** The workhorse material: regular glass carrying [tint] at [tintAlpha]. */
    fun plate(tint: Color, tintAlpha: Float): Glass =
        Glass.Regular.tint(tint.copy(alpha = tintAlpha.coerceIn(0f, 1f)))

    /** Floating chrome: the toolbar material, tinted the same way. */
    fun chrome(tint: Color, tintAlpha: Float): Glass =
        Glass.Toolbar.tint(tint.copy(alpha = tintAlpha.coerceIn(0f, 1f)))

    /** Glass that mostly disappears. */
    val clear: Glass get() = Glass.Clear
}

/**
 * Draws this element as Liquid Glass in [shape]: the screen behind it refracted through the shape,
 * with the element's own content on top, tinted with the theme surface at [spec]'s alpha.
 *
 * Replaces `Modifier.frostedPlate(...)`. No source state is needed any more — the library records
 * the screen once, at [com.wexpa.liquidglass.LiquidGlassTheme], so nothing has to be marked as a
 * backdrop and no `HazeState` is threaded through the screen.
 */
@Composable
internal fun Modifier.glassPlate(
    shape: Shape,
    spec: GlassPlateSpec,
    tint: Color = MaterialTheme.colorScheme.surface,
): Modifier = glassEffect(ZovexGlass.plate(tint, spec.tintAlpha), shape)

/** The same material as [glassPlate], in the more opaque toolbar variant. */
@Composable
internal fun Modifier.glassChrome(
    shape: Shape,
    spec: GlassPlateSpec,
    tint: Color = MaterialTheme.colorScheme.surface,
): Modifier = glassEffect(ZovexGlass.chrome(tint, spec.tintAlpha), shape)
