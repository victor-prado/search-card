package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.ScryfallClient
import com.victor.mtgcardsearch.sync.client.ScryfallRuling
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.json.JsonMapper
import java.io.InputStream
import java.time.Duration
import java.time.Instant

/**
 * The Wizards rulings of each card (proposal 007, arquitetura §4.5.3): streams Scryfall's Rulings bulk file
 * (~5 MB gzipped), keeps the Wizards ones of catalog cards and replaces card_rulings with them.
 *
 * Skips when the bulk file has not changed since the last successful sync, like the catalog. The download runs
 * outside the transaction, like the translations, and a failure never touches the catalog.
 */
@Service
class RulingsSyncService(
    private val client: ScryfallClient,
    private val writer: RulingsWriter,
    private val runs: SyncRunRepository,
    private val transactions: TransactionTemplate,
    private val jsonMapper: JsonMapper,
    private val properties: RulingsSyncProperties,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** @param force sync even if the bulk file has not changed since the last successful sync. */
    fun sync(force: Boolean = false): RulingsSyncResult {
        if (!properties.enabled) return RulingsSyncResult.Disabled
        val startedAt = Instant.now()
        val entry = client.getBulkDataEntry(ScryfallClient.RULINGS)
        if (!force && runs.lastSuccessfulSourceUpdatedAt(SyncRunRepository.RULINGS)?.let { !entry.updatedAt.isAfter(it) } == true) {
            log.info("Rulings unchanged since {}; skipping sync", entry.updatedAt)
            return RulingsSyncResult.Unchanged
        }
        val catalog = writer.catalogOracleIds()
        if (catalog.isEmpty()) return RulingsSyncResult.EmptyCatalog

        log.info("Syncing rulings updated at {}", entry.updatedAt)
        try {
            val (rulings, read) = client.downloadBulkFile(entry.downloadUri) { input -> pickRulings(input, catalog) }
            val cards = rulings.distinctBy { it.oracleId }.size
            val result = transactions.execute {
                if (!writer.tryLock()) return@execute RulingsSyncResult.AlreadyRunning
                writer.replace(rulings)
                runs.record(startedAt, "SUCCESS", entry.updatedAt, cards, read - rulings.size, kind = SyncRunRepository.RULINGS)
                RulingsSyncResult.Completed(cards, rulings.size, read, Duration.between(startedAt, Instant.now()))
            }
            log.info("Rulings sync finished: {}", result)
            return result
        } catch (e: Exception) {
            log.error("Rulings sync failed", e)
            runs.record(startedAt, "FAILED", entry.updatedAt, error = e.toString().take(MAX_ERROR_LENGTH), kind = SyncRunRepository.RULINGS)
            throw e
        }
    }

    /**
     * The Wizards rulings of the cards in [catalog], each numbered in the order the file lists it for its card,
     * and how many rulings were read. The Scryfall ones are left out (proposal 007).
     */
    private fun pickRulings(input: InputStream, catalog: Set<String>): Pair<List<RulingRecord>, Int> {
        val positions = HashMap<String, Int>()
        val rulings = ArrayList<RulingRecord>()
        var read = 0
        jsonMapper.readerFor(ScryfallRuling::class.java).readValues<ScryfallRuling>(input).use { lines ->
            lines.forEach { ruling ->
                read++
                if (ruling.source != WIZARDS || ruling.oracleId !in catalog || ruling.comment.isBlank()) return@forEach
                val position = positions.merge(ruling.oracleId, 0) { last, _ -> last + 1 }!!
                rulings += RulingRecord(ruling.oracleId, position, ruling.publishedAt, ruling.comment.trim())
            }
        }
        return rulings to read
    }

    private companion object {
        const val WIZARDS = "wotc"
        const val MAX_ERROR_LENGTH = 2_000
    }
}

sealed interface RulingsSyncResult {
    /** `rulings-sync.enabled=false`. */
    data object Disabled : RulingsSyncResult

    /** The bulk file has not changed since the last successful sync. */
    data object Unchanged : RulingsSyncResult

    /** No catalog yet: rulings attach to catalog cards, so the catalog sync has to run first. */
    data object EmptyCatalog : RulingsSyncResult

    /** Another rulings sync holds the lock. */
    data object AlreadyRunning : RulingsSyncResult

    data class Completed(
        /** Cards with at least one ruling. */
        val cards: Int,
        /** Wizards rulings kept. */
        val rulings: Int,
        /** Rulings read (also the Scryfall ones and those of cards outside the catalog). */
        val read: Int,
        val duration: Duration,
    ) : RulingsSyncResult
}
