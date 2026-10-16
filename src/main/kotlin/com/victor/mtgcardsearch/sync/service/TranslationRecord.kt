package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.ScryfallCard
import java.time.LocalDate

/**
 * A card_translations row: the official printed text of one non-English printing (PRD §3.5), kept as an
 * attribute of the card. [TranslationSyncService] keeps the [best] one per card.
 */
data class TranslationRecord(
    val oracleId: String,
    val lang: String,
    /** Faces joined by " // ", like cached_cards.name. */
    val printedName: String?,
    val printedTypeLine: String?,
    /** Faces joined by "\n//\n", like cached_cards.oracle_text. */
    val printedText: String?,
    /** Empty for single-face cards. */
    val faces: List<Face>,
    /** Null when Scryfall only has a placeholder: the detail view then keeps the English image. */
    val imageUrl: String?,
    /** Who illustrated this printing — the credit that goes with [imageUrl] (PRD §8). */
    val artist: String?,
    val setCode: String?,
    val releasedAt: LocalDate?,
    /** The printed name differs from the English one — some Portuguese printings carry the English name. */
    val nameTranslated: Boolean,
) {
    data class Face(
        val faceIndex: Int,
        val printedName: String?,
        val printedTypeLine: String?,
        val printedText: String?,
        val imageUrl: String?,
    )

    private val hasText get() = printedText != null

    private val hasImage get() = imageUrl != null || faces.any { it.imageUrl != null }

    companion object {
        private const val FACE_NAME_SEPARATOR = " // "
        private const val FACE_TEXT_SEPARATOR = "\n//\n"
        private val NO_IMAGE = setOf("missing", "placeholder")

        /**
         * Which printing represents a card's translation: a translated name, then translated text, then a
         * real image, then the newest. (Delver of Secrets: the MID printing in Portuguese keeps the English
         * names, the ISD one has "Investigador de Segredos".)
         */
        val BY_QUALITY: Comparator<TranslationRecord> = compareBy<TranslationRecord>(
            { it.nameTranslated }, { it.hasText }, { it.hasImage }, { it.releasedAt },
        )

        fun best(a: TranslationRecord, b: TranslationRecord) = if (BY_QUALITY.compare(b, a) > 0) b else a

        /**
         * Maps a printing of the card named [englishName] to a row, or null when nothing on it is translated
         * (no oracle_id, or neither a translated name nor printed text).
         */
        fun from(card: ScryfallCard, englishName: String): TranslationRecord? {
            val oracleId = card.oracleId ?: return null
            val showImages = card.imageStatus !in NO_IMAGE
            val faces = card.cardFaces.mapIndexed { index, face ->
                Face(
                    faceIndex = index,
                    printedName = face.printedName.orNull(),
                    printedTypeLine = face.printedTypeLine.orNull(),
                    printedText = face.printedText.orNull(),
                    imageUrl = face.imageUris?.normal?.takeIf { showImages },
                )
            }
            // Scryfall puts the printed fields of multi-face cards on the faces only; a face without one keeps its English name
            val printedName = card.printedName.orNull()
                ?: faces.takeIf { f -> f.any { it.printedName != null } }
                    ?.mapIndexed { i, face -> face.printedName ?: card.cardFaces[i].name }?.joinToString(FACE_NAME_SEPARATOR)
            val printedText = card.printedText.orNull()
                ?: faces.mapNotNull { it.printedText }.joinOrNull(FACE_TEXT_SEPARATOR)
            val nameTranslated = printedName != null && !printedName.equals(englishName, ignoreCase = true)
            if (!nameTranslated && printedText == null) return null

            return TranslationRecord(
                oracleId = oracleId,
                lang = card.lang,
                printedName = printedName,
                printedTypeLine = card.printedTypeLine.orNull()
                    ?: faces.mapNotNull { it.printedTypeLine }.joinOrNull(FACE_NAME_SEPARATOR),
                printedText = printedText,
                faces = faces,
                imageUrl = (card.imageUris?.normal ?: card.cardFaces.firstOrNull()?.imageUris?.normal)?.takeIf { showImages },
                artist = card.artist ?: card.cardFaces.firstOrNull()?.artist,
                setCode = card.set,
                releasedAt = card.releasedAt,
                nameTranslated = nameTranslated,
            )
        }

        private fun String?.orNull() = this?.ifBlank { null }

        private fun List<String>.joinOrNull(separator: String) = if (isEmpty()) null else joinToString(separator)
    }
}
