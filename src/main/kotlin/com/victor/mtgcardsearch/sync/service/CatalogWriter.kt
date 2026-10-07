package com.victor.mtgcardsearch.sync.service

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import tools.jackson.databind.json.JsonMapper
import java.sql.Date
import java.sql.Timestamp
import java.sql.Types
import java.time.LocalDate
import java.time.OffsetDateTime

/**
 * Bulk writes of the sync job, in plain JDBC batches — JPA's saveAll would issue one SELECT per card.
 * Must run inside the sync transaction.
 */
@Repository
class CatalogWriter(
    private val jdbc: JdbcTemplate,
    private val namedJdbc: NamedParameterJdbcTemplate,
    private val jsonMapper: JsonMapper,
) {
    /**
     * Inserts or updates [cards] by oracle_id and replaces their faces. When Scryfall picks a new
     * representative printing, the row's id changes and ON UPDATE CASCADE carries it to faces and price history.
     */
    fun upsert(cards: List<CardRecord>, sourceUpdatedAt: OffsetDateTime) {
        if (cards.isEmpty()) return
        val updatedAt = Timestamp.from(sourceUpdatedAt.toInstant())

        jdbc.batchUpdate(UPSERT_CARD, cards, cards.size) { ps, card ->
            ps.setString(1, card.id)
            ps.setString(2, card.oracleId)
            ps.setString(3, card.name)
            ps.setString(4, card.layout)
            ps.setString(5, card.manaCost)
            ps.setBigDecimal(6, card.cmc)
            ps.setString(7, card.typeLine)
            ps.setString(8, card.oracleText)
            ps.setString(9, card.colors?.let(jsonMapper::writeValueAsString))
            ps.setString(10, jsonMapper.writeValueAsString(card.colorIdentity))
            ps.setString(11, card.rarity)
            ps.setString(12, card.setCode)
            ps.setObject(13, card.releasedAt?.let(Date::valueOf), Types.DATE)
            ps.setString(14, card.imageUrl)
            ps.setString(15, card.artist)
            ps.setBigDecimal(16, card.priceUsd)
            ps.setString(17, jsonMapper.writeValueAsString(card.legalities))
            ps.setTimestamp(18, updatedAt)
        }

        // Faces: replace instead of diffing (arquitetura §4.5)
        namedJdbc.update("DELETE FROM card_faces WHERE card_id IN (:ids)", mapOf("ids" to cards.map { it.id }))
        val faces = cards.flatMap { card -> card.faces.map { card.id to it } }
        if (faces.isNotEmpty()) {
            jdbc.batchUpdate(INSERT_FACE, faces, faces.size) { ps, (cardId, face) ->
                ps.setString(1, cardId)
                ps.setInt(2, face.faceIndex)
                ps.setString(3, face.name)
                ps.setString(4, face.manaCost)
                ps.setString(5, face.typeLine)
                ps.setString(6, face.oracleText)
                ps.setString(7, face.imageUrl)
            }
        }
    }

    /** Records today's price of every card that has one. Idempotent: re-running the same day overwrites. */
    fun snapshotPrices(capturedAt: LocalDate): Int =
        jdbc.update(SNAPSHOT_PRICES, Date.valueOf(capturedAt))

    /** Transaction-scoped lock so two syncs (cron + startup, two instances…) never run at once. */
    fun tryLock(): Boolean =
        jdbc.queryForObject("SELECT pg_try_advisory_xact_lock(hashtext('mtg-card-search:sync'))", Boolean::class.java) == true

    private companion object {
        val UPSERT_CARD = """
            INSERT INTO cached_cards (id, oracle_id, name, layout, mana_cost, cmc, type_line, oracle_text, colors,
                color_identity, rarity, set_code, released_at, image_url, artist, price_usd, legalities, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), CAST(? AS jsonb), ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?)
            ON CONFLICT (oracle_id) DO UPDATE SET
                id = EXCLUDED.id, name = EXCLUDED.name, layout = EXCLUDED.layout, mana_cost = EXCLUDED.mana_cost,
                cmc = EXCLUDED.cmc, type_line = EXCLUDED.type_line, oracle_text = EXCLUDED.oracle_text,
                colors = EXCLUDED.colors, color_identity = EXCLUDED.color_identity, rarity = EXCLUDED.rarity,
                set_code = EXCLUDED.set_code, released_at = EXCLUDED.released_at, image_url = EXCLUDED.image_url,
                artist = EXCLUDED.artist, price_usd = EXCLUDED.price_usd, legalities = EXCLUDED.legalities,
                updated_at = EXCLUDED.updated_at
        """.trimIndent()

        val INSERT_FACE = """
            INSERT INTO card_faces (card_id, face_index, name, mana_cost, type_line, oracle_text, image_url)
            VALUES (?, ?, ?, ?, ?, ?, ?)
        """.trimIndent()

        val SNAPSHOT_PRICES = """
            INSERT INTO price_history (card_id, price_usd, captured_at)
            SELECT id, price_usd, ? FROM cached_cards WHERE price_usd IS NOT NULL
            ON CONFLICT (card_id, captured_at) DO UPDATE SET price_usd = EXCLUDED.price_usd
        """.trimIndent()
    }
}
