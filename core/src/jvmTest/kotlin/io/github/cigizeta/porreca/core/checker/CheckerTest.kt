package io.github.cigizeta.porreca.core.checker

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.cigizeta.porreca.core.http.Http
import io.github.cigizeta.porreca.core.model.Alert
import io.github.cigizeta.porreca.core.model.WatchedEngine
import io.github.cigizeta.porreca.core.store.PorrecaDatabase
import io.github.cigizeta.porreca.core.store.SourceState
import io.github.cigizeta.porreca.core.store.Store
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

    private fun memoryStore() = Store(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties(), PorrecaDatabase.Schema))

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

    private fun checker(store: Store, server: Server, shown: MutableList<Alert>, now: Long = 0) =
        Checker(store, Http(store, server.engine), { shown += it; notifications++ }, { now })

    private var notifications = 0

    @Test
    fun alertsOnceAcrossRestarts() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("epsilon"))
        val server = Server(boards, results)
        val shown = mutableListOf<Alert>()

        checker(store, server, shown).check()
        assertEquals(listOf("Epsilon 5"), shown.map { it.engine })
        assertEquals("https://ccrl.live/16001", shown.single().link)
        assertTrue(server.agents.all { it != null && it.startsWith("porreca/") })

        // A new Checker on the same database stands for a restart.
        checker(store, server, shown, now = 60_000).check()
        assertEquals(1, shown.size)
        assertEquals(SourceState.OK, store.sources().single().state)
    }

    @Test
    fun severalAlertsMakeOneNotification() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        store.watch(WatchedEngine("epsilon"))
        val shown = mutableListOf<Alert>()
        checker(store, Server(boards, results), shown).check()
        assertEquals(2, shown.size)
        assertEquals(1, notifications)
    }

    @Test
    fun unavailableSourceChangesNothing() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("alpha"))
        val shown = mutableListOf<Alert>()
        checker(store, Server(), shown).check()
        assertTrue(shown.isEmpty())
        assertTrue(store.allEvents().isEmpty())
        assertEquals(SourceState.UNAVAILABLE, store.sources().single().state)
    }

    @Test
    fun formatChangeIsReported() = runTest {
        val store = memoryStore()
        checker(store, Server("""{"unexpected":true}"""), mutableListOf()).check()
        assertEquals(SourceState.FORMAT_CHANGED, store.sources().single().state)
    }

    @Test
    fun failingResultsAreRetried() = runTest {
        val store = memoryStore()
        store.watch(WatchedEngine("epsilon"))
        val server = Server(boards, null)
        val shown = mutableListOf<Alert>()

        checker(store, server, shown).check()
        assertTrue(shown.isEmpty())

        server.results = results
        checker(store, server, shown, now = 60_000).check()
        assertEquals(listOf("Epsilon 5"), shown.map { it.engine })
    }

    @Test
    fun freshStandingsAreNotRefetched() = runTest {
        val store = memoryStore()
        val server = Server(boards, results)
        checker(store, server, mutableListOf()).check()
        checker(store, server, mutableListOf(), now = 60 * 60 * 1000L).check()
        assertEquals(1, server.requests.count { it.endsWith("/results") })
    }
}
