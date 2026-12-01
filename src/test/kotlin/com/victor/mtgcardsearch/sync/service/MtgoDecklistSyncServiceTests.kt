package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.MtgoApiException
import com.victor.mtgcardsearch.sync.client.MtgoClient
import com.victor.mtgcardsearch.sync.client.MtgoDecklistsProperties
import com.victor.mtgcardsearch.sync.client.MtgoEventMissingException
import com.victor.mtgcardsearch.sync.client.NamedCard
import com.victor.mtgcardsearch.sync.client.ScryfallClient
import com.victor.mtgcardsearch.sync.client.ScryfallProperties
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
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset

/**
 * "Today" is 2026-12-01, so a first sync reads from 2026-11-03. The MTGO is served from src/test/resources/mtgo/:
 * the November index (the three real events, a repeated link, a Legacy event, a Pauper League before the period
 * and a Modern League whose page fails) and the catalog of the cards in those decks, without Bojuka Bog.
 * Each test rolls back.
 */
@SpringBootTest(properties = ["mtgo-decklists.request-delay=0s", "mtgo-decklists.retry-delay=0s"])
@Transactional
@Import(MtgoDecklistSyncServiceTests.Config::class)
class MtgoDecklistSyncServiceTests(
    @Autowired private val sync: MtgoDecklistSyncService,
    @Autowired private val mtgo: FakeMtgoClient,
    @Autowired private val scryfall: FakeNamedScryfallClient,
    @Autowired private val jdbc: JdbcTemplate,
) {
    @BeforeEach
    fun reset() {
        mtgo.reset()
        scryfall.asked.clear()
    }

    private fun loadCatalog() = loadCatalog(jdbc)

    private fun count(sql: String, vararg args: Any) = jdbc.queryForObject(sql, Int::class.java, *args)!!

    @Test
    fun `a first sync stores the new events of the followed formats from the last 4 weeks`() {
        loadCatalog()

        val result = sync.sync()

        assertThat(result).isEqualTo(MtgoDecklistSyncResult.Completed(events = 3, decks = 10, skippedCards = 1, failedEvents = 1, deletedEvents = 0))
        // No Legacy, no repeated link, nothing before 2026-11-03
        assertThat(mtgo.months).containsExactly(YearMonth.of(2026, 11), YearMonth.of(2026, 12))
        // The Modern League page fails twice: once, and once more after a pause
        assertThat(mtgo.pages).containsExactlyInAnyOrder(
            "pauper-challenge-32-2026-11-3012859891",
            "modern-challenge-32-2026-11-2912859880",
            "modern-league-2026-11-2811337",
            "modern-league-2026-11-2811337",
            "pauper-league-2026-11-2511345",
        )
        assertThat(
            jdbc.queryForList("SELECT source, source_id, name, event_type, format, played_on::text AS day, players FROM tournaments ORDER BY played_on DESC")
                .map { listOf(it["source"], it["source_id"], it["name"], it["event_type"], it["format"], it["day"], it["players"]) },
        ).containsExactly(
            listOf("mtgo", "12859891", "Pauper Challenge 32", "challenge", "pauper", "2026-11-30", 50),
            listOf("mtgo", "12859880", "Modern Challenge 32", "challenge", "modern", "2026-11-29", 49),
            listOf("mtgo", "11345_2026-11-25", "Pauper League", "league", "pauper", "2026-11-25", null),
        )
        assertThat(jdbc.queryForList("SELECT status, cards_upserted, cards_skipped FROM sync_runs WHERE kind = 'mtgo_decklists'"))
            .singleElement().isEqualTo(mapOf("status" to "SUCCESS", "cards_upserted" to 10, "cards_skipped" to 1))
    }

    @Test
    fun `keeps the rank, the record and every card the catalog has`() {
        loadCatalog()
        sync.sync()

        assertThat(
            jdbc.queryForList(
                "SELECT d.placement, d.record FROM decks d JOIN tournaments t ON t.id = d.tournament_id WHERE t.source_id = '12859891' ORDER BY d.placement",
            ).map { it["placement"] to it["record"] },
        ).containsExactly(7 to "4-3", 10 to "4-2", 16 to "4-2", 25 to "3-3")
        // Every complete deck keeps its 60 + 15 (61 in one Modern deck)
        val sizes = jdbc.queryForList(
            "SELECT d.id, sum(c.quantity) FILTER (WHERE NOT c.sideboard) AS main, sum(c.quantity) FILTER (WHERE c.sideboard) AS side FROM decks d JOIN deck_cards c ON c.deck_id = d.id WHERE NOT d.incomplete GROUP BY d.id",
        )
        assertThat(sizes).hasSize(9).allSatisfy {
            assertThat((it["main"] as Number).toInt()).isIn(60, 61)
            assertThat((it["side"] as Number).toInt()).isEqualTo(15)
        }
    }

    @Test
    fun `matches the names the MTGO writes its own way, and marks a deck with an unknown card incomplete`() {
        loadCatalog()
        sync.sync()

        // Front face, split with a slash and the "Universes Within" name, asked to Scryfall once
        assertThat(count("SELECT count(*) FROM deck_cards c JOIN cached_cards k ON k.oracle_id = c.oracle_id WHERE k.name = 'Ajani, Nacatl Pariah // Ajani, Nacatl Avenger'")).isPositive()
        assertThat(count("SELECT count(*) FROM deck_cards c JOIN cached_cards k ON k.oracle_id = c.oracle_id WHERE k.name = 'Wear // Tear'")).isPositive()
        assertThat(count("SELECT count(*) FROM deck_cards c JOIN cached_cards k ON k.oracle_id = c.oracle_id WHERE k.name = 'Spider-Man, Web-Slinger'")).isOne()
        assertThat(scryfall.asked).containsExactlyInAnyOrder("Darval, Whose Web Protects", "Bojuka Bog")
        // Bojuka Bog is not in this catalog: its deck is incomplete, the others are not
        assertThat(count("SELECT count(*) FROM decks WHERE incomplete")).isOne()
    }

    @Test
    fun `a later sync does not read again the events it stored`() {
        loadCatalog()
        sync.sync()
        mtgo.reset()

        val result = sync.sync() as MtgoDecklistSyncResult.Completed

        assertThat(mtgo.pages).doesNotContain(
            "pauper-challenge-32-2026-11-3012859891",
            "modern-challenge-32-2026-11-2912859880",
            "pauper-league-2026-11-2511345",
        )
        assertThat(result.events).isZero()
        assertThat(count("SELECT count(*) FROM tournaments")).isEqualTo(3)
    }

    @Test
    fun `a page that fails once is read on the second try`() {
        loadCatalog()
        mtgo.failOnce = "pauper-league-2026-11-2511345"

        val result = sync.sync() as MtgoDecklistSyncResult.Completed

        assertThat(result.events).isEqualTo(3)
        assertThat(mtgo.pages.count { it == "pauper-league-2026-11-2511345" }).isEqualTo(2)
    }

    @Test
    fun `a page that failed is tried again by the next run, and one broken page is not a failed sync`() {
        loadCatalog()
        sync.sync()
        mtgo.reset()

        // Only the Modern League page, which always fails, is left to read
        val result = sync.sync() as MtgoDecklistSyncResult.Completed

        assertThat(mtgo.pages).containsExactly("modern-league-2026-11-2811337", "modern-league-2026-11-2811337")
        assertThat(result.failedEvents).isOne()
        assertThat(jdbc.queryForList("SELECT status FROM sync_runs WHERE kind = 'mtgo_decklists'", String::class.java)).containsOnly("SUCCESS")
    }

    @Test
    fun `deletes the events older than the retention`() {
        loadCatalog()
        jdbc.update(
            "INSERT INTO tournaments (source, source_id, name, event_type, format, played_on, url) VALUES ('mtgo', 'old', 'Pauper League', 'league', 'pauper', DATE '2026-05-01', 'https://www.mtgo.com/decklist/old')",
        )

        val result = sync.sync() as MtgoDecklistSyncResult.Completed

        assertThat(result.deletedEvents).isOne()
        assertThat(count("SELECT count(*) FROM tournaments WHERE source_id = 'old'")).isZero()
    }

    @Test
    fun `waits for the catalog`() {
        assertThat(sync.sync()).isEqualTo(MtgoDecklistSyncResult.EmptyCatalog)
        assertThat(mtgo.months).isEmpty()
    }

    @Test
    fun `every event page failing is a failed sync that stores nothing`() {
        loadCatalog()
        mtgo.failEvents = true

        assertThatThrownBy { sync.sync() }.isInstanceOf(MtgoApiException::class.java)
        assertThat(count("SELECT count(*) FROM tournaments")).isZero()
        assertThat(jdbc.queryForObject("SELECT status FROM sync_runs WHERE kind = 'mtgo_decklists'", String::class.java)).isEqualTo("FAILED")
    }

    @Test
    fun `an event the site sends back to the index is not asked twice in a run`() {
        loadCatalog()
        mtgo.missing = "modern-league-2026-11-2811337"

        val result = sync.sync() as MtgoDecklistSyncResult.Completed

        assertThat(mtgo.pages.count { it == "modern-league-2026-11-2811337" }).isOne()
        assertThat(result.failedEvents).isOne()
    }

    @Test
    fun `an index that fails once is read on the second try`() {
        loadCatalog()
        mtgo.failIndexOnce = true

        assertThat((sync.sync() as MtgoDecklistSyncResult.Completed).events).isEqualTo(3)
        assertThat(mtgo.months).containsExactly(YearMonth.of(2026, 11), YearMonth.of(2026, 11), YearMonth.of(2026, 12))
    }

    @Test
    fun `an index that fails is a failed sync`() {
        loadCatalog()
        mtgo.failIndex = true

        assertThatThrownBy { sync.sync() }.isInstanceOf(MtgoApiException::class.java)
        assertThat(jdbc.queryForObject("SELECT status FROM sync_runs WHERE kind = 'mtgo_decklists'", String::class.java)).isEqualTo("FAILED")
    }

    /** Serves the fixtures instead of www.mtgo.com; the Modern League page always fails. */
    class FakeMtgoClient(private val mapper: JsonMapper) :
        MtgoClient(RestClient.builder(), MtgoDecklistsProperties(baseUrl = "http://mtgo.invalid", userAgent = "test"), mapper) {
        val months = mutableListOf<YearMonth>()
        val pages = mutableListOf<String>()
        var failEvents = false
        var failIndex = false
        var failOnce: String? = null
        var failIndexOnce = false
        var missing: String? = null

        fun reset() {
            months.clear()
            pages.clear()
            failEvents = false
            failIndex = false
            failOnce = null
            failIndexOnce = false
            missing = null
        }

        override fun eventsOf(month: YearMonth): List<String> {
            months += month
            if (failIndex) throw MtgoApiException("GET /decklists failed with 503")
            if (failIndexOnce) {
                failIndexOnce = false
                throw MtgoApiException("GET /decklists: read timed out")
            }
            if (month != YearMonth.of(2026, 11)) return emptyList()
            return eventLinks(resource("decklists-2026-11.html"))
        }

        override fun event(pageName: String): JsonNode {
            pages += pageName
            if (pageName == missing) throw MtgoEventMissingException("GET /decklist/$pageName has no decklist data")
            if (pageName == failOnce) {
                failOnce = null
                throw MtgoApiException("GET /decklist/$pageName: read timed out")
            }
            val file = FILES[pageName]
            if (failEvents || file == null) throw MtgoApiException("GET /decklist/$pageName failed with 500")
            return eventData(resource(file), mapper)!!
        }

        private fun resource(file: String) = javaClass.getResource("/mtgo/$file")!!.readText()

        private companion object {
            val FILES = mapOf(
                "pauper-challenge-32-2026-11-3012859891" to "pauper-challenge-32.html",
                "modern-challenge-32-2026-11-2912859880" to "modern-challenge-32.html",
                "pauper-league-2026-11-2511345" to "pauper-league.html",
            )
        }
    }

    /** Knows only the MTGO's name for Spider-Man, Web-Slinger, as Scryfall's fuzzy search does. */
    class FakeNamedScryfallClient :
        ScryfallClient(RestClient.builder(), ScryfallProperties("http://scryfall.invalid", "test", "application/json")) {
        val asked = mutableListOf<String>()

        override fun cardNamed(name: String): NamedCard? {
            asked += name
            return if (name == "Darval, Whose Web Protects") {
                NamedCard("505231d8-714f-4c5b-a635-d1662bd18a78", "Spider-Man, Web-Slinger", "Darval, Whose Web Protects")
            } else {
                null
            }
        }
    }

    companion object {
        /** The cards of the fixtures' decks (src/test/resources/mtgo/catalog.tsv), straight into cached_cards. */
        fun loadCatalog(jdbc: JdbcTemplate) {
            val cards = MtgoDecklistSyncServiceTests::class.java.getResource("/mtgo/catalog.tsv")!!.readText().lines()
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .map { it.split('\t') }
            jdbc.batchUpdate(
                "INSERT INTO cached_cards (id, oracle_id, name, color_identity, legalities) VALUES (?, ?, ?, '[]'::jsonb, '{}'::jsonb)",
                cards.map { (oracleId, name) -> arrayOf<Any>("id-$oracleId", oracleId, name) },
            )
        }
    }

    @TestConfiguration
    class Config {
        @Bean
        @Primary
        fun fakeMtgoClient(mapper: JsonMapper) = FakeMtgoClient(mapper)

        @Bean
        @Primary
        fun fakeNamedScryfallClient() = FakeNamedScryfallClient()

        @Bean
        @Primary
        fun fixedClock(): Clock = Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC)
    }
}
