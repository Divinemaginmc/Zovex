package com.divinemaginmc.zovex.ui.components.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageActionsStyleTest {

    @Test
    fun `no photo keeps the original look`() {
        val style = messageActionsStyle(photoShown = false)
        assertEquals(DEFAULT_MESSAGE_ACTIONS_STYLE, style)
        assertFalse(style.onSurfaceInk)
        assertEquals(1f, style.iconAlpha, 0f)
        assertEquals(0.6f, style.timeAlpha, 0f)
        assertFalse(style.plated)
    }

    @Test
    fun `photo uses the usage line's glass pill`() {
        val style = messageActionsStyle(photoShown = true)
        val usage = usageLineStyle(photoShown = true)
        assertTrue(style.onSurfaceInk)
        assertNotNull(style.frost)
        assertEquals(usage.frost, style.frost)
        assertNull(style.plateAlpha)
        assertEquals(usage.inkAlpha, style.timeAlpha, 0f)
        assertTrue(style.iconAlpha >= style.timeAlpha)
    }

    @Test
    fun `the row is always plated over a photo`() {
        val style = messageActionsStyle(photoShown = true)
        assertTrue(style.plated)
    }
}
