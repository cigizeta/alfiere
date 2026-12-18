package io.github.cigizeta.alfiere.core.state

import io.github.cigizeta.alfiere.core.model.WatchedEngine
import io.github.cigizeta.alfiere.core.store.BoardRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GamesTest {
    private val watched = listOf(WatchedEngine("fattorini"))

    private fun board(
        white: String = "Fattorini 1",
        black: String = "Coda",
        event: String = "Test Cup",
        source: String = "ccrl.live",
        port: Int = 16001,
    ) = BoardRow(source, port, white, black, event, "https://ccrl.live/$port", 0)

    private fun isNew(before: BoardRow?, now: BoardRow): Boolean =
        playingGames(listOfNotNull(before), listOf(now), watched).single().isNew

    @Test
    fun aPairingSeenBeforeIsNotNew() {
        assertFalse(isNew(board(), board()))
        // Nor on another board of the event.
        assertFalse(isNew(board(port = 16001), board(port = 16002)))
        // Spelling does not count, as on the Radar.
        assertFalse(isNew(board(white = "Fattorini 1"), board(white = "FATTORINI 1 64-BIT")))
    }

    @Test
    fun theFirstSightIsNew() {
        assertTrue(isNew(null, board()))
    }

    @Test
    fun aColourSwapIsNotNew() {
        val swapped = board(white = "Coda", black = "Fattorini 1")
        assertFalse(isNew(board(), swapped))
        assertEquals(
            playingGames(emptyList(), listOf(board()), watched).single().key,
            playingGames(emptyList(), listOf(swapped), watched).single().key,
        )
    }

    @Test
    fun aNewOpponentIsNew() {
        assertTrue(isNew(board(black = "Coda"), board(black = "Zeta")))
    }

    @Test
    fun theSamePairingOnAnotherSourceIsNew() {
        assertTrue(isNew(board(), board(source = "tcec-chess.com")))
    }

    @Test
    fun aRenamedEventIsANewEvent() {
        assertTrue(isNew(board(event = "Test Cup"), board(event = "Test Cup, round 2")))
    }

    @Test
    fun gamesWithoutAWatchedEngineAreLeftOut() {
        assertTrue(playingGames(emptyList(), listOf(board(white = "Alpha", black = "Beta")), watched).isEmpty())
    }

    @Test
    fun newGamesComeFirst() {
        val old = board(white = "Fattorini 1", black = "Alpha", port = 1)
        val fresh = board(white = "Zeta", black = "Fattorini 1", port = 2)
        val games = playingGames(listOf(old), listOf(old, fresh), watched)
        assertEquals(listOf(true, false), games.map { it.isNew })
    }

    @Test
    fun theNamesAreTheWatchEntriesAsTyped() {
        val list = listOf(WatchedEngine("Fattorini"), WatchedEngine("Coda"), WatchedEngine("Zeta"))
        val games = playingGames(emptyList(), listOf(board(white = "CODA 2", black = "Fattorini 1.2")), list)
        assertEquals("Coda, Fattorini", notificationNames(games))
    }

    @Test
    fun aNameShowsOnceHoweverManyGamesItPlays() {
        val boards = (1..3).map { board(white = "Fattorini $it", port = it) }
        val games = playingGames(emptyList(), boards, listOf(WatchedEngine("Fattorini")))
        assertEquals("Fattorini", notificationNames(games))
        assertEquals(null, notificationCount(games))
    }

    @Test
    fun namesAreAlphabeticalWithCaseIgnored() {
        val list = listOf(WatchedEngine("zeta"), WatchedEngine("Coda"), WatchedEngine("alpha"))
        val boards = listOf(
            board(white = "Zeta 1", black = "Other", port = 1),
            board(white = "Coda 2", black = "Alpha 3", port = 2),
        )
        val games = playingGames(emptyList(), boards, list)
        assertEquals("alpha, Coda, zeta", notificationNames(games))
        assertEquals("3 engines", notificationCount(games))
    }
}
