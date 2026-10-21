package com.victor.mtgcardsearch.usage.service

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration
import java.time.ZoneId

/** `usage.*` in application.properties. */
@ConfigurationProperties("usage")
data class UsageProperties(
    /** false: nothing is counted and POST /api/usage answers 204 without looking at the body. */
    val enabled: Boolean = true,
    /** Days and weeks of the counters. */
    val zone: ZoneId = ZoneId.of("America/Sao_Paulo"),
    /** Weeks of empty-result search terms to keep. */
    val zeroResultWeeks: Long = 8,
    /** At most [RateLimit.max] POST /api/usage per client IP in any [RateLimit.window]. */
    val rateLimit: RateLimit = RateLimit(),
    /** The weekly report (UsageReportJob). */
    val report: Report = Report(),
) {
    data class RateLimit(val max: Int = 30, val window: Duration = Duration.ofMinutes(10))

    data class Report(
        val enabled: Boolean = true,
        /** Also sent right after startup — to see it without waiting for Monday. */
        val onStartup: Boolean = false,
    )
}
