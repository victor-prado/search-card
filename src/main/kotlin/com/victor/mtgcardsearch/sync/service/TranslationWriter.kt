package com.victor.mtgcardsearch.sync.service

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import tools.jackson.databind.json.JsonMapper
import java.sql.Date
import java.sql.Types

/** Reads and writes for [TranslationSyncService], in plain JDBC batches like [CatalogWriter]. */
@Repository
class TranslationWriter(
    private val jdbc: JdbcTemplate,
    private val jsonMapper: JsonMapper,
) {
    /** English name of every catalog card, by oracle_id: translations are only kept for these. */
    fun catalogNames(): Map<String, String> {
        val names = HashMap<String, String>()
        jdbc.query("SELECT oracle_id, name FROM cached_cards") { rs -> names[rs.getString(1)] = rs.getString(2) }
        return names
    }

    /**
     * Replaces every [lang] translation with [translations], each with the [PrintingKey]s of its card's printings
     * in that language ([printings], by oracle_id). Must run inside a transaction.
     */
    fun replace(lang: String, translations: Collection<TranslationRecord>, printings: Map<String, Set<String>> = emptyMap()) {
        jdbc.update("DELETE FROM card_translations WHERE lang = ?", lang)
        translations.chunked(BATCH_SIZE).forEach { batch ->
            jdbc.batchUpdate(INSERT, batch, batch.size) { ps, t ->
                var i = 0
                ps.setString(++i, t.oracleId)
                ps.setString(++i, t.lang)
                ps.setString(++i, t.printedName)
                ps.setString(++i, t.printedTypeLine)
                ps.setString(++i, t.printedText)
                ps.setString(++i, t.faces.takeIf { it.isNotEmpty() }?.let(jsonMapper::writeValueAsString))
                ps.setString(++i, t.imageUrl)
                ps.setString(++i, t.artist)
                ps.setString(++i, t.setCode)
                ps.setObject(++i, t.releasedAt?.let(Date::valueOf), Types.DATE)
                ps.setArray(++i, ps.connection.createArrayOf("text", printings[t.oracleId].orEmpty().sorted().toTypedArray()))
            }
        }
    }

    /**
     * Transaction-scoped lock so two translation syncs never write at once. Not the catalog's lock: the
     * catalog sync holds that one for its whole transaction, and translations don't conflict with it.
     */
    fun tryLock(): Boolean =
        jdbc.queryForObject("SELECT pg_try_advisory_xact_lock(hashtext('mtg-card-search:translations'))", Boolean::class.java) == true

    private companion object {
        const val BATCH_SIZE = 1_000

        val INSERT = """
            INSERT INTO card_translations (oracle_id, lang, printed_name, printed_type_line, printed_text, faces,
                image_url, artist, set_code, released_at, printings)
            VALUES (?, ?, ?, ?, ?, CAST(? AS jsonb), ?, ?, ?, ?, ?)
        """.trimIndent()
    }
}
