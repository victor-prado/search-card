package com.victor.mtgcardsearch.deck.service

import com.victor.mtgcardsearch.card.repository.CachedCardRepository
import com.victor.mtgcardsearch.deck.domain.CardTournaments
import com.victor.mtgcardsearch.deck.domain.DeckCard
import com.victor.mtgcardsearch.deck.domain.DeckDetail
import com.victor.mtgcardsearch.deck.repository.DeckRepository
import com.victor.mtgcardsearch.price.domain.ExchangeRate
import com.victor.mtgcardsearch.price.repository.ExchangeRateRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

/** The tournament decks of the card detail and the deck page (proposta 016). Reads only the local database. */
@Service
@Transactional(readOnly = true)
class DeckService(
    private val decks: DeckRepository,
    private val cards: CachedCardRepository,
    private val exchangeRates: ExchangeRateRepository,
    private val clock: Clock,
) {
    /**
     * How much the card with Scryfall ID (or oracle ID) [id] was played in the last 4 weeks, and the newest decks
     * with it; null when the card does not exist. Empty lists when it was not played (the section is hidden).
     */
    fun cardTournaments(id: String): CardTournaments? {
        val card = cards.findByIdOrNull(id) ?: cards.findByOracleId(id) ?: return null
        val since = LocalDate.now(clock.withZone(ZoneOffset.UTC)).minusDays(PERIOD_DAYS - 1)
        return CardTournaments(
            since = since,
            formats = decks.formatShares(card.oracleId, since),
            decks = decks.recentWithCard(card.oracleId, since, RECENT_DECKS),
        )
    }

    /** The deck [id] with its cards and price; null when it does not exist. */
    fun deck(id: Long): DeckDetail? {
        val row = decks.findDeck(id) ?: return null
        return detail(row, decks.cards(id), exchangeRates.latest())
    }

    companion object {
        /** The card page shows the last 4 weeks, today included. */
        const val PERIOD_DAYS = 28L
        const val RECENT_DECKS = 5

        fun detail(row: DeckRepository.DeckRow, cards: List<DeckCard>, rate: ExchangeRate?): DeckDetail {
            val totalUsd = cards.mapNotNull { c -> c.priceUsd?.multiply(c.quantity.toBigDecimal()) }
                .fold(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2)
            return DeckDetail(
                id = row.id,
                event = row.event,
                placement = row.placement,
                record = row.record,
                incomplete = row.incomplete,
                cards = cards,
                totalUsd = totalUsd,
                totalBrl = rate?.toBrl(totalUsd),
                cardsWithoutPrice = cards.count { it.priceUsd == null },
                exchangeRate = rate,
            )
        }
    }
}
