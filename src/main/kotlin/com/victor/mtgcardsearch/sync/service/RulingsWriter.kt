package com.victor.mtgcardsearch.sync.service

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Date

/** Reads and writes for [RulingsSyncService], in plain JDBC batches like [TranslationWriter]. */
@Repository
class RulingsWriter(private val jdbc: JdbcTemplate) {

    /** The oracle_id of every catalog card: rulings are only kept for these. */
    fun catalogOracleIds(): Set<String> {
        val ids = HashSet<String>()
        jdbc.query("SELECT oracle_id FROM cached_cards") { rs -> ids += rs.getString(1) }
        return ids
    }

    /** Replaces every ruling with [rulings]. Must run inside a transaction. */
    fun replace(rulings: Collection<RulingRecord>) {
        jdbc.update("DELETE FROM card_rulings")
        rulings.chunked(BATCH_SIZE).forEach { batch ->
            jdbc.batchUpdate(INSERT, batch, batch.size) { ps, r ->
                ps.setString(1, r.oracleId)
                ps.setInt(2, r.position)
                ps.setDate(3, Date.valueOf(r.publishedAt))
                ps.setString(4, r.comment)
            }
        }
    }

    /** Transaction-scoped lock so two rulings syncs never write at once; like the translations, its own lock. */
    fun tryLock(): Boolean =
        jdbc.queryForObject("SELECT pg_try_advisory_xact_lock(hashtext('mtg-card-search:rulings'))", Boolean::class.java) == true

    private companion object {
        const val BATCH_SIZE = 1_000
        const val INSERT = "INSERT INTO card_rulings (oracle_id, position, published_at, comment) VALUES (?, ?, ?, ?)"
    }
}
