package com.victor.mtgcardsearch.card.domain

import java.math.BigDecimal
import java.time.LocalDate

/** One paper printing of a card (proposal 015), for the "Impressão" combobox of the detail screen. */
data class CardPrinting(
    /** Scryfall ID of this printing. */
    val id: String,
    val setCode: String,
    val setName: String,
    /** Text, not a number: "51", "51s", "★12". */
    val collectorNumber: String,
    /** "en", or the only language a printing came out in. */
    val lang: String,
    val releasedAt: LocalDate,
    val rarity: String?,
    /** Scryfall's `normal` image; for transform / modal DFCs, the front's. */
    val imageUrl: String?,
    /** Only when the faces have their own image (transform / modal DFC); empty otherwise. */
    val faces: List<Face>,
    /** Must stay visible next to the image (PRD §8). */
    val artist: String?,
    /** Non-foil; estimate only (PRD §8). Null when Scryfall has none. */
    val priceUsd: BigDecimal?,
    /** [priceUsd] in reais at the newest rate (proposal 009); null without a price or a rate. */
    val priceBrl: BigDecimal?,
    /** This set also came out in Portuguese (the translation sync's keys, proposal 015). */
    val inPortuguese: Boolean,
    /** The printing the rest of the app shows (cached_cards.id). */
    val representative: Boolean,
) {
    data class Face(val index: Int, val imageUrl: String, val artist: String?)
}
