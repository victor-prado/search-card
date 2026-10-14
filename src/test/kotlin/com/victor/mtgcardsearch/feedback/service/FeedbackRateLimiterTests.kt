package com.victor.mtgcardsearch.feedback.service

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class FeedbackRateLimiterTests {
    private val clock = MutableClock(Instant.parse("2026-10-14T12:00:00Z"))
    private val limiter = FeedbackRateLimiter(properties(max = 2, window = Duration.ofHours(1)), clock)

    @Test
    fun `allows up to max per window, then says how long to wait`() {
        assertThat(limiter.tryAcquire("1.1.1.1")).isNull()
        clock.advance(Duration.ofMinutes(10))
        assertThat(limiter.tryAcquire("1.1.1.1")).isNull()
        clock.advance(Duration.ofMinutes(5))

        // The first one expires 60 min after it was sent: 45 min from now
        assertThat(limiter.tryAcquire("1.1.1.1")).isEqualTo(Duration.ofMinutes(45))
    }

    @Test
    fun `the window slides`() {
        repeat(2) { limiter.tryAcquire("1.1.1.1") }
        clock.advance(Duration.ofMinutes(59))
        assertThat(limiter.tryAcquire("1.1.1.1")).isEqualTo(Duration.ofMinutes(1))

        clock.advance(Duration.ofMinutes(1)) // both expire exactly now
        assertThat(limiter.tryAcquire("1.1.1.1")).isNull()
        assertThat(limiter.tryAcquire("1.1.1.1")).isNull()
        assertThat(limiter.tryAcquire("1.1.1.1")).isNotNull()
    }

    @Test
    fun `a refused attempt doesn't count`() {
        repeat(2) { limiter.tryAcquire("1.1.1.1") }
        repeat(10) { assertThat(limiter.tryAcquire("1.1.1.1")).isNotNull() }
        clock.advance(Duration.ofHours(1))
        assertThat(limiter.tryAcquire("1.1.1.1")).isNull()
    }

    @Test
    fun `each IP has its own count`() {
        repeat(2) { limiter.tryAcquire("1.1.1.1") }
        assertThat(limiter.tryAcquire("1.1.1.1")).isNotNull()
        assertThat(limiter.tryAcquire("2.2.2.2")).isNull()
    }

    @Test
    fun `rejects a limit that would block everyone`() {
        assertThatThrownBy { FeedbackRateLimiter(properties(max = 0, window = Duration.ofHours(1)), clock) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { FeedbackRateLimiter(properties(max = 5, window = Duration.ZERO), clock) }
            .isInstanceOf(IllegalArgumentException::class.java)
    }

    private fun properties(max: Int, window: Duration) = FeedbackProperties(FeedbackProperties.RateLimit(max, window))

    private class MutableClock(private var now: Instant) : Clock() {
        fun advance(by: Duration) { now += by }
        override fun instant(): Instant = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
    }
}
