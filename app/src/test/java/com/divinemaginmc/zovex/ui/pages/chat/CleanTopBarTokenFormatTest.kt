package com.divinemaginmc.zovex.ui.pages.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class CleanTopBarTokenFormatTest {

    @Test
    fun `token text keeps the unit word and uses the compact form`() {
        assertEquals(" / 29.2K tokens", cleanTopBarTokenText(29_200L))
        assertEquals(" / 512 tokens", cleanTopBarTokenText(512L))
        assertEquals(" / 0 tokens", cleanTopBarTokenText(0L))
        assertEquals(" / 1 token", cleanTopBarTokenText(1L))
    }
}
