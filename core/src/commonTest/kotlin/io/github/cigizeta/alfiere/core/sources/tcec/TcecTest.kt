package io.github.cigizeta.alfiere.core.sources.tcec

import io.github.cigizeta.alfiere.core.sources.FormatException
import io.github.cigizeta.alfiere.core.sources.ccrllive.FINISHED_KEPT_MS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Hand-written fixtures in the shape observed on tcec-chess.com (2026-11-24), with made-up names.
// Only finished games were seen then: the shape of a game in progress or to come is assumed.
class TcecTest {
    private val base = "https://tcec-chess.com"

    private fun game(white: String, black: String, result: String? = null, start: String? = null): String {
        val fields = mutableListOf(
            """"White":"$white"""", """"Black":"$black"""", """"Game":1""", """"Moves":48""",
            """"ECO":"B12"""", """"Opening":"Caro-Kann defence"""", """"worked":1""",
        )
        if (result != null) fields += """"Result":"$result""""
        if (start != null) fields += """"Start":"$start""""
        return fields.joinToString(",", "{", "}")
    }

    private fun schedule(vararg games: String) = parseSchedule(games.joinToString(",", "[", "]"))

    private fun crosstable(event: String = "Alpha Cup 1 Final", engines: List<String> = listOf("Alpha 1.0", "Beta 2.0")) =
        parseCrosstable(
            """{"Event":"$event","Order":[${engines.joinToString(",") { "\"$it\"" }}],"Table":{},"Type":"knockout"}""",
        )

    private val played = game("Alpha 1.0", "Beta 2.0", "1/2-1/2", "18:04:34 on 2026-11-23")

    @Test
    fun parsesAndIgnoresUnknownFields() {
        val s = schedule(played)
        assertEquals("Alpha 1.0" to "Beta 2.0", s.single().white to s.single().black)
        assertTrue(s.single().finished && s.single().started)
        assertEquals("Alpha Cup 1 Final", crosstable().event)
    }

    @Test
    fun missingRequiredFieldIsFormatChange() {
        assertFailsWith<FormatException> { parseSchedule("""[{"Black":"Beta 2.0"}]""") }
        assertFailsWith<FormatException> { parseSchedule("""{"games":[]}""") }
        assertFailsWith<FormatException> { parseCrosstable("""{"Order":[]}""") }
    }

    @Test
    fun noneResultsAreUnfinished() {
        for (r in listOf(null, "", "*")) assertTrue(!schedule(game("Alpha 1.0", "Beta 2.0", r)).single().finished, "$r")
    }

    @Test
    fun gameInProgressGivesABoard() {
        val s = snapshot("tcec-chess.com", base, schedule(played, game("Beta 2.0", "Alpha 1.0", "*", "19:20:00 on 2026-11-23")), crosstable(), emptyMap(), 0)!!
        val b = s.boards.single()
        assertEquals("Beta 2.0" to "Alpha 1.0", b.white to b.black)
        assertEquals(base, b.link)
        assertEquals(setOf("Alpha 1.0", "Beta 2.0"), s.events.getValue("Alpha Cup 1 Final").engines)
    }

    @Test
    fun gamesToComeKeepTheEventRunningOffTheBoard() {
        val s = snapshot("tcec-chess.com", base, schedule(played, game("Beta 2.0", "Alpha 1.0")), crosstable(), emptyMap(), 0)!!
        assertTrue(s.boards.isEmpty())
        assertNull(s.events.getValue("Alpha Cup 1 Final").finishedAt)
    }

    @Test
    fun everyResultInMeansOverThenPruned() {
        val running = snapshot("tcec-chess.com", base, schedule(played, game("Beta 2.0", "Alpha 1.0")), crosstable(), emptyMap(), 0)!!
        val over = snapshot("tcec-chess.com", base, schedule(played), crosstable(), running.events, 1_000)!!
        assertEquals(1_000L, over.events.getValue("Alpha Cup 1 Final").finishedAt)
        assertTrue(over.boards.isEmpty())
        val pruned = snapshot("tcec-chess.com", base, schedule(played), crosstable(), over.events, 1_000 + FINISHED_KEPT_MS)!!
        assertTrue(pruned.events.isEmpty())
    }

    @Test
    fun aNewEventEndsTheOldOne() {
        val first = snapshot("tcec-chess.com", base, schedule(game("Alpha 1.0", "Beta 2.0")), crosstable(), emptyMap(), 0)!!
        val next = snapshot(
            "tcec-chess.com", base, schedule(game("Gamma 3", "Delta 4")),
            crosstable("Gamma League 2", listOf("Gamma 3", "Delta 4")), first.events, 1_000,
        )!!
        assertEquals(1_000L, next.events.getValue("Alpha Cup 1 Final").finishedAt)
        assertNull(next.events.getValue("Gamma League 2").finishedAt)
    }

    @Test
    fun feedsThatDisagreeKeepTheState() {
        assertNull(snapshot("tcec-chess.com", base, schedule(game("Gamma 3", "Delta 4")), crosstable(), emptyMap(), 0))
    }
}
