package com.victor.mtgcardsearch.sync.client

import org.springframework.boot.context.properties.ConfigurationProperties

/** `scryfall.*` in application.properties. */
@ConfigurationProperties("scryfall")
data class ScryfallProperties(
    val baseUrl: String,
    /** Scryfall requires a descriptive User-Agent on every request. */
    val userAgent: String,
    /** Scryfall requires an Accept header on every request. */
    val accept: String,
)
