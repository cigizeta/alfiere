package io.github.cigizeta.alfiere.core.contract

import io.github.cigizeta.alfiere.core.http.Cached
import io.github.cigizeta.alfiere.core.http.Fetched
import io.github.cigizeta.alfiere.core.http.Http
import io.github.cigizeta.alfiere.core.http.HttpCache
import io.github.cigizeta.alfiere.core.sources.myracle.parseOverview
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.fail

/**
 * Runs alfiere's own parser on the live Myracle Broadcast overview, so a change in its shape shows
 * up here first. Only `./gradlew :core:contractTest` runs it (one request).
 */
class MyracleContractTest {
    private val noCache = object : HttpCache {
        override fun get(url: String): Cached? = null
        override fun put(url: String, cached: Cached) {}
    }

    @Test
    fun liveOverviewParses() = runBlocking {
        val http = Http(noCache)
        try {
            when (val r = http.get("https://myracle.cc/api/overview")) {
                is Fetched.Ok -> {
                    val o = parseOverview(r.body)
                    println("myracle.cc: ${o.events.size} events: " + o.events.joinToString { "${it.title} (${it.white} - ${it.black})" })
                }
                Fetched.NotFound -> fail("/api/overview: 404")
                is Fetched.Failed -> fail("/api/overview: ${r.reason}")
            }
        } finally {
            http.close()
        }
    }
}
