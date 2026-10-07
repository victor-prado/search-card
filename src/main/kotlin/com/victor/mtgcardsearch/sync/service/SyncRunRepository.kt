package com.victor.mtgcardsearch.sync.service

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

/** The sync_runs log: one row per sync that ran (skipped syncs are not recorded). */
@Repository
class SyncRunRepository(private val jdbc: JdbcTemplate) {

    /** Bulk updated_at of the newest successful sync, or null if the catalog was never synced. */
    fun lastSuccessfulSourceUpdatedAt(): OffsetDateTime? =
        jdbc.queryForObject(
            "SELECT max(source_updated_at) FROM sync_runs WHERE status = 'SUCCESS'",
            Timestamp::class.java,
        )?.toInstant()?.atOffset(ZoneOffset.UTC)

    fun record(
        startedAt: Instant,
        status: String,
        sourceUpdatedAt: OffsetDateTime?,
        cardsUpserted: Int? = null,
        cardsSkipped: Int? = null,
        error: String? = null,
    ) {
        jdbc.update(
            """
            INSERT INTO sync_runs (started_at, finished_at, status, source_updated_at, cards_upserted, cards_skipped, error)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            Timestamp.from(startedAt),
            Timestamp.from(Instant.now()),
            status,
            sourceUpdatedAt?.let { Timestamp.from(it.toInstant()) },
            cardsUpserted,
            cardsSkipped,
            error,
        )
    }
}
