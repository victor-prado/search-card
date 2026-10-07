package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.ScryfallCard
import com.victor.mtgcardsearch.sync.client.ScryfallClient
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.json.JsonMapper
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

/**
 * Daily ingestion of Scryfall's Oracle Cards bulk file (arquitetura §4.5): manifest → skip if unchanged →
 * stream the gzipped JSON Lines → batch upserts → price snapshot. All in one transaction, so a failed
 * sync leaves the previous catalog untouched and searches never see a half-written one.
 */
@Service
class ScryfallSyncService(
    private val client: ScryfallClient,
    private val writer: CatalogWriter,
    private val runs: SyncRunRepository,
    private val transactions: TransactionTemplate,
    private val jsonMapper: JsonMapper,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** @param force sync even if the bulk file has not changed since the last successful sync. */
    fun sync(force: Boolean = false): SyncResult {
        val startedAt = Instant.now()
        val entry = client.getBulkDataEntry(ScryfallClient.ORACLE_CARDS)

        if (!force && runs.lastSuccessfulSourceUpdatedAt()?.let { !entry.updatedAt.isAfter(it) } == true) {
            log.info("Oracle Cards unchanged since {}; skipping sync", entry.updatedAt)
            return SyncResult.Unchanged
        }

        log.info("Syncing Oracle Cards updated at {} from {}", entry.updatedAt, entry.downloadUri)
        try {
            val result = transactions.execute {
                if (!writer.tryLock()) return@execute SyncResult.AlreadyRunning

                val counts = client.downloadBulkFile(entry.downloadUri) { input ->
                    var upserted = 0
                    var skipped = 0
                    jsonMapper.readerFor(ScryfallCard::class.java).readValues<ScryfallCard>(input).use { cards ->
                        cards.asSequence()
                            .mapNotNull { card -> CardRecord.from(card).also { if (it == null) skipped++ } }
                            .chunked(BATCH_SIZE)
                            .forEach { batch ->
                                writer.upsert(batch, entry.updatedAt)
                                upserted += batch.size
                                log.debug("Upserted {} cards", upserted)
                            }
                    }
                    upserted to skipped
                }
                val prices = writer.snapshotPrices(entry.updatedAt.withOffsetSameInstant(ZoneOffset.UTC).toLocalDate())
                runs.record(startedAt, "SUCCESS", entry.updatedAt, counts.first, counts.second)

                SyncResult.Completed(counts.first, counts.second, prices, Duration.between(startedAt, Instant.now()))
            }
            log.info("Oracle Cards sync finished: {}", result)
            return result
        } catch (e: Exception) {
            log.error("Oracle Cards sync failed", e)
            runs.record(startedAt, "FAILED", entry.updatedAt, error = e.toString().take(MAX_ERROR_LENGTH))
            throw e
        }
    }

    private companion object {
        const val BATCH_SIZE = 1_000
        const val MAX_ERROR_LENGTH = 2_000
    }
}

sealed interface SyncResult {
    /** The bulk file has not changed since the last successful sync. */
    data object Unchanged : SyncResult

    /** Another sync holds the lock. */
    data object AlreadyRunning : SyncResult

    data class Completed(
        val cardsUpserted: Int,
        /** Extras (tokens, art series…) and objects without oracle_id. */
        val cardsSkipped: Int,
        val pricesCaptured: Int,
        val duration: Duration,
    ) : SyncResult
}
