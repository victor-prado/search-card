package com.victor.mtgcardsearch.price.service

import com.victor.mtgcardsearch.card.repository.CachedCardRepository
import com.victor.mtgcardsearch.price.domain.PricePoint
import com.victor.mtgcardsearch.price.repository.ExchangeRateRepository
import com.victor.mtgcardsearch.price.repository.PriceHistoryRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate

/** Price trend of a card's representative printing, from the daily snapshots the sync records. */
@Service
@Transactional(readOnly = true)
class PriceHistoryService(
    private val priceHistoryRepository: PriceHistoryRepository,
    private val cardRepository: CachedCardRepository,
    private val exchangeRateRepository: ExchangeRateRepository,
    private val clock: Clock,
) {
    /**
     * Daily points of the last [days] days, today (UTC) included, oldest first. Days without a snapshot
     * have no point. Each point in reais at its own day's rate (the newest on or before it). Null if no card has [cardId] as its Scryfall ID or oracle ID (like the detail view).
     */
    fun getPriceTrend(cardId: String, days: Int = DEFAULT_DAYS): List<PricePoint>? {
        require(days in 1..MAX_DAYS) { "days must be between 1 and $MAX_DAYS" }
        val card = cardRepository.findByIdOrNull(cardId) ?: cardRepository.findByOracleId(cardId) ?: return null

        val since = LocalDate.now(clock).minusDays(days - 1L)
        val rates = exchangeRateRepository.inEffectSince(since)
        return priceHistoryRepository.findRecentByCardId(card.id, since).map {
            PricePoint(it.capturedAt, it.priceUsd, rates.floorEntry(it.capturedAt)?.value?.toBrl(it.priceUsd))
        }
    }

    companion object {
        /** The mockup's default range. */
        const val DEFAULT_DAYS = 90
        const val MAX_DAYS = 3650
    }
}
