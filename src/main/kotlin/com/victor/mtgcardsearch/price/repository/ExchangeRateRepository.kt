package com.victor.mtgcardsearch.price.repository

import com.victor.mtgcardsearch.price.domain.ExchangeRate
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository

/**
 * Reads exchange_rates (V10), which the sync fills (arquitetura §4.5.2). Prices are converted at the newest
 * rate: a day without one (weekend, holiday) keeps the one before it.
 */
@Repository
class ExchangeRateRepository(private val jdbc: JdbcTemplate) {

    /** The newest rate, or null before the first exchange rate sync. */
    fun latest(): ExchangeRate? =
        jdbc.query("SELECT rate_date, usd_brl FROM exchange_rates ORDER BY rate_date DESC LIMIT 1", mapper).firstOrNull()

    private val mapper = RowMapper { rs, _ -> ExchangeRate(rs.getDate("rate_date").toLocalDate(), rs.getBigDecimal("usd_brl")) }

    companion object {
        /**
         * `price_usd` of `cached_cards c` in reais at the newest rate, as a select-list expression. The subquery
         * does not depend on the row, so Postgres runs it once per query (an InitPlan), not once per card.
         */
        const val PRICE_BRL_SQL =
            "round(c.price_usd * (SELECT usd_brl FROM exchange_rates ORDER BY rate_date DESC LIMIT 1), 2) AS price_brl"
    }
}
