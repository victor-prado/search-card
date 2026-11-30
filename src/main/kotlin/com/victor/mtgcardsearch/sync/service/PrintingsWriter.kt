package com.victor.mtgcardsearch.sync.service

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import tools.jackson.databind.json.JsonMapper
import java.sql.Date

/** Reads and writes for [PrintingsSyncService], in plain JDBC batches like [RulingsWriter]. */
@Repository
class PrintingsWriter(private val jdbc: JdbcTemplate, private val jsonMapper: JsonMapper) {

    /** The oracle_id of every catalog card: printings are only kept for these. */
    fun catalogOracleIds(): Set<String> {
        val ids = HashSet<String>()
        jdbc.query("SELECT oracle_id FROM cached_cards") { rs -> ids += rs.getString(1) }
        return ids
    }

    /** Deletes every printing, before [insert] writes the new ones. Must run inside a transaction. */
    fun deleteAll() {
        jdbc.update("DELETE FROM card_printings")
    }

    fun insert(printings: List<PrintingRecord>) {
        jdbc.batchUpdate(INSERT, printings, printings.size) { ps, p ->
            var i = 0
            ps.setString(++i, p.id)
            ps.setString(++i, p.oracleId)
            ps.setString(++i, p.setCode)
            ps.setString(++i, p.setName)
            ps.setString(++i, p.collectorNumber)
            ps.setString(++i, p.lang)
            ps.setDate(++i, Date.valueOf(p.releasedAt))
            ps.setString(++i, p.rarity)
            ps.setString(++i, p.imageUrl)
            ps.setString(++i, p.faces.takeIf { it.isNotEmpty() }?.let(jsonMapper::writeValueAsString))
            ps.setString(++i, p.artist)
            ps.setBigDecimal(++i, p.priceUsd)
        }
    }

    /** Transaction-scoped lock so two printings syncs never write at once; its own lock, like the rulings. */
    fun tryLock(): Boolean =
        jdbc.queryForObject("SELECT pg_try_advisory_xact_lock(hashtext('mtg-card-search:printings'))", Boolean::class.java) == true

    private companion object {
        const val INSERT = """
            INSERT INTO card_printings (id, oracle_id, set_code, set_name, collector_number, lang, released_at, rarity,
                                        image_url, faces, artist, price_usd)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?, ?)
        """
    }
}
