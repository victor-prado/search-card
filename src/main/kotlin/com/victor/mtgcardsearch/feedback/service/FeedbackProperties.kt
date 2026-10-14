package com.victor.mtgcardsearch.feedback.service

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/** `feedback.*` in application.properties. */
@ConfigurationProperties("feedback")
data class FeedbackProperties(
    /** At most [RateLimit.max] feedbacks per client IP in any [RateLimit.window]. */
    val rateLimit: RateLimit,
    /** Where each feedback is copied as an issue; off while [GitHub.token] or [GitHub.repo] is blank. */
    val github: GitHub = GitHub(),
) {
    data class RateLimit(val max: Int, val window: Duration)

    data class GitHub(
        /** Fine-grained token with only "Issues: read and write" on [repo]. */
        val token: String = "",
        /** `owner/name` of a private repository. */
        val repo: String = "",
        val baseUrl: String = "https://api.github.com",
    ) {
        fun isConfigured(): Boolean = token.isNotBlank() && REPO.matches(repo)

        override fun toString(): String = "GitHub(repo=$repo, baseUrl=$baseUrl)" // never the token

        private companion object {
            val REPO = Regex("[A-Za-z0-9-]+/[A-Za-z0-9._-]+")
        }
    }
}
