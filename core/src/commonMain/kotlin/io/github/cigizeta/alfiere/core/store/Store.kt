package io.github.cigizeta.alfiere.core.store

import app.cash.sqldelight.db.SqlDriver
import io.github.cigizeta.alfiere.core.http.Cached
import io.github.cigizeta.alfiere.core.http.HttpCache
import io.github.cigizeta.alfiere.core.matching.key
import io.github.cigizeta.alfiere.core.model.Alert
import io.github.cigizeta.alfiere.core.model.AlertKey
import io.github.cigizeta.alfiere.core.model.WatchedEngine
import io.github.cigizeta.alfiere.core.sources.ccrllive.KnownEvent

/** A source's state after its last check, as the Radar screen shows it. */
enum class SourceState { OK, UNAVAILABLE, FORMAT_CHANGED }

/** [pausedUntil]: the source pushed back (429 or 503), and is not read before that time. */
data class SourceStatus(val source: String, val state: SourceState, val checkedAt: Long, val pausedUntil: Long? = null)

/** An event for the Radar screen. */
data class EventRow(
    val source: String,
    val name: String,
    val link: String,
    val engines: Set<String>,
    val finished: Boolean,
)

/**
 * A game on a board at the source's last successful check, at [seenAt]. [game] says which game of
 * the event it is, as far as the source tells (empty if it does not); [plies] how far it has gone,
 * where the source gives it. Together they tell a new game from a continuing one.
 */
data class BoardRow(
    val source: String,
    val port: Int,
    val white: String,
    val black: String,
    val event: String,
    val link: String,
    val seenAt: Long,
    val game: String = "",
    val plies: Int? = null,
)

/** One line of the check log. */
data class LogLine(val at: Long, val source: String, val line: String)

const val LOG_KEPT_MS: Long = 7 * 24 * 60 * 60 * 1000L

/** alfiere's SQLite database. The platform supplies the driver. */
class Store(driver: SqlDriver) : HttpCache {
    private val db = AlfiereDatabase(driver)
    private val q = db.alfiereQueries

    // Watch list.

    fun watched(): List<WatchedEngine> =
        q.selectWatched().executeAsList().map { WatchedEngine(it.name) }

    // The mode column outlived the exact mode; it is always CONTAINS (see Alfiere.sq).
    fun watch(entry: WatchedEngine) = q.upsertWatched(entry.key(), entry.name.trim(), "CONTAINS")

    fun unwatch(entry: WatchedEngine) = q.deleteWatched(entry.key())

    // Events of a tlcv source.

    fun knownEvents(source: String): Map<String, KnownEvent> =
        q.selectEvents(source).executeAsList().associate {
            it.name to KnownEvent(it.name, it.port.toInt(), splitEngines(it.engines), it.standings_at, it.finished_at)
        }

    fun allEvents(): List<EventRow> =
        q.selectAllEvents().executeAsList().map {
            EventRow(it.source, it.name, it.link, splitEngines(it.engines), it.finished_at != null)
        }

    /** The games of every source's last successful check. */
    fun boards(): List<BoardRow> =
        q.selectBoards().executeAsList().map {
            BoardRow(it.source, it.port.toInt(), it.white, it.black, it.event, it.link, it.seen_at, it.game, it.plies?.toInt())
        }


    fun alertKeys(source: String): Set<AlertKey> =
        q.selectAlertKeys(source).executeAsList().map { AlertKey(it.source, it.event, it.watched) }.toSet()

    /**
     * Saves a check's outcome in one transaction and returns the alerts actually recorded now: an
     * alert already in the table (say, from a concurrent check by the other process) is dropped,
     * so it is never shown twice.
     */
    fun saveCheck(
        source: String,
        boards: List<BoardRow>,
        events: Map<String, KnownEvent>,
        linkOf: (KnownEvent) -> String,
        alerts: List<Alert>,
        now: Long,
    ): List<Alert> =
        db.transactionWithResult {
            q.deleteBoards(source)
            for (b in boards) q.insertBoard(source, b.port.toLong(), b.white, b.black, b.event, b.link, now, b.game, b.plies?.toLong())
            q.deleteEvents(source)
            for (e in events.values) {
                q.insertEvent(source, e.name, e.port.toLong(), linkOf(e), e.engines.sorted().joinToString("\n"), e.standingsAt, e.finishedAt)
            }
            val fresh = alerts.filter { a ->
                q.insertAlert(a.key.source, a.key.event, a.key.watched, a.engine, a.link, now).value > 0
            }
            // A successful check ends any pause.
            q.upsertSource(source, SourceState.OK.name, now, null)
            fresh
        }

    // Sources.

    fun setSource(source: String, state: SourceState, now: Long, pausedUntil: Long? = null) =
        q.upsertSource(source, state.name, now, pausedUntil)

    fun sources(): List<SourceStatus> =
        q.selectSources().executeAsList().map {
            SourceStatus(it.source, SourceState.valueOf(it.state), it.checked_at, it.paused_until)
        }

    /** Until when [source] is paused, or null if it is not. */
    fun pausedUntil(source: String, now: Long): Long? =
        sources().find { it.source == source }?.pausedUntil?.takeIf { it > now }

    // Check log.

    /** Adds a line and forgets lines older than a week. */
    fun log(source: String, line: String, now: Long) {
        db.transaction {
            q.insertLog(now, source, line)
            q.pruneLog(now - LOG_KEPT_MS)
        }
    }

    fun logLines(): List<LogLine> = q.selectLog().executeAsList().map { LogLine(it.at, it.source, it.line) }

    // HTTP cache.

    override fun get(url: String): Cached? =
        q.selectCache(url).executeAsOneOrNull()?.let { Cached(it.etag, it.last_modified, it.body) }

    override fun put(url: String, cached: Cached) {
        q.upsertCache(url, cached.etag, cached.lastModified, cached.body)
    }

    private fun splitEngines(text: String): Set<String> =
        if (text.isEmpty()) emptySet() else text.split('\n').toSet()
}
