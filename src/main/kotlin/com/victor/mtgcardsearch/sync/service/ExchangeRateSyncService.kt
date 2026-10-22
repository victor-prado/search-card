package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.ExchangeRateSyncProperties
import com.victor.mtgcardsearch.sync.client.PtaxClient
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The dollar rate for the prices in reais (proposal 009, arquitetura §4.5.2): fetches the Banco Central's
 * PTAX from the day after the newest stored rate up to today and stores one rate per business day.
 *
 * A failure only logs and records a FAILED run: prices keep using the newest rate already stored.
 */
@Service
class ExchangeRateSyncService(
    private val client: PtaxClient,
    private val writer: ExchangeRateWriter,
    private val runs: SyncRunRepository,
    private val transactions: TransactionTemplate,
    private val properties: ExchangeRateSyncProperties,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun sync(): ExchangeRateSyncResult {
        if (!properties.enabled) return ExchangeRateSyncResult.Disabled
        val startedAt = Instant.now(clock)
        // The PTAX is published by business day in Brasília time
        val today = LocalDate.now(clock.withZone(BRASILIA))
        val from = writer.lastRateDate()?.plusDays(1)
            ?: (writer.oldestPriceDate() ?: today).minusDays(properties.lookBack.toDays())
        if (from.isAfter(today)) return ExchangeRateSyncResult.UpToDate

        try {
            val rates = client.dollarRates(from, today)
            transactions.executeWithoutResult {
                writer.upsert(rates)
                runs.record(startedAt, "SUCCESS", null, rates.size, kind = SyncRunRepository.EXCHANGE_RATES)
            }
            log.info("Exchange rates synced from {} to {}: {} rates, newest {}", from, today, rates.size, rates.lastOrNull())
            return ExchangeRateSyncResult.Completed(rates.size)
        } catch (e: Exception) {
            log.error("Exchange rate sync failed (from {} to {})", from, today, e)
            runs.record(startedAt, "FAILED", null, error = e.toString().take(MAX_ERROR_LENGTH), kind = SyncRunRepository.EXCHANGE_RATES)
            throw e
        }
    }

    private companion object {
        val BRASILIA: ZoneId = ZoneId.of("America/Sao_Paulo")
        const val MAX_ERROR_LENGTH = 2_000
    }
}

sealed interface ExchangeRateSyncResult {
    /** `exchange-rate-sync.enabled=false`. */
    data object Disabled : ExchangeRateSyncResult

    /** Today's rate is already stored. */
    data object UpToDate : ExchangeRateSyncResult

    /** [rates] business days fetched (0 on a weekend or before today's bulletin). */
    data class Completed(val rates: Int) : ExchangeRateSyncResult
}
