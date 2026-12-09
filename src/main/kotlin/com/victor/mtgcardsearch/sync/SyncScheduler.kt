package com.victor.mtgcardsearch.sync

import com.victor.mtgcardsearch.sync.service.ExchangeRateSyncService
import com.victor.mtgcardsearch.sync.service.MtgoDecklistSyncService
import com.victor.mtgcardsearch.sync.service.PrintingsSyncService
import com.victor.mtgcardsearch.sync.service.RulingsSyncService
import com.victor.mtgcardsearch.sync.service.ScryfallSyncService
import com.victor.mtgcardsearch.sync.service.TopDeckSyncService
import com.victor.mtgcardsearch.sync.service.TranslationSyncService
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.scheduling.TaskScheduler
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.Instant

/**
 * Triggers the sync: daily on `sync.cron`, and once at startup when `sync.run-on-startup=true`. Each run
 * syncs the catalog, then the rulings and the printings (each only when its bulk file changed), then the
 * Portuguese translations — which only download when they are older than `translation-sync.max-age`, so
 * most runs skip them after one query — then the dollar rate, and last the tournament decks: the Magic Online and then TopDeck.gg.
 */
@Component
class SyncScheduler(
    private val syncService: ScryfallSyncService,
    private val rulingsSyncService: RulingsSyncService,
    private val printingsSyncService: PrintingsSyncService,
    private val translationSyncService: TranslationSyncService,
    private val exchangeRateSyncService: ExchangeRateSyncService,
    private val decklistSyncService: MtgoDecklistSyncService,
    private val topDeckSyncService: TopDeckSyncService,
    private val taskScheduler: TaskScheduler,
    @Value("\${sync.run-on-startup:false}") private val runOnStartup: Boolean,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(cron = "\${sync.cron}")
    fun scheduledSync() = runSafely()

    /**
     * First load of an empty database (arquitetura §7). Runs off the startup thread, so the app is up
     * (and passes health checks) while the sync downloads. A no-op if the bulk file has not changed.
     */
    @EventListener(ApplicationReadyEvent::class)
    fun syncOnStartup() {
        if (runOnStartup) taskScheduler.schedule(::runSafely, Instant.now())
    }

    private fun runSafely() {
        // Each already logs and records its failures in sync_runs; keep the scheduler alive for tomorrow's run.
        // A failed catalog sync still lets the rulings, printings and translations run: they attach to the catalog already in the database
        try {
            syncService.sync()
        } catch (e: Exception) {
            log.debug("Sync failed", e)
        }
        try {
            rulingsSyncService.sync()
        } catch (e: Exception) {
            log.debug("Rulings sync failed", e)
        }
        try {
            printingsSyncService.sync()
        } catch (e: Exception) {
            log.debug("Printings sync failed", e)
        }
        try {
            translationSyncService.sync()
        } catch (e: Exception) {
            log.debug("Translation sync failed", e)
        }
        try {
            exchangeRateSyncService.sync()
        } catch (e: Exception) {
            log.debug("Exchange rate sync failed", e)
        }
        try {
            decklistSyncService.sync()
        } catch (e: Exception) {
            log.debug("MTGO decklist sync failed", e)
        }
        try {
            topDeckSyncService.sync()
        } catch (e: Exception) {
            log.debug("TopDeck.gg decklist sync failed", e)
        }
    }
}
