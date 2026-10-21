package com.victor.mtgcardsearch.usage.service

import com.victor.mtgcardsearch.feedback.github.GitHubIssueClient
import com.victor.mtgcardsearch.feedback.service.FeedbackProperties
import com.victor.mtgcardsearch.usage.repository.UsageReader
import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.scheduling.annotation.Async
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.LocalDate

/**
 * The weekly usage report: every Monday morning (`usage.report.cron`, São Paulo time), the numbers of
 * the week that just ended, as an issue in the feedback's private GitHub repository (the same token
 * and repository, `FEEDBACK_GITHUB_*`). Without them, only the log. Off with `usage.report.enabled`.
 */
@Component
class UsageReportJob(
    private val properties: UsageProperties,
    private val counter: UsageCounter,
    private val reader: UsageReader,
    private val github: GitHubIssueClient,
    feedback: FeedbackProperties,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val toGitHub = feedback.github.isConfigured()

    /** The report of the week before [today]'s, from the database. */
    fun build(today: LocalDate = counter.today()): WeeklyReport {
        val week = counter.weekOf(today).minusWeeks(1)
        return WeeklyReport(
            week = week,
            daily = reader.dailyTotals(week),
            previousDaily = reader.dailyTotals(week.minusWeeks(1)),
            events = reader.events(week),
            topCards = reader.topCards(week, TOP_CARDS),
            zeroResults = reader.topZeroResults(week, TOP_TERMS),
        )
    }

    @Scheduled(cron = "\${usage.report.cron}", zone = "\${usage.zone}")
    fun weekly() = send()

    /** `usage.report.on-startup=true`: also right after startup, to see the report without waiting. */
    @Async
    @EventListener(ApplicationReadyEvent::class)
    fun onStartup() {
        if (properties.report.onStartup) send()
    }

    fun send() {
        if (!properties.enabled || !properties.report.enabled) return
        try {
            counter.flush() // the last minute of counts too
            val report = build()
            if (toGitHub) {
                val number = github.createIssue(report.title(), report.markdown())
                log.info("Weekly usage report for {} sent as GitHub issue #{}", report.week, number)
            } else {
                log.info("Weekly usage report (GitHub is off):\n# {}\n\n{}", report.title(), report.markdown())
            }
        } catch (e: Exception) {
            log.error("Could not send the weekly usage report: {}", e.message)
        }
    }

    private companion object {
        const val TOP_CARDS = 10
        const val TOP_TERMS = 20
    }
}
