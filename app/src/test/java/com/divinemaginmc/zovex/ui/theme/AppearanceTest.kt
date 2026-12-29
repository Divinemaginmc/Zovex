package com.divinemaginmc.zovex.ui.theme

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {

    @Test
    fun `every appearance has a unique, stable id`() {
        val ids = ZovexAppearances.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.none { it.isBlank() })
        // The default is the first one, and `Settings.themeId` defaults to it.
        assertEquals(ZovexAppearances.first().id, DefaultAppearanceId)
    }

    @Test
    fun `unknown ids fall back to the default instead of crashing`() {
        assertEquals(DefaultAppearanceId, findAppearance("sakura").id)
        assertEquals(DefaultAppearanceId, findAppearance("").id)
    }

    @Test
    fun `each appearance is a different accent`() {
        assertEquals(ZovexAppearances.size, ZovexAppearances.map { it.accent }.toSet().size)
    }

    @Test
    fun `primary is the accent, and ink on it is readable`() {
        for (appearance in ZovexAppearances) {
            val dark = appearanceColorScheme(appearance.id, dark = true)
            assertEquals(appearance.accent, dark.primary)
            // The ink on the accent has to sit far enough away from it to be legible.
            val contrast = kotlin.math.abs(dark.primary.luminance() - dark.onPrimary.luminance())
            assertTrue("${appearance.id}: $contrast", contrast > 0.3f)

            val light = appearanceColorScheme(appearance.id, dark = false)
            assertEquals(appearance.accentLight, light.primary)
            assertTrue(kotlin.math.abs(light.primary.luminance() - light.onPrimary.luminance()) > 0.3f)
        }
    }

    @Test
    fun `containers stay near the surface, not the accent`() {
        val scheme = appearanceColorScheme(DefaultAppearanceId, dark = true)
        // A primary container that matched the accent would flood every chip; it is the accent
        // folded into the surface, so it must be much closer to the surface.
        val toSurface = kotlin.math.abs(scheme.primaryContainer.luminance() - scheme.surface.luminance())
        val toAccent = kotlin.math.abs(scheme.primaryContainer.luminance() - scheme.primary.luminance())
        assertTrue(toSurface < toAccent)
    }

    @Test
    fun `dynamic colour replaces the accent, not the surfaces`() {
        val forced = androidx.compose.ui.graphics.Color(0xFF00FF00)
        val scheme = appearanceColorScheme(DefaultAppearanceId, dark = true, accentOverride = forced)
        assertEquals(forced, scheme.primary)
        assertNotEquals(ZovexDarkColorScheme.primary, scheme.primary)
        // The obsidian surfaces are what the glass is lit against; they do not move.
        assertEquals(ZovexDarkColorScheme.surface, scheme.surface)
        assertEquals(ZovexDarkColorScheme.background, scheme.background)
    }
}
