package com.victor.mtgcardsearch.feedback.service

import com.victor.mtgcardsearch.common.api.TooManyRequestsException
import com.victor.mtgcardsearch.feedback.domain.Feedback
import com.victor.mtgcardsearch.feedback.repository.FeedbackRepository
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/** Receives the "Dar feedback" dialog: validates, rate-limits per client IP and stores it. */
@Service
class FeedbackService(
    private val repository: FeedbackRepository,
    private val rateLimiter: FeedbackRateLimiter,
    private val events: ApplicationEventPublisher,
    private val clock: Clock,
) {
    /**
     * Stores the feedback, or does nothing when the hidden honeypot field [FeedbackForm.website] was
     * filled (a bot; it gets the same answer as everyone else).
     * @throws IllegalArgumentException when both answers are empty or a field is too long (→ 400)
     * @throws TooManyRequestsException when [clientIp] sent too many in the window (→ 429)
     */
    @Transactional
    fun submit(form: FeedbackForm, clientIp: String) {
        if (!form.website.isNullOrBlank()) return

        val usage = form.usage.clean()
        val message = form.message.clean()
        val name = form.name?.replace(WHITESPACE, " ").clean()
        require(usage != null || message != null) { "Write something in usage or message" }
        require((usage?.length ?: 0) <= MAX_TEXT) { "usage must have at most $MAX_TEXT characters" }
        require((message?.length ?: 0) <= MAX_TEXT) { "message must have at most $MAX_TEXT characters" }
        require((name?.length ?: 0) <= MAX_NAME) { "name must have at most $MAX_NAME characters" }

        rateLimiter.tryAcquire(clientIp)?.let { throw TooManyRequestsException(it) }
        val saved = repository.save(Feedback(usage, message, name, clock.instant()))
        // After the commit, FeedbackIssueNotifier copies it to GitHub (when configured)
        events.publishEvent(FeedbackSubmitted(saved.id!!, usage, message, name, saved.createdAt))
    }

    /** Who to thank on the "Sobre" page: the names approved by hand (`thanks_approved`), once each. */
    @Transactional(readOnly = true)
    fun thanks(): List<String> = repository.findApprovedNames()

    /** Trimmed, and blank as null. */
    private fun String?.clean(): String? = this?.trim()?.ifEmpty { null }

    companion object {
        const val MAX_TEXT = 2000
        const val MAX_NAME = 60
        private val WHITESPACE = Regex("\\s+")
    }
}

/** The dialog's fields; any of them may be missing from the JSON. */
data class FeedbackForm(
    val usage: String? = null,
    val message: String? = null,
    val name: String? = null,
    /** Honeypot: hidden from people, so only bots fill it. */
    val website: String? = null,
)
