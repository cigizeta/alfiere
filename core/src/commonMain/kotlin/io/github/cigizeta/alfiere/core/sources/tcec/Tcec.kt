package io.github.cigizeta.alfiere.core.sources.tcec

import io.github.cigizeta.alfiere.core.sources.FormatException
import io.github.cigizeta.alfiere.core.sources.ccrllive.FINISHED_KEPT_MS
import io.github.cigizeta.alfiere.core.sources.ccrllive.KnownEvent
import io.github.cigizeta.alfiere.core.store.BoardRow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// TCEC's static feeds, as its own viewer reads them: `schedule.json` (one entry per game of the
// current event, about 8 KB) and `crosstable.json` (the event's name and engines, about 5 KB).
// Reduced to the fields the radar reads, so additions break nothing. Never `live.json`: it is the
// current game with every move, FEN and PV, megabytes long, a move stream.

@Serializable
data class ScheduleEntry(
    // Required: an entry without them would be a format change, never a game to report.
    @SerialName("White") val white: String,
    @SerialName("Black") val black: String,
    /** The game's number in the event, from 1. */
    @SerialName("Game") val game: Int? = null,
    /** "1-0", "1/2-1/2"...; missing, empty or "*" while unplayed or in progress. */
    @SerialName("Result") val result: String? = null,
    /** "18:04:34 on 2026.11.23", UTC; missing until the game starts (seen 2026-12-05). */
    @SerialName("Start") val start: String? = null,
) {
    val finished: Boolean get() = !result.isNone()
    val started: Boolean get() = !start.isNone()
}

@Serializable
data class Crosstable(
    @SerialName("Event") val event: String,
    /** The engines' full names, spelled as in the schedule. */
    @SerialName("Order") val order: List<String>,
)

private fun String?.isNone(): Boolean = this == null || isBlank() || trim() == "*"

private val json = Json { ignoreUnknownKeys = true }

fun parseSchedule(text: String): List<ScheduleEntry> =
    try {
        json.decodeFromString<List<ScheduleEntry>>(text)
    } catch (e: IllegalArgumentException) {
        throw FormatException("schedule.json: ${e.message}", e)
    }

fun parseCrosstable(text: String): Crosstable =
    try {
        json.decodeFromString<Crosstable>(text)
    } catch (e: IllegalArgumentException) {
        throw FormatException("crosstable.json: ${e.message}", e)
    }

/** TCEC's viewer has one address: it shows the current game, or the last one. */
fun viewerLink(baseUrl: String): String = baseUrl.trimEnd('/')

/** What one check makes of the two feeds: the events to keep and the board, if a game is on. */
class TcecSnapshot(val events: Map<String, KnownEvent>, val boards: List<BoardRow>)

/**
 * The two feeds as alfiere's events and boards, as a pure function. TCEC plays one event and one
 * game at a time, and the schedule says what is played and what is left: the event runs while a
 * game has no result, and the game started without a result is the one on the board. Engines
 * accumulate across checks, as on the other sources. A finished event is kept a week, then
 * forgotten.
 *
 * Null when the two feeds disagree: read a moment apart, they can straddle a new event, so the
 * check keeps the previous state and tries again next time.
 */
fun snapshot(
    source: String,
    baseUrl: String,
    schedule: List<ScheduleEntry>,
    crosstable: Crosstable,
    known: Map<String, KnownEvent>,
    now: Long,
): TcecSnapshot? {
    val scheduled = schedule.flatMap { listOf(it.white, it.black) }.filter { it.isNotBlank() }.toSet()
    if (scheduled.isNotEmpty() && crosstable.order.isNotEmpty() && scheduled.none { it in crosstable.order }) return null

    val link = viewerLink(baseUrl)
    val events = mutableMapOf<String, KnownEvent>()
    val boards = mutableListOf<BoardRow>()
    val name = crosstable.event

    if (schedule.any { !it.finished }) {
        events[name] = KnownEvent(
            name = name,
            // One board, so one port.
            port = 0,
            engines = (known[name]?.engines ?: emptySet()) + crosstable.order.filter { it.isNotBlank() } + scheduled,
            standingsAt = now,
            finishedAt = null,
        )
        val game = schedule.firstOrNull { it.started && !it.finished && it.white.isNotBlank() && it.black.isNotBlank() }
        if (game != null) boards += BoardRow(source, 0, game.white, game.black, name, link, now, game.game?.toString() ?: "")
    }
    for ((title, previous) in known) {
        if (title in events) continue
        val finishedAt = previous.finishedAt ?: now
        if (now - finishedAt < FINISHED_KEPT_MS) events[title] = previous.copy(finishedAt = finishedAt)
    }
    return TcecSnapshot(events, boards)
}
