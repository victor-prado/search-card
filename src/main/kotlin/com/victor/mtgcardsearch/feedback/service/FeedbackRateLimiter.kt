package com.victor.mtgcardsearch.feedback.service

import com.victor.mtgcardsearch.common.SlidingWindowRateLimiter
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration

/**
 * Limit of feedbacks per client IP (`feedback.rate-limit.*`): the public, login-free form can't be used
 * to flood the table. The IPs live only in memory, never in the database or the logs.
 */
@Component
class FeedbackRateLimiter(properties: FeedbackProperties, clock: Clock) {
    private val limiter = SlidingWindowRateLimiter(
        properties.rateLimit.max, properties.rateLimit.window, clock, "feedback.rate-limit",
    )

    /**
     * Counts one feedback from [clientIp] if it is under the limit and returns null; otherwise counts
     * nothing and returns how long until the oldest one in the window expires (for `Retry-After`).
     */
    fun tryAcquire(clientIp: String): Duration? = limiter.tryAcquire(clientIp)
}
