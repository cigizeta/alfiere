package io.github.cigizeta.porreca.core.state

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StateTest {
    private fun row(engine: String, vararg opponents: String) =
        EngineState("ccrl.live", "Test Cup", engine, opponents.toList(), "https://ccrl.live/16001")

    @Test
    fun noChange() {
        assertTrue(changes(listOf(row("Alpha", "Beta")), listOf(row("Alpha", "Beta"))).isEmpty())
    }

    @Test
    fun spellingAndOrderDoNotCount() {
        val before = listOf(row("Alpha", "Beta 2.0", "Gamma"))
        val now = listOf(row("ALPHA 64-BIT", "Gamma", "BETA 2.0 64-BIT"))
        assertTrue(changes(before, now).isEmpty())
    }

    @Test
    fun appearedChangedAndGone() {
        val before = listOf(row("Alpha", "Beta"), row("Delta"))
        val now = listOf(row("Alpha"), row("Epsilon", "Zeta"))
        val c = changes(before, now).associate { it.engine to it.status }
        assertEquals(mapOf("Alpha" to "off the board", "Epsilon" to "vs Zeta", "Delta" to "event over"), c)
    }

    @Test
    fun newOpponentIsAChange() {
        assertEquals(1, changes(listOf(row("Alpha", "Beta")), listOf(row("Alpha", "Gamma"))).size)
    }

    @Test
    fun notificationTextForOneAndMany() {
        val one = changes(emptyList(), listOf(row("Alpha", "Beta")))
        assertEquals("Alpha" to listOf("Test Cup: vs Beta"), notificationText(one))

        val many = changes(emptyList(), listOf("A", "B", "C", "D", "E").map { row(it) })
        val (title, lines) = notificationText(many)
        assertEquals("5 changes", title)
        assertEquals(4, lines.size)
        assertEquals("and 2 more", lines.last())
    }
}
