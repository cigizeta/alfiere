package io.github.cigizeta.alfiere.core.state

import io.github.cigizeta.alfiere.core.matching.matches
import io.github.cigizeta.alfiere.core.model.WatchedEngine
import io.github.cigizeta.alfiere.core.store.BoardRow

// The notification rule (the developer, 2026-12-05): a notification pops up when a watched engine
// starts a game alfiere has not seen before, and lists every game watched engines play now. A game
// is its source, its event and which game of the event it is; a renamed event is a new event.

/** A game a watched engine plays now. [isNew]: not seen by the previous check. */
data class PlayingGame(
    val source: String,
    val event: String,
    val white: String,
    val black: String,
    val whiteWatched: Boolean,
    val blackWatched: Boolean,
    val link: String,
    val isNew: Boolean,
) {
    /** The game itself, without what one check makes of it. */
    val key: List<String> get() = listOf(source, event, sameEngine(white), sameEngine(black))
}

/**
 * Whether [now] is the game [before] already showed. Same source, event, game marker and players
 * in the same colours, and no fewer plies: ccrl.live has no game number, so the next game of the
 * same pairing shows only by its ply count starting again.
 */
fun sameGame(before: BoardRow, now: BoardRow): Boolean =
    before.source == now.source &&
        before.event == now.event &&
        before.game == now.game &&
        sameEngine(before.white) == sameEngine(now.white) &&
        sameEngine(before.black) == sameEngine(now.black) &&
        (before.plies == null || now.plies == null || now.plies >= before.plies)

/**
 * The games watched engines play on [now]'s boards, each marked new unless one of [before]'s
 * boards held it. New games first, then by watched engine and event, as the Radar orders its rows.
 */
fun playingGames(before: List<BoardRow>, now: List<BoardRow>, watched: List<WatchedEngine>): List<PlayingGame> =
    now.mapNotNull { b ->
        val whiteWatched = watched.any { it.matches(b.white) }
        val blackWatched = watched.any { it.matches(b.black) }
        if (!whiteWatched && !blackWatched) return@mapNotNull null
        PlayingGame(b.source, b.event, b.white, b.black, whiteWatched, blackWatched, b.link, before.none { sameGame(it, b) })
    }.sortedWith(compareBy({ !it.isNew }, { it.firstName().lowercase() }, { it.event.lowercase() }, { it.source }))

/** The engine the line starts with: the watched one, or white when both or neither are. */
private fun PlayingGame.firstName(): String = if (blackWatched && !whiteWatched) black else white

const val NOTIFICATION_TITLE = "Engines playing now"

/**
 * How many games a notification lists before "and N more". Long engine names wrap to two lines,
 * and a Windows toast shows about four lines of text under its title.
 */
const val NOTIFICATION_GAMES = 2

/** "★ Fattorini vs Coda on tcec-chess.com": watched engines starred, a watched one first. */
fun gameLine(game: PlayingGame): String {
    fun name(engine: String, watched: Boolean) = if (watched) "★ $engine" else engine
    val white = name(game.white, game.whiteWatched)
    val black = name(game.black, game.blackWatched)
    val (first, second) = if (game.blackWatched && !game.whiteWatched) black to white else white to black
    return "$first vs $second on ${game.source}"
}

/** The notification's lines under its title: at most [NOTIFICATION_GAMES] games, then "and N more". */
fun notificationLines(games: List<PlayingGame>): List<String> {
    val more = games.size - NOTIFICATION_GAMES
    return games.take(NOTIFICATION_GAMES).map(::gameLine) + if (more > 0) listOf("and $more more") else emptyList()
}
