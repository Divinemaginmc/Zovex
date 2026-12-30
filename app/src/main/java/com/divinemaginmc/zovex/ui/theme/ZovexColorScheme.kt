package com.divinemaginmc.zovex.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

val ZovexDarkColorScheme = darkColorScheme(
    primary = Color(0xFF00E5FF),              // Electric Cyan (Zovex Icon Left Rim)
    onPrimary = Color(0xFF002026),
    primaryContainer = Color(0xFF003842),
    onPrimaryContainer = Color(0xFFA6F3FF),
    secondary = Color(0xFF9D4EDD),            // Neon Violet (Zovex Icon Right Rim)
    onSecondary = Color(0xFF1F0038),
    secondaryContainer = Color(0xFF2D1447),
    onSecondaryContainer = Color(0xFFEBD4FF),
    tertiary = Color(0xFF38BDF8),             // Ice Blue Accent
    onTertiary = Color(0xFF001E2E),
    tertiaryContainer = Color(0xFF0A2E46),
    onTertiaryContainer = Color(0xFFBAE6FD),
    // Pure OLED black ground everywhere: page, surface and the lowest containers are #000000 so
    // no slate-grey/navy bleeds through. Cards and inputs sit one step above at #0C0F16, with
    // #1A202C hairlines. surfaceTint is transparent so Material 3 never layers a tint overlay.
    background = Color(0xFF000000),           // Pure OLED black (all screen/drawer grounds)
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF1F5F9),
    surfaceTint = Color.Transparent,
    surfaceVariant = Color(0xFF0C0F16),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF000000),
    surfaceContainer = Color(0xFF0C0F16),     // Elevated Cards, Chat Bubbles, Composer Pills
    surfaceContainerHigh = Color(0xFF0C0F16), // Input Bar, Dialogs, Top Bars (one step above cards)
    surfaceContainerHighest = Color(0xFF141821),
    surfaceBright = Color(0xFF1A202C),
    outline = Color(0xFF1A202C),              // 1.dp hairline border across cards/modals
    outlineVariant = Color(0xFF1A202C),
    error = Color(0xFFFF5252),
    onError = Color(0xFF2B0004),
)

val ZovexLightColorScheme = lightColorScheme(
    primary = Color(0xFF008394),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCCF7FF),
    onPrimaryContainer = Color(0xFF001F24),
    secondary = Color(0xFF7B2CBF),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF3E5FF),
    onSecondaryContainer = Color(0xFF240046),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFF8FAFC),
    onSurface = Color(0xFF0F172A),
    surfaceContainer = Color(0xFFEEF2F6),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceBright = Color(0xFFFFFFFF),
    outline = Color(0xFF94A3B8),
)
