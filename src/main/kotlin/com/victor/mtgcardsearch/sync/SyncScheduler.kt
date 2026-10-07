package com.victor.mtgcardsearch.sync

import com.victor.mtgcardsearch.sync.service.ScryfallSyncService
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.scheduling.TaskScheduler
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.Instant

/** Triggers the sync: daily on `sync.cron`, and once at startup when `sync.run-on-startup=true`. */
@Component
class SyncScheduler(
    private val syncService: ScryfallSyncService,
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
        try {
            syncService.sync()
        } catch (e: Exception) {
            // Already logged and recorded in sync_runs; keep the scheduler alive for tomorrow's run
            log.debug("Sync failed", e)
        }
    }
}
