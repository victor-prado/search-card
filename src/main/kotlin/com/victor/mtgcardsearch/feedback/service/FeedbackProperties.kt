package com.victor.mtgcardsearch.feedback.service

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/** `feedback.*` in application.properties. */
@ConfigurationProperties("feedback")
data class FeedbackProperties(
    /** At most [RateLimit.max] feedbacks per client IP in any [RateLimit.window]. */
    val rateLimit: RateLimit,
) {
    data class RateLimit(val max: Int, val window: Duration)
}
