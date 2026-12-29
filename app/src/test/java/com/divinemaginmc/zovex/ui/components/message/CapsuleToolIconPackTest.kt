package com.divinemaginmc.zovex.ui.components.message

import com.divinemaginmc.hugeicons.HugeIcons
import com.divinemaginmc.hugeicons.stroke.AiMagic
import com.divinemaginmc.hugeicons.stroke.Calendar03
import com.divinemaginmc.hugeicons.stroke.CalendarAdd01
import com.divinemaginmc.hugeicons.stroke.Clipboard
import com.divinemaginmc.hugeicons.stroke.ComputerTerminal01
import com.divinemaginmc.hugeicons.stroke.Eraser
import com.divinemaginmc.hugeicons.stroke.FileAdd
import com.divinemaginmc.hugeicons.stroke.FileEdit
import com.divinemaginmc.hugeicons.stroke.FileView
import com.divinemaginmc.hugeicons.stroke.GlobalSearch
import com.divinemaginmc.hugeicons.stroke.Internet
import com.divinemaginmc.hugeicons.stroke.Message02
import com.divinemaginmc.hugeicons.stroke.Pin
import com.divinemaginmc.hugeicons.stroke.Rocket01
import com.divinemaginmc.hugeicons.stroke.Settings03
import com.divinemaginmc.hugeicons.stroke.SmartPhone01
import com.divinemaginmc.hugeicons.stroke.Time02
import com.divinemaginmc.hugeicons.stroke.VolumeHigh
import com.divinemaginmc.zovex.data.datastore.ToolCallStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Capsule icon pack selections (user-confirmed 2026-10-20).
 * Classic timeline keeps its own per-tool icons via [ToolCallStyle.stepIcon].
 */
class CapsuleToolIconPackTest {

    @Test
    fun `search uses GlobalSearch`() {
        assertEquals(HugeIcons.GlobalSearch, capsuleToolIcon("search_web"))
        assertEquals(HugeIcons.GlobalSearch, capsuleToolIcon("conversation_search"))
    }

    @Test
    fun `web tools use Internet`() {
        assertEquals(HugeIcons.Internet, capsuleToolIcon("scrape_web"))
        assertEquals(HugeIcons.Internet, capsuleToolIcon("web_fetch"))
        assertEquals(HugeIcons.Internet, capsuleToolIcon("web_extract"))
    }

    @Test
    fun `files shell skill memory time device system`() {
        assertEquals(HugeIcons.FileView, capsuleToolIcon("workspace_read_file"))
        assertEquals(HugeIcons.FileEdit, capsuleToolIcon("workspace_edit_file"))
        assertEquals(HugeIcons.FileAdd, capsuleToolIcon("workspace_write_file"))
        assertEquals(HugeIcons.ComputerTerminal01, capsuleToolIcon("workspace_shell"))
        assertEquals(HugeIcons.AiMagic, capsuleToolIcon("use_skill"))
        assertEquals(HugeIcons.AiMagic, capsuleToolIcon("run_js"))
        assertEquals(HugeIcons.AiMagic, capsuleToolIcon("context_compaction"))
        assertEquals(HugeIcons.Eraser, capsuleToolIcon("memory_tool"))
        assertEquals(HugeIcons.Time02, capsuleToolIcon("get_time_info"))
        assertEquals(HugeIcons.Calendar03, capsuleToolIcon("calendar_query"))
        assertEquals(HugeIcons.CalendarAdd01, capsuleToolIcon("calendar_create"))
        assertEquals(HugeIcons.CalendarAdd01, capsuleToolIcon("create_calendar_event"))
        assertEquals(HugeIcons.SmartPhone01, capsuleToolIcon("get_screen_time"))
        assertEquals(HugeIcons.Message02, capsuleToolIcon("recent_chats"))
        assertEquals(HugeIcons.Clipboard, capsuleToolIcon("clipboard_tool"))
        assertEquals(HugeIcons.VolumeHigh, capsuleToolIcon("text_to_speech"))
        assertEquals(HugeIcons.Settings03, capsuleToolIcon("open_wifi_settings"))
        assertEquals(HugeIcons.Pin, capsuleToolIcon("show_location_on_map"))
    }

    @Test
    fun `unknown tools fall back to Rocket01`() {
        assertEquals(HugeIcons.Rocket01, capsuleToolIcon("some_mcp_tool"))
        assertEquals(HugeIcons.Rocket01, capsuleToolIcon(""))
    }

    @Test
    fun `stepIcon only swaps in capsule mode`() {
        val classic = HugeIcons.Rocket01
        // Use a distinct classic stand-in: Internet is not the search pack icon.
        val searchClassic = HugeIcons.Internet
        assertEquals(searchClassic, ToolCallStyle.CLASSIC.stepIcon("search_web", searchClassic))
        assertEquals(HugeIcons.GlobalSearch, ToolCallStyle.CAPSULE.stepIcon("search_web", searchClassic))
        assertNotEquals(classic, ToolCallStyle.CAPSULE.stepIcon("search_web", classic))
    }
}
