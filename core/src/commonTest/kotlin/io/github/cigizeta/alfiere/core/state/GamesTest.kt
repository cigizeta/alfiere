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
        game: String = "16001",
        plies: Int? = 10,
        source: String = "ccrl.live",
        port: Int = 16001,
    ) = BoardRow(source, port, white, black, event, "https://ccrl.live/$port", 0, game, plies)

    private fun isNew(before: BoardRow?, now: BoardRow): Boolean =
        playingGames(listOfNotNull(before), listOf(now), watched).single().isNew

    @Test
    fun aGameSeenBeforeIsNotNew() {
        assertFalse(isNew(board(plies = 10), board(plies = 30)))
        // Spelling does not count, as on the Radar.
        assertFalse(isNew(board(white = "Fattorini 1"), board(white = "FATTORINI 1 64-BIT")))
    }

    @Test
    fun theFirstSightIsNew() {
        assertTrue(isNew(null, board()))
    }

    @Test
    fun colourSwapIsANewGame() {
        assertTrue(isNew(board(), board(white = "Coda", black = "Fattorini 1")))
    }

    @Test
    fun aDroppingPlyCountIsANewGame() {
        assertTrue(isNew(board(plies = 120), board(plies = 4)))
    }

    @Test
    fun anotherGameNumberIsANewGame() {
        // TCEC numbers its games; Myracle counts finished ones.
        assertTrue(isNew(board(source = "tcec-chess.com", game = "88", plies = null), board(source = "tcec-chess.com", game = "89", plies = null)))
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
        val old = board(white = "Fattorini 1", black = "Alpha", port = 1, game = "1")
        val fresh = board(white = "Zeta", black = "Fattorini 1", port = 2, game = "2")
        val games = playingGames(listOf(old), listOf(old, fresh), watched)
        assertEquals(listOf(true, false), games.map { it.isNew })
    }

    @Test
    fun theWatchedEngineComesFirstAndIsStarred() {
        val game = playingGames(emptyList(), listOf(board(white = "Coda", black = "Fattorini 1")), watched).single()
        assertEquals("★ Fattorini 1 vs Coda on ccrl.live", gameLine(game))
    }

    @Test
    fun bothWatchedKeepsTheColours() {
        val both = listOf(WatchedEngine("fattorini"), WatchedEngine("coda"))
        val game = playingGames(emptyList(), listOf(board(white = "Coda", black = "Fattorini 1")), both).single()
        assertEquals("★ Coda vs ★ Fattorini 1 on ccrl.live", gameLine(game))
    }

    @Test
    fun linesStopAtTwoThenSayHowManyMore() {
        val boards = (1..5).map { board(white = "Fattorini $it", port = it, game = "$it") }
        val lines = notificationLines(playingGames(emptyList(), boards, watched))
        assertEquals(3, lines.size)
        assertEquals("and 3 more", lines.last())

        val two = notificationLines(playingGames(emptyList(), boards.take(2), watched))
        assertEquals(2, two.size)
    }
}
