package io.github.cigizeta.alfiere.core.contract

import io.github.cigizeta.alfiere.core.http.Cached
import io.github.cigizeta.alfiere.core.http.Fetched
import io.github.cigizeta.alfiere.core.http.Http
import io.github.cigizeta.alfiere.core.http.HttpCache
import io.github.cigizeta.alfiere.core.sources.tcec.parseCrosstable
import io.github.cigizeta.alfiere.core.sources.tcec.parseSchedule
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.fail

/**
 * Runs alfiere's own parsers on TCEC's live schedule and crosstable, so a change in their shape
 * shows up here first. Only `./gradlew :core:contractTest` runs it (two requests; TCEC
 * rate-limits, so not in a loop). The printout shows how a game in progress looks, when one is.
 */
class TcecContractTest {
    private val noCache = object : HttpCache {
        override fun get(url: String): Cached? = null
        override fun put(url: String, cached: Cached) {}
    }

    private suspend fun Http.body(url: String): String = when (val r = get(url)) {
        is Fetched.Ok -> r.body
        Fetched.NotFound -> fail("$url: 404")
        is Fetched.Failed -> fail("$url: ${r.reason}")
    }

    @Test
    fun liveFeedsParse() = runBlocking {
        val http = Http(noCache)
        try {
            val schedule = parseSchedule(http.body("https://tcec-chess.com/schedule.json"))
            val crosstable = parseCrosstable(http.body("https://tcec-chess.com/crosstable.json"))
            val open = schedule.filter { !it.finished }
            println("tcec-chess.com: ${crosstable.event}, ${crosstable.order.size} engines, ${schedule.size} games, ${open.size} without a result")
            open.take(3).forEach { println("  unfinished: ${it.white} - ${it.black}, Result=${it.result}, Start=${it.start}") }
        } finally {
            http.close()
        }
    }
}
