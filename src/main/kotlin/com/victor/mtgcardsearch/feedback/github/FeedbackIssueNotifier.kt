package com.victor.mtgcardsearch.feedback.github

import com.victor.mtgcardsearch.feedback.service.FeedbackProperties
import com.victor.mtgcardsearch.feedback.service.FeedbackSubmitted
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

/**
 * Copies each feedback to an issue in a private GitHub repository: a second copy outside the database,
 * and an e-mail from GitHub for every new one. Runs after the commit, on another thread: the person
 * never waits for GitHub, and a GitHub failure only logs (the feedback is already in the database).
 * Off unless FEEDBACK_GITHUB_TOKEN and FEEDBACK_GITHUB_REPO are set (local development, tests).
 */
@Component
class FeedbackIssueNotifier(private val client: GitHubIssueClient, properties: FeedbackProperties) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val enabled = properties.github.isConfigured()

    init {
        val github = properties.github
        when {
            enabled -> log.info("Feedback is copied to GitHub issues in {}", github.repo)
            github.token.isBlank() && github.repo.isBlank() -> log.info("Feedback copy to GitHub is off")
            else -> log.warn(
                "Feedback copy to GitHub is off: set both FEEDBACK_GITHUB_TOKEN and FEEDBACK_GITHUB_REPO (owner/name)",
            )
        }
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onFeedback(feedback: FeedbackSubmitted) {
        if (!enabled) return
        try {
            val number = client.createIssue(FeedbackIssue.title(feedback), FeedbackIssue.body(feedback))
            log.info("Feedback {} copied to GitHub issue #{}", feedback.id, number)
        } catch (e: Exception) {
            // Never the feedback's text in the log: only which one failed and why
            log.error("Could not copy feedback {} to GitHub: {}", feedback.id, e.message)
        }
    }
}
