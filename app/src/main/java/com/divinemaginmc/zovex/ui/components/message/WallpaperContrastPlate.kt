package com.divinemaginmc.zovex.ui.components.message

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.divinemaginmc.zovex.ui.components.ui.GlassPlateSpec
import com.divinemaginmc.zovex.ui.components.ui.glassPlate

/**
 * A compact plate behind loose chrome that sits straight on a photo wallpaper (e.g. the sparkle
 * "Replying" row).
 *
 * Same decision as the usage line ([usageLineStyle]): a Liquid Glass pill while a photo is shown,
 * a flat `surface` plate otherwise, and nothing at all when there is no photo. The strength is the
 * caller's own: [frostTintAlpha] for the glass and [flatAlpha] for the flat plate, so the usage
 * line keeps its values.
 *
 * [frostBlur] is accepted and ignored: Liquid Glass brings its own optics, and the caller-side
 * value only existed to feed Haze's blur radius. It stays in the signature so the two callers
 * that pass it keep reading in their own terms.
 */
@Composable
internal fun WallpaperContrastPlate(
    photoShown: Boolean,
    frostTintAlpha: Float,
    flatAlpha: Float,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    @Suppress("UNUSED_PARAMETER") frostBlur: Dp = 20.dp,
    content: @Composable () -> Unit,
) {
    val style = usageLineStyle(photoShown)
    when {
        style.frost != null -> Box(
            modifier = modifier.glassPlate(shape, GlassPlateSpec(tintAlpha = frostTintAlpha)),
        ) {
            content()
        }

        style.plateAlpha != null -> Surface(
            modifier = modifier,
            shape = shape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = flatAlpha),
        ) {
            content()
        }

        else -> Box(modifier = modifier) { content() }
    }
}
