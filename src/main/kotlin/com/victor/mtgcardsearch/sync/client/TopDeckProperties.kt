package com.victor.mtgcardsearch.sync.client

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/** `topdeck-decklists.*` in application.properties: the cEDH tournament decks of TopDeck.gg (proposta 017). */
@ConfigurationProperties("topdeck-decklists")
data class TopDeckProperties(
    val enabled: Boolean = true,
    val baseUrl: String = "https://topdeck.gg/api",
    /**
     * The key of the author's TopDeck.gg account, sent as is in the Authorization header. Blank turns the sync off.
     * Never in the repository: a secret on Render; in a cloud dev session the network proxy injects the real one, so
     * any placeholder will do.
     */
    val apiKey: String = "",
    val userAgent: String,
    /** A search answers in a few seconds; a week of EDH is about 15 MB. */
    val timeout: Duration = Duration.ofSeconds(120),
    /** The format, exactly as TopDeck.gg writes it: `EDH` is competitive Commander (the casual one is `Casual EDH`). */
    val format: String = "EDH",
    /** Only events with at least this many players (proposta 017, "Decisões"). */
    val minPlayers: Int = 16,
    /** The search of completed events allows 5 requests a minute. */
    val requestDelay: Duration = Duration.ofSeconds(13),
    /** A search that fails is asked once more after this pause. */
    val retryDelay: Duration = Duration.ofSeconds(30),
    /** Each search covers this many days, so one response stays small (it is read one event at a time anyway). */
    val window: Duration = Duration.ofDays(2),
    /**
     * Each sync searches this many days back for events not stored yet: decklists only show once an event ends, and
     * some organizers end it days later. A run with no successful one in the period searches the whole period.
     */
    val lookBack: Duration = Duration.ofDays(7),
    /** Events older than this are deleted at the end of each sync: the card page shows the last 4 weeks. */
    val retention: Duration = Duration.ofDays(28),
)
