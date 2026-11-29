package io.github.cigizeta.alfiere.core.checker

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.cigizeta.alfiere.core.http.DEFAULT_PAUSE_MS
import io.github.cigizeta.alfiere.core.http.Http
import io.github.cigizeta.alfiere.core.model.WatchedEngine
import io.github.cigizeta.alfiere.core.state.StateChange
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

    private var notifications = 0

    // The fake server speaks ccrl.live only; Myracle has its own test below.
    private val ccrl = listOf(TlcvServer.CCRL_LIVE)

    private fun checker(store: Store, server: Server, shown: MutableList<StateChange>, now: Long = 0) =
        Checker(store, Http(store, server.engine), { shown += it; notifications++ }, { now })

    private fun lines(shown: List<StateChange>) = shown.map { "${it.engine}: ${it.status}" }

    @Test
    fun sameStateIsNotNotifiedAgainAcrossRestarts() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("epsilon"))
        val server = Server(boards, results)
        val shown = mutableListOf<StateChange>()

        checker(store, server, shown).check(ccrl)
        assertEquals(listOf("Epsilon 5: off the board"), lines(shown))
        assertEquals("https://ccrl.live/16001", shown.single().link)
        assertTrue(server.agents.all { it != null && it.startsWith("alfiere/") })

        // A new Checker on the same database stands for a restart.
        checker(store, server, shown, now = 60_000).check(ccrl)
        assertEquals(1, shown.size)
        assertEquals(SourceState.OK, store.sources().single().state)
    }

    @Test
    fun severalChangesMakeOneNotification() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        store.watch(WatchedEngine("epsilon"))
        val shown = mutableListOf<StateChange>()
        checker(store, Server(boards, results), shown).check(ccrl)
        // The standings spelling wins over the board's.
        assertEquals(setOf("ALPHA 1.0 64-BIT: vs Beta 2.0", "Epsilon 5: off the board"), lines(shown).toSet())
        assertEquals(1, notifications)
    }

    @Test
    fun gameEndAndEventEndAreChanges() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        val server = Server(boards, results)
        val shown = mutableListOf<StateChange>()
        checker(store, server, shown).check(ccrl)
        shown.clear()

        // Alpha's game ends; another pairing of the same event takes the board.
        server.broadcasts = """[{"port":16001,"white":"Gamma 3","black":"Beta 2.0","site":"Test Cup"}]"""
        checker(store, server, shown, now = 60_000).check(ccrl)
        assertEquals(listOf("ALPHA 1.0 64-BIT: off the board"), lines(shown))
        shown.clear()

        // The event leaves every board.
        server.broadcasts = "[]"
        checker(store, server, shown, now = 120_000).check(ccrl)
        assertEquals(listOf("ALPHA 1.0 64-BIT: event over"), lines(shown))
    }

    @Test
    fun editingTheWatchListNotifiesNothing() = runTest {
        val store = memoryStore()
        val server = Server(boards, results)
        val shown = mutableListOf<StateChange>()
        checker(store, server, shown).check(ccrl)
        // Watched only now: the previous state is computed with the same watch list.
        store.watch(WatchedEngine("alpha"))
        checker(store, server, shown, now = 60_000).check(ccrl)
        assertTrue(shown.isEmpty())
    }

    @Test
    fun unavailableSourceChangesNothing() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        val shown = mutableListOf<StateChange>()
        checker(store, Server(), shown).check(ccrl)
        assertTrue(shown.isEmpty())
        assertTrue(store.allEvents().isEmpty())
        assertEquals(SourceState.UNAVAILABLE, store.sources().single().state)
    }

    @Test
    fun formatChangeIsReported() = runTest {
        val store = memoryStore()
        checker(store, Server("""{"unexpected":true}"""), mutableListOf()).check(ccrl)
        assertEquals(SourceState.FORMAT_CHANGED, store.sources().single().state)
    }

    @Test
    fun failingResultsAreRetried() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("epsilon"))
        val server = Server(boards, null)
        val shown = mutableListOf<StateChange>()

        checker(store, server, shown).check(ccrl)
        assertTrue(shown.isEmpty())

        server.results = results
        checker(store, server, shown, now = 60_000).check(ccrl)
        assertEquals(listOf("Epsilon 5: off the board"), lines(shown))
    }

    @Test
    fun myracleEndToEnd() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        var overview = """{"serverTime":1,"version":"x","events":[
            {"id":"alpha-gauntlet","title":"Alpha gauntlet","white":"Alpha 1.0","black":"Beta 2.0",
             "soon":false,"idle":false,"result":"","fen":"8/8/8/8/8/8/8/8 w - - 0 1",
             "standings":{"kind":"gauntlet","gauntlets":["Alpha 1.0"],"rows":[{"rank":1,"name":"Alpha 1.0","points":"1.0/2"}]}}]}"""
        val engine = MockEngine { request ->
            if (request.url.encodedPath == "/api/overview") {
                respond(overview, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            } else {
                respondError(HttpStatusCode.NotFound)
            }
        }
        val shown = mutableListOf<StateChange>()
        val myracle = listOf(MyracleServer.MYRACLE)
        fun checker(now: Long) = Checker(store, Http(store, engine), { shown += it }, { now })

        checker(0).check(myracle)
        assertEquals(listOf("Alpha 1.0: vs Beta 2.0"), lines(shown))
        assertEquals("https://myracle.cc/#e=alpha-gauntlet", shown.single().link)
        shown.clear()

        // The game ends; the gauntlet engine stays in the event, off the board.
        overview = overview.replace("\"result\":\"\"", "\"result\":\"1-0\"")
        checker(60_000).check(myracle)
        assertEquals(listOf("Alpha 1.0: off the board"), lines(shown))
        shown.clear()

        // The tournament leaves the overview.
        overview = """{"events":[]}"""
        checker(120_000).check(myracle)
        assertEquals(listOf("Alpha 1.0: event over"), lines(shown))
    }

    @Test
    fun pushbackPausesTheSourceUntilRetryAfter() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        val server = Server(boards, results)
        val shown = mutableListOf<StateChange>()
        checker(store, server, shown).check(ccrl)
        shown.clear()

        // 429 with two hours: the check stops, the state is kept, nothing is notified.
        server.pushback = HttpStatusCode.TooManyRequests
        server.retryAfter = "7200"
        val report = checker(store, server, shown, now = 60_000).check(ccrl).single()
        assertEquals(SourceState.UNAVAILABLE, report.state)
        assertEquals(60_000 + 2 * hour, store.sources().single().pausedUntil)
        assertTrue(shown.isEmpty())
        assertEquals(1, store.boards().size)

        // During the pause no request is made, even with the server back.
        server.pushback = null
        val before = server.requests.size
        checker(store, server, shown, now = hour).check(ccrl)
        assertEquals(before, server.requests.size)
        assertTrue(shown.isEmpty())

        // After it, the source is read again and the pause is cleared.
        checker(store, server, shown, now = 60_000 + 2 * hour).check(ccrl)
        assertTrue(server.requests.size > before)
        assertEquals(SourceState.OK, store.sources().single().state)
        assertNull(store.sources().single().pausedUntil)
    }

    @Test
    fun serviceUnavailableWithoutRetryAfterPausesAnHour() = runTest {
        val store = memoryStore()
        val server = Server(boards, results).apply { pushback = HttpStatusCode.ServiceUnavailable }
        checker(store, server, mutableListOf(), now = 0).check(ccrl)
        assertEquals(DEFAULT_PAUSE_MS, store.sources().single().pausedUntil)
    }

    @Test
    fun pushbackOnStandingsPausesToo() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("epsilon"))
        val engine = MockEngine { request ->
            if (request.url.encodedPath.endsWith("/results")) {
                respond("", HttpStatusCode.TooManyRequests, headersOf())
            } else {
                respond(boards, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }
        val shown = mutableListOf<StateChange>()
        Checker(store, Http(store, engine), { shown += it }, { 0 }).check(ccrl)
        assertTrue(shown.isEmpty())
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
        val shown = mutableListOf<StateChange>()
        val reports = Checker(store, Http(store, engine), { shown += it }, { 0 })
            .check(listOf(TlcvServer.CCRL_LIVE, MyracleServer.MYRACLE))
        assertEquals(listOf(SourceState.UNAVAILABLE, SourceState.OK), reports.map { it.state })
        assertEquals(listOf("Alpha 1.0: vs Beta 2.0"), lines(shown))
    }

    @Test
    fun freshStandingsAreNotRefetched() = runTest {
        val store = memoryStore()
        val server = Server(boards, results)
        checker(store, server, mutableListOf()).check(ccrl)
        checker(store, server, mutableListOf(), now = 60 * 60 * 1000L).check(ccrl)
        assertEquals(1, server.requests.count { it.endsWith("/results") })
    }
}
