package com.victor.mtgcardsearch.card.repository

import com.victor.mtgcardsearch.card.domain.CardPrinting
import com.victor.mtgcardsearch.sync.service.PrintingKey
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue
import java.time.LocalDate

/** Reads card_printings, which the printings sync writes (arquitetura §4.5.4). */
@Repository
class CardPrintingRepository(
    private val jdbc: JdbcTemplate,
    private val jsonMapper: JsonMapper,
) {
    /**
     * Every paper printing of the card [oracleId], newest first (then by set and collector number, so promo
     * variants sit next to their set). [representativeId] marks the printing the rest of the app shows.
     */
    fun findByOracleId(oracleId: String, representativeId: String): List<CardPrinting> =
        jdbc.query(
            """
            SELECT p.id, p.set_code, p.set_name, p.collector_number, p.lang, p.released_at, p.rarity, p.image_url,
                   p.faces, p.artist, p.price_usd,
                   round(p.price_usd * (SELECT usd_brl FROM exchange_rates ORDER BY rate_date DESC LIMIT 1), 2) AS price_brl,
                   coalesce(${PrintingKey.sql("p")} = ANY (t.printings), false) AS in_portuguese
            FROM card_printings p
            LEFT JOIN card_translations t ON t.oracle_id = p.oracle_id AND t.lang = 'pt'
            WHERE p.oracle_id = ?
            ORDER BY p.released_at DESC, p.set_code, length(p.collector_number), p.collector_number
            """.trimIndent(),
            { rs, _ ->
                CardPrinting(
                    id = rs.getString("id"),
                    setCode = rs.getString("set_code"),
                    setName = rs.getString("set_name"),
                    collectorNumber = rs.getString("collector_number"),
                    lang = rs.getString("lang"),
                    releasedAt = rs.getObject("released_at", LocalDate::class.java),
                    rarity = rs.getString("rarity"),
                    imageUrl = rs.getString("image_url"),
                    faces = rs.getString("faces")?.let { json ->
                        jsonMapper.readValue<List<StoredFace>>(json).sortedBy { it.faceIndex }.map { it.toFace() }
                    }.orEmpty(),
                    artist = rs.getString("artist"),
                    priceUsd = rs.getBigDecimal("price_usd"),
                    priceBrl = rs.getBigDecimal("price_brl"),
                    inPortuguese = rs.getBoolean("in_portuguese"),
                    representative = rs.getString("id") == representativeId,
                )
            },
            oracleId,
        )

    /** How many paper printings the card has, and the set name of [representativeId] (null when it is not one of them). */
    fun summary(oracleId: String, representativeId: String): Summary =
        jdbc.queryForObject(
            """
            SELECT count(*) AS printings, max(set_name) FILTER (WHERE id = ?) AS set_name
            FROM card_printings WHERE oracle_id = ?
            """.trimIndent(),
            { rs, _ -> Summary(rs.getInt("printings"), rs.getString("set_name")) },
            representativeId, oracleId,
        )!!

    data class Summary(val printings: Int, val representativeSetName: String?)

    /** A face as the sync stores it in card_printings.faces (`PrintingRecord.Face`). */
    private data class StoredFace(val faceIndex: Int, val imageUrl: String, val artist: String? = null) {
        fun toFace() = CardPrinting.Face(faceIndex, imageUrl, artist)
    }
}
