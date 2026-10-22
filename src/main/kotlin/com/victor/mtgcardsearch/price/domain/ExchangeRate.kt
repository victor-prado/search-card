package com.victor.mtgcardsearch.price.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** The Banco Central's PTAX sell rate on [date] (proposal 009): what one US dollar costs in reais. */
data class ExchangeRate(
    val date: LocalDate,
    val usdBrl: BigDecimal,
) {
    /** [usd] in reais, rounded to cents like `round(price_usd * usd_brl, 2)` in SQL. */
    fun toBrl(usd: BigDecimal?): BigDecimal? = usd?.multiply(usdBrl)?.setScale(2, RoundingMode.HALF_UP)
}
