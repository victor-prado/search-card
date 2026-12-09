package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.TopDeckApiException
import com.victor.mtgcardsearch.sync.client.TopDeckClient
import com.victor.mtgcardsearch.sync.client.TopDeckProperties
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
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * "Today" is 2026-12-09, so the period starts on 2026-11-12. TopDeck.gg answers with the two real events of
 * src/test/resources/topdeck/ (2026-11-21 and 2026-12-06), a test event dated in the future and an event from before
 * the period; the catalog has every card of the two real events but one. Each test rolls back.
 */
@SpringBootTest(properties = ["topdeck-decklists.api-key=test", "topdeck-decklists.request-delay=0s", "topdeck-decklists.retry-delay=0s"])
@Transactional
@Import(TopDeckSyncServiceTests.Config::class)
class TopDeckSyncServiceTests(
    @Autowired private val sync: TopDeckSyncService,
    @Autowired private val topDeck: FakeTopDeckClient,
    @Autowired private val jdbc: JdbcTemplate,
) {
    private val real = TopDeckEventRecordTests.fixture().map { TopDeckEventRecord.from(it)!! }

    /** A card only the second deck of the Sunday CEDH has, left out of the catalog. */
    private val missing = real[0].decks[1].cards.map { it.oracleId }.first { id ->
        real.sumOf { e -> e.decks.count { d -> d.cards.any { it.oracleId == id } } } == 1
    }

    @BeforeEach
    fun reset() {
        topDeck.searches.clear()
        topDeck.failures = 0
        topDeck.events = real + listOf(
            real[0].copy(tid = "test-event", playedOn = LocalDate.of(2030, 10, 26)),
            real[0].copy(tid = "old-event", playedOn = LocalDate.of(2026, 11, 1)),
        )
    }

    private fun loadCatalog() {
        val ids = real.flatMap { e -> e.decks.flatMap { d -> d.cards.map { it.oracleId } } }.toSet() - missing
        jdbc.batchUpdate(
            "INSERT INTO cached_cards (id, oracle_id, name, color_identity, legalities) VALUES (?, ?, ?, '[]'::jsonb, '{}'::jsonb)",
            ids.map { arrayOf<Any>("id-$it", it, "Card $it") },
        )
    }

    private fun count(sql: String, vararg args: Any) = jdbc.queryForObject(sql, Int::class.java, *args)!!

    @Test
    fun `a first sync stores the events of the last 4 weeks, two days per search`() {
        loadCatalog()

        val result = sync.sync()

        assertThat(result).isEqualTo(TopDeckSyncResult.Completed(events = 2, decks = 110, skippedCards = 1, deletedEvents = 0))
        assertThat(topDeck.searches.first()).isEqualTo(LocalDate.of(2026, 11, 12) to LocalDate.of(2026, 11, 13))
        assertThat(topDeck.searches.last()).isEqualTo(LocalDate.of(2026, 12, 8) to LocalDate.of(2026, 12, 9))
        assertThat(topDeck.searches).hasSize(14)
        assertThat(
            jdbc.queryForList("SELECT source, source_id, event_type, format, played_on::text AS day, players, url FROM tournaments ORDER BY played_on")
                .map { it.values.toList() },
        ).containsExactly(
            listOf("topdeck", "brainstorm-tacomas-cedh-open-10k", "tournament", "commander", "2026-11-21", 108, "https://topdeck.gg/event/brainstorm-tacomas-cedh-open-10k"),
            listOf("topdeck", "sunday-cedh-695", "tournament", "commander", "2026-12-06", 16, "https://topdeck.gg/event/sunday-cedh-695"),
        )
        assertThat(jdbc.queryForList("SELECT status, cards_upserted, cards_skipped FROM sync_runs WHERE kind = 'topdeck_decklists'"))
            .singleElement().isEqualTo(mapOf("status" to "SUCCESS", "cards_upserted" to 110, "cards_skipped" to 1))
    }

    @Test
    fun `a deck keeps its place, its record, its commanders, and is incomplete without a card`() {
        loadCatalog()
        sync.sync()

        val decks = jdbc.queryForList(
            """
            SELECT d.placement, d.record, d.incomplete,
                   count(*) FILTER (WHERE c.commander) AS commanders, count(*) FILTER (WHERE c.sideboard) AS side, sum(c.quantity) AS cards
            FROM decks d JOIN tournaments t ON t.id = d.tournament_id JOIN deck_cards c ON c.deck_id = d.id
            WHERE t.source_id = 'sunday-cedh-695'
            GROUP BY d.id ORDER BY d.placement
            """.trimIndent(),
        )
        assertThat(decks[0]).containsEntry("placement", 4).containsEntry("record", "1-1-2").containsEntry("commanders", 2L).containsEntry("side", 0L)
        assertThat(decks.map { it["incomplete"] }).containsExactly(false, true, false, false, false)
        assertThat(count("SELECT count(*) FROM deck_cards WHERE oracle_id = ?", missing)).isZero()
    }

    @Test
    fun `a sync after a successful one looks a week back and skips the events already stored`() {
        loadCatalog()
        sync.sync()
        jdbc.update("UPDATE sync_runs SET finished_at = '2026-12-08T06:00:00Z' WHERE kind = 'topdeck_decklists'")
        topDeck.searches.clear()

        val result = sync.sync()

        assertThat(result).isEqualTo(TopDeckSyncResult.Completed(events = 0, decks = 0, skippedCards = 0, deletedEvents = 0))
        assertThat(topDeck.searches.first().first).isEqualTo(LocalDate.of(2026, 12, 3))
        assertThat(topDeck.searches).hasSize(4)
        assertThat(count("SELECT count(*) FROM tournaments")).isEqualTo(2)
    }

    @Test
    fun `events older than 4 weeks go, and only those of TopDeck_gg`() {
        loadCatalog()
        val card = real[0].decks[0].cards[0].oracleId
        jdbc.update(
            "INSERT INTO tournaments (source, source_id, name, event_type, format, played_on, url) VALUES " +
                "('topdeck', 'gone', 'Old cEDH', 'tournament', 'commander', '2026-11-11', 'https://topdeck.gg/event/gone'), " +
                "('mtgo', 'kept', 'Pauper Challenge 32', 'challenge', 'pauper', '2026-11-11', 'https://www.mtgo.com/decklist/kept')",
        )
        jdbc.update("INSERT INTO decks (tournament_id) SELECT id FROM tournaments WHERE source_id = 'gone'")
        jdbc.update("INSERT INTO deck_cards (deck_id, oracle_id, sideboard, quantity) SELECT id, ?, false, 1 FROM decks", card)

        val result = sync.sync() as TopDeckSyncResult.Completed

        assertThat(result.deletedEvents).isEqualTo(1)
        assertThat(jdbc.queryForList("SELECT source_id FROM tournaments WHERE played_on < '2026-11-12'", String::class.java)).containsExactly("kept")
    }

    @Test
    fun `a search that fails once is asked again`() {
        loadCatalog()
        topDeck.failures = 1

        assertThat(sync.sync()).isInstanceOf(TopDeckSyncResult.Completed::class.java)
        assertThat(topDeck.searches).hasSize(15)
    }

    @Test
    fun `a search that fails twice fails the run, keeping the events already stored`() {
        loadCatalog()
        topDeck.failAt = LocalDate.of(2026, 12, 6)

        assertThatThrownBy { sync.sync() }.isInstanceOf(TopDeckApiException::class.java)

        assertThat(jdbc.queryForList("SELECT source_id FROM tournaments", String::class.java)).containsExactly("brainstorm-tacomas-cedh-open-10k")
        assertThat(jdbc.queryForList("SELECT status FROM sync_runs WHERE kind = 'topdeck_decklists'", String::class.java)).containsExactly("FAILED")
        topDeck.failAt = null
    }

    @Test
    fun `without a catalog nothing is asked`() {
        assertThat(sync.sync()).isEqualTo(TopDeckSyncResult.EmptyCatalog)
        assertThat(topDeck.searches).isEmpty()
    }

    class FakeTopDeckClient(mapper: JsonMapper) :
        TopDeckClient(RestClient.builder(), TopDeckProperties(baseUrl = "http://topdeck.invalid", userAgent = "test"), mapper) {
        val searches = mutableListOf<Pair<LocalDate, LocalDate>>()
        var events = emptyList<TopDeckEventRecord>()
        var failures = 0
        var failAt: LocalDate? = null

        override fun events(start: Instant, end: Instant): List<TopDeckEventRecord> {
            val from = LocalDate.ofInstant(start, ZoneOffset.UTC)
            val to = LocalDate.ofInstant(end, ZoneOffset.UTC)
            searches += from to to
            if (failures > 0) {
                failures--
                throw TopDeckApiException("POST /v2/tournaments: read timed out")
            }
            if (failAt != null && failAt!! in from..to) throw TopDeckApiException("POST /v2/tournaments failed with 503")
            // The real API also brings events outside the dates, like test events
            return events.filter { it.playedOn in from..to || it.tid == "test-event" }
        }
    }

    @TestConfiguration
    class Config {
        @Bean
        @Primary
        fun fakeTopDeckClient(mapper: JsonMapper) = FakeTopDeckClient(mapper)

        @Bean
        @Primary
        fun topDeckClock(): Clock = Clock.fixed(Instant.parse("2026-12-09T12:00:00Z"), ZoneOffset.UTC)
    }
}
