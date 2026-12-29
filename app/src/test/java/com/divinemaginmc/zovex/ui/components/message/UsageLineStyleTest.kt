package com.divinemaginmc.zovex.ui.components.message

import com.divinemaginmc.zovex.ui.pages.chat.PHOTO_TITLE_PLATE_ALPHA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageLineStyleTest {

    @Test fun `no photo - quiet secondary, no plate, no glass`() {
        val style = usageLineStyle(photoShown = false)
        assertEquals(UsageLineInk.SECONDARY, style.ink)
        assertEquals(0.5f, style.inkAlpha, 0f)
        assertNull(style.plateAlpha)
        assertNull(style.frost)
    }

    @Test fun `photo - glass pill with the shared plate tint`() {
        val style = usageLineStyle(photoShown = true)
        assertEquals(UsageLineInk.ON_SURFACE, style.ink)
        assertEquals(0.85f, style.inkAlpha, 0f)
        assertNull(style.plateAlpha)
        assertEquals(UsageFrostSpec(tintAlpha = USAGE_FROST_TINT_ALPHA), style.frost)
        // The glass refracts part of the contrast, so the tint is lighter than the flat plate.
        assertTrue(style.frost!!.tintAlpha < PHOTO_TITLE_PLATE_ALPHA)
    }

    @Test fun `glass is asked for only when a photo is shown`() {
        assertNull(usageFrostSpec(photoShown = false))
        assertEquals(USAGE_FROST_TINT_ALPHA, usageFrostSpec(photoShown = true)!!.tintAlpha, 0f)
    }

    @Test fun `the tint stays light enough to keep the refraction visible`() {
        assertTrue(USAGE_FROST_TINT_ALPHA in 0.2f..0.4f)
    }
}
