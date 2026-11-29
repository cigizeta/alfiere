package io.github.cigizeta.alfiere.core.http

import io.github.cigizeta.alfiere.core.Alfiere
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlin.coroutines.cancellation.CancellationException

/** The platform's HTTP engine: Java's client on the desktop, OkHttp on Android. */
internal expect fun defaultEngine(): HttpClientEngine

/** The outcome of one GET. */
sealed interface Fetched {
    data class Ok(val body: String) : Fetched
    data object NotFound : Fetched
    /**
     * [pushback]: the server asked to be left alone (429 or 503), for as long as [retryAfter],
     * its raw `Retry-After` header, says. The checker pauses the source.
     */
    data class Failed(val reason: String, val pushback: Boolean = false, val retryAfter: String? = null) : Fetched
}

/** Validators and body remembered for a URL, so a request can be conditional. */
data class Cached(val etag: String?, val lastModified: String?, val body: String)

interface HttpCache {
    fun get(url: String): Cached?
    fun put(url: String, cached: Cached)
}

/**
 * A polite client for community servers: identifies itself as alfiere/<version>, gives up after
 * 20 seconds, and sends If-None-Match / If-Modified-Since when the server once gave validators,
 * answering a 304 from the cache.
 */
class Http(private val cache: HttpCache, engine: HttpClientEngine = defaultEngine()) {
    private val client = HttpClient(engine) {
        expectSuccess = false
        install(UserAgent) { agent = "${Alfiere.NAME}/${Alfiere.VERSION}" }
        install(HttpTimeout) { requestTimeoutMillis = 20_000 }
    }

    suspend fun get(url: String): Fetched {
        val cached = cache.get(url)
        return try {
            val response = client.get(url) {
                cached?.etag?.let { header(HttpHeaders.IfNoneMatch, it) }
                cached?.lastModified?.let { header(HttpHeaders.IfModifiedSince, it) }
            }
            when {
                response.status == HttpStatusCode.NotModified && cached != null -> Fetched.Ok(cached.body)
                response.status == HttpStatusCode.NotFound -> Fetched.NotFound
                response.status.value in 200..299 -> {
                    val body = response.bodyAsText()
                    val etag = response.headers[HttpHeaders.ETag]
                    val lastModified = response.headers[HttpHeaders.LastModified]
                    if (etag != null || lastModified != null) cache.put(url, Cached(etag, lastModified, body))
                    Fetched.Ok(body)
                }
                response.status == HttpStatusCode.TooManyRequests || response.status == HttpStatusCode.ServiceUnavailable ->
                    Fetched.Failed("HTTP ${response.status.value}", pushback = true, retryAfter = response.headers[HttpHeaders.RetryAfter])
                else -> Fetched.Failed("HTTP ${response.status.value}")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Fetched.Failed(e.message ?: e::class.simpleName ?: "error")
        }
    }

    fun close() = client.close()
}
