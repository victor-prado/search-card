package com.victor.mtgcardsearch.card.domain

import java.math.BigDecimal
import java.time.LocalDate
import java.time.OffsetDateTime

/** Everything the card detail screen shows (PRD §3.2, mockup "Detalhe da carta"). */
data class CardDetail(
    /** Scryfall ID of the representative printing. */
    val id: String,
    val oracleId: String,
    val name: String,
    /** normal, transform, modal_dfc, split, adventure… — tells the UI how to show the faces. */
    val layout: String,
    val manaCost: String?,
    val cmc: BigDecimal?,
    val typeLine: String?,
    /** For multi-face cards, all faces' text joined; show [faces] instead. */
    val oracleText: String?,
    val power: String?,
    val toughness: String?,
    val loyalty: String?,
    val defense: String?,
    val colors: List<String>?,
    val colorIndicator: List<String>?,
    val colorIdentity: List<String>,
    /** Rarity and set of the representative printing. */
    val rarity: String?,
    val setCode: String?,
    val releasedAt: LocalDate?,
    val imageUrl: String?,
    /** Must stay visible next to the image (PRD §8). */
    val artist: String?,
    /** Estimate only, never a sale price (PRD §8). */
    val priceUsd: BigDecimal?,
    /** When Scryfall last updated this data (the bulk file's date). */
    val updatedAt: OffsetDateTime?,
    /** Format → legal / not_legal / restricted / banned, straight from Scryfall, in Scryfall's format order. */
    val legalities: Map<String, String>,
    /** Faces in order (0 = front); empty for single-faced cards. */
    val faces: List<Face>,
) {
    data class Face(
        val index: Int,
        val name: String,
        val manaCost: String?,
        val typeLine: String?,
        val oracleText: String?,
        val power: String?,
        val toughness: String?,
        val loyalty: String?,
        val defense: String?,
        val colors: List<String>?,
        val colorIndicator: List<String>?,
        /** Only for faces with their own image (transform / modal DFC); otherwise use the card's image. */
        val imageUrl: String?,
    )
}
