package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.DailyRate
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Date
import java.time.LocalDate

/** Writes exchange_rates (V10) for [ExchangeRateSyncService]. */
@Repository
class ExchangeRateWriter(private val jdbc: JdbcTemplate) {

    /** The newest stored rate date, or null on an empty table. */
    fun lastRateDate(): LocalDate? =
        jdbc.queryForObject("SELECT max(rate_date) FROM exchange_rates", Date::class.java)?.toLocalDate()

    /** The oldest price snapshot, where a first load starts: the price chart needs a rate for each of its days. */
    fun oldestPriceDate(): LocalDate? =
        jdbc.queryForObject("SELECT min(captured_at) FROM price_history", Date::class.java)?.toLocalDate()

    /** Insert or replace each rate by date; idempotent. */
    fun upsert(rates: List<DailyRate>) {
        jdbc.batchUpdate(
            """
            INSERT INTO exchange_rates (rate_date, usd_brl) VALUES (?, ?)
            ON CONFLICT (rate_date) DO UPDATE SET usd_brl = EXCLUDED.usd_brl, fetched_at = now()
            """.trimIndent(),
            rates,
            BATCH_SIZE,
        ) { ps, rate ->
            ps.setDate(1, Date.valueOf(rate.date))
            ps.setBigDecimal(2, rate.usdBrl)
        }
    }

    private companion object {
        const val BATCH_SIZE = 500
    }
}
