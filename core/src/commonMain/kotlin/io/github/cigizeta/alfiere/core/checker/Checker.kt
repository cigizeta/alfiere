package io.github.cigizeta.alfiere.core.checker

import io.github.cigizeta.alfiere.core.http.Fetched
import io.github.cigizeta.alfiere.core.http.Http
import io.github.cigizeta.alfiere.core.http.pauseUntil
import io.github.cigizeta.alfiere.core.model.WatchedEngine
import io.github.cigizeta.alfiere.core.sources.FormatException
import io.github.cigizeta.alfiere.core.sources.ccrllive.detect
import io.github.cigizeta.alfiere.core.sources.myracle.parseOverview
import io.github.cigizeta.alfiere.core.sources.myracle.snapshot
import io.github.cigizeta.alfiere.core.sources.tcec.parseCrosstable as parseTcecCrosstable
import io.github.cigizeta.alfiere.core.sources.tcec.parseSchedule as parseTcecSchedule
import io.github.cigizeta.alfiere.core.sources.tcec.snapshot as tcecSnapshot
import io.github.cigizeta.alfiere.core.sources.tcec.viewerLink as tcecViewerLink
import io.github.cigizeta.alfiere.core.sources.ccrllive.parseBroadcasts
import io.github.cigizeta.alfiere.core.sources.ccrllive.parseResults
import io.github.cigizeta.alfiere.core.sources.ccrllive.standingsToFetch
import io.github.cigizeta.alfiere.core.state.PlayingGame
import io.github.cigizeta.alfiere.core.state.StateChange
import io.github.cigizeta.alfiere.core.state.playingGames
import io.github.cigizeta.alfiere.core.state.changes
import io.github.cigizeta.alfiere.core.state.engineStates
import io.github.cigizeta.alfiere.core.store.BoardRow
import io.github.cigizeta.alfiere.core.store.SourceState
import io.github.cigizeta.alfiere.core.store.Store
import kotlin.coroutines.cancellation.CancellationException

/**
 * alfiere's one notification, listing the games watched engines play now; each app module
 * provides one (toast, Android notification). It never promises a game that is over.
 */
interface Notifier {
    /** Shows [games] (never empty), replacing the notification, as [delivery] says. */
    fun show(games: List<PlayingGame>, delivery: Delivery)

    /** Removes the notification: no watched engine plays any more. */
    fun clear()
}

/** How a notification arrives. */
enum class Delivery {
    /** A new game, found by an automatic check: it pops up, with a sound. */
    POP_UP,

    /**
     * A new game, found by a check the user asked for (the developer, 2026-12-05): the answer is
     * on the Radar already, so it is posted without a pop-up or a sound, for when alfiere is left.
     */
    QUIET,

    /**
     * Games only ended: updated without a pop-up, and only if still showing, so a dismissed
     * notification stays dismissed until the next new game.
     */
    UPDATE,
}

/** A source alfiere checks; [id] names it in events, and on the Radar screen's buttons. */
sealed interface Source {
    val id: String
    val baseUrl: String
}

/** A node-tlcv server: ccrl.live, or a custom one. */
data class TlcvServer(override val id: String, override val baseUrl: String) : Source {
    companion object {
        val CCRL_LIVE = TlcvServer("ccrl.live", "https://ccrl.live")
    }
}

/** A Myracle Broadcast site, read through its `/api/overview`. */
data class MyracleServer(override val id: String, override val baseUrl: String) : Source {
    companion object {
        val MYRACLE = MyracleServer("myracle.cc", "https://myracle.cc")
    }
}

/** TCEC, read through its `schedule.json` and `crosstable.json`. */
data class TcecServer(override val id: String, override val baseUrl: String) : Source {
    companion object {
        val TCEC = TcecServer("tcec-chess.com", "https://tcec-chess.com")
    }
}

/** The sources alfiere checks. */
val DEFAULT_SOURCES: List<Source> = listOf(TlcvServer.CCRL_LIVE, MyracleServer.MYRACLE, TcecServer.TCEC)

/**
 * What one check found on one source. [line] is what the check log shows; [pausedUntil] is set
 * while the source is paused after a pushback.
 */
data class SourceReport(val source: String, val state: SourceState, val line: String, val pausedUntil: Long? = null)

/** A source answered 429 or 503: its check stops, nothing saved, and it is paused until [until]. */
private class PushedBack(val until: Long, val reason: String) : Exception(reason)

/**
 * One check, end to end: every source is read and saved, then the games watched engines play are
 * compared with the previous check's. A new game pops up the notification; games that only ended
 * update it silently, or remove it when none is left. Each source writes one line to the check
 * log, its state changes included. A source that fails is marked and skipped, its boards kept;
 * the others go on. A source that pushes back (429 or 503) is also paused, until its
 * `Retry-After`: no check reads it before then, "Check now" included, since a pause asked is a
 * pause honored. The watch list is the current one on both sides, so editing it notifies nothing.
 */
class Checker(
    private val store: Store,
    private val http: Http,
    private val notifier: Notifier,
    private val clock: () -> Long,
) {
    /** [manual]: the user asked for it ("Check now", a pull), so a new game does not pop up. */
    suspend fun check(servers: List<Source> = DEFAULT_SOURCES, manual: Boolean = false): List<SourceReport> {
        val watched = store.watched()
        val boardsBefore = store.boards()
        val reports = servers.map { server ->
            val paused = store.pausedUntil(server.id, clock())
            val report = if (paused != null) {
                SourceReport(server.id, SourceState.UNAVAILABLE, "paused for ${minutesUntil(paused)}", paused)
            } else try {
                when (server) {
                    is TlcvServer -> checkTlcv(server, watched)
                    is MyracleServer -> checkMyracle(server, watched)
                    is TcecServer -> checkTcec(server, watched)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: PushedBack) {
                SourceReport(server.id, SourceState.UNAVAILABLE, "${e.reason}, paused for ${minutesUntil(e.until)}", e.until)
            } catch (e: Exception) {
                SourceReport(server.id, SourceState.UNAVAILABLE, "error: ${e.message ?: e::class.simpleName}")
            }
            if (report.state != SourceState.OK) store.setSource(server.id, report.state, clock(), report.pausedUntil)
            store.log(server.id, report.line, clock())
            report
        }
        // One notification for the whole check. The new boards are already saved, so a failure
        // here loses the notification, never repeats it.
        runCatching { notify(boardsBefore, store.boards(), watched, manual) }
        return reports
    }

    private fun notify(before: List<BoardRow>, now: List<BoardRow>, watched: List<WatchedEngine>, manual: Boolean) {
        val games = playingGames(before, now, watched)
        when {
            games.any { it.isNew } -> notifier.show(games, if (manual) Delivery.QUIET else Delivery.POP_UP)
            // No new game: the same games, or fewer, since some ended.
            games.map { it.key }.toSet() == playingGames(emptyList(), before, watched).map { it.key }.toSet() -> Unit
            games.isEmpty() -> notifier.clear()
            else -> notifier.show(games, Delivery.UPDATE)
        }
    }

    /** A GET that turns a pushback into [PushedBack], so the source's check stops at once. */
    private suspend fun get(url: String): Fetched {
        val r = http.get(url)
        if (r is Fetched.Failed && r.pushback) throw PushedBack(pauseUntil(r.retryAfter, clock()), r.reason)
        return r
    }

    private fun minutesUntil(at: Long): String = "${(at - clock() + 59_999) / 60_000} min"

    /** The state of one source, with the current watch list on both sides of a comparison. */
    private fun stateOf(source: String, watched: List<WatchedEngine>) =
        engineStates(
            store.allEvents().filter { it.source == source },
            store.boards().filter { it.source == source },
            watched,
        )

    private suspend fun checkTlcv(server: TlcvServer, watched: List<WatchedEngine>): SourceReport {
        val now = clock()
        val base = server.baseUrl.trimEnd('/')

        val boards = when (val r = get("$base/broadcasts")) {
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
            when (val r = get("$base/broadcasts/$port/results")) {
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
        // No game number on node-tlcv: the port is the game's place in the event, and a ply count
        // that drops marks the next game on it.
        val snapshot = boards.map {
            BoardRow(server.id, it.port, it.white, it.black, it.site, "$base/${it.port}", now, it.port.toString(), it.moveCount)
        }
        store.saveCheck(server.id, snapshot, detection.events, { "$base/${it.port}" }, detection.alerts, now)
        val diff = changes(before, stateOf(server.id, watched))

        val events = boards.map { it.site }.distinct().size
        return SourceReport(server.id, SourceState.OK, logLine(boards.size, events, diff))
    }

    private suspend fun checkMyracle(server: MyracleServer, watched: List<WatchedEngine>): SourceReport {
        val now = clock()
        val base = server.baseUrl.trimEnd('/')

        val overview = when (val r = get("$base/api/overview")) {
            is Fetched.Ok -> try {
                parseOverview(r.body)
            } catch (e: FormatException) {
                return SourceReport(server.id, SourceState.FORMAT_CHANGED, "format changed? ${e.message}")
            }
            Fetched.NotFound -> return SourceReport(server.id, SourceState.UNAVAILABLE, "unavailable (HTTP 404)")
            is Fetched.Failed -> return SourceReport(server.id, SourceState.UNAVAILABLE, "unavailable (${r.reason})")
        }

        val before = stateOf(server.id, watched)
        val snap = snapshot(server.id, base, overview, store.knownEvents(server.id), now)
        // A finished event keeps the link it had while listed.
        val oldLinks = store.allEvents().filter { it.source == server.id }.associate { it.name to it.link }
        store.saveCheck(server.id, snap.boards, snap.events, { snap.links[it.name] ?: oldLinks[it.name] ?: base }, emptyList(), now)
        val diff = changes(before, stateOf(server.id, watched))

        return SourceReport(server.id, SourceState.OK, logLine(snap.boards.size, overview.events.size, diff))
    }

    private suspend fun checkTcec(server: TcecServer, watched: List<WatchedEngine>): SourceReport {
        val now = clock()
        val base = server.baseUrl.trimEnd('/')

        // The schedule first: if it fails, the crosstable is not worth a request. Both are
        // conditional, so an idle TCEC answers 304 twice. A 429 on either pauses TCEC.
        val schedule = when (val r = get("$base/schedule.json")) {
            is Fetched.Ok -> try {
                parseTcecSchedule(r.body)
            } catch (e: FormatException) {
                return SourceReport(server.id, SourceState.FORMAT_CHANGED, "format changed? ${e.message}")
            }
            Fetched.NotFound -> return SourceReport(server.id, SourceState.UNAVAILABLE, "unavailable (HTTP 404)")
            is Fetched.Failed -> return SourceReport(server.id, SourceState.UNAVAILABLE, "unavailable (${r.reason})")
        }
        val crosstable = when (val r = get("$base/crosstable.json")) {
            is Fetched.Ok -> try {
                parseTcecCrosstable(r.body)
            } catch (e: FormatException) {
                return SourceReport(server.id, SourceState.FORMAT_CHANGED, "format changed? ${e.message}")
            }
            Fetched.NotFound -> return SourceReport(server.id, SourceState.UNAVAILABLE, "unavailable (HTTP 404)")
            is Fetched.Failed -> return SourceReport(server.id, SourceState.UNAVAILABLE, "unavailable (${r.reason})")
        }

        val before = stateOf(server.id, watched)
        val snap = tcecSnapshot(server.id, base, schedule, crosstable, store.knownEvents(server.id), now)
            ?: return SourceReport(server.id, SourceState.OK, "schedule and crosstable disagree (a new event?), state kept")
        store.saveCheck(server.id, snap.boards, snap.events, { tcecViewerLink(base) }, emptyList(), now)
        val diff = changes(before, stateOf(server.id, watched))

        val running = snap.events.values.count { it.finishedAt == null }
        return SourceReport(server.id, SourceState.OK, logLine(snap.boards.size, running, diff))
    }
}

/** A source's line in the check log. */
private fun logLine(boards: Int, events: Int, diff: List<StateChange>): String {
    val summary = "${plural(boards, "board")}, ${plural(events, "event")}"
    val news = if (diff.isEmpty()) "no change" else diff.joinToString(", ") { "${it.engine}, ${it.event}: ${it.status}" }
    return "$summary, $news"
}

private fun plural(n: Int, word: String) = if (n == 1) "1 $word" else "$n ${word}s"
