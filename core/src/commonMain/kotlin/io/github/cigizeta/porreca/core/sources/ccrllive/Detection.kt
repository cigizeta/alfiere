package io.github.cigizeta.porreca.core.sources.ccrllive

import io.github.cigizeta.porreca.core.matching.key
import io.github.cigizeta.porreca.core.matching.matches
import io.github.cigizeta.porreca.core.model.Alert
import io.github.cigizeta.porreca.core.model.AlertKey
import io.github.cigizeta.porreca.core.model.WatchedEngine

// Detection for a node-tlcv server, as pure functions: a check fetches /broadcasts, asks
// standingsToFetch which /results to read, fetches them, then calls detect. No I/O here, so every
// case is a unit test.

/** Standings are re-read this often while an event runs, to catch engines that join late. */
const val STANDINGS_MAX_AGE_MS: Long = 6 * 60 * 60 * 1000L

/** A finished event stays listed (greyed) this long, then is forgotten. Its alerts stay. */
const val FINISHED_KEPT_MS: Long = 7 * 24 * 60 * 60 * 1000L

/** What porreca remembers of one event between checks. */
data class KnownEvent(
    val name: String,
    /** The board whose viewer the alerts link to. */
    val port: Int,
    /** Every engine seen in the event: board players and standings. */
    val engines: Set<String>,
    /** When the standings were last read successfully; null if never. */
    val standingsAt: Long?,
    /** When the event left every board; null while it runs. */
    val finishedAt: Long?,
)

/** Standings of one event, as fetched for [standingsToFetch]: null when the fetch failed. */
typealias FetchedStandings = Map<String, List<String>?>

/**
 * The events whose standings should be read now, each with the port to read them from: events not
 * seen before, and those whose standings are older than [STANDINGS_MAX_AGE_MS] or were never read.
 */
fun standingsToFetch(boards: List<Board>, known: Map<String, KnownEvent>, now: Long): Map<String, Int> =
    eventPorts(boards).filter { (event, _) ->
        val at = known[event]?.standingsAt
        at == null || now - at >= STANDINGS_MAX_AGE_MS
    }

class Detection(val events: Map<String, KnownEvent>, val alerts: List<Alert>)

/**
 * One check's outcome. [standings] holds what was fetched for [standingsToFetch]: a list (empty
 * for a 404) or null for a failure, retried at the next check. [alerted] holds every alert ever
 * sent, so nothing alerts twice, also for an event that finished and came back.
 */
fun detect(
    source: String,
    baseUrl: String,
    boards: List<Board>,
    standings: FetchedStandings,
    known: Map<String, KnownEvent>,
    watched: List<WatchedEngine>,
    alerted: Set<AlertKey>,
    now: Long,
): Detection {
    val running = eventPorts(boards)
    val events = mutableMapOf<String, KnownEvent>()

    for ((event, port) in running) {
        val previous = known[event]
        val players = boards.filter { it.site == event }.flatMap { listOf(it.white, it.black) }
        val fetched = standings[event]
        events[event] = KnownEvent(
            name = event,
            port = previous?.port?.takeIf { p -> boards.any { it.port == p && it.site == event } } ?: port,
            engines = (previous?.engines ?: emptySet()) + players + (fetched ?: emptyList()),
            standingsAt = if (fetched != null) now else previous?.standingsAt,
            finishedAt = null,
        )
    }
    for ((event, previous) in known) {
        if (event in running) continue
        val finishedAt = previous.finishedAt ?: now
        if (now - finishedAt < FINISHED_KEPT_MS) events[event] = previous.copy(finishedAt = finishedAt)
    }

    val alerts = mutableListOf<Alert>()
    val sent = alerted.toMutableSet()
    for (event in events.values) {
        if (event.finishedAt != null) continue
        for (entry in watched) {
            val key = AlertKey(source, event.name, entry.key())
            if (key in sent) continue
            val engine = event.engines.sorted().firstOrNull { entry.matches(it) } ?: continue
            alerts += Alert(key, engine, "${baseUrl.trimEnd('/')}/${event.port}")
            sent += key
        }
    }
    return Detection(events, alerts)
}

/** Each running event with the lowest port showing it, so links are stable between checks. */
private fun eventPorts(boards: List<Board>): Map<String, Int> =
    boards.groupBy { it.site }.mapValues { (_, b) -> b.minOf { it.port } }
