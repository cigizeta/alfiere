package io.github.cigizeta.alfiere.core.state

import io.github.cigizeta.alfiere.core.matching.key
import io.github.cigizeta.alfiere.core.matching.matches
import io.github.cigizeta.alfiere.core.model.WatchedEngine
import io.github.cigizeta.alfiere.core.store.BoardRow
import io.github.cigizeta.alfiere.core.store.EventRow

/**
 * One watched engine in one running event: the Radar screen's row, and the unit of the state a
 * check compares with the previous one. [opponents] is empty when the engine is off the board;
 * [link] is its game's board when playing, else the event's.
 */
data class EngineState(
    val source: String,
    val event: String,
    val engine: String,
    val opponents: List<String>,
    val link: String,
) {
    val playing: Boolean get() = opponents.isNotEmpty()

    /** The row's identity across checks: the same engine in the same event. */
    val key: Triple<String, String, String> get() = Triple(source, event, sameEngine(engine))

    /** "vs X" or "off the board". */
    val status: String get() = if (playing) opponents.joinToString(", ") { "vs $it" } else "off the board"
}

/** One name per engine: boards and standings differ in case and in a trailing " 64-bit". */
fun sameEngine(name: String): String = name.trim().lowercase().removeSuffix(" 64-bit").trimEnd()

/** The state: one row per (running event, watched engine), by engine, playing first, then by event. */
fun engineStates(events: List<EventRow>, boards: List<BoardRow>, watched: List<WatchedEngine>): List<EngineState> =
    events.filter { !it.finished }.flatMap { e ->
        val eventBoards = boards.filter { it.source == e.source && it.event == e.name }
        val onBoards = boards.filter { it.source == e.source }.flatMap { listOf(it.white, it.black) }.toSet()
        // An engine's name as the event writes it. Boards carry the name the engine reports in its
        // game headers ("Coda 0.9.5"); standings carry CCRL's own ("CODA 0.9.5 64-BIT"), the
        // precise one. So a spelling found in the event but on no board, a standings name, wins.
        fun canonical(name: String): String {
            val spellings = e.engines.filter { sameEngine(it) == sameEngine(name) }
            return spellings.filter { it !in onBoards }.maxByOrNull { it.length } ?: name
        }
        // CCRL's standings name and the engine's own UCI name on the board share no key
        // ("FATTORINI 2026.11.0 64-BIT", "Fattorini 2026.11.0 lc0-..."), so they are never compared
        // with each other: a standings name is not off the board when a watch-list entry matching
        // it matches a board of this same event. Per event: playing elsewhere does not count.
        fun onABoardHere(name: String): Boolean = watched.filter { it.matches(name) }.any { w ->
            eventBoards.any { w.matches(it.white) || w.matches(it.black) }
        }
        val rows = e.engines
            .filter { name -> watched.any { it.matches(name) } }
            .groupBy(::sameEngine)
            .mapNotNull { (key, spellings) ->
                val games = eventBoards.filter { sameEngine(it.white) == key || sameEngine(it.black) == key }
                val name = canonical(spellings.first())
                if (games.isEmpty()) {
                    if (onABoardHere(name)) null else EngineState(e.source, e.name, name, emptyList(), e.link)
                } else {
                    val opponents = games.map { canonical(if (sameEngine(it.white) == key) it.black else it.white) }
                    EngineState(e.source, e.name, name, opponents, games.first().link)
                }
            }
        // Off the board, the two spellings would be two rows for one engine. So rows matching the
        // same watch-list entries are one row, named by a spelling on no board now if any (the
        // standings'), else the shortest, as UCI names carry build strings. And a row is dropped
        // when another matches a subset of its entries: a UCI name's build string can match one
        // more entry ("lc0" in "Fattorini 2026.11.0 lc0-psq-..."). Merging rows that only share
        // an entry instead would fuse Fattorini with Lc0 itself.
        val (playing, off) = rows.partition { it.playing }
        val merged = off
            .groupBy { r -> watched.filter { it.matches(r.engine) }.map { it.key() }.toSet() }
            .map { (entries, same) ->
                entries to same.minWith(compareBy({ it.engine in onBoards }, { it.engine.length }, { it.engine }))
            }
        playing + merged
            .filterNot { (entries, _) -> merged.any { (other, _) -> other != entries && entries.containsAll(other) } }
            .map { it.second }
    }.sortedWith(compareBy({ it.engine.lowercase() }, { !it.playing }, { it.event.lowercase() }, { it.engine }, { it.event }))

/**
 * A row that appeared, changed, or disappeared ([now] null: the event is over for it). Written to
 * the check log only: notifications follow games (Games.kt), not rows.
 */
data class StateChange(val before: EngineState?, val now: EngineState?) {
    private val row: EngineState get() = now ?: before!!
    val engine: String get() = row.engine
    val event: String get() = row.event
    val link: String get() = row.link

    /** What the row is now: "vs X", "off the board", or "event over". */
    val status: String get() = now?.status ?: "event over"
}

/** The rows that differ between two states; opponents' order does not count. */
fun changes(before: List<EngineState>, now: List<EngineState>): List<StateChange> {
    val old = before.associateBy { it.key }
    val new = now.associateBy { it.key }
    val appearedOrChanged = now.filter { n ->
        val o = old[n.key]
        o == null || o.opponents.map(::sameEngine).toSet() != n.opponents.map(::sameEngine).toSet()
    }.map { StateChange(old[it.key], it) }
    val gone = before.filter { it.key !in new }.map { StateChange(it, null) }
    return appearedOrChanged + gone
}
