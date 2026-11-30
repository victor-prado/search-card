package com.victor.mtgcardsearch.card.domain

import com.victor.mtgcardsearch.price.domain.ExchangeRate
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
    /** Name of the representative printing's set; null when that printing is online-only (not in card_printings). */
    val setName: String? = null,
    val releasedAt: LocalDate?,
    val imageUrl: String?,
    /** Must stay visible next to the image (PRD §8). */
    val artist: String?,
    /** Estimate only, never a sale price (PRD §8). */
    val priceUsd: BigDecimal?,
    /** [priceUsd] in reais at [exchangeRate] (proposal 009); null without a price or a rate. */
    val priceBrl: BigDecimal? = null,
    /** The newest exchange rate, the one [priceBrl] uses — for "converted at the rate of 21/10". */
    val exchangeRate: ExchangeRate? = null,
    /** When Scryfall last updated this data (the bulk file's date). */
    val updatedAt: OffsetDateTime?,
    /** Format → legal / not_legal / restricted / banned, straight from Scryfall, in Scryfall's format order. */
    val legalities: Map<String, String>,
    /** Faces in order (0 = front); empty for single-faced cards. */
    val faces: List<Face>,
    /**
     * Official printed text by language — today only "pt" (PRD §3.5) —, or empty when the card was never
     * printed in another language. Printed text can predate errata: [oracleText] stays the reference.
     */
    val translations: Map<String, Translation> = emptyMap(),
    /** Wizards rulings (proposal 007), in English as published, oldest first; empty without any. */
    val rulings: List<Ruling> = emptyList(),
    /**
     * How many paper printings the card has (proposal 015): the "Impressão" combobox shows the total and only
     * loads the list (`GET /api/cards/{id}/printings`) when opened. 0 for online-only cards.
     */
    val printingsCount: Int = 0,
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

    /** One printing's official translation, chosen by the sync (arquitetura §4.5.1). */
    data class Translation(
        /** Faces joined by " // ", like [CardDetail.name]. */
        val printedName: String?,
        val printedTypeLine: String?,
        /** Faces joined, like [CardDetail.oracleText]; show [faces] instead for multi-face cards. */
        val printedText: String?,
        /** Same order and indexes as [CardDetail.faces]; empty for single-faced cards. */
        val faces: List<TranslationFace>,
        /** That printing's image, or null when Scryfall only has a placeholder — then keep [CardDetail.imageUrl]. */
        val imageUrl: String?,
        /** Who illustrated that printing: the credit to show with [imageUrl] (PRD §8); null until the next sync fills it. */
        val artist: String?,
        /** The translated printing, not the representative one. */
        val setCode: String?,
        val releasedAt: LocalDate?,
    )

    data class Ruling(
        val publishedAt: LocalDate,
        val comment: String,
    )

    data class TranslationFace(
        val index: Int,
        val printedName: String?,
        val printedTypeLine: String?,
        val printedText: String?,
        /** Only for faces with their own image (transform / modal DFC). */
        val imageUrl: String?,
    )
}
