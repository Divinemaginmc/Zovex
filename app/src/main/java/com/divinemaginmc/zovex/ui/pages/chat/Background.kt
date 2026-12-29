package com.divinemaginmc.zovex.ui.pages.chat

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.AsyncImage
import com.divinemaginmc.zovex.data.datastore.Settings
import com.divinemaginmc.zovex.data.datastore.getCurrentAssistant
import com.divinemaginmc.zovex.ui.theme.LocalDarkMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The chat page's ground: the thing the Liquid Glass panels above it refract.
 *
 * This file is deliberately the only place that paints a backdrop. [LiquidGlassTheme][com.wexpa.liquidglass.LiquidGlassTheme]
 * records whatever the app draws below it once per frame, so everything that used to be threaded
 * through the page as a `HazeState` source — the wallpaper, the scrolling list — is just… here.
 * Nothing has to be marked, keyed or selected: the wallpaper is simply painted, and every
 * `glassEffect` above it refracts it.
 *
 * Three grounds, in the order the assistant picks them:
 *
 *  1. the animated mesh gradient ([MeshGround]), when `useGradientBackground` is on;
 *  2. a photo or video wallpaper, with the theme's scrim over it;
 *  3. nothing at all: the caller's `Surface` colour shows through, which is the AMOLED-black or
 *     theme-background case.
 */
@Composable
fun AssistantBackground(setting: Settings, modifier: Modifier = Modifier) {
    val assistant = setting.getCurrentAssistant()
    if (assistant.useGradientBackground) {
        MeshGround(modifier = modifier)
        return
    }
    val bg = effectiveBackground(
        darkTheme = LocalDarkMode.current,
        background = assistant.background,
        darkBackground = assistant.darkBackground,
        lightBackground = assistant.lightBackground,
        mode = assistant.backgroundMode,
    )
    if (bg != null) {
        val backgroundColor = MaterialTheme.colorScheme.background
        val backgroundOpacity = assistant.backgroundOpacity.coerceIn(0f, 1f)
        // Light theme: no veil (a white ramp is what washes a dark photo out).
        // Dark theme: the historical near-black ramp, which a dark photo absorbs.
        val scrim = wallpaperScrim(LocalDarkMode.current)
        Box(modifier = modifier) {
            AsyncImage(
                model = bg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(backgroundOpacity)
            )

            if (scrim.topAlpha > 0f || scrim.bottomAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    backgroundColor.copy(alpha = scrim.topAlpha),
                                    backgroundColor.copy(alpha = scrim.bottomAlpha),
                                )
                            )
                        )
                )
            }
        }
    }
}

// ── mesh ground ───────────────────────────────────────────────────────────────────────────────

private const val FRAME_INTERVAL_MS = 33L // ~30fps cap; drift is so slow that higher frame rates look identical

/**
 * Gemini-style dynamic gradient background — the default ground.
 *
 * How it works:
 *  1. A base linear gradient (bluish top, white bottom).
 *  2. Several radialGradient blobs on top (colored center -> transparent edge) — inherently soft.
 *  3. Each blob drifts slowly on a sine/cosine path with its own cycle phase.
 *
 * No Modifier.blur dependency: works on every API level and performs better.
 *
 * It also happens to be the best possible backdrop for Liquid Glass: four saturated blobs drifting
 * behind the conversation give the refraction something to bend, which is what the panels are for.
 *
 * Clock throttling: the phase no longer uses rememberInfiniteTransition (which recomputes every vsync at the
 * display's refresh rate — 120fps even idle on 120Hz screens); instead a time source gated by [FRAME_INTERVAL_MS] advances,
 * read only inside the Canvas draw lambda, so updates trigger redraw without recomposition. Below
 * STARTED lifecycle (backgrounded, screen off) the loop suspends and stops burning CPU.
 */
@Composable
internal fun MeshGround(modifier: Modifier = Modifier) {
    val elapsedMillis = remember { mutableFloatStateOf(0f) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Resume from where it paused; returning to the foreground never snaps back to the start
            val start = withInfiniteAnimationFrameMillis { it } - elapsedMillis.floatValue.toLong()
            while (isActive) {
                val now = withInfiniteAnimationFrameMillis { it }
                elapsedMillis.floatValue = (now - start).toFloat()
                delay(FRAME_INTERVAL_MS)
            }
        }
    }

    val dark = LocalDarkMode.current
    val baseGradient = if (dark) {
        // Dark: deep blue top fading toward near-black
        arrayOf(
            0.0f to Color(0xFF1B2A45),
            0.22f to Color(0xFF15223A),
            0.45f to Color(0xFF0D1626),
            0.65f to Color(0xFF0A0F18),
            1.0f to Color(0xFF080B12),
        )
    } else {
        // Light: bluish top fading to white
        arrayOf(
            0.0f to Color(0xFFAFD0F2),
            0.22f to Color(0xFFCBE0F6),
            0.45f to Color(0xFFF1F7FD),
            0.65f to Color(0xFFFFFFFF),
            1.0f to Color(0xFFFFFFFF),
        )
    }

    // Blob palette (blue / cyan / pale blue / warm) and intensities, one set per theme
    val blobBlue = if (dark) Color(0xFF3E6FB0) else Color(0xFF9EC5F0)
    val blobTeal = if (dark) Color(0xFF2E7D74) else Color(0xFFA8E6E0)
    val blobLightBlue = if (dark) Color(0xFF4A6E96) else Color(0xFFB6D7F2)
    val blobWarm = if (dark) Color(0xFF7C5F9E) else Color(0xFFFFC8D2)
    val alphaBlue = if (dark) 0.56f else 0.72f
    val alphaTeal = if (dark) 0.44f else 0.56f
    val alphaLightBlue = if (dark) 0.48f else 0.62f
    val alphaWarm = if (dark) 0.32f else 0.42f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colorStops = baseGradient)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // Read the time state only in the draw phase so gated updates never recompose
            val t = elapsedMillis.floatValue
            val p1 = phaseAtElapsed(t, 5_500, loops = 20) // 1.15 over 20 loops (110s total)
            val p2 = phaseAtElapsed(t, 7_000, loops = 1) // 1.0 over 1 loop
            val p3 = phaseAtElapsed(t, 8_500, loops = 10) // 0.9 over 10 loops (85s total)
            val p4 = phaseAtElapsed(t, 6_200, loops = 10) // 1.1 over 10 loops (62s total)

            val w = size.width
            val h = size.height
            // Blob radius scales with the screen's longer edge — big enough to stay soft
            val r = maxOf(w, h)

            // Blobs cluster at the top and fade downward, keeping the lower half clean
            // Top blue (primary, drifting slowly sideways)
            drawBlob(
                center = Offset(
                    w * 0.48f + sin(p1) * w * 0.38f,
                    h * 0.08f + cos(p1 * 1.15f) * h * 0.18f,
                ),
                radius = r * 0.36f,
                color = blobBlue,
                centerAlpha = alphaBlue,
            )
            // Teal accent, upper left
            drawBlob(
                center = Offset(
                    w * 0.18f + sin(p2 + PI.toFloat() * 0.55f) * w * 0.30f,
                    h * 0.24f + cos(p2) * h * 0.20f,
                ),
                radius = r * 0.28f,
                color = blobTeal,
                centerAlpha = alphaTeal,
            )
            // Pale blue, upper right
            drawBlob(
                center = Offset(
                    w * 0.82f + sin(p3 + PI.toFloat() * 0.9f) * w * -0.34f,
                    h * 0.12f + cos(p3 * 0.9f) * h * 0.18f,
                ),
                radius = r * 0.30f,
                color = blobLightBlue,
                centerAlpha = alphaLightBlue,
            )
            // The warm blob gives the motion a clearer color cue
            drawBlob(
                center = Offset(
                    w * 0.58f + sin(p4 + PI.toFloat() * 1.25f) * w * 0.28f,
                    h * 0.34f + cos(p4 * 1.1f) * h * 0.16f,
                ),
                radius = r * 0.26f,
                color = blobWarm,
                centerAlpha = alphaWarm,
            )
        }
    }
}

/**
 * Computes a phase's angle at [elapsedMillis], mathematically equivalent to the old
 * `infiniteRepeatable(tween(durationMillis * loops, easing = LinearEasing))`
 * version (linear 0 to 2π * loops, then restart, i.e. RepeatMode.Restart):
 * since 2π * loops is an integer multiple of 2π, sin/cos stay continuous across the restart with no jump;
 * with non-integer factors (1.15, 0.9) the end of each cycle still aligns back to 0 with no visible twitch.
 */
internal fun phaseAtElapsed(elapsedMillis: Float, durationMillis: Int, loops: Int): Float {
    val totalMillis = durationMillis.toFloat() * loops
    val t = elapsedMillis.mod(totalMillis)
    return (t / durationMillis) * (2f * PI.toFloat())
}

/** Draws a soft blob: colored center fading out to transparent. */
private fun DrawScope.drawBlob(
    center: Offset,
    radius: Float,
    color: Color,
    centerAlpha: Float = 0.75f,
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = centerAlpha), Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}
