package com.victor.mtgcardsearch.sync.service

import java.time.LocalDate

/** A tournament as [DecklistWriter] stores it, whatever the source: its cards already matched to the catalog. */
data class DeckEvent(
    /** The event id at the source, unique per source. */
    val sourceId: String,
    val name: String,
    /** `challenge`, `league`, … (MTGO) or `tournament` (TopDeck.gg). */
    val eventType: String,
    /** As Scryfall names it in the legalities: `pauper`, `modern`, `commander`. */
    val format: String,
    val playedOn: LocalDate,
    val players: Int?,
    /** The event page at the source, for the credit and the link. */
    val url: String,
    val decks: List<DeckEntry>,
)

data class DeckEntry(
    val placement: Int?,
    val record: String?,
    /** One per card and part of the deck; a card twice in the same part is added up by the writer. */
    val lines: List<DeckLine>,
    /** Card lines of the list that matched no catalog card and were left out (the deck is then incomplete). */
    val missing: Int,
)

data class DeckLine(
    val oracleId: String,
    val sideboard: Boolean,
    val quantity: Int,
    /** The commander, or one of the two (partners, a background), of a Commander deck. */
    val commander: Boolean = false,
)
