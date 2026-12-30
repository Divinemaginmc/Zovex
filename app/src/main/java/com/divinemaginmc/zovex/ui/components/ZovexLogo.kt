package com.divinemaginmc.zovex.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * The zevex logo: a chiseled 3D "Z" built from three interlocking armor segments (top bar,
 * diagonal spine, bottom bar) split by cybernetic panel seams, with a dual-tone neon rim that
 * sweeps cyan (left) through indigo to violet (right).
 *
 * Rendered as a vector on a [Canvas] so it stays crisp at any size and carries the brand's exact
 * geometry, instead of a scaled raster. When [showBackground] is true the canvas is filled with
 * pure black (the OLED ground); otherwise it is transparent so it sits cleanly on any surface.
 *
 * Layer stack (back to front):
 *  1. Ambient neon bloom (blurred-stroke silhouette, ~22% alpha gradient).
 *  2. Dark titanium chassis base (#0B0E14 outer silhouette fill).
 *  3. Chiseled metallic armor facets (lit bevel vs. shadow bevel gradients).
 *  4. Internal armor seams + glowing slits (dark groove under a neon line).
 *  5. Crisp outer dual-tone neon rim contour.
 */
@Composable
fun ZovexLogoCanvas(
    modifier: Modifier = Modifier.size(96.dp),
    showBackground: Boolean = false
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        fun pt(nx: Float, ny: Float) = Offset(nx * w, ny * h)

        fun buildPolygon(points: List<Offset>): Path = Path().apply {
            if (points.isNotEmpty()) {
                moveTo(points[0].x, points[0].y)
                for (i in 1 until points.size) {
                    lineTo(points[i].x, points[i].y)
                }
                close()
            }
        }

        // Optional Obsidian Tile Background
        if (showBackground) {
            drawRect(color = Color(0xFF000000))
        }

        // Core neon left-to-right gradient (Electric Cyan -> Indigo -> Neon Violet)
        val neonColors = listOf(
            Color(0xFF00E5FF),
            Color(0xFF00D4FF),
            Color(0xFF6B66FF),
            Color(0xFFA855F7),
            Color(0xFFD946EF)
        )
        val neonBrush = Brush.linearGradient(
            colors = neonColors,
            start = Offset(0.15f * w, 0f),
            end = Offset(0.85f * w, h)
        )

        // Outer Z Contour Path
        val outerZPath = buildPolygon(
            listOf(
                pt(0.18f, 0.17f), // Top-left outer
                pt(0.80f, 0.17f), // Top-right outer
                pt(0.80f, 0.27f), // Top-right blunt tip
                pt(0.43f, 0.68f), // Inner bottom elbow
                pt(0.73f, 0.68f), // Bottom-right inner bevel start
                pt(0.82f, 0.83f), // Bottom-right outer
                pt(0.20f, 0.83f), // Bottom-left outer
                pt(0.20f, 0.72f), // Bottom-left blunt tip
                pt(0.56f, 0.31f), // Inner top elbow
                pt(0.27f, 0.31f)  // Top-left inner bevel end
            )
        )

        // 1. Ambient Outer Neon Bloom
        drawPath(
            path = outerZPath,
            brush = Brush.linearGradient(
                colors = neonColors.map { it.copy(alpha = 0.22f) },
                start = Offset(0.15f * w, 0f),
                end = Offset(0.85f * w, h)
            ),
            style = Stroke(
                width = w * 0.048f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        // 2. Dark Titanium Chassis Base
        drawPath(
            path = outerZPath,
            color = Color(0xFF0B0E14)
        )

        // Metallic Facet Brushes (Lit Upper Bevel vs. Shadow Lower Bevel)
        val litMetal = Brush.linearGradient(
            colors = listOf(Color(0xFF4C566A), Color(0xFF282E3B)),
            start = Offset(0.2f * w, 0.15f * h),
            end = Offset(0.8f * w, 0.85f * h)
        )
        val darkMetal = Brush.linearGradient(
            colors = listOf(Color(0xFF232834), Color(0xFF12151C)),
            start = Offset(0.2f * w, 0.15f * h),
            end = Offset(0.8f * w, 0.85f * h)
        )
        val midMetal = Brush.linearGradient(
            colors = listOf(Color(0xFF363E4F), Color(0xFF1B202B)),
            start = Offset(0.18f * w, 0.2f * h),
            end = Offset(0.82f * w, 0.8f * h)
        )

        // 3A. Top Horizontal Bar 3D Facets
        // Upper lit facet
        drawPath(
            path = buildPolygon(
                listOf(
                    pt(0.19f, 0.18f),
                    pt(0.79f, 0.18f),
                    pt(0.72f, 0.24f),
                    pt(0.29f, 0.24f)
                )
            ),
            brush = litMetal
        )
        // Lower shadow facet
        drawPath(
            path = buildPolygon(
                listOf(
                    pt(0.29f, 0.24f),
                    pt(0.72f, 0.24f),
                    pt(0.68f, 0.30f),
                    pt(0.28f, 0.30f)
                )
            ),
            brush = darkMetal
        )
        // Top-left chiseled cheek
        drawPath(
            path = buildPolygon(
                listOf(
                    pt(0.19f, 0.18f),
                    pt(0.29f, 0.24f),
                    pt(0.28f, 0.30f)
                )
            ),
            brush = midMetal
        )

        // 3B. Diagonal Spine Interlocking Armor Plates
        // Upper-left diagonal plate
        drawPath(
            path = buildPolygon(
                listOf(
                    pt(0.68f, 0.25f),
                    pt(0.79f, 0.26f),
                    pt(0.41f, 0.67f),
                    pt(0.32f, 0.61f)
                )
            ),
            brush = litMetal
        )
        // Lower-right diagonal plate
        drawPath(
            path = buildPolygon(
                listOf(
                    pt(0.68f, 0.32f),
                    pt(0.77f, 0.28f),
                    pt(0.42f, 0.68f),
                    pt(0.22f, 0.72f)
                )
            ),
            brush = darkMetal
        )

        // 3C. Bottom Horizontal Bar 3D Facets
        // Upper lit facet
        drawPath(
            path = buildPolygon(
                listOf(
                    pt(0.31f, 0.69f),
                    pt(0.72f, 0.69f),
                    pt(0.70f, 0.76f),
                    pt(0.28f, 0.76f)
                )
            ),
            brush = midMetal
        )
        // Lower shadow facet
        drawPath(
            path = buildPolygon(
                listOf(
                    pt(0.28f, 0.76f),
                    pt(0.70f, 0.76f),
                    pt(0.80f, 0.82f),
                    pt(0.21f, 0.82f)
                )
            ),
            brush = darkMetal
        )
        // Bottom-right chiseled cheek
        drawPath(
            path = buildPolygon(
                listOf(
                    pt(0.72f, 0.69f),
                    pt(0.80f, 0.82f),
                    pt(0.70f, 0.76f)
                )
            ),
            brush = litMetal
        )

        // 4. Internal Cybernetic Armor Seams & Glowing Slits
        val seamStroke = Stroke(
            width = w * 0.011f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Miter
        )

        val internalSeams = Path().apply {
            // Top bar stepped armor split
            moveTo(0.58f * w, 0.175f * h)
            lineTo(0.51f * w, 0.24f * h)
            lineTo(0.48f * w, 0.305f * h)

            // Top bar cyan glowing horizontal slit
            moveTo(0.34f * w, 0.235f * h)
            lineTo(0.50f * w, 0.235f * h)

            // Diagonal spine center split seam
            moveTo(0.71f * w, 0.26f * h)
            lineTo(0.58f * w, 0.41f * h)
            lineTo(0.58f * w, 0.47f * h)
            lineTo(0.41f * w, 0.66f * h)

            // Left diagonal stepped notch
            moveTo(0.39f * w, 0.54f * h)
            lineTo(0.39f * w, 0.61f * h)
            lineTo(0.24f * w, 0.76f * h)

            // Bottom bar stepped armor split
            moveTo(0.52f * w, 0.685f * h)
            lineTo(0.47f * w, 0.76f * h)
            lineTo(0.41f * w, 0.825f * h)

            // Bottom bar violet glowing horizontal slit
            moveTo(0.49f * w, 0.76f * h)
            lineTo(0.65f * w, 0.76f * h)
        }

        // Dark recessed groove under the neon seam
        drawPath(
            path = internalSeams,
            color = Color(0xFF07090D),
            style = Stroke(width = w * 0.022f, cap = StrokeCap.Round)
        )
        // Glowing neon seam line
        drawPath(
            path = internalSeams,
            brush = neonBrush,
            style = seamStroke
        )

        // 5. Crisp Outer Dual-Tone Neon Rim Contour
        drawPath(
            path = outerZPath,
            brush = neonBrush,
            style = Stroke(
                width = w * 0.018f,
                cap = StrokeCap.Butt,
                join = StrokeJoin.Miter
            )
        )
    }
}
