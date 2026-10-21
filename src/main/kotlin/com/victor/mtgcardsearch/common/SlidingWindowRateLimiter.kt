package com.victor.mtgcardsearch.common

import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * At most [max] hits per key in any [window], in memory: resets on restart, which only makes it more
 * lenient. Used per client IP by the public, login-free POSTs (feedback, usage); the keys live only
 * here, never in the database or the logs.
 */
class SlidingWindowRateLimiter(
    private val max: Int,
    private val window: Duration,
    private val clock: Clock,
    private val name: String,
) {
    private val hits = HashMap<String, ArrayDeque<Instant>>()

    init {
        require(max > 0) { "$name.max must be positive" }
        require(!window.isNegative && !window.isZero) { "$name.window must be positive" }
    }

    /**
     * Counts one hit for [key] if it is under the limit and returns null; otherwise counts nothing and
     * returns how long until the oldest one in the window expires (for `Retry-After`).
     */
    @Synchronized
    fun tryAcquire(key: String): Duration? {
        val now = clock.instant()
        val windowStart = now - window
        if (hits.size > MAX_TRACKED_KEYS) sweep(windowStart)

        val times = hits.getOrPut(key) { ArrayDeque() }
        while (times.isNotEmpty() && times.first() <= windowStart) times.removeFirst()
        if (times.size >= max) return Duration.between(windowStart, times.first())
        times.addLast(now)
        return null
    }

    /** Forgets the keys with nothing left in the window, so the map doesn't grow forever. */
    private fun sweep(windowStart: Instant) {
        hits.values.forEach { times -> while (times.isNotEmpty() && times.first() <= windowStart) times.removeFirst() }
        hits.values.removeIf { it.isEmpty() }
    }

    private companion object {
        const val MAX_TRACKED_KEYS = 10_000
    }
}
