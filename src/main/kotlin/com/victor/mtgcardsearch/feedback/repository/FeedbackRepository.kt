package com.victor.mtgcardsearch.feedback.repository

import com.victor.mtgcardsearch.feedback.domain.Feedback
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

interface FeedbackRepository : JpaRepository<Feedback, Long> {

    /**
     * Names approved for the thanks on the "Sobre" page, once each (ignoring case), in the order of
     * each person's first approved feedback. Names are stored trimmed and with single spaces.
     */
    @Query(
        nativeQuery = true,
        value = """
        SELECT name FROM (
            SELECT DISTINCT ON (lower(name)) name, id
            FROM feedback
            WHERE thanks_approved AND name IS NOT NULL
            ORDER BY lower(name), id
        ) first_approved
        ORDER BY id
        """,
    )
    fun findApprovedNames(): List<String>
}
