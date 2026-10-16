package com.victor.mtgcardsearch.sync.service

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/** `translation-sync.*` in application.properties (arquitetura §4.5.1). */
@ConfigurationProperties("translation-sync")
data class TranslationSyncProperties(
    val enabled: Boolean = true,
    /**
     * Download All Cards (~400 MB) at most this often. The free backend wakes up (and syncs) many times a
     * day, and Scryfall has no Portuguese printing after June 2024, so the translations barely change.
     */
    val maxAge: Duration = Duration.ofDays(7),
)
