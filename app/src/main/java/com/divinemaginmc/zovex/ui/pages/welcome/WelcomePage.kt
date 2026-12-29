package com.divinemaginmc.zovex.ui.pages.welcome

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.divinemaginmc.hugeicons.HugeIcons
import com.divinemaginmc.hugeicons.stroke.Brain02
import com.divinemaginmc.hugeicons.stroke.MessageAdd01
import com.divinemaginmc.hugeicons.stroke.Tick02
import com.divinemaginmc.hugeicons.stroke.Zap
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.ui.context.LocalSettings
import com.divinemaginmc.zovex.ui.hooks.rememberColorMode
import com.divinemaginmc.zovex.ui.hooks.writeBooleanPreference
import com.divinemaginmc.zovex.ui.pages.chat.MeshGround
import com.divinemaginmc.zovex.ui.pages.setting.SettingVM
import com.divinemaginmc.zovex.ui.theme.ColorMode
import com.divinemaginmc.zovex.ui.theme.LocalDarkMode
import com.divinemaginmc.zovex.ui.theme.ZovexAppearances
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.glassEffect
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import kotlin.math.abs

/** Preference key: the welcome is shown once, on the first launch that reaches a real chat. */
const val WELCOME_SEEN_KEY = "welcome_seen"

/**
 * The first launch, as three pages of glass over the mesh ground.
 *
 * It replaces the old "installed it, now what?" behaviour, which was an empty chat page with a
 * settings checklist pushed on top of it. Three things changed:
 *
 *  1. **It actually runs.** The old guide was gated on "no configured model", and Vexia ships
 *     keyless with a default model, so the gate was false on every fresh install and the guide
 *     never appeared. This one is gated on [WELCOME_SEEN_KEY] alone.
 *  2. **It says what the app is** before it asks for anything: a page for the identity, a page for
 *     the capabilities, and only then a page of choices.
 *  3. **The only choices on it are the two that matter at launch** — the accent the glass is lit
 *     with, and light/dark — and both are live: the panel you are looking at re-lights as you tap.
 *     Everything else (providers, search endpoint, services, workspace) is a card inside the
 *     conversation, not a wall of steps in front of it.
 *
 * The motion is offset-driven: each page's panel is transformed from the pager's own scroll
 * offset rather than from a state flip, so it tracks the finger, and the ground parallaxes behind
 * it. Dots stretch into a pill, the button crossfades, and the accent animates.
 */
@Composable
fun WelcomePage(onFinish: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { WelcomePageCount })
    val scope = rememberCoroutineScope()
    val settings = LocalSettings.current
    val vm: SettingVM = koinViewModel()
    val context = LocalContext.current
    val colorMode = rememberColorMode()

    fun finish() {
        context.writeBooleanPreference(WELCOME_SEEN_KEY, true)
        onFinish()
    }

    // Back finishes the welcome rather than leaving it half-seen: otherwise the pages would
    // reappear on the next launch because the preference was never written.
    BackHandler { finish() }

    Box(modifier = Modifier.fillMaxSize()) {
        // The ground the glass is lit against, parallaxed against the pager.
        val travelled = pagerState.currentPage + pagerState.currentPageOffsetFraction
        MeshGround(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Overscaled so the shift never exposes an edge.
                    scaleX = 1.08f
                    scaleY = 1.08f
                    translationX = -travelled * size.width * 0.05f
                }
        )

        Column(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                beyondViewportPageCount = 1,
                pageSpacing = 24.dp,
            ) { page ->
                val offset = (page - pagerState.currentPage) - pagerState.currentPageOffsetFraction
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            // Tracks the finger: the panel lifts, tips and fades with the drag.
                            translationY = offset * 60.dp.toPx()
                            translationX = offset * size.width * 0.18f
                            val scale = 1f - (abs(offset) * 0.10f).coerceAtMost(0.2f)
                            scaleX = scale
                            scaleY = scale
                            alpha = (1f - abs(offset) * 0.85f).coerceIn(0f, 1f)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    when (page) {
                        0 -> HelloPage()
                        1 -> CapabilitiesPage()
                        else -> PersonalisePage(
                            themeId = settings.themeId,
                            onPickAccent = { id ->
                                if (settings.themeId != id) {
                                    vm.updateSettings(settings.copy(themeId = id))
                                }
                            },
                            colorMode = colorMode.value,
                            onPickColorMode = { colorMode.value = it },
                        )
                    }
                }
            }

            WelcomeFooter(
                page = pagerState.currentPage,
                isLast = pagerState.currentPage == WelcomePageCount - 1,
                onSkip = { finish() },
                onContinue = {
                    if (pagerState.currentPage == WelcomePageCount - 1) {
                        finish()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(
                                page = pagerState.currentPage + 1,
                                animationSpec = spring(
                                    stiffness = Spring.StiffnessLow,
                                    dampingRatio = 0.9f,
                                ),
                            )
                        }
                    }
                },
            )
        }
    }
}

private const val WelcomePageCount = 3

/** Page one: who this is, and the fact that nothing has to be configured to start. */
@Composable
private fun HelloPage() {
    GlassPanel {
        Text(
            text = stringResource(R.string.welcome_wordmark),
            fontSize = 40.sp,
            fontWeight = FontWeight.Medium,
            // The only handwritten face left in the app: the Zovex title keeps its
            // signature look while body text and stats use the clean sans.
            fontFamily = FontFamily.Cursive,
            letterSpacing = 10.sp,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.welcome_tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .graphicsLayer { alpha = 0.9f }
                    .then(Modifier.glassEffect(Glass.Regular, CircleShape)),
            )
            Text(
                text = stringResource(R.string.welcome_ready),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** Page two: what it can actually do, one line each, no configuration. */
@Composable
private fun CapabilitiesPage() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.welcome_capabilities_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Capability(
            icon = HugeIcons.MessageAdd01,
            title = stringResource(R.string.welcome_cap_chat_title),
            desc = stringResource(R.string.welcome_cap_chat_desc),
        )
        Capability(
            icon = HugeIcons.Zap,
            title = stringResource(R.string.welcome_cap_automation_title),
            desc = stringResource(R.string.welcome_cap_automation_desc),
        )
        Capability(
            icon = HugeIcons.Brain02,
            title = stringResource(R.string.welcome_cap_workspace_title),
            desc = stringResource(R.string.welcome_cap_workspace_desc),
        )
    }
}

@Composable
private fun Capability(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassEffect(Glass.Regular, RoundedCornerShape(22.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Page three: the two live choices. The panel between them is glass, and it is tinted with
 * whatever accent is selected — so tapping a swatch re-lights the thing you are looking at.
 */
@Composable
private fun PersonalisePage(
    themeId: String,
    onPickAccent: (String) -> Unit,
    colorMode: ColorMode,
    onPickColorMode: (ColorMode) -> Unit,
) {
    val dark = LocalDarkMode.current
    val selected = ZovexAppearances.firstOrNull { it.id == themeId } ?: ZovexAppearances.first()
    val accent by animateColorAsState(
        targetValue = if (dark) selected.accent else selected.accentLight,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "welcomeAccent",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = stringResource(R.string.welcome_personalise_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.welcome_personalise_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // The live panel: its tint is the accent being chosen, animated between choices.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .glassEffect(
                    Glass.Regular.tint(accent.copy(alpha = 0.22f)),
                    RoundedCornerShape(24.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.welcome_accent_preview),
                style = MaterialTheme.typography.titleMedium,
                color = accent,
            )
        }

        Text(
            text = stringResource(R.string.welcome_accent_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ZovexAppearances.forEach { appearance ->
                val isSelected = appearance.id == selected.id
                val swatch = if (dark) appearance.accent else appearance.accentLight
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .glassEffect(
                            Glass.Regular
                                .tint(swatch.copy(alpha = if (isSelected) 0.75f else 0.45f))
                                .interactive(),
                            CircleShape,
                        )
                        .clickable { onPickAccent(appearance.id) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = HugeIcons.Tick02,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.welcome_theme_mode),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ColorMode.entries.forEach { mode ->
                val isSelected = mode == colorMode
                Box(
                    modifier = Modifier
                        .glassEffect(
                            Glass.Regular
                                .tint(
                                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else null
                                )
                                .interactive(),
                            RoundedCornerShape(percent = 50),
                        )
                        .clickable { onPickColorMode(mode) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = stringResource(
                            when (mode) {
                                ColorMode.SYSTEM -> R.string.welcome_mode_system
                                ColorMode.LIGHT -> R.string.welcome_mode_light
                                ColorMode.DARK -> R.string.welcome_mode_dark
                            }
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

/** Dots that stretch into a pill, and the one button the flow needs. */
@Composable
private fun WelcomeFooter(
    page: Int,
    isLast: Boolean,
    onSkip: () -> Unit,
    onContinue: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(WelcomePageCount) { index ->
                val active = index == page
                val width by animateDpAsState(
                    targetValue = if (active) 26.dp else 8.dp,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "welcomeDotWidth",
                )
                val color by animateColorAsState(
                    targetValue = if (active) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    },
                    label = "welcomeDotColor",
                )
                Box(
                    modifier = Modifier
                        .width(width)
                        .height(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .glassEffect(
                                Glass.Regular.tint(if (active) color.copy(alpha = 0.5f) else null),
                                RoundedCornerShape(percent = 50),
                            )
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .clickable(onClick = onSkip)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.welcome_skip),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .glassEffect(
                        Glass.Regular
                            .tint(MaterialTheme.colorScheme.primary.copy(alpha = 0.30f))
                            .interactive(),
                        RoundedCornerShape(percent = 50),
                    )
                    .clickable(onClick = onContinue)
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(targetState = isLast, label = "welcomeCta") { last ->
                    Text(
                        text = stringResource(if (last) R.string.welcome_enter else R.string.welcome_continue),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/** A glass card the size of its content, the one surface every page shares. */
@Composable
private fun GlassPanel(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp)
            .glassEffect(Glass.Regular, RoundedCornerShape(28.dp))
            .padding(horizontal = 24.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content()
    }
}
