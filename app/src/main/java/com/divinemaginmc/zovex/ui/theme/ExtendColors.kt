package com.divinemaginmc.zovex.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Semantic status colors layered on top of the base Material3 color scheme.
 *
 * The naming follows a three-tier convention:
 *  - `*2` — container / background tint (the softest, most transparent)
 *  - `*6` — accent (a mid-strength tint used for highlights and indicators)
 *  - `*8` — content / text (the strongest, readable on top of `*2`)
 *
 * Each tier is provided for both light and dark themes via [lightExtendColors]
 * and [darkExtendColors], so status tags, connection indicators, and similar
 * surfaces stay readable regardless of the active color scheme.
 */
data class ExtendColors(
    val green2: Color,
    val green6: Color,
    val green8: Color,
    val red2: Color,
    val red6: Color,
    val red8: Color,
    val orange2: Color,
    val orange6: Color,
    val orange8: Color,
    val blue2: Color,
    val blue6: Color,
    val blue8: Color,
    val gray6: Color,
    val gray8: Color,
)

fun lightExtendColors(): ExtendColors = ExtendColors(
    green2 = Color(0xFFE3F2E5),
    green6 = Color(0xFF43A047),
    green8 = Color(0xFF1B5E20),
    red2 = Color(0xFFFDECEA),
    red6 = Color(0xFFE53935),
    red8 = Color(0xFFB71C1C),
    orange2 = Color(0xFFFFF3E0),
    orange6 = Color(0xFFFB8C00),
    orange8 = Color(0xFFE65100),
    blue2 = Color(0xFFE3F2FD),
    blue6 = Color(0xFF1E88E5),
    blue8 = Color(0xFF0D47A1),
    gray6 = Color(0xFF607D8B),
    gray8 = Color(0xFF37474F),
)

fun darkExtendColors(): ExtendColors = ExtendColors(
    green2 = Color(0xFF1B3A22),
    green6 = Color(0xFF66BB6A),
    green8 = Color(0xFFA5D6A7),
    red2 = Color(0xFF3A1E1E),
    red6 = Color(0xFFEF5350),
    red8 = Color(0xFFFF8A80),
    orange2 = Color(0xFF3A2A14),
    orange6 = Color(0xFFFFA726),
    orange8 = Color(0xFFFFCC80),
    blue2 = Color(0xFF14283A),
    blue6 = Color(0xFF42A5F5),
    blue8 = Color(0xFF90CAF9),
    gray6 = Color(0xFF90A4AE),
    gray8 = Color(0xFFCFD8DC),
)
