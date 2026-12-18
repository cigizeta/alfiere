package io.github.cigizeta.alfiere.core.state

import io.github.cigizeta.alfiere.core.model.WatchedEngine
import io.github.cigizeta.alfiere.core.store.BoardRow
import io.github.cigizeta.alfiere.core.store.EventRow
import kotlin.test.Test
import kotlin.test.assertEquals

class StateTest {
    private val watched = listOf(WatchedEngine("fattorini"))

    // CCRL's standings name and the engine's own UCI name on the board.
    private val standings = "FATTORINI 2026.11.0 64-BIT"
    private val uci = "Fattorini 2026.11.0 lc0-psq-threats-screlu-g1-r1@tuned v2026.11.0"

    private fun event(name: String, vararg engines: String) =
        EventRow("ccrl.live", name, "https://ccrl.live/", engines.toSet(), finished = false)

    private fun board(white: String, black: String, event: String) =
        BoardRow("ccrl.live", 16001, white, black, event, "https://ccrl.live/16001", 0)

    @Test
    fun aStandingsNameIsNotOffTheBoardWhenItsEngineIsPlayingInTheSameEvent() {
        val states = engineStates(
            listOf(event("Alley", standings, uci, "Aconcagua 6.0.0")),
            listOf(board("Aconcagua 6.0.0", uci, "Alley")),
            watched,
        )
        assertEquals(listOf(true), states.map { it.playing })
    }

    @Test
    fun playingInOneEventLeavesTheOffBoardRowInAnother() {
        val states = engineStates(
            listOf(event("Alley", standings, uci, "Aconcagua 6.0.0"), event("Cup", standings, "Coda")),
            listOf(board("Aconcagua 6.0.0", uci, "Alley")),
            watched,
        )
        assertEquals(listOf("Alley" to true, "Cup" to false), states.map { it.event to it.playing }.sortedBy { it.first })
    }

    @Test
    fun bothSpellingsOffTheBoardAreOneRowPerEvent() {
        val states = engineStates(
            listOf(event("Alley", standings, uci, "Aconcagua 6.0.0"), event("Gauntlet", uci, "Maharajah 1.5.0")),
            listOf(board("Maharajah 1.5.0", "Critter 0.90", "Gauntlet")),
            watched,
        )
        assertEquals(
            listOf("Alley" to standings, "Gauntlet" to uci),
            states.map { it.event to it.engine }.sortedBy { it.first },
        )
    }

    // The UCI name's build string ("lc0-psq-...") matches one more entry than the standings name.
    private val withLc0 = listOf(WatchedEngine("fattorini"), WatchedEngine("lc0"))

    @Test
    fun aBuildStringMatchingAnotherEntryDoesNotSplitTheRow() {
        val states = engineStates(listOf(event("Alley", standings, uci, "Aconcagua 6.0.0")), emptyList(), withLc0)
        assertEquals(listOf(standings), states.map { it.engine })
    }

    @Test
    fun theOtherEntrysOwnEngineKeepsItsRow() {
        val states = engineStates(listOf(event("Alley", standings, uci, "LC0 0.31.2 64-BIT")), emptyList(), withLc0)
        assertEquals(listOf(standings, "LC0 0.31.2 64-BIT"), states.map { it.engine })
    }
}
