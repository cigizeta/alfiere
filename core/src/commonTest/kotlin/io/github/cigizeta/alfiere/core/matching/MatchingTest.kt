package io.github.cigizeta.alfiere.core.matching

import io.github.cigizeta.alfiere.core.model.MatchMode
import io.github.cigizeta.alfiere.core.model.WatchedEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MatchingTest {
    private val contains = WatchedEngine("Testengine")
    private val exact = WatchedEngine("Testengine 1.2", MatchMode.EXACT)

    @Test
    fun containsIgnoresCaseAndSpaces() {
        assertTrue(contains.matches("Testengine 1.2"))
        assertTrue(contains.matches("TESTENGINE 1.2 64-BIT"))
        assertTrue(WatchedEngine("  testengine ").matches("Testengine 1.2"))
        assertFalse(contains.matches("Otherengine 3"))
    }

    @Test
    fun exactIgnoresCaseSpacesAnd64Bit() {
        assertTrue(exact.matches("Testengine 1.2"))
        assertTrue(exact.matches(" TESTENGINE 1.2 64-BIT "))
        assertFalse(exact.matches("Testengine 1.21"))
        assertFalse(exact.matches("Testengine 1"))
    }

    @Test
    fun emptyEntryMatchesNothing() {
        assertFalse(WatchedEngine("   ").matches("Testengine"))
    }

    @Test
    fun keyIsNormalized() {
        assertEquals("testengine", WatchedEngine(" TestEngine ").key())
    }
}
