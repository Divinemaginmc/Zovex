package com.divinemaginmc.zovex.ui.components.ui

import com.divinemaginmc.zovex.ui.pages.chat.PHOTO_TITLE_PLATE_ALPHA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassPlateSpecTest {

    @Test
    fun `no photo - no plate at all`() {
        assertNull(glassPlateSpec(photoShown = false))
    }

    @Test
    fun `photo - the shared glass spec`() {
        val spec = glassPlateSpec(photoShown = true)!!
        assertEquals(GLASS_PLATE_TINT_ALPHA, spec.tintAlpha, 0f)
    }

    @Test
    fun `the glass tint is lighter than the flat plate it replaces`() {
        // Liquid Glass brings its own frosting; a heavy tint would hide the refraction. The flat
        // 0.86 plate is still what an un-themed caller gets.
        assertTrue(GLASS_PLATE_TINT_ALPHA < PHOTO_TITLE_PLATE_ALPHA)
        assertTrue(GLASS_PLATE_TINT_ALPHA in 0.2f..0.4f)
    }
}
