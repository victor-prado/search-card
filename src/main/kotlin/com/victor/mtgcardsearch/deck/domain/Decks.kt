package com.victor.mtgcardsearch.deck.domain

import com.victor.mtgcardsearch.price.domain.ExchangeRate
import java.math.BigDecimal
import java.time.LocalDate

/** The "Em torneios" section of the card detail (proposta 016): how much a card is played lately, and where. */
data class CardTournaments(
    /** The first day counted (the last 4 weeks, today included). */
    val since: LocalDate,
    /** One per format with at least one deck with the card in the period, most played first. */
    val formats: List<FormatShare>,
    /** The newest decks with the card in the period, at most five. */
    val decks: List<DeckSummary>,
)

data class FormatShare(
    /** As Scryfall names it in the legalities: `pauper`, `modern`. */
    val format: String,
    /** Decks of this format stored in the period. */
    val deckCount: Int,
    /** How many of them have the card, in the main deck or the sideboard. */
    val decksWithCard: Int,
    /** [decksWithCard] / [deckCount], from 0 to 1, three decimals. */
    val share: BigDecimal,
    /** Copies per deck that has the card (main deck and sideboard), one decimal. */
    val avgCopies: BigDecimal,
    /** The part of those copies in the main deck, from 0 to 1, two decimals: low means "mostly in the sideboard". */
    val mainboardShare: BigDecimal,
)

/** A deck in a list: the event it was played in and how it did. */
data class DeckSummary(
    val id: Long,
    val event: String,
    val eventType: String,
    val format: String,
    val playedOn: LocalDate,
    /** How many played the event; null in a League. */
    val players: Int?,
    /** The final rank in a Challenge; null in a League. */
    val placement: Int?,
    /** Wins and losses, e.g. `5-0`. */
    val record: String?,
    /** Copies of the card asked about, main deck and sideboard. */
    val copies: Int,
)

/** The deck page (`/decks/:id`). Nothing about who played (princípio 4). */
data class DeckDetail(
    val id: Long,
    val event: Tournament,
    val placement: Int?,
    val record: String?,
    /** Some card of the list did not match the catalog and is missing here. */
    val incomplete: Boolean,
    /** Main deck first, then the sideboard; by mana value and name within each. */
    val cards: List<DeckCard>,
    /** Sum of quantity × price of the cards that have one, main deck and sideboard; estimate only (PRD §8). */
    val totalUsd: BigDecimal,
    /** [totalUsd] in reais at [exchangeRate]; null without a rate. */
    val totalBrl: BigDecimal?,
    /** Cards with no price, left out of the totals. */
    val cardsWithoutPrice: Int,
    val exchangeRate: ExchangeRate?,
)

data class Tournament(
    val name: String,
    val eventType: String,
    val format: String,
    val playedOn: LocalDate,
    val players: Int?,
    /** `mtgo`. */
    val source: String,
    /** The event page at the source, for the credit and the link. */
    val url: String,
)

data class DeckCard(
    /** Scryfall ID of the card's representative printing: the card detail route. */
    val id: String,
    val name: String,
    /** The official Portuguese name, or null without a translation (the frontend decides whether to show it). */
    val printedName: String?,
    val typeLine: String?,
    val manaCost: String?,
    val cmc: BigDecimal?,
    /** Scryfall's `normal` image of the representative printing, for the preview. */
    val imageUrl: String?,
    val quantity: Int,
    val sideboard: Boolean,
    /** Price of one copy (representative printing, non-foil); null when Scryfall has none. */
    val priceUsd: BigDecimal?,
    val priceBrl: BigDecimal?,
)
