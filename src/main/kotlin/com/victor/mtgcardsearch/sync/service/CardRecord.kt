package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.ScryfallCard
import java.math.BigDecimal
import java.time.LocalDate

/** A cached_cards row (plus its card_faces rows) ready to be written by [CatalogWriter]. */
data class CardRecord(
    val id: String,
    val oracleId: String,
    val name: String,
    val layout: String,
    val manaCost: String?,
    val cmc: BigDecimal?,
    val typeLine: String?,
    val oracleText: String?,
    val power: String?,
    val toughness: String?,
    val loyalty: String?,
    val defense: String?,
    val colors: List<String>?,
    val colorIndicator: List<String>?,
    val colorIdentity: List<String>,
    val rarity: String?,
    val setCode: String?,
    val releasedAt: LocalDate?,
    val imageUrl: String?,
    val artist: String?,
    val priceUsd: BigDecimal?,
    val legalities: Map<String, String>,
    val faces: List<FaceRecord>,
) {
    data class FaceRecord(
        val faceIndex: Int,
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
        val imageUrl: String?,
    )

    companion object {
        /**
         * Scryfall objects that are not game cards. Scryfall's own search hides them by default, and
         * none is legal in any format; keeping them would add duplicates like "Lightning Bolt // Lightning Bolt".
         */
        val EXTRA_LAYOUTS = setOf(
            "art_series", "token", "double_faced_token", "emblem", "planar", "scheme", "vanguard", "front_card",
        )

        private const val FACE_TEXT_SEPARATOR = "\n//\n"
        private const val FACE_COST_SEPARATOR = " // "
        private val COLOR_ORDER = listOf("W", "U", "B", "R", "G")

        /** Maps a bulk-file card to a row, or null when it should not be in the catalog (extras, no oracle_id). */
        fun from(card: ScryfallCard): CardRecord? {
            if (card.layout in EXTRA_LAYOUTS) return null
            val oracleId = card.oracleId ?: return null
            val faces = card.cardFaces

            return CardRecord(
                id = card.id,
                oracleId = oracleId,
                name = card.name,
                layout = card.layout,
                manaCost = card.manaCost?.ifBlank { null }
                    ?: faces.mapNotNull { it.manaCost?.ifBlank { null } }.joinOrNull(FACE_COST_SEPARATOR),
                cmc = card.cmc,
                typeLine = card.typeLine,
                // Multi-face cards keep their text on the faces; concatenate it so text search finds them (arquitetura §4.4)
                oracleText = card.oracleText?.ifBlank { null }
                    ?: faces.mapNotNull { it.oracleText?.ifBlank { null } }.joinOrNull(FACE_TEXT_SEPARATOR),
                // Multi-face cards keep these on the faces only
                power = card.power,
                toughness = card.toughness,
                loyalty = card.loyalty,
                defense = card.defense,
                // Transform / modal DFCs only have colors per face: use the union, so color filters find them
                colors = card.colors ?: faces.mapNotNull { it.colors }.takeIf { it.isNotEmpty() }
                    ?.flatten()?.toSet()?.sortedBy { COLOR_ORDER.indexOf(it) },
                colorIndicator = card.colorIndicator,
                colorIdentity = card.colorIdentity,
                rarity = card.rarity,
                setCode = card.set,
                releasedAt = card.releasedAt,
                imageUrl = card.imageUris?.normal ?: faces.firstOrNull()?.imageUris?.normal,
                artist = card.artist ?: faces.firstOrNull()?.artist,
                priceUsd = card.prices?.usd,
                legalities = card.legalities,
                faces = faces.mapIndexed { index, face ->
                    FaceRecord(
                        faceIndex = index,
                        name = face.name,
                        manaCost = face.manaCost?.ifBlank { null },
                        typeLine = face.typeLine,
                        oracleText = face.oracleText?.ifBlank { null },
                        power = face.power,
                        toughness = face.toughness,
                        loyalty = face.loyalty,
                        defense = face.defense,
                        colors = face.colors,
                        colorIndicator = face.colorIndicator,
                        imageUrl = face.imageUris?.normal,
                    )
                },
            )
        }

        private fun List<String>.joinOrNull(separator: String) = if (isEmpty()) null else joinToString(separator)
    }
}
