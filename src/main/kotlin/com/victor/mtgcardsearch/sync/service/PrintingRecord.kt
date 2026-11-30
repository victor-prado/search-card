package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.ScryfallCard
import java.math.BigDecimal
import java.time.LocalDate

/** A card_printings row: one printing of a catalog card (proposal 015, arquitetura §4.5.4). */
data class PrintingRecord(
    val id: String,
    val oracleId: String,
    val setCode: String,
    val setName: String,
    val collectorNumber: String,
    val lang: String,
    val releasedAt: LocalDate,
    val rarity: String?,
    val imageUrl: String?,
    /** Only when the faces have their own image (transform / modal DFC); empty otherwise. */
    val faces: List<Face>,
    val artist: String?,
    val priceUsd: BigDecimal?,
) {
    data class Face(val faceIndex: Int, val imageUrl: String, val artist: String?)

    companion object {
        /**
         * Maps a Default Cards line to a row, or null when it is not a printing to show: the same extras the
         * catalog leaves out ([CardRecord.EXTRA_LAYOUTS]), online-only printings, cards outside [catalog]
         * and lines missing what the combobox needs (set, number, date).
         */
        fun from(card: ScryfallCard, catalog: Set<String>): PrintingRecord? {
            if (card.layout in CardRecord.EXTRA_LAYOUTS || card.digital) return null
            val oracleId = card.oracleId ?: return null
            if (oracleId !in catalog) return null
            val faces = card.cardFaces.mapIndexedNotNull { index, face ->
                face.imageUris?.normal?.let { Face(index, it, face.artist) }
            }
            return PrintingRecord(
                id = card.id,
                oracleId = oracleId,
                setCode = card.set ?: return null,
                setName = card.setName ?: return null,
                collectorNumber = card.collectorNumber ?: return null,
                lang = card.lang,
                releasedAt = card.releasedAt ?: return null,
                rarity = card.rarity,
                imageUrl = card.imageUris?.normal ?: faces.firstOrNull()?.imageUrl,
                faces = faces,
                artist = card.artist ?: card.cardFaces.firstOrNull()?.artist,
                priceUsd = card.prices?.usd,
            )
        }
    }
}
