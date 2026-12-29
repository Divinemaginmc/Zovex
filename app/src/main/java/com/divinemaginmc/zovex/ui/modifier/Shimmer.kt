package com.divinemaginmc.zovex.ui.modifier

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize

/**
 * Modifier adding a shimmer loading effect to a Composable.
 *
 * @param isLoading whether the shimmer shows.
 * @param shimmerColor the highlight color.
 * @param backgroundColor the shimmer gradient's background (usually semi-transparent to blend with the original content).
 * @param durationMillis duration of one sweep (milliseconds).
 * @param angle sweep angle (degrees). 0 = left-to-right, 90 = top-to-bottom.
 * @param gradientWidthRatio highlight width relative to the component size; 0.5f = half the width.
 */
@Composable
fun Modifier.shimmer(
    isLoading: Boolean,
    shimmerColor: Color = LocalContentColor.current.copy(alpha = 0.3f), // brighter highlight color
    backgroundColor: Color = LocalContentColor.current.copy(alpha = 0.9f), // darker background/base color
    durationMillis: Int = 1200,
    angle: Float = 20f, // slightly tilted angle
    gradientWidthRatio: Float = 0.5f // highlight spans half the component width
): Modifier {
    if (!isLoading) {
        // Not loading: apply nothing
        return this
    } else {
        // Remember the component size for the gradient math
        var size by remember { mutableStateOf(IntSize.Zero) }
        // Create the infinite animation
        val transition = rememberInfiniteTransition(label = "ShimmerTransition")
        val translateAnimation = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f, // animate from 0 to 1
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMillis, easing = LinearEasing),
                repeatMode = RepeatMode.Restart // restart from the beginning each cycle
            ),
            label = "ShimmerTranslate"
        )
        // Convert the angle to radians
        val angleRad = Math.toRadians(angle.toDouble()).toFloat()
        // Build the gradient colors
        val colors = remember(shimmerColor, backgroundColor) {
            listOf(
                backgroundColor, // starting background color
                shimmerColor,    // middle highlight
                backgroundColor  // ending background color
            )
        }
        // Apply the draw effect
        return this
            .onGloballyPositioned { layoutCoordinates ->
                // Read the component's actual size
                size = layoutCoordinates.size
            }
            .graphicsLayer { alpha = 0.99f } // enable blending
            .drawWithContent { // drawWithContent gives the draw context
                if (size == IntSize.Zero) {
                    // Unknown size: draw the original content as-is
                    drawContent()
                    return@drawWithContent
                }
                val width = size.width.toFloat()
                val height = size.height.toFloat()
                // Compute the gradient's actual pixel width
                // Account for the diagonal so a tilted sweep still covers everything
                val diagonal = kotlin.math.sqrt(width * width + height * height)
                val gradientWidth = diagonal * gradientWidthRatio
                // Compute the animation's current offset
                // The 0..1 animation value maps onto travel distance
                // Total travel must cover component + gradient width for a full sweep
                // It starts fully above/left of the component and ends fully below/right
                val totalDistance = diagonal + gradientWidth
                val currentOffset = translateAnimation.value * totalDistance - gradientWidth
                // Compute the gradient's start and end points for the angle
                val startX = currentOffset * kotlin.math.cos(angleRad)
                val startY = currentOffset * kotlin.math.sin(angleRad)
                val endX = (currentOffset + gradientWidth) * kotlin.math.cos(angleRad)
                val endY = (currentOffset + gradientWidth) * kotlin.math.sin(angleRad)
                // Build the linear gradient Brush
                val shimmerBrush = Brush.linearGradient(
                    colors = colors,
                    start = Offset(startX, startY),
                    end = Offset(endX, endY),
                    tileMode = TileMode.Clamp // Clamp fixes the gradient colors at the edges
                )
                // 1. Draw the original content first
                drawContent()
                // 2. Draw a rect over it with the shimmer Brush and DstIn blend
                // BlendMode.DstIn: keeps only where destination (original content) and source (shimmer gradient) overlap,
                // using the source's alpha — bright gradient parts reveal content, transparent parts hide it.
                drawRect(
                    brush = shimmerBrush,
                    blendMode = BlendMode.DstIn
                )
            }
    }
}
