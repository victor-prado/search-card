package com.victor.mtgcardsearch.price.domain

import java.math.BigDecimal
import java.time.LocalDate

/** One point of the price trend line: the representative printing's estimated USD price on [date] (PRD §8). */
data class PricePoint(
    val date: LocalDate,
    val priceUsd: BigDecimal?,
)
