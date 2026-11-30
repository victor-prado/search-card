package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.ScryfallApiException
import com.victor.mtgcardsearch.sync.service.PrintingsSyncServiceTests.FakeScryfallClient
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate

/**
 * A printings sync that fails after writing some rows must roll back to the previous printings. Not
 * @Transactional like [PrintingsSyncServiceTests]: inside a test transaction the sync's own transaction would
 * not roll back on its own. Empties what it wrote afterwards.
 */
@SpringBootTest
@Import(PrintingsSyncServiceTests.Config::class)
class PrintingsSyncFailureTests(
    @Autowired private val catalogSync: ScryfallSyncService,
    @Autowired private val sync: PrintingsSyncService,
    @Autowired private val scryfall: FakeScryfallClient,
    @Autowired private val jdbc: JdbcTemplate,
) {
    @AfterEach
    fun cleanUp() {
        scryfall.reset()
        jdbc.update("DELETE FROM cached_cards") // cascades to the faces and printings
        jdbc.update("DELETE FROM sync_runs")
    }

    @Test
    fun `records a failed run, keeping the catalog and the previous printings`() {
        catalogSync.sync()
        sync.sync()
        scryfall.failMidway = true

        assertThatThrownBy { sync.sync(force = true) }.isInstanceOf(ScryfallApiException::class.java)

        assertThat(jdbc.queryForList("SELECT status FROM sync_runs WHERE kind = 'printings' ORDER BY id", String::class.java))
            .containsExactly("SUCCESS", "FAILED")
        assertThat(jdbc.queryForObject("SELECT count(*) FROM card_printings", Int::class.java)).isEqualTo(7)
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cached_cards", Int::class.java)).isEqualTo(5)
    }
}
