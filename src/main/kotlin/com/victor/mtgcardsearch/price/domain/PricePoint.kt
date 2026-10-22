package com.victor.mtgcardsearch.price.domain

import java.math.BigDecimal
import java.time.LocalDate

/**
 * One point of the price trend line: the representative printing's estimated USD price on [date] (PRD §8), and
 * in reais at that day's exchange rate (proposal 009), so the line also shows the dollar moving.
 */
data class PricePoint(
    val date: LocalDate,
    val priceUsd: BigDecimal?,
    val priceBrl: BigDecimal? = null,
)
