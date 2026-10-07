package com.victor.mtgcardsearch.price.repository

import com.victor.mtgcardsearch.price.domain.PriceHistory
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.time.LocalDate

interface PriceHistoryRepository : JpaRepository<PriceHistory, Long> {

    /** Snapshots captured on or after [since], oldest first — the points of the trend line. */
    @Query(
        """
        SELECT ph FROM PriceHistory ph
        WHERE ph.card.id = :cardId AND ph.capturedAt >= :since
        ORDER BY ph.capturedAt
        """,
    )
    fun findRecentByCardId(cardId: String, since: LocalDate): List<PriceHistory>

    fun existsByCardIdAndCapturedAt(cardId: String, capturedAt: LocalDate): Boolean
}
