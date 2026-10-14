package com.victor.mtgcardsearch.feedback.service

import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * Sliding-window limit of feedbacks per client IP, in memory: the public, login-free form can't be
 * used to flood the table. Resets on restart (the free Render instance sleeps after 15 idle minutes),
 * which only makes it more lenient. The IPs live only here, never in the database or the logs.
 */
@Component
class FeedbackRateLimiter(properties: FeedbackProperties, private val clock: Clock) {
    private val max = properties.rateLimit.max
    private val window = properties.rateLimit.window
    private val sent = HashMap<String, ArrayDeque<Instant>>()

    init {
        require(max > 0) { "feedback.rate-limit.max must be positive" }
        require(!window.isNegative && !window.isZero) { "feedback.rate-limit.window must be positive" }
    }

    /**
     * Counts one feedback from [clientIp] if it is under the limit and returns null; otherwise counts
     * nothing and returns how long until the oldest one in the window expires (for `Retry-After`).
     */
    @Synchronized
    fun tryAcquire(clientIp: String): Duration? {
        val now = clock.instant()
        val windowStart = now - window
        if (sent.size > MAX_TRACKED_IPS) sweep(windowStart)

        val times = sent.getOrPut(clientIp) { ArrayDeque() }
        while (times.isNotEmpty() && times.first() <= windowStart) times.removeFirst()
        if (times.size >= max) return Duration.between(windowStart, times.first())
        times.addLast(now)
        return null
    }

    /** Forgets the IPs with nothing left in the window, so the map doesn't grow forever. */
    private fun sweep(windowStart: Instant) {
        sent.values.forEach { times -> while (times.isNotEmpty() && times.first() <= windowStart) times.removeFirst() }
        sent.values.removeIf { it.isEmpty() }
    }

    private companion object {
        const val MAX_TRACKED_IPS = 10_000
    }
}
