package com.victor.mtgcardsearch.sync.client

import tools.jackson.databind.PropertyNamingStrategies
import tools.jackson.databind.annotation.JsonNaming
import java.math.BigDecimal
import java.time.LocalDate

/** One line of a bulk file (Oracle Cards, Default Cards or All Cards) — a Scryfall card object. Only the fields the sync uses. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy::class)
data class ScryfallCard(
    val id: String,
    val oracleId: String? = null,
    val name: String,
    /** Printing language, e.g. "en", "pt". Oracle Cards is all English; All Cards has every language. */
    val lang: String = "en",
    val layout: String = "normal",
    val manaCost: String? = null,
    val cmc: BigDecimal? = null,
    val typeLine: String? = null,
    val oracleText: String? = null,
    /** Name, type line and text as printed — set only on non-English printings, and only at the top for single-face cards. */
    val printedName: String? = null,
    val printedTypeLine: String? = null,
    val printedText: String? = null,
    val power: String? = null,
    val toughness: String? = null,
    val loyalty: String? = null,
    val defense: String? = null,
    val colors: List<String>? = null,
    val colorIndicator: List<String>? = null,
    val colorIdentity: List<String> = emptyList(),
    val rarity: String? = null,
    val set: String? = null,
    val setName: String? = null,
    /** Text, not a number: "51", "51s", "★12". */
    val collectorNumber: String? = null,
    /** Printings that only exist online (MTG Arena, MTGO). */
    val digital: Boolean = false,
    val releasedAt: LocalDate? = null,
    val imageUris: ImageUris? = null,
    /** missing, placeholder, lowres or highres_scan. Many non-English printings only have a placeholder. */
    val imageStatus: String? = null,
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
        val printedName: String? = null,
        val printedTypeLine: String? = null,
        val printedText: String? = null,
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
