package com.victor.mtgcardsearch.sync.service

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * The sync_runs log: one row per sync that ran (skipped syncs are not recorded), for each [kind] of sync:
 * [CATALOG] (Oracle Cards), [RULINGS] (the Wizards rulings), [PRINTINGS] (every printing, from Default
 * Cards), [TRANSLATIONS] (the Portuguese text from All Cards), [EXCHANGE_RATES] (the Banco Central's
 * dollar rate), [MTGO_DECKLISTS] (the Magic Online tournament decks) or [TOPDECK_DECKLISTS] (the cEDH decks of TopDeck.gg).
 */
@Repository
class SyncRunRepository(private val jdbc: JdbcTemplate) {

    /** Bulk updated_at of the newest successful sync of [kind], or null if it never succeeded. */
    fun lastSuccessfulSourceUpdatedAt(kind: String = CATALOG): OffsetDateTime? =
        jdbc.queryForObject(
            "SELECT max(source_updated_at) FROM sync_runs WHERE status = 'SUCCESS' AND kind = ?",
            Timestamp::class.java,
            kind,
        )?.toInstant()?.atOffset(ZoneOffset.UTC)

    /** When the newest successful sync of [kind] finished, or null if it never succeeded. */
    fun lastSuccessfulFinishedAt(kind: String): Instant? =
        jdbc.queryForObject(
            "SELECT max(finished_at) FROM sync_runs WHERE status = 'SUCCESS' AND kind = ?",
            Timestamp::class.java,
            kind,
        )?.toInstant()

    fun record(
        startedAt: Instant,
        status: String,
        sourceUpdatedAt: OffsetDateTime?,
        cardsUpserted: Int? = null,
        cardsSkipped: Int? = null,
        error: String? = null,
        kind: String = CATALOG,
    ) {
        jdbc.update(
            """
            INSERT INTO sync_runs (kind, started_at, finished_at, status, source_updated_at, cards_upserted, cards_skipped, error)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            kind,
            Timestamp.from(startedAt),
            Timestamp.from(Instant.now()),
            status,
            sourceUpdatedAt?.let { Timestamp.from(it.toInstant()) },
            cardsUpserted,
            cardsSkipped,
            error,
        )
    }

    companion object {
        const val CATALOG = "oracle_cards"
        const val RULINGS = "rulings"
        const val PRINTINGS = "printings"
        const val TRANSLATIONS = "translations_pt"
        const val EXCHANGE_RATES = "exchange_rates"
        const val MTGO_DECKLISTS = "mtgo_decklists"
        const val TOPDECK_DECKLISTS = "topdeck_decklists"
    }
}
