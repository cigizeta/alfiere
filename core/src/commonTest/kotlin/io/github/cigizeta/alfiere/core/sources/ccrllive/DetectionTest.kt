package io.github.cigizeta.alfiere.core.sources.ccrllive

import io.github.cigizeta.alfiere.core.model.AlertKey
import io.github.cigizeta.alfiere.core.model.WatchedEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DetectionTest {
    private val source = "ccrl.live"
    private val base = "https://ccrl.live"
    private val hour = 60 * 60 * 1000L

    private val cup = listOf(
        Board(16002, "Alpha 1.0", "Beta 2.0", "Test Cup"),
        Board(16001, "Gamma 3", "Delta 4", "Test Cup"),
    )

    private fun run(
        boards: List<Board>,
        watched: List<WatchedEngine>,
        known: Map<String, KnownEvent> = emptyMap(),
        standings: FetchedStandings = emptyMap(),
        alerted: Set<AlertKey> = emptySet(),
        now: Long = 0,
    ) = detect(source, base, boards, standings, known, watched, alerted, now)

    @Test
    fun newEventViaCurrentPlayer() {
        val d = run(cup, listOf(WatchedEngine("alpha")))
        val alert = d.alerts.single()
        assertEquals(AlertKey(source, "Test Cup", "alpha"), alert.key)
        assertEquals("Alpha 1.0", alert.engine)
        assertEquals("https://ccrl.live/16001", alert.link) // lowest port of the event
    }

    @Test
    fun newEventViaStandings() {
        val d = run(cup, listOf(WatchedEngine("epsilon")), standings = mapOf("Test Cup" to listOf("EPSILON 5 64-BIT")))
        assertEquals("EPSILON 5 64-BIT", d.alerts.single().engine)
        assertEquals(0L, d.events.getValue("Test Cup").standingsAt)
    }

    @Test
    fun noAlertForUnwatched() {
        assertTrue(run(cup, listOf(WatchedEngine("zeta"))).alerts.isEmpty())
    }

    @Test
    fun twoWatchedEnginesInOneEventAlertTwice() {
        val d = run(cup, listOf(WatchedEngine("alpha"), WatchedEngine("gamma")))
        assertEquals(setOf("alpha", "gamma"), d.alerts.map { it.key.watched }.toSet())
    }

    @Test
    fun alreadyAlertedIsNotRepeated() {
        val alerted = setOf(AlertKey(source, "Test Cup", "alpha"))
        assertTrue(run(cup, listOf(WatchedEngine("Alpha")), alerted = alerted).alerts.isEmpty())
    }

    @Test
    fun standingsFetchedForNewAndStaleEventsOnly() {
        val boards = cup + Board(16003, "Eta", "Theta", "Fresh League") + Board(16004, "Iota", "Kappa", "Old League")
        val known = mapOf(
            // Read an hour ago: still fresh.
            "Fresh League" to KnownEvent("Fresh League", 16003, emptySet(), standingsAt = 5 * hour, finishedAt = null),
            // Read six hours ago: stale.
            "Old League" to KnownEvent("Old League", 16004, emptySet(), standingsAt = 0, finishedAt = null),
        )
        // "Test Cup" is new.
        assertEquals(mapOf("Test Cup" to 16001, "Old League" to 16004), standingsToFetch(boards, known, 6 * hour))
    }

    @Test
    fun failedStandingsAreRetried() {
        val d = run(cup, listOf(WatchedEngine("epsilon")), standings = mapOf("Test Cup" to null))
        assertTrue(d.alerts.isEmpty())
        assertNull(d.events.getValue("Test Cup").standingsAt)
        assertEquals(mapOf("Test Cup" to 16001), standingsToFetch(cup, d.events, 1))
    }

    @Test
    fun emptyStandingsCountAsRead() {
        val d = run(cup, emptyList(), standings = mapOf("Test Cup" to emptyList()))
        assertEquals(0L, d.events.getValue("Test Cup").standingsAt)
    }

    @Test
    fun eventLeavingAndComingBackDoesNotAlertAgain() {
        val watched = listOf(WatchedEngine("alpha"))
        val first = run(cup, watched, now = 0)
        val alerted = first.alerts.map { it.key }.toSet()

        val gone = run(emptyList(), watched, known = first.events, alerted = alerted, now = hour)
        assertEquals(hour, gone.events.getValue("Test Cup").finishedAt)
        assertTrue(gone.alerts.isEmpty())

        val back = run(cup, watched, known = gone.events, alerted = alerted, now = 2 * hour)
        assertNull(back.events.getValue("Test Cup").finishedAt)
        assertTrue(back.alerts.isEmpty())
    }

    @Test
    fun finishedEventPrunedAfterAWeek() {
        val first = run(cup, emptyList(), now = 0)
        val gone = run(emptyList(), emptyList(), known = first.events, now = hour)
        val stillKept = run(emptyList(), emptyList(), known = gone.events, now = hour + FINISHED_KEPT_MS - 1)
        assertTrue("Test Cup" in stillKept.events)
        val pruned = run(emptyList(), emptyList(), known = stillKept.events, now = hour + FINISHED_KEPT_MS)
        assertTrue(pruned.events.isEmpty())
    }

    @Test
    fun enginesAccumulateAcrossChecks() {
        val first = run(listOf(cup[0]), emptyList(), now = 0)
        val later = run(listOf(Board(16002, "Omega 9", "Beta 2.0", "Test Cup")), listOf(WatchedEngine("alpha")), known = first.events, now = hour)
        assertEquals("Alpha 1.0", later.alerts.single().engine)
    }
}
