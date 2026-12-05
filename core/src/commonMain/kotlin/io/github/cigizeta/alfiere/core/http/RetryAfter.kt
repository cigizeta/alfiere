package io.github.cigizeta.alfiere.core.http

import io.ktor.http.fromHttpToGmtDate

/** A pause without a readable `Retry-After`. */
const val DEFAULT_PAUSE_MS: Long = 60 * 60 * 1000L

/** No pause shorter than one background interval: a server that asked to wait gets a full one. */
const val MIN_PAUSE_MS: Long = 15 * 60 * 1000L

/** No pause longer than a day: a broken header must not silence a source for good. */
const val MAX_PAUSE_MS: Long = 24 * 60 * 60 * 1000L

/**
 * The time until which a source that pushed back is left alone, from its `Retry-After` header:
 * delta-seconds ("120") or an HTTP-date ("Wed, 21 Oct 2026 07:28:00 GMT"). Missing or unreadable
 * gives [DEFAULT_PAUSE_MS]; the result is clamped to [MIN_PAUSE_MS]..[MAX_PAUSE_MS] from [now].
 */
fun pauseUntil(retryAfter: String?, now: Long): Long {
    val text = retryAfter?.trim().orEmpty()
    val wait = text.toLongOrNull()?.let { it * 1000L }
        ?: runCatching { text.fromHttpToGmtDate().timestamp - now }.getOrNull()
        ?: DEFAULT_PAUSE_MS
    return now + wait.coerceIn(MIN_PAUSE_MS, MAX_PAUSE_MS)
}
