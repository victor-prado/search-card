package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.DailyRate
import com.victor.mtgcardsearch.sync.client.ExchangeRateSyncProperties
import com.victor.mtgcardsearch.sync.client.PtaxApiException
import com.victor.mtgcardsearch.sync.client.PtaxClient
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.client.RestClient
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** "Today" is 2026-10-22 in Brasília; the sample catalog's prices are from 2026-10-07. Each test rolls back. */
@SpringBootTest
@Transactional
@Import(ScryfallSyncServiceTests.Config::class)
class ExchangeRateSyncServiceTests(
    @Autowired private val sync: ExchangeRateSyncService,
    @Autowired private val catalogSync: ScryfallSyncService,
    @Autowired private val ptax: FakePtaxClient,
    @Autowired private val jdbc: JdbcTemplate,
) {
    @BeforeEach
    fun resetFake() = ptax.reset()

    private fun storedRates(): Map<LocalDate, BigDecimal> =
        jdbc.queryForList("SELECT rate_date, usd_brl FROM exchange_rates ORDER BY rate_date")
            .associate { (it["rate_date"] as java.sql.Date).toLocalDate() to it["usd_brl"] as BigDecimal }

    @Test
    fun `first load starts a week before the oldest price`() {
        catalogSync.sync()

        val result = sync.sync()

        assertThat(ptax.calls).containsExactly(LocalDate.of(2026, 9, 30) to TODAY)
        assertThat(result).isEqualTo(ExchangeRateSyncResult.Completed(ptax.rates.count { it.date >= LocalDate.of(2026, 9, 30) }))
        assertThat(storedRates()).containsEntry(LocalDate.of(2026, 10, 7), "5.4321".toBigDecimal())
            .containsEntry(TODAY, "5.0383".toBigDecimal())
            .doesNotContainKey(LocalDate.of(2026, 9, 29))
        assertThat(jdbc.queryForList("SELECT status, cards_upserted FROM sync_runs WHERE kind = 'exchange_rates'"))
            .singleElement().isEqualTo(mapOf("status" to "SUCCESS", "cards_upserted" to storedRates().size))
    }

    @Test
    fun `without prices, a first load takes the last week`() {
        sync.sync()

        assertThat(ptax.calls).containsExactly(LocalDate.of(2026, 10, 15) to TODAY)
    }

    @Test
    fun `then only asks for the days after the newest stored rate`() {
        jdbc.update("INSERT INTO exchange_rates (rate_date, usd_brl) VALUES ('2026-10-20', 5.0140)")

        sync.sync()

        assertThat(ptax.calls).containsExactly(LocalDate.of(2026, 10, 21) to TODAY)
        assertThat(storedRates().keys).containsExactly(LocalDate.of(2026, 10, 20), LocalDate.of(2026, 10, 21), TODAY)
    }

    @Test
    fun `does not call the Banco Central once today's rate is stored`() {
        jdbc.update("INSERT INTO exchange_rates (rate_date, usd_brl) VALUES ('2026-10-22', 5.0383)")

        assertThat(sync.sync()).isEqualTo(ExchangeRateSyncResult.UpToDate)
        assertThat(ptax.calls).isEmpty()
    }

    @Test
    fun `a period without business days stores nothing and is not an error`() {
        jdbc.update("INSERT INTO exchange_rates (rate_date, usd_brl) VALUES ('2026-10-21', 5.0277)")
        ptax.rates = ptax.rates.filter { it.date != TODAY }

        assertThat(sync.sync()).isEqualTo(ExchangeRateSyncResult.Completed(0))
        assertThat(storedRates().keys).containsExactly(LocalDate.of(2026, 10, 21))
    }

    @Test
    fun `a failure records the run and keeps the stored rates`() {
        jdbc.update("INSERT INTO exchange_rates (rate_date, usd_brl) VALUES ('2026-10-20', 5.0140)")
        ptax.fail = true

        assertThatThrownBy { sync.sync() }.isInstanceOf(PtaxApiException::class.java)

        assertThat(storedRates()).containsExactly(java.util.Map.entry(LocalDate.of(2026, 10, 20), "5.0140".toBigDecimal()))
        assertThat(jdbc.queryForObject("SELECT status FROM sync_runs WHERE kind = 'exchange_rates'", String::class.java))
            .isEqualTo("FAILED")
    }

    @Test
    fun `storing the same day again replaces its rate`() {
        jdbc.update("INSERT INTO exchange_rates (rate_date, usd_brl) VALUES ('2026-10-20', 5.0140)")
        ptax.rates = ptax.rates.map { if (it.date == LocalDate.of(2026, 10, 21)) it.copy(usdBrl = "5.1111".toBigDecimal()) else it }
        sync.sync()
        jdbc.update("DELETE FROM exchange_rates WHERE rate_date = '2026-10-22'")

        sync.sync()

        assertThat(storedRates()).containsEntry(LocalDate.of(2026, 10, 21), "5.1111".toBigDecimal())
        assertThat(ptax.calls.last()).isEqualTo(LocalDate.of(2026, 10, 22) to TODAY)
    }

    class FakePtaxClient : PtaxClient(RestClient.builder(), ExchangeRateSyncProperties(baseUrl = "http://ptax.invalid", userAgent = "test")) {
        var rates = SAMPLE
        var fail = false
        val calls = mutableListOf<Pair<LocalDate, LocalDate>>()

        fun reset() {
            rates = SAMPLE
            fail = false
            calls.clear()
        }

        override fun dollarRates(from: LocalDate, to: LocalDate): List<DailyRate> {
            calls += from to to
            if (fail) throw PtaxApiException("GET CotacaoDolarPeriodo failed with 503")
            return rates.filter { it.date in from..to }
        }
    }

    @TestConfiguration
    class Config {
        @Bean
        @Primary
        fun fakePtaxClient() = FakePtaxClient()

        // 12:00 in Brasília on 2026-10-22
        @Bean
        @Primary
        fun fixedClock(): Clock = Clock.fixed(Instant.parse("2026-10-22T15:00:00Z"), ZoneOffset.UTC)
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 10, 22)

        /** Business days only: 2026-10-03/04, 10/05 and 10/17/18 are weekends. */
        val SAMPLE = listOf(
            "2026-09-29" to "5.3000", "2026-09-30" to "5.3100", "2026-10-01" to "5.3200", "2026-10-02" to "5.2200",
            "2026-10-05" to "4.9900", "2026-10-06" to "5.4000", "2026-10-07" to "5.4321", "2026-10-15" to "5.0700",
            "2026-10-16" to "5.0826", "2026-10-19" to "5.0300", "2026-10-20" to "5.0140", "2026-10-21" to "5.0277",
            "2026-10-22" to "5.0383",
        ).map { (date, rate) -> DailyRate(LocalDate.parse(date), rate.toBigDecimal()) }
    }
}
