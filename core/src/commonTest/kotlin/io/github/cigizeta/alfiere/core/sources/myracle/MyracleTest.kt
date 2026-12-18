package io.github.cigizeta.alfiere.core.sources.myracle

import io.github.cigizeta.alfiere.core.sources.FormatException
import io.github.cigizeta.alfiere.core.sources.ccrllive.FINISHED_KEPT_MS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Hand-written fixtures in the shape observed on myracle.cc/api/overview (2026-11-23), with
// made-up names.
class MyracleTest {
    private val base = "https://myracle.cc"

    private fun event(
        title: String,
        white: String = "Alpha 1.0",
        black: String = "Beta 2.0",
        extra: String = "",
    ) = """{"id":"${title.lowercase().replace(' ', '-')}","title":"$title","white":"$white","black":"$black",
           "fen":"8/8/8/8/8/8/8/8 w - - 0 1","clock":{"w":1,"b":2},"watching":3,
           "standings":{"kind":"gauntlet","gauntlets":["Alpha 1.0"],"rows":[{"rank":1,"name":"Gamma 3","points":"1.0/1"}]}
           $extra}"""

    private fun overview(vararg events: String) = """{"serverTime":1,"version":"x","brandNew":true,"events":[${events.joinToString(",")}]}"""

    @Test
    fun parsesAndIgnoresUnknownFields() {
        val o = parseOverview(overview(event("Alpha gauntlet")))
        val e = o.events.single()
        assertEquals("alpha-gauntlet", e.id)
        assertEquals("Alpha gauntlet", e.title)
        assertEquals(listOf("Alpha 1.0"), e.standings?.gauntlets)
    }

    @Test
    fun missingRequiredFieldIsFormatChange() {
        assertFailsWith<FormatException> { parseOverview("""{"events":[{"title":"No id"}]}""") }
        assertFailsWith<FormatException> { parseOverview("""{"tours":[]}""") }
    }

    /** The feed sends null for what an event lacks: standings and done were seen on 2026-12-18. */
    @Test
    fun nullOptionalFieldsAreAbsent() {
        val bare = """{"id":"bare","title":"Bare","white":"Alpha 1.0","black":"Beta 2.0","soon":null,"idle":null,
            "result":null,"plies":77,"done":null,"standings":null}"""
        val s = snapshot("myracle.cc", base, parseOverview(overview(bare, event("Alpha gauntlet"))), emptyMap(), 0)
        assertEquals(listOf("Bare", "Alpha gauntlet"), s.boards.map { it.event })
        assertEquals(setOf("Alpha 1.0", "Beta 2.0"), s.events.getValue("Bare").engines)
    }

    @Test
    fun nullRequiredFieldIsFormatChange() {
        assertFailsWith<FormatException> { parseOverview("""{"events":[{"id":null,"title":"Null id"}]}""") }
    }

    @Test
    fun playingEventGivesABoard() {
        val s = snapshot("myracle.cc", base, parseOverview(overview(event("Alpha gauntlet"))), emptyMap(), 0)
        val b = s.boards.single()
        assertEquals("Alpha 1.0" to "Beta 2.0", b.white to b.black)
        assertEquals("https://myracle.cc/#e=alpha-gauntlet", b.link)
        assertEquals(setOf("Alpha 1.0", "Beta 2.0", "Gamma 3"), s.events.getValue("Alpha gauntlet").engines)
    }

    @Test
    fun soonIdleOrFinishedGameGivesNoBoard() {
        for (flag in listOf(""","soon":true""", ""","idle":true""", ""","result":"1-0"""")) {
            val s = snapshot("myracle.cc", base, parseOverview(overview(event("Alpha gauntlet", extra = flag))), emptyMap(), 0)
            assertTrue(s.boards.isEmpty(), flag)
            assertTrue("Alpha 1.0" in s.events.getValue("Alpha gauntlet").engines, flag)
        }
    }

    @Test
    fun eventLeavingIsFinishedThenPruned() {
        val first = snapshot("myracle.cc", base, parseOverview(overview(event("Alpha gauntlet"))), emptyMap(), 0)
        val gone = snapshot("myracle.cc", base, parseOverview(overview()), first.events, 1_000)
        assertEquals(1_000L, gone.events.getValue("Alpha gauntlet").finishedAt)
        val pruned = snapshot("myracle.cc", base, parseOverview(overview()), gone.events, 1_000 + FINISHED_KEPT_MS)
        assertTrue(pruned.events.isEmpty())
    }

    @Test
    fun engineSeenEarlierStaysInTheEvent() {
        val first = snapshot("myracle.cc", base, parseOverview(overview(event("Alpha gauntlet", black = "Delta 4"))), emptyMap(), 0)
        val later = snapshot("myracle.cc", base, parseOverview(overview(event("Alpha gauntlet", black = "Epsilon 5"))), first.events, 1)
        assertTrue("Delta 4" in later.events.getValue("Alpha gauntlet").engines)
        assertNull(later.events.getValue("Alpha gauntlet").finishedAt)
    }
}
