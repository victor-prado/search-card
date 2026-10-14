package com.victor.mtgcardsearch.feedback.service

import java.time.Instant

/** Published after a feedback is stored; listeners run once the transaction commits. */
data class FeedbackSubmitted(
    val id: Long,
    val usage: String?,
    val message: String?,
    val name: String?,
    val createdAt: Instant,
)
