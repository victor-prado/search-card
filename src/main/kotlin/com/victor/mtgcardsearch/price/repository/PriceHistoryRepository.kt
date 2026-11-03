package com.victor.mtgcardsearch.price.repository

import com.victor.mtgcardsearch.price.domain.PriceHistory
import org.springframework.data.jpa.repository.JpaRepository
import java.time.LocalDate

interface PriceHistoryRepository : JpaRepository<PriceHistory, Long> {

    fun existsByCardIdAndCapturedAt(cardId: String, capturedAt: LocalDate): Boolean
}
