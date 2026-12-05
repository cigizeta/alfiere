package io.github.cigizeta.alfiere.core.matching

import io.github.cigizeta.alfiere.core.model.WatchedEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MatchingTest {
    private val entry = WatchedEngine("Testengine")

    @Test
    fun substringIgnoresCaseAndSpaces() {
        assertTrue(entry.matches("Testengine 1.2"))
        assertTrue(entry.matches("TESTENGINE 1.2 64-BIT"))
        assertTrue(WatchedEngine("  testengine ").matches("Testengine 1.2"))
        assertFalse(entry.matches("Otherengine 3"))
    }

    @Test
    fun fullNameStillFindsLaterVersionsAndSuffixes() {
        val full = WatchedEngine("Testengine 1.2")
        assertTrue(full.matches("Testengine 1.2"))
        assertTrue(full.matches(" TESTENGINE 1.2 64-BIT "))
        assertTrue(full.matches("Testengine 1.21"))
        assertFalse(full.matches("Testengine 1.3"))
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
