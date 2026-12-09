package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.MtgoApiException
import com.victor.mtgcardsearch.sync.client.MtgoClient
import com.victor.mtgcardsearch.sync.client.MtgoDecklistsProperties
import com.victor.mtgcardsearch.sync.client.MtgoEventMissingException
import com.victor.mtgcardsearch.sync.client.ScryfallClient
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The tournament decks of the Magic Online (proposta 016): reads the monthly index of www.mtgo.com, then the page
 * of each event of the last 4 weeks in the followed formats not stored yet, one page at a time with a pause between
 * them, and stores the decks with their cards matched to the catalog. Unlike the Scryfall syncs, nothing is replaced:
 * each run adds the new events and deletes those older than the retention.
 *
 * The site is slow at times (half a minute a page, from some networks), so a first load can take a long while: each
 * event is written in its own short transaction as soon as it is read, and a run stopped halfway (a deploy) keeps
 * what it stored; the next one reads only what is missing. An event page that fails is asked once more, then
 * skipped and tried again by the next runs while it is in the period. A failed index, every one of three or more
 * event pages failing, or a failed write record a FAILED run, keeping the events already stored. Two runs never
 * overlap in this process; the unique (source, source_id) keeps an event from being stored twice anyway.
 */
@Service
class MtgoDecklistSyncService(
    private val client: MtgoClient,
    private val scryfall: ScryfallClient,
    private val writer: DecklistWriter,
    private val runs: SyncRunRepository,
    private val transactions: TransactionTemplate,
    private val properties: MtgoDecklistsProperties,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val running = AtomicBoolean(false)
    private var firstRequest = true

    fun sync(): MtgoDecklistSyncResult {
        if (!properties.enabled) return MtgoDecklistSyncResult.Disabled
        if (!running.compareAndSet(false, true)) return MtgoDecklistSyncResult.Running
        try {
            return run()
        } finally {
            running.set(false)
        }
    }

    private fun run(): MtgoDecklistSyncResult {
        val catalog = writer.catalogNames()
        // The decks attach to the catalog cards: wait for the catalog sync
        if (catalog.isEmpty()) return MtgoDecklistSyncResult.EmptyCatalog

        val startedAt = Instant.now(clock)
        val today = LocalDate.now(clock.withZone(ZoneOffset.UTC))
        val oldestKept = today.minusDays(properties.retention.toDays())
        val since = today.minusDays(properties.lookBack.toDays()).coerceAtLeast(oldestKept)
        firstRequest = true
        // Scryfall is asked only for the names the catalog does not match, once per name per run
        val names = MtgoCardNames(catalog, ::askScryfall)
        val unknown = LinkedHashSet<String>()
        var events = 0
        var decks = 0
        var skippedCards = 0
        var failed = 0

        try {
            val stored = writer.storedUrls(SOURCE, since)
            val pages = generateSequence(YearMonth.from(since)) { it.plusMonths(1) }
                .takeWhile { it <= YearMonth.from(today) }
                .flatMap { month -> withRetry("index $month") { client.eventsOf(month) } }
                .mapNotNull { page ->
                    val format = MtgoEventRecord.formatOf(page, properties.formats) ?: return@mapNotNull null
                    val day = MtgoEventRecord.dateOf(page) ?: return@mapNotNull null
                    page.takeIf { day in since..today && url(page) !in stored }?.let { it to format }
                }
                .distinct()
                .toList()

            for ((page, format) in pages) {
                val event = try {
                    MtgoEventRecord.from(page, format, url(page), withRetry("event $page") { client.event(page) })
                } catch (e: Exception) {
                    failed++
                    log.warn("MTGO event {} skipped: {}", page, e.toString())
                    continue
                }
                val oracleIds = event.decks.flatMap { d -> d.cards.map { it.name } }.distinct().associateWith(names::oracleId)
                unknown += oracleIds.filterValues { it == null }.keys
                // Each event in its own short transaction: a long first load interrupted halfway keeps what it read
                val inserted = transactions.execute { writer.insert(SOURCE, event.matched(oracleIds::get)) }!!
                if (inserted.decks > 0) events++
                decks += inserted.decks
                skippedCards += inserted.skippedCards
            }
            // Several pages all failing is the site down; one or two broken pages are only skipped, or one bad page
            // left in the period would fail every daily run
            if (pages.size >= MIN_PAGES_FOR_OUTAGE && failed == pages.size) throw MtgoApiException("All ${pages.size} MTGO event pages failed")

            val deleted = transactions.execute {
                writer.deleteBefore(SOURCE, oldestKept).also {
                    runs.record(startedAt, "SUCCESS", null, decks, skippedCards, kind = SyncRunRepository.MTGO_DECKLISTS)
                }
            }!!
            val result = MtgoDecklistSyncResult.Completed(events, decks, skippedCards, failed, deleted)
            log.info(
                "MTGO decklists synced from {}: {} events, {} decks, {} card lines not in the catalog ({}), {} event pages failed, {} old events deleted",
                since, events, decks, skippedCards, unknown.take(MAX_LOGGED_NAMES), failed, deleted,
            )
            return result
        } catch (e: Exception) {
            log.error("MTGO decklist sync failed (from {}) after storing {} events", since, events, e)
            runs.record(startedAt, "FAILED", null, decks, skippedCards, error = e.toString().take(MAX_ERROR_LENGTH), kind = SyncRunRepository.MTGO_DECKLISTS)
            throw e
        }
    }

    private fun url(page: String) = "${properties.baseUrl.trimEnd('/')}/decklist/$page"

    /** A page of the site, asked a second time after a longer pause when the first try fails (not when the event is missing). */
    private fun <T> withRetry(what: String, request: () -> T): T = try {
        politely(request)
    } catch (e: MtgoEventMissingException) {
        throw e
    } catch (e: Exception) {
        log.debug("MTGO {} failed once, retrying: {}", what, e.toString())
        if (!properties.retryDelay.isZero) Thread.sleep(properties.retryDelay.toMillis())
        politely(request)
    }

    /** Runs [request] after the pause between two pages (none before the first). */
    private fun <T> politely(request: () -> T): T {
        if (!firstRequest && !properties.requestDelay.isZero) Thread.sleep(properties.requestDelay.toMillis())
        firstRequest = false
        return request()
    }

    private fun askScryfall(name: String) = try {
        scryfall.cardNamed(name)
    } catch (e: Exception) {
        log.warn("Scryfall lookup of MTGO name {} failed: {}", name, e.toString())
        null
    }

    companion object {
        const val SOURCE = "mtgo"
        private const val MAX_ERROR_LENGTH = 2_000
        private const val MAX_LOGGED_NAMES = 20
        private const val MIN_PAGES_FOR_OUTAGE = 3
    }
}

sealed interface MtgoDecklistSyncResult {
    /** `mtgo-decklists.enabled=false`. */
    data object Disabled : MtgoDecklistSyncResult

    /** No catalog yet: the decks attach to its cards. */
    data object EmptyCatalog : MtgoDecklistSyncResult

    /** Another decklist sync is running in this process. */
    data object Running : MtgoDecklistSyncResult

    data class Completed(
        /** New events stored. */
        val events: Int,
        val decks: Int,
        /** Card lines left out of their decks because no catalog card matched. */
        val skippedCards: Int,
        /** Event pages that could not be read (read again next run while in the overlap). */
        val failedEvents: Int,
        /** Events older than the retention, deleted. */
        val deletedEvents: Int,
    ) : MtgoDecklistSyncResult
}
