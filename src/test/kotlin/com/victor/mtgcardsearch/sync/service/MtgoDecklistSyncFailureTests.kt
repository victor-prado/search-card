package com.victor.mtgcardsearch.sync.service

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate

/**
 * Each event is written in its own transaction, so a sync that fails halfway keeps the events it already stored.
 * Not @Transactional like [MtgoDecklistSyncServiceTests]: inside a test transaction the event transactions would
 * not commit on their own. Empties what it wrote afterwards.
 */
@SpringBootTest(properties = ["mtgo-decklists.request-delay=0s", "mtgo-decklists.retry-delay=0s"])
@Import(MtgoDecklistSyncServiceTests.Config::class)
class MtgoDecklistSyncFailureTests(
    @Autowired private val sync: MtgoDecklistSyncService,
    @Autowired private val mtgo: MtgoDecklistSyncServiceTests.FakeMtgoClient,
    @Autowired private val jdbc: JdbcTemplate,
) {
    @AfterEach
    fun cleanUp() {
        mtgo.reset()
        jdbc.execute("ALTER TABLE tournaments DROP CONSTRAINT IF EXISTS no_modern")
        jdbc.update("DELETE FROM tournaments") // cascades to the decks and their cards
        jdbc.update("DELETE FROM cached_cards")
        jdbc.update("DELETE FROM sync_runs")
    }

    @Test
    fun `a write that fails keeps the events stored before it and records a failed run`() {
        MtgoDecklistSyncServiceTests.loadCatalog(jdbc)
        // The Pauper Challenge is read first; the Modern Challenge, second, cannot be stored
        jdbc.execute("ALTER TABLE tournaments ADD CONSTRAINT no_modern CHECK (format <> 'modern')")

        assertThatThrownBy { sync.sync() }.isNotNull()

        assertThat(jdbc.queryForList("SELECT source_id FROM tournaments", String::class.java)).containsExactly("12859891")
        assertThat(jdbc.queryForObject("SELECT count(*) FROM decks", Int::class.java)).isEqualTo(4)
        assertThat(jdbc.queryForList("SELECT status FROM sync_runs WHERE kind = 'mtgo_decklists'", String::class.java)).containsExactly("FAILED")
    }
}
