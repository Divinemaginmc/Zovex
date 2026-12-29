package com.divinemaginmc.zovex.data.ai.tools.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the "did you mean these?" ranking behind a `no_match`. The point of the feature is to stop
 * a run from stalling on one wrong guess, so what matters is that a near-miss ranks first and
 * that unrelated labels never show up as suggestions.
 */
class NodeDiagnosticsTest {

    @Test
    fun `an exact value is a perfect match`() {
        assertEquals(1.0, NodeDiagnostics.similarity("送信", "送信"), 0.0001)
        assertEquals(1.0, NodeDiagnostics.similarity("Send", "send"), 0.0001)
    }

    @Test
    fun `containment beats an unrelated neighbour`() {
        // "送信メッセージ" contains the wanted "送信"; "キャンセル" has nothing in common with it.
        assertTrue(NodeDiagnostics.similarity("送信", "送信メッセージ") > 0.7)
        assertTrue(NodeDiagnostics.similarity("送信", "キャンセル") < NodeDiagnostics.MIN_SCORE)
    }

    @Test
    fun `works for latin labels too`() {
        assertTrue(NodeDiagnostics.similarity("Send", "Send message") > 0.7)
        assertTrue(NodeDiagnostics.similarity("Send", "Cancel") < NodeDiagnostics.MIN_SCORE)
    }

    @Test
    fun `blank input never matches`() {
        assertEquals(0.0, NodeDiagnostics.similarity("", "送信"), 0.0001)
        assertEquals(0.0, NodeDiagnostics.similarity("Send", "   "), 0.0001)
    }

    @Test
    fun `ranking puts the closest value first and keeps indices valid`() {
        val values = listOf("キャンセル", "送信メッセージ", "共有")

        val ranked = NodeDiagnostics.rank("送信", values)

        assertEquals(1, ranked.first().index)
        assertEquals("送信メッセージ", ranked.first().value)
        // Never suggests something below the usefulness floor.
        assertTrue(ranked.none { it.value == "キャンセル" || it.value == "共有" })
    }

    @Test
    fun `ranking is capped, de-duplicated and deterministic on ties`() {
        val values = List(10) { "送信$it" } + listOf("送信0")

        val ranked = NodeDiagnostics.rank("送信", values, limit = 3)

        assertTrue(ranked.size <= 3)
        assertEquals(ranked.map { it.value }.distinct().size, ranked.size)
        // Same input, same answer.
        assertEquals(ranked, NodeDiagnostics.rank("送信", values, limit = 3))
    }
}
