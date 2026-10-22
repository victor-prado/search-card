package com.victor.mtgcardsearch.price.repository

import com.victor.mtgcardsearch.price.domain.ExchangeRate
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import java.sql.Date
import java.time.LocalDate
import java.util.TreeMap

/**
 * Reads exchange_rates (V10), which the sync fills (arquitetura §4.5.2). The rate of a day without one
 * (weekend, holiday) is the newest one before it.
 */
@Repository
class ExchangeRateRepository(private val jdbc: JdbcTemplate) {

    /** The newest rate, or null before the first exchange rate sync. */
    fun latest(): ExchangeRate? =
        jdbc.query("SELECT rate_date, usd_brl FROM exchange_rates ORDER BY rate_date DESC LIMIT 1", mapper).firstOrNull()

    /** Every rate from the one in effect on [since] (the newest on or before it) on, by date: look up with `floorEntry`. */
    fun inEffectSince(since: LocalDate): TreeMap<LocalDate, ExchangeRate> =
        jdbc.query(
            """
            SELECT rate_date, usd_brl FROM exchange_rates
            WHERE rate_date >= coalesce((SELECT max(rate_date) FROM exchange_rates WHERE rate_date <= ?), ?)
            ORDER BY rate_date
            """.trimIndent(),
            mapper,
            Date.valueOf(since),
            Date.valueOf(since),
        ).associateByTo(TreeMap()) { it.date }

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
