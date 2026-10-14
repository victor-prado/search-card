package com.victor.mtgcardsearch.feedback.repository

import com.victor.mtgcardsearch.feedback.domain.Feedback
import org.springframework.data.jpa.repository.JpaRepository

interface FeedbackRepository : JpaRepository<Feedback, Long>
