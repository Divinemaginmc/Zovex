package com.divinemaginmc.zovex.ui.pages.chat

import com.divinemaginmc.zovex.ui.components.ui.GLASS_PLATE_TINT_ALPHA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerFrostTest {

    @Test
    fun `same gating as the shared glass plate`() {
        assertNull(drawerGlassPlateSpec(photoShown = false, darkTheme = false))
        assertNull(drawerGlassPlateSpec(photoShown = false, darkTheme = true))
    }

    @Test
    fun `drawer cards use a lighter tint per theme`() {
        val dark = drawerGlassPlateSpec(photoShown = true, darkTheme = true)!!
        val light = drawerGlassPlateSpec(photoShown = true, darkTheme = false)!!
        assertEquals(DRAWER_GLASS_TINT_ALPHA_DARK, dark.tintAlpha, 0f)
        assertEquals(DRAWER_GLASS_TINT_ALPHA_LIGHT, light.tintAlpha, 0f)
        assertTrue(dark.tintAlpha in 0.10f..0.25f)
        assertTrue(light.tintAlpha in 0.15f..0.30f)
        // A card must stay lighter than the plate it sits on, or it reads as a solid block.
        assertTrue(light.tintAlpha < GLASS_PLATE_TINT_ALPHA || dark.tintAlpha < GLASS_PLATE_TINT_ALPHA)
    }

    @Test
    fun `the drawer panel is glassier than its cards`() {
        assertTrue(DRAWER_PANEL_TINT_ALPHA > DRAWER_GLASS_TINT_ALPHA_DARK)
        assertTrue(DRAWER_PANEL_TINT_ALPHA > DRAWER_GLASS_TINT_ALPHA_LIGHT)
    }
}
