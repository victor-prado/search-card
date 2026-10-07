package com.victor.mtgcardsearch.sync.client

import tools.jackson.databind.PropertyNamingStrategies
import tools.jackson.databind.annotation.JsonNaming
import java.math.BigDecimal
import java.time.LocalDate

/** One line of the Oracle Cards bulk file — a Scryfall card object. Only the fields the sync uses. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy::class)
data class ScryfallCard(
    val id: String,
    val oracleId: String? = null,
    val name: String,
    val layout: String = "normal",
    val manaCost: String? = null,
    val cmc: BigDecimal? = null,
    val typeLine: String? = null,
    val oracleText: String? = null,
    val power: String? = null,
    val toughness: String? = null,
    val loyalty: String? = null,
    val defense: String? = null,
    val colors: List<String>? = null,
    val colorIndicator: List<String>? = null,
    val colorIdentity: List<String> = emptyList(),
    val rarity: String? = null,
    val set: String? = null,
    val releasedAt: LocalDate? = null,
    val imageUris: ImageUris? = null,
    val artist: String? = null,
    val prices: Prices? = null,
    val legalities: Map<String, String> = emptyMap(),
    /** Present on transform / modal DFC / split / adventure… cards; those may lack the top-level text, colors and image. */
    val cardFaces: List<Face> = emptyList(),
) {
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy::class)
    data class Face(
        val name: String,
        val manaCost: String? = null,
        val typeLine: String? = null,
        val oracleText: String? = null,
        val power: String? = null,
        val toughness: String? = null,
        val loyalty: String? = null,
        val defense: String? = null,
        val colors: List<String>? = null,
        val colorIndicator: List<String>? = null,
        val imageUris: ImageUris? = null,
        val artist: String? = null,
    )

    data class ImageUris(val normal: String? = null)

    /** Scryfall sends prices as strings, e.g. "0.25"; null when there is no price. */
    data class Prices(val usd: BigDecimal? = null)
}
