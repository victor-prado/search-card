package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.ScryfallCard
import com.victor.mtgcardsearch.sync.client.ScryfallClient
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.json.JsonMapper
import java.time.Duration
import java.time.Instant

/**
 * Every printing of each catalog card (proposal 015, arquitetura §4.5.4): streams Scryfall's Default Cards bulk
 * file (~80 MB gzipped, ~120 thousand lines) and replaces card_printings with the printings of catalog cards.
 *
 * Skips when the bulk file has not changed since the last successful sync, like the catalog and the rulings.
 * Unlike those, the rows are not held in memory: ~100 thousand printings would cost tens of MB of heap on a
 * 512 MB instance, so the table is emptied and refilled in batches while the file streams, in one transaction
 * (like the catalog). Readers keep seeing the previous printings until it commits, and a failure keeps them.
 */
@Service
class PrintingsSyncService(
    private val client: ScryfallClient,
    private val writer: PrintingsWriter,
    private val runs: SyncRunRepository,
    private val transactions: TransactionTemplate,
    private val jsonMapper: JsonMapper,
    private val properties: PrintingsSyncProperties,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** @param force sync even if the bulk file has not changed since the last successful sync. */
    fun sync(force: Boolean = false): PrintingsSyncResult {
        if (!properties.enabled) return PrintingsSyncResult.Disabled
        val startedAt = Instant.now()
        val entry = client.getBulkDataEntry(ScryfallClient.DEFAULT_CARDS)
        if (!force && runs.lastSuccessfulSourceUpdatedAt(SyncRunRepository.PRINTINGS)?.let { !entry.updatedAt.isAfter(it) } == true) {
            log.info("Default Cards unchanged since {}; skipping printings sync", entry.updatedAt)
            return PrintingsSyncResult.Unchanged
        }
        val catalog = writer.catalogOracleIds()
        if (catalog.isEmpty()) return PrintingsSyncResult.EmptyCatalog

        log.info("Syncing printings from Default Cards updated at {}", entry.updatedAt)
        try {
            val result = transactions.execute {
                if (!writer.tryLock()) return@execute PrintingsSyncResult.AlreadyRunning
                writer.deleteAll()
                var kept = 0
                var read = 0
                val cards = HashSet<String>()
                client.downloadBulkFile(entry.downloadUri) { input ->
                    jsonMapper.readerFor(ScryfallCard::class.java).readValues<ScryfallCard>(input).use { lines ->
                        lines.asSequence()
                            .onEach { read++ }
                            .mapNotNull { PrintingRecord.from(it, catalog) }
                            .chunked(BATCH_SIZE)
                            .forEach { batch ->
                                writer.insert(batch)
                                kept += batch.size
                                batch.mapTo(cards) { it.oracleId }
                            }
                    }
                }
                runs.record(startedAt, "SUCCESS", entry.updatedAt, kept, read - kept, kind = SyncRunRepository.PRINTINGS)
                PrintingsSyncResult.Completed(kept, cards.size, read, Duration.between(startedAt, Instant.now()))
            }
            log.info("Printings sync finished: {}", result)
            return result
        } catch (e: Exception) {
            log.error("Printings sync failed", e)
            runs.record(startedAt, "FAILED", entry.updatedAt, error = e.toString().take(MAX_ERROR_LENGTH), kind = SyncRunRepository.PRINTINGS)
            throw e
        }
    }

    private companion object {
        const val BATCH_SIZE = 1_000
        const val MAX_ERROR_LENGTH = 2_000
    }
}

sealed interface PrintingsSyncResult {
    /** `printings-sync.enabled=false`. */
    data object Disabled : PrintingsSyncResult

    /** The bulk file has not changed since the last successful sync. */
    data object Unchanged : PrintingsSyncResult

    /** No catalog yet: printings attach to catalog cards, so the catalog sync has to run first. */
    data object EmptyCatalog : PrintingsSyncResult

    /** Another printings sync holds the lock. */
    data object AlreadyRunning : PrintingsSyncResult

    data class Completed(
        /** Printings written. */
        val printings: Int,
        /** Catalog cards with at least one printing. */
        val cards: Int,
        /** Lines read (also extras, online-only printings and cards outside the catalog). */
        val read: Int,
        val duration: Duration,
    ) : PrintingsSyncResult
}
