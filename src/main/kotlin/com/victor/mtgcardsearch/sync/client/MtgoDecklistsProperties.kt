package com.victor.mtgcardsearch.sync.client

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/** `mtgo-decklists.*` in application.properties: the tournament decks of the Magic Online (proposta 016). */
@ConfigurationProperties("mtgo-decklists")
data class MtgoDecklistsProperties(
    val enabled: Boolean = true,
    val baseUrl: String = "https://www.mtgo.com",
    val userAgent: String,
    /** The site takes from half a second to more than half a minute to answer a page. */
    val timeout: Duration = Duration.ofSeconds(60),
    /** The formats followed, as Scryfall names them in the legalities: an event is kept when its page name starts with one. */
    val formats: List<String> = listOf("pauper", "modern"),
    /** A pause between two pages, so the job weighs little on the site (proposta 016, "Decisões"). */
    val requestDelay: Duration = Duration.ofSeconds(1),
    /** A page that fails (the index or an event) is asked once more after this pause. */
    val retryDelay: Duration = Duration.ofSeconds(10),
    /**
     * Each sync looks at the events of this many days back and reads those not stored yet: the card page shows the
     * last 4 weeks, and a page that failed is tried again on the next runs, while in the period.
     */
    val lookBack: Duration = Duration.ofDays(28),
    /** Events older than this are deleted at the end of each sync. */
    val retention: Duration = Duration.ofDays(180),
)
