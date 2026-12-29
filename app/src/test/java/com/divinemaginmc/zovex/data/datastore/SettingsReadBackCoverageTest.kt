package com.divinemaginmc.zovex.data.datastore

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Companion to [SettingsPersistenceCoverageTest]: a key can be *declared* and *written* by
 * `persistSettings()` yet never read back in `settingsFlowRaw`. The field then keeps its
 * in-memory value until the next launch, where the constructor default silently wins.
 *
 * Shipped bug of exactly that shape: `dynamicColor` — the read line was dropped in #122, so
 * turning dynamic color off reverted to on after every restart.
 *
 * Reflection cannot see which keys the `map { preferences -> Settings(...) }` block reads, so
 * this scans the source: every `preferences[KEY] = ...` write must have a matching read.
 */
class SettingsReadBackCoverageTest {

    private val source = File("src/main/java/com/divinemaginmc/zovex/data/datastore/PreferencesStore.kt").readText()

    private val writes = Regex("""preferences\[([A-Z0-9_]+)]\s*=(?!=)""")
    private val reads = Regex("""preferences\[([A-Z0-9_]+)](?!\s*=(?!=))""")

    @Test
    fun `every persisted preference key is read back`() {
        val written = writes.findAll(source).map { it.groupValues[1] }.toSet()
        val read = reads.findAll(source).map { it.groupValues[1] }.toSet()

        assertEquals(
            "These keys are written in persistSettings but never read back by settingsFlowRaw: they revert to defaults after restart.",
            emptyList<String>(),
            (written - read).sorted(),
        )
    }

    @Test
    fun `dynamic color is read back from its key`() {
        assertEquals(true, source.contains("dynamicColor = preferences[DYNAMIC_COLOR] != false"))
    }
}
