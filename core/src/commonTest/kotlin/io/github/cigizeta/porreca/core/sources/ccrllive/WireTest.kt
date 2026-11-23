package io.github.cigizeta.porreca.core.sources.ccrllive

import io.github.cigizeta.porreca.core.sources.FormatException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

// Hand-written fixtures in the shapes observed on ccrl.live (2026-11-22), with made-up names.
class WireTest {
    @Test
    fun broadcastsIgnoreUnknownFields() {
        val text = """
            [{"port":16001,"white":"Alpha 1.0","black":"Beta 2.0","site":"Test Cup",
              "fen":"8/8/8/8/8/8/8/8 w - - 0 1","score":0.3,"viewerCount":4,"brandNew":{"x":1}},
             {"port":16002,"white":"Gamma 3","black":"Delta 4","site":"Other League"}]
        """.trimIndent()
        assertEquals(
            listOf(
                Board(16001, "Alpha 1.0", "Beta 2.0", "Test Cup"),
                Board(16002, "Gamma 3", "Delta 4", "Other League"),
            ),
            parseBroadcasts(text),
        )
    }

    @Test
    fun emptyBroadcasts() {
        assertEquals(emptyList(), parseBroadcasts("[]"))
    }

    @Test
    fun missingRequiredFieldIsFormatChange() {
        assertFailsWith<FormatException> {
            parseBroadcasts("""[{"port":16001,"white":"Alpha","black":"Beta"}]""")
        }
    }

    @Test
    fun wrongShapeIsFormatChange() {
        assertFailsWith<FormatException> { parseBroadcasts("""{"boards":[]}""") }
        assertFailsWith<FormatException> { parseBroadcasts("<html>") }
    }

    @Test
    fun resultsNames() {
        val text = """
            {"standings":[
               {"rank":1,"name":"ALPHA 1.0 64-BIT","games":3,"points":2.5,"h2h":{}},
               {"rank":2,"name":"Beta 2.0","games":3,"points":0.5}],
             "totalGames":6}
        """.trimIndent()
        assertEquals(listOf("ALPHA 1.0 64-BIT", "Beta 2.0"), parseResults(text))
    }

    @Test
    fun resultsWithoutStandingsIsFormatChange() {
        assertFailsWith<FormatException> { parseResults("""{"totalGames":0}""") }
    }
}
