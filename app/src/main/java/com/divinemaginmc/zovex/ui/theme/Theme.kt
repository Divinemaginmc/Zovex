package com.divinemaginmc.zovex.ui.theme

import android.app.Activity
import androidx.compose.foundation.LocalOverscrollFactory
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.wexpa.liquidglass.LiquidGlassTheme
import kotlinx.serialization.Serializable
import com.divinemaginmc.zovex.ui.hooks.rememberAmoledDarkMode
import com.divinemaginmc.zovex.ui.hooks.rememberCurrentColorMode
import com.divinemaginmc.zovex.ui.hooks.rememberUserSettingsState

private val ExtendLightColors = lightExtendColors()
private val ExtendDarkColors = darkExtendColors()
val LocalExtendColors = compositionLocalOf { ExtendLightColors }

val LocalDarkMode = compositionLocalOf { false }

private val AMOLED_DARK_BACKGROUND = Color(0xFF000000)

@Serializable
enum class ColorMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Composable
fun ZovexTheme(
    colorMode: ColorMode = rememberCurrentColorMode(),
    content: @Composable () -> Unit
) {
    val settings by rememberUserSettingsState()

    val darkTheme = when (colorMode) {
        ColorMode.SYSTEM -> isSystemInDarkTheme()
        ColorMode.LIGHT -> false
        ColorMode.DARK -> true
    }
    val amoledDarkMode by rememberAmoledDarkMode()

    // One appearance, one accent. When Dynamic colour is on, the wallpaper's primary is used as
    // *the accent* and run through the same derivation — the Material You greys would otherwise
    // replace the obsidian/frost surfaces the glass is lit against.
    val context = LocalContext.current
    val dynamicAccent = if (settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
            if (darkTheme) dynamicDarkColorScheme(context).primary else dynamicLightColorScheme(context).primary
        }.getOrNull()
    } else {
        null
    }
    val colorScheme = remember(darkTheme, settings.themeId, dynamicAccent) {
        appearanceColorScheme(id = settings.themeId, dark = darkTheme, accentOverride = dynamicAccent)
    }

    val colorSchemeConverted = remember(darkTheme, amoledDarkMode, colorScheme) {
        if (darkTheme && amoledDarkMode) {
            // Force every ground surface to pure OLED black and drop the surface tint so Material 3
            // never layers a slate-grey/navy tonal elevation overlay on Scaffold, TopAppBar, sheets
            // or dialogs. Cards stay elevated via surfaceContainer (#0C0F16).
            colorScheme.copy(
                background = AMOLED_DARK_BACKGROUND,
                surface = AMOLED_DARK_BACKGROUND,
                surfaceContainerLowest = AMOLED_DARK_BACKGROUND,
                surfaceContainerLow = AMOLED_DARK_BACKGROUND,
                surfaceTint = Color.Transparent,
            )
        } else {
            colorScheme
        }
    }
    val extendColors = if (darkTheme) ExtendDarkColors else ExtendLightColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(view, darkTheme) {
            val window = (view.context as Activity).window
            val controller = WindowCompat.getInsetsController(window, view)
            val previousLightStatusBars = controller.isAppearanceLightStatusBars
            val previousLightNavigationBars = controller.isAppearanceLightNavigationBars
            controller.apply {
                // Pure-black ground in dark mode: status/nav icons must be light (white) to stay
                // visible; dark icons vanish into #000000. Light mode keeps dark icons.
                isAppearanceLightStatusBars = darkTheme
                isAppearanceLightNavigationBars = darkTheme
            }
            onDispose {
                controller.isAppearanceLightStatusBars = previousLightStatusBars
                controller.isAppearanceLightNavigationBars = previousLightNavigationBars
            }
        }
    }

    val typography = rememberAppTypography(settings.displaySetting)
    val (appDensity, baseFontScale) = rememberAppDensity(settings.displaySetting)

    CompositionLocalProvider(
        LocalDarkMode provides darkTheme,
        LocalExtendColors provides extendColors,
        LocalOverscrollFactory provides null,
        LocalDensity provides appDensity,
        LocalBaseFontScale provides baseFontScale,
    ) {
        // Liquid Glass is the app's material now: this records the screen once per frame and every
        // `Modifier.glassEffect` below refracts it. It has to sit *outside* MaterialTheme, at the
        // root, or a panel would sample the frame it is drawing itself into.
        //
        // `background` is not decoration — it is what the shader assumes shows through wherever the
        // app painted nothing (the window, the navigation bar scrim). It must be the opaque colour
        // actually behind the content, hence the AMOLED-aware scheme background rather than a guess.
        // `dark` follows the app's appearance (ColorMode), not the phone's night mode, so a light
        // app on a dark phone still gets light glass.
        LiquidGlassTheme(
            dark = darkTheme,
            background = colorSchemeConverted.background,
        ) {
            MaterialExpressiveTheme(
                colorScheme = colorSchemeConverted,
                typography = typography,
                content = content,
                motionScheme = MotionScheme.expressive()
            )
        }
    }
}

val MaterialTheme.extendColors
    @Composable
    @ReadOnlyComposable
    get() = LocalExtendColors.current
