package com.victor.mtgcardsearch.card.repository

import com.victor.mtgcardsearch.card.domain.CardDetail
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue
import java.time.LocalDate

/** Reads card_translations, which the translation sync writes (arquitetura §4.5.1). */
@Repository
class CardTranslationRepository(
    private val jdbc: JdbcTemplate,
    private val jsonMapper: JsonMapper,
) {
    /** The card's official translations by language ("pt" → …); empty when it was never printed in another language. */
    fun findByOracleId(oracleId: String): Map<String, CardDetail.Translation> {
        val translations = LinkedHashMap<String, CardDetail.Translation>()
        jdbc.query(
            """
            SELECT lang, printed_name, printed_type_line, printed_text, faces, image_url, artist, set_code, released_at
            FROM card_translations WHERE oracle_id = ? ORDER BY lang
            """.trimIndent(),
            { rs ->
                translations[rs.getString("lang")] = CardDetail.Translation(
                    printedName = rs.getString("printed_name"),
                    printedTypeLine = rs.getString("printed_type_line"),
                    printedText = rs.getString("printed_text"),
                    faces = rs.getString("faces")?.let { json ->
                        jsonMapper.readValue<List<StoredFace>>(json).sortedBy { it.faceIndex }.map { it.toFace() }
                    }.orEmpty(),
                    imageUrl = rs.getString("image_url"),
                    artist = rs.getString("artist"),
                    setCode = rs.getString("set_code"),
                    releasedAt = rs.getObject("released_at", LocalDate::class.java),
                )
            },
            oracleId,
        )
        return translations
    }

    /** A face as the sync stores it in card_translations.faces (`TranslationRecord.Face`). */
    private data class StoredFace(
        val faceIndex: Int,
        val printedName: String? = null,
        val printedTypeLine: String? = null,
        val printedText: String? = null,
        val imageUrl: String? = null,
    ) {
        fun toFace() = CardDetail.TranslationFace(faceIndex, printedName, printedTypeLine, printedText, imageUrl)
    }
}
