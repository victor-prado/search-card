package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.TopDeckClient
import com.victor.mtgcardsearch.sync.client.TopDeckProperties
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The cEDH tournament decks of TopDeck.gg (proposta 017): searches its API for the completed `EDH` events with 16 or
 * more players of the last days, a couple of days per request with a pause between them (5 searches a minute), and
 * stores those not stored yet, each in its own short transaction, with the cards the catalog has (the lists carry
 * the oracle_id). Like the MTGO, nothing is replaced: each run adds the new events and deletes those older than the
 * retention, 4 weeks here.
 *
 * Decklists only show once an event ends, so each run looks a week back; a run with no successful one in the
 * period (the first, or after an outage) looks at the whole period. A search that fails is asked once more after a
 * pause; failing again, the run is FAILED, keeping the events already stored.
 */
@Service
class TopDeckSyncService(
    private val client: TopDeckClient,
    private val writer: DecklistWriter,
    private val runs: SyncRunRepository,
    private val transactions: TransactionTemplate,
    private val properties: TopDeckProperties,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val running = AtomicBoolean(false)

    fun sync(): TopDeckSyncResult {
        if (!properties.enabled || properties.apiKey.isBlank()) return TopDeckSyncResult.Disabled
        if (!running.compareAndSet(false, true)) return TopDeckSyncResult.Running
        try {
            return run()
        } finally {
            running.set(false)
        }
    }

    private fun run(): TopDeckSyncResult {
        val catalog = writer.catalogOracleIds()
        // The decks attach to the catalog cards: wait for the catalog sync
        if (catalog.isEmpty()) return TopDeckSyncResult.EmptyCatalog

        val startedAt = Instant.now(clock)
        val today = LocalDate.now(clock.withZone(ZoneOffset.UTC))
        val oldestKept = today.minusDays(properties.retention.toDays() - 1)
        val lastSuccess = runs.lastSuccessfulFinishedAt(SyncRunRepository.TOPDECK_DECKLISTS)
        val since = if (lastSuccess != null && LocalDate.ofInstant(lastSuccess, ZoneOffset.UTC) >= oldestKept) {
            today.minusDays(properties.lookBack.toDays() - 1).coerceAtLeast(oldestKept)
        } else {
            oldestKept
        }
        var events = 0
        var decks = 0
        var skippedCards = 0
        var requests = 0

        try {
            val stored = writer.storedSourceIds(SOURCE, since).toHashSet()
            val windowDays = properties.window.toDays().coerceAtLeast(1)
            var from = since
            while (from <= today) {
                val to = minOf(from.plusDays(windowDays - 1), today)
                val found = search(from, to, first = requests++ == 0)
                for (event in found) {
                    // Test events dated in the future, or an event the previous window already brought
                    if (event.playedOn !in since..today || event.tid in stored) continue
                    val inserted = transactions.execute { writer.insert(SOURCE, event.toDeckEvent(catalog)) }!!
                    stored += event.tid
                    if (inserted.decks > 0) events++
                    decks += inserted.decks
                    skippedCards += inserted.skippedCards
                }
                from = to.plusDays(1)
            }

            val deleted = transactions.execute {
                writer.deleteBefore(SOURCE, oldestKept).also {
                    runs.record(startedAt, "SUCCESS", null, decks, skippedCards, kind = SyncRunRepository.TOPDECK_DECKLISTS)
                }
            }!!
            log.info(
                "TopDeck.gg decklists synced from {}: {} events, {} decks, {} card lines not in the catalog, {} old events deleted",
                since, events, decks, skippedCards, deleted,
            )
            return TopDeckSyncResult.Completed(events, decks, skippedCards, deleted)
        } catch (e: Exception) {
            log.error("TopDeck.gg decklist sync failed (from {}) after storing {} events", since, events, e)
            runs.record(
                startedAt, "FAILED", null, decks, skippedCards,
                error = e.toString().take(MAX_ERROR_LENGTH), kind = SyncRunRepository.TOPDECK_DECKLISTS,
            )
            throw e
        }
    }

    /** The events that started from [from] to [to] (whole UTC days), asked once more after a pause when it fails. */
    private fun search(from: LocalDate, to: LocalDate, first: Boolean): List<TopDeckEventRecord> {
        val start = from.atStartOfDay(ZoneOffset.UTC).toInstant()
        val end = to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().minusSeconds(1)
        if (!first) pause(properties.requestDelay.toMillis())
        return try {
            client.events(start, end)
        } catch (e: Exception) {
            log.debug("TopDeck.gg search {}..{} failed once, retrying: {}", from, to, e.toString())
            pause(properties.retryDelay.toMillis())
            client.events(start, end)
        }
    }

    private fun pause(millis: Long) {
        if (millis > 0) Thread.sleep(millis)
    }

    companion object {
        const val SOURCE = "topdeck"
        private const val MAX_ERROR_LENGTH = 2_000
    }
}

sealed interface TopDeckSyncResult {
    /** `topdeck-decklists.enabled=false`, or no API key. */
    data object Disabled : TopDeckSyncResult

    /** No catalog yet: the decks attach to its cards. */
    data object EmptyCatalog : TopDeckSyncResult

    /** Another TopDeck.gg sync is running in this process. */
    data object Running : TopDeckSyncResult

    data class Completed(
        /** New events stored. */
        val events: Int,
        val decks: Int,
        /** Card lines left out of their decks because the catalog does not have the card. */
        val skippedCards: Int,
        /** Events older than the retention, deleted. */
        val deletedEvents: Int,
    ) : TopDeckSyncResult
}
