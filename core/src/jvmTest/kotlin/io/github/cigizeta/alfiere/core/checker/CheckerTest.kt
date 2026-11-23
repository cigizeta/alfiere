package io.github.cigizeta.alfiere.core.checker

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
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
import kotlin.test.assertTrue

// End to end on the JVM: a mock server, a real in-memory SQLite database.
class CheckerTest {
    private val boards = """[{"port":16001,"white":"Alpha 1.0","black":"Beta 2.0","site":"Test Cup"}]"""
    private val results = """{"standings":[{"name":"ALPHA 1.0 64-BIT"},{"name":"Epsilon 5"}]}"""

    private fun memoryStore() = Store(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties(), AlfiereDatabase.Schema))

    private class Server(var broadcasts: String? = null, var results: String? = null) {
        val requests = mutableListOf<String>()
        val agents = mutableListOf<String?>()
        val engine = MockEngine { request ->
            requests += request.url.encodedPath
            agents += request.headers[HttpHeaders.UserAgent]
            val body = if (request.url.encodedPath.endsWith("/results")) results else broadcasts
            if (body == null) respondError(HttpStatusCode.ServiceUnavailable)
            else respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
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
    fun freshStandingsAreNotRefetched() = runTest {
        val store = memoryStore()
        val server = Server(boards, results)
        checker(store, server, mutableListOf()).check(ccrl)
        checker(store, server, mutableListOf(), now = 60 * 60 * 1000L).check(ccrl)
        assertEquals(1, server.requests.count { it.endsWith("/results") })
    }
}
