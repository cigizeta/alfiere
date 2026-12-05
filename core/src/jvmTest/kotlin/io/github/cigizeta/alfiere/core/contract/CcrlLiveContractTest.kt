package io.github.cigizeta.alfiere.core.contract

import io.github.cigizeta.alfiere.core.http.Cached
import io.github.cigizeta.alfiere.core.http.Fetched
import io.github.cigizeta.alfiere.core.http.Http
import io.github.cigizeta.alfiere.core.http.HttpCache
import io.github.cigizeta.alfiere.core.sources.ccrllive.parseBroadcasts
import io.github.cigizeta.alfiere.core.sources.ccrllive.parseResults
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.fail

/**
 * Runs alfiere's own parsers on the live ccrl.live feeds, so a change in their shape shows up
 * here before users see "format changed?". Only `./gradlew :core:contractTest` runs it (two
 * requests); `check` skips it, so the unit tests never touch the network.
 */
class CcrlLiveContractTest {
    private val noCache = object : HttpCache {
        override fun get(url: String): Cached? = null
        override fun put(url: String, cached: Cached) {}
    }

    @Test
    fun liveFeedsParse() = runBlocking {
        val http = Http(noCache)
        try {
            val boards = parseBroadcasts(body(http.get("https://ccrl.live/broadcasts"), "/broadcasts"))
            println("ccrl.live: ${boards.size} boards, ${boards.map { it.site }.distinct().size} events")
            val board = boards.firstOrNull() ?: return@runBlocking println("no live board: /results not checked")
            when (val r = http.get("https://ccrl.live/broadcasts/${board.port}/results")) {
                Fetched.NotFound -> println("/broadcasts/${board.port}/results: 404, no standings yet")
                else -> println("standings: ${parseResults(body(r, "/results")).size} engines")
            }
        } finally {
            http.close()
        }
    }

    private fun body(r: Fetched, what: String): String = when (r) {
        is Fetched.Ok -> r.body
        Fetched.NotFound -> fail("$what: 404")
        is Fetched.Failed -> fail("$what: ${r.reason}")
    }
}
