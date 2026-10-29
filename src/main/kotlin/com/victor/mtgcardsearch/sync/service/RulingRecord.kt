package com.victor.mtgcardsearch.sync.service

import java.time.LocalDate

/** A card_rulings row: one Wizards ruling of a card, at [position] in the order of the bulk file. */
data class RulingRecord(
    val oracleId: String,
    val position: Int,
    val publishedAt: LocalDate,
    val comment: String,
)
