package com.victor.mtgcardsearch.sync.client

import tools.jackson.databind.PropertyNamingStrategies
import tools.jackson.databind.annotation.JsonNaming
import java.time.LocalDate

/** One line of the Rulings bulk file — a Scryfall ruling object. Only the fields the sync uses. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy::class)
data class ScryfallRuling(
    val oracleId: String,
    /** "wotc" (Wizards of the Coast) or "scryfall". */
    val source: String,
    val publishedAt: LocalDate,
    val comment: String,
)
