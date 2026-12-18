package io.github.cigizeta.alfiere.core.state

import io.github.cigizeta.alfiere.core.matching.matches
import io.github.cigizeta.alfiere.core.model.WatchedEngine
import io.github.cigizeta.alfiere.core.store.BoardRow

// The notification rule (the developer, 2026-12-18): a notification pops up when a watched engine
// starts playing an opponent in an event, and lists every game watched engines play now. Two engines
// that keep playing each other are one continuing state, so their next game is no news. A renamed
// event is a new event.

/**
 * A game a watched engine plays now. [isNew]: the previous check did not have its pairing.
 * [watchedBy]: the watch list's entries, as the user typed them, matching either engine.
 */
data class PlayingGame(
    val source: String,
    val event: String,
    val white: String,
    val black: String,
    val whiteWatched: Boolean,
    val blackWatched: Boolean,
    val link: String,
    val isNew: Boolean,
    val watchedBy: List<String> = emptyList(),
) {
    /** The game's pairing, the same from one check to the next. */
    val key: List<String> get() = pairing(source, event, white, black)
}

/** What makes a pairing: the source, the event and the two engines, whatever their colours. */
private fun pairing(source: String, event: String, white: String, black: String): List<String> =
    listOf(source, event) + listOf(sameEngine(white), sameEngine(black)).sorted()

/** Whether [now] holds the pairing [before] already showed, in the same game or a later one. */
fun samePairing(before: BoardRow, now: BoardRow): Boolean =
    pairing(before.source, before.event, before.white, before.black) ==
        pairing(now.source, now.event, now.white, now.black)

/**
 * The games watched engines play on [now]'s boards, each marked new unless one of [before]'s boards
 * held its pairing. New ones first, then by watched engine and event, as the Radar orders its rows.
 */
fun playingGames(before: List<BoardRow>, now: List<BoardRow>, watched: List<WatchedEngine>): List<PlayingGame> =
    now.mapNotNull { b ->
        val whiteWatched = watched.any { it.matches(b.white) }
        val blackWatched = watched.any { it.matches(b.black) }
        if (!whiteWatched && !blackWatched) return@mapNotNull null
        val watchedBy = watched.filter { it.matches(b.white) || it.matches(b.black) }.map { it.name.trim() }
        PlayingGame(b.source, b.event, b.white, b.black, whiteWatched, blackWatched, b.link, before.none { samePairing(it, b) }, watchedBy)
    }.sortedWith(compareBy({ !it.isNew }, { it.firstName().lowercase() }, { it.event.lowercase() }, { it.source }))

/** The engine a game sorts by: the watched one, or white when both are. */
private fun PlayingGame.firstName(): String = if (blackWatched && !whiteWatched) black else white

// The notification lists names, not games (the developer, 2026-12-06), the same on Windows and
// Android: a collapsed Android notification shows one line, and putting any one game there would
// privilege it, while alfiere cannot know which engine the user cares about most. The games,
// with opponents, colours and sources, are on the Radar, which a click on the notification opens.

const val NOTIFICATION_TITLE = "Engines playing now"

/**
 * The watch list's entries playing now, each once however many games it plays, sorted
 * alphabetically with case ignored: "Alpha, Coda, Fattorini". The platform cuts the line where
 * it runs out of room; [notificationCount] still tells how many.
 */
fun notificationNames(games: List<PlayingGame>): String = playingNames(games).joinToString(", ")

/** "3 engines", from two entries up; null for one, which the names line already shows whole. */
fun notificationCount(games: List<PlayingGame>): String? =
    playingNames(games).size.takeIf { it >= 2 }?.let { "$it engines" }

private fun playingNames(games: List<PlayingGame>): List<String> =
    games.flatMap { it.watchedBy }.distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
