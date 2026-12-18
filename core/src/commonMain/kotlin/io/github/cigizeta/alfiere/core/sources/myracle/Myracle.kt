package io.github.cigizeta.alfiere.core.sources.myracle

import io.github.cigizeta.alfiere.core.sources.FormatException
import io.github.cigizeta.alfiere.core.sources.ccrllive.FINISHED_KEPT_MS
import io.github.cigizeta.alfiere.core.sources.ccrllive.KnownEvent
import io.github.cigizeta.alfiere.core.store.BoardRow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// Myracle Broadcast's `GET /api/overview`, the JSON its own Tours Overview page polls: one object
// per tournament on air. Reduced to the fields the radar reads; everything else (FEN, clocks,
// evaluation, opening, last move) is ignored, so additions to the feed break nothing. Its live
// event stream is not used: it carries every move, and connecting lists the client as a visitor.

@Serializable
data class Overview(val events: List<OverviewEvent>)

@Serializable
data class OverviewEvent(
    /** A slug, such as "ece-26-10-gauntlet"; the viewer is `<base>/#e=<id>`. */
    val id: String,
    val title: String,
    val white: String = "",
    val black: String = "",
    /** Not started yet: the names on the board are not playing. */
    val soon: Boolean = false,
    /** No game running now. */
    val idle: Boolean = false,
    /** Non-empty once the current game is over. */
    val result: String = "",
    /** The current game's plies so far. */
    val plies: Int? = null,
    /** `[finished, total]` games of the event: the first tells one game from the next. */
    val done: List<Int> = emptyList(),
    val standings: Standings? = null,
)

@Serializable
data class Standings(
    /** The gauntlet engines: in the event even when off the board. */
    val gauntlets: List<String> = emptyList(),
    val rows: List<StandingRow> = emptyList(),
)

@Serializable
data class StandingRow(val name: String)

// The feed writes null for what an event lacks (no standings, no game count): read as absent.
private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

fun parseOverview(text: String): Overview =
    try {
        json.decodeFromString<Overview>(text)
    } catch (e: IllegalArgumentException) {
        // SerializationException, for a missing field or a wrong type, is one.
        throw FormatException("/api/overview: ${e.message}", e)
    }

/** One event's viewer, which is also its only board's. */
fun viewerLink(baseUrl: String, id: String): String = "${baseUrl.trimEnd('/')}/#e=$id"

/** Whether the event's board holds a game being played now. */
private fun OverviewEvent.playing(): Boolean =
    !soon && !idle && result.isEmpty() && white.isNotBlank() && black.isNotBlank()

/** What one check makes of the overview: the events to keep, and the games on the boards. */
class MyracleSnapshot(val events: Map<String, KnownEvent>, val boards: List<BoardRow>, val links: Map<String, String>)

/**
 * The overview as alfiere's events and boards, as a pure function. An event is identified by its
 * title, as ccrl.live's are by their name; its engines accumulate across checks (the board's
 * players, the gauntlet engines, the standings) so an engine stays in the event off the board.
 * An event no longer listed is finished, kept a week, then forgotten. [links] gives each event's
 * viewer, by title, for the events listed now.
 */
fun snapshot(source: String, baseUrl: String, overview: Overview, known: Map<String, KnownEvent>, now: Long): MyracleSnapshot {
    val events = mutableMapOf<String, KnownEvent>()
    val boards = mutableListOf<BoardRow>()
    val links = mutableMapOf<String, String>()

    overview.events.forEachIndexed { index, e ->
        val link = viewerLink(baseUrl, e.id)
        links[e.title] = link
        val named = listOf(e.white, e.black).filter { it.isNotBlank() } +
            e.standings?.gauntlets.orEmpty() +
            e.standings?.rows.orEmpty().map { it.name }
        events[e.title] = KnownEvent(
            name = e.title,
            // Myracle has no ports: one board per event, numbered by its place in the list.
            port = index,
            engines = (known[e.title]?.engines ?: emptySet()) + named.filter { it.isNotBlank() },
            standingsAt = now,
            finishedAt = null,
        )
        if (e.playing()) {
            val game = e.done.firstOrNull()?.toString() ?: ""
            boards += BoardRow(source, index, e.white, e.black, e.title, link, now, game, e.plies)
        }
    }
    for ((title, previous) in known) {
        if (title in events) continue
        val finishedAt = previous.finishedAt ?: now
        if (now - finishedAt < FINISHED_KEPT_MS) events[title] = previous.copy(finishedAt = finishedAt)
    }
    return MyracleSnapshot(events, boards, links)
}
