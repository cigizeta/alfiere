package io.github.cigizeta.porreca.core.checker

import io.github.cigizeta.porreca.core.http.Fetched
import io.github.cigizeta.porreca.core.http.Http
import io.github.cigizeta.porreca.core.model.WatchedEngine
import io.github.cigizeta.porreca.core.sources.ccrllive.FormatException
import io.github.cigizeta.porreca.core.sources.ccrllive.detect
import io.github.cigizeta.porreca.core.sources.ccrllive.parseBroadcasts
import io.github.cigizeta.porreca.core.sources.ccrllive.parseResults
import io.github.cigizeta.porreca.core.sources.ccrllive.standingsToFetch
import io.github.cigizeta.porreca.core.state.StateChange
import io.github.cigizeta.porreca.core.state.changes
import io.github.cigizeta.porreca.core.state.engineStates
import io.github.cigizeta.porreca.core.store.BoardRow
import io.github.cigizeta.porreca.core.store.SourceState
import io.github.cigizeta.porreca.core.store.Store
import kotlin.coroutines.cancellation.CancellationException

/**
 * Shows a check's state changes to the user, all in one notification, however many; each app
 * module provides one (toast, Android notification). Never called with an empty list.
 */
fun interface Notifier {
    fun notify(changes: List<StateChange>)
}

/** A node-tlcv server: ccrl.live, or a custom one. [id] names it in events and alerts. */
data class TlcvServer(val id: String, val baseUrl: String) {
    companion object {
        val CCRL_LIVE = TlcvServer("ccrl.live", "https://ccrl.live")
    }
}

/** What one check found on one source. [line] is what the check log shows. */
data class SourceReport(val source: String, val state: SourceState, val line: String)

/**
 * One check, end to end: every source is read and saved, and the state (one row per running event
 * and watched engine) is compared with the previous check's; any difference goes to the notifier.
 * Each source writes one line to the check log. A source that fails is marked and skipped, its
 * state kept; the others go on.
 */
class Checker(
    private val store: Store,
    private val http: Http,
    private val notifier: Notifier,
    private val clock: () -> Long,
) {
    suspend fun check(servers: List<TlcvServer> = listOf(TlcvServer.CCRL_LIVE)): List<SourceReport> {
        val watched = store.watched()
        val found = mutableListOf<StateChange>()
        val reports = servers.map { server ->
            val report = try {
                checkTlcv(server, watched, found)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SourceReport(server.id, SourceState.UNAVAILABLE, "error: ${e.message ?: e::class.simpleName}")
            }
            if (report.state != SourceState.OK) store.setSource(server.id, report.state, clock())
            store.log(server.id, report.line, clock())
            report
        }
        // One notification for the whole check. The new state is already saved, so a failure
        // here loses the notification, never repeats it.
        if (found.isNotEmpty()) runCatching { notifier.notify(found) }
        return reports
    }

    /** The state of one source, with the current watch list on both sides of a comparison. */
    private fun stateOf(source: String, watched: List<WatchedEngine>) =
        engineStates(
            store.allEvents().filter { it.source == source },
            store.boards().filter { it.source == source },
            watched,
        )

    private suspend fun checkTlcv(server: TlcvServer, watched: List<WatchedEngine>, out: MutableList<StateChange>): SourceReport {
        val now = clock()
        val base = server.baseUrl.trimEnd('/')

        val boards = when (val r = http.get("$base/broadcasts")) {
            is Fetched.Ok -> try {
                parseBroadcasts(r.body)
            } catch (e: FormatException) {
                return SourceReport(server.id, SourceState.FORMAT_CHANGED, "format changed? ${e.message}")
            }
            Fetched.NotFound -> return SourceReport(server.id, SourceState.UNAVAILABLE, "unavailable (HTTP 404)")
            is Fetched.Failed -> return SourceReport(server.id, SourceState.UNAVAILABLE, "unavailable (${r.reason})")
        }

        val known = store.knownEvents(server.id)
        val standings = standingsToFetch(boards, known, now).mapValues { (_, port) ->
            when (val r = http.get("$base/broadcasts/$port/results")) {
                is Fetched.Ok -> try {
                    parseResults(r.body)
                } catch (_: FormatException) {
                    null
                }
                Fetched.NotFound -> emptyList()
                is Fetched.Failed -> null
            }
        }

        val before = stateOf(server.id, watched)
        val detection = detect(server.id, base, boards, standings, known, watched, store.alertKeys(server.id), now)
        val snapshot = boards.map { BoardRow(server.id, it.port, it.white, it.black, it.site, "$base/${it.port}", now) }
        store.saveCheck(server.id, snapshot, detection.events, { "$base/${it.port}" }, detection.alerts, now)
        val diff = changes(before, stateOf(server.id, watched))
        out += diff

        val events = boards.map { it.site }.distinct().size
        val summary = "${plural(boards.size, "board")}, ${plural(events, "event")}"
        val news = if (diff.isEmpty()) {
            "no change"
        } else {
            diff.joinToString(", ") { "${it.engine}, ${it.event}: ${it.status}" }
        }
        return SourceReport(server.id, SourceState.OK, "$summary, $news")
    }
}

private fun plural(n: Int, word: String) = if (n == 1) "1 $word" else "$n ${word}s"
