package io.github.cigizeta.alfiere.core.http

import kotlin.test.Test
import kotlin.test.assertEquals

class RetryAfterTest {
    private val minute = 60_000L
    private val hour = 60 * minute

    // 2026-10-21 07:28:00 GMT, the HTTP-date below.
    private val date = 1792567680000L

    @Test
    fun secondsAreRead() {
        assertEquals(2 * hour, pauseUntil("7200", 0))
        assertEquals(2 * hour, pauseUntil(" 7200 ", 0))
    }

    @Test
    fun httpDateIsRead() {
        assertEquals(date, pauseUntil("Wed, 21 Oct 2026 07:28:00 GMT", date - 2 * hour))
    }

    @Test
    fun missingOrUnreadableWaitsAnHour() {
        assertEquals(DEFAULT_PAUSE_MS, pauseUntil(null, 0))
        assertEquals(DEFAULT_PAUSE_MS, pauseUntil("", 0))
        assertEquals(DEFAULT_PAUSE_MS, pauseUntil("soon", 0))
    }

    @Test
    fun pausesAreClamped() {
        // Too short, zero, negative, or a date already past: at least one background interval.
        assertEquals(MIN_PAUSE_MS, pauseUntil("10", 0))
        assertEquals(MIN_PAUSE_MS, pauseUntil("0", 0))
        assertEquals(MIN_PAUSE_MS, pauseUntil("-5", 0))
        assertEquals(date + MIN_PAUSE_MS, pauseUntil("Wed, 21 Oct 2026 07:28:00 GMT", date))
        // Too long: at most a day.
        assertEquals(MAX_PAUSE_MS, pauseUntil("999999", 0))
    }
}
