package com.victor.mtgcardsearch.price.service

import com.victor.mtgcardsearch.card.domain.CachedCard
import com.victor.mtgcardsearch.price.domain.PriceHistory
import com.victor.mtgcardsearch.price.domain.PricePoint
import jakarta.persistence.EntityManager
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

/** Runs against the test database (rolled back after each test), with "today" fixed at [TODAY]. */
@SpringBootTest
@Transactional
class PriceHistoryServiceTests(
    @Autowired private val service: PriceHistoryService,
    @Autowired private val em: EntityManager,
) {
    @BeforeEach
    fun seed() {
        val bolt = card("bolt")
        em.persist(bolt)
        em.persist(card("no-history"))
        // 100 days of history, 1.00 today going up 0.01 per day back; one day Scryfall had no price
        (0L..99L).forEach { daysAgo ->
            val price = if (daysAgo == 10L) null else BigDecimal("1.00").add(BigDecimal("0.01").multiply(BigDecimal(daysAgo)))
            em.persist(PriceHistory(bolt, TODAY.minusDays(daysAgo), price))
        }
        // A snapshot of another card must not leak in
        em.persist(PriceHistory(em.find(CachedCard::class.java, "no-history-id"), TODAY.minusDays(200), BigDecimal.TEN))
        em.flush()
        em.clear()
    }

    @Test
    fun `returns the last N days, today included, oldest first`() {
        val points = service.getPriceTrend("bolt-id", days = 30)!!

        assertThat(points).hasSize(30)
        assertThat(points.first()).isEqualTo(PricePoint(TODAY.minusDays(29), BigDecimal("1.29")))
        assertThat(points.last()).isEqualTo(PricePoint(TODAY, BigDecimal("1.00")))
        assertThat(points.map { it.date }).isSorted()
    }

    @Test
    fun `defaults to 90 days`() {
        assertThat(service.getPriceTrend("bolt-id")).hasSize(90)
    }

    @Test
    fun `keeps days without a price as null points`() {
        assertThat(service.getPriceTrend("bolt-id", days = 30)!!.single { it.date == TODAY.minusDays(10) }.priceUsd).isNull()
    }

    @Test
    fun `returns only what exists when the range is longer than the history`() {
        assertThat(service.getPriceTrend("bolt-id", days = 365)).hasSize(100)
    }

    @Test
    fun `returns an empty list for a card without history in the range`() {
        assertThat(service.getPriceTrend("no-history-id", days = 30)).isEmpty()
    }

    @Test
    fun `accepts the oracle id, like the detail view`() {
        assertThat(service.getPriceTrend("bolt-oracle", days = 7)).hasSize(7)
    }

    @Test
    fun `returns null for an unknown card`() {
        assertThat(service.getPriceTrend("missing")).isNull()
    }

    @Test
    fun `rejects an invalid range`() {
        assertThatThrownBy { service.getPriceTrend("bolt-id", days = 0) }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { service.getPriceTrend("bolt-id", days = 3651) }.isInstanceOf(IllegalArgumentException::class.java)
    }

    private fun card(slug: String) = CachedCard(
        id = "$slug-id", oracleId = "$slug-oracle", name = slug, colorIdentity = emptyList(), legalities = emptyMap(),
    )

    @TestConfiguration
    class FixedClock {
        @Bean
        @Primary
        fun fixedClock(): Clock = Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC).plusSeconds(3600), ZoneOffset.UTC)
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 10, 7)
    }
}
