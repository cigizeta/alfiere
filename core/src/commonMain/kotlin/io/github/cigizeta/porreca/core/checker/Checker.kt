package io.github.cigizeta.porreca.core.checker

import io.github.cigizeta.porreca.core.http.Fetched
import io.github.cigizeta.porreca.core.http.Http
import io.github.cigizeta.porreca.core.model.Alert
import io.github.cigizeta.porreca.core.model.WatchedEngine
import io.github.cigizeta.porreca.core.sources.ccrllive.FormatException
import io.github.cigizeta.porreca.core.sources.ccrllive.detect
import io.github.cigizeta.porreca.core.sources.ccrllive.parseBroadcasts
import io.github.cigizeta.porreca.core.sources.ccrllive.parseResults
import io.github.cigizeta.porreca.core.sources.ccrllive.standingsToFetch
import io.github.cigizeta.porreca.core.store.BoardRow
import io.github.cigizeta.porreca.core.store.SourceState
import io.github.cigizeta.porreca.core.store.Store
import kotlin.coroutines.cancellation.CancellationException

/**
 * Shows a check's new alerts to the user, all in one notification, however many; each app module
 * provides one (toast, Android notification). Never called with an empty list.
 */
fun interface Notifier {
    fun notify(alerts: List<Alert>)
}

/** A notification's text: a title and up to three lines, for one alert or several. */
fun notificationText(alerts: List<Alert>): Pair<String, List<String>> {
    if (alerts.size == 1) return alerts[0].engine to listOf("is playing in ${alerts[0].key.event}")
    val lines = alerts.take(3).map { "${it.engine} in ${it.key.event}" }
    val more = if (alerts.size > 3) listOf("and ${alerts.size - 3} more") else emptyList()
    return "${alerts.size} new events" to lines + more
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
 * One check, end to end: every source is read, alerts are recorded, then shown, and each source
 * writes one line to the check log, so the log shows background checks too. A source that fails
 * is marked and skipped; the others go on.
 */
class Checker(
    private val store: Store,
    private val http: Http,
    private val notifier: Notifier,
    private val clock: () -> Long,
) {
    suspend fun check(servers: List<TlcvServer> = listOf(TlcvServer.CCRL_LIVE)): List<SourceReport> {
        val watched = store.watched()
        val fresh = mutableListOf<Alert>()
        val reports = servers.map { server ->
            val report = try {
                checkTlcv(server, watched, fresh)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SourceReport(server.id, SourceState.UNAVAILABLE, "error: ${e.message ?: e::class.simpleName}")
            }
            if (report.state != SourceState.OK) store.setSource(server.id, report.state, clock())
            store.log(server.id, report.line, clock())
            report
        }
        // One notification for the whole check. Already recorded, so a failure here loses the
        // notification, never repeats it; the Events screen still shows the events as new.
        if (fresh.isNotEmpty()) runCatching { notifier.notify(fresh) }
        return reports
    }

    private suspend fun checkTlcv(server: TlcvServer, watched: List<WatchedEngine>, out: MutableList<Alert>): SourceReport {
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

        val detection = detect(server.id, base, boards, standings, known, watched, store.alertKeys(server.id), now)
        // Recorded before shown: a crash in between loses a notification rather than repeating one.
        val snapshot = boards.map { BoardRow(server.id, it.port, it.white, it.black, it.site, "$base/${it.port}", now) }
        val fresh = store.saveCheck(server.id, snapshot, detection.events, { "$base/${it.port}" }, detection.alerts, now)
        out += fresh

        val events = boards.map { it.site }.distinct().size
        val summary = "${plural(boards.size, "board")}, ${plural(events, "event")}"
        val news = if (fresh.isEmpty()) {
            "nothing new"
        } else {
            "new: " + fresh.joinToString(", ") { "${it.engine} in ${it.key.event}" }
        }
        return SourceReport(server.id, SourceState.OK, "$summary, $news")
    }
}

private fun plural(n: Int, word: String) = if (n == 1) "1 $word" else "$n ${word}s"
