package io.github.cigizeta.alfiere.core.checker

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.cigizeta.alfiere.core.http.DEFAULT_PAUSE_MS
import io.github.cigizeta.alfiere.core.http.Http
import io.github.cigizeta.alfiere.core.model.WatchedEngine
import io.github.cigizeta.alfiere.core.state.PlayingGame
import io.github.cigizeta.alfiere.core.store.AlfiereDatabase
import io.github.cigizeta.alfiere.core.store.SourceState
import io.github.cigizeta.alfiere.core.store.Store
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// End to end on the JVM: a mock server, a real in-memory SQLite database.
class CheckerTest {
    private val boards = """[{"port":16001,"white":"Alpha 1.0","black":"Beta 2.0","site":"Test Cup"}]"""
    private val results = """{"standings":[{"name":"ALPHA 1.0 64-BIT"},{"name":"Epsilon 5"}]}"""

    private val hour = 60 * 60 * 1000L

    private fun memoryStore() = Store(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties(), AlfiereDatabase.Schema))

    /**
     * A missing body answers 500, a plain failure. [pushback], when set, answers every request
     * with that status and [retryAfter] instead.
     */
    private class Server(var broadcasts: String? = null, var results: String? = null) {
        val requests = mutableListOf<String>()
        val agents = mutableListOf<String?>()
        var pushback: HttpStatusCode? = null
        var retryAfter: String? = null
        val engine = MockEngine { request ->
            requests += request.url.encodedPath
            agents += request.headers[HttpHeaders.UserAgent]
            val body = if (request.url.encodedPath.endsWith("/results")) results else broadcasts
            val refused = pushback
            when {
                refused != null -> respond(
                    "",
                    refused,
                    retryAfter?.let { headersOf(HttpHeaders.RetryAfter, it) } ?: headersOf(),
                )
                body == null -> respondError(HttpStatusCode.InternalServerError)
                else -> respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }
    }

    /** What the notifier was asked: each show as its games and whether it popped up, and clears. */
    private class Recorder : Notifier {
        val shown = mutableListOf<Pair<List<String>, Boolean>>()
        val deliveries = mutableListOf<Delivery>()
        var cleared = 0
        override fun show(games: List<PlayingGame>, delivery: Delivery) {
            shown += games.map { "${it.white} vs ${it.black} on ${it.source}" } to (delivery == Delivery.POP_UP)
            deliveries += delivery
        }
        override fun clear() {
            cleared++
        }
    }

    // The fake server speaks ccrl.live only; Myracle has its own tests below.
    private val ccrl = listOf(TlcvServer.CCRL_LIVE)

    private fun checker(store: Store, server: Server, recorder: Recorder, now: Long = 0) =
        Checker(store, Http(store, server.engine), recorder, { now })

    @Test
    fun aNewGamePopsUpOnceAcrossRestarts() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        val server = Server(boards, results)
        val recorder = Recorder()

        checker(store, server, recorder).check(ccrl)
        assertEquals(listOf(listOf("Alpha 1.0 vs Beta 2.0 on ccrl.live") to true), recorder.shown)
        assertTrue(server.agents.all { it != null && it.startsWith("alfiere/") })

        // A new Checker on the same database stands for a restart.
        checker(store, server, recorder, now = 60_000).check(ccrl)
        assertEquals(1, recorder.shown.size)
        assertEquals(SourceState.OK, store.sources().single().state)
    }

    @Test
    fun severalGamesMakeOneNotification() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        val two = """[{"port":16001,"white":"Alpha 1.0","black":"Beta 2.0","site":"Test Cup"},
            {"port":16002,"white":"Gamma 3","black":"Alpha 1.0","site":"Test Cup"}]"""
        val recorder = Recorder()
        checker(store, Server(two, results), recorder).check(ccrl)
        assertEquals(
            listOf(listOf("Alpha 1.0 vs Beta 2.0 on ccrl.live", "Gamma 3 vs Alpha 1.0 on ccrl.live") to true),
            recorder.shown,
        )
    }

    @Test
    fun anEndingGameUpdatesSilentlyAndTheLastOneClears() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        val server = Server(
            """[{"port":16001,"white":"Alpha 1.0","black":"Beta 2.0","site":"Test Cup"},
            {"port":16002,"white":"Gamma 3","black":"Alpha 1.0","site":"Test Cup"}]""",
            results,
        )
        val recorder = Recorder()
        checker(store, server, recorder).check(ccrl)
        recorder.shown.clear()

        // One of Alpha's games ends; an unwatched pairing takes the board.
        server.broadcasts = """[{"port":16001,"white":"Delta 4","black":"Beta 2.0","site":"Test Cup"},
            {"port":16002,"white":"Gamma 3","black":"Alpha 1.0","site":"Test Cup"}]"""
        checker(store, server, recorder, now = 60_000).check(ccrl)
        assertEquals(listOf(listOf("Gamma 3 vs Alpha 1.0 on ccrl.live") to false), recorder.shown)
        assertEquals(listOf(Delivery.UPDATE), recorder.deliveries.drop(1))

        // The event leaves every board.
        server.broadcasts = "[]"
        checker(store, server, recorder, now = 120_000).check(ccrl)
        assertEquals(1, recorder.cleared)
        assertEquals(1, recorder.shown.size)
    }

    @Test
    fun onlyANewPairingPopsUp() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        val server = Server(boards, results)
        val recorder = Recorder()
        checker(store, server, recorder).check(ccrl)
        assertEquals(1, recorder.shown.size)

        // The next game of the same two engines, colours swapped: no news, not even an update.
        server.broadcasts = """[{"port":16001,"white":"Beta 2.0","black":"Alpha 1.0","site":"Test Cup"}]"""
        checker(store, server, recorder, now = 60_000).check(ccrl)
        assertEquals(1, recorder.shown.size)

        // A new opponent.
        server.broadcasts = """[{"port":16001,"white":"Alpha 1.0","black":"Gamma 3","site":"Test Cup"}]"""
        checker(store, server, recorder, now = 120_000).check(ccrl)
        assertEquals(2, recorder.shown.size)
        assertTrue(recorder.shown.last().second)

        // Off the board at one check, back at the next: it pops up again.
        val playing = server.broadcasts
        server.broadcasts = "[]"
        checker(store, server, recorder, now = 180_000).check(ccrl)
        assertEquals(1, recorder.cleared)
        server.broadcasts = playing
        checker(store, server, recorder, now = 240_000).check(ccrl)
        assertEquals(3, recorder.shown.size)
        assertTrue(recorder.shown.last().second)
    }

    @Test
    fun aManualCheckOnlyUpdatesForANewGame() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        val recorder = Recorder()
        checker(store, Server(boards, results), recorder).check(ccrl, manual = true)
        assertEquals(listOf(Delivery.UPDATE), recorder.deliveries)
    }

    @Test
    fun anEngineOffTheBoardNotifiesNothing() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("epsilon"))
        val recorder = Recorder()
        checker(store, Server(boards, results), recorder).check(ccrl)
        assertTrue(recorder.shown.isEmpty())
        assertEquals(0, recorder.cleared)
    }

    @Test
    fun editingTheWatchListNotifiesNothing() = runTest {
        val store = memoryStore()
        val server = Server(boards, results)
        val recorder = Recorder()
        checker(store, server, recorder).check(ccrl)
        // Watched only now: the previous games are computed with the same watch list.
        store.watch(WatchedEngine("alpha"))
        checker(store, server, recorder, now = 60_000).check(ccrl)
        assertTrue(recorder.shown.isEmpty())
    }

    @Test
    fun unavailableSourceChangesNothing() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        val recorder = Recorder()
        checker(store, Server(), recorder).check(ccrl)
        assertTrue(recorder.shown.isEmpty())
        assertTrue(store.allEvents().isEmpty())
        assertEquals(SourceState.UNAVAILABLE, store.sources().single().state)
    }

    @Test
    fun formatChangeIsReported() = runTest {
        val store = memoryStore()
        checker(store, Server("""{"unexpected":true}"""), Recorder()).check(ccrl)
        assertEquals(SourceState.FORMAT_CHANGED, store.sources().single().state)
    }

    @Test
    fun failingResultsAreRetried() = runTest {
        val store = memoryStore()
        val server = Server(boards, null)

        checker(store, server, Recorder()).check(ccrl)
        assertTrue("Epsilon 5" !in store.allEvents().single().engines)

        server.results = results
        checker(store, server, Recorder(), now = 60_000).check(ccrl)
        assertTrue("Epsilon 5" in store.allEvents().single().engines)
    }

    @Test
    fun myracleEndToEnd() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        var overview = """{"serverTime":1,"version":"x","events":[
            {"id":"alpha-gauntlet","title":"Alpha gauntlet","white":"Alpha 1.0","black":"Beta 2.0",
             "soon":false,"idle":false,"result":"","plies":10,"done":[0,10],"fen":"8/8/8/8/8/8/8/8 w - - 0 1",
             "standings":{"kind":"gauntlet","gauntlets":["Alpha 1.0"],"rows":[{"rank":1,"name":"Alpha 1.0","points":"1.0/2"}]}}]}"""
        val engine = MockEngine { request ->
            if (request.url.encodedPath == "/api/overview") {
                respond(overview, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            } else {
                respondError(HttpStatusCode.NotFound)
            }
        }
        val recorder = Recorder()
        val myracle = listOf(MyracleServer.MYRACLE)
        fun checker(now: Long) = Checker(store, Http(store, engine), recorder, { now })

        checker(0).check(myracle)
        assertEquals(listOf(listOf("Alpha 1.0 vs Beta 2.0 on myracle.cc") to true), recorder.shown)

        // The next game of the same two engines: no news.
        overview = overview.replace("[0,10]", "[1,10]").replace("\"plies\":10", "\"plies\":4")
        checker(60_000).check(myracle)
        assertEquals(1, recorder.shown.size)

        // That game ends: nothing is playing, the notification goes.
        overview = overview.replace("\"result\":\"\"", "\"result\":\"1-0\"")
        checker(120_000).check(myracle)
        assertEquals(1, recorder.cleared)
    }

    @Test
    fun pushbackPausesTheSourceUntilRetryAfter() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        val server = Server(boards, results)
        val recorder = Recorder()
        checker(store, server, recorder).check(ccrl)
        recorder.shown.clear()

        // 429 with two hours: the check stops, the boards are kept, nothing is notified.
        server.pushback = HttpStatusCode.TooManyRequests
        server.retryAfter = "7200"
        val report = checker(store, server, recorder, now = 60_000).check(ccrl).single()
        assertEquals(SourceState.UNAVAILABLE, report.state)
        assertEquals(60_000 + 2 * hour, store.sources().single().pausedUntil)
        assertTrue(recorder.shown.isEmpty())
        assertEquals(0, recorder.cleared)
        assertEquals(1, store.boards().size)

        // During the pause no request is made, even with the server back.
        server.pushback = null
        val before = server.requests.size
        checker(store, server, recorder, now = hour).check(ccrl)
        assertEquals(before, server.requests.size)
        assertTrue(recorder.shown.isEmpty())

        // After it, the source is read again and the pause is cleared.
        checker(store, server, recorder, now = 60_000 + 2 * hour).check(ccrl)
        assertTrue(server.requests.size > before)
        assertEquals(SourceState.OK, store.sources().single().state)
        assertNull(store.sources().single().pausedUntil)
    }

    @Test
    fun serviceUnavailableWithoutRetryAfterPausesAnHour() = runTest {
        val store = memoryStore()
        val server = Server(boards, results).apply { pushback = HttpStatusCode.ServiceUnavailable }
        checker(store, server, Recorder(), now = 0).check(ccrl)
        assertEquals(DEFAULT_PAUSE_MS, store.sources().single().pausedUntil)
    }

    @Test
    fun pushbackOnStandingsPausesToo() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        val engine = MockEngine { request ->
            if (request.url.encodedPath.endsWith("/results")) {
                respond("", HttpStatusCode.TooManyRequests, headersOf())
            } else {
                respond(boards, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }
        val recorder = Recorder()
        Checker(store, Http(store, engine), recorder, { 0 }).check(ccrl)
        assertTrue(recorder.shown.isEmpty())
        assertTrue(store.boards().isEmpty())
        assertEquals(DEFAULT_PAUSE_MS, store.sources().single().pausedUntil)
    }

    @Test
    fun aPausedSourceDoesNotStopTheOthers() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        val overview = """{"serverTime":1,"version":"x","events":[
            {"id":"alpha-gauntlet","title":"Alpha gauntlet","white":"Alpha 1.0","black":"Beta 2.0",
             "soon":false,"idle":false,"result":"","fen":"8/8/8/8/8/8/8/8 w - - 0 1",
             "standings":{"kind":"gauntlet","gauntlets":["Alpha 1.0"],"rows":[{"rank":1,"name":"Alpha 1.0","points":"1.0/2"}]}}]}"""
        val engine = MockEngine { request ->
            when (request.url.host) {
                "ccrl.live" -> respond("", HttpStatusCode.TooManyRequests, headersOf())
                else -> respond(overview, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }
        val recorder = Recorder()
        val reports = Checker(store, Http(store, engine), recorder, { 0 })
            .check(listOf(TlcvServer.CCRL_LIVE, MyracleServer.MYRACLE))
        assertEquals(listOf(SourceState.UNAVAILABLE, SourceState.OK), reports.map { it.state })
        assertEquals(listOf(listOf("Alpha 1.0 vs Beta 2.0 on myracle.cc") to true), recorder.shown)
    }

    @Test
    fun freshStandingsAreNotRefetched() = runTest {
        val store = memoryStore()
        val server = Server(boards, results)
        checker(store, server, Recorder()).check(ccrl)
        checker(store, server, Recorder(), now = 60 * 60 * 1000L).check(ccrl)
        assertEquals(1, server.requests.count { it.endsWith("/results") })
    }
}
