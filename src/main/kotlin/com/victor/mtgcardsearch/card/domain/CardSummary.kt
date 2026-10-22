package com.victor.mtgcardsearch.card.domain

import java.math.BigDecimal
import java.time.LocalDate

/** One row of a search result — what the result list shows, without faces or legalities. */
data class CardSummary(
    val id: String,
    val name: String,
    /** normal, transform, modal_dfc, split, adventure… — e.g. for a "DFC" badge. */
    val layout: String,
    val manaCost: String?,
    val typeLine: String?,
    val cmc: BigDecimal?,
    val colors: List<String>?,
    val rarity: String?,
    val setCode: String?,
    val releasedAt: LocalDate?,
    val imageUrl: String?,
    /** Shown with the image (PRD §8). */
    val artist: String?,
    /** Estimate only (PRD §8). */
    val priceUsd: BigDecimal?,
    /** [priceUsd] in reais at the newest exchange rate (proposal 009); null without a price or a rate. */
    val priceBrl: BigDecimal? = null,
    /** Official Portuguese name (PRD §3.5), or null when the card was never printed in Portuguese. */
    val printedName: String? = null,
)
